package app.pickme.randomizer.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pickme.randomizer.DrawResult
import app.pickme.randomizer.Item
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private data class Segment(val item: Item, val start: Float, val sweep: Float)

/** Segmentgröße proportional zum Gewicht → das Rad zeigt die echte Wahrscheinlichkeit. */
private fun segmentsFor(pool: List<Item>): List<Segment> {
    val total = pool.sumOf { it.weight }.toFloat().coerceAtLeast(1f)
    var acc = 0f
    return pool.map { item ->
        val sweep = item.weight / total * 360f
        Segment(item, acc, sweep).also { acc += sweep }
    }
}

private fun norm(a: Float): Float = ((a % 360f) + 360f) % 360f

@Composable
fun WheelView(
    pool: List<Item>,
    colorOf: (Item) -> Color,
    pending: DrawResult?,
    winnerId: Long?,
    durationMs: Int,
    onFinished: (Long) -> Unit,
) {
    val segments = remember(pool) { segmentsFor(pool) }
    val rotation = remember {
        val seg = segments.firstOrNull { it.item.id == winnerId }
        Animatable(if (seg != null) norm(360f - (seg.start + seg.sweep / 2f)) else 0f)
    }
    val haptic = LocalHapticFeedback.current
    val currentSegments by rememberUpdatedState(segments)

    // Kleines "Klick" beim Überfahren jeder Segmentgrenze.
    LaunchedEffect(Unit) {
        snapshotFlow {
            val a = norm(-rotation.value)
            currentSegments.indexOfFirst { a >= it.start && a < it.start + it.sweep }
        }.distinctUntilChanged().drop(1).collect {
            if (rotation.isRunning) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LaunchedEffect(pending?.token) {
        val p = pending ?: return@LaunchedEffect
        val seg = segmentsFor(p.pool).first { it.item.id == p.winner.id }
        val theta = seg.start + seg.sweep * (0.15f + 0.7f * Random.nextFloat())
        val windUp = (durationMs * 0.07f).toInt().coerceIn(60, 280)
        rotation.animateTo(rotation.value - 14f, tween(windUp, easing = FastOutSlowInEasing))
        val from = rotation.value
        val base = from - norm(from)
        // Weniger Umdrehungen bei kurzer Dauer, damit das Rad nicht unnatürlich schnell dreht.
        val spins = (durationMs / 850).coerceIn(2, 7)
        var target = base + 360f * (spins + Random.nextInt(2)) + norm(360f - theta)
        if (target < from + 360f * (spins - 1)) target += 360f
        rotation.animateTo(
            target,
            tween((durationMs - windUp).coerceAtLeast(300), easing = CubicBezierEasing(0.12f, 0.6f, 0.2f, 1f)),
        )
        onFinished(p.token)
    }

    val textMeasurer = rememberTextMeasurer(cacheSize = 64)
    val ring = MaterialTheme.colorScheme.surfaceContainerHigh
    val accent = MaterialTheme.colorScheme.primary
    val showWinner = winnerId != null && pending == null
    val fontSize = when {
        segments.size > 16 -> 11.sp
        segments.size > 10 -> 13.sp
        segments.size > 6 -> 16.sp
        else -> 19.sp
    }
    val labelStyle = TextStyle(
        color = Color.White,
        fontSize = fontSize,
        fontWeight = FontWeight.Bold,
        shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(1f, 2f), 4f),
    )

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = min(maxWidth.value, maxHeight.value).dp
        Canvas(Modifier.size(side)) {
            val c = center
            val pointerH = 26.dp.toPx()
            val r = size.minDimension / 2f - 14.dp.toPx()
            val rot = rotation.value

            drawCircle(Color.Black.copy(alpha = 0.15f), r + 12.dp.toPx(), c + Offset(0f, 5.dp.toPx()))
            drawCircle(ring, r + 12.dp.toPx(), c)
            drawCircle(accent, r + 12.dp.toPx(), c, style = Stroke(3.dp.toPx()))

            val arcTopLeft = Offset(c.x - r, c.y - r)
            val arcSize = Size(2 * r, 2 * r)
            rotate(rot, c) {
                segments.forEach { s ->
                    drawArc(colorOf(s.item), -90f + s.start, s.sweep + 0.5f, true, arcTopLeft, arcSize)
                }
                if (showWinner) {
                    segments.forEach { s ->
                        if (s.item.id != winnerId) {
                            drawArc(Color.Black.copy(alpha = 0.5f), -90f + s.start, s.sweep + 0.5f, true, arcTopLeft, arcSize)
                        }
                    }
                }
                if (segments.size > 1) {
                    segments.forEach { s ->
                        val a = Math.toRadians((-90f + s.start).toDouble())
                        drawLine(
                            Color.White.copy(alpha = 0.9f), c,
                            Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat()),
                            strokeWidth = 2.dp.toPx(),
                        )
                    }
                }
                val maxW = (r * 0.66f).toInt().coerceAtLeast(1)
                segments.forEach { s ->
                    if (s.sweep < 4f) return@forEach
                    rotate(-90f + s.start + s.sweep / 2f, c) {
                        val layout = textMeasurer.measure(
                            s.item.name, labelStyle,
                            overflow = TextOverflow.Ellipsis, maxLines = 1,
                            constraints = Constraints(maxWidth = maxW),
                        )
                        drawText(
                            layout,
                            topLeft = Offset(c.x + r * 0.9f - layout.size.width, c.y - layout.size.height / 2f),
                        )
                    }
                }
            }

            // Lämpchen am Rand – blinken, während das Rad dreht.
            val dots = 24
            val phase = if (rotation.isRunning) ((rot / 25f).toInt() and 1) else 0
            repeat(dots) { i ->
                val a = 2 * PI * i / dots
                val on = (i + phase) % 2 == 0
                drawCircle(
                    if (on) Color(0xFFFFF59D) else Color.White.copy(alpha = 0.7f),
                    if (on) 4.dp.toPx() else 3.dp.toPx(),
                    Offset(c.x + (r + 6.dp.toPx()) * cos(a).toFloat(), c.y + (r + 6.dp.toPx()) * sin(a).toFloat()),
                )
            }

            // Nabe
            drawCircle(Color.White, r * 0.15f, c)
            drawCircle(accent, r * 0.1f, c)

            // Zeiger oben
            val tipY = c.y - r + 16.dp.toPx()
            val topY = tipY - pointerH
            val halfW = 15.dp.toPx()
            val path = Path().apply {
                moveTo(c.x, tipY)
                lineTo(c.x - halfW, topY)
                quadraticTo(c.x, topY - 8.dp.toPx(), c.x + halfW, topY)
                close()
            }
            drawPath(path, Color.Black.copy(alpha = 0.2f), style = Stroke(5.dp.toPx()))
            drawPath(path, if (showWinner) WinnerGold else accent)
            drawPath(path, Color.White, style = Stroke(2.dp.toPx()))
        }
    }
}
