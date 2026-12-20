package pl.homepanel.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Ilustracja pogody 3D (słońce za miękkimi chmurami) odwzorowana ze wzoru.
 */
@Composable
fun WeatherArt(
    condition: String,
    modifier: Modifier = Modifier
) {
    val cond = condition.lowercase()
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Pogoda w pełni słoneczna — duże promienne słońce
        if (cond.contains("sunny") || cond.contains("clear")) {
            val sunCenter = Offset(w * 0.50f, h * 0.50f)
            val sunRadius = minOf(w, h) * 0.28f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFEC9E),
                        Color(0xFFF5A132),
                        Color(0x66E67D20),
                        Color.Transparent
                    ),
                    center = sunCenter,
                    radius = sunRadius * 1.9f
                ),
                radius = sunRadius * 1.9f,
                center = sunCenter
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFE58F), Color(0xFFF08C1A)),
                    center = Offset(sunCenter.x - sunRadius * 0.2f, sunCenter.y - sunRadius * 0.2f),
                    radius = sunRadius * 1.15f
                ),
                radius = sunRadius,
                center = sunCenter
            )
            return@Canvas
        }

        // Słońce za chmurą (dla częściowo pochmurnej pogody)
        val isPartlyCloudy = cond.contains("partly")
        if (isPartlyCloudy || (
                !cond.contains("cloudy") && !cond.contains("rain") && !cond.contains("snow") &&
                    !cond.contains("pouring") && !cond.contains("fog") && !cond.contains("night")
                )
        ) {
            val sunCenter = Offset(w * 0.64f, h * 0.36f)
            val sunRadius = minOf(w, h) * 0.25f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFD97D),
                        Color(0xFFF5A132),
                        Color(0x88E67D20)
                    ),
                    center = Offset(sunCenter.x - sunRadius * 0.2f, sunCenter.y - sunRadius * 0.2f),
                    radius = sunRadius * 1.2f
                ),
                radius = sunRadius,
                center = sunCenter
            )
        }

        // Górna ciemniejsza chmura
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFD6DAE2), Color(0xFF7D838E))
            ),
            radius = minOf(w, h) * 0.22f,
            center = Offset(w * 0.44f, h * 0.45f)
        )
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFF1F3F7), Color(0xFFB4BAC5))
            ),
            radius = minOf(w, h) * 0.17f,
            center = Offset(w * 0.60f, h * 0.50f)
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFE5E8EE), Color(0xFF9EA4B0))
            ),
            topLeft = Offset(w * 0.14f, h * 0.45f),
            size = Size(w * 0.70f, h * 0.28f),
            cornerRadius = CornerRadius(minOf(w, h) * 0.16f, minOf(w, h) * 0.16f)
        )

        // Przednia mniejsza jasna chmura (efekt warstwowy jak na zdjęciu)
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFCBD0D9))
            ),
            radius = minOf(w, h) * 0.19f,
            center = Offset(w * 0.30f, h * 0.60f)
        )
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xCCFFFFFF), Color(0xAAADB4C0))
            ),
            radius = minOf(w, h) * 0.16f,
            center = Offset(w * 0.47f, h * 0.66f)
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xEEFFFFFF), Color(0xCC9FA6B3))
            ),
            topLeft = Offset(w * 0.11f, h * 0.60f),
            size = Size(w * 0.48f, h * 0.22f),
            cornerRadius = CornerRadius(minOf(w, h) * 0.12f, minOf(w, h) * 0.12f)
        )

        // Krople deszczu jeśli pada
        if (cond.contains("rain") || cond.contains("pouring") || cond.contains("lightning")) {
            val dropColor = Color(0xFF79C4FF)
            listOf(0.28f, 0.46f, 0.64f).forEachIndexed { idx, xFrac ->
                val yStart = h * (0.84f + (idx % 2) * 0.03f)
                drawLine(
                    color = dropColor,
                    start = Offset(w * xFrac, yStart),
                    end = Offset(w * (xFrac - 0.05f), yStart + h * 0.11f),
                    strokeWidth = 5f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Płatki śniegu jeśli pada śnieg
        if (cond.contains("snow")) {
            val flakeColor = Color(0xFFE0F2FF)
            listOf(0.28f to 0.87f, 0.47f to 0.92f, 0.65f to 0.86f).forEach { (fx, fy) ->
                drawCircle(
                    color = flakeColor,
                    radius = minOf(w, h) * 0.045f,
                    center = Offset(w * fx, h * fy)
                )
            }
        }
    }
}

/**
 * Ilustracja wiszącej lampy z dynamiczną poświatą zależną od jasności (0f..1f).
 */
@Composable
fun PendantLampArt(
    brightnessFraction: Float,
    modifier: Modifier = Modifier
) {
    val glow = brightnessFraction.coerceIn(0f, 1f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f

        // Przewód
        drawLine(
            color = Color(0xFF9C9991),
            start = Offset(cx, 0f),
            end = Offset(cx, h * 0.34f),
            strokeWidth = 3f
        )

        // Górna oprawka
        drawRoundRect(
            color = Color(0xFFE6E4DE),
            topLeft = Offset(cx - w * 0.07f, h * 0.32f),
            size = Size(w * 0.14f, h * 0.09f),
            cornerRadius = CornerRadius(4f, 4f)
        )

        // Ciepły snop światła pod lampą
        if (glow > 0.03f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFEAB0).copy(alpha = 0.72f * glow),
                        Color(0xFFE8B45E).copy(alpha = 0.35f * glow),
                        Color.Transparent
                    ),
                    center = Offset(cx, h * 0.68f),
                    radius = w * 0.52f
                ),
                radius = w * 0.52f,
                center = Offset(cx, h * 0.68f)
            )
        }

        // Klosz
        val shade = Path().apply {
            moveTo(cx - w * 0.11f, h * 0.40f)
            quadraticBezierTo(cx - w * 0.38f, h * 0.52f, cx - w * 0.34f, h * 0.67f)
            lineTo(cx + w * 0.34f, h * 0.67f)
            quadraticBezierTo(cx + w * 0.38f, h * 0.52f, cx + w * 0.11f, h * 0.40f)
            close()
        }
        drawPath(
            path = shade,
            brush = Brush.verticalGradient(
                colors = if (glow > 0.05f) {
                    listOf(Color(0xFFFFFFFF), Color(0xFFEBDAB4))
                } else {
                    listOf(Color(0xFFB5B8C0), Color(0xFF6B707A))
                }
            )
        )

        // Żarówka pod kloszem
        drawCircle(
            color = if (glow > 0.05f) Color(0xFFFFF8D6) else Color(0xFF555963),
            radius = w * 0.11f,
            center = Offset(cx, h * 0.68f)
        )
    }
}

/**
 * Kwadratowy przełącznik ścienny / sterownik rolet (jak na karcie Somfy Curtain).
 */
@Composable
fun CurtainSwitchArt(
    isOpen: Boolean,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Zewnętrzna ramka
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFEDE8DF), Color(0xFFD5CEC2))
            ),
            topLeft = Offset(0f, 0f),
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
        )
        // Wewnętrzny klawisz
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = if (isOpen) {
                    listOf(Color(0xFFFFFFFF), Color(0xFFEFECE6))
                } else {
                    listOf(Color(0xFFCFCAC1), Color(0xFFB8B2A8))
                }
            ),
            topLeft = Offset(w * 0.16f, h * 0.16f),
            size = Size(w * 0.68f, h * 0.68f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        // Delikatna kreska wskaźnika stanu
        drawRoundRect(
            color = if (isOpen) Color(0xFFF5A623) else Color(0xFF6B6F78),
            topLeft = Offset(w * 0.34f, h * 0.28f),
            size = Size(w * 0.32f, h * 0.06f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        // Linia podziału
        drawLine(
            color = Color(0x28000000),
            start = Offset(w * 0.18f, h * 0.52f),
            end = Offset(w * 0.82f, h * 0.52f),
            strokeWidth = 2f
        )
    }
}

/**
 * Dyskretna ikonka fali alarmowej (jak w rogach kart Home Mode i Customize Mode).
 */
@Composable
fun AlarmWaveBadge(
    color: Color = Color(0xCCFFFFFF),
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.55f

        // Dzwonek
        drawCircle(
            color = color,
            radius = w * 0.18f,
            center = Offset(cx, cy)
        )
        drawRect(
            color = color,
            topLeft = Offset(cx - w * 0.22f, cy),
            size = Size(w * 0.44f, h * 0.2f)
        )
        // Fale po lewej i prawej
        drawArc(
            color = color,
            startAngle = 140f,
            sweepAngle = 80f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.48f, cy - h * 0.3f),
            size = Size(w * 0.40f, h * 0.6f),
            style = Stroke(width = 1.8f, cap = StrokeCap.Round)
        )
        drawArc(
            color = color,
            startAngle = -40f,
            sweepAngle = 80f,
            useCenter = false,
            topLeft = Offset(cx + w * 0.08f, cy - h * 0.3f),
            size = Size(w * 0.40f, h * 0.6f),
            style = Stroke(width = 1.8f, cap = StrokeCap.Round)
        )
    }
}
