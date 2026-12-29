package com.bspblueprint.aihelper.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bspblueprint.aihelper.web.TableCard

/** A longer table is shown in part, until the rest is asked for. */
private const val SHOWN_AT_ONCE = 36
private const val SHOWN_OF_A_LONG_ONE = 24

/** A table under an answer. The first row names the columns; the last one is set to the right, or all but the first when they are figures. */
@Composable
internal fun TableView(table: TableCard, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    var all by rememberSaveable { mutableStateOf(false) }
    val body = if (table.total) table.rows.dropLast(1) else table.rows
    val long = body.size > SHOWN_AT_ONCE
    Surface(modifier.fillMaxWidth().testTag("table"), color = colors.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
        BoxWithConstraints(Modifier.padding(14.dp)) {
            // more than four columns don't fit on a phone: they are scrolled sideways
            val wide = table.columns.size > 4
            Column((if (wide) Modifier.horizontalScroll(rememberScrollState()).width(maxOf(maxWidth, 96.dp * table.columns.size)) else Modifier), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                @Composable fun line(cells: List<String>, head: Boolean, bold: Boolean = false) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cells.forEachIndexed { i, cell ->
                        Text(cell, Modifier.weight(table.widths.getOrElse(i) { 1f }), style = if (head) type.labelMedium else type.bodySmall, fontWeight = if (bold) FontWeight.Bold else null,
                            color = if (head) colors.onSurfaceVariant else colors.onSurface, textAlign = if (i > 0 && (table.figures || i == cells.lastIndex && !table.words)) TextAlign.End else TextAlign.Start)
                    }
                }
                line(table.columns, true)
                (if (long && !all) body.take(SHOWN_OF_A_LONG_ONE) else body).forEach { HorizontalDivider(color = colors.outlineVariant); line(it, false) }
                if (long) Text(if (all) "Show fewer rows" else "Show all ${body.size} rows", Modifier.fillMaxWidth().clickable { all = !all }.padding(vertical = 8.dp), style = type.labelLarge, color = colors.primary, textAlign = TextAlign.Center)
                if (table.total) table.rows.lastOrNull()?.let { HorizontalDivider(color = colors.outline); line(it, false, bold = true) }
                if (table.from.isNotEmpty()) Text(table.from, style = type.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}
