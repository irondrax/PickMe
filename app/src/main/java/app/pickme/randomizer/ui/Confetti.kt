package app.pickme.randomizer.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.exp
import kotlin.random.Random

private class Particle(
    val vx: Float, val vy: Float, val color: Color, val size: Float,
    val rot0: Float, val vr: Float, val round: Boolean,
)

private val ConfettiColors = listOf(
    Color(0xFFE53935), Color(0xFFFFB300), Color(0xFF43A047), Color(0xFF039BE5),
    Color(0xFF8E24AA), Color(0xFFD81B60), Color(0xFFFFEB3B), Color(0xFF00BFA5),
)

private const val DURATION_S = 2.6f

@Composable
fun Confetti(token: Long, onDone: () -> Unit) {
    val particles = remember(token) {
        List(110) {
            Particle(
                vx = Random.nextFloat() * 2f - 1f,
                vy = -(0.35f + Random.nextFloat() * 0.9f),
                color = ConfettiColors.random(),
                size = 6f + Random.nextFloat() * 10f,
                rot0 = Random.nextFloat() * 360f,
                vr = (Random.nextFloat() * 2f - 1f) * 720f,
                round = Random.nextInt(4) == 0,
            )
        }
    }
    val progress = remember(token) { Animatable(0f) }
    LaunchedEffect(token) {
        progress.animateTo(1f, tween((DURATION_S * 1000).toInt(), easing = LinearEasing))
        onDone()
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = progress.value * DURATION_S
        val origin = Offset(size.width / 2f, size.height * 0.45f)
        val spread = 1f - exp(-2.4f * t)
        val alpha = if (progress.value > 0.75f) (1f - progress.value) / 0.25f else 1f
        val px = density
        particles.forEach { p ->
            val x = origin.x + p.vx * size.width * 0.6f * spread
            val y = origin.y + p.vy * size.height * 0.55f * spread + size.height * 0.13f * t * t
            val s = p.size * px
            if (p.round) {
                drawCircle(p.color, s / 2.5f, Offset(x, y), alpha = alpha)
            } else {
                rotate(p.rot0 + p.vr * t, pivot = Offset(x, y)) {
                    drawRect(p.color, Offset(x - s / 2f, y - s * 0.3f), Size(s, s * 0.6f), alpha = alpha)
                }
            }
        }
    }
}
