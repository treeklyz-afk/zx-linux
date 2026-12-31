package com.zxlinux.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Javascript
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zxlinux.app.ui.theme.ZXColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tactile spring bounce effect on press for cards, buttons, and dock icons.
 */
fun Modifier.bounceClickable(
    enabled: Boolean = true,
    scaleDown: Float = 0.94f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) scaleDown else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "bounce"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}

/**
 * Looping animated pulsing status beacon (smooth glow ring + solid core).
 */
@Composable
fun PulsingBeaconDot(
    color: Color,
    size: Dp = 10.dp,
    active: Boolean = true,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "beacon")
    val pulse by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )

    Canvas(modifier = modifier.size(size * 1.9f)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val coreR = size.toPx() / 2.2f
        if (active) {
            drawCircle(
                color = color.copy(alpha = (1f - pulse) * 0.65f),
                radius = coreR + pulse * (this.size.width / 2f - coreR),
                center = center
            )
        }
        drawCircle(color = color, radius = coreR, center = center)
    }
}

/**
 * Silky 120fps looping vector orbit loader (replaces heavy GIFs with razor-sharp offline vector animation).
 */
@Composable
fun AnimatedOrbitLoader(
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    primaryColor: Color = ZXColors.PrimaryLight,
    secondaryColor: Color = ZXColors.Blue
) {
    val infinite = rememberInfiniteTransition(label = "orbit")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle"
    )

    Canvas(modifier = modifier.size(size)) {
        val stroke = 3.5.dp.toPx()
        val inset = stroke * 1.2f
        val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = primaryColor.copy(alpha = 0.16f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke)
        )

        rotate(angle) {
            drawArc(
                brush = Brush.sweepGradient(listOf(primaryColor, secondaryColor, Color.Transparent)),
                startAngle = 0f,
                sweepAngle = 220f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            val rad = 0.0
            val r = arcSize.width / 2f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            drawCircle(
                color = secondaryColor,
                radius = 4.dp.toPx(),
                center = Offset(cx + (r * cos(rad)).toFloat(), cy + (r * sin(rad)).toFloat())
            )
        }

        rotate(-angle * 1.4f) {
            val r = arcSize.width * 0.34f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val rad = PI / 2.0
            drawCircle(
                color = primaryColor,
                radius = 3.dp.toPx(),
                center = Offset(cx + (r * cos(rad)).toFloat(), cy + (r * sin(rad)).toFloat())
            )
        }
    }
}

/**
 * Rich colorful vector icon badge for every Linux toolchain & app.
 */
@Composable
fun BrandToolIcon(
    toolId: String,
    accentColor: Color,
    size: Dp = 40.dp
) {
    val icon = when (toolId) {
        "gcc" -> Icons.Rounded.Memory
        "python3" -> Icons.Rounded.Code
        "node" -> Icons.Rounded.Javascript
        "java" -> Icons.Rounded.Coffee
        "git" -> Icons.Rounded.Hub
        "vscode" -> Icons.Rounded.Terminal
        "cmake" -> Icons.Rounded.Build
        "rust" -> Icons.Rounded.SettingsApplications
        "nano" -> Icons.Rounded.EditNote
        "xfce" -> Icons.Rounded.Computer
        "cloudflared" -> Icons.Rounded.Public
        "android_kit" -> Icons.Rounded.Android
        "termux_core" -> Icons.Rounded.Terminal
        else -> Icons.Rounded.Code
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(
                Brush.linearGradient(
                    listOf(accentColor.copy(alpha = 0.28f), accentColor.copy(alpha = 0.12f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = toolId,
            tint = accentColor,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

/**
 * Subtle animated neon gradient sheen strip for hero cards.
 */
@Composable
fun AnimatedGlowAura(
    modifier: Modifier = Modifier,
    colors: List<Color> = listOf(ZXColors.RoyalBlue, ZXColors.PrimaryLight, ZXColors.Blue)
) {
    val infinite = rememberInfiniteTransition(label = "aura")
    val shift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shift"
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = colors.map { it.copy(alpha = 0.08f + shift * 0.10f) },
                    start = Offset(shift * 400f, 0f),
                    end = Offset(900f - shift * 400f, 600f)
                )
            )
    )
}
