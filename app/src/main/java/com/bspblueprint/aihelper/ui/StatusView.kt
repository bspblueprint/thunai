package com.bspblueprint.aihelper.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bspblueprint.aihelper.phone.StatusCard

/** What the phone told about itself, under the answer: a bar for what is full or used, and each number in a line of its own. */
@Composable
internal fun StatusView(card: StatusCard, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val context = LocalContext.current
    Surface(modifier.fillMaxWidth(), color = colors.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            card.parts.forEachIndexed { i, p ->
                if (i > 0) HorizontalDivider(color = colors.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(p.title, Modifier.semantics { heading() }, style = type.titleMedium)
                    // the number stands in the lines under it
                    p.bar?.let { LinearProgressIndicator(progress = { it.coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(8.dp).clearAndSetSemantics {}, color = if (p.low) colors.error else colors.primary, trackColor = colors.surfaceVariant, strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {}) }
                    p.rows.forEach { (what, value) ->
                        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                            Text(what, Modifier.weight(1f).padding(end = 12.dp), style = type.bodyMedium, color = colors.onSurfaceVariant)
                            Text(value, Modifier.widthIn(max = 190.dp), style = type.bodyMedium, fontWeight = FontWeight.Medium, textAlign = TextAlign.End)
                        }
                    }
                    if (p.note.isNotEmpty()) Text(p.note, style = type.bodySmall, color = colors.onSurfaceVariant)
                }
            }
            card.batteryPage?.let { More(it) { openBatteryPage(context) } }
        }
    }
}

/** Android's page about the battery. On a Pixel 8a and later "Battery health" is one tap from there. */
private fun openBatteryPage(context: Context) {
    for (page in listOf(Intent.ACTION_POWER_USAGE_SUMMARY, Settings.ACTION_BATTERY_SAVER_SETTINGS, Settings.ACTION_SETTINGS))
        if (runCatching { context.startActivity(Intent(page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    Toast.makeText(context, "Open the phone's settings, then Battery.", Toast.LENGTH_LONG).show()
}

/** At the top of every page while the battery is low. It goes by itself when the phone charges. */
@Composable
internal fun LowBatteryBar(level: Int, onOk: () -> Unit, onNever: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), color = colors.errorContainer, contentColor = colors.onErrorContainer, shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp)) {
            Text("Battery is at $level%. Please charge your phone.", Modifier.padding(end = 8.dp), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Row(Modifier.align(Alignment.End)) {
                TextButton(onClick = onNever) { Text("Don't remind me", color = colors.onErrorContainer) }
                TextButton(onClick = onOk) { Text("OK", color = colors.onErrorContainer) }
            }
        }
    }
}
