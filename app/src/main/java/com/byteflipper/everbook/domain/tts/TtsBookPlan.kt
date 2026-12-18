package com.byteflipper.everbook.domain.tts

import com.byteflipper.everbook.domain.reader.ReaderText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class TtsBookPlan(
    val units: List<TtsUtterance>,
    val chapters: List<Pair<Int, String>>,
    val chapterStarts: LongArray,
    val paragraphReaders: IntArray,
    val paragraphUnits: IntArray,
    val totalBaseDurationMs: Long
)

fun interface TtsBookPlanFactory {
    suspend fun build(text: List<ReaderText>, skipTitles: Boolean, maxChars: Int): TtsBookPlan
}

class DefaultTtsBookPlanFactory @Inject constructor(
    private val planner: TtsUtterancePlanner
) : TtsBookPlanFactory {
    override suspend fun build(
        text: List<ReaderText>, skipTitles: Boolean, maxChars: Int
    ): TtsBookPlan = withContext(Dispatchers.Default) {
        val context = currentCoroutineContext()
        val units = planner.buildUnits(text, skipTitles, maxChars) { context.ensureActive() }
        val chapters = text.mapIndexedNotNull { index, entry ->
            context.ensureActive()
            (entry as? ReaderText.Chapter)?.let { index to it.title }
        }
        val total = units.lastOrNull()?.let { it.baseStartMs + it.baseDurationMs } ?: 0L
        val chapterStarts = chapters.map { (readerIndex, _) ->
            context.ensureActive()
            units.getOrNull(planner.findUnitIndexAtOrAfter(units, readerIndex))
                ?.takeIf { it.readerTextIndex >= readerIndex }?.baseStartMs ?: total
        }.toLongArray()
        val paragraphs = units.indices.filter { index ->
            context.ensureActive()
            units[index].kind == TtsUtteranceKind.TEXT &&
                (index == 0 || units[index - 1].readerTextIndex != units[index].readerTextIndex)
        }
        TtsBookPlan(
            units, chapters, chapterStarts,
            paragraphs.map { units[it].readerTextIndex }.toIntArray(),
            paragraphs.toIntArray(), total
        )
    }
}
