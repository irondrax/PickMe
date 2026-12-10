package app.pickme.randomizer

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[PickMeViewModel::class.java]

    private fun setup(mode: DisplayMode) {
        rule.runOnUiThread {
            vm.openGroup(vm.createGroup("Klasse 3b"))
            vm.addItems("Anna, Ben, Carla, David, Emma, Finn")
            vm.items.first { it.name == "Carla" }.let { vm.setWeight(it.id, 4) }
            vm.selectMode(mode)
        }
        rule.onNodeWithText("Ziehen").performClick()
        rule.waitForIdle()
    }

    private fun shoot(name: String) =
        rule.onRoot().captureRoboImage("build/screenshots/$name.png")

    private fun drawAndCapture(prefix: String, midMs: Long) {
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Los!").performClick()
        rule.mainClock.advanceTimeBy(midMs)
        shoot("${prefix}_2_spinning")
        rule.mainClock.advanceTimeBy(7000)
        shoot("${prefix}_3_result")
        rule.mainClock.autoAdvance = true
    }

    @Test
    fun wheel() {
        setup(DisplayMode.WHEEL)
        shoot("wheel_1_idle")
        drawAndCapture("wheel", 1500)
    }

    @Test
    fun reel() {
        setup(DisplayMode.REEL)
        shoot("reel_1_idle")
        drawAndCapture("reel", 1200)
    }

    @Test
    fun chase() {
        setup(DisplayMode.CHASE)
        shoot("chase_1_idle")
        drawAndCapture("chase", 1500)
    }

    @Test
    fun drum() {
        setup(DisplayMode.DRUM)
        shoot("drum_1_idle")
        drawAndCapture("drum", 1200)
    }

    @Test
    fun race() {
        setup(DisplayMode.RACE)
        shoot("race_1_idle")
        drawAndCapture("race", 1800)
    }

    @Test
    fun cards() {
        setup(DisplayMode.CARDS)
        shoot("cards_1_idle")
        drawAndCapture("cards", 2600)
    }

    @Test
    fun groupList() {
        setup(DisplayMode.WHEEL)
        rule.runOnUiThread { vm.closeGroup() }
        rule.waitForIdle()
        shoot("groups")
    }

    @Test
    fun itemsScreen() {
        setup(DisplayMode.WHEEL)
        rule.onNodeWithText("Items (6)").performClick()
        rule.waitForIdle()
        shoot("items")
    }

    /** Jedes Item kommt pro Runde genau einmal dran, danach wird neu gemischt. */
    @Test
    fun everyItemOncePerRound() {
        rule.runOnUiThread {
            vm.openGroup(vm.createGroup("Test"))
            vm.addItems("A, B, C, D, E")
            vm.setWeight(vm.items[0].id, 10)
        }
        repeat(3) { round ->
            val seen = mutableListOf<String>()
            repeat(5) {
                rule.runOnUiThread {
                    vm.draw()
                    val p = vm.pending!!
                    vm.onRevealed(p.token)
                    seen += p.winner.name
                }
            }
            assertEquals(listOf("A", "B", "C", "D", "E"), seen.sorted())
            assertEquals(round + 1, vm.round)
        }
    }
}
