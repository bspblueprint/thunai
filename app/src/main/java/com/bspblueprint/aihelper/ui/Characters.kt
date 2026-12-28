package com.bspblueprint.aihelper.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.max
import kotlin.math.min

// The characters of the live chat, all drawn here on a sheet of 200 by 220. Each draws the same [Face] in its own way.

/** A character to talk with. [id] is what the settings keep. */
enum class Puppet(val id: String, val title: String, val about: String, internal val neck: Offset) {
    Robot("robot", "Robot", "Thunai's own, in its orange scarf", Offset(100f, 146f)),
    Cat("cat", "Poonai", "A ginger cat", Offset(100f, 148f)),
    Parrot("parrot", "Kili", "A green parrot", Offset(100f, 142f)),
    Elephant("elephant", "Yaanai", "A little elephant", Offset(100f, 146f)),
    Owl("owl", "Aandhai", "A round-eyed owl", Offset(100f, 148f));

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: Robot
    }
}

/** What depends on the theme: the accent colour of the signs, and the robot's colours. */
internal class Colors(val dark: Boolean, val accent: Color) {
    val shadow = Color.Black.copy(alpha = if (dark) 0.35f else 0.10f)
    val light = if (dark) Color(0xFFF1F6F4) else Color.White
    val shade = if (dark) Color(0xFFB9C8C3) else Color(0xFFDDE8E4)
    val edge = if (dark) Color(0xFF8FA39D) else Color(0xFFB9CAC4)
    val visor = if (dark) Color(0xFF102522) else Color(0xFF14302D)
    val head = Brush.linearGradient(listOf(light, shade), Offset(60f, 40f), Offset(140f, 146f))
    val body = Brush.linearGradient(listOf(light, shade), Offset(66f, 150f), Offset(134f, 206f))
}

/** The whole character, its head tilted, with the signs around it. */
internal fun DrawScope.character(who: Puppet, f: Face, c: Colors) {
    body(who, f, c)
    rotate(f.tilt, who.neck) { head(who, f, c, small = false) }
    front(who, f, c)
    signs(f, c)
}

/** Only the head, to fill a square of [side] pixels. [small] leaves out what is too thin to be seen. */
internal fun DrawScope.headOnly(who: Puppet, f: Face, c: Colors, side: Float, small: Boolean) {
    val top = when (who) { Puppet.Robot -> if (small) 24f else 6f; else -> 12f }
    val s = side / 162f
    withTransform({ scale(s, s, Offset.Zero); translate(-19f, -top) }) { head(who, f, c, small) }
}

private fun DrawScope.body(who: Puppet, f: Face, c: Colors) = when (who) {
    Puppet.Robot -> robotBody(f, c)
    Puppet.Cat -> catBody(f, c)
    Puppet.Parrot -> parrotBody(f, c)
    Puppet.Elephant -> elephantBody(f, c)
    Puppet.Owl -> owlBody(f, c)
}

private fun DrawScope.head(who: Puppet, f: Face, c: Colors, small: Boolean) = when (who) {
    Puppet.Robot -> robotHead(f, c, antenna = !small)
    Puppet.Cat -> catHead(f, small)
    Puppet.Parrot -> parrotHead(f)
    Puppet.Elephant -> elephantHead(f, small)
    Puppet.Owl -> owlHead(f)
}

/** What is in front of the head: the right arm, paw or wing. The elephant waves its trunk, which is part of its head. */
private fun DrawScope.front(who: Puppet, f: Face, c: Colors) = when (who) {
    Puppet.Robot -> arm(Offset(138f, 176f), Offset(f.handX, f.handY), c.edge, c.shade, c.accent)
    Puppet.Cat -> arm(Offset(126f, 176f), Offset(f.handX, f.handY), CAT_EDGE, CAT, CAT_PALE)
    Puppet.Parrot -> wing(Offset(130f, 154f), reach(Offset(130f, 154f), Offset(f.handX - 10f, f.handY)), PARROT_DARK, PARROT_WING)
    Puppet.Elephant -> arm(Offset(130f, 174f), Offset(f.handX, f.handY), ELEPHANT_EDGE, ELEPHANT, ELEPHANT)
    Puppet.Owl -> wing(Offset(140f, 150f), reach(Offset(140f, 150f), Offset(f.handX - 2f, f.handY)), OWL_DARK, OWL_WING)
}

// ---------------- pieces they share ----------------

private val SIDES = floatArrayOf(-1f, 1f)
private val INK = Color(0xFF2B1D16)
private val BLUSH = Color(0xFFFF7A7A)

private fun DrawScope.box(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r))

private fun DrawScope.oval(color: Color, cx: Float, cy: Float, w: Float, h: Float) =
    drawOval(color, Offset(cx - w / 2, cy - h / 2), Size(w, h))

private fun shape(build: Path.() -> Unit) = Path().apply(build)

private fun DrawScope.filled(path: Path, fill: Color, edge: Color? = null, width: Float = 1.5f) {
    drawPath(path, fill)
    if (edge != null) drawPath(path, edge, style = Stroke(width, join = StrokeJoin.Round))
}

private fun DrawScope.line(color: Color, fromX: Float, fromY: Float, x: Float, y: Float, width: Float) =
    drawLine(color, Offset(fromX, fromY), Offset(x, y), width, StrokeCap.Round)

private fun DrawScope.curve(color: Color, fromX: Float, fromY: Float, midX: Float, midY: Float, x: Float, y: Float, width: Float) =
    drawPath(shape { moveTo(fromX, fromY); quadraticTo(midX, midY, x, y) }, color, style = Stroke(width, cap = StrokeCap.Round))

private fun DrawScope.arm(from: Offset, to: Offset, edge: Color, fill: Color, hand: Color) {
    drawLine(edge, from, to, 15f, StrokeCap.Round)
    drawLine(fill, from, to, 12f, StrokeCap.Round)
    drawCircle(hand, 9f, to)
}

/** Where a wing ends: toward [to], but never so short that it looks like a lump. */
private fun reach(from: Offset, to: Offset): Offset {
    val length = max(1f, kotlin.math.hypot(to.x - from.x, to.y - from.y))
    return if (length >= 38f) to else from + (to - from) * (38f / length)
}

/** A wing from the shoulder to where a hand would be: broad where it joins the body, with feathers toward its end. */
private fun DrawScope.wing(from: Offset, to: Offset, edge: Color, fill: Color) {
    val dx = to.x - from.x; val dy = to.y - from.y
    val length = max(1f, kotlin.math.hypot(dx, dy))
    val nx = -dy / length * 14f; val ny = dx / length * 14f
    val midX = from.x + dx * 0.4f; val midY = from.y + dy * 0.4f
    filled(shape {
        moveTo(from.x + nx * 0.7f, from.y + ny * 0.7f)
        quadraticTo(midX + nx * 1.5f, midY + ny * 1.5f, to.x, to.y)
        quadraticTo(midX - nx * 1.5f, midY - ny * 1.5f, from.x - nx * 0.7f, from.y - ny * 0.7f)
        quadraticTo(from.x - dx / length * 9f, from.y - dy / length * 9f, from.x + nx * 0.7f, from.y + ny * 0.7f)
        close()
    }, fill, edge, 2f)
    for (part in floatArrayOf(-0.45f, 0f, 0.45f)) line(edge, from.x + dx * 0.5f + nx * part, from.y + dy * 0.5f + ny * part, to.x - dx * 0.14f, to.y - dy * 0.14f, 1.6f)
}

/** Two dark eyes with a light in them. Closed, or smiling, they are a single stroke. */
private fun DrawScope.eyes(f: Face, y: Float, apart: Float, w: Float, h: Float, color: Color, shine: Boolean = true) {
    for (side in SIDES) {
        val x = 100f + side * apart + f.lookX * 5f
        val open = f.open * if (side > 0) f.wink else 1f
        val cy = y + f.lookY * 5f
        val wide = w * f.eyes
        when {
            f.happy > 0.5f -> curve(color, x - wide / 2, cy + 3f, x, cy - h * 0.45f, x + wide / 2, cy + 3f, 4f)
            open < 0.15f -> curve(color, x - wide / 2, cy, x, cy + 5f, x + wide / 2, cy, 4f)
            else -> {
                val tall = h * f.eyes * open
                oval(color, x, cy, wide, max(3f, tall))
                if (shine && open > 0.6f) drawCircle(Color.White, wide * 0.17f, Offset(x + wide * 0.16f, cy - tall * 0.2f))
            }
        }
    }
}

/** The eyebrows: higher when surprised, slanted when sorry or thinking. */
private fun DrawScope.brows(f: Face, y: Float, apart: Float, half: Float, color: Color, width: Float) {
    for (side in SIDES) {
        val mid = 100f + side * apart + f.lookX * 3f
        val at = y - f.brow * 7f
        line(color, mid - side * half, at - f.worry * 6f, mid + side * half, at + f.worry * 3f, width)
    }
}

private fun DrawScope.cheeks(f: Face, y: Float, apart: Float, color: Color = BLUSH, strength: Float = 0.45f) {
    if (f.blush > 0.05f) for (side in SIDES) oval(color.copy(alpha = strength * min(1f, f.blush)), 100f + side * apart, y, 18f, 11f)
}

/** A mouth: a smile or a frown, open while it speaks, round when surprised. */
private fun DrawScope.mouth(f: Face, x: Float, y: Float, color: Color, width: Float = 3.6f, size: Float = 1f) {
    when {
        f.mouth > 0.05f -> {
            val w = (20f - 4f * f.mouth) * (1f - 0.4f * f.round) * size
            val h = (3.6f + 12f * f.mouth + 3f * f.round * f.mouth) * size
            oval(INK, x, y + h * 0.15f, w, h)
            if (f.mouth > 0.45f) oval(BLUSH, x, y + h * 0.15f + h * 0.24f, w * 0.6f, h * 0.36f)
        }
        f.gape > 0.5f -> oval(INK, x, y + 3f, 11f * size, 13f * size)
        else -> curve(color, x - 9f * size, y - 2f, x, y - 2f + 11f * f.smile * size, x + 9f * size, y - 2f, width)
    }
}

/** The dots of a thought, the sound at the ear, and the small signs of a feeling. */
private fun DrawScope.signs(f: Face, c: Colors) {
    if (f.dots >= 0) for (i in 0..2) drawCircle(c.accent, 3.6f + i * 1.3f, Offset(150f + i * 15f, 33f - i * 9f), alpha = if (i == f.dots) 1f else 0.3f)
    if (f.sound >= 0) for (i in 0..2) {
        val r = 16f + i * 8f
        drawArc(c.accent, 144f, 72f, false, Offset(22f - r, 90f - r), Size(2 * r, 2 * r), if (i < f.sound) 0.9f - 0.2f * i else 0.15f, Stroke(3f, cap = StrokeCap.Round))
    }
    when (f.mark) {
        Mark.None -> {}
        Mark.Question -> {
            drawPath(shape { moveTo(164f, 26f); cubicTo(164f, 10f, 190f, 10f, 189f, 26f); cubicTo(189f, 36f, 177f, 35f, 177f, 46f) }, c.accent, style = Stroke(5f, cap = StrokeCap.Round))
            drawCircle(c.accent, 3.4f, Offset(177f, 57f))
        }
        Mark.Sparkle -> { star(176f, 30f, 13f); star(20f, 46f, 10f); star(186f, 66f, 6f) }
        Mark.Sleep -> { zed(152f, 46f, 9f, c.accent); zed(166f, 30f, 12f, c.accent); zed(182f, 10f, 15f, c.accent) }
        Mark.Sweat -> filled(shape { moveTo(167f, 44f); cubicTo(170f, 54f, 176f, 58f, 176f, 65f); cubicTo(176f, 77f, 158f, 77f, 158f, 65f); cubicTo(158f, 58f, 164f, 54f, 167f, 44f); close() }, Color(0xFF7CC8F2), Color(0xFF3E94C9))
    }
}

private fun DrawScope.star(x: Float, y: Float, r: Float) = filled(shape {
    moveTo(x, y - r); quadraticTo(x, y, x + r, y); quadraticTo(x, y, x, y + r); quadraticTo(x, y, x - r, y); quadraticTo(x, y, x, y - r); close()
}, Color(0xFFF2B233))

private fun DrawScope.zed(x: Float, y: Float, s: Float, color: Color) =
    drawPath(shape { moveTo(x, y); lineTo(x + s, y); lineTo(x, y + s); lineTo(x + s, y + s) }, color, style = Stroke(2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))

// ---------------- the robot ----------------

private val GLOW = Color(0xFFA6F3E6)
private val SCARF = Color(0xFFF0A030)
private val SCARF_END = Color(0xFFD98518)

private fun DrawScope.robotBody(f: Face, c: Colors) {
    drawOval(c.shadow, Offset(56f, 207f), Size(88f, 10f))
    arm(Offset(62f, 176f), Offset(48f, 196f), c.edge, c.shade, c.accent)
    drawRoundRect(c.body, Offset(64f, 150f), Size(72f, 56f), CornerRadius(24f))
    drawRoundRect(c.edge, Offset(64f, 150f), Size(72f, 56f), CornerRadius(24f), Stroke(1.5f))
    box(c.accent, 92f, 180f, 16f, 10f, 5f)
    rotate(10f + f.wag * 8f, Offset(82f, 160f)) { box(SCARF_END, 75f, 160f, 14f, 27f, 5f) }
    box(SCARF, 62f, 146f, 76f, 17f, 8.5f)
}

private fun DrawScope.robotHead(f: Face, c: Colors, antenna: Boolean) {
    if (antenna) {
        line(c.edge, 101f, 42f, 108f + f.wag * 6f, 22f, 5f)
        drawCircle(SCARF, 8f, Offset(110f + f.wag * 7f, 17f))
    }
    for (side in SIDES) box(c.accent, 100f + side * (66f + 5f * f.ears) - 11f, 72f - 5f * f.ears, 22f, 44f, 11f)
    drawRoundRect(c.head, Offset(36f, 40f), Size(128f, 106f), CornerRadius(46f))
    drawRoundRect(c.edge, Offset(36f, 40f), Size(128f, 106f), CornerRadius(46f), Stroke(1.5f))
    box(c.visor, 48f, 57f, 104f, 74f, 33f)
    val w = 17f * f.eyes
    for (side in SIDES) {
        val x = 100f + side * 23f + f.lookX * 7f; val y = 87f + f.lookY * 8f
        val open = f.open * if (side > 0) f.wink else 1f
        if (f.happy > 0.5f) curve(GLOW, x - w / 2, y + 4f, x, y - 14f, x + w / 2, y + 4f, 5f)
        else { val h = max(3.6f, 25f * f.eyes * open); box(GLOW, x - w / 2, y - h / 2, w, h, min(w, h) / 2) }
    }
    if (f.brow != 0f || f.worry != 0f) brows(f, 70f, 23f, 8f, GLOW.copy(alpha = 0.85f), 3.4f)
    if (f.blush > 0.05f) for (side in SIDES) oval(SCARF.copy(alpha = 0.75f * min(1f, f.blush)), 100f + side * 38f, 110f, 14f, 8f)
    val x = 100f + f.lookX * 4f; val y = 113f + f.lookY * 4f
    when {
        f.mouth > 0.05f -> {
            val mw = (20f - 4f * f.mouth) * (1f - 0.4f * f.round); val mh = 3.6f + 12f * f.mouth
            box(GLOW, x - mw / 2, y - mh / 2, mw, mh, min(mw, mh) / 2)
        }
        f.gape > 0.5f -> drawCircle(GLOW, 6f, Offset(x, y + 1f), style = Stroke(3.6f))
        else -> curve(GLOW, x - 9f, y - 2f, x, y - 2f + 11f * f.smile, x + 9f, y - 2f, 3.6f)
    }
}

// ---------------- Poonai, the cat ----------------

private val CAT = Color(0xFFF2A14B)
private val CAT_EDGE = Color(0xFFB96A22)
private val CAT_PALE = Color(0xFFFFF1DC)
private val CAT_STRIPE = Color(0xFFD57F2C)
private val PINK = Color(0xFFF59DA5)

private fun DrawScope.catBody(f: Face, c: Colors) {
    drawOval(c.shadow, Offset(52f, 207f), Size(96f, 10f))
    // the tail, behind, swings
    val tip = 156f + f.wag * 14f
    curve(CAT_EDGE, 126f, 200f, 184f, 206f, tip + 10f, 158f, 17f)
    curve(CAT, 126f, 200f, 184f, 206f, tip + 10f, 158f, 13f)
    drawCircle(CAT_PALE, 6.5f, Offset(tip + 10f, 158f))
    oval(CAT, 100f, 178f, 72f, 62f)
    drawOval(CAT_EDGE, Offset(64f, 147f), Size(72f, 62f), style = Stroke(1.5f))
    oval(CAT_PALE, 100f, 182f, 42f, 46f)
    arm(Offset(74f, 176f), Offset(58f, 196f), CAT_EDGE, CAT, CAT_PALE)
    for (side in SIDES) { oval(CAT_PALE, 100f + side * 18f, 206f, 22f, 11f); line(CAT_EDGE, 100f + side * 18f, 204f, 100f + side * 18f, 210f, 1.4f) }
}

private fun DrawScope.catHead(f: Face, small: Boolean) {
    // the ears stand up to listen and droop a little when sorry
    val up = f.ears * 9f - max(0f, f.worry) * 10f
    for (side in SIDES) {
        val twitch = f.wag * side * 5f
        val tip = Offset(100f + side * (56f + max(0f, f.worry) * 8f) + twitch, 24f - up)
        filled(shape { moveTo(100f + side * 58f, 82f); lineTo(tip.x, tip.y); lineTo(100f + side * 18f, 52f); close() }, CAT, CAT_EDGE, 3f)
        filled(shape { moveTo(100f + side * 49f, 68f); lineTo(tip.x - side * 4f, tip.y + 11f); lineTo(100f + side * 28f, 55f); close() }, PINK)
    }
    oval(CAT, 100f, 99f, 128f, 106f)
    drawOval(CAT_EDGE, Offset(36f, 46f), Size(128f, 106f), style = Stroke(1.5f))
    for (i in -1..1) line(CAT_STRIPE, 100f + i * 13f, 52f, 100f + i * 10f, 63f - (if (i == 0) 0f else 3f), 5f)
    oval(CAT_PALE, 100f, 121f, 72f, 46f)
    eyes(f, 92f, 28f, 18f, 24f, INK)
    brows(f, 72f, 28f, 9f, CAT_EDGE, 3.6f)
    cheeks(f, 113f, 46f)
    val x = 100f + f.lookX * 3f
    filled(shape { moveTo(x - 6f, 108f); lineTo(x + 6f, 108f); lineTo(x, 115f); close() }, PINK, Color(0xFFD96C78))
    if (f.mouth > 0.05f || f.gape > 0.5f) mouth(f, x, 123f, INK)
    else {
        // a cat's mouth: two small curves under the nose, turned down when sorry
        line(INK, x, 115f, x, 119f, 2.4f)
        for (side in SIDES) curve(INK, x, 119f + if (f.smile < 0f) 2f else 0f, x + side * 6f, 119f + 9f * f.smile, x + side * 13f, 119f + if (f.smile < 0f) 6f else 1f, 2.8f)
    }
    if (!small) for (side in SIDES) for (i in 0..2) line(CAT_EDGE, 100f + side * 36f, 113f + i * 7f, 100f + side * 74f, 106f + i * 11f - f.ears * 3f, 1.6f)
}

// ---------------- Kili, the parrot ----------------

private val PARROT = Color(0xFF5CBF4A)
private val PARROT_DARK = Color(0xFF2F7D32)
private val PARROT_WING = Color(0xFF43A047)
private val PARROT_PALE = Color(0xFFB9E67A)
private val BEAK = Color(0xFFE5443B)
private val BEAK_EDGE = Color(0xFFA9251F)
private val BRANCH = Color(0xFF8D6748)

private fun DrawScope.parrotBody(f: Face, c: Colors) {
    drawOval(c.shadow, Offset(52f, 209f), Size(96f, 8f))
    // the long tail
    val swing = f.wag * 10f
    filled(shape { moveTo(92f, 190f); quadraticTo(70f + swing, 208f, 46f + swing, 218f); quadraticTo(80f + swing, 216f, 110f, 196f); close() }, Color(0xFF26A69A), PARROT_DARK)
    oval(PARROT, 100f, 170f, 74f, 66f)
    drawOval(PARROT_DARK, Offset(63f, 137f), Size(74f, 66f), style = Stroke(1.5f))
    oval(PARROT_PALE, 100f, 178f, 42f, 44f)
    wing(Offset(70f, 154f), Offset(58f, 196f), PARROT_DARK, PARROT_WING)
    line(BRANCH, 44f, 205f, 156f, 205f, 9f)
    for (side in SIDES) for (i in -1..1) line(Color(0xFFD9A066), 100f + side * 18f + i * 5f, 201f, 100f + side * 18f + i * 5f, 209f, 3.6f)
}

private fun DrawScope.parrotHead(f: Face) {
    // three feathers on top that rise when it is surprised or glad
    val rise = max(0f, f.brow) * 14f + f.ears * 8f - max(0f, f.worry) * 8f
    for (i in -1..1) {
        val lean = i * 18f + f.wag * 7f
        curve(PARROT_DARK, 100f + i * 8f, 46f, 100f + lean * 0.4f, 30f - rise, 100f + lean, 30f - rise + kotlin.math.abs(i) * 6f, 7f)
    }
    oval(PARROT, 100f, 92f, 118f, 106f)
    drawOval(PARROT_DARK, Offset(41f, 39f), Size(118f, 106f), style = Stroke(1.5f))
    // the ring round the neck of a rose-ringed parakeet
    curve(Color(0xFF263238), 56f, 126f, 100f, 156f, 144f, 126f, 6f)
    curve(PINK, 60f, 133f, 100f, 160f, 140f, 133f, 3.5f)
    for (side in SIDES) oval(Color.White, 100f + side * 28f, 82f, 31f * f.eyes, 31f * f.eyes)
    eyes(f, 82f, 28f, 16f, 19f, INK)
    brows(f, 61f, 28f, 11f, PARROT_DARK, 4.4f)
    // pink turns muddy on green
    cheeks(f, 106f, 42f, Color(0xFFFFD54F), 0.85f)
    val x = 100f + f.lookX * 3f
    val gap = if (f.mouth > 0.05f) f.mouth * 13f else if (f.gape > 0.5f) 11f else 0f
    // the lower half drops to speak
    if (gap > 0f) oval(INK, x, 117f + gap / 2, 18f, 6f + gap)
    filled(shape { moveTo(x - 10f, 116f + gap); quadraticTo(x, 131f + gap, x + 10f, 116f + gap); quadraticTo(x, 121f + gap, x - 10f, 116f + gap); close() }, BEAK_EDGE)
    filled(shape { moveTo(x - 19f, 101f); quadraticTo(x, 88f, x + 19f, 101f); quadraticTo(x + 14f, 122f, x, 128f); quadraticTo(x + 3f, 117f, x - 19f, 101f); close() }, BEAK, BEAK_EDGE, 2f)
    // the corners of the beak smile or droop
    if (gap == 0f) for (side in SIDES) curve(PARROT_DARK, x + side * 17f, 107f, x + side * 24f, 109f + 3f * f.smile, x + side * 28f, 108f - 6f * f.smile, 3f)
}

// ---------------- Yaanai, the elephant ----------------

private val ELEPHANT = Color(0xFF9FB6CC)
private val ELEPHANT_EDGE = Color(0xFF647F99)
private val ELEPHANT_INNER = Color(0xFFEDB6C0)

private fun DrawScope.elephantBody(f: Face, c: Colors) {
    drawOval(c.shadow, Offset(52f, 207f), Size(96f, 10f))
    curve(ELEPHANT_EDGE, 134f, 186f, 156f, 188f, 154f + f.wag * 8f, 206f, 4f)
    drawCircle(ELEPHANT_EDGE, 4.5f, Offset(154f + f.wag * 8f, 206f))
    for (side in SIDES) box(ELEPHANT_EDGE, 100f + side * 22f - 14f, 188f, 28f, 23f, 10f)
    oval(ELEPHANT, 100f, 173f, 78f, 62f)
    drawOval(ELEPHANT_EDGE, Offset(61f, 142f), Size(78f, 62f), style = Stroke(1.5f))
    arm(Offset(70f, 172f), Offset(56f, 194f), ELEPHANT_EDGE, ELEPHANT, ELEPHANT)
    for (side in SIDES) for (i in -1..1) oval(Color(0xFFF4EFE6), 100f + side * 22f + i * 8f, 208f, 6f, 5f)
}

private fun DrawScope.elephantHead(f: Face, small: Boolean) {
    // big ears that spread to listen, flap when idle and hang when sorry
    val spread = f.ears * 7f - max(0f, f.worry) * 6f
    for (side in SIDES) {
        val w = 56f + spread + f.wag * side * 9f
        val cx = 100f + side * (50f + w / 4)
        val cy = 90f + max(0f, f.worry) * 10f
        oval(ELEPHANT, cx, cy, w, 80f)
        drawOval(ELEPHANT_EDGE, Offset(cx - w / 2, cy - 40f), Size(w, 80f), style = Stroke(1.5f))
        oval(ELEPHANT_INNER, cx + side * 3f, cy + 2f, w * 0.58f, 52f)
    }
    for (i in -1..1) curve(ELEPHANT_EDGE, 100f + i * 6f, 46f, 100f + i * 8f, 32f, 100f + i * 15f, 34f - f.brow * 6f, 3f)
    oval(ELEPHANT, 100f, 93f, 96f, 102f)
    drawOval(ELEPHANT_EDGE, Offset(52f, 42f), Size(96f, 102f), style = Stroke(1.5f))
    eyes(f, 86f, 25f, 13f, 18f, INK)
    brows(f, 70f, 25f, 8f, ELEPHANT_EDGE, 3.6f)
    cheeks(f, 108f, 33f)
    mouth(f, 120f, 128f, INK, 3.2f, 0.9f)
    // the trunk hangs to the left, and goes up with the hand
    val lift = ((196f - f.handY) / 74f).coerceIn(0f, 1f)
    val endX = 70f - 36f * lift + f.wag * 6f; val endY = 156f - 52f * lift
    val trunk = shape { moveTo(100f, 101f); cubicTo(101f, 128f, 101f - 6f * lift, 158f - 14f * lift, endX, endY) }
    drawPath(trunk, ELEPHANT_EDGE, style = Stroke(21f, cap = StrokeCap.Round))
    drawPath(trunk, ELEPHANT, style = Stroke(18f, cap = StrokeCap.Round))
    drawCircle(ELEPHANT_INNER, 5f, Offset(endX, endY))
    if (!small) for (i in 0..2) curve(ELEPHANT_EDGE, 93f, 113f + i * 8f, 100f, 116f + i * 8f, 107f, 113f + i * 8f, 1.6f)
}

// ---------------- Aandhai, the owl ----------------

private val OWL = Color(0xFF9C7356)
private val OWL_DARK = Color(0xFF6B4A33)
private val OWL_WING = Color(0xFF86603F)
private val OWL_PALE = Color(0xFFF3E3C8)
private val OWL_EYE = Color(0xFFFFC233)
private val OWL_BEAK = Color(0xFFF09A2A)

private fun DrawScope.owlBody(f: Face, c: Colors) {
    drawOval(c.shadow, Offset(52f, 209f), Size(96f, 8f))
    oval(OWL, 100f, 166f, 92f, 76f)
    drawOval(OWL_DARK, Offset(54f, 128f), Size(92f, 76f), style = Stroke(1.5f))
    oval(OWL_PALE, 100f, 175f, 56f, 52f)
    for (row in 0..2) for (i in -(2 - row / 2)..(2 - row / 2)) {
        val x = 100f + i * 10f + if (row == 1) 5f else 0f; val y = 164f + row * 11f
        if (kotlin.math.abs(x - 100f) <= 22f) curve(OWL, x - 4f, y, x, y + 6f, x + 4f, y, 2f)
    }
    wing(Offset(60f, 150f), Offset(50f, 196f), OWL_DARK, OWL_WING)
    line(BRANCH, 44f, 205f, 156f, 205f, 9f)
    for (side in SIDES) for (i in -1..1) line(OWL_BEAK, 100f + side * 20f + i * 6f, 201f, 100f + side * 20f + i * 6f, 209f, 4f)
}

private fun DrawScope.owlHead(f: Face) {
    // the tufts rise to listen and fall when sorry
    val up = f.ears * 10f + max(0f, f.brow) * 5f - max(0f, f.worry) * 11f
    for (side in SIDES) filled(shape {
        moveTo(100f + side * 58f, 74f); lineTo(100f + side * (62f + f.wag * side * 4f), 24f - up); lineTo(100f + side * 24f, 50f); close()
    }, OWL, OWL_DARK, 2.5f)
    oval(OWL, 100f, 96f, 130f, 108f)
    drawOval(OWL_DARK, Offset(35f, 42f), Size(130f, 108f), style = Stroke(1.5f))
    for (side in SIDES) oval(OWL_PALE, 100f + side * 28f, 93f, 62f, 66f)
    for (side in SIDES) {
        val x = 100f + side * 28f; val y = 92f
        val open = f.open * if (side > 0) f.wink else 1f
        val r = 19f * f.eyes
        if (f.happy > 0.5f) curve(INK, x - 15f, y + 5f, x, y - 14f, x + 15f, y + 5f, 4.6f)
        else if (open < 0.15f) curve(INK, x - 15f, y, x, y + 9f, x + 15f, y, 4.6f)
        else {
            oval(OWL_EYE, x, y, 2 * r, 2 * r * open)
            drawOval(OWL_DARK, Offset(x - r, y - r * open), Size(2 * r, 2 * r * open), style = Stroke(2.4f))
            val p = Offset(x + f.lookX * 6f, y + f.lookY * 6f * open)
            oval(INK, p.x, p.y, r * 1.05f, r * 1.05f * min(1f, open * 1.4f))
            if (open > 0.6f) drawCircle(Color.White, r * 0.17f, Offset(p.x + r * 0.2f, p.y - r * 0.2f))
        }
    }
    brows(f, 65f, 28f, 17f, OWL_DARK, 7f)
    cheeks(f, 119f, 42f)
    val gap = if (f.mouth > 0.05f) f.mouth * 12f else if (f.gape > 0.5f) 10f else 0f
    if (gap > 0f) oval(INK, 100f, 122f + gap / 2, 14f, 5f + gap)
    filled(shape { moveTo(93f, 123f + gap); lineTo(107f, 123f + gap); lineTo(100f, 132f + gap); close() }, Color(0xFFC9751B))
    filled(shape { moveTo(90f, 109f); quadraticTo(100f, 103f, 110f, 109f); lineTo(100f, 125f); close() }, OWL_BEAK, Color(0xFFB96F14))
    if (gap == 0f) curve(OWL_DARK, 84f, 134f, 100f, 134f + 9f * f.smile, 116f, 134f, 2.6f)
}
