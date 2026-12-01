package xyz.myben.wallet.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import xyz.myben.wallet.ui.theme.BenYellowAccent

private val DefaultLightGreen = Color(0xFF9AC06C)

@Composable
fun BenDotSpinner(
    modifier: Modifier = Modifier,
    dotCount: Int = 12,
    darkColor: Color = MaterialTheme.colorScheme.primary,
    lightColor: Color = BenYellowAccent
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ben_spinner")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = dotCount.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinner_phase"
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val minDotRadius = size.minDimension * 0.032f
        val maxDotRadius = size.minDimension * 0.095f
        val orbitRadius = (size.minDimension / 2f) - maxDotRadius

        for (i in 0 until dotCount) {
            val lag = ((phase - i) % dotCount + dotCount) % dotCount
            val progress = 1f - (lag / dotCount.toFloat())

            val angleRad = (i * (360.0 / dotCount) - 90.0) * (PI / 180.0)
            val dotCenter = Offset(
                x = center.x + (orbitRadius * cos(angleRad)).toFloat(),
                y = center.y + (orbitRadius * sin(angleRad)).toFloat()
            )

            val radius = minDotRadius + (maxDotRadius - minDotRadius) * progress
            val dotColor = lerp(darkColor, lightColor, progress)

            drawCircle(
                color = dotColor,
                radius = radius,
                center = dotCenter
            )
        }
    }
}