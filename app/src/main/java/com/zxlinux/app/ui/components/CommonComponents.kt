package com.zxlinux.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.core.NavTab
import com.zxlinux.app.core.StorageCategoryStat
import com.zxlinux.app.ui.theme.ZXColors
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ZXCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    borderColor: Color = ZXColors.CardBorder,
    backgroundColor: Color = ZXColors.Surface,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(13.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .then(if (onClick != null) Modifier.bounceClickable(scaleDown = 0.97f, onClick = onClick) else Modifier)
            .clip(shape),
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun ZXStatusPill(
    text: String,
    isOnline: Boolean = true,
    accentColor: Color = if (isOnline) ZXColors.Green else ZXColors.Amber,
    bgColor: Color = if (isOnline) ZXColors.GreenBg else Color(0xFF2B1F0A),
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor.copy(alpha = 0.94f))
            .border(1.dp, accentColor.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        PulsingBeaconDot(
            color = accentColor,
            size = 7.dp,
            active = isOnline
        )
        Text(
            text = text,
            color = ZXColors.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ZXPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 46.dp,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val gradient = Brush.horizontalGradient(
        colors = listOf(ZXColors.AccentIndigo, ZXColors.Primary, ZXColors.PrimaryBright)
    )
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(height),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = ZXColors.SurfaceVariant
        ),
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (enabled) gradient else Brush.horizontalGradient(
                        listOf(ZXColors.SurfaceVariant, ZXColors.SurfaceVariant)
                    ),
                    shape = RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 14.dp)
            ) {
                if (leadingIcon != null) leadingIcon()
                Text(
                    text = text,
                    color = if (enabled) Color.White else ZXColors.TextMuted,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Responsive 4-tab bottom navigation bar: each tab strictly gets weight(1f) so
 * Home, Projects, Storage, and Settings NEVER overflow or clip on ANY phone width or font scale.
 */
@Composable
fun ZXBottomBar(
    currentTab: NavTab,
    onSelectTab: (NavTab) -> Unit
) {
    Surface(
        color = Color(0xFF0C0D1E),
        border = BorderStroke(1.dp, ZXColors.Divider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 6.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val tint by animateColorAsState(
                    targetValue = if (selected) ZXColors.PrimaryLight else ZXColors.TextSecondary,
                    animationSpec = tween(220),
                    label = "tabTint"
                )
                val pillBg by animateColorAsState(
                    targetValue = if (selected) ZXColors.Primary.copy(alpha = 0.22f) else Color.Transparent,
                    animationSpec = tween(220),
                    label = "tabBg"
                )
                val icon = when (tab) {
                    NavTab.HOME -> Icons.Rounded.Home
                    NavTab.PROJECTS -> Icons.Rounded.Folder
                    NavTab.STORAGE -> Icons.Rounded.PieChart
                    NavTab.SETTINGS -> Icons.Rounded.Settings
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .bounceClickable(scaleDown = 0.9f) { onSelectTab(tab) }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(pillBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = tab.label,
                        color = tint,
                        fontSize = 10.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
fun StorageDonutChart(
    categories: List<StorageCategoryStat>,
    centerValue: String,
    centerSubtitle: String,
    modifier: Modifier = Modifier
) {
    val total = categories.sumOf { it.bytes }.coerceAtLeast(1L).toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 800),
        label = "donut"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 15.dp.toPx()
            val inset = strokeWidth / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = ZXColors.SurfaceElevated,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            var startAngle = -90f
            val nonZero = categories.filter { it.bytes > 0 }
            if (nonZero.isEmpty()) {
                drawArc(
                    color = ZXColors.Green,
                    startAngle = -90f,
                    sweepAngle = 90f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            } else {
                nonZero.forEach { cat ->
                    val sweep = ((cat.bytes / total) * 360f * animatedProgress).coerceAtLeast(6f)
                    drawArc(
                        color = Color(cat.colorHex),
                        startAngle = startAngle,
                        sweepAngle = (sweep - 2f).coerceAtLeast(3f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerValue,
                color = ZXColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = centerSubtitle,
                color = ZXColors.TextSecondary,
                fontSize = 10.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun UbuntuCircleBadge(size: Dp = 40.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFFFF7A3D), ZXColors.UbuntuOrange, Color(0xFFC2410C))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.65f)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val r = w * 0.34f
            drawCircle(
                color = Color.White,
                radius = r,
                center = Offset(cx, cy),
                style = Stroke(width = w * 0.11f)
            )
            val angles = listOf(0.0, 2.094, 4.188)
            angles.forEach { a ->
                val nx = cx + (r * cos(a)).toFloat()
                val ny = cy + (r * sin(a)).toFloat()
                drawCircle(color = ZXColors.UbuntuOrange, radius = w * 0.13f, center = Offset(nx, ny))
                drawCircle(color = Color.White, radius = w * 0.085f, center = Offset(nx, ny))
            }
        }
    }
}
