package xyz.myben.wallet.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun BenActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val tileSize = 64.dp
    val shadowOffsetX = 1.dp
    val shadowOffsetY = 2.dp
    val tileShape = CircleShape
    val alpha = if (enabled) 1f else 0.42f

    val pressOffsetX by animateDpAsState(
        targetValue = if (isPressed) shadowOffsetX else 0.dp,
        label = "tilePressOffsetX"
    )
    val pressOffsetY by animateDpAsState(
        targetValue = if (isPressed) shadowOffsetY else 0.dp,
        label = "tilePressOffsetY"
    )

    val containerColor = when {
        isPrimary -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }.copy(alpha = alpha)

    val contentColor = when {
        isPrimary -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }.copy(alpha = alpha)

    val shadowColor = when {
        isPrimary -> MaterialTheme.colorScheme.tertiary.copy(alpha = alpha)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f * alpha)
    }

    val borderStroke = when {
        isPrimary -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = alpha))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha))
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = tileSize + shadowOffsetX, height = tileSize + shadowOffsetY)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick
                )
        ) {
            // bottom-right offset shadow
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(tileSize)
                    .clip(tileShape)
                    .background(shadowColor)
            )

            // top tactile cap
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = pressOffsetX, y = pressOffsetY)
                    .size(tileSize),
                shape = tileShape,
                color = containerColor,
                border = borderStroke
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = contentColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = alpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}