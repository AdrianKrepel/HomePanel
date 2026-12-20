package pl.homepanel.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object PanelColors {
    val Background = Color(0xFF050507)
    val SidebarBg = Color(0xFF08090C)
    val CardSurface = Color(0xB821242B)
    val CardSurfaceStrong = Color(0xD91D2026)
    val CardSurfaceInner = Color(0xFF262930)
    val CardBorder = Color(0x24FFFFFF)
    val CardBorderStrong = Color(0x38FFFFFF)

    val TextPrimary = Color(0xFFF6F7FA)
    val TextSecondary = Color(0xFFA7ABB5)
    val TextMuted = Color(0xFF6D727E)

    val AmberStart = Color(0xFFF7C95A)
    val AmberEnd = Color(0xFFDC8519)
    val AmberAccent = Color(0xFFF5A623)

    val VioletStart = Color(0xFF565CE0)
    val VioletEnd = Color(0xFF8362F7)

    val SosOrange = Color(0xFFD95829)
    val SosOrangeBright = Color(0xFFED6634)

    val SceneYellow = Color(0xFFF8CA6D)
    val DimmerGlow = Color(0xFFE7BA73)

    val Success = Color(0xFF39C682)
    val Danger = Color(0xFFEF4E4E)
    val Info = Color(0xFF5DA9FF)
}

private val DarkScheme = darkColorScheme(
    primary = PanelColors.AmberAccent,
    secondary = PanelColors.VioletEnd,
    tertiary = PanelColors.SceneYellow,
    background = PanelColors.Background,
    surface = Color(0xFF1A1C22),
    onPrimary = Color(0xFF111216),
    onSecondary = Color.White,
    onBackground = PanelColors.TextPrimary,
    onSurface = PanelColors.TextPrimary,
    error = PanelColors.Danger
)

@Composable
fun HomePanelTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        content = content
    )
}
