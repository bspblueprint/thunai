package com.bspblueprint.aihelper.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bspblueprint.aihelper.web.PlanCard

/** What to buy with an amount of money, and why. What speaks for each company opens with a tap, and so do the companies that weren't chosen. */
@Composable
internal fun PlanView(card: PlanCard, modifier: Modifier = Modifier, open: Boolean = false) {
    val colors = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    val good = if (colors.background.luminance() > 0.5f) Color(0xFF1B7A3D) else Color(0xFF79D29A)
    var rest by remember { mutableStateOf(open) }
    Surface(modifier.fillMaxWidth(), color = colors.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column {
                Text(card.title, style = type.titleMedium)
                if (card.prices.isNotEmpty()) Text(card.prices, style = type.labelSmall, color = colors.onSurfaceVariant)
            }
            card.picks.forEach { p -> HorizontalDivider(color = colors.outlineVariant); PickView(p, good, open) }
            if (card.totals.isNotEmpty()) {
                HorizontalDivider(color = colors.outlineVariant)
                card.totals.forEach { (what, much) -> Row(Modifier.fillMaxWidth()) { Text(what, Modifier.weight(1f).padding(end = 12.dp), style = type.bodyMedium, color = colors.onSurfaceVariant); Text(much, style = type.bodyLarge, fontWeight = FontWeight.Medium) } }
            }
            if (card.wait.isNotEmpty()) { HorizontalDivider(color = colors.outlineVariant); Others("Good, but wait for the price", card.wait) }
            if (card.out.isNotEmpty()) {
                if (rest) { HorizontalDivider(color = colors.outlineVariant); Others("Not chosen", card.out) }
                More(if (rest) "Show less" else "Why the others weren't chosen") { rest = !rest }
            }
            card.notes.forEach { Text(it, style = type.labelSmall, color = colors.onSurfaceVariant) }
            Text("${card.from}.", style = type.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun More(text: String, onClick: () -> Unit) = Text(text, Modifier.clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(vertical = 10.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

@Composable
private fun Others(title: String, all: List<Pair<String, String>>) {
    val type = MaterialTheme.typography
    Text(title, style = type.titleSmall)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { all.forEach { (name, why) -> Column { Text(name, style = type.bodyMedium, fontWeight = FontWeight.Medium); Text(why, style = type.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } } }
}

@Composable
private fun PickView(p: PlanCard.Row, good: Color, open: Boolean) {
    val colors = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    var more by remember { mutableStateOf(open) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row {
            Column(Modifier.weight(1f).padding(end = 12.dp)) { Text(p.name, style = type.bodyLarge, fontWeight = FontWeight.Medium); if (p.buy.isNotEmpty()) Text(p.buy, style = type.bodySmall, color = colors.onSurfaceVariant) }
            Text(p.cost, style = type.titleMedium, textAlign = TextAlign.End)
        }
        Text("${p.call}: ${p.why.replaceFirstChar { if (p.why.startsWith("P/E")) it else it.lowercaseChar() }}", style = type.bodyMedium, color = if (p.call == "Buy now") good else colors.onSurface)
        if (more) {
            p.good.forEach { Sign("✓", "Good", good, it) }
            p.watch.forEach { Sign("!", "To watch", colors.error, it) }
            Text("By known investors' ways of thinking", Modifier.padding(top = 4.dp), style = type.labelMedium, color = colors.onSurfaceVariant)
            p.ways.forEach { (who, mark, why) -> Sign(if (mark == "+") "✓" else if (mark == "-") "✗" else "~", if (mark == "+") "Yes" else if (mark == "-") "No" else "Maybe", if (mark == "+") good else if (mark == "-") colors.error else colors.onSurfaceVariant, "$who: $why") }
        }
        More(if (more) "Show less" else "Why this company") { more = !more }
    }
}

@Composable
private fun Sign(sign: String, said: String, color: Color, text: String) = Row {
    Text(sign, Modifier.width(22.dp).semantics { contentDescription = said }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = color)
    Text(text, style = MaterialTheme.typography.bodyMedium)
}
