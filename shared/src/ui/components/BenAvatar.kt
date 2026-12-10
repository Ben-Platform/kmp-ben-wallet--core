package xyz.myben.wallet.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource
import xyz.myben.wallet.core.resources.Res
import xyz.myben.wallet.core.resources.ben_avatar
import xyz.myben.wallet.ui.theme.BenOliveLight
import xyz.myben.wallet.ui.theme.BenOliveMedium
import xyz.myben.wallet.ui.theme.BenYellowAccent

@Composable
fun BenAvatar(
    modifier: Modifier = Modifier,
    mascotScale: Float = 1.35f
) {
    val outerRingGradient = Brush.verticalGradient(
        colors = listOf(BenOliveLight, BenOliveMedium)
    )

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(outerRingGradient),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(Res.drawable.ben_avatar),
            contentDescription = "Ben Mascot",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = mascotScale,
                    scaleY = mascotScale
                )
        )
    }
}