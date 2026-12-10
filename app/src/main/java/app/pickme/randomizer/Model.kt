package app.pickme.randomizer

const val MIN_WEIGHT = 1
const val MAX_WEIGHT = 10

const val MIN_ANIMATION_MS = 500
const val MAX_ANIMATION_MS = 8000
const val DEFAULT_ANIMATION_MS = 3000

data class Item(val id: Long, val name: String, val weight: Int)

/** Eine Gruppe mit eigenen Items und eigenem Rundenfortschritt. */
data class Group(
    val id: Long,
    val name: String,
    val items: List<Item> = emptyList(),
    /** Bereits gezogene Items der aktuellen Runde, in Zieh-Reihenfolge. */
    val drawnIds: List<Long> = emptyList(),
    val round: Int = 1,
    val spins: Int = 0,
    val lastUsed: Long = System.currentTimeMillis(),
)

/** Ein Zieh-Vorgang: der Gewinner steht fest, bevor die Animation läuft. */
data class DrawResult(val token: Long, val winner: Item, val pool: List<Item>)

enum class DisplayMode(val label: String, val emoji: String) {
    WHEEL("Glücksrad", "🎡"),
    REEL("Walze", "🎰"),
    CHASE("Lauflicht", "💡"),
    DRUM("Lostrommel", "🎱"),
    RACE("Rennen", "🏁"),
    CARDS("Karten", "🃏"),
}

enum class ItemSort(val label: String) {
    NAME_ASC("Name A → Z"),
    NAME_DESC("Name Z → A"),
    WEIGHT_DESC("Gewicht: hoch → niedrig"),
    WEIGHT_ASC("Gewicht: niedrig → hoch"),
    SHUFFLE("Zufällig anordnen"),
}
