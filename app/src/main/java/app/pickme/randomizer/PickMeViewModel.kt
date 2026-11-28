package app.pickme.randomizer

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import kotlin.random.Random

class PickMeViewModel(app: Application) : AndroidViewModel(app) {
    private val storage = Storage(app)

    var items by mutableStateOf(storage.loadItems()); private set
    /** Bereits gezogene Items der aktuellen Runde, in Zieh-Reihenfolge. */
    var drawnIds by mutableStateOf(storage.loadDrawn()); private set
    var round by mutableIntStateOf(storage.round); private set
    var mode by mutableStateOf(storage.mode); private set

    /** Laufende Ziehung (Animation läuft, Ergebnis noch nicht aufgedeckt). */
    var pending by mutableStateOf<DrawResult?>(null); private set
    /** Zuletzt aufgedecktes Ergebnis. */
    var lastResult by mutableStateOf<DrawResult?>(null); private set
    var celebrateToken by mutableStateOf<Long?>(null); private set
    /** true, wenn die laufende Ziehung automatisch eine neue Runde begonnen hat. */
    var roundRestarted by mutableStateOf(false); private set

    private var nextId = (items.maxOfOrNull { it.id } ?: 0L) + 1L
    private var tokenCounter = 0L

    val isDrawing: Boolean get() = pending != null
    val drawnItems: List<Item> get() = drawnIds.mapNotNull { id -> items.firstOrNull { it.id == id } }
    val remaining: List<Item>
        get() {
            val drawn = drawnIds.toSet()
            return items.filter { it.id !in drawn }
        }
    val roundComplete: Boolean get() = items.isNotEmpty() && remaining.isEmpty()
    val totalWeight: Int get() = items.sumOf { it.weight }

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
        if (pool.isEmpty()) {
            beginNewRound()
            roundRestarted = true
            pool = items
        }
        pending = DrawResult(++tokenCounter, pickWeighted(pool), pool)
    }

    fun onRevealed(token: Long) {
        val p = pending ?: return
        if (p.token != token) return
        drawnIds = drawnIds + p.winner.id
        storage.saveDrawn(drawnIds)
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

    /** Manuell neu mischen: alle Items kommen wieder in den Topf. */
    fun newRound() {
        if (isDrawing || drawnIds.isEmpty()) return
        beginNewRound()
    }

    private fun beginNewRound() {
        drawnIds = emptyList()
        storage.saveDrawn(drawnIds)
        round += 1
        storage.round = round
        lastResult = null
    }

    // ---- Items bearbeiten ----

    /** Fügt ein oder mehrere (durch Komma, Semikolon oder Zeilenumbruch getrennte) Items hinzu. */
    fun addItems(raw: String): Int {
        val names = raw.split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (names.isEmpty()) return 0
        items = items + names.map { Item(nextId++, it.take(60), MIN_WEIGHT) }
        itemsChanged()
        return names.size
    }

    fun rename(id: Long, name: String) {
        val n = name.trim().take(60)
        if (n.isEmpty()) return
        items = items.map { if (it.id == id) it.copy(name = n) else it }
        itemsChanged()
    }

    fun setWeight(id: Long, weight: Int) {
        val w = weight.coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        if (items.firstOrNull { it.id == id }?.weight == w) return
        items = items.map { if (it.id == id) it.copy(weight = w) else it }
        itemsChanged()
    }

    fun remove(id: Long) {
        items = items.filterNot { it.id == id }
        if (id in drawnIds) {
            drawnIds = drawnIds - id
            storage.saveDrawn(drawnIds)
        }
        itemsChanged()
    }

    fun resetWeights() {
        items = items.map { it.copy(weight = MIN_WEIGHT) }
        itemsChanged()
    }

    fun clearAll() {
        items = emptyList()
        drawnIds = emptyList()
        storage.saveDrawn(drawnIds)
        round = 1
        storage.round = 1
        itemsChanged()
    }

    private fun itemsChanged() {
        storage.saveItems(items)
        lastResult = null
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
