package app.pickme.randomizer.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pickme.randomizer.DrawResult
import app.pickme.randomizer.Item
import kotlinx.coroutines.delay
import kotlin.math.ceil

/**
 * Lauflicht über die Liste: ein Lichtpunkt springt der Reihe nach über alle noch
 * verfügbaren Items, wird immer langsamer und bleibt auf dem Gewinner stehen.
 */
@Composable
fun ChaseView(
    allItems: List<Item>,
    drawnIds: Set<Long>,
    pool: List<Item>,
    colorOf: (Item) -> Color,
    pending: DrawResult?,
    winnerId: Long?,
    durationMs: Int,
    onFinished: (Long) -> Unit,
) {
    var lightId by remember { mutableStateOf<Long?>(null) }
    val haptic = LocalHapticFeedback.current
    val gridState = rememberLazyGridState()

    LaunchedEffect(pending?.token) {
        val p = pending ?: return@LaunchedEffect
        val poolIds = p.pool.map { it.id }.toSet()
        val order = allItems.filter { it.id in poolIds }
        if (order.size <= 1) {
            val only = order.firstOrNull()?.id
            repeat(8) { i ->
                lightId = if (i % 2 == 0) only else null
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                delay((durationMs / 8L).coerceIn(40L, 250L))
            }
            lightId = only
        } else {
            val n = order.size
            val winnerIdx = order.indexOfFirst { it.id == p.winner.id }
            val startIdx = order.indexOfFirst { it.id == (lightId ?: winnerId) }.coerceAtLeast(0)
            val minSteps = (durationMs / 190).coerceIn(6, 24)
            val loops = ceil(minSteps.toFloat() / n).toInt().coerceAtLeast(1)
            val steps = loops * n + (winnerIdx - startIdx).mod(n)
            // Schritte werden zum Ende hin deutlich langsamer (Gesamtdauer = eingestellte Dauer).
            val raw = (1..steps).map { s -> val t = s.toFloat() / steps; 1f + 14f * t * t * t }
            val factor = durationMs / raw.sum()
            var idx = startIdx
            for (s in 0 until steps) {
                idx = (idx + 1) % n
                lightId = order[idx].id
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                delay((raw[s] * factor).toLong().coerceAtLeast(22L))
            }
        }
        onFinished(p.token)
    }

    // Das aktive Item im sichtbaren Bereich halten.
    val active = if (pending != null) lightId else winnerId
    LaunchedEffect(active) {
        val i = allItems.indexOfFirst { it.id == active }
        if (i >= 0) {
            val visible = gridState.layoutInfo.visibleItemsInfo.map { it.index }
            if (i !in visible) gridState.scrollToItem(i)
        }
    }

    val showWinner = winnerId != null && pending == null
    val pulse = if (showWinner) {
        val t = rememberInfiniteTransition(label = "pulse")
        t.animateFloat(1f, 1.07f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "s").value
    } else 1f
    val poolIds = pool.map { it.id }.toSet()

    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(8.dp),
    ) {
        items(allItems, key = { it.id }) { item ->
            val isActive = item.id == active
            val isWinner = showWinner && item.id == winnerId
            val isDrawn = item.id in drawnIds && !isWinner
            val available = item.id in poolIds && !isDrawn
            val color = colorOf(item)
            val scale by animateFloatAsState(if (isActive) 1.08f else 1f, tween(90), label = "scale")
            val s = if (isWinner) pulse else scale
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = when {
                    isActive -> color
                    isDrawn -> MaterialTheme.colorScheme.surfaceContainer
                    else -> color.copy(alpha = 0.16f)
                },
                border = when {
                    isWinner -> BorderStroke(4.dp, WinnerGold)
                    isActive -> BorderStroke(3.dp, Color.White)
                    else -> null
                },
                shadowElevation = if (isActive) 8.dp else 0.dp,
                modifier = Modifier
                    .height(64.dp)
                    .graphicsLayer { scaleX = s; scaleY = s },
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(12.dp).clip(CircleShape)
                            .background(if (isActive) Color.White else color.copy(alpha = if (available) 1f else 0.35f)),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        item.name,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (isActive) FontWeight.Black else FontWeight.SemiBold,
                        color = when {
                            isActive -> Color.White
                            isDrawn -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        textDecoration = if (isDrawn) TextDecoration.LineThrough else null,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (isDrawn) {
                        Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
