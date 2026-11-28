package app.pickme.randomizer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import app.pickme.randomizer.Group
import app.pickme.randomizer.PickMeViewModel

@Composable
fun PickMeApp(vm: PickMeViewModel) {
    // Bildschirm: 0 = Gruppenübersicht, 1 = Einstellungen, sonst Gruppen-ID + 2
    val screen = when {
        vm.settingsOpen -> 1L
        vm.openGroupId != null -> vm.openGroupId!! + 2L
        else -> 0L
    }
    AnimatedContent(
        targetState = screen,
        transitionSpec = {
            val forward = targetState != 0L
            (slideInHorizontally(tween(260)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(260)))
                .togetherWith(ExitTransition.None)
        },
        label = "nav",
    ) { s ->
        val group = if (s >= 2L) vm.groups.firstOrNull { it.id == s - 2L } else null
        when {
            s == 1L -> SettingsScreen(vm)
            group != null -> GroupScreen(vm, group)
            else -> GroupListScreen(vm)
        }
    }
    UpdateDialog(vm)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupScreen(vm: PickMeViewModel, group: Group) {
    var tab by rememberSaveable(group.id) { mutableIntStateOf(if (group.items.isEmpty()) 1 else 0) }
    var renaming by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    BackHandler { vm.closeGroup() }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = vm::closeGroup) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück zu den Gruppen")
                    }
                },
                title = {
                    Text(
                        group.name,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { renaming = true },
                    )
                },
                actions = {
                    TextButton(
                        onClick = {
                            vm.resetResults()
                            scope.launch {
                                snackbar.currentSnackbarData?.dismiss()
                                val r = snackbar.showSnackbar(
                                    "Ergebnisse zurückgesetzt",
                                    actionLabel = "Rückgängig",
                                    duration = SnackbarDuration.Short,
                                )
                                if (r == SnackbarResult.ActionPerformed) vm.undoReset()
                            }
                        },
                        enabled = vm.hasResults,
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Neustart")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    enabled = !vm.isDrawing,
                    icon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                    label = { Text("Ziehen") },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    enabled = !vm.isDrawing,
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    label = { Text("Items (${group.items.size})") },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                0 -> DrawScreen(vm, onEditItems = { tab = 1 })
                else -> ItemsScreen(vm)
            }
        }
    }

    if (renaming) {
        NameDialog(
            title = "Gruppe umbenennen",
            initial = group.name,
            confirmLabel = "Speichern",
            onConfirm = { vm.renameGroup(group.id, it); renaming = false },
            onDismiss = { renaming = false },
        )
    }
}
