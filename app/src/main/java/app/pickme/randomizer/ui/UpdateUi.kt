package app.pickme.randomizer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pickme.randomizer.PickMeViewModel
import app.pickme.randomizer.update.UpdateState
import app.pickme.randomizer.update.Updater
import java.io.File

/** Hinweis oben in der Gruppenübersicht, wenn eine neue Version bereitsteht. */
@Composable
fun UpdateBanner(vm: PickMeViewModel) {
    val s = vm.updateState
    val version = when (s) {
        is UpdateState.Available -> s.info.version
        is UpdateState.Downloading -> s.info.version
        is UpdateState.Ready -> s.info.version
        else -> null
    }
    if (version == null || vm.updateBannerDismissed) return
    Card(
        onClick = vm::showUpdateDialog,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Update verfügbar: Version $version", fontWeight = FontWeight.Bold)
                Text(
                    when (s) {
                        is UpdateState.Downloading -> "Wird geladen … ${(s.progress * 100).toInt()} %"
                        is UpdateState.Ready -> "Bereit – tippen zum Installieren"
                        else -> "Tippen zum Aktualisieren"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(onClick = vm::dismissUpdateBanner) {
                Icon(Icons.Filled.Close, contentDescription = "Ausblenden")
            }
        }
    }
}

@Composable
fun UpdateDialog(vm: PickMeViewModel) {
    if (!vm.updateDialogVisible) return
    val context = LocalContext.current
    var needsPermission by remember { mutableStateOf(false) }
    val state = vm.updateState

    fun install(file: File) {
        if (!Updater.canInstall(context)) {
            needsPermission = true
            Updater.openInstallPermission(context)
        } else {
            needsPermission = false
            Updater.install(context, file)
        }
    }

    // Sobald der Download fertig ist, direkt den Installer öffnen.
    LaunchedEffect((state as? UpdateState.Ready)?.file) {
        (state as? UpdateState.Ready)?.let { install(it.file) }
    }

    val title: String
    var confirm: Pair<String, () -> Unit>? = null
    var dismissLabel = "Schließen"
    val body: @Composable () -> Unit

    when (state) {
        UpdateState.Idle, UpdateState.Checking -> {
            title = "Nach Updates suchen"
            body = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(16.dp))
                    Text("Suche nach neuer Version …")
                }
            }
        }
        UpdateState.UpToDate -> {
            title = "Alles aktuell"
            body = { Text("Du hast die neueste Version (${vm.currentVersion}).") }
        }
        is UpdateState.Available -> {
            title = "Version ${state.info.version} verfügbar"
            dismissLabel = "Später"
            confirm = "Aktualisieren" to vm::downloadUpdate
            body = { ReleaseNotes(vm.currentVersion, state.info.notes) }
        }
        is UpdateState.Downloading -> {
            title = "Update wird geladen"
            dismissLabel = "Im Hintergrund"
            body = {
                Column {
                    LinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("${(state.progress * 100).toInt()} %")
                }
            }
        }
        is UpdateState.Ready -> {
            title = "Bereit zur Installation"
            confirm = "Installieren" to { install(state.file) }
            body = {
                Text(
                    if (needsPermission) {
                        "Erlaube PickMe in den Einstellungen, Apps zu installieren („Unbekannte Apps installieren“), " +
                            "und tippe danach auf „Installieren“."
                    } else {
                        "Version ${state.info.version} wurde geladen. Bestätige die Installation im nächsten Fenster. " +
                            "Deine Gruppen und Items bleiben erhalten."
                    },
                )
            }
        }
        is UpdateState.Failed -> {
            title = "Update fehlgeschlagen"
            confirm = "Erneut versuchen" to {
                if (state.info != null) vm.downloadUpdate() else vm.checkForUpdates(manual = true)
            }
            body = { Text(state.message) }
        }
    }

    AlertDialog(
        onDismissRequest = vm::hideUpdateDialog,
        title = { Text(title) },
        text = body,
        confirmButton = {
            confirm?.let { (label, action) -> TextButton(onClick = action) { Text(label) } }
        },
        dismissButton = { TextButton(onClick = vm::hideUpdateDialog) { Text(dismissLabel) } },
    )
}

@Composable
private fun ReleaseNotes(current: String, notes: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Installiert: $current", style = MaterialTheme.typography.bodySmall)
        if (notes.isNotBlank()) {
            Text(
                notes,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
            )
        }
    }
}
