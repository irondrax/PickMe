package app.pickme.randomizer.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.pickme.randomizer.DrawResult
import app.pickme.randomizer.Item
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/** Eine Kugel in normierten Koordinaten: Trommelmitte = (0,0), Trommelradius = 1, y nach unten. */
private class Ball(val item: Item, var x: Float, var y: Float, var vx: Float = 0f, var vy: Float = 0f)

private fun ballRadius(n: Int): Float = (sqrt(0.42f / max(n, 1))).coerceIn(0.07f, 0.3f)

/** Ein Physik-Schritt: Schwerkraft, optional Wirbel/Luftstöße, Wand- und Kugelkollisionen. */
private fun step(balls: List<Ball>, r: Float, dt: Float, mix: Float) {
    val g = 3.2f
    for (b in balls) {
        var ax = 0f
        var ay = g
        if (mix > 0f) {
            // Wirbel gegen den Uhrzeigersinn + zufällige Stöße, vor allem im unteren Bereich
            ax += -b.y * 16f * mix + (Random.nextFloat() - 0.5f) * 30f * mix
            ay += b.x * 16f * mix + (Random.nextFloat() - 0.5f) * 30f * mix
            if (b.y > 0.2f) ay -= 14f * mix * Random.nextFloat()
        }
        b.vx += ax * dt
        b.vy += ay * dt
        val damp = 1f - 0.5f * dt
        b.vx *= damp
        b.vy *= damp
        b.x += b.vx * dt
        b.y += b.vy * dt
        // Wand
        val d = sqrt(b.x * b.x + b.y * b.y)
        val maxD = 1f - r
        if (d > maxD && d > 0f) {
            val nx = b.x / d
            val ny = b.y / d
            b.x = nx * maxD
            b.y = ny * maxD
            val vn = b.vx * nx + b.vy * ny
            if (vn > 0f) {
                b.vx -= 1.7f * vn * nx
                b.vy -= 1.7f * vn * ny
            }
        }
    }
    // Kugeln untereinander (gleiche Masse)
    val minD = 2f * r
    for (i in balls.indices) {
        val a = balls[i]
        for (j in i + 1 until balls.size) {
            val b = balls[j]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val d2 = dx * dx + dy * dy
            if (d2 >= minD * minD || d2 == 0f) continue
            val d = sqrt(d2)
            val nx = dx / d
            val ny = dy / d
            val push = (minD - d) / 2f
            a.x -= nx * push; a.y -= ny * push
            b.x += nx * push; b.y += ny * push
            val rel = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny
            if (rel < 0f) {
                val imp = -0.9f * rel
                a.vx -= imp * nx; a.vy -= imp * ny
                b.vx += imp * nx; b.vy += imp * ny
            }
        }
    }
}

/** Kugeln zufällig verteilen und ohne Wirbel absinken lassen (Ruhezustand). */
private fun settledBalls(pool: List<Item>): List<Ball> {
    val r = ballRadius(pool.size)
    val balls = pool.map { Ball(it, (Random.nextFloat() - 0.5f) * 1.2f, (Random.nextFloat() - 0.5f) * 1.2f) }
    repeat(240) { step(balls, r, 1f / 60f, 0f) }
    balls.forEach { it.vx = 0f; it.vy = 0f }
    return balls
}

private fun easeInOut(t: Float): Float = if (t < 0.5f) 2 * t * t else 1 - (-2 * t + 2).let { it * it } / 2

/** Lostrommel: Kugeln wirbeln durcheinander, eine rollt unten heraus. */
@Composable
fun DrumView(
    pool: List<Item>,
    colorOf: (Item) -> Color,
    pending: DrawResult?,
    winnerId: Long?,
    durationMs: Int,
    onFinished: (Long) -> Unit,
) {
    var balls by remember { mutableStateOf(settledBalls(pool.filter { it.id != winnerId })) }
    /** Gezogene Kugel: Item + Fortschritt auf dem Weg in die Ablage (1 = liegt in der Ablage). */
    var outItem by remember { mutableStateOf(pool.firstOrNull { it.id == winnerId }) }
    var outStart by remember { mutableStateOf(Offset(0f, 1f)) }
    var outProgress by remember { mutableStateOf(1f) }
    var frame by remember { mutableLongStateOf(0L) }
    val haptic = LocalHapticFeedback.current

    // Neuer Topf (z. B. Items geändert oder Neustart): Kugeln neu einfüllen.
    LaunchedEffect(pool) {
        if (pending == null) {
            balls = settledBalls(pool.filter { it.id != winnerId })
            outItem = pool.firstOrNull { it.id == winnerId }
            outProgress = 1f
        }
    }

    LaunchedEffect(pending?.token) {
        val p = pending ?: return@LaunchedEffect
        // Die zuletzt gezogene Kugel kommt zurück, falls sie wieder im Topf ist.
        val current = balls.toMutableList()
        val inDrum = current.map { it.item.id }.toSet()
        p.pool.filter { it.id !in inDrum }.forEach { current += Ball(it, 0f, -0.6f) }
        current.retainAll { b -> p.pool.any { it.id == b.item.id } }
        balls = current
        outItem = null

        val r = ballRadius(current.size)
        val mixMs = durationMs * 0.7f
        val total = durationMs.toFloat()
        var start = -1L
        var last = 0L
        var released = false
        var completed = false
        try {
        while (true) {
            val now = withFrameNanos { it }
            if (start < 0) { start = now; last = now }
            val t = (now - start) / 1_000_000f
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 1f / 30f)
            last = now
            if (!released && t >= mixMs) {
                released = true
                val w = current.first { it.item.id == p.winner.id }
                current.remove(w)
                balls = current.toList()
                outItem = w.item
                outStart = Offset(w.x, w.y)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            val mix = if (t < mixMs) (1f - (t / mixMs).let { it * it }).coerceAtLeast(0.15f) else 0f
            repeat(2) { step(current, r, dt / 2f, mix) }
            if (released) outProgress = ((t - mixMs) / (total - mixMs).coerceAtLeast(1f)).coerceIn(0f, 1f)
            frame++
            if (t >= total) break
        }
        completed = true
        } finally {
            if (!completed) {
                // Abgebrochen (Neustart): Kugeln wieder nach unten sinken lassen.
                repeat(240) { step(current, r, 1f / 60f, 0f) }
                current.forEach { it.vx = 0f; it.vy = 0f }
                outItem = null
                frame++
            }
        }
        outProgress = 1f
        onFinished(p.token)
    }

    val textMeasurer = rememberTextMeasurer(cacheSize = 64)
    val glass = MaterialTheme.colorScheme.surfaceContainerHigh
    val accent = MaterialTheme.colorScheme.primary
    val showWinner = winnerId != null && pending == null
    val pulse = if (showWinner) {
        val tr = rememberInfiniteTransition(label = "pulse")
        tr.animateFloat(0f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "p").value
    } else 0f

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            if (frame < 0L) return@Canvas // Lesen des Zählers: bei jedem Physik-Schritt neu zeichnen
            val drumR = min(size.width / 2f - 8.dp.toPx(), size.height * 0.34f)
            val c = Offset(size.width / 2f, drumR + 10.dp.toPx())
            val tubeW = 2f * drumR * ballRadius(max(balls.size + 1, 1)) * 1.35f
            val tubeTop = c.y + drumR * 0.94f
            val trayR = min(drumR * 0.36f, (size.height - (c.y + drumR)) * 0.4f).coerceAtLeast(18.dp.toPx())
            val trayC = Offset(c.x, size.height - trayR - 6.dp.toPx())

            // Rohr und Ablage
            drawRoundRect(
                glass, topLeft = Offset(c.x - tubeW / 2f, tubeTop), size = Size(tubeW, trayC.y - tubeTop),
                cornerRadius = CornerRadius(tubeW / 2f),
            )
            drawRoundRect(
                accent.copy(alpha = 0.5f), topLeft = Offset(c.x - tubeW / 2f, tubeTop), size = Size(tubeW, trayC.y - tubeTop),
                cornerRadius = CornerRadius(tubeW / 2f), style = Stroke(2.dp.toPx()),
            )
            drawCircle(glass, trayR * 1.25f, trayC)
            drawCircle(accent.copy(alpha = 0.5f), trayR * 1.25f, trayC, style = Stroke(2.dp.toPx()))

            // Trommel
            drawCircle(Color.Black.copy(alpha = 0.12f), drumR + 8.dp.toPx(), c + Offset(0f, 4.dp.toPx()))
            drawCircle(
                Brush.radialGradient(listOf(glass.copy(alpha = 0.6f), glass), center = c - Offset(drumR * 0.3f, drumR * 0.3f), radius = drumR * 1.4f),
                drumR + 4.dp.toPx(), c,
            )
            val rb = ballRadius(balls.size + if (outItem == null) 0 else 1)
            balls.forEach { b ->
                drawBall(textMeasurer, b.item.name, colorOf(b.item), Offset(c.x + b.x * drumR, c.y + b.y * drumR), rb * drumR, null)
            }
            drawCircle(accent, drumR + 4.dp.toPx(), c, style = Stroke(5.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.25f), drumR * 0.85f, c - Offset(drumR * 0.15f, drumR * 0.15f), style = Stroke(3.dp.toPx()))

            // Gezogene Kugel: von ihrer Position zur Öffnung, durchs Rohr, in die Ablage
            outItem?.let { item ->
                val startPx = Offset(c.x + outStart.x * drumR, c.y + outStart.y * drumR)
                val mouth = Offset(c.x, tubeTop)
                val pr = outProgress
                val pos = if (pr < 0.45f) {
                    val e = easeInOut(pr / 0.45f)
                    startPx + (mouth - startPx) * e
                } else {
                    val e = ((pr - 0.45f) / 0.55f).let { it * it }
                    mouth + (trayC - mouth) * e
                }
                val rr = rb * drumR + (trayR - rb * drumR) * ((pr - 0.45f) / 0.55f).coerceIn(0f, 1f)
                val ring = if (showWinner) WinnerGold else null
                drawBall(textMeasurer, item.name, colorOf(item), pos, rr * (1f + 0.06f * pulse), ring)
            }
        }
    }
}

private fun DrawScope.drawBall(
    tm: TextMeasurer, name: String, color: Color, center: Offset, radius: Float, ring: Color?,
) {
    drawCircle(Color.Black.copy(alpha = 0.18f), radius, center + Offset(0f, radius * 0.08f))
    drawCircle(
        Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.55f), color, color.copy(alpha = 0.95f)),
            center = center - Offset(radius * 0.35f, radius * 0.4f),
            radius = radius * 1.5f,
        ),
        radius, center,
    )
    if (ring != null) drawCircle(ring, radius, center, style = Stroke(radius * 0.12f))
    val px = (radius * 0.55f).coerceIn(9.dp.toPx(), 22.dp.toPx())
    val layout = tm.measure(
        name,
        TextStyle(color = Color.White, fontSize = px.toSp(), fontWeight = FontWeight.Bold),
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        constraints = Constraints(maxWidth = (radius * 1.75f).toInt().coerceAtLeast(1)),
    )
    drawText(layout, topLeft = center - Offset(layout.size.width / 2f, layout.size.height / 2f))
}
