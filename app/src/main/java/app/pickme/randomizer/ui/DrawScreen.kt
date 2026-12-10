package app.pickme.randomizer.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pickme.randomizer.DisplayMode
import app.pickme.randomizer.Item
import app.pickme.randomizer.PickMeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawScreen(vm: PickMeViewModel, onEditItems: () -> Unit) {
    val duration = vm.animationMs
    // Verlässt man den Bildschirm mitten in der Animation, wird die Ziehung verworfen.
    DisposableEffect(Unit) { onDispose { vm.cancelPending() } }

    val items = vm.items
    val colors = remember(items) { items.mapIndexed { i, it -> it.id to segmentColor(i) }.toMap() }
    val colorOf: (Item) -> Color = { colors[it.id] ?: segmentColor(0) }
    val pending = vm.pending
    val last = vm.lastResult
    val pool = (pending ?: last)?.pool ?: vm.remaining.ifEmpty { items }
    val winnerId = if (pending == null) last?.winner?.id else null

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ModeChips(vm.mode, enabled = !vm.isDrawing, onSelect = vm::selectMode)

            if (items.isEmpty()) {
                Column(
                    Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("🎲", fontSize = 64.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Noch keine Items vorhanden.",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onEditItems) { Text("Items hinzufügen") }
                }
            } else {
                RoundStatus(
                    round = vm.round,
                    drawn = vm.drawnItems.size,
                    total = items.size,
                )

                Box(
                    Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when (vm.mode) {
                        DisplayMode.WHEEL -> WheelView(pool, colorOf, pending, winnerId, duration, vm::onRevealed)
                        DisplayMode.REEL -> ReelView(pool, colorOf, pending, winnerId, duration, vm::onRevealed)
                        DisplayMode.CHASE -> ChaseView(
                            allItems = items,
                            drawnIds = vm.drawnIds.toSet(),
                            pool = pool,
                            colorOf = colorOf,
                            pending = pending,
                            winnerId = winnerId,
                            durationMs = duration,
                            onFinished = vm::onRevealed,
                        )
                        DisplayMode.DRUM -> DrumView(pool, colorOf, pending, winnerId, duration, vm::onRevealed)
                        DisplayMode.RACE -> RaceView(pool, colorOf, pending, winnerId, duration, vm::onRevealed)
                        DisplayMode.CARDS -> CardsView(pool, colorOf, pending, winnerId, duration, vm::onRevealed)
                    }
                }

                ResultArea(vm)
                History(vm.drawnItems, colorOf)

                Button(
                    onClick = vm::draw,
                    enabled = !vm.isDrawing,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                ) {
                    Text(
                        when {
                            vm.isDrawing -> "…"
                            vm.roundComplete -> "Neu mischen & los!"
                            else -> "Los!"
                        },
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        vm.celebrateToken?.let { Confetti(it, onDone = vm::consumeCelebration) }
    }
}

/** Horizontal scrollbare Auswahl der Darstellung. */
@Composable
private fun ModeChips(mode: DisplayMode, enabled: Boolean, onSelect: (DisplayMode) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(Unit) { state.scrollToItem(mode.ordinal) }
    LazyRow(
        state = state,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(DisplayMode.entries) { m ->
            FilterChip(
                selected = mode == m,
                onClick = { onSelect(m) },
                enabled = enabled,
                label = { Text("${m.emoji}  ${m.label}", maxLines = 1) },
            )
        }
    }
}

@Composable
private fun RoundStatus(round: Int, drawn: Int, total: Int) {
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Runde $round",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            Text(
                if (drawn >= total) "alle dran ✓" else "$drawn/$total gezogen",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else drawn.toFloat() / total },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(6.dp),
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
            drawStopIndicator = {},
        )
    }
}

private data class ResultText(val key: Long, val caption: String, val main: String?, val big: Boolean)

@Composable
private fun ResultArea(vm: PickMeViewModel) {
    val pending = vm.pending
    val last = vm.lastResult
    val state = when {
        pending != null -> ResultText(
            -pending.token,
            if (vm.roundRestarted) "Alle waren dran – Runde ${vm.round} beginnt!" else "Und es wird …",
            null,
            false,
        )
        last != null -> ResultText(
            last.token,
            if (vm.roundComplete) "Letztes Item der Runde 🎉" else "Ausgewählt",
            last.winner.name,
            true,
        )
        vm.roundComplete -> ResultText(0, "Alle Items waren dran!", "Nächster Klick mischt neu", false)
        else -> ResultText(0, "Bereit?", "Tippe auf „Los!“", false)
    }
    AnimatedContent(
        targetState = state,
        transitionSpec = {
            (fadeIn(tween(250)) + scaleIn(spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.6f))
                .togetherWith(fadeOut(tween(120)))
        },
        contentKey = { it.key },
        modifier = Modifier.fillMaxWidth().height(84.dp),
        label = "result",
    ) { s ->
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                s.caption,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            s.main?.let {
                Text(
                    it,
                    style = if (s.big) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = if (s.big) FontWeight.Black else FontWeight.Medium,
                    color = if (s.big) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun History(drawn: List<Item>, colorOf: (Item) -> Color) {
    val listState = rememberLazyListState()
    LaunchedEffect(drawn.size) { if (drawn.isNotEmpty()) listState.animateScrollToItem(drawn.size - 1) }
    Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.CenterStart) {
        if (drawn.isEmpty()) {
            Text(
                "In dieser Runde wurde noch nichts gezogen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        } else {
            LazyRow(state = listState, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(drawn, key = { _, it -> it.id }) { i, item ->
                    Surface(shape = CircleShape, color = colorOf(item).copy(alpha = 0.2f)) {
                        Text(
                            "${i + 1}. ${item.name}",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
