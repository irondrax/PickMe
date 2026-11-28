package app.pickme.randomizer.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF6C3CE1),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8DDFF),
    onPrimaryContainer = Color(0xFF22005D),
    secondary = Color(0xFFE91E63),
    onSecondary = Color.White,
    tertiary = Color(0xFFFFB300),
    background = Color(0xFFF8F6FF),
    surface = Color(0xFFF8F6FF),
    surfaceVariant = Color(0xFFE7E0F5),
    surfaceContainer = Color(0xFFEFEAFA),
    surfaceContainerLow = Color(0xFFF3EFFC),
    surfaceContainerHigh = Color(0xFFE9E3F6),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFCBB8FF),
    onPrimary = Color(0xFF35118C),
    primaryContainer = Color(0xFF5225C7),
    onPrimaryContainer = Color(0xFFE8DDFF),
    secondary = Color(0xFFFF8AB0),
    tertiary = Color(0xFFFFCA28),
    background = Color(0xFF13111A),
    surface = Color(0xFF13111A),
    surfaceVariant = Color(0xFF2B2737),
    surfaceContainer = Color(0xFF1E1B27),
    surfaceContainerLow = Color(0xFF1A1722),
    surfaceContainerHigh = Color(0xFF26222F),
)

/** Gold für Gewinner-Hervorhebungen. */
val WinnerGold = Color(0xFFFFC107)

private val SegmentPalette = listOf(
    Color(0xFFE53935), Color(0xFFFB8C00), Color(0xFFFFB300), Color(0xFF43A047),
    Color(0xFF00897B), Color(0xFF039BE5), Color(0xFF3949AB), Color(0xFF8E24AA),
    Color(0xFFD81B60), Color(0xFF6D4C41), Color(0xFF00ACC1), Color(0xFF7CB342),
)

fun segmentColor(index: Int): Color = SegmentPalette[index.mod(SegmentPalette.size)]

@Composable
fun PickMeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
