package id.laprax.linefollower.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Palet gelap netral dengan satu aksen amber. Dibuat sengaja tanpa gradien
// supaya status robot (merah/hijau) tetap jadi satu-satunya warna yang menonjol.
private val Colors = darkColorScheme(
    primary = Color(0xFFE9B44C),
    onPrimary = Color(0xFF1A1A1A),
    primaryContainer = Color(0xFF3A3020),
    onPrimaryContainer = Color(0xFFF5D9A0),
    secondary = Color(0xFF6FB3A0),
    onSecondary = Color(0xFF0E1A16),
    background = Color(0xFF101418),
    onBackground = Color(0xFFE6E9EC),
    surface = Color(0xFF181E24),
    onSurface = Color(0xFFE6E9EC),
    surfaceVariant = Color(0xFF232B33),
    onSurfaceVariant = Color(0xFFA9B4BF),
    outline = Color(0xFF3A444E),
    error = Color(0xFFE06C5A),
    onError = Color(0xFF1A0E0C),
)

@Composable
fun LfTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}