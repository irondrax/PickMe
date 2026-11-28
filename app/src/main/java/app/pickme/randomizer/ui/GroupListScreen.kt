package app.pickme.randomizer.ui

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pickme.randomizer.Group
import app.pickme.randomizer.Item
import app.pickme.randomizer.PickMeViewModel
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupListScreen(vm: PickMeViewModel) {
    var creating by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Group?>(null) }
    var deleteTarget by remember { mutableStateOf<Group?>(null) }
    var appMenu by remember { mutableStateOf(false) }
    val groups = vm.sortedGroups

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("PickMe", fontWeight = FontWeight.Black) },
                actions = {
                    Box {
                        IconButton(onClick = { appMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Menü")
                        }
                        DropdownMenu(expanded = appMenu, onDismissRequest = { appMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Nach Updates suchen") },
                                onClick = { appMenu = false; vm.checkForUpdates(manual = true) },
                            )
                            DropdownMenuItem(
                                text = { Text("Version ${vm.currentVersion}") },
                                onClick = {},
                                enabled = false,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Neue Gruppe") },
            )
        },
    ) { padding ->
      Column(Modifier.fillMaxSize().padding(padding)) {
        UpdateBanner(vm)
        if (groups.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("🎡", fontSize = 64.sp)
                Spacer(Modifier.height(12.dp))
                Text("Noch keine Gruppen", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Eine Gruppe ist eine eigene Liste mit Items, z. B. „Klasse 3b“ oder „Mittagessen“.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
                Button(onClick = { creating = true }) { Text("Gruppe erstellen") }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(groups, key = { it.id }) { g ->
                    GroupCard(
                        group = g,
                        onOpen = { vm.openGroup(g.id) },
                        onRename = { renameTarget = g },
                        onDuplicate = { vm.duplicateGroup(g.id) },
                        onDelete = { deleteTarget = g },
                    )
                }
            }
        }
      }
    }

    if (creating) {
        NameDialog(
            title = "Neue Gruppe",
            initial = "",
            confirmLabel = "Erstellen",
            onConfirm = { creating = false; vm.openGroup(vm.createGroup(it)) },
            onDismiss = { creating = false },
        )
    }
    renameTarget?.let { g ->
        NameDialog(
            title = "Gruppe umbenennen",
            initial = g.name,
            confirmLabel = "Speichern",
            onConfirm = { vm.renameGroup(g.id, it); renameTarget = null },
            onDismiss = { renameTarget = null },
        )
    }
    deleteTarget?.let { g ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("„${g.name}“ löschen?") },
            text = { Text("Die Gruppe und ihre ${g.items.size} Items werden endgültig entfernt.") },
            confirmButton = {
                TextButton(onClick = { vm.deleteGroup(g.id); deleteTarget = null }) { Text("Löschen") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun GroupCard(
    group: Group,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val n = group.items.size
    val drawn = group.drawnIds.count { id -> group.items.any { it.id == id } }
    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(Modifier.fillMaxWidth().height(140.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = 18.dp, top = 14.dp, bottom = 4.dp)) {
                Text(
                    group.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (n == 0) "Noch keine Items" else "$n Items · Runde ${group.round} · $drawn/$n gezogen",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (n > 0) {
                    LinearProgressIndicator(
                        progress = { drawn.toFloat() / n },
                        modifier = Modifier.padding(top = 8.dp, end = 8.dp).fillMaxWidth().height(4.dp),
                        strokeCap = StrokeCap.Round,
                        drawStopIndicator = {},
                    )
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (group.spins == 0) "Noch nie gezogen"
                        else "${group.spins}× gezogen · " + DateUtils.getRelativeTimeSpanString(
                            group.lastUsed, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box {
                        IconButton(onClick = { menu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Optionen")
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Umbenennen") }, onClick = { menu = false; onRename() })
                            DropdownMenuItem(text = { Text("Duplizieren") }, onClick = { menu = false; onDuplicate() })
                            DropdownMenuItem(text = { Text("Löschen") }, onClick = { menu = false; onDelete() })
                        }
                    }
                }
            }
            WheelPreview(group.items, Modifier.padding(12.dp).size(116.dp))
        }
    }
}

/** Kleines Rad als Vorschau der Gruppe. */
@Composable
private fun WheelPreview(items: List<Item>, modifier: Modifier = Modifier) {
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val ring = MaterialTheme.colorScheme.surfaceContainer
    Canvas(modifier) {
        val r = size.minDimension / 2f - 4.dp.toPx()
        val c = center
        drawCircle(ring, r + 4.dp.toPx(), c)
        if (items.isEmpty()) {
            drawCircle(empty, r, c)
        } else {
            val total = items.sumOf { it.weight }.toFloat()
            var start = -90f
            val topLeft = Offset(c.x - r, c.y - r)
            val arc = Size(2 * r, 2 * r)
            items.forEachIndexed { i, item ->
                val sweep = item.weight / total * 360f
                drawArc(segmentColor(i), start, sweep + 0.5f, true, topLeft, arc)
                start += sweep
            }
            if (items.size in 2..40) {
                start = -90f
                items.forEach { item ->
                    val a = Math.toRadians(start.toDouble())
                    drawLine(
                        Color.White.copy(alpha = 0.8f), c,
                        Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat()),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                    start += item.weight / total * 360f
                }
            }
        }
        drawCircle(Color.White, r * 0.2f, c)
        drawCircle(accent, r * 0.13f, c)
        drawCircle(accent.copy(alpha = 0.6f), r + 4.dp.toPx(), c, style = Stroke(2.dp.toPx()))
    }
}

@Composable
fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) onConfirm(text) }),
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
    LaunchedEffect(Unit) { focus.requestFocus() }
}
