package com.byteflipper.everbook.ui.licenses

import android.app.Application
import com.mikepenz.aboutlibraries.Libs
import com.byteflipper.everbook.R
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LicensesTest {
    @Test
    fun bundledCatalogLoadsWithLicenseTexts() {
        val json = RuntimeEnvironment.getApplication().resources.openRawResource(R.raw.aboutlibraries)
            .bufferedReader().use { it.readText() }
        val libraries = Libs.Builder().withJson(json).build().libraries
        val entries = JSONObject(json).getJSONArray("libraries")
        val ids = (0 until entries.length()).map { entries.getJSONObject(it).getString("uniqueId") }

        assertEquals(ids.sorted(), libraries.map { it.uniqueId }.sorted())
        assertTrue(libraries.any { library ->
            library.licenses.any { !it.licenseContent.isNullOrBlank() }
        })
    }
}
