/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.reader

import androidx.activity.ComponentActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.byteflipper.everbook.domain.reader.Bookmark
import com.byteflipper.everbook.domain.reader.FontWithName
import com.byteflipper.everbook.domain.reader.ReaderFontThickness
import com.byteflipper.everbook.domain.reader.ReaderText.Text
import com.byteflipper.everbook.domain.reader.ReaderTextAlignment
import com.byteflipper.everbook.domain.translation.TranslationFeature
import com.byteflipper.everbook.presentation.core.components.common.StyledText
import com.byteflipper.everbook.presentation.core.util.doubleTapPriorityGestures
import com.byteflipper.everbook.ui.reader.ReaderEvent
import com.byteflipper.everbook.ui.reader.ReaderTranslationState

private val INLINE_REGEX = Regex("\\$([^$]+)\\$")

private fun AnnotatedString.withAnnotations(
    annotations: List<Bookmark>,
    focusedBookmarkId: Int?,
    noteColor: Color,
    focusColor: Color,
    focusIntensity: Float,
    ttsCharRange: IntRange? = null,
    ttsWordHighlightColor: Color = Color.Unspecified
): AnnotatedString {
    if (annotations.isEmpty() && ttsCharRange == null) return this
    val length = this.length
    return buildAnnotatedString {
        append(this@withAnnotations)
        if (ttsCharRange != null && ttsWordHighlightColor != Color.Unspecified) {
            val ttsStart = ttsCharRange.first.coerceIn(0, length)
            val ttsEnd = (ttsCharRange.last + 1).coerceIn(ttsStart, length)
            if (ttsEnd > ttsStart) {
                addStyle(
                    SpanStyle(
                        background = ttsWordHighlightColor.copy(alpha = 0.28f),
                        fontWeight = FontWeight.Medium
                    ),
                    ttsStart,
                    ttsEnd
                )
            }
        }
        annotations.forEach { annotation ->
            val start = annotation.charStart.coerceIn(0, length)
            val end = annotation.charEnd.coerceIn(start, length)
            if (end > start) {
                val baseStyle = when {
                    annotation.isHighlight -> SpanStyle(
                        background = ReaderHighlightColors.colorFor(annotation.colorArgb)
                            .copy(alpha = ReaderHighlightColors.backgroundAlpha)
                    )
                    annotation.hasNote -> SpanStyle(
                        background = noteColor.copy(alpha = 0.10f),
                        textDecoration = TextDecoration.Underline
                    )
                    else -> SpanStyle(textDecoration = TextDecoration.Underline)
                }
                addStyle(baseStyle, start, end)
                if (annotation.id == focusedBookmarkId) {
                    val focusedBackground = if (annotation.isHighlight) {
                        ReaderHighlightColors.colorFor(annotation.colorArgb).copy(
                            alpha = lerp(
                                ReaderHighlightColors.backgroundAlpha,
                                0.72f,
                                focusIntensity
                            )
                        )
                    } else {
                        focusColor.copy(alpha = lerp(0.10f, 0.30f, focusIntensity))
                    }
                    addStyle(
                        SpanStyle(background = focusedBackground),
                        start,
                        end
                    )
                }
            }
        }
    }
}

@Composable
fun LazyItemScope.ReaderLayoutTextParagraph(
    paragraph: Text,
    activity: ComponentActivity,
    showMenu: Boolean,
    readerIndex: Int,
    highlights: List<Bookmark>,
    focusedBookmarkId: Int?,
    onAnnotationTextLayout: (bookmarkId: Int, topOffsetPx: Float) -> Unit,
    showHighlightPalette: (ReaderEvent.OnShowHighlightPalette) -> Unit,
    editAnnotation: (ReaderEvent.OnEditAnnotation) -> Unit,
    fontFamily: FontWithName,
    fontColor: Color,
    lineHeight: TextUnit,
    fontThickness: ReaderFontThickness,
    fontStyle: FontStyle,
    textAlignment: ReaderTextAlignment,
    horizontalAlignment: Alignment.Horizontal,
    fontSize: TextUnit,
    letterSpacing: TextUnit,
    sidePadding: Dp,
    paragraphIndentation: TextUnit,
    fullscreenMode: Boolean,
    doubleClickTranslation: Boolean,
    translationProviderMode: String,
    translationSourceLanguage: String,
    translationTargetLanguage: String,
    translationWifiOnly: Boolean,
    translation: ReaderTranslationState,
    closingTranslation: Boolean,
    highlightedReading: Boolean,
    highlightedReadingThickness: FontWeight,
    toolbarHidden: Boolean,
    openTranslator: (ReaderEvent.OnOpenTranslator) -> Unit,
    translateText: (ReaderEvent.OnTranslateText) -> Unit,
    openExternalTranslator: (ReaderEvent.OnOpenExternalTranslator) -> Unit,
    closeTranslation: () -> Unit,
    toggleTranslationOriginal: (ReaderEvent.OnToggleTranslationOriginal) -> Unit,
    menuVisibility: (ReaderEvent.OnMenuVisibility) -> Unit
) {
    val ttsHighlight = LocalTtsHighlightReaderIndex.current == readerIndex
    val ttsCharRange = if (ttsHighlight) LocalTtsHighlightCharRange.current else null
    val onTtsSeek = LocalTtsOnSeekToReaderIndex.current
    val rawText = paragraph.line.text
    val paragraphTextStyle = TextStyle(
        fontFamily = fontFamily.font,
        fontWeight = fontThickness.thickness,
        textAlign = textAlignment.textAlignment,
        textIndent = TextIndent(firstLine = paragraphIndentation),
        fontStyle = fontStyle,
        letterSpacing = letterSpacing,
        fontSize = fontSize,
        lineHeight = lineHeight,
        color = fontColor,
        lineBreak = LineBreak.Paragraph
    )

    if (TranslationFeature.INLINE_TRANSLATION_ENABLED && translation.readerTextIndex == readerIndex) {
        ReaderInlineTranslatedParagraph(
            originalText = rawText,
            translation = translation,
            closing = closingTranslation,
            paragraphTextStyle = paragraphTextStyle,
            fontColor = fontColor,
            sidePadding = sidePadding,
            horizontalAlignment = horizontalAlignment,
            openExternalTranslator = {
                openExternalTranslator(
                    ReaderEvent.OnOpenExternalTranslator(
                        textToTranslate = rawText,
                        translateWholeParagraph = true,
                        activity = activity
                    )
                )
            },
            closeTranslation = closeTranslation,
            toggleReaderMenu = {
                menuVisibility(
                    ReaderEvent.OnMenuVisibility(
                        show = !showMenu,
                        fullscreenMode = fullscreenMode,
                        saveCheckpoint = true,
                        activity = activity
                    )
                )
            },
            toggleTranslationOriginal = {
                toggleTranslationOriginal(ReaderEvent.OnToggleTranslationOriginal)
            },
        )
        return
    }

    val mathEnabled = com.byteflipper.everbook.math.MathConfig.enabled
    val matches = remember(rawText, mathEnabled) {
        if (mathEnabled && '$' in rawText) INLINE_REGEX.findAll(rawText).toList() else emptyList()
    }

    // Если формул нет или рендер выключен – используем прежний вывод
    if (matches.isEmpty()) {
        val focused = highlights.any { it.id == focusedBookmarkId }
        val focusIntensity = remember { Animatable(0f) }
        var textPositionInRoot by remember { mutableStateOf(Offset.Zero) }
        var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
        if (ttsCharRange != null) {
            val report = LocalTtsLineCenter.current
            val layout = textLayoutResult
            val offset = layout?.let { annotationOffset(ttsCharRange.first, it.layoutInput.text.length) }
            if (layout != null && offset != null && report != null) {
                val line = layout.getLineForOffset(offset)
                val center = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f
                SideEffect { report(center) }
            }
        }
        LaunchedEffect(focused) {
            if (focused) {
                focusIntensity.snapTo(0f)
                focusIntensity.animateTo(1f, tween(220))
                kotlinx.coroutines.delay(2_200)
                focusIntensity.animateTo(0f, tween(360))
            } else {
                focusIntensity.snapTo(0f)
            }
        }
        Box(
            modifier = Modifier
                .animateItem(fadeInSpec = null, fadeOutSpec = null)
                .fillMaxWidth()
                .then(
                    if (ttsHighlight) {
                        Modifier.background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(6.dp)
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = sidePadding),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = horizontalAlignment
        ) {
            val noteColor = MaterialTheme.colorScheme.primary
            val focusColor = MaterialTheme.colorScheme.tertiary
            val displayedLine = remember(
                paragraph.line,
                highlights,
                focusedBookmarkId,
                    noteColor,
                    focusColor,
                    focusIntensity.value,
                    ttsCharRange
                ) {
                paragraph.line.withAnnotations(
                    annotations = highlights,
                    focusedBookmarkId = focusedBookmarkId,
                    noteColor = noteColor,
                    focusColor = focusColor,
                    focusIntensity = focusIntensity.value,
                    ttsCharRange = ttsCharRange,
                    ttsWordHighlightColor = noteColor
                )
            }
            StyledText(
                text = displayedLine,
                modifier = Modifier
                    .onGloballyPositioned { textPositionInRoot = it.positionInRoot() }
                    .doubleTapPriorityGestures(
                    enabled = toolbarHidden && (onTtsSeek != null || doubleClickTranslation || highlights.isNotEmpty()),
                    onTap = { tapPosition ->
                        val tappedOffset = textLayoutResult?.getOffsetForPosition(tapPosition)
                        val annotation = tappedOffset?.let { offset ->
                            highlights.lastOrNull { offset in it.charStart until it.charEnd }
                        }
                        when {
                            annotation?.hasNote == true && !annotation.isHighlight -> {
                                editAnnotation(ReaderEvent.OnEditAnnotation(annotation))
                            }
                            annotation != null -> {
                                showHighlightPalette(
                                    ReaderEvent.OnShowHighlightPalette(
                                        selectedText = annotation.quotedText,
                                        anchorX = (textPositionInRoot.x + tapPosition.x).toInt(),
                                        anchorY = (textPositionInRoot.y + tapPosition.y).toInt(),
                                        annotation = annotation
                                    )
                                )
                            }
                            else -> menuVisibility(
                                ReaderEvent.OnMenuVisibility(
                                    show = !showMenu,
                                    fullscreenMode = fullscreenMode,
                                    saveCheckpoint = true,
                                    activity = activity
                                )
                            )
                        }
                    },
                    onDoubleTap = {
                        if (onTtsSeek != null) {
                            onTtsSeek(readerIndex)
                        } else if (doubleClickTranslation && TranslationFeature.INLINE_TRANSLATION_ENABLED) {
                            translateText(
                                ReaderEvent.OnTranslateText(
                                    textToTranslate = paragraph.line.text,
                                    sourceLanguageCode = translationSourceLanguage,
                                    targetLanguageCode = translationTargetLanguage,
                                    providerMode = translationProviderMode,
                                    requireWifi = translationWifiOnly,
                                    activity = activity,
                                    translateWholeParagraph = true,
                                    readerTextIndex = readerIndex
                                )
                            )
                        } else if (doubleClickTranslation) {
                            openTranslator(
                                ReaderEvent.OnOpenTranslator(
                                    textToTranslate = paragraph.line.text,
                                    translateWholeParagraph = true,
                                    activity = activity
                                )
                            )
                        }
                    }
                ),
                style = paragraphTextStyle,
                highlightText = highlightedReading,
                highlightThickness = highlightedReadingThickness,
                onTextLayout = if (!highlightedReading) {
                    { layoutResult ->
                        textLayoutResult = layoutResult
                        highlights.forEach { annotation ->
                            val offset = annotationOffset(annotation.charStart, layoutResult.layoutInput.text.length)
                                ?: return@forEach
                            onAnnotationTextLayout(
                                annotation.id,
                                layoutResult.getBoundingBox(offset).top
                            )
                        }
                    }
                } else null
            )
        }
        }
        return
    }

    // Логика с формулами
    @OptIn(ExperimentalLayoutApi::class)
    Column(
        modifier = Modifier
            .animateItem(fadeInSpec = null, fadeOutSpec = null)
            .fillMaxWidth()
            .padding(horizontal = sidePadding),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = horizontalAlignment
    ) {
        fun isLongFormula(latex: String): Boolean {
            // Формулы с этими командами всегда выносим в отдельную строку
            val blockCommands = listOf(
                "\\frac", "\\sum", "\\int", "\\prod", "\\lim", 
                "\\matrix", "\\pmatrix", "\\bmatrix", "\\cases",
                "\\begin{", "\\end{"
            )
            return blockCommands.any { latex.contains(it) } || latex.length > 20
        }

        // Анализируем структуру параграфа
        data class Segment(val content: String, val isFormula: Boolean, val isBlock: Boolean)
        val segments = mutableListOf<Segment>()
        var lastIndex = 0

        matches.forEach { match ->
            // Текст до формулы
            if (match.range.first > lastIndex) {
                val text = rawText.substring(lastIndex, match.range.first)
                if (text.isNotEmpty()) {
                    segments.add(Segment(text, false, false))
                }
            }

            // Формула
            val formula = match.groupValues[1]
            val isBlock = isLongFormula(formula)
            segments.add(Segment(formula, true, isBlock))

            lastIndex = match.range.last + 1
        }

        // Оставшийся текст
        if (lastIndex < rawText.length) {
            val text = rawText.substring(lastIndex)
            if (text.isNotEmpty()) {
                segments.add(Segment(text, false, false))
            }
        }

        // Группируем сегменты по блокам
        val blocks = mutableListOf<List<Segment>>()
        var currentBlock = mutableListOf<Segment>()

        segments.forEach { segment ->
            if (segment.isBlock) {
                // Сохраняем текущий блок если есть
                if (currentBlock.isNotEmpty()) {
                    blocks.add(currentBlock.toList())
                    currentBlock.clear()
                }
                // Добавляем блочную формулу как отдельный блок
                blocks.add(listOf(segment))
            } else {
                currentBlock.add(segment)
            }
        }

        // Добавляем последний блок
        if (currentBlock.isNotEmpty()) {
            blocks.add(currentBlock.toList())
        }

        // Рендерим блоки
        blocks.forEachIndexed { blockIndex, block ->
            if (block.size == 1 && block[0].isBlock) {
                // Блочная формула
                ReaderLayoutMath(
                    latex = block[0].content,
                    fontColor = fontColor,
                    fontSize = fontSize,
                    sidePadding = 0.dp,
                    inline = false,
                    textAlign = textAlignment.textAlignment
                )
                
                // Вертикальный отступ после блочной формулы
                if (blockIndex < blocks.size - 1) {
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    Spacer(modifier = Modifier.height(with(density) { lineHeight.toDp() }))
                }
            } else {
                // Проверяем, есть ли в блоке формулы
                val hasFormulas = block.any { it.isFormula }

                if (!hasFormulas) {
                    // Простой текст без формул
                    BasicText(
                        text = block.joinToString("") { it.content },
                        style = TextStyle(
                            fontFamily = fontFamily.font,
                            fontWeight = fontThickness.thickness,
                            textAlign = textAlignment.textAlignment,
                            textIndent = if (blockIndex == 0) TextIndent(firstLine = paragraphIndentation) else TextIndent.None,
                            fontStyle = fontStyle,
                            letterSpacing = letterSpacing,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            color = fontColor,
                            lineBreak = LineBreak.Paragraph
                        )
                    )
                } else {
                    // Комбинированный контент - используем FlowRow для правильного переноса
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = when (textAlignment.textAlignment) {
                            androidx.compose.ui.text.style.TextAlign.Center -> Arrangement.Center
                            androidx.compose.ui.text.style.TextAlign.End -> Arrangement.End
                            else -> Arrangement.Start
                        },
                        verticalArrangement = Arrangement.Center,
                        maxItemsInEachRow = Int.MAX_VALUE // Позволяем максимальное количество элементов в строке
                    ) {
                        // Объединяем последовательные текстовые сегменты
                        var i = 0
                        while (i < block.size) {
                            val segment = block[i]
                            if (!segment.isFormula) {
                                // Собираем все последовательные текстовые сегменты
                                val textBuilder = StringBuilder(segment.content)
                                var j = i + 1
                                while (j < block.size && !block[j].isFormula) {
                                    textBuilder.append(block[j].content)
                                    j++
                                }
                                
                                // Рендерим объединенный текст
                                BasicText(
                                    text = textBuilder.toString(),
                                    style = TextStyle(
                                        fontFamily = fontFamily.font,
                                        fontWeight = fontThickness.thickness,
                                        fontStyle = fontStyle,
                                        letterSpacing = letterSpacing,
                                        fontSize = fontSize,
                                        lineHeight = lineHeight,
                                        color = fontColor
                                    )
                                )
                                i = j
                            } else {
                                // Рендерим формулу
                                ReaderLayoutMath(
                                    latex = segment.content,
                                    fontColor = fontColor,
                                    fontSize = fontSize,
                                    sidePadding = 0.dp,
                                    inline = true
                                )
                                i++
                            }
                        }
                    }
                }
            }
        }
    }
}
