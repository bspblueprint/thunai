package com.bspblueprint.aihelper.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.AiApp
import com.bspblueprint.aihelper.Hub
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The characters of the live chat and their page of Settings, with pictures of them. */
@RunWith(AndroidJUnit4::class)
class CharacterPicturesTest {
    @get:Rule val screen = createComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()

    private fun picture(name: String) {
        screen.waitForIdle()
        val dir = File(inst.targetContext.filesDir, "pictures").apply { mkdirs() }
        File(dir, "character-$name.png").outputStream().use { screen.onNodeWithTag("phone").captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** A Realme X is 360 by 780 dp; drawn denser than it is, so that it fits on the test phone. */
    private fun show(text: () -> Float, look: () -> String, content: @androidx.compose.runtime.Composable () -> Unit) = screen.setContent {
        CompositionLocalProvider(LocalDensity provides Density(2.5f, text())) {
            AppTheme(look()) { Surface(Modifier.requiredSize(360.dp, 780.dp).testTag("phone"), color = MaterialTheme.colorScheme.background) { content() } }
        }
    }

    @Test fun eachInTheLiveChat() {
        var look by mutableStateOf("light"); var who by mutableStateOf(Puppet.Robot); var shown by mutableStateOf(0)
        // the face of each moment, held still
        val moments = listOf(
            Triple("listening", Hub.CallPhase.Listening, Moves.face(Mood.Attentive, 0, 0.7f)),
            Triple("happy", Hub.CallPhase.Speaking, Moves.face(Mood.Speaking, 900, 0f, Feeling.Happy)),
            Triple("sorry", Hub.CallPhase.Speaking, Moves.face(Mood.Speaking, 180, 0f, Feeling.Sorry)),
        )
        show({ 1f }, { look }) {
            key(who, look, shown) { CallView(moments[shown].second, "Thank you", "You're welcome.", { 0f }, {}, {}, moments[shown].third, who = who) }
        }
        for (l in listOf("light", "dark")) for (p in Puppet.entries) for (i in moments.indices) {
            look = l; who = p; shown = i
            picture("$l-${p.id}-${moments[i].first}")
        }
    }

    @Test fun oneCanBePickedInSettings() {
        var look by mutableStateOf("light"); var text by mutableStateOf(1f)
        var picked by mutableStateOf(Puppet.Robot); var lively by mutableStateOf(true)
        show({ text }, { look }) {
            Column(Modifier.verticalScroll(rememberScrollState())) { CharacterChoices(picked, { picked = it }, lively, { lively = it }) }
        }
        for ((l, t) in listOf("light" to 1f, "dark" to 1f, "light" to 1.5f)) { look = l; text = t; picture("settings-$l-$t") }
        text = 1f
        for (p in Puppet.entries.reversed()) {
            screen.onNodeWithText(p.title).performScrollTo().performClick()
            screen.runOnIdle { assertEquals(p, picked) }
        }
        // a tap on the large picture shows the next expression
        screen.onNodeWithText("Resting").performScrollTo().performClick()
        screen.onNodeWithText("Listening").assertExists()
        screen.onNodeWithText("Show feelings").performScrollTo().performClick()
        screen.runOnIdle { assertEquals(false, lively) }
    }

    /** What is picked is kept for the next start of the app. */
    @Test fun thePickIsKept() {
        val hub = (inst.targetContext.applicationContext as AiApp).hub
        val before = hub.character; val was = hub.lively
        inst.runOnMainSync { hub.chooseCharacter(Puppet.Parrot); hub.chooseLively(false) }
        val store = com.bspblueprint.aihelper.Store(inst.targetContext)
        assertEquals("parrot", store.character); assertEquals(false, store.lively)
        inst.runOnMainSync { hub.chooseCharacter(before); hub.chooseLively(was) }
    }

    @Test fun theNameShownIsThePicked() {
        var who by mutableStateOf(Puppet.Robot)
        show({ 1f }, { "light" }) { CharacterChoices(who, { who = it }, true, {}) }
        for (p in Puppet.entries) { who = p; screen.waitForIdle(); screen.onNodeWithContentDescription(p.title).assertExists() }
    }
}
