package com.bspblueprint.aihelper.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.phone.Battery
import com.bspblueprint.aihelper.phone.PhoneNow
import com.bspblueprint.aihelper.phone.StatusNow
import com.bspblueprint.aihelper.phone.StatusTalk
import com.bspblueprint.aihelper.phone.StatusTalk.Ask
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.TimeZone

/** The report about a made-up phone, and the warning above it, as large as a Realme X and a Pixel 9a. */
@RunWith(AndroidJUnit4::class)
class StatusPicturesTest {
    @get:Rule val screen = createComposeRule()
    private val realme = DpSize(360.dp, 780.dp) to 2.5f; private val pixel = DpSize(412.dp, 924.dp) to 2.15f

    @Test fun pictures() {
        val b = Battery.of(9, 100, 3, 0, 2, 312, 3512, "Li-ion", 212, null, null, 3765.0)
        val now = StatusNow(PhoneNow(1_798_113_600_000, TimeZone.getTimeZone("Asia/Kolkata"), false, freeStorage = 20_500_000_000, storage = 128_000_000_000, freeMemory = 2_700_000_000, memory = 7_800_000_000, network = "Wi-Fi", model = "Google Pixel 9a", android = "17"), b, 3_200_000_000, "Tensor G4")
        val estimated = now.copy(battery = Battery.of(80, 100, 2, 1, 2, 312, 3912, "Li-ion", null, null, 2_720_000, 3765.0))
        var phone by mutableStateOf(realme); var text by mutableStateOf(1f); var look by mutableStateOf("light"); var asks by mutableStateOf(setOf(Ask.All)); var tamil by mutableStateOf(false); var oks = 0; var nevers = 0
        screen.setContent {
            CompositionLocalProvider(LocalDensity provides Density(phone.second, text)) {
                AppTheme(look) { key(phone, look, asks, tamil) { Box(Modifier.requiredSize(phone.first).testTag("phone")) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Column {
                        if (Ask.All in asks) LowBatteryBar(9, { oks++ }) { nevers++ }
                        Column(Modifier.padding(12.dp).verticalScroll(rememberScrollState())) { StatusView(StatusTalk.card(asks, if (Ask.All in asks) now else estimated, tamil)!!) }
                    } }
                } } }
            }
        }
        val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "pictures").apply { mkdirs() }
        fun picture(name: String) { screen.waitForIdle(); File(dir, "$name.png").outputStream().use { screen.onNodeWithTag("phone").captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) } }
        for ((n, p, t) in listOf(Triple("realme", realme, 1f), Triple("pixel", pixel, 1f), Triple("large-text", realme, 1.5f))) for (l in listOf("light", "dark")) {
            phone = p; text = t; look = l; tamil = false
            asks = setOf(Ask.All); picture("status-$l-$n-all"); screen.onNodeWithText("Open the phone's battery page").performScrollTo(); picture("status-$l-$n-all-end")
            asks = setOf(Ask.Health); picture("status-$l-$n-health"); tamil = true; picture("status-$l-$n-tamil")
        }
        asks = setOf(Ask.All); tamil = false; screen.waitForIdle()
        screen.onNodeWithText("OK").performClick(); screen.onNodeWithText("Don't remind me").performClick(); assertEquals(1 to 1, oks to nevers)
    }
}
