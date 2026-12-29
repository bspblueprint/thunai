package com.bspblueprint.aihelper.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.daily.TableTalk
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** A loan month by month, and a table that the model wrote, on a small screen. The amounts are made up. */
@RunWith(AndroidJUnit4::class)
class TablePicturesTest {
    @get:Rule val screen = createComposeRule()

    private fun shown(q: String) = TableTalk.step(q) as TableTalk.Step.Show

    @Test fun tablesAreDrawn() {
        val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "pictures").apply { mkdirs() }
        val loan = shown("loan balance 6,00,000 at 9% with EMI 25,000, month by month till closure")
        val tamil = shown("6 லட்சம் கடன் 9% வட்டி 25000 EMI அட்டவணை")
        val long = shown("show the repayment schedule for a loan of 30 lakh at 8.5% for 20 years")
        val written = "Here they are:\n\n| Bus | Wires | A tool for it |\n|---|---|---|\n| I2C | 2 | `i2cdetect` |\n| SPI | 4 | `spidev_test` |\n| UART | 2 | `picocom` |"
        var look by mutableStateOf("light"); var size by mutableStateOf(1f); var which by mutableStateOf(0)
        screen.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, size)) {
                AppTheme(look) {
                    Surface(Modifier.requiredSize(360.dp, 760.dp).testTag("phone"), color = MaterialTheme.colorScheme.background) {
                        Column(Modifier.requiredWidth(360.dp).verticalScroll(rememberScrollState()).padding(14.dp), Arrangement.spacedBy(8.dp)) {
                            key(which) {
                                if (which == 3) Rich(written)
                                else listOf(loan, tamil, long)[which].let { Text(it.text, style = MaterialTheme.typography.bodyLarge); TableView(it.table) }
                            }
                        }
                    }
                }
            }
        }
        fun picture(name: String) {
            screen.waitForIdle()
            File(dir, "$name.png").outputStream().use { screen.onNodeWithTag("phone").captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        picture("table-loan-light")
        look = "dark"; picture("table-loan-dark")
        look = "light"; size = 1.3f; picture("table-loan-large-letters")
        size = 1f; which = 1; picture("table-loan-tamil")
        which = 3; picture("table-written-by-the-model")
        which = 2; screen.waitForIdle()
        screen.onNodeWithText("Show all 240 rows").performScrollTo().performClick()
        screen.waitForIdle()
        screen.onNodeWithText("Show fewer rows").assertExists()
    }
}
