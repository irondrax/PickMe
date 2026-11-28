package app.pickme.randomizer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pickme.randomizer.PickMeViewModel
import app.pickme.randomizer.update.UpdateState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: PickMeViewModel) {
    BackHandler { vm.closeSettings() }
    val uri = LocalUriHandler.current
    val transparent = ListItemDefaults.colors(containerColor = Color.Transparent)

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = vm::closeSettings) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                },
                title = { Text("Einstellungen", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            SectionTitle("Updates")
            ListItem(
                headlineContent = { Text("Installierte Version") },
                supportingContent = { Text(vm.currentVersion) },
                colors = transparent,
            )
            ListItem(
                headlineContent = { Text("Nach Updates suchen") },
                supportingContent = { Text(updateStatus(vm.updateState)) },
                trailingContent = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                colors = transparent,
                modifier = Modifier.clickable {
                    when (vm.updateState) {
                        is UpdateState.Available, is UpdateState.Downloading, is UpdateState.Ready -> vm.showUpdateDialog()
                        else -> vm.checkForUpdates(manual = true)
                    }
                },
            )
            ListItem(
                headlineContent = { Text("Beim Start automatisch suchen") },
                supportingContent = { Text("Zeigt einen Hinweis, wenn eine neue Version bereitsteht") },
                trailingContent = { Switch(checked = vm.autoUpdateCheck, onCheckedChange = vm::setAutoUpdate) },
                colors = transparent,
                modifier = Modifier.clickable { vm.setAutoUpdate(!vm.autoUpdateCheck) },
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionTitle("Über")
            ListItem(
                headlineContent = { Text("Projekt auf GitHub") },
                supportingContent = { Text("github.com/irondrax/PickMe") },
                colors = transparent,
                modifier = Modifier.clickable { uri.openUri("https://github.com/irondrax/PickMe") },
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

private fun updateStatus(state: UpdateState): String = when (state) {
    UpdateState.Idle -> "Tippen, um zu prüfen"
    UpdateState.Checking -> "Suche …"
    UpdateState.UpToDate -> "Du hast die neueste Version"
    is UpdateState.Available -> "Version ${state.info.version} verfügbar – tippen zum Aktualisieren"
    is UpdateState.Downloading -> "Wird geladen … ${(state.progress * 100).toInt()} %"
    is UpdateState.Ready -> "Version ${state.info.version} bereit zur Installation"
    is UpdateState.Failed -> state.message
}
