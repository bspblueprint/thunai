package com.bspblueprint.aihelper.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.maths.Tutor
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Explanations of maths problems on a small screen: fractions as fractions, with large letters too. */
@RunWith(AndroidJUnit4::class)
class MathPicturesTest {
    @get:Rule val screen = createComposeRule()

    @Test fun stepsCanBeReadOnASmallScreen() {
        val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "pictures").apply { mkdirs() }
        val texts = listOf(Tutor.solve("Solve x/3 + (x + 2)/4 = 5")!!.text(), Tutor.solve("ரூ.5000க்கு ஆண்டுக்கு 8% வீதம் 2 ஆண்டுகளுக்கு தனிவட்டி காண்க.")!!.text())
        var look by mutableStateOf("light"); var size by mutableStateOf(1f); var text by mutableStateOf(texts[0])
        screen.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, size)) {
                AppTheme(look) { Surface(Modifier.requiredSize(360.dp, 700.dp).testTag("phone"), color = MaterialTheme.colorScheme.background) { Column(Modifier.requiredWidth(360.dp).padding(14.dp), Arrangement.spacedBy(8.dp)) { MathView(text) } } }
            }
        }
        for ((l, z, t) in listOf(Triple("light", 1f, 0), Triple("dark", 1.3f, 0), Triple("light", 1f, 1))) {
            look = l; size = z; text = texts[t]; screen.waitForIdle()
            File(dir, "$l-maths-$t-${(z * 100).toInt()}.png").outputStream().use { screen.onNodeWithTag("phone").captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        // with larger letters a fraction grows as they do, and no more
        fun wide(): Float { screen.waitForIdle(); return screen.onAllNodesWithTag("fraction", useUnmergedTree = true)[1].getUnclippedBoundsInRoot().run { (right - left).value } }
        text = texts[0]; size = 1f; val usual = wide(); size = 1.3f; val large = wide()
        assertTrue("$usual to $large", large / usual in 1.1f..1.4f)
        // the line with the fractions is higher than one line of text
        text = texts[0]; size = 1f; screen.waitForIdle()
        val given = screen.onNodeWithText("Given:", substring = true).getUnclippedBoundsInRoot().run { bottom - top }
        assertTrue("$given", given > 34.dp)
        assertTrue("on one screen", screen.onNodeWithTag("maths").getUnclippedBoundsInRoot().run { bottom - top } < 690.dp)
    }
}
