package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SceneCatalog
import com.example.model.SceneSpec
import com.example.ui.CinemAppUiState
import com.example.ui.CinemAppViewModel
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaGlassBorder
import com.example.ui.theme.CinemaPanelBg
import com.example.ui.theme.CinemaText
import com.example.ui.theme.CinemaTextSecondary

@Composable
fun SceneOverlay(
    state: CinemAppUiState,
    viewModel: CinemAppViewModel,
    onRequestClose: () -> Unit,
) {
    val context = LocalContext.current
    val isCreator = state.isCreator
    val hasProAccess = state.hasProScenesAccess

    fun openKofi() {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SceneCatalog.KOFI_SUPPORT_URL))
            context.startActivity(intent)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onRequestClose() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(28.dp))

            Column(
                modifier = Modifier
                    .widthIn(max = 500.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(CinemaPanelBg)
                    .border(0.6.dp, CinemaGlassBorder, RoundedCornerShape(28.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {}
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .widthIn(min = 38.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.3f)),
                )
                Spacer(Modifier.height(12.dp))

                Text(
                    text = "🌍 Escenarios 3D",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = CinemaText,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Cambia el entorno, la iluminación y el neón alrededor de tu estantería.",
                    fontSize = 13.sp,
                    color = CinemaTextSecondary,
                )
                Spacer(Modifier.height(14.dp))

                if (isCreator) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x22FFD60A))
                            .border(0.8.dp, Color(0x66FFD60A), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "👑 Acceso de Creador — Todos los escenarios 3D desbloqueados gratis.",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFFE88A),
                        )
                    }
                } else if (!hasProAccess) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0x26FFB347), Color(0x1FE5372A))
                                )
                            )
                            .border(0.8.dp, Color(0x55FFB347), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                    ) {
                        Text(
                            text = "Apoya CinemApp (${SceneCatalog.SUPPORT_PRICE_LABEL} pago único)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFD58A),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "CinemApp es 100% gratis y sin anuncios. Apoya en Ko-fi con tu mismo correo de Google y desbloquea todos los escenarios 3D en Android, Windows y Web.",
                            fontSize = 12.sp,
                            color = CinemaTextSecondary,
                            lineHeight = 16.sp,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFFF59E0B))
                                    .clickable { openKofi() }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = "Apoyar en Ko-fi (${SceneCatalog.SUPPORT_PRICE_LABEL})",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1A1004),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable { viewModel.refreshSupporterStatus(showFeedback = true) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = "Ya he apoyado",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SceneCatalog.ALL.forEach { scene ->
                        SceneCardItem(
                            scene = scene,
                            unlocked = scene.free || hasProAccess,
                            isActive = state.selectedSceneId == scene.id,
                            onActivate = {
                                viewModel.selectScene(scene.id)
                                onRequestClose()
                            },
                            onPreview = {
                                viewModel.previewScene(scene.id)
                                onRequestClose()
                            },
                            onUnlock = { openKofi() },
                        )
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SceneCardItem(
    scene: SceneSpec,
    unlocked: Boolean,
    isActive: Boolean,
    onActivate: () -> Unit,
    onPreview: () -> Unit,
    onUnlock: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(
                width = if (isActive) 1.2.dp else 0.7.dp,
                color = if (isActive) CinemaAmber.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(18.dp),
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
                .background(Color(0xFF121216)),
        ) {
            if (scene.previewRes != null) {
                Image(
                    painter = painterResource(id = scene.previewRes),
                    contentDescription = scene.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "CINEMAPP",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF4636),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(if (scene.free) Color(0xCC1E4628) else Color(0xCC5C3A08))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    text = if (scene.free) "Gratis" else if (unlocked) "Desbloqueado" else scene.priceLabel.orEmpty(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (scene.free) Color(0xFFA7F3BD) else Color(0xFFFFE29A),
                )
            }

            if (isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC121216))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "✓ Activo",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }

        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = scene.name,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = CinemaText,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = scene.subtitle,
                fontSize = 12.5.sp,
                color = CinemaTextSecondary,
                lineHeight = 16.sp,
            )
            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (unlocked) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isActive) Color.White.copy(alpha = 0.12f) else CinemaAmber)
                            .clickable(enabled = !isActive) { onActivate() }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = if (isActive) "Escenario actual" else "Activar escenario",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isActive) CinemaTextSecondary else Color(0xFF1A1004),
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable { onPreview() }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = "Probar 15s",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFF59E0B))
                            .clickable { onUnlock() }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = "Desbloquear (${scene.priceLabel})",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1A1004),
                        )
                    }
                }
            }
        }
    }
}
