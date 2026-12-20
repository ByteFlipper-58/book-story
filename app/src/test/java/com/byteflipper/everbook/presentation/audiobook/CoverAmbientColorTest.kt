package com.byteflipper.everbook.presentation.audiobook

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class CoverAmbientColorTest {

    @Test
    fun extractsDistinctPrimaryAndTertiaryHuesFromDualColorCover() {
        // 70% vivid ocean blue + 30% warm gold
        val pixels = IntArray(400) { idx ->
            if (idx < 280) AndroidColor.rgb(18, 122, 224) else AndroidColor.rgb(235, 178, 32)
        }
        val palette = extractCoverPaletteFromPixels(pixels)
        assertNotNull(palette)
        palette!!
        assertTrue("Expected blue primary hue (~210), got ${palette.primaryHue}", palette.primaryHue in 190f..230f)
        assertTrue("Expected gold tertiary hue (~43), got ${palette.tertiaryHue}", palette.tertiaryHue in 25f..65f)
    }

    @Test
    fun picksStrikingAccentOverLargeNeutralDarkBackground() {
        // 80% moody charcoal background + 20% striking crimson accent
        val pixels = IntArray(500) { idx ->
            if (idx < 400) AndroidColor.rgb(28, 30, 34) else AndroidColor.rgb(220, 38, 62)
        }
        val palette = extractCoverPaletteFromPixels(pixels)
        assertNotNull(palette)
        palette!!
        assertTrue(
            "Expected crimson primary hue (~352 or ~0..20), got ${palette.primaryHue}",
            palette.primaryHue <= 20f || palette.primaryHue >= 335f
        )
    }

    @Test
    fun grayscaleCoverReturnsNullToFallBackToAppTheme() {
        val pixels = IntArray(200) { idx ->
            val v = (idx * 255) / 200
            AndroidColor.rgb(v, v, v)
        }
        assertNull(extractCoverPaletteFromPixels(pixels))
    }

    @Test
    fun decodesTinyBitmapFromFileUriAndBarePathUri() {
        val context = RuntimeEnvironment.getApplication()
        val tempFile = File.createTempFile("everbook_cover_test_", ".png", context.cacheDir)
        try {
            val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(AndroidColor.rgb(220, 64, 48))
            FileOutputStream(tempFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bmp.recycle()

            val fromFileUri = extractCoverPalette(context, Uri.fromFile(tempFile))
            assertNotNull("Expected palette for file:// URI", fromFileUri)
            assertTrue(fromFileUri!!.primaryHue <= 25f || fromFileUri.primaryHue >= 340f)

            val barePathUri = Uri.Builder().path(tempFile.absolutePath).build()
            val fromBarePath = extractCoverPalette(context, barePathUri)
            assertNotNull("Expected palette for bare path URI (scheme == null)", fromBarePath)
            assertTrue(fromBarePath!!.primaryHue <= 25f || fromBarePath.primaryHue >= 340f)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun builtColorSchemesMaintainReadableContrastInLightAndDarkModes() {
        val samplePixels = listOf(
            IntArray(100) { AndroidColor.rgb(240, 215, 30) }, // bright yellow
            IntArray(100) { AndroidColor.rgb(24, 96, 224) },  // deep royal blue
            IntArray(100) { AndroidColor.rgb(28, 168, 92) },  // vivid emerald
            IntArray(100) { AndroidColor.rgb(212, 48, 72) }   // crimson
        )

        for (pixels in samplePixels) {
            val palette = extractCoverPaletteFromPixels(pixels)!!
            val dark = buildCoverColorScheme(darkColorScheme(), palette)
            val light = buildCoverColorScheme(lightColorScheme(), palette)

            assertTrue(
                "Dark onPrimary contrast too low",
                ColorUtils.calculateContrast(dark.onPrimary.toArgb(), dark.primary.toArgb()) >= 4.5
            )
            assertTrue(
                "Dark primary vs surfaceContainerHigh contrast too low",
                ColorUtils.calculateContrast(dark.primary.toArgb(), dark.surfaceContainerHigh.toArgb()) >= 4.5
            )
            assertTrue(
                "Light onPrimary contrast too low",
                ColorUtils.calculateContrast(light.onPrimary.toArgb(), light.primary.toArgb()) >= 4.5
            )
            assertTrue(
                "Light onPrimaryContainer contrast too low",
                ColorUtils.calculateContrast(light.onPrimaryContainer.toArgb(), light.primaryContainer.toArgb()) >= 4.5
            )
        }
    }

    @Test
    fun backdropColorsAreDesaturatedAndDarkenedEvenForNeonCoversAndFallback() {
        val neonCovers = listOf(
            IntArray(100) { AndroidColor.rgb(255, 245, 20) },  // blinding neon yellow
            IntArray(100) { AndroidColor.rgb(20, 245, 255) },  // bright neon cyan
            IntArray(100) { AndroidColor.rgb(255, 40, 180) },  // hot neon magenta
            IntArray(100) { AndroidColor.rgb(50, 245, 50) }    // vivid lime green
        )
        val palettes: List<CoverPalette?> = neonCovers.map { extractCoverPaletteFromPixels(it) } + listOf(null)
        val hsl = FloatArray(3)
        val darkBase = darkColorScheme()
        val lightBase = lightColorScheme()

        for (palette in palettes) {
            val darkBackdrop = prepareBackdropColors(palette, darkBase, isDark = true)
            assertTrue("Dark base too bright: ${darkBackdrop.base.luminance()}", darkBackdrop.base.luminance() <= 0.025f)
            for (c in listOf(darkBackdrop.primary, darkBackdrop.secondary, darkBackdrop.tertiary)) {
                assertTrue("Dark backdrop plume too bright: ${c.luminance()}", c.luminance() <= 0.11f)
                ColorUtils.colorToHSL(c.toArgb(), hsl)
                assertTrue("Dark backdrop plume too saturated: ${hsl[1]}", hsl[1] <= 0.65f)
            }
            assertTrue(
                "Dark backdrop primary should still stand out from deep base for motion",
                darkBackdrop.primary.luminance() > darkBackdrop.base.luminance()
            )

            val lightBackdrop = prepareBackdropColors(palette, lightBase, isDark = false)
            for (c in listOf(lightBackdrop.primary, lightBackdrop.secondary, lightBackdrop.tertiary)) {
                assertTrue("Light backdrop plume outside calm range: ${c.luminance()}", c.luminance() in 0.20f..0.62f)
                ColorUtils.colorToHSL(c.toArgb(), hsl)
                assertTrue("Light backdrop plume too saturated: ${hsl[1]}", hsl[1] <= 0.55f)
            }
        }
    }
}
