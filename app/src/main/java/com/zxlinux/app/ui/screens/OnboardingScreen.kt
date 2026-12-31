package com.zxlinux.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.R
import com.zxlinux.app.ui.components.AnimatedGlowAura
import com.zxlinux.app.ui.components.ZXCard
import com.zxlinux.app.ui.components.ZXPrimaryButton
import com.zxlinux.app.ui.theme.ZXColors

private data class OnboardingPage(
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector,
    val accent: Color,
    val highlights: List<String>
)

@Composable
fun OnboardingScreen(
    onFinish: () -> Unit
) {
    val pages = remember {
        listOf(
            OnboardingPage(
                title = "Welcome to ZX Linux",
                subtitle = "Pure OLED Dark Linux Workstation built for speed, tiny storage footprint, and offline power.",
                badge = "UBUNTU 24.04 ARM64",
                icon = Icons.Rounded.Terminal,
                accent = ZXColors.Primary,
                highlights = listOf(
                    "Embedded Ubuntu 24.04 LTS ARM64 — no root needed",
                    "Automatic offline extraction & auto-cleaned cache",
                    "Zero-blank native Desktop + real X11 noVNC"
                )
            ),
            OnboardingPage(
                title = "VS Code & zx1.tar Pack",
                subtitle = "Edit code like a desktop IDE and install Python3, Git, and Cloudflared in one tap.",
                badge = "ALL-IN-ONE TOOLKIT",
                icon = Icons.Rounded.Code,
                accent = ZXColors.Red,
                highlights = listOf(
                    "Syntax-highlighted editor with line numbers & Run button",
                    "zx1.tar release pack: Python3, Git & Cloudflared tunnel",
                    "GitHub Connector right on Desktop for 1-tap git clone"
                )
            ),
            OnboardingPage(
                title = "Bots, Tunnels & Servers",
                subtitle = "Run Telegram Python polling bots, Flask/Node servers, and public Cloudflare URLs 24/7.",
                badge = "READY TO EXTRACT",
                icon = Icons.Rounded.SmartToy,
                accent = ZXColors.Amber,
                highlights = listOf(
                    "Foreground Background Service with WakeLock & WifiLock",
                    "Built-in Telegram Bot polling runner with auto-restart",
                    "Copyable Error Logs for instant debugging"
                )
            )
        )
    }

    var currentPage by remember { mutableIntStateOf(0) }
    val isLast = currentPage == pages.lastIndex

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1A0906), ZXColors.Background, ZXColors.BackgroundDeep)
                )
            )
    ) {
        AnimatedGlowAura(colors = listOf(ZXColors.Primary, ZXColors.Red, ZXColors.Amber))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ZX LINUX v3.0",
                    color = ZXColors.PrimaryLight,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp
                )
                if (!isLast) {
                    TextButton(onClick = onFinish) {
                        Text("Skip", color = ZXColors.TextSecondary, fontSize = 13.sp)
                    }
                } else {
                    Spacer(modifier = Modifier.height(36.dp))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Hero Artwork
            Image(
                painter = painterResource(id = R.drawable.hero_zx_linux),
                contentDescription = "ZX Linux",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(185.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        1.dp,
                        Brush.horizontalGradient(listOf(ZXColors.Primary, ZXColors.Red, ZXColors.Amber)),
                        RoundedCornerShape(22.dp)
                    )
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Animated Page Body
            AnimatedContent(
                targetState = pages[currentPage],
                transitionSpec = {
                    (fadeIn() + slideInHorizontally { it / 3 }) togetherWith
                        (fadeOut() + slideOutHorizontally { -it / 3 })
                },
                label = "onboardingPage",
                modifier = Modifier.weight(1f)
            ) { page ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(page.accent.copy(alpha = 0.16f))
                            .border(1.dp, page.accent.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(page.icon, null, tint = page.accent, modifier = Modifier.size(14.dp))
                            Text(
                                text = page.badge,
                                color = page.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = page.title,
                        color = ZXColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = page.subtitle,
                        color = ZXColors.TextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    ZXCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = page.accent.copy(alpha = 0.4f)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            page.highlights.forEach { item ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(page.accent)
                                    )
                                    Text(
                                        text = item,
                                        color = ZXColors.TextPrimary,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Dots Indicator
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 14.dp)
            ) {
                pages.forEachIndexed { idx, _ ->
                    val selected = idx == currentPage
                    val w by animateDpAsState(if (selected) 26.dp else 8.dp, label = "dotW")
                    val c by animateColorAsState(
                        if (selected) ZXColors.Primary else ZXColors.SurfaceElevated,
                        label = "dotC"
                    )
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(w)
                            .clip(RoundedCornerShape(50))
                            .background(c)
                    )
                }
            }

            // Primary Action
            ZXPrimaryButton(
                text = if (isLast) "Extract Ubuntu & Start" else "Next",
                leadingIcon = if (isLast) {
                    { Icon(Icons.Rounded.RocketLaunch, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                } else null,
                onClick = {
                    if (isLast) onFinish() else currentPage++
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
