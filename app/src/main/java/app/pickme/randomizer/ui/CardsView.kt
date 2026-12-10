package app.pickme.randomizer.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.pickme.randomizer.DrawResult
import app.pickme.randomizer.Item
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

private const val MAX_CARDS = 24
private const val CARD_ASPECT = 0.7f // Breite / Höhe

/** Karten aufdecken: verdeckte Karten werden gemischt, eine wird groß umgedreht. */
@Composable
fun CardsView(
    pool: List<Item>,
    colorOf: (Item) -> Color,
    pending: DrawResult?,
    winnerId: Long?,
    durationMs: Int,
    onFinished: (Long) -> Unit,
) {
    val count = pool.size.coerceIn(1, MAX_CARDS)
    var slots by remember(count) { mutableStateOf(List(count) { it }) }
    var chosen by remember { mutableStateOf(if (winnerId != null) 0 else null) }
    var revealed by remember { mutableStateOf(pool.firstOrNull { it.id == winnerId }) }
    val lift = remember { Animatable(if (winnerId != null) 1f else 0f) }
    val flip = remember { Animatable(if (winnerId != null) 180f else 0f) }
    var stepMs by remember { mutableIntStateOf(300) }
    val haptic = LocalHapticFeedback.current

    // Neuer Topf ohne Ziehung (Items geändert, Neustart): alle Karten verdeckt zurück.
    LaunchedEffect(pool) {
        if (pending == null && winnerId == null) {
            chosen = null
            revealed = null
            lift.snapTo(0f)
            flip.snapTo(0f)
        }
    }

    LaunchedEffect(pending?.token) {
        val p = pending ?: return@LaunchedEffect
        var completed = false
        try {
            // Aufgedeckte Karte umdrehen und zurücklegen
            val backMs = if (chosen != null) min(500, (durationMs * 0.12f).toInt()) else 0
            if (chosen != null) {
                flip.animateTo(0f, tween(backMs / 2))
                lift.animateTo(0f, tween(backMs / 2))
            }
            chosen = null
            revealed = null
            lift.snapTo(0f)
            flip.snapTo(0f)

            // Mischen
            val shuffleMs = durationMs * 0.55f - backMs
            val steps = (shuffleMs / 320f).toInt().coerceIn(2, 8)
            stepMs = (shuffleMs / steps).toInt().coerceAtLeast(80)
            repeat(steps) {
                slots = slots.shuffled()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                delay(stepMs.toLong())
            }

            // Eine Karte hebt sich in die Mitte und wird umgedreht
            chosen = Random.nextInt(count)
            revealed = p.winner
            lift.animateTo(1f, tween((durationMs * 0.2f).toInt(), easing = FastOutSlowInEasing))
            flip.animateTo(180f, tween((durationMs * 0.25f).toInt(), easing = FastOutSlowInEasing))
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            completed = true
        } finally {
            if (!completed) {
                chosen = null
                revealed = null
            }
        }
        onFinished(p.token)
    }

    val showWinner = winnerId != null && pending == null
    val pulse = if (showWinner) {
        val t = rememberInfiniteTransition(label = "pulse")
        t.animateFloat(1f, 1.04f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "s").value
    } else 1f
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp)) {
        val w = maxWidth
        val h = maxHeight
        val gap = 8.dp
        // Rasterspalten so wählen, dass die Karten möglichst groß werden
        var best = 1
        var cardW = 0.dp
        for (cols in 1..count) {
            val rows = ceil(count / cols.toFloat()).toInt()
            val cw = minOf((w - gap * (cols + 1)) / cols, ((h - gap * (rows + 1)) / rows) * CARD_ASPECT)
            if (cw > cardW) { cardW = cw; best = cols }
        }
        val cols = best
        val rows = ceil(count / cols.toFloat()).toInt()
        val cardH = cardW / CARD_ASPECT
        val gridW = cardW * cols + gap * (cols - 1)
        val gridH = cardH * rows + gap * (rows - 1)
        val left = (w - gridW) / 2
        val top = (h - gridH) / 2
        fun slotOffset(s: Int): IntOffset = with(density) {
            IntOffset(
                (left + (cardW + gap) * (s % cols)).roundToPx(),
                (top + (cardH + gap) * (s / cols)).roundToPx(),
            )
        }
        val center = with(density) { IntOffset(((w - cardW) / 2).roundToPx(), ((h - cardH) / 2).roundToPx()) }
        val bigScale = min((w * 0.62f) / cardW, (h * 0.8f) / cardH).coerceAtLeast(1f)

        for (i in 0 until count) {
            val isChosen = chosen == i
            val target = slotOffset(slots[i])
            val animated by animateIntOffsetAsState(target, tween((stepMs * 0.85f).toInt()), label = "slot")
            val l = if (isChosen) lift.value else 0f
            val pos = IntOffset(
                (animated.x + (center.x - animated.x) * l).roundToInt(),
                (animated.y + (center.y - animated.y) * l).roundToInt(),
            )
            val scale = (1f + (bigScale - 1f) * l) * (if (isChosen && showWinner) pulse else 1f)
            val rot = if (isChosen) flip.value else 0f
            Box(
                Modifier
                    .zIndex(if (isChosen) 1f else 0f)
                    .offset { pos }
                    .size(cardW, cardH)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        rotationY = rot
                        cameraDistance = 16f * this.density
                        alpha = if (chosen != null && !isChosen) 1f - 0.65f * lift.value else 1f
                    },
            ) {
                val front = revealed
                if (isChosen && rot > 90f && front != null) {
                    CardFront(front, colorOf(front), cardW, gold = showWinner, modifier = Modifier.graphicsLayer { rotationY = 180f })
                } else {
                    CardBack(cardW)
                }
            }
        }
    }
}

@Composable
private fun CardBack(cardW: Dp) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val density = LocalDensity.current
    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(cardW * 0.12f))
            .background(Brush.linearGradient(listOf(primary, secondary)))
            .border(BorderStroke(2.dp, Color.White.copy(alpha = 0.8f)), RoundedCornerShape(cardW * 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(cardW * 0.08f)
                .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)), RoundedCornerShape(cardW * 0.08f)),
        )
        Text(
            "?",
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = with(density) { (cardW * 0.45f).toSp() },
        )
    }
}

@Composable
private fun CardFront(item: Item, color: Color, cardW: Dp, gold: Boolean, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    Box(
        modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(cardW * 0.12f))
            .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.85f), color)))
            .border(
                BorderStroke(if (gold) 3.dp else 2.dp, if (gold) WinnerGold else Color.White),
                RoundedCornerShape(cardW * 0.12f),
            )
            .padding(cardW * 0.08f),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            item.name,
            color = Color.White,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            fontSize = with(density) { (cardW * 0.17f).toSp() },
            lineHeight = with(density) { (cardW * 0.2f).toSp() },
        )
    }
}
