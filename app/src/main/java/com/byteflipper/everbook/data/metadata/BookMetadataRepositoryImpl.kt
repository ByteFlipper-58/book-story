/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.metadata

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.byteflipper.everbook.domain.metadata.BookMetadataCandidate
import com.byteflipper.everbook.domain.metadata.BookMetadataSearchQuery
import com.byteflipper.everbook.domain.metadata.BookMetadataSearchResult
import com.byteflipper.everbook.domain.metadata.BookMetadataSource
import com.byteflipper.everbook.domain.repository.BookMetadataRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ln

private const val METADATA_REPO_TAG = "BookMetadataRepo"
private const val MIN_VALID_COVER_DIMENSION = 100
private const val MAX_COVER_DIMENSION = 1400
private const val PER_SOURCE_TIMEOUT_MS = 9_500L

@Singleton
class BookMetadataRepositoryImpl @Inject constructor(
    private val googleBooksProvider: GoogleBooksMetadataProvider,
    private val openLibraryProvider: OpenLibraryMetadataProvider,
    private val itunesProvider: ItunesMetadataProvider,
    private val audibleProvider: AudibleMetadataProvider,
    private val fantLabProvider: FantLabMetadataProvider,
    private val internetArchiveProvider: InternetArchiveMetadataProvider,
    private val transport: MetadataHttpTransport
) : BookMetadataRepository {

    private val junkDerivativeTerms = listOf(
        "summary of",
        "study guide",
        "book summary",
        "quicklet",
        "cliffsnotes",
        "sparknotes",
        "workbook",
        "coloring book",
        "trivia",
        "analysis of",
        "краткое содержание",
        "анализ произведения",
        "шпаргалка",
        "краткий пересказ",
        "саммари",
        "рецензия на"
    )

    override fun searchProgressive(request: BookMetadataSearchQuery): Flow<BookMetadataSearchResult> = channelFlow {
        val trimmedTitle = request.query.trim()
        val trimmedAuthor = request.authorHint?.trim()?.takeIf { it.isNotBlank() }
        val trimmedIsbn = request.isbnHint?.trim()?.takeIf { it.isNotBlank() }
        if (trimmedTitle.isBlank() && trimmedAuthor.isNullOrBlank() && trimmedIsbn.isNullOrBlank()) {
            send(BookMetadataSearchResult(candidates = emptyList(), isComplete = true))
            return@channelFlow
        }

        val normalizedRequest = request.copy(
            query = trimmedTitle,
            authorHint = trimmedAuthor,
            isbnHint = trimmedIsbn
        )
        val targetSources = BookMetadataSource.enabled.filter {
            request.sourceFilter == null || request.sourceFilter == it
        }
        if (targetSources.isEmpty()) {
            send(BookMetadataSearchResult(candidates = emptyList()))
            return@channelFlow
        }

        val stateMutex = Mutex()
        val accumulatedItems = mutableListOf<BookMetadataCandidate>()
        val completedSources = linkedSetOf<BookMetadataSource>()
        val failedSources = linkedSetOf<BookMetadataSource>()

        targetSources.forEach { source ->
            launch(Dispatchers.IO) {
                val outcome = try {
                    val items = withTimeoutOrNull(PER_SOURCE_TIMEOUT_MS) {
                        when (source) {
                            BookMetadataSource.GOOGLE_BOOKS -> googleBooksProvider.search(normalizedRequest)
                            BookMetadataSource.OPEN_LIBRARY -> openLibraryProvider.search(normalizedRequest)
                            BookMetadataSource.ITUNES -> itunesProvider.search(normalizedRequest)
                            BookMetadataSource.AUDIBLE -> audibleProvider.search(normalizedRequest)
                            BookMetadataSource.FANTLAB -> fantLabProvider.search(normalizedRequest)
                            BookMetadataSource.INTERNET_ARCHIVE -> internetArchiveProvider.search(normalizedRequest)
                        }
                    }
                    SourceOutcome(source = source, items = items.orEmpty(), failed = items == null)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(METADATA_REPO_TAG, "Metadata lookup failed for $source: ${e.javaClass.simpleName}")
                    SourceOutcome(source = source, items = emptyList(), failed = true)
                }

                stateMutex.withLock {
                    completedSources += outcome.source
                    if (outcome.failed) {
                        failedSources += outcome.source
                    } else {
                        accumulatedItems += outcome.items
                    }
                    val isComplete = completedSources.size >= targetSources.size
                    val ranked = rankCandidates(accumulatedItems.toList(), normalizedRequest)
                    val snapshot = BookMetadataSearchResult(
                        candidates = ranked,
                        completedSources = completedSources.toSet(),
                        failedSources = failedSources.toSet(),
                        allSourcesFailed = isComplete && failedSources.size == targetSources.size,
                        isComplete = isComplete
                    )
                    send(snapshot)
                }
            }
        }
    }

    override suspend fun enrich(candidate: BookMetadataCandidate): BookMetadataCandidate {
        return when (candidate.source) {
            BookMetadataSource.OPEN_LIBRARY -> {
                val workKey = candidate.openLibraryWorkKey ?: return candidate
                val fullDescription = try {
                    withContext(Dispatchers.IO) {
                        withTimeoutOrNull(PER_SOURCE_TIMEOUT_MS) {
                            openLibraryProvider.fetchWorkDescription(workKey)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(METADATA_REPO_TAG, "Failed to enrich OpenLibrary work $workKey: ${e.javaClass.simpleName}")
                    null
                }

                if (!fullDescription.isNullOrBlank() &&
                    fullDescription.length > (candidate.description?.length ?: 0)
                ) {
                    candidate.copy(description = fullDescription)
                } else {
                    candidate
                }
            }

            BookMetadataSource.FANTLAB -> {
                val workId = candidate.fantLabWorkId ?: return candidate
                val details = try {
                    withContext(Dispatchers.IO) {
                        withTimeoutOrNull(PER_SOURCE_TIMEOUT_MS) {
                            fantLabProvider.fetchWorkDetails(workId)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(METADATA_REPO_TAG, "Failed to enrich FantLab work $workId: ${e.javaClass.simpleName}")
                    null
                } ?: return candidate

                candidate.copy(
                    description = details.description?.takeIf {
                        it.length > (candidate.description?.length ?: 0)
                    } ?: candidate.description,
                    series = candidate.series ?: details.series,
                    coverHdUrls = (details.coverHdUrls + candidate.coverHdUrls).distinct()
                )
            }

            else -> candidate
        }
    }

    override suspend fun downloadBestCover(candidate: BookMetadataCandidate): Bitmap? =
        withContext(Dispatchers.IO) {
            val urls = (candidate.coverHdUrls + listOfNotNull(candidate.coverPreviewUrl))
                .map { it.trim() }
                .filter { it.startsWith("https://", ignoreCase = true) }
                .distinct()

            for (url in urls) {
                val bytes = try {
                    transport.getBytes(url)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(METADATA_REPO_TAG, "Cover download failed for ${candidate.source}: ${e.javaClass.simpleName}")
                    null
                } ?: continue

                val bitmap = decodeHdBitmap(bytes) ?: continue
                if (bitmap.width >= MIN_VALID_COVER_DIMENSION &&
                    bitmap.height >= MIN_VALID_COVER_DIMENSION
                ) {
                    return@withContext bitmap
                } else {
                    bitmap.recycle()
                }
            }
            null
        }

    internal fun rankCandidates(
        candidates: List<BookMetadataCandidate>,
        request: BookMetadataSearchQuery
    ): List<BookMetadataCandidate> {
        if (candidates.isEmpty()) return emptyList()

        val titleNorm = MetadataQuerySanitizer.normalizeForMatch(request.query)
        val titleTokens = MetadataQuerySanitizer.significantTokens(request.query)
        val titlePhonetic = MetadataQuerySanitizer.toPhoneticKey(request.query)
        val authorNorm = request.authorHint?.let(MetadataQuerySanitizer::normalizeForMatch).orEmpty()
        val authorTokens = request.authorHint?.let(MetadataQuerySanitizer::tokenizeNormalized).orEmpty()
        val authorPhoneticTokens = authorTokens.map(MetadataQuerySanitizer::toPhoneticKey).filter { it.length >= 2 }
        val combinedNorm = MetadataQuerySanitizer.normalizeForMatch(request.combinedQuery)
        val queryHasCyrillic = MetadataQuerySanitizer.hasCyrillic(request.combinedQuery)
        val isbnHint = request.isbnHint?.filter(Char::isDigit)?.takeIf { it.length >= 10 }

        // Deduplicate near-identical entries from the same provider, keeping the richest edition.
        val deduped = candidates
            .distinctBy { it.id }
            .groupBy { c ->
                Triple(
                    c.source,
                    MetadataQuerySanitizer.normalizeForMatch(c.title),
                    c.author?.let(MetadataQuerySanitizer::normalizeForMatch).orEmpty()
                )
            }
            .values
            .map { group -> group.maxByOrNull(::richnessScore) ?: group.first() }

        return deduped
            .mapNotNull { candidate ->
                val evaluation = evaluateCandidate(
                    candidate = candidate,
                    titleNorm = titleNorm,
                    titleTokens = titleTokens,
                    titlePhonetic = titlePhonetic,
                    authorNorm = authorNorm,
                    authorTokens = authorTokens,
                    authorPhoneticTokens = authorPhoneticTokens,
                    combinedNorm = combinedNorm,
                    queryHasCyrillic = queryHasCyrillic,
                    isbnHint = isbnHint,
                    preferAudiobooks = request.preferAudiobooks
                ) ?: return@mapNotNull null
                val confidence = (evaluation.score / 100.0).toFloat().coerceIn(0f, 1f)
                candidate.copy(matchConfidence = confidence) to evaluation.score
            }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    private enum class AuthorMatchLevel {
        NOT_REQUESTED,
        STRONG,
        PARTIAL,
        MISSING,
        MISMATCH
    }

    private data class CandidateEvaluation(
        val score: Double
    )

    /**
     * Evaluates a candidate against strict title & author relevance gates so unrelated books
     * from different authors or single-word false positives are rejected rather than polluting the list.
     * Returns null if the candidate fails the relevance gate.
     */
    private fun evaluateCandidate(
        candidate: BookMetadataCandidate,
        titleNorm: String,
        titleTokens: List<String>,
        titlePhonetic: String,
        authorNorm: String,
        authorTokens: List<String>,
        authorPhoneticTokens: List<String>,
        combinedNorm: String,
        queryHasCyrillic: Boolean,
        isbnHint: String?,
        preferAudiobooks: Boolean
    ): CandidateEvaluation? {
        val candTitleNorm = MetadataQuerySanitizer.normalizeForMatch(candidate.title)
        val candTitleTokens = MetadataQuerySanitizer.significantTokens(candidate.title)
        val candTitlePhonetic = MetadataQuerySanitizer.toPhoneticKey(candidate.title)
        val candAuthorNorm = candidate.author?.let(MetadataQuerySanitizer::normalizeForMatch).orEmpty()
        val candAuthorTokens = candidate.author?.let(MetadataQuerySanitizer::tokenizeNormalized).orEmpty()
        val candAuthorPhoneticTokens = candAuthorTokens.map(MetadataQuerySanitizer::toPhoneticKey).filter { it.length >= 2 }

        val isExactIsbn = isbnHint != null && candidate.isbn?.filter(Char::isDigit) == isbnHint

        // 0. Reject derivative junk (summaries, study guides, reviews) unless explicitly requested.
        val isJunk = junkDerivativeTerms.any { term ->
            candTitleNorm.contains(term) && !combinedNorm.contains(term)
        }
        if (isJunk && !isExactIsbn) {
            return null
        }

        // 1. Author Gate: when an author is specified, reject candidates explicitly by a different author.
        val authorMatch = classifyAuthorMatch(
            authorNorm = authorNorm,
            authorTokens = authorTokens,
            authorPhoneticTokens = authorPhoneticTokens,
            candAuthorNorm = candAuthorNorm,
            candAuthorTokens = candAuthorTokens,
            candAuthorPhoneticTokens = candAuthorPhoneticTokens
        )
        if (!isExactIsbn && authorMatch == AuthorMatchLevel.MISMATCH) {
            return null
        }

        // 2. Title Gate: require real title overlap (direct or phonetic cross-script).
        var titleScore = 0.0
        var titleStrong = isExactIsbn
        if (titleNorm.isNotBlank() && candTitleNorm.isNotBlank()) {
            val recall = tokenRecall(titleTokens, candTitleTokens)
            val precision = tokenRecall(candTitleTokens, titleTokens)
            val dice = bigramDice(titleNorm, candTitleNorm)
            val phoneticDice = bigramDice(titlePhonetic, candTitlePhonetic)
            val phoneticRecall = tokenRecall(
                titleTokens.map(MetadataQuerySanitizer::toPhoneticKey),
                candTitleTokens.map(MetadataQuerySanitizer::toPhoneticKey)
            )
            val exactOrPrefix = candTitleNorm == titleNorm ||
                candTitleNorm.startsWith("$titleNorm ") ||
                titleNorm.startsWith("$candTitleNorm ") ||
                candTitleNorm.contains(titleNorm) ||
                candTitlePhonetic == titlePhonetic

            val effectiveRecall = maxOf(recall, phoneticRecall * 0.92)
            val effectiveDice = maxOf(dice, phoneticDice * 0.90)

            val passesTitleGate = isExactIsbn || exactOrPrefix || when {
                titleTokens.size >= 2 -> {
                    // For multi-word titles, block single-word collisions unless author strongly confirms it
                    // or bigram similarity is genuinely high.
                    effectiveRecall >= 0.75 ||
                        (effectiveRecall >= 0.50 && (authorMatch == AuthorMatchLevel.STRONG || effectiveDice >= 0.48)) ||
                        effectiveDice >= 0.56
                }
                else -> {
                    effectiveRecall >= 0.99 || effectiveDice >= 0.55
                }
            }
            if (!passesTitleGate) {
                return null
            }

            // If author was requested but is missing on this candidate, require an extra-strong title match.
            if (authorMatch == AuthorMatchLevel.MISSING && !exactOrPrefix && effectiveRecall < 0.85) {
                return null
            }

            titleStrong = exactOrPrefix || effectiveRecall >= 0.80 || effectiveDice >= 0.72

            val hasAuthorQuery = authorTokens.isNotEmpty()
            val titleWeightScale = if (hasAuthorQuery) 1.0 else 1.22
            val rawTitleScore = when {
                candTitleNorm == titleNorm -> 56.0
                candTitleNorm.startsWith("$titleNorm ") || titleNorm.startsWith("$candTitleNorm ") -> 44.0
                candTitleNorm.contains(titleNorm) && titleNorm.length >= 4 -> 38.0
                else -> {
                    val base = (effectiveRecall * 28.0) + (precision * 14.0) + (effectiveDice * 16.0)
                    val excessWords = (candTitleTokens.size - titleTokens.size).coerceAtLeast(0)
                    val lengthPenalty = (excessWords * 2.5).coerceAtMost(15.0)
                    (base - lengthPenalty).coerceAtLeast(0.0)
                }
            }
            titleScore = rawTitleScore * titleWeightScale
        } else if (titleNorm.isNotBlank() && !isExactIsbn) {
            return null
        }

        var score = titleScore
        if (isExactIsbn) {
            score += 48.0
        }

        // 3. Author score contribution
        score += when (authorMatch) {
            AuthorMatchLevel.STRONG -> 28.0
            AuthorMatchLevel.PARTIAL -> 16.0
            AuthorMatchLevel.MISSING -> -4.0
            AuthorMatchLevel.NOT_REQUESTED -> if (candAuthorTokens.isNotEmpty()) 4.0 else 0.0
            AuthorMatchLevel.MISMATCH -> -30.0
        }

        // 4. Script alignment (Cyrillic query prefers Cyrillic editions while keeping cross-script translations)
        val candHasCyrillic = MetadataQuerySanitizer.hasCyrillic(candidate.title)
        if (queryHasCyrillic) {
            score += if (candHasCyrillic) 14.0 else -8.0
        } else if (candHasCyrillic) {
            score -= 8.0
        }

        // 5. Media alignment (audiobook vs ebook)
        if (preferAudiobooks && candidate.isAudiobookResult) {
            score += 12.0
        } else if (!preferAudiobooks && !candidate.isAudiobookResult) {
            score += 3.0
        }

        // 6. Metadata completeness & canonical popularity tie-breakers
        if (candidate.hasCover) score += 7.0
        if (!candidate.description.isNullOrBlank()) {
            score += if (candidate.description.length >= 120) 6.0 else 3.0
        }
        if (!candidate.series.isNullOrBlank()) score += 3.0
        if (candidate.editionCount > 1) {
            score += (ln(candidate.editionCount.toDouble() + 1.0) * 1.6).coerceAtMost(7.0)
        }

        // Minimum score floor to discard weak tail noise
        if (!isExactIsbn && !titleStrong && score < 28.0) {
            return null
        }

        return CandidateEvaluation(score = score)
    }

    private fun classifyAuthorMatch(
        authorNorm: String,
        authorTokens: List<String>,
        authorPhoneticTokens: List<String>,
        candAuthorNorm: String,
        candAuthorTokens: List<String>,
        candAuthorPhoneticTokens: List<String>
    ): AuthorMatchLevel {
        if (authorTokens.isEmpty()) return AuthorMatchLevel.NOT_REQUESTED
        if (candAuthorTokens.isEmpty()) return AuthorMatchLevel.MISSING

        if (candAuthorNorm == authorNorm) return AuthorMatchLevel.STRONG

        val directOverlap = tokenRecall(authorTokens, candAuthorTokens)
        if (directOverlap >= 0.85) return AuthorMatchLevel.STRONG

        // Check surname match (last token or longest token) both directly and phonetically across scripts.
        val querySurnames = listOfNotNull(
            authorTokens.lastOrNull(),
            authorTokens.maxByOrNull { it.length }
        ).distinct()
        val queryPhoneticSurnames = querySurnames
            .map(MetadataQuerySanitizer::toPhoneticKey)
            .filter { it.length >= 3 }

        val directSurnameHit = querySurnames.any { surname ->
            candAuthorTokens.any { cand ->
                cand == surname ||
                    (surname.length >= 4 && cand.startsWith(surname.take(surname.length - 1))) ||
                    (cand.length >= 4 && surname.startsWith(cand.take(cand.length - 1)))
            }
        }
        if (directSurnameHit) return AuthorMatchLevel.STRONG

        val phoneticSurnameHit = queryPhoneticSurnames.any { surname ->
            candAuthorPhoneticTokens.any { cand ->
                cand == surname ||
                    bigramDice(surname, cand) >= 0.72 ||
                    (surname.length >= 5 && cand.startsWith(surname.take(surname.length - 1))) ||
                    (cand.length >= 5 && surname.startsWith(cand.take(cand.length - 1)))
            }
        }
        if (phoneticSurnameHit) return AuthorMatchLevel.STRONG

        val phoneticOverlap = tokenRecall(authorPhoneticTokens, candAuthorPhoneticTokens)
        if (directOverlap >= 0.50 || phoneticOverlap >= 0.50) {
            return AuthorMatchLevel.PARTIAL
        }

        return AuthorMatchLevel.MISMATCH
    }

    private fun richnessScore(candidate: BookMetadataCandidate): Int {
        var score = 0
        if (candidate.coverHdUrls.isNotEmpty()) score += 50
        else if (!candidate.coverPreviewUrl.isNullOrBlank()) score += 25
        score += (candidate.description?.length ?: 0).coerceAtMost(400) / 10
        if (!candidate.series.isNullOrBlank()) score += 15
        if (!candidate.publishedYear.isNullOrBlank()) score += 5
        if (!candidate.isbn.isNullOrBlank()) score += 5
        score += candidate.editionCount.coerceAtMost(50) / 5
        return score
    }

    private fun tokenRecall(expected: List<String>, actual: List<String>): Double {
        if (expected.isEmpty() || actual.isEmpty()) return 0.0
        val actualSet = actual.toSet()
        val matched = expected.count { token ->
            token in actualSet ||
                (token.length >= 5 && actual.any { other ->
                    other.length >= 5 && (other.startsWith(token.take(token.length - 1)) ||
                        token.startsWith(other.take(other.length - 1)))
                })
        }
        return matched.toDouble() / expected.size.toDouble()
    }

    private fun bigramDice(a: String, b: String): Double {
        val compactA = a.replace(" ", "")
        val compactB = b.replace(" ", "")
        if (compactA.length < 2 || compactB.length < 2) {
            return if (compactA == compactB && compactA.isNotEmpty()) 1.0 else 0.0
        }
        val bigramsA = compactA.windowed(2).groupingBy { it }.eachCount()
        val bigramsB = compactB.windowed(2).groupingBy { it }.eachCount()
        var intersection = 0
        for ((gram, countA) in bigramsA) {
            val countB = bigramsB[gram] ?: continue
            intersection += minOf(countA, countB)
        }
        val total = (compactA.length - 1) + (compactB.length - 1)
        return (2.0 * intersection) / total.toDouble()
    }

    private fun decodeHdBitmap(bytes: ByteArray): Bitmap? {
        if (bytes.isEmpty()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while (bounds.outWidth / sampleSize > MAX_COVER_DIMENSION * 2 ||
                bounds.outHeight / sampleSize > MAX_COVER_DIMENSION * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: return null

            val maxSide = maxOf(decoded.width, decoded.height)
            if (maxSide > MAX_COVER_DIMENSION) {
                val scale = MAX_COVER_DIMENSION.toFloat() / maxSide.toFloat()
                val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
                val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
                if (scaled !== decoded) decoded.recycle()
                scaled
            } else {
                decoded
            }
        } catch (_: Exception) {
            null
        }
    }

    private data class SourceOutcome(
        val source: BookMetadataSource,
        val items: List<BookMetadataCandidate>,
        val failed: Boolean
    )
}
