package com.example.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TrophyPlacement
import com.example.model.TrophyProgress
import com.example.ui.CinemAppUiState
import com.example.ui.CinemAppViewModel
import com.example.ui.theme.CinemaAccent
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaGreen
import com.example.ui.theme.CinemaText
import com.example.ui.theme.CinemaTextSecondary

@Composable
fun TrophyShowcaseOverlay(
    state: CinemAppUiState,
    viewModel: CinemAppViewModel,
    onRequestClose: () -> Unit = { viewModel.closeOverlay() },
) {
    BackHandler { onRequestClose() }
    val trophies = state.trophies
    val unlockedCount = trophies.count { it.unlocked }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {},
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .widthIn(max = 520.dp)
                .fillMaxSize(),
        ) {
            GlassSurface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(30.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Vitrina de Logros",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = CinemaText,
                            )
                            Text(
                                text = "$unlockedCount de ${trophies.size} trofeos desbloqueados",
                                fontSize = 13.sp,
                                color = CinemaGold,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        GlassCircleButton(onClick = onRequestClose, size = 38.dp) {
                            Text("✕", fontSize = 15.sp, color = CinemaText)
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    for (prog in trophies) {
                        val placement = state.trophyPlacements[prog.spec.id]
                            ?: TrophyPlacement(prog.spec.id, visible = true, slotIndex = -1)
                        TrophyShowcaseCard(
                            progress = prog,
                            placement = placement,
                            isReadOnly = state.isVisiting,
                            onToggleVisible = { vis -> viewModel.setTrophyVisible(prog.spec.id, vis) },
                            onOpenDetail = { viewModel.openTrophyDetail(prog.spec.id) },
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun TrophyShowcaseCard(
    progress: TrophyProgress,
    placement: TrophyPlacement,
    isReadOnly: Boolean,
    onToggleVisible: (Boolean) -> Unit,
    onOpenDetail: () -> Unit,
) {
    val grayscaleFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }
    GlassGroup {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = progress.unlocked) { onOpenDetail() }
                .padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (progress.unlocked) Color(0x28FFD60A) else Color.White.copy(alpha = 0.05f)
                        )
                        .border(
                            width = 0.8.dp,
                            color = if (progress.unlocked) CinemaGold.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(16.dp),
                        )
                        .padding(6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(progress.spec.drawableRes),
                        contentDescription = progress.spec.title,
                        contentScale = ContentScale.Fit,
                        colorFilter = if (progress.unlocked) null else grayscaleFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(if (progress.unlocked) 1f else 0.35f),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = progress.spec.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (progress.unlocked) CinemaText else CinemaTextSecondary,
                        )
                        if (progress.unlocked) {
                            Text("✓", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CinemaGreen)
                        }
                    }
                    Text(
                        text = progress.spec.requirement,
                        fontSize = 12.sp,
                        color = CinemaTextSecondary,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LinearProgressIndicator(
                            progress = { progress.fraction },
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(CircleShape),
                            color = if (progress.unlocked) CinemaGold else CinemaAccent,
                            trackColor = Color.White.copy(alpha = 0.12f),
                        )
                        Text(
                            text = "${progress.current}/${progress.target}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (progress.unlocked) CinemaGold else CinemaTextSecondary,
                        )
                    }
                }
            }

            if (progress.unlocked && !isReadOnly) {
                Spacer(Modifier.height(10.dp))
                GlassDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (placement.visible) "Visible en la estantería · Toca para mover" else "Oculto en la estantería",
                        fontSize = 12.sp,
                        color = CinemaTextSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = placement.visible,
                        onCheckedChange = onToggleVisible,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = CinemaGreen,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun TrophyDetailOverlay(
    trophyId: String,
    state: CinemAppUiState,
    viewModel: CinemAppViewModel,
    onRequestClose: () -> Unit = { viewModel.closeOverlay() },
) {
    BackHandler { onRequestClose() }
    val progress = state.trophies.firstOrNull { it.spec.id == trophyId } ?: return
    val placement = state.trophyPlacements[trophyId] ?: TrophyPlacement(trophyId, visible = true, slotIndex = -1)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onRequestClose() },
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {},
            shape = RoundedCornerShape(28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    GlassCircleButton(onClick = onRequestClose, size = 34.dp) {
                        Text("✕", fontSize = 14.sp, color = CinemaText)
                    }
                }

                Image(
                    painter = painterResource(progress.spec.drawableRes),
                    contentDescription = progress.spec.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(136.dp),
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = progress.spec.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = CinemaText,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = progress.spec.requirement,
                    fontSize = 13.sp,
                    color = CinemaTextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (progress.unlocked) "Desbloqueado (${progress.current}/${progress.target}) ✓" else "Progreso: ${progress.current}/${progress.target}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (progress.unlocked) CinemaGold else CinemaAccent,
                )

                if (progress.unlocked && !state.isVisiting) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Colocar en la estantería",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CinemaTextSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CinemaPillButton(
                            text = "◀ Izquierda",
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.moveTrophyBy(trophyId, -1) },
                        )
                        CinemaPillButton(
                            text = "Derecha ▶",
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.moveTrophyBy(trophyId, 1) },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CinemaPillButton(
                            text = "Auto",
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.resetTrophyPosition(trophyId) },
                        )
                        CinemaPillButton(
                            text = if (placement.visible) "Ocultar" else "Mostrar",
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.setTrophyVisible(trophyId, !placement.visible) },
                        )
                    }
                }
            }
        }
    }
}
