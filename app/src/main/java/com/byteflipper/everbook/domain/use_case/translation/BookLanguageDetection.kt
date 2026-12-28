package com.byteflipper.everbook.domain.use_case.translation

import com.byteflipper.everbook.domain.translation.BookTranslationEntryType

internal suspend fun detectBookLanguage(
    units: List<BookTranslationUnit>,
    identify: suspend (String) -> String?
): String? {
    val paragraphs = units.filter {
        it.type == BookTranslationEntryType.TEXT && it.text.take(500).count(Char::isLetter) >= 30
    }
    if (paragraphs.isEmpty()) return identify(units.take(12).joinToString(" ") { it.text.take(100) })

    // Sample the middle of each interval so front matter has limited influence.
    val count = minOf(5, paragraphs.size)
    val votes = mutableMapOf<String, Int>()
    repeat(count) { index ->
        val sample = paragraphs[(2 * index + 1) * paragraphs.size / (2 * count)]
        val language = identify(sample.text.take(500)) ?: return@repeat
        votes[language] = votes.getOrDefault(language, 0) + 1
    }
    return votes.keys.singleOrNull { votes.getValue(it) * 2 > votes.values.sum() }
}
