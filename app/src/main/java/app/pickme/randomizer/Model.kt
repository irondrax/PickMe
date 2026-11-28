package app.pickme.randomizer

const val MIN_WEIGHT = 1
const val MAX_WEIGHT = 10

data class Item(val id: Long, val name: String, val weight: Int)

/** Ein Zieh-Vorgang: der Gewinner steht fest, bevor die Animation läuft. */
data class DrawResult(val token: Long, val winner: Item, val pool: List<Item>)

enum class DisplayMode(val label: String) {
    WHEEL("Glücksrad"),
    REEL("Walze"),
    CHASE("Lauflicht"),
}
