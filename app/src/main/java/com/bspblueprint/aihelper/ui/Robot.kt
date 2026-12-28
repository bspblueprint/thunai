package com.bspblueprint.aihelper.ui

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay
import kotlin.math.min

/** The face to draw now, as it moves in [mood]. Read it only while drawing: a new face then draws the character again and nothing else. [still] is a picture that doesn't move. [greets] waves hello at first. */
@Composable
private fun faces(mood: Mood, level: () -> Float, still: Face?, feeling: Feeling, lively: Boolean, greets: Boolean = false): () -> Face {
    val now by rememberUpdatedState(mood)
    val loud by rememberUpdatedState(level)
    val felt by rememberUpdatedState(feeling)
    val full by rememberUpdatedState(lively)
    var face by remember { mutableStateOf(still ?: Moves.face(mood, 0, 0f, feeling, lively)) }
    val born = remember { clock() }
    val moving = still == null && animationsOn()
    if (moving) LaunchedEffect(Unit) {
        var last = now; var lastFelt = felt; var from = face; var began = clock(); var turned = began; var changing = false
        while (true) {
            val m = now
            // a wave when it first shows, unless there is already something to show
            val shows = if (greets && felt == Feeling.None && (m == Mood.Idle || m == Mood.Attentive) && clock() - born < Moves.HELLO) Feeling.Hello else felt
            if (m != last || shows != lastFelt) {
                if (m != last) began = clock()
                last = m; lastFelt = shows; from = face; turned = clock(); changing = true
            }
            val ms = clock() - began
            val since = clock() - turned
            changing = changing && since < Moves.CHANGE
            val to = Moves.face(m, ms, (loud() * 10f).coerceIn(0f, 1f), shows, full)
            val next = if (changing) from.towards(to, since.toFloat() / Moves.CHANGE) else to
            // waits for the screen, so it stops when the app isn't on it; nothing is asked of the screen while the face stays the same
            if (next != face) { withFrameNanos {}; face = next }
            delay(if (changing) Moves.CHANGE_STEP else Moves.step(m))
        }
    }
    val shown = still ?: if (moving) null else Moves.face(mood, 0, 0f, feeling, lively)
    return { shown ?: face }
}

/** The character of the live chat. [still] is a picture of it that doesn't move. */
@Composable
fun LiveCharacter(
    who: Puppet, mood: Mood, level: () -> Float, modifier: Modifier = Modifier, still: Face? = null,
    feeling: Feeling = Feeling.None, lively: Boolean = true, greets: Boolean = false,
) {
    val face = faces(mood, level, still, feeling, lively, greets && lively)
    val colors = colors()
    // the face is read only while drawing, and the picture is a layer of its own: a new face draws this part of the screen again and nothing else
    Canvas(modifier.graphicsLayer()) {
        val s = min(size.width / WIDTH, size.height / HEIGHT)
        withTransform({ translate((size.width - WIDTH * s) / 2, (size.height - HEIGHT * s) / 2); scale(s, s, Offset.Zero) }) {
            character(who, face(), colors)
        }
    }
}

/** Only the robot's head: Thunai's mark in the chat. It looks around while it writes, and otherwise is a plain picture. */
@Composable
fun RobotHead(size: Dp, busy: Boolean = false) {
    var face by remember { mutableStateOf(Face()) }
    if (busy && animationsOn()) LaunchedEffect(Unit) {
        try {
            while (true) for (f in WRITING) { withFrameNanos {}; face = f; delay(450) }
        } finally { face = Face() }
    }
    HeadOnly(Puppet.Robot, size) { face }
}

/** A character's head with the moods of the live chat, for the bubble over other apps and the list to pick from. */
@Composable
fun TalkingHead(who: Puppet, mood: Mood, level: () -> Float, size: Dp, still: Face? = null, feeling: Feeling = Feeling.None, lively: Boolean = true) =
    HeadOnly(who, size, faces(mood, level, still, feeling, lively))

@Composable
private fun HeadOnly(who: Puppet, size: Dp, face: () -> Face) {
    val colors = colors()
    val small = size.value < 28
    Canvas(Modifier.size(size).graphicsLayer()) {
        // the antenna, the whiskers and the like are too thin to be seen in a very small picture
        headOnly(who, face(), colors, this.size.minDimension, small)
    }
}

@Composable
private fun colors(): Colors {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accent = MaterialTheme.colorScheme.primary
    return remember(dark, accent) { Colors(dark, accent) }
}

private val WRITING = listOf(Face(lookX = -0.8f, lookY = 0.4f), Face(lookY = 0.4f), Face(lookX = 0.8f, lookY = 0.4f), Face(lookY = 0.4f, open = 0f))

private const val WIDTH = 200f
private const val HEIGHT = 220f

private fun clock() = android.os.SystemClock.uptimeMillis()

/** False when animations are switched off in the phone's settings. */
@Composable
private fun animationsOn(): Boolean {
    val context = LocalContext.current
    return remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}
