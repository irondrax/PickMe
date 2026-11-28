package app.pickme.randomizer

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.pickme.randomizer.update.UpdateState
import app.pickme.randomizer.update.Updater
import kotlinx.coroutines.launch
import java.io.IOException
import java.text.Collator
import java.util.Locale
import kotlin.random.Random

class PickMeViewModel(app: Application) : AndroidViewModel(app) {
    private val storage = Storage(app)

    var groups by mutableStateOf(storage.loadGroups()); private set
    /** Aktuell geöffnete Gruppe, oder null für die Gruppenübersicht. */
    var openGroupId by mutableStateOf<Long?>(null); private set
    var mode by mutableStateOf(storage.mode); private set

    /** Laufende Ziehung (Animation läuft, Ergebnis noch nicht aufgedeckt). */
    var pending by mutableStateOf<DrawResult?>(null); private set
    /** Zuletzt aufgedecktes Ergebnis. */
    var lastResult by mutableStateOf<DrawResult?>(null); private set
    var celebrateToken by mutableStateOf<Long?>(null); private set
    /** true, wenn die laufende Ziehung automatisch eine neue Runde begonnen hat. */
    var roundRestarted by mutableStateOf(false); private set

    private var nextGroupId = (groups.maxOfOrNull { it.id } ?: 0L) + 1L
    private var nextItemId = (groups.flatMap { it.items }.maxOfOrNull { it.id } ?: 0L) + 1L
    private var tokenCounter = 0L
    private var undoSnapshot: Group? = null

    // ---- Updates ----

    val currentVersion: String = Updater.currentVersion(app)
    var updateState by mutableStateOf<UpdateState>(UpdateState.Idle); private set
    var updateDialogVisible by mutableStateOf(false); private set
    var updateBannerDismissed by mutableStateOf(false); private set

    var autoUpdateCheck by mutableStateOf(storage.autoUpdateCheck); private set
    var settingsOpen by mutableStateOf(false); private set
    /** Dauer der Zieh-Animation in Millisekunden. */
    var animationMs by mutableStateOf(storage.animationMs.coerceIn(MIN_ANIMATION_MS, MAX_ANIMATION_MS)); private set

    fun setAnimationDuration(ms: Int) {
        val v = ms.coerceIn(MIN_ANIMATION_MS, MAX_ANIMATION_MS)
        if (v == animationMs) return
        animationMs = v
        storage.animationMs = v
    }

    init {
        if (autoUpdateCheck) checkForUpdates(manual = false)
    }

    fun setAutoUpdate(enabled: Boolean) {
        autoUpdateCheck = enabled
        storage.autoUpdateCheck = enabled
    }

    fun openSettings() {
        settingsOpen = true
    }

    fun closeSettings() {
        settingsOpen = false
    }

    /** Sucht nach einer neueren Version. Automatische Suche bleibt bei Fehlern stumm. */
    fun checkForUpdates(manual: Boolean) {
        if (manual) updateDialogVisible = true
        val s = updateState
        if (s is UpdateState.Checking || s is UpdateState.Downloading || s is UpdateState.Ready) return
        updateState = UpdateState.Checking
        viewModelScope.launch {
            updateState = try {
                val info = Updater.fetchLatest()
                if (info != null && Updater.isNewer(info.version, currentVersion)) {
                    UpdateState.Available(info)
                } else {
                    UpdateState.UpToDate
                }
            } catch (e: Exception) {
                if (manual) UpdateState.Failed("Keine Verbindung zu GitHub. Bitte Internet prüfen.", null)
                else UpdateState.Idle
            }
        }
    }

    fun downloadUpdate() {
        val info = when (val s = updateState) {
            is UpdateState.Available -> s.info
            is UpdateState.Failed -> s.info
            else -> null
        } ?: return checkForUpdates(manual = true)
        updateState = UpdateState.Downloading(info, 0f)
        viewModelScope.launch {
            updateState = try {
                val file = Updater.download(getApplication(), info) { p ->
                    updateState = UpdateState.Downloading(info, p)
                }
                UpdateState.Ready(info, file)
            } catch (e: IOException) {
                UpdateState.Failed(e.message ?: "Download fehlgeschlagen.", info)
            } catch (e: Exception) {
                UpdateState.Failed("Download fehlgeschlagen.", info)
            }
        }
    }

    fun showUpdateDialog() {
        updateDialogVisible = true
    }

    fun hideUpdateDialog() {
        updateDialogVisible = false
    }

    fun dismissUpdateBanner() {
        updateBannerDismissed = true
    }

    // ---- Aktuelle Gruppe ----

    val group: Group? get() = groups.firstOrNull { it.id == openGroupId }
    val items: List<Item> get() = group?.items ?: emptyList()
    val drawnIds: List<Long> get() = group?.drawnIds ?: emptyList()
    val round: Int get() = group?.round ?: 1

    val isDrawing: Boolean get() = pending != null
    val drawnItems: List<Item> get() = drawnIds.mapNotNull { id -> items.firstOrNull { it.id == id } }
    val remaining: List<Item>
        get() {
            val drawn = drawnIds.toSet()
            return items.filter { it.id !in drawn }
        }
    val roundComplete: Boolean get() = items.isNotEmpty() && remaining.isEmpty()
    val totalWeight: Int get() = items.sumOf { it.weight }
    val hasResults: Boolean get() = isDrawing || drawnIds.isNotEmpty() || round > 1

    private fun updateGroup(transform: (Group) -> Group) {
        val id = openGroupId ?: return
        groups = groups.map { if (it.id == id) transform(it) else it }
        storage.saveGroups(groups)
    }

    // ---- Gruppen ----

    private val collator = Collator.getInstance(Locale.GERMAN).apply { strength = Collator.SECONDARY }

    /** Gruppen alphabetisch. */
    val sortedGroups: List<Group> get() = groups.sortedWith(compareBy(collator) { it.name })

    fun openGroup(id: Long) {
        resetTransient()
        openGroupId = id
    }

    fun closeGroup() {
        resetTransient()
        openGroupId = null
    }

    fun createGroup(name: String): Long {
        val g = Group(id = nextGroupId++, name = name.trim().ifEmpty { "Neue Gruppe" }.take(40))
        groups = groups + g
        storage.saveGroups(groups)
        return g.id
    }

    fun renameGroup(id: Long, name: String) {
        val n = name.trim().take(40)
        if (n.isEmpty()) return
        groups = groups.map { if (it.id == id) it.copy(name = n) else it }
        storage.saveGroups(groups)
    }

    fun duplicateGroup(id: Long) {
        val src = groups.firstOrNull { it.id == id } ?: return
        val copy = Group(
            id = nextGroupId++,
            name = "${src.name} (Kopie)".take(40),
            items = src.items.map { it.copy(id = nextItemId++) },
        )
        groups = groups + copy
        storage.saveGroups(groups)
    }

    fun deleteGroup(id: Long) {
        if (openGroupId == id) closeGroup()
        groups = groups.filterNot { it.id == id }
        storage.saveGroups(groups)
    }

    private fun resetTransient() {
        pending = null
        lastResult = null
        celebrateToken = null
        roundRestarted = false
        undoSnapshot = null
    }

    // ---- Ziehen ----

    fun selectMode(m: DisplayMode) {
        if (isDrawing) return
        mode = m
        storage.mode = m
    }

    /**
     * Zieht ein Item aus den noch nicht gezogenen Items (gewichtet).
     * Sind alle dran gewesen, beginnt automatisch eine neue Runde.
     */
    fun draw() {
        if (isDrawing || items.isEmpty()) return
        var pool = remaining
        roundRestarted = false
        undoSnapshot = null
        if (pool.isEmpty()) {
            updateGroup { it.copy(drawnIds = emptyList(), round = it.round + 1) }
            lastResult = null
            roundRestarted = true
            pool = items
        }
        pending = DrawResult(++tokenCounter, pickWeighted(pool), pool)
    }

    fun onRevealed(token: Long) {
        val p = pending ?: return
        if (p.token != token) return
        updateGroup {
            it.copy(drawnIds = it.drawnIds + p.winner.id, spins = it.spins + 1, lastUsed = System.currentTimeMillis())
        }
        lastResult = p
        pending = null
        celebrateToken = p.token
    }

    fun cancelPending() {
        pending = null
    }

    fun consumeCelebration() {
        celebrateToken = null
    }

    /** Setzt alle Ergebnisse der Gruppe zurück (jederzeit, auch während der Animation). */
    fun resetResults() {
        val g = group ?: return
        undoSnapshot = g
        pending = null
        lastResult = null
        celebrateToken = null
        roundRestarted = false
        updateGroup { it.copy(drawnIds = emptyList(), round = 1) }
    }

    fun undoReset() {
        val snap = undoSnapshot ?: return
        undoSnapshot = null
        if (isDrawing) return
        updateGroup { it.copy(drawnIds = snap.drawnIds.filter { id -> it.items.any { i -> i.id == id } }, round = snap.round) }
    }

    // ---- Items der aktuellen Gruppe ----

    /** Fügt ein oder mehrere (durch Komma, Semikolon oder Zeilenumbruch getrennte) Items hinzu. */
    fun addItems(raw: String): Int {
        val names = raw.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (names.isEmpty()) return 0
        val new = names.map { Item(nextItemId++, it.take(60), MIN_WEIGHT) }
        itemsChanged { it.copy(items = it.items + new) }
        return names.size
    }

    fun rename(id: Long, name: String) {
        val n = name.trim().take(60)
        if (n.isEmpty()) return
        itemsChanged { g -> g.copy(items = g.items.map { if (it.id == id) it.copy(name = n) else it }) }
    }

    fun setWeight(id: Long, weight: Int) {
        val w = weight.coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        if (items.firstOrNull { it.id == id }?.weight == w) return
        itemsChanged { g -> g.copy(items = g.items.map { if (it.id == id) it.copy(weight = w) else it }) }
    }

    fun remove(id: Long) {
        itemsChanged { g -> g.copy(items = g.items.filterNot { it.id == id }, drawnIds = g.drawnIds - id) }
    }

    fun sortItems(sort: ItemSort) {
        itemsChanged { g ->
            val byName = compareBy<Item, String>(collator) { it.name }
            val sorted = when (sort) {
                ItemSort.NAME_ASC -> g.items.sortedWith(byName)
                ItemSort.NAME_DESC -> g.items.sortedWith(byName.reversed())
                ItemSort.WEIGHT_DESC -> g.items.sortedWith(compareByDescending<Item> { it.weight }.then(byName))
                ItemSort.WEIGHT_ASC -> g.items.sortedWith(compareBy<Item> { it.weight }.then(byName))
                ItemSort.SHUFFLE -> {
                    var shuffled = g.items.shuffled()
                    // Bei mehr als 2 Items sicherstellen, dass sich sichtbar etwas ändert.
                    repeat(5) { if (g.items.size > 2 && shuffled == g.items) shuffled = g.items.shuffled() }
                    shuffled
                }
            }
            g.copy(items = sorted)
        }
    }

    fun resetWeights() {
        itemsChanged { g -> g.copy(items = g.items.map { it.copy(weight = MIN_WEIGHT) }) }
    }

    fun clearAll() {
        itemsChanged { it.copy(items = emptyList(), drawnIds = emptyList(), round = 1) }
    }

    private fun itemsChanged(transform: (Group) -> Group) {
        updateGroup(transform)
        lastResult = null
        undoSnapshot = null
    }

    private fun pickWeighted(pool: List<Item>): Item {
        val total = pool.sumOf { it.weight }
        var r = Random.nextInt(total)
        for (item in pool) {
            r -= item.weight
            if (r < 0) return item
        }
        return pool.last()
    }
}
