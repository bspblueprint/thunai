package com.bspblueprint.aihelper.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bspblueprint.aihelper.maths.MathParts
import com.bspblueprint.aihelper.maths.MathParts.Kind

/** An explanation of a maths problem: each step apart, its calculation on a line of its own, fractions one number above the other, the answer in a box. */
@Composable
fun MathView(text: String) {
    val lines = remember(text) { MathParts.lines(text) }
    SelectionContainer {
        Column(Modifier.fillMaxWidth().testTag("maths"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (l in lines) when (l.kind) {
                Kind.Gap -> Spacer(Modifier.height(4.dp))
                Kind.Sum -> MathLine(l.parts, MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), Modifier.padding(start = 18.dp, top = 2.dp, bottom = 4.dp), MaterialTheme.colorScheme.primary)
                Kind.Answer -> Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium) { MathLine(l.parts, MaterialTheme.typography.bodyLarge, Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }
                Kind.Note -> MathLine(l.parts, MaterialTheme.typography.bodySmall, Modifier.padding(top = 2.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                else -> MathLine(l.parts, MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun MathLine(parts: List<MathParts.Part>, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    val measurer = rememberTextMeasurer(); val density = LocalDensity.current
    val ink = if (color == Color.Unspecified) LocalContentColor.current else color
    val small = style.copy(fontSize = style.fontSize * 0.88f, lineHeight = TextUnit.Unspecified, color = ink)
    val held = mutableMapOf<String, InlineTextContent>()
    val shown = buildAnnotatedString {
        parts.forEachIndexed { i, p ->
            when (p) {
                is MathParts.Words -> if (p.bold) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(p.text) } else append(p.text)
                is MathParts.Fraction -> {
                    val sizes = remember(p, small, density) { listOf(p.top, p.bottom).map { measurer.measure(AnnotatedString(it), small, softWrap = false, maxLines = 1).size } }
                    // a placeholder grows evenly with the size of the letters, unlike toSp()
                    fun sp(px: Int) = (px / (density.density * density.fontScale)).sp
                    val place = with(density) { Placeholder(sp(sizes.maxOf { it.width } + 8.dp.roundToPx()), sp(sizes.sumOf { it.height } + 3.dp.roundToPx()), PlaceholderVerticalAlign.Center) }
                    held["f$i"] = InlineTextContent(place) {
                        Column(Modifier.fillMaxSize().testTag("fraction").padding(horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(p.top, style = small, maxLines = 1, softWrap = false)
                            Box(Modifier.fillMaxWidth().height(1.5.dp).background(ink))
                            Text(p.bottom, style = small, maxLines = 1, softWrap = false)
                        }
                    }
                    appendInlineContent("f$i", p.text)
                }
            }
        }
    }
    // a line with a fraction is as high as the fraction
    Text(shown, modifier, color = ink, style = if (held.isEmpty()) style else style.copy(lineHeight = TextUnit.Unspecified), inlineContent = held)
}
