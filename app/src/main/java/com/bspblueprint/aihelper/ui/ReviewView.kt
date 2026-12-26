package com.bspblueprint.aihelper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bspblueprint.aihelper.web.ReviewCard

/** What someone owns: what it is worth, where the money is, and a verdict for each holding with its reason. What was looked at opens with a tap. */
@Composable
internal fun ReviewView(card: ReviewCard, modifier: Modifier = Modifier, open: Boolean = false) {
    val colors = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val light = colors.background.luminance() > 0.5f
    val good = if (light) Color(0xFF1B7A3D) else Color(0xFF79D29A); val careful = if (light) Color(0xFF8A5300) else Color(0xFFF2BE6A)
    Surface(modifier.fillMaxWidth(), color = colors.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column {
                Text(card.title, style = type.titleMedium)
                if (card.prices.isNotEmpty()) Text(card.prices, style = type.labelSmall, color = colors.onSurfaceVariant)
            }
            card.totals.forEachIndexed { i, (what, much) ->
                Row(Modifier.fillMaxWidth()) { Text(what, Modifier.weight(1f).padding(end = 12.dp), style = type.bodyMedium, color = colors.onSurfaceVariant); Text(much, style = type.bodyLarge, fontWeight = FontWeight.Medium, color = if (i == card.totals.lastIndex && card.up != null) (if (card.up) good else colors.error) else colors.onSurface) }
            }
            card.lines.forEach { l -> HorizontalDivider(color = colors.outlineVariant); HoldingView(l, good, careful, open) }
            card.splits.forEach { (title, parts) -> HorizontalDivider(color = colors.outlineVariant); SplitView(title, parts) }
            card.points.forEach { (title, all) ->
                HorizontalDivider(color = colors.outlineVariant)
                Text(title, style = type.titleSmall)
                all.forEach { Text("$it.", style = type.bodyMedium) }
            }
            HorizontalDivider(color = colors.outlineVariant)
            card.notes.forEach { Text(it, style = type.labelSmall, color = colors.onSurfaceVariant) }
            Text("${card.from}.", style = type.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun HoldingView(l: ReviewCard.Row, good: Color, careful: Color, open: Boolean) {
    val colors = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    var more by remember { mutableStateOf(open) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            Column(Modifier.weight(1f).padding(end = 12.dp)) { Text(l.name, style = type.bodyLarge, fontWeight = FontWeight.Medium); Text(l.held, style = type.bodySmall, color = colors.onSurfaceVariant) }
            Column(horizontalAlignment = androidx.compose.ui.Alignment.End) { Text(l.value, style = type.titleMedium, textAlign = TextAlign.End); if (l.gain.isNotEmpty()) Text(l.gain, style = type.bodySmall, color = if (l.up == false) colors.error else good) }
        }
        // the words say it, the colour only helps to find it
        val color = when (l.verdict) { "Review first" -> colors.error; "Watch" -> careful; "Fine" -> good; else -> colors.onSurfaceVariant }
        Text(l.verdict, style = type.labelLarge, color = color)
        (if (more) l.why else l.why.take(1)).forEach { Text("$it.", style = type.bodyMedium) }
        if (more) l.facts.forEach { (what, seen) -> Column { Text(what, style = type.labelMedium, color = colors.onSurfaceVariant); Text("$seen.", style = type.bodyMedium) } }
        More(if (more) "Show less" else if (l.why.size > 1) "${l.why.size - 1} more ${if (l.why.size == 2) "reason" else "reasons"}, and what I looked at" else "What I looked at") { more = !more }
    }
}

/** Parts of a whole as bars under each other, each with its name and percent. */
@Composable
private fun SplitView(title: String, parts: List<Pair<String, Int>>) {
    val colors = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val most = maxOf(1, parts.maxOf { it.second })
    Text(title, style = type.titleSmall)
    parts.forEach { (name, much) ->
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row { Text(name, Modifier.weight(1f).padding(end = 12.dp), style = type.bodyMedium); Text("$much%", style = type.bodyMedium, fontWeight = FontWeight.Medium) }
            Box(Modifier.fillMaxWidth().height(6.dp).clip(MaterialTheme.shapes.small).background(colors.surfaceContainerHighest)) { Box(Modifier.fillMaxWidth(much.toFloat() / most).height(6.dp).clip(MaterialTheme.shapes.small).background(colors.primary)) }
        }
    }
}
