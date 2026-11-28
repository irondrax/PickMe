package app.pickme.randomizer.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

private const val VISIBLE_ROWS = 5

private fun idleStrip(pool: List<Item>, focusId: Long?): List<Item> {
    if (pool.isEmpty()) return emptyList()
    val i = pool.indexOfFirst { it.id == focusId }.coerceAtLeast(0)
    return pool.drop(i) + pool.take(i)
}

private fun weightedRandom(pool: List<Item>, avoid: Item?): Item {
    val candidates = if (pool.size > 1 && avoid != null) pool.filter { it.id != avoid.id } else pool
    var r = Random.nextInt(candidates.sumOf { it.weight })
    for (c in candidates) {
        r -= c.weight
        if (r < 0) return c
    }
    return candidates.last()
}

/** Spielautomaten-Walze: Namen rauschen vertikal vorbei und bremsen auf dem Gewinner ab. */
@Composable
fun ReelView(
    pool: List<Item>,
    colorOf: (Item) -> Color,
    pending: DrawResult?,
    winnerId: Long?,
    durationMs: Int,
    onFinished: (Long) -> Unit,
) {
    var strip by remember { mutableStateOf(idleStrip(pool, winnerId)) }
    val pos = remember { Animatable(0f) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(pool) {
        if (pending == null) {
            strip = idleStrip(pool, winnerId)
            pos.snapTo(0f)
        }
    }

    LaunchedEffect(Unit) {
        snapshotFlow { pos.value.roundToInt() }.distinctUntilChanged().collect {
            if (pos.isRunning) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LaunchedEffect(pending?.token) {
        val p = pending ?: return@LaunchedEffect
        val old = strip.ifEmpty { p.pool }
        val cur = pos.value.roundToInt()
        fun oldAt(i: Int) = old[(cur + i).mod(old.size)]
        // Anfang = aktuell sichtbare Zeilen (nahtloser Start), Ende = Gewinner.
        val list = ArrayList<Item>()
        list += oldAt(0)
        list += oldAt(1); list += oldAt(2); list += oldAt(3)
        val fillers = (durationMs / 130).coerceIn(8, 42) + Random.nextInt(4)
        repeat(fillers) { list += weightedRandom(p.pool, list.last()) }
        if (list.last().id == p.winner.id && p.pool.size > 1) list += weightedRandom(p.pool, p.winner)
        val winnerIndex = list.size
        list += p.winner
        list += oldAt(-3); list += oldAt(-2); list += oldAt(-1)
        strip = list
        pos.snapTo(0f)
        pos.animateTo(
            winnerIndex.toFloat(),
            tween(durationMs, easing = CubicBezierEasing(0.1f, 0.55f, 0.15f, 1f)),
        )
        onFinished(p.token)
    }

    val showWinner = winnerId != null && pending == null
    val pulse = if (showWinner) {
        val t = rememberInfiniteTransition(label = "pulse")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "p").value
    } else 0f

    val textMeasurer = rememberTextMeasurer(cacheSize = 64)
    val bg = MaterialTheme.colorScheme.surfaceContainerHigh
    val accent = MaterialTheme.colorScheme.primary
    val style = TextStyle(color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val rowH = (maxHeight / VISIBLE_ROWS).coerceIn(48.dp, 86.dp)
        Canvas(Modifier.fillMaxWidth().height(rowH * VISIBLE_ROWS)) {
            val h = rowH.toPx()
            val cy = size.height / 2f
            val corner = CornerRadius(24.dp.toPx())
            val side = 18.dp.toPx()
            drawRoundRect(bg, cornerRadius = corner)

            if (strip.isNotEmpty()) {
                val p = pos.value
                val base = floor(p).toInt()
                clipRect {
                    for (i in base - 3..base + 3) {
                        val d = p - i
                        val ad = abs(d)
                        if (ad > 2.9f) continue
                        val y = cy + d * h
                        val item = strip[i.mod(strip.size)]
                        val squash = cos(d * 0.55f).coerceAtLeast(0.15f)
                        val alpha = (1f - ad / 2.9f).coerceIn(0f, 1f)
                        val cardH = (h - 10.dp.toPx()) * squash
                        drawRoundRect(
                            colorOf(item),
                            topLeft = Offset(side, y - cardH / 2f),
                            size = Size(size.width - 2 * side, cardH),
                            cornerRadius = CornerRadius(16.dp.toPx()),
                            alpha = 0.25f + 0.75f * alpha,
                        )
                        val layout = textMeasurer.measure(
                            item.name, style, overflow = TextOverflow.Ellipsis, maxLines = 1,
                            constraints = Constraints(maxWidth = (size.width - 2 * side - 32.dp.toPx()).toInt().coerceAtLeast(1)),
                        )
                        scale(1f, squash, pivot = Offset(size.width / 2f, y)) {
                            drawText(
                                layout,
                                topLeft = Offset((size.width - layout.size.width) / 2f, y - layout.size.height / 2f),
                                alpha = alpha,
                            )
                        }
                    }
                }
            }

            // Ein-/Ausblenden oben und unten (Trommel-Effekt)
            drawRect(
                Brush.verticalGradient(listOf(bg, bg.copy(alpha = 0f)), startY = 0f, endY = h * 1.3f),
                size = Size(size.width, h * 1.3f),
            )
            drawRect(
                Brush.verticalGradient(listOf(bg.copy(alpha = 0f), bg), startY = size.height - h * 1.3f, endY = size.height),
                topLeft = Offset(0f, size.height - h * 1.3f),
                size = Size(size.width, h * 1.3f),
            )

            // Sichtfenster in der Mitte
            val frameColor = if (showWinner) WinnerGold else accent
            val grow = 4.dp.toPx() * pulse
            drawRoundRect(
                frameColor,
                topLeft = Offset(side / 2f - grow, cy - h / 2f - grow),
                size = Size(size.width - side + 2 * grow, h + 2 * grow),
                cornerRadius = CornerRadius(20.dp.toPx()),
                style = Stroke(4.dp.toPx()),
            )
            // Pfeile links und rechts
            val aw = 12.dp.toPx()
            val ah = 11.dp.toPx()
            drawPath(Path().apply {
                moveTo(aw, cy); lineTo(0f, cy - ah); lineTo(0f, cy + ah); close()
            }, frameColor)
            drawPath(Path().apply {
                moveTo(size.width - aw, cy); lineTo(size.width, cy - ah); lineTo(size.width, cy + ah); close()
            }, frameColor)
        }
    }
}
