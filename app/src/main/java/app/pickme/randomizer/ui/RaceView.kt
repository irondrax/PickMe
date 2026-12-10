package app.pickme.randomizer.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.pickme.randomizer.DrawResult
import app.pickme.randomizer.Item
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val SAMPLES = 60

/**
 * Vorab berechneter Rennverlauf: für jeden Läufer die Position (0..1) an [SAMPLES]+1 Zeitpunkten.
 * Der Gewinner erreicht genau zum Schluss die Ziellinie, alle anderen bleiben knapp dahinter.
 */
private fun planRace(pool: List<Item>, winnerId: Long): Map<Long, FloatArray> {
    val others = pool.filter { it.id != winnerId }.shuffled()
    return pool.associate { item ->
        val isWinner = item.id == winnerId
        val end = when {
            isWinner -> 1f
            item.id == others.firstOrNull()?.id -> 0.93f + Random.nextFloat() * 0.04f // knapp dahinter
            else -> 0.55f + Random.nextFloat() * 0.37f
        }
        val f1 = 1f + Random.nextFloat() * 2f
        val f2 = 2.5f + Random.nextFloat() * 3f
        val p1 = Random.nextFloat() * 2f * PI.toFloat()
        val p2 = Random.nextFloat() * 2f * PI.toFloat()
        val speeds = FloatArray(SAMPLES) { i ->
            val u = (i + 0.5f) / SAMPLES
            var v = 1f + 0.35f * sin(2f * PI.toFloat() * f1 * u + p1) + 0.2f * sin(2f * PI.toFloat() * f2 * u + p2)
            if (isWinner) v *= 0.8f + 0.5f * u // Schlussspurt
            v.coerceAtLeast(0.15f)
        }
        val pos = FloatArray(SAMPLES + 1)
        for (i in 0 until SAMPLES) pos[i + 1] = pos[i] + speeds[i]
        val scale = end / pos[SAMPLES]
        for (i in pos.indices) pos[i] *= scale
        item.id to pos
    }
}

private fun FloatArray.at(u: Float): Float {
    val x = u.coerceIn(0f, 1f) * SAMPLES
    val i = x.toInt().coerceAtMost(SAMPLES - 1)
    val f = x - i
    return this[i] + (this[i + 1] - this[i]) * f
}

/** Rennen: alle verfügbaren Items laufen um die Wette, der Gewinner kommt zuerst ins Ziel. */
@Composable
fun RaceView(
    pool: List<Item>,
    colorOf: (Item) -> Color,
    pending: DrawResult?,
    winnerId: Long?,
    durationMs: Int,
    onFinished: (Long) -> Unit,
) {
    var plan by remember { mutableStateOf<Map<Long, FloatArray>>(emptyMap()) }
    val time = remember { Animatable(0f) }
    val haptic = LocalHapticFeedback.current

    // Neuer Topf ohne laufendes Rennen: alle zurück an den Start.
    LaunchedEffect(pool) {
        if (pending == null && winnerId == null) {
            plan = emptyMap()
            time.snapTo(0f)
        }
    }

    // Haptik bei jedem Führungswechsel
    LaunchedEffect(Unit) {
        snapshotFlow { val u = time.value; plan.maxByOrNull { it.value.at(u) }?.key }
            .distinctUntilChanged()
            .collect { if (time.isRunning) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }

    LaunchedEffect(pending?.token) {
        val p = pending ?: return@LaunchedEffect
        plan = planRace(p.pool, p.winner.id)
        time.snapTo(0f)
        var completed = false
        try {
            time.animateTo(1f, tween(durationMs, easing = LinearEasing))
            completed = true
        } finally {
            if (!completed) plan = emptyMap() // abgebrochen (Neustart): alle zurück an den Start
        }
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onFinished(p.token)
    }

    val textMeasurer = rememberTextMeasurer(cacheSize = 128)
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val onSurface = MaterialTheme.colorScheme.onSurface
    val showWinner = winnerId != null && pending == null
    val runners = pool

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val n = runners.size.coerceAtLeast(1)
        val laneH = (maxHeight / n).coerceIn(18.dp, 56.dp)
        Canvas(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .height(laneH * n),
        ) {
            val u = time.value
            val h = laneH.toPx()
            val nameW = (size.width * 0.28f).coerceAtMost(130.dp.toPx())
            val startX = nameW + 8.dp.toPx()
            val runnerR = min(h * 0.36f, 16.dp.toPx())
            val finishX = size.width - runnerR - 6.dp.toPx()
            val fontPx = (h * 0.42f).coerceIn(10.dp.toPx(), 18.dp.toPx())

            runners.forEachIndexed { i, item ->
                val top = i * h
                val cy = top + h / 2f
                val isWinner = showWinner && item.id == winnerId
                drawRoundRect(
                    if (isWinner) WinnerGold.copy(alpha = 0.35f) else track.copy(alpha = if (i % 2 == 0) 1f else 0.7f),
                    topLeft = Offset(0f, top + 1.5f), size = Size(size.width, h - 3f),
                    cornerRadius = CornerRadius(h * 0.3f),
                )
                val label = textMeasurer.measure(
                    if (isWinner) "🏆 ${item.name}" else item.name,
                    TextStyle(color = onSurface, fontSize = fontPx.toSp(), fontWeight = if (isWinner) FontWeight.Black else FontWeight.SemiBold),
                    overflow = TextOverflow.Ellipsis, maxLines = 1,
                    constraints = Constraints(maxWidth = (nameW - 8.dp.toPx()).toInt().coerceAtLeast(1)),
                )
                drawText(label, topLeft = Offset(8.dp.toPx(), cy - label.size.height / 2f))
                // Bahnlinie
                drawLine(onSurface.copy(alpha = 0.15f), Offset(startX, cy), Offset(finishX, cy), strokeWidth = 2.dp.toPx())
                // Läufer
                val progress = plan[item.id]?.at(u) ?: 0f
                val x = startX + (finishX - startX) * progress
                val color = colorOf(item)
                drawCircle(Color.Black.copy(alpha = 0.18f), runnerR, Offset(x, cy + runnerR * 0.12f))
                drawCircle(color, runnerR, Offset(x, cy))
                if (isWinner) drawCircle(WinnerGold, runnerR, Offset(x, cy), style = Stroke(3.dp.toPx()))
                val initial = textMeasurer.measure(
                    item.name.take(1).uppercase(),
                    TextStyle(color = Color.White, fontSize = (runnerR * 1.05f).toSp(), fontWeight = FontWeight.Black),
                )
                drawText(initial, topLeft = Offset(x - initial.size.width / 2f, cy - initial.size.height / 2f))
            }

            // Start- und karierte Ziellinie
            drawLine(onSurface.copy(alpha = 0.35f), Offset(startX, 0f), Offset(startX, size.height), strokeWidth = 2.dp.toPx())
            val sq = 6.dp.toPx()
            val fx = finishX + runnerR - sq
            var y = 0f
            var row = 0
            while (y < size.height) {
                for (col in 0..1) {
                    val dark = (row + col) % 2 == 0
                    drawRect(
                        if (dark) onSurface.copy(alpha = 0.8f) else Color.White,
                        topLeft = Offset(fx + col * sq / 1f - sq / 2f, y),
                        size = Size(sq, sq),
                    )
                }
                y += sq
                row++
            }
        }
    }
}
