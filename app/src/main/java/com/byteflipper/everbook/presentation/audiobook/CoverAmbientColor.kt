/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.presentation.audiobook

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RuntimeShader
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@Immutable
data class CoverPalette(
    val primarySeed: Color,
    val secondarySeed: Color,
    val tertiarySeed: Color,
    val deepSeed: Color,
    val primaryHue: Float,
    val primarySaturation: Float,
    val tertiaryHue: Float,
    val tertiarySaturation: Float
)

private data class CachedCoverPalette(val palette: CoverPalette?)

private val coverPaletteCache = ConcurrentHashMap<String, CachedCoverPalette>()

/**
 * Extracts a perceptual multi-color palette from a book cover URI using OKLab weighted K-Means++
 * (downsampled <= 64px, cached, zero external dependencies).
 * Returns null if no cover exists or if the cover is purely grayscale.
 */
@Composable
fun rememberCoverPalette(coverUri: Uri?): CoverPalette? {
    val context = LocalContext.current
    val cacheKey = coverUri?.toString()
    var palette by remember(cacheKey) {
        mutableStateOf(cacheKey?.let { coverPaletteCache[it]?.palette })
    }

    LaunchedEffect(coverUri) {
        if (coverUri == null) {
            palette = null
            return@LaunchedEffect
        }
        val key = coverUri.toString()
        val cached = coverPaletteCache[key]
        if (cached != null) {
            palette = cached.palette
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            extractCoverPalette(context, coverUri)
        }
        if (coverPaletteCache.size > 64) {
            coverPaletteCache.clear()
        }
        coverPaletteCache[key] = CachedCoverPalette(extracted)
        palette = extracted
    }
    return palette
}

/**
 * Wraps fullscreen players (and their modal bottom sheets) in an animated Material 3 [ColorScheme]
 * derived from the book's cover art while preserving WCAG AA contrast in both Light and Dark modes.
 */
@Composable
fun CoverArtPlayerTheme(
    coverUri: Uri?,
    content: @Composable (CoverPalette?) -> Unit
) {
    val baseScheme = MaterialTheme.colorScheme
    val palette = rememberCoverPalette(coverUri)
    val targetScheme = remember(baseScheme, palette) {
        if (palette != null) buildCoverColorScheme(baseScheme, palette) else baseScheme
    }
    val animatedScheme = animatePlayerColorScheme(targetScheme)
    MaterialTheme(
        colorScheme = animatedScheme,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes
    ) {
        content(palette)
    }
}

@Immutable
internal data class BackdropColors(
    val base: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color
)

/**
 * Fluid, organic, GPU-accelerated liquid aurora backdrop (AGSL [RuntimeShader] on Android 13+,
 * multi-ribbon animated Canvas fallback on older versions) driven by all 4 extracted cover colors.
 * All backdrop colors are perceptually desaturated and darkened in OKLab so bright/neon covers
 * stay calm, atmospheric, and readable while preserving smooth motion.
 */
@Composable
fun CoverAmbientBackdrop(
    palette: CoverPalette?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.surface.luminance() < 0.5f

    val graded = remember(palette, colorScheme, isDark) {
        prepareBackdropColors(palette, colorScheme, isDark)
    }

    val animSpec = tween<Color>(durationMillis = 700, easing = FastOutSlowInEasing)
    val baseColor by animateColorAsState(graded.base, animSpec, label = "fluid_bg_base")
    val color1 by animateColorAsState(graded.primary, animSpec, label = "fluid_bg_c1")
    val color2 by animateColorAsState(graded.secondary, animSpec, label = "fluid_bg_c2")
    val color3 by animateColorAsState(graded.tertiary, animSpec, label = "fluid_bg_c3")

    val energy by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.48f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "fluid_bg_energy"
    )
    val flowSpeed by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.24f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "fluid_bg_speed"
    )

    // Continuous time accumulator — pausing smoothly slows down motion without ever jumping backward.
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    elapsedSec += dt * flowSpeed
                }
                lastNanos = now
            }
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        FluidShaderBackdropApi33(
            timeSec = elapsedSec,
            energy = energy,
            isDark = isDark,
            baseColor = baseColor,
            color1 = color1,
            color2 = color2,
            color3 = color3,
            surfaceTint = colorScheme.surface,
            modifier = modifier
        )
    } else {
        FluidCanvasFallbackBackdrop(
            timeSec = elapsedSec,
            energy = energy,
            isDark = isDark,
            baseColor = baseColor,
            color1 = color1,
            color2 = color2,
            color3 = color3,
            surfaceColor = colorScheme.surface,
            modifier = modifier
        )
    }
}

private const val FLUID_AURORA_AGSL = """
    uniform float2 iResolution;
    uniform float iTime;
    uniform float iEnergy;
    uniform float iIsDark;
    uniform float4 uBase;
    uniform float4 uColor1;
    uniform float4 uColor2;
    uniform float4 uColor3;
    uniform float4 uSurface;

    half4 main(float2 fragCoord) {
        float2 res = max(iResolution, float2(1.0));
        float2 uv = fragCoord / res;
        float aspect = res.x / res.y;
        float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);

        float t = iTime * 0.55;

        // Two-stage organic liquid domain warping (Apple Music / iOS Mesh Gradient style)
        float2 q = float2(
            sin(p.y * 2.4 + t * 1.15) + cos(p.x * 1.9 - t * 0.85),
            cos(p.x * 2.2 + t * 0.95) - sin(p.y * 2.0 + t * 0.72)
        ) * 0.38;

        float2 r = float2(
            sin((p.y + q.y) * 2.6 - t * 0.82) + cos((p.x + q.x) * 2.1 + t * 0.68),
            cos((p.x + q.x) * 2.4 - t * 0.78) + sin((p.y + q.y) * 2.2 - t * 0.92)
        ) * 0.30;

        float2 w = p + q * 0.62 + r * 0.45;

        // Three moving organic color centers orbiting gracefully across the viewport
        float2 c1Pos = float2(0.32 * cos(t * 0.72) - 0.12, -0.24 + 0.16 * sin(t * 0.58));
        float2 c2Pos = float2(-0.34 * sin(t * 0.61) + 0.18, 0.04 + 0.22 * cos(t * 0.49));
        float2 c3Pos = float2(0.28 * sin(t * 0.53 + 1.4), 0.32 - 0.16 * cos(t * 0.66));

        float d1 = length(w - c1Pos);
        float d2 = length(w - c2Pos);
        float d3 = length(w - c3Pos);

        float w1 = exp(-d1 * d1 * 1.9);
        float w2 = exp(-d2 * d2 * 2.1);
        float w3 = exp(-d3 * d3 * 1.85);

        // Flowing silky aurora ribbon modulation — sculpts deeper valleys & gentle crests
        float ribbonA = 0.5 + 0.5 * sin(w.x * 2.8 + w.y * 2.1 + t * 0.85);
        float ribbonB = 0.5 + 0.5 * cos(w.y * 2.6 - w.x * 2.3 - t * 0.70);
        float waveDepth = mix(0.68, 1.12, 0.5 * (ribbonA + ribbonB));
        float sheen = smoothstep(0.62, 1.0, ribbonA * ribbonB) * (0.10 + 0.08 * iEnergy);

        float3 col = float3(uBase.rgb);
        float3 col1 = float3(uColor1.rgb);
        float3 col2 = float3(uColor2.rgb);
        float3 col3 = float3(uColor3.rgb);
        float3 surf = float3(uSurface.rgb);

        if (iIsDark > 0.5) {
            // Energy-conserving weighted blend: overlapping plumes never blow out into neon hotspots
            float wSum = w1 + w2 + w3 + 0.35;
            float3 plumeMix = (col * 0.35 + col1 * w1 + col3 * w2 + col2 * w3) / wSum;

            float3 fluid = mix(col * 0.72, plumeMix * waveDepth, 0.76 + 0.14 * iEnergy);
            fluid = mix(fluid, mix(col1, col3, ribbonA) * 1.12, sheen * 0.32);

            // Extra gentle desaturation & soft perceptual luminance cap so no cover ever glares
            float luma = dot(fluid, float3(0.2126, 0.7152, 0.0722));
            fluid = mix(float3(luma), fluid, 0.84);
            float maxLuma = 0.115 + 0.020 * iEnergy;
            if (luma > maxLuma) {
                fluid *= maxLuma / max(luma, 0.0001);
            }

            // Smooth atmospheric depth toward bottom (controls) & top (header)
            float bottomVeil = smoothstep(0.36, 1.02, uv.y) * 0.68;
            float topVeil = smoothstep(0.20, 0.0, uv.y) * 0.30;
            col = mix(fluid, surf, clamp(bottomVeil + topVeil, 0.0, 0.80));
        } else {
            // Calm, muted, slightly shaded silk waves for light theme (no neon or harsh glare)
            float wSum = w1 + w2 + w3 + 0.55;
            float3 plumeMix = (surf * 0.55 + col1 * w1 + col3 * w2 + col2 * w3) / wSum;

            float waveMask = clamp((w1 * 0.46 + w2 * 0.40 + w3 * 0.34) * waveDepth, 0.0, 0.58)
                * (0.72 + 0.28 * iEnergy);
            float3 fluid = mix(surf, plumeMix, waveMask);
            fluid = mix(fluid, mix(col1, col3, ribbonA), sheen * 0.16);

            float luma = dot(fluid, float3(0.2126, 0.7152, 0.0722));
            fluid = mix(float3(luma), fluid, 0.78);

            float bottomVeil = smoothstep(0.42, 1.02, uv.y) * 0.58;
            col = mix(fluid, surf, bottomVeil);
        }

        return half4(clamp(col, 0.0, 1.0), 1.0);
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun FluidShaderBackdropApi33(
    timeSec: Float,
    energy: Float,
    isDark: Boolean,
    baseColor: Color,
    color1: Color,
    color2: Color,
    color3: Color,
    surfaceTint: Color,
    modifier: Modifier = Modifier
) {
    val shader = remember { RuntimeShader(FLUID_AURORA_AGSL) }
    val brush = remember(shader) { ShaderBrush(shader) }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        shader.setFloatUniform("iResolution", size.width, size.height)
        shader.setFloatUniform("iTime", timeSec)
        shader.setFloatUniform("iEnergy", energy)
        shader.setFloatUniform("iIsDark", if (isDark) 1f else 0f)
        shader.setFloatUniform("uBase", baseColor.red, baseColor.green, baseColor.blue, 1f)
        shader.setFloatUniform("uColor1", color1.red, color1.green, color1.blue, 1f)
        shader.setFloatUniform("uColor2", color2.red, color2.green, color2.blue, 1f)
        shader.setFloatUniform("uColor3", color3.red, color3.green, color3.blue, 1f)
        shader.setFloatUniform("uSurface", surfaceTint.red, surfaceTint.green, surfaceTint.blue, 1f)
        drawRect(brush = brush)
    }
}

@Composable
private fun FluidCanvasFallbackBackdrop(
    timeSec: Float,
    energy: Float,
    isDark: Boolean,
    baseColor: Color,
    color1: Color,
    color2: Color,
    color3: Color,
    surfaceColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val t = timeSec * 0.65f
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to (if (isDark) baseColor else surfaceColor),
                    0.55f to surfaceColor,
                    1.0f to surfaceColor
                )
            )
        )

        val orb1Center = Offset(
            x = w * (0.48f + 0.30f * cos(t * 0.72f)),
            y = h * (0.24f + 0.14f * sin(t * 0.58f))
        )
        val orb1Alpha = (if (isDark) 0.44f else 0.24f) * (0.72f + 0.28f * energy)
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to color1.copy(alpha = orb1Alpha),
                    0.50f to color1.copy(alpha = orb1Alpha * 0.38f),
                    1.0f to Color.Transparent
                ),
                center = orb1Center,
                radius = maxOf(w, h) * 0.72f
            )
        )

        val orb2Center = Offset(
            x = w * (0.52f - 0.32f * sin(t * 0.61f)),
            y = h * (0.48f + 0.18f * cos(t * 0.49f))
        )
        val orb2Alpha = (if (isDark) 0.36f else 0.20f) * (0.70f + 0.30f * energy)
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to color3.copy(alpha = orb2Alpha),
                    0.52f to color3.copy(alpha = orb2Alpha * 0.36f),
                    1.0f to Color.Transparent
                ),
                center = orb2Center,
                radius = maxOf(w, h) * 0.66f
            )
        )

        val orb3Center = Offset(
            x = w * (0.50f + 0.26f * sin(t * 0.53f + 1.4f)),
            y = h * (0.76f - 0.12f * cos(t * 0.66f))
        )
        val orb3Alpha = (if (isDark) 0.28f else 0.15f) * (0.74f + 0.26f * energy)
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to color2.copy(alpha = orb3Alpha),
                    0.55f to color2.copy(alpha = orb3Alpha * 0.30f),
                    1.0f to Color.Transparent
                ),
                center = orb3Center,
                radius = maxOf(w, h) * 0.58f
            )
        )
    }
}

/**
 * Grades cover (or fallback scheme) colors in perceptual OKLab space for the animated player
 * backdrop: desaturates harsh/neon hues and normalizes perceptual lightness into calm, slightly
 * darker tones that look cohesive across all hues (including bright yellow, lime, or cyan covers).
 */
internal fun prepareBackdropColors(
    palette: CoverPalette?,
    colorScheme: ColorScheme,
    isDark: Boolean
): BackdropColors {
    val rawBase = when {
        palette != null && isDark -> palette.deepSeed
        else -> colorScheme.surface
    }
    val rawPrimary = palette?.primarySeed ?: colorScheme.primary
    val rawSecondary = palette?.secondarySeed ?: colorScheme.primaryContainer
    val rawTertiary = palette?.tertiarySeed ?: colorScheme.tertiary

    return if (isDark) {
        BackdropColors(
            base = toneColorForBackdrop(
                color = rawBase,
                targetL = 0.145f,
                minL = 0.11f,
                maxL = 0.175f,
                chromaScale = 0.30f,
                maxChroma = 0.020f
            ),
            primary = toneColorForBackdrop(
                color = rawPrimary,
                targetL = 0.35f,
                minL = 0.30f,
                maxL = 0.38f,
                chromaScale = 0.38f,
                maxChroma = 0.052f
            ),
            secondary = toneColorForBackdrop(
                color = rawSecondary,
                targetL = 0.255f,
                minL = 0.21f,
                maxL = 0.295f,
                chromaScale = 0.32f,
                maxChroma = 0.038f
            ),
            tertiary = toneColorForBackdrop(
                color = rawTertiary,
                targetL = 0.315f,
                minL = 0.26f,
                maxL = 0.35f,
                chromaScale = 0.36f,
                maxChroma = 0.046f
            )
        )
    } else {
        BackdropColors(
            base = colorScheme.surface,
            primary = toneColorForBackdrop(
                color = rawPrimary,
                targetL = 0.66f,
                minL = 0.60f,
                maxL = 0.71f,
                chromaScale = 0.34f,
                maxChroma = 0.044f
            ),
            secondary = toneColorForBackdrop(
                color = rawSecondary,
                targetL = 0.70f,
                minL = 0.64f,
                maxL = 0.75f,
                chromaScale = 0.28f,
                maxChroma = 0.034f
            ),
            tertiary = toneColorForBackdrop(
                color = rawTertiary,
                targetL = 0.675f,
                minL = 0.61f,
                maxL = 0.72f,
                chromaScale = 0.32f,
                maxChroma = 0.040f
            )
        )
    }
}

private fun toneColorForBackdrop(
    color: Color,
    targetL: Float,
    minL: Float,
    maxL: Float,
    chromaScale: Float,
    maxChroma: Float
): Color {
    val r = srgbToLinear(color.red)
    val g = srgbToLinear(color.green)
    val b = srgbToLinear(color.blue)

    val lmsL = cbrt((0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b).toDouble()).toFloat()
    val lmsM = cbrt((0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b).toDouble()).toFloat()
    val lmsS = cbrt((0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b).toDouble()).toFloat()

    val okL = 0.2104542553f * lmsL + 0.7936177850f * lmsM - 0.0040720468f * lmsS
    val okA = 1.9779984951f * lmsL - 2.4285922050f * lmsM + 0.4505937099f * lmsS
    val okB = 0.0259040371f * lmsL + 0.7827717662f * lmsM - 0.8086757660f * lmsS

    val chroma = sqrt(okA * okA + okB * okB)
    val newL = (targetL + (okL - 0.5f) * 0.08f).coerceIn(minL, maxL)
    if (chroma < 1e-4f) {
        return okLabToSrgbInGamut(newL, 0f, 0f)
    }
    val newChroma = min(chroma * chromaScale, maxChroma)
    val ratio = newChroma / chroma
    return okLabToSrgbInGamut(newL, okA * ratio, okB * ratio)
}

@Composable
private fun animatePlayerColor(target: Color): Color = animateColorAsState(
    targetValue = target,
    animationSpec = tween(durationMillis = 580, easing = FastOutSlowInEasing),
    label = "player_theme_color"
).value

@Composable
private fun animatePlayerColorScheme(target: ColorScheme): ColorScheme = target.copy(
    primary = animatePlayerColor(target.primary),
    onPrimary = animatePlayerColor(target.onPrimary),
    primaryContainer = animatePlayerColor(target.primaryContainer),
    onPrimaryContainer = animatePlayerColor(target.onPrimaryContainer),
    inversePrimary = animatePlayerColor(target.inversePrimary),
    secondary = animatePlayerColor(target.secondary),
    onSecondary = animatePlayerColor(target.onSecondary),
    secondaryContainer = animatePlayerColor(target.secondaryContainer),
    onSecondaryContainer = animatePlayerColor(target.onSecondaryContainer),
    tertiary = animatePlayerColor(target.tertiary),
    onTertiary = animatePlayerColor(target.onTertiary),
    tertiaryContainer = animatePlayerColor(target.tertiaryContainer),
    onTertiaryContainer = animatePlayerColor(target.onTertiaryContainer),
    background = animatePlayerColor(target.background),
    onBackground = animatePlayerColor(target.onBackground),
    surface = animatePlayerColor(target.surface),
    onSurface = animatePlayerColor(target.onSurface),
    surfaceVariant = animatePlayerColor(target.surfaceVariant),
    onSurfaceVariant = animatePlayerColor(target.onSurfaceVariant),
    surfaceTint = animatePlayerColor(target.surfaceTint),
    outline = animatePlayerColor(target.outline),
    outlineVariant = animatePlayerColor(target.outlineVariant),
    surfaceBright = animatePlayerColor(target.surfaceBright),
    surfaceDim = animatePlayerColor(target.surfaceDim),
    surfaceContainerLowest = animatePlayerColor(target.surfaceContainerLowest),
    surfaceContainerLow = animatePlayerColor(target.surfaceContainerLow),
    surfaceContainer = animatePlayerColor(target.surfaceContainer),
    surfaceContainerHigh = animatePlayerColor(target.surfaceContainerHigh),
    surfaceContainerHighest = animatePlayerColor(target.surfaceContainerHighest)
)

internal fun buildCoverColorScheme(
    base: ColorScheme,
    palette: CoverPalette
): ColorScheme {
    val isDark = base.surface.luminance() < 0.5f
    val isPureDark = isDark && base.surface.luminance() < 0.005f

    val pHue = palette.primaryHue
    val pSat = palette.primarySaturation
    val sHue = (pHue + 18f) % 360f
    val tHue = palette.tertiaryHue
    val tSat = palette.tertiarySaturation
    val neutralSat = (pSat * 0.36f).coerceIn(0.16f, 0.32f)

    return if (isDark) {
        val surface = if (isPureDark) Color.Black else hslColor(pHue, neutralSat, 0.085f)
        val surfaceContainerLowest = if (isPureDark) Color.Black else hslColor(pHue, neutralSat, 0.06f)
        val surfaceContainerLow = hslColor(pHue, neutralSat, if (isPureDark) 0.085f else 0.12f)
        val surfaceContainer = hslColor(pHue, neutralSat, if (isPureDark) 0.115f else 0.155f)
        val surfaceContainerHigh = hslColor(pHue, neutralSat, if (isPureDark) 0.155f else 0.195f)
        val surfaceContainerHighest = hslColor(pHue, neutralSat, if (isPureDark) 0.205f else 0.245f)
        val surfaceVariant = hslColor(pHue, (neutralSat * 1.15f).coerceAtMost(0.36f), 0.25f)

        // Jewel-vivid primary accent (high chroma, balanced lightness for unmistakable cover color)
        val primary = ensureContrast(
            hue = pHue,
            sat = pSat.coerceIn(0.62f, 0.94f),
            initialLight = 0.72f,
            against = surfaceContainerHigh,
            darken = false,
            minContrast = 4.6
        )
        val onPrimary = ensureContrast(
            hue = pHue,
            sat = (pSat * 0.70f).coerceAtMost(0.68f),
            initialLight = 0.12f,
            against = primary,
            darken = true,
            minContrast = 5.0
        )
        val primaryContainer = hslColor(pHue, pSat.coerceIn(0.52f, 0.85f), 0.30f)
        val onPrimaryContainer = ensureContrast(
            hue = pHue,
            sat = (pSat * 0.42f).coerceAtMost(0.48f),
            initialLight = 0.93f,
            against = primaryContainer,
            darken = false,
            minContrast = 5.5
        )
        val secondary = hslColor(sHue, (pSat * 0.56f).coerceIn(0.30f, 0.60f), 0.74f)
        val onSecondary = ensureContrast(sHue, 0.35f, 0.14f, secondary, darken = true, minContrast = 4.8)
        val secondaryContainer = hslColor(sHue, (pSat * 0.50f).coerceIn(0.28f, 0.56f), 0.25f)
        val onSecondaryContainer = ensureContrast(
            sHue, 0.34f, 0.92f, secondaryContainer, darken = false, minContrast = 5.2
        )
        val tertiary = ensureContrast(
            hue = tHue,
            sat = tSat.coerceIn(0.56f, 0.90f),
            initialLight = 0.73f,
            against = surfaceContainerHigh,
            darken = false,
            minContrast = 4.6
        )
        val onTertiary = ensureContrast(
            tHue, (tSat * 0.60f).coerceAtMost(0.60f), 0.13f, tertiary, darken = true, minContrast = 4.8
        )
        val tertiaryContainer = hslColor(tHue, tSat.coerceIn(0.48f, 0.82f), 0.30f)
        val onTertiaryContainer = ensureContrast(
            tHue, (tSat * 0.38f).coerceAtMost(0.44f), 0.93f, tertiaryContainer, darken = false, minContrast = 5.2
        )
        val onSurface = hslColor(pHue, (neutralSat * 0.38f).coerceAtMost(0.10f), 0.95f)
        val onSurfaceVariant = hslColor(pHue, (neutralSat * 0.78f).coerceAtMost(0.22f), 0.78f)

        base.copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            inversePrimary = hslColor(pHue, pSat.coerceIn(0.54f, 0.88f), 0.40f),
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = surface,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            surfaceTint = primary,
            outline = hslColor(pHue, neutralSat, 0.56f),
            outlineVariant = hslColor(pHue, neutralSat, 0.32f),
            surfaceBright = hslColor(pHue, neutralSat, 0.27f),
            surfaceDim = surfaceContainerLowest,
            surfaceContainerLowest = surfaceContainerLowest,
            surfaceContainerLow = surfaceContainerLow,
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            surfaceContainerHighest = surfaceContainerHighest
        )
    } else {
        val surface = hslColor(pHue, neutralSat, 0.968f)
        val surfaceContainerLowest = Color.White
        val surfaceContainerLow = hslColor(pHue, neutralSat, 0.942f)
        val surfaceContainer = hslColor(pHue, neutralSat, 0.916f)
        val surfaceContainerHigh = hslColor(pHue, neutralSat, 0.885f)
        val surfaceContainerHighest = hslColor(pHue, neutralSat, 0.848f)
        val surfaceVariant = hslColor(pHue, (neutralSat * 1.15f).coerceAtMost(0.32f), 0.855f)

        val primary = ensureContrast(
            hue = pHue,
            sat = pSat.coerceIn(0.58f, 0.92f),
            initialLight = 0.38f,
            against = Color.White,
            darken = true,
            minContrast = 4.6
        )
        val onPrimary = Color.White
        val primaryContainer = hslColor(pHue, pSat.coerceIn(0.54f, 0.88f), 0.85f)
        val onPrimaryContainer = ensureContrast(
            hue = pHue,
            sat = (pSat * 0.68f).coerceAtMost(0.68f),
            initialLight = 0.14f,
            against = primaryContainer,
            darken = true,
            minContrast = 5.5
        )
        val secondary = ensureContrast(
            hue = sHue,
            sat = (pSat * 0.52f).coerceIn(0.28f, 0.56f),
            initialLight = 0.38f,
            against = Color.White,
            darken = true,
            minContrast = 4.6
        )
        val onSecondary = Color.White
        val secondaryContainer = hslColor(sHue, (pSat * 0.48f).coerceIn(0.26f, 0.54f), 0.87f)
        val onSecondaryContainer = ensureContrast(
            sHue, 0.42f, 0.15f, secondaryContainer, darken = true, minContrast = 5.2
        )
        val tertiary = ensureContrast(
            hue = tHue,
            sat = tSat.coerceIn(0.52f, 0.88f),
            initialLight = 0.38f,
            against = Color.White,
            darken = true,
            minContrast = 4.6
        )
        val onTertiary = Color.White
        val tertiaryContainer = hslColor(tHue, tSat.coerceIn(0.52f, 0.86f), 0.86f)
        val onTertiaryContainer = ensureContrast(
            tHue, (tSat * 0.55f).coerceAtMost(0.58f), 0.15f, tertiaryContainer, darken = true, minContrast = 5.2
        )
        val onSurface = hslColor(pHue, (neutralSat * 0.65f).coerceAtMost(0.16f), 0.11f)
        val onSurfaceVariant = hslColor(pHue, (neutralSat * 0.85f).coerceAtMost(0.22f), 0.31f)

        base.copy(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            inversePrimary = hslColor(pHue, pSat.coerceIn(0.54f, 0.88f), 0.76f),
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = surface,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            surfaceTint = primary,
            outline = hslColor(pHue, neutralSat, 0.48f),
            outlineVariant = hslColor(pHue, neutralSat, 0.74f),
            surfaceBright = surface,
            surfaceDim = hslColor(pHue, neutralSat, 0.835f),
            surfaceContainerLowest = surfaceContainerLowest,
            surfaceContainerLow = surfaceContainerLow,
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            surfaceContainerHighest = surfaceContainerHighest
        )
    }
}

private fun hslColor(hue: Float, sat: Float, light: Float): Color {
    val wrappedHue = ((hue % 360f) + 360f) % 360f
    return Color(
        ColorUtils.HSLToColor(
            floatArrayOf(wrappedHue, sat.coerceIn(0f, 1f), light.coerceIn(0f, 1f))
        )
    )
}

private fun ensureContrast(
    hue: Float,
    sat: Float,
    initialLight: Float,
    against: Color,
    darken: Boolean,
    minContrast: Double
): Color {
    val bgArgb = against.toArgb()
    var light = initialLight.coerceIn(0.04f, 0.97f)
    repeat(16) {
        val candidate = hslColor(hue, sat, light)
        if (ColorUtils.calculateContrast(candidate.toArgb(), bgArgb) >= minContrast) {
            return candidate
        }
        light = if (darken) {
            (light - 0.038f).coerceAtLeast(0.04f)
        } else {
            (light + 0.038f).coerceAtMost(0.97f)
        }
    }
    return hslColor(hue, sat, light)
}

internal fun extractCoverPalette(context: Context, uri: Uri): CoverPalette? {
    val bitmap = decodeTinyBitmap(context, uri) ?: return null
    return try {
        extractCoverPaletteFromBitmap(bitmap)
    } catch (_: Exception) {
        null
    } finally {
        bitmap.recycle()
    }
}

internal fun extractCoverPaletteFromBitmap(bitmap: Bitmap): CoverPalette? {
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return null
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    return extractCoverPaletteFromPixels(pixels)
}

private data class OkLabCluster(
    val l: Float,
    val a: Float,
    val b: Float,
    val count: Int,
    val chroma: Float,
    val hueDeg: Float,
    val srgb: Color,
    val hslHue: Float,
    val hslSat: Float,
    val hslLight: Float
)

/**
 * Perceptual OKLab K-Means++ (K = 6) color quantizer.
 * Finds clean, unmuddied cover accents even when a cover has large neutral/dark areas
 * with a smaller striking accent color, plus authentic secondary/tertiary accents.
 */
internal fun extractCoverPaletteFromPixels(pixels: IntArray): CoverPalette? {
    if (pixels.isEmpty()) return null

    // Stride to <= 1024 samples for sub-2ms speed
    val step = (pixels.size / 1024).coerceAtLeast(1)
    val maxSamples = (pixels.size + step - 1) / step
    val sL = FloatArray(maxSamples)
    val sA = FloatArray(maxSamples)
    val sB = FloatArray(maxSamples)
    val sChroma = FloatArray(maxSamples)
    var n = 0

    var idx = 0
    while (idx < pixels.size) {
        val px = pixels[idx]
        idx += step
        val alpha = (px ushr 24) and 0xFF
        if (alpha < 180) continue
        val r = srgbToLinear(((px ushr 16) and 0xFF) / 255f)
        val g = srgbToLinear(((px ushr 8) and 0xFF) / 255f)
        val b = srgbToLinear((px and 0xFF) / 255f)

        val lmsL = cbrt((0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b).toDouble()).toFloat()
        val lmsM = cbrt((0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b).toDouble()).toFloat()
        val lmsS = cbrt((0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b).toDouble()).toFloat()

        val okL = 0.2104542553f * lmsL + 0.7936177850f * lmsM - 0.0040720468f * lmsS
        val okA = 1.9779984951f * lmsL - 2.4285922050f * lmsM + 0.4505937099f * lmsS
        val okB = 0.0259040371f * lmsL + 0.7827717662f * lmsM - 0.8086757660f * lmsS
        val chroma = sqrt(okA * okA + okB * okB)

        // Exclude extreme clipped pure black/white so accents aren't washed out
        if (okL < 0.07f || okL > 0.96f) continue
        sL[n] = okL
        sA[n] = okA
        sB[n] = okB
        sChroma[n] = chroma
        n++
    }
    if (n == 0) return null

    // Deterministic K-Means++ initialization (K = 6): start with most chromatic mid-tone sample
    val k = min(6, n)
    val cL = FloatArray(k)
    val cA = FloatArray(k)
    val cB = FloatArray(k)

    var firstIdx = 0
    var bestFirstScore = -1f
    for (i in 0 until n) {
        val midBonus = 1f - abs(sL[i] - 0.58f) * 0.9f
        val score = sChroma[i] * midBonus.coerceAtLeast(0.2f)
        if (score > bestFirstScore) {
            bestFirstScore = score
            firstIdx = i
        }
    }
    cL[0] = sL[firstIdx]
    cA[0] = sA[firstIdx]
    cB[0] = sB[firstIdx]

    val minDistSq = FloatArray(n) { Float.POSITIVE_INFINITY }
    for (c in 1 until k) {
        val prevL = cL[c - 1]
        val prevA = cA[c - 1]
        val prevB = cB[c - 1]
        var farthestIdx = 0
        var farthestScore = -1f
        for (i in 0 until n) {
            val dl = sL[i] - prevL
            val da = sA[i] - prevA
            val db = sB[i] - prevB
            val dSq = dl * dl + da * da + db * db
            if (dSq < minDistSq[i]) minDistSq[i] = dSq
            // Favor perceptually distant AND chromatic points
            val score = minDistSq[i] * (0.4f + sChroma[i] * 4f)
            if (score > farthestScore) {
                farthestScore = score
                farthestIdx = i
            }
        }
        cL[c] = sL[farthestIdx]
        cA[c] = sA[farthestIdx]
        cB[c] = sB[farthestIdx]
    }

    // 8 fast Lloyd iterations in OKLab
    val assign = IntArray(n)
    val sumL = FloatArray(k)
    val sumA = FloatArray(k)
    val sumB = FloatArray(k)
    val counts = IntArray(k)

    repeat(8) {
        sumL.fill(0f)
        sumA.fill(0f)
        sumB.fill(0f)
        counts.fill(0)

        for (i in 0 until n) {
            val l = sL[i]
            val a = sA[i]
            val b = sB[i]
            var bestC = 0
            var bestD = Float.POSITIVE_INFINITY
            for (c in 0 until k) {
                val dl = l - cL[c]
                val da = a - cA[c]
                val db = b - cB[c]
                val d = dl * dl + da * da + db * db
                if (d < bestD) {
                    bestD = d
                    bestC = c
                }
            }
            assign[i] = bestC
            sumL[bestC] += l
            sumA[bestC] += a
            sumB[bestC] += b
            counts[bestC]++
        }
        for (c in 0 until k) {
            if (counts[c] > 0) {
                val inv = 1f / counts[c]
                cL[c] = sumL[c] * inv
                cA[c] = sumA[c] * inv
                cB[c] = sumB[c] * inv
            }
        }
    }

    val hslBuf = FloatArray(3)
    val clusters = buildList {
        for (c in 0 until k) {
            val cnt = counts[c]
            if (cnt <= 0) continue
            val chroma = sqrt(cA[c] * cA[c] + cB[c] * cB[c])
            val color = okLabToSrgb(cL[c], cA[c], cB[c])
            ColorUtils.colorToHSL(color.toArgb(), hslBuf)
            val hueDeg = ((atan2(cB[c].toDouble(), cA[c].toDouble()) * 180.0 / PI).toFloat() + 360f) % 360f
            add(
                OkLabCluster(
                    l = cL[c],
                    a = cA[c],
                    b = cB[c],
                    count = cnt,
                    chroma = chroma,
                    hueDeg = hueDeg,
                    srgb = color,
                    hslHue = hslBuf[0],
                    hslSat = hslBuf[1],
                    hslLight = hslBuf[2]
                )
            )
        }
    }

    val chromatic = clusters.filter { it.chroma >= 0.032f && it.hslSat >= 0.14f }
    if (chromatic.isEmpty()) return null

    // 1. Vibrant Primary Accent: strong chroma + pleasing mid-lightness + healthy coverage
    val vibrantPrimary = chromatic.maxBy { cl ->
        val pop = (cl.count.toFloat() / n.toFloat()).coerceAtLeast(0.015f)
        val lightScore = (1f - abs(cl.l - 0.60f) * 1.15f).coerceAtLeast(0.28f)
        cl.chroma.toDouble().pow(1.65).toFloat() * lightScore * (0.35f + 0.65f * sqrt(pop))
    }

    // 2. Contrasting Tertiary Accent: distinct genuine cover color >= 32° away in OKLab hue
    val distinctSecondary = chromatic
        .filter { cl ->
            val hueDiff = min(abs(cl.hslHue - vibrantPrimary.hslHue), 360f - abs(cl.hslHue - vibrantPrimary.hslHue))
            val dl = cl.l - vibrantPrimary.l
            val da = cl.a - vibrantPrimary.a
            val db = cl.b - vibrantPrimary.b
            val dist = sqrt(dl * dl + da * da + db * db)
            hueDiff >= 32f && dist >= 0.12f
        }
        .maxByOrNull { cl ->
            val pop = (cl.count.toFloat() / n.toFloat()).coerceAtLeast(0.015f)
            cl.chroma * (0.4f + 0.6f * sqrt(pop))
        }

    // 3. Dominant Cover Body (for secondary liquid ribbon)
    val dominantBody = chromatic
        .filter { it !== vibrantPrimary }
        .maxByOrNull { it.count.toFloat() * (0.5f + it.chroma * 3f) }

    val primaryHue = vibrantPrimary.hslHue
    val primarySat = vibrantPrimary.hslSat.coerceIn(0.42f, 0.94f)
    val primarySeed = hslColor(primaryHue, primarySat, vibrantPrimary.hslLight.coerceIn(0.42f, 0.62f))

    val tertiaryHue: Float
    val tertiarySat: Float
    val tertiarySeed: Color
    if (distinctSecondary != null) {
        tertiaryHue = distinctSecondary.hslHue
        tertiarySat = distinctSecondary.hslSat.coerceIn(0.42f, 0.90f)
        tertiarySeed = hslColor(tertiaryHue, tertiarySat, distinctSecondary.hslLight.coerceIn(0.42f, 0.64f))
    } else {
        tertiaryHue = (primaryHue + 48f) % 360f
        tertiarySat = (primarySat * 0.92f).coerceIn(0.44f, 0.86f)
        tertiarySeed = hslColor(tertiaryHue, tertiarySat, 0.54f)
    }

    val secondarySeed = if (dominantBody != null && dominantBody !== distinctSecondary) {
        hslColor(
            hue = dominantBody.hslHue,
            sat = dominantBody.hslSat.coerceIn(0.36f, 0.82f),
            light = dominantBody.hslLight.coerceIn(0.36f, 0.58f)
        )
    } else {
        hslColor(
            hue = (primaryHue + 22f) % 360f,
            sat = (primarySat * 0.78f).coerceIn(0.38f, 0.76f),
            light = 0.48f
        )
    }

    // 4. Deep velvety cover base for dark mode backdrop
    val deepCluster = chromatic.minByOrNull { it.l } ?: vibrantPrimary
    val deepSeed = hslColor(
        hue = deepCluster.hslHue,
        sat = deepCluster.hslSat.coerceIn(0.35f, 0.72f),
        light = 0.14f
    )

    return CoverPalette(
        primarySeed = primarySeed,
        secondarySeed = secondarySeed,
        tertiarySeed = tertiarySeed,
        deepSeed = deepSeed,
        primaryHue = primaryHue,
        primarySaturation = primarySat,
        tertiaryHue = tertiaryHue,
        tertiarySaturation = tertiarySat
    )
}

private fun srgbToLinear(c: Float): Float =
    if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()

private fun linearToSrgb(c: Float): Float {
    val clamped = c.coerceIn(0f, 1f)
    return if (clamped <= 0.0031308f) {
        12.92f * clamped
    } else {
        (1.055 * clamped.toDouble().pow(1.0 / 2.4) - 0.055).toFloat()
    }
}

private fun okLabToSrgb(okL: Float, okA: Float, okB: Float): Color {
    val l_ = okL + 0.3963377774f * okA + 0.2158037573f * okB
    val m_ = okL - 0.1055613458f * okA - 0.0638541728f * okB
    val s_ = okL - 0.0894841775f * okA - 1.2914855480f * okB

    val l = l_ * l_ * l_
    val m = m_ * m_ * m_
    val s = s_ * s_ * s_

    val r = +4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s
    val g = -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s
    val b = -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s

    return Color(
        red = linearToSrgb(r),
        green = linearToSrgb(g),
        blue = linearToSrgb(b)
    )
}

/**
 * Converts OKLab to sRGB while softly scaling chroma inward if needed so exact perceptual
 * lightness and hue are preserved without channel clipping artifacts.
 */
private fun okLabToSrgbInGamut(okL: Float, okA: Float, okB: Float): Color {
    fun inGamut(scale: Float): Boolean {
        val a = okA * scale
        val b = okB * scale
        val l_ = okL + 0.3963377774f * a + 0.2158037573f * b
        val m_ = okL - 0.1055613458f * a - 0.0638541728f * b
        val s_ = okL - 0.0894841775f * a - 1.2914855480f * b
        val l = l_ * l_ * l_
        val m = m_ * m_ * m_
        val s = s_ * s_ * s_
        val r = +4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s
        val g = -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s
        val bl = -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s
        return r in 0f..1f && g in 0f..1f && bl in 0f..1f
    }

    if (inGamut(1f)) return okLabToSrgb(okL, okA, okB)
    var lo = 0f
    var hi = 1f
    repeat(8) {
        val mid = (lo + hi) * 0.5f
        if (inGamut(mid)) lo = mid else hi = mid
    }
    return okLabToSrgb(okL, okA * lo, okB * lo)
}

internal fun decodeTinyBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        fun openStream(): InputStream? = when (uri.scheme) {
            null, "file" -> uri.path?.takeIf { it.isNotBlank() }?.let { File(it).inputStream() }
            else -> context.contentResolver.openInputStream(uri)
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = openStream() ?: return null
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > 64 || bounds.outHeight / sample > 64) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decodeStream = openStream() ?: return null
        decodeStream.use { BitmapFactory.decodeStream(it, null, opts) }
    } catch (_: Exception) {
        null
    }
}
