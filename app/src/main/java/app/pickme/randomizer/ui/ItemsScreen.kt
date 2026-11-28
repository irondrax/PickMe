package app.pickme.randomizer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pickme.randomizer.Item
import app.pickme.randomizer.ItemSort
import app.pickme.randomizer.MAX_WEIGHT
import app.pickme.randomizer.MIN_WEIGHT
import app.pickme.randomizer.PickMeViewModel
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ItemsScreen(vm: PickMeViewModel) {
    var input by rememberSaveable { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<Item?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    val add = { if (vm.addItems(input) > 0) input = "" }
    val drawn = vm.drawnIds.toSet()
    val total = vm.totalWeight.coerceAtLeast(1)

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                label = { Text("Name hinzufügen") },
                placeholder = { Text("z. B. Anna, Ben, Carla") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { add() }),
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = add,
                enabled = input.isNotBlank(),
                modifier = Modifier.padding(top = 8.dp).size(52.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Hinzufügen")
            }
        }
        Text(
            "Mehrere Namen mit Komma trennen. Das Gewicht legt fest, wie wahrscheinlich ein Item " +
                "früher gezogen wird – pro Runde kommt trotzdem jedes Item genau einmal dran.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${vm.items.size} Items",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Box {
                TextButton(onClick = { sortMenu = true }, enabled = vm.items.size > 1) {
                    Text("Sortieren ▾")
                }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    ItemSort.entries.forEach { sort ->
                        DropdownMenuItem(
                            text = { Text(if (sort == ItemSort.SHUFFLE) "🔀  ${sort.label}" else sort.label) },
                            onClick = { sortMenu = false; vm.sortItems(sort) },
                        )
                    }
                }
            }
            Box {
                IconButton(onClick = { moreMenu = true }, enabled = vm.items.isNotEmpty()) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Weitere Optionen")
                }
                DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Alle Gewichte auf 1×") },
                        enabled = vm.items.any { it.weight != MIN_WEIGHT },
                        onClick = { moreMenu = false; vm.resetWeights() },
                    )
                    DropdownMenuItem(
                        text = { Text("Alle Items löschen") },
                        onClick = { moreMenu = false; confirmClear = true },
                    )
                }
            }
        }

        if (vm.items.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "Noch keine Items.\nFüge oben Namen hinzu.",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                itemsIndexed(vm.items, key = { _, it -> it.id }) { index, item ->
                    ItemCard(
                        item = item,
                        color = segmentColor(index),
                        chance = item.weight * 100f / total,
                        drawn = item.id in drawn,
                        onRename = { renameTarget = item },
                        onWeight = { vm.setWeight(item.id, it) },
                        onDelete = { vm.remove(item.id) },
                    )
                }
            }
        }
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Umbenennen") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
            confirmButton = {
                TextButton(
                    onClick = { vm.rename(target.id, text); renameTarget = null },
                    enabled = text.isNotBlank(),
                ) { Text("Speichern") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Abbrechen") } },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Alle Items löschen?") },
            text = { Text("Die Liste und der Fortschritt der Runde werden entfernt.") },
            confirmButton = {
                TextButton(onClick = { vm.clearAll(); confirmClear = false }) { Text("Löschen") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun ItemCard(
    item: Item,
    color: Color,
    chance: Float,
    drawn: Boolean,
    onRename: () -> Unit,
    onWeight: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f).clickable(onClick = onRename).padding(vertical = 6.dp)) {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (drawn) {
                        Text(
                            "✓ in dieser Runde gezogen",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    formatPercent(chance),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Löschen")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Gewicht", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = item.weight.toFloat(),
                    onValueChange = { onWeight(it.roundToInt()) },
                    valueRange = MIN_WEIGHT.toFloat()..MAX_WEIGHT.toFloat(),
                    steps = MAX_WEIGHT - MIN_WEIGHT - 1,
                    colors = SliderDefaults.colors(
                        thumbColor = color,
                        activeTrackColor = color,
                        activeTickColor = Color.White.copy(alpha = 0.6f),
                    ),
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                )
                Text(
                    "${item.weight}×",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.width(36.dp),
                )
            }
        }
    }
}

private fun formatPercent(p: Float): String =
    if (p < 10f) String.format(Locale.GERMANY, "%.1f %%", p) else String.format(Locale.GERMANY, "%.0f %%", p)
