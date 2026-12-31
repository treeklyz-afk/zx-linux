package com.zxlinux.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zxlinux.app.R
import com.zxlinux.app.core.ExtractionStatus
import com.zxlinux.app.core.UbuntuState
import com.zxlinux.app.ui.theme.ZXColors

@Composable
fun ExtractionOverlay(
    status: ExtractionStatus,
    onRetry: () -> Unit,
    onContinueAnyway: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E0A26), ZXColors.Background, ZXColors.BackgroundDeep)
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Image(
                painter = painterResource(id = R.drawable.hero_zx_linux),
                contentDescription = "ZX Linux",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .height(190.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, ZXColors.CardBorderGlow.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
            )

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "ZX Linux",
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ZXColors.TextPrimary
            )
            Text(
                text = "Bundled Ubuntu 24.04 LTS • Offline Ready",
                fontSize = 13.sp,
                color = ZXColors.PrimaryLight
            )

            Spacer(modifier = Modifier.height(28.dp))

            ZXCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = ZXColors.CardBorderGlow.copy(alpha = 0.55f)
            ) {
                Text(
                    text = status.statusText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ZXColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = status.detailText,
                    fontSize = 12.sp,
                    color = ZXColors.TextSecondary
                )

                Spacer(modifier = Modifier.height(16.dp))

                LinearProgressIndicator(
                    progress = { status.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50)),
                    color = ZXColors.PrimaryLight,
                    trackColor = ZXColors.SurfaceElevated
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "${(status.progress * 100).toInt()}% • ${status.arch}",
                    fontSize = 11.sp,
                    color = ZXColors.TextMuted,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End
                )

                if (status.state == UbuntuState.ERROR) {
                    Spacer(modifier = Modifier.height(16.dp))
                    ZXPrimaryButton(
                        text = "Retry Extraction",
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Continue to Workspace",
                        color = ZXColors.TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onContinueAnyway)
                            .padding(8.dp)
                    )
                }
            }
        }
    }
}
