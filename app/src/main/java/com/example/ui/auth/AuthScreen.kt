package com.example.ui.auth

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ChonburiFont
import com.example.ui.theme.CinemaAccent
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaGlassBorder
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaNeonRed
import com.example.ui.theme.CinemaPanelBg
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaText
import com.example.ui.theme.CinemaTextSecondary

@Composable
fun AuthScreen(
    isSigningIn: Boolean,
    errorMessage: String?,
    onGoogleSignInClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0D18),
                        Color(0xFF100C09),
                        CinemaBlack,
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(CinemaPanelBg)
                .border(0.75.dp, CinemaGlassBorder, RoundedCornerShape(28.dp))
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            VhsCassetteBadge()

            Spacer(Modifier.height(18.dp))

            Text(
                text = "CinemApp",
                style = TextStyle(
                    fontFamily = ChonburiFont,
                    fontSize = 34.sp,
                    color = Color(0xFFF3E4C2),
                    shadow = Shadow(
                        color = CinemaNeonRed.copy(alpha = 0.65f),
                        offset = Offset(0f, 3f),
                        blurRadius = 18f,
                    ),
                ),
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = "Tu videoteca VHS en la nube",
                fontSize = 15.sp,
                color = CinemaTextSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(24.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AuthFeatureRow(
                    icon = Icons.Filled.CloudDone,
                    tint = CinemaAccent,
                    text = "Sincroniza tu colección automáticamente con tu cuenta de Google.",
                )
                AuthFeatureRow(
                    icon = Icons.Filled.LocalMovies,
                    tint = CinemaNeonRed,
                    text = "Busca películas y series con TMDB integrada, sin introducir claves.",
                )
                AuthFeatureRow(
                    icon = Icons.Filled.Star,
                    tint = CinemaGold,
                    text = "Genera estadísticas de visionado, pendientes y lomos VHS propios.",
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CinemaRed.copy(alpha = 0.16f))
                        .border(0.6.dp, CinemaRed.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = errorMessage,
                        fontSize = 13.sp,
                        color = Color(0xFFFFB4AB),
                        lineHeight = 18.sp,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = onGoogleSignInClick,
                enabled = !isSigningIn,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color(0xFF141418),
                    disabledContainerColor = Color(0xFFD6D6DB),
                    disabledContentColor = Color(0xFF141418),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("google_sign_in_button"),
            ) {
                if (isSigningIn) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.2.dp,
                            color = Color(0xFF141418),
                        )
                        Text(
                            text = "Conectando…",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF141418),
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF4285F4)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "G",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                        }
                        Text(
                            text = "Entrar con Google",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF141418),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = "Tus cintas se guardan de forma privada asociadas a tu cuenta.",
                fontSize = 12.sp,
                color = CinemaTextSecondary.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    tint: Color,
    text: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = text,
            fontSize = 13.sp,
            color = CinemaText.copy(alpha = 0.9f),
            lineHeight = 18.sp,
        )
    }
}

@Composable
private fun VhsCassetteBadge() {
    Canvas(modifier = Modifier.size(116.dp, 70.dp)) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = Color(0xFF1C1E24),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(10f, 10f),
        )
        drawRoundRect(
            color = Color(0xFF5A5E6B),
            topLeft = Offset(1.5f, 1.5f),
            size = Size(w - 3f, h - 3f),
            cornerRadius = CornerRadius(10f, 10f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f),
        )
        // Retro tape label
        val labelLeft = w * 0.12f
        val labelTop = h * 0.16f
        val labelW = w * 0.76f
        val labelH = h * 0.36f
        drawRoundRect(
            color = Color(0xFFEBD9B2),
            topLeft = Offset(labelLeft, labelTop),
            size = Size(labelW, labelH),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawRect(
            color = Color(0xFFC93B2B),
            topLeft = Offset(labelLeft, labelTop),
            size = Size(labelW, labelH * 0.32f),
        )
        // Reels
        val reelY = h * 0.72f
        val reelR = h * 0.14f
        listOf(w * 0.33f, w * 0.67f).forEach { cx ->
            drawCircle(color = Color(0xFF0B0B0D), radius = reelR * 1.35f, center = Offset(cx, reelY))
            drawCircle(color = Color(0xFFEBD9B2), radius = reelR * 0.65f, center = Offset(cx, reelY))
            drawCircle(color = Color(0xFF0B0B0D), radius = reelR * 0.25f, center = Offset(cx, reelY))
        }
    }
}
