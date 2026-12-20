package pl.homepanel.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.homepanel.app.ui.theme.PanelColors

/**
 * Tło ambientowe inspirowane wzorem: głębokie czarne tło z subtelną poświatą
 * pomarańczowo-bursztynową oraz fioletowymi falami za półprzezroczystymi kafelkami.
 */
@Composable
fun AmbientWallpaper(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PanelColors.Background)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Górna ciepła poświata (za kartą Tryb Domu)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x55E98225),
                        Color(0x229C3626),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.48f, h * 0.25f),
                    radius = h * 0.58f
                ),
                radius = h * 0.58f,
                center = Offset(w * 0.48f, h * 0.25f)
            )

            // Dolna prawa ciepła poświata (za kartą Ściemniacz)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x40C96A24),
                        Color(0x185B2A82),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.72f, h * 0.68f),
                    radius = h * 0.52f
                ),
                radius = h * 0.52f,
                center = Offset(w * 0.72f, h * 0.68f)
            )

            // Chłodny fioletowy akcent za siatką trybów
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x455851DB),
                        Color(0x1A2E2568),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.46f, h * 0.66f),
                    radius = h * 0.42f
                ),
                radius = h * 0.42f,
                center = Offset(w * 0.46f, h * 0.66f)
            )

            // Organiczne wstęgi światła w centrum
            val ribbon1 = Path().apply {
                moveTo(w * 0.26f, h * 0.72f)
                cubicTo(w * 0.34f, h * 0.30f, w * 0.56f, h * 0.96f, w * 0.68f, h * 0.44f)
            }
            drawPath(
                path = ribbon1,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0x33F28B30),
                        Color(0x337A48E8),
                        Color(0x22E85A34)
                    )
                ),
                style = Stroke(width = 48f, cap = StrokeCap.Round)
            )

            val ribbon2 = Path().apply {
                moveTo(w * 0.36f, h * 0.92f)
                cubicTo(w * 0.42f, h * 0.48f, w * 0.60f, h * 0.20f, w * 0.64f, h * 0.62f)
            }
            drawPath(
                path = ribbon2,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0x285A6BFF),
                        Color(0x30EC7F26),
                        Color.Transparent
                    )
                ),
                style = Stroke(width = 34f, cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * Karta w stylu ciemnego szkła (glassmorphism) z subtelną ramką.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    backgroundColor: Color = PanelColors.CardSurface,
    borderColor: Color = PanelColors.CardBorder,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .border(width = 1.dp, color = borderColor, shape = shape),
        content = content
    )
}
