package com.bspblueprint.aihelper.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bspblueprint.aihelper.web.TableCard

/** A table under an answer. The first row names the columns; the last one is set to the right. */
@Composable
internal fun TableView(table: TableCard, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    Surface(modifier.fillMaxWidth(), color = colors.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            @Composable fun line(cells: List<String>, head: Boolean) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                cells.forEachIndexed { i, cell ->
                    Text(cell, Modifier.weight(table.widths.getOrElse(i) { 1f }), style = if (head) type.labelMedium else type.bodySmall,
                        color = if (head) colors.onSurfaceVariant else colors.onSurface, textAlign = if (i == cells.lastIndex && i > 0) TextAlign.End else TextAlign.Start)
                }
            }
            line(table.columns, true)
            table.rows.forEach { HorizontalDivider(color = colors.outlineVariant); line(it, false) }
            if (table.from.isNotEmpty()) Text(table.from, style = type.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}
