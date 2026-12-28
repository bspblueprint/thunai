package com.bspblueprint.aihelper.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.voice.GoogleWay
import com.bspblueprint.aihelper.voice.Packs
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** "Who hears you" in Settings, as large as a Realme X and a Pixel 9a. */
@RunWith(AndroidJUnit4::class)
class GooglePicturesTest {
    @get:Rule val screen = createComposeRule()

    @Test fun pictures() {
        class Case(val name: String, val way: GoogleWay, val on: Boolean, val packs: Packs?, val getting: Int?, val last: String?)
        val cases = listOf(
            Case("online", GoogleWay.Online, true, null, null, "Google heard you, 0.4 seconds after you stopped"),
            Case("online-off", GoogleWay.Online, false, null, null, null),
            Case("phone", GoogleWay.OnPhone, true, Packs(listOf("en-US"), listOf("en-IN", "en-US")), null, "Google heard you, 0.5 seconds after you stopped"),
            Case("phone-missing", GoogleWay.OnPhone, true, Packs(emptyList(), listOf("en-IN")), null, "Thunai's own engine heard you. Google: the language isn't on this phone"),
            Case("could-go-out", GoogleWay.None, true, null, null, null),
            Case("phone-getting", GoogleWay.OnPhone, true, Packs(emptyList(), listOf("en-IN")), 40, null),
        )
        val realme = DpSize(360.dp, 780.dp) to 2.5f; val pixel = DpSize(412.dp, 924.dp) to 2.15f
        var case by mutableStateOf(cases[0]); var look by mutableStateOf("light"); var text by mutableStateOf(1f); val picked = mutableListOf<Any>()
        screen.setContent {
            val phone = if (case.way == GoogleWay.Online) realme else pixel
            CompositionLocalProvider(LocalDensity provides Density(phone.second, text)) {
                AppTheme(look) { key(case, look) { Box(Modifier.requiredSize(phone.first).testTag("phone")) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), Arrangement.spacedBy(16.dp)) {
                        GoogleSection(case.way, case.on, case.packs, false, case.getting, case.last, case.way == GoogleWay.None, { picked += it }) { picked += "get" }
                    } }
                } } }
            }
        }
        val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "pictures").apply { mkdirs() }
        for (c in cases) for ((l, t) in listOf("light" to 1f, "dark" to 1f, "light" to 1.5f)) {
            case = c; look = l; text = t; screen.waitForIdle()
            File(dir, "google-${c.name}-$l${if (t > 1) "-large-text" else ""}.png").outputStream().use { screen.onNodeWithTag("phone").captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        case = cases[2]; text = 1f; screen.waitForIdle()
        screen.onNodeWithText("Only Thunai's own").performClick(); screen.onNodeWithText("Google for English, Thunai for Tamil").performClick(); screen.onNodeWithContentDescription("Download Google's English").performClick()
        assertEquals(listOf(false, true, "get"), picked)
    }
}
