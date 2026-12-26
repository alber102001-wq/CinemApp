package com.example.ui.components

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.art.WrappedStats
import com.example.art.computeWrappedStats
import com.example.model.Film
import com.example.ui.CinemAppUiState
import com.example.ui.CinemAppViewModel
import com.example.ui.theme.ChonburiFont
import com.example.ui.theme.CinemaAccent
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.OswaldFont
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private const val WRAPPED_SLIDE_COUNT = 6
private const val SLIDE_DURATION_MS = 6500
private val WRAPPED_MONTH_SHORT = listOf("E", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

@Composable
fun WrappedOverlay(
    yearLabel: String,
    state: CinemAppUiState,
    viewModel: CinemAppViewModel,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shareHandle = remember(state.ownProfile, state.visitingProfile) {
        viewModel.activeShareHandle(forVisitingIfActive = true)
    }

    // Unified Movies + TV Series for the selected year (excluding pending/unwatched)
    val unifiedFilms = remember(state.allFilms, yearLabel) {
        state.allFilms.filter { f ->
            !f.isPending && (yearLabel == "Todo" || f.watchedYear == yearLabel)
        }
    }
    val stats = remember(unifiedFilms, yearLabel, shareHandle) {
        computeWrappedStats(yearLabel, unifiedFilms, shareHandle)
    }

    var currentSlide by remember { mutableIntStateOf(0) }
    var isPaused by remember { mutableStateOf(false) }
    var isGenerating by remember { mutableStateOf(false) }
    var pendingSaveAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingSaveAction
        pendingSaveAction = null
        if (granted && action != null) {
            action()
        } else if (!granted) {
            Toast.makeText(context, "Permiso de almacenamiento necesario para guardar", Toast.LENGTH_SHORT).show()
        }
    }

    // Story progress bar animation (auto-advances slides 0..4; pauses on final summary slide 5 or while pressed/exporting)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(currentSlide, isPaused, isGenerating) {
        if (currentSlide >= WRAPPED_SLIDE_COUNT - 1) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        if (isPaused || isGenerating) return@LaunchedEffect
        progress.snapTo(0f)
        val res = progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = SLIDE_DURATION_MS, easing = LinearEasing),
        )
        if (res.endReason == androidx.compose.animation.core.AnimationEndReason.Finished &&
            currentSlide < WRAPPED_SLIDE_COUNT - 1
        ) {
            currentSlide++
        }
    }

    fun exportCurrentSlide(share: Boolean) {
        if (isGenerating) return
        val runExport: () -> Unit = {
            scope.launch {
                isGenerating = true
                val bmp = runCatching {
                    viewModel.shareGen.makeWrappedSlideCard(stats, currentSlide)
                }.getOrNull()
                isGenerating = false
                if (bmp == null) {
                    Toast.makeText(context, "No se pudo generar la tarjeta", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                val fname = "cinemapp-wrapped-${yearLabel.lowercase()}-slide${currentSlide + 1}.png"
                if (share) {
                    val shareUrl = stats.topFilms.firstOrNull()?.let { viewModel.buildReviewShareUrl(it) }
                        ?: "https://github.com/alber102001-wq/CinemApp/releases/latest"
                    val cm = context.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("CinemApp", shareUrl))
                    Toast.makeText(context, "Enlace copiado al portapapeles", Toast.LENGTH_SHORT).show()
                    val intent = viewModel.shareBitmap(bmp, fname, "Mi CinemApp Wrapped $yearLabel ($shareHandle): $shareUrl")
                    if (intent != null) {
                        runCatching {
                            context.startActivity(Intent.createChooser(intent, "Compartir CinemApp Wrapped"))
                        }
                    }
                } else {
                    val ok = viewModel.saveBitmapToGallery(bmp, fname)
                    Toast.makeText(
                        context,
                        if (ok) "Tarjeta guardada en Imágenes/CinemApp" else "No se pudo guardar",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
        if (!share && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingSaveAction = runExport
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            runExport()
        }
    }

    // Distinct vibrant Spotify-Wrapped-inspired palette per slide
    val slideBg = when (currentSlide) {
        0 -> Brush.verticalGradient(listOf(Color(0xFF1A0716), Color(0xFF540D22), Color(0xFF0A0A12)))
        1 -> Brush.verticalGradient(listOf(Color(0xFF091B2C), Color(0xFF143C5E), Color(0xFF080D16)))
        2 -> Brush.verticalGradient(listOf(Color(0xFF281606), Color(0xFF6B390B), Color(0xFF120A05)))
        3 -> Brush.verticalGradient(listOf(Color(0xFF12092B), Color(0xFF3E166E), Color(0xFF0B0718)))
        4 -> Brush.verticalGradient(listOf(Color(0xFF071F19), Color(0xFF0F4C3E), Color(0xFF06110E)))
        else -> Brush.verticalGradient(listOf(Color(0xFF12081C), Color(0xFF2B0E24), Color(0xFF090A14)))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(slideBg)
            .pointerInput(currentSlide) {
                detectTapGestures(
                    onPress = {
                        isPaused = true
                        tryAwaitRelease()
                        isPaused = false
                    },
                    onTap = { offset ->
                        if (offset.x < size.width * 0.34f) {
                            if (currentSlide > 0) currentSlide--
                        } else if (offset.x > size.width * 0.66f) {
                            if (currentSlide < WRAPPED_SLIDE_COUNT - 1) currentSlide++
                        }
                    },
                )
            },
    ) {
        // Subtle ambient light blobs behind slide content
        Canvas(modifier = Modifier.fillMaxSize()) {
            val accentA = when (currentSlide) {
                0 -> Color(0x45FF3B30)
                1 -> Color(0x450A84FF)
                2 -> Color(0x45FFD60A)
                3 -> Color(0x45BF5AF2)
                4 -> Color(0x4530D158)
                else -> Color(0x45FF453A)
            }
            val accentB = when (currentSlide) {
                0 -> Color(0x38FF9F0A)
                1 -> Color(0x3864D2FF)
                2 -> Color(0x38FF6B35)
                3 -> Color(0x38FF375F)
                4 -> Color(0x38FFD60A)
                else -> Color(0x38FF9F0A)
            }
            drawCircle(
                brush = Brush.radialGradient(listOf(accentA, Color.Transparent), center = Offset(size.width * 0.15f, size.height * 0.22f), radius = size.width * 0.72f),
                radius = size.width * 0.72f,
                center = Offset(size.width * 0.15f, size.height * 0.22f),
            )
            drawCircle(
                brush = Brush.radialGradient(listOf(accentB, Color.Transparent), center = Offset(size.width * 0.88f, size.height * 0.74f), radius = size.width * 0.68f),
                radius = size.width * 0.68f,
                center = Offset(size.width * 0.88f, size.height * 0.74f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            // Top Stories progress bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                for (i in 0 until WRAPPED_SLIDE_COUNT) {
                    val fill = when {
                        i < currentSlide -> 1f
                        i == currentSlide -> progress.value
                        else -> 0f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.2.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.24f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fill.coerceIn(0f, 1f))
                                .background(Color.White),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Top bar: CINEMAPP WRAPPED label + Close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "CINEMAPP WRAPPED · ${yearLabel.uppercase()}",
                        fontFamily = OswaldFont,
                        fontSize = 13.sp,
                        letterSpacing = 1.6.sp,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    Text(
                        text = shareHandle,
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.60f),
                    )
                }
                GlassCircleButton(onClick = onClose, size = 38.dp) {
                    Text("✕", fontSize = 15.sp, color = Color.White)
                }
            }

            // Main animated slide stage
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = currentSlide,
                    transitionSpec = {
                        (fadeIn(tween(340)) + scaleIn(initialScale = 0.94f, animationSpec = tween(340)))
                            .togetherWith(fadeOut(tween(220)))
                    },
                    label = "wrapped_slide",
                ) { slideIdx ->
                    when (slideIdx) {
                        0 -> SlideIntro(stats)
                        1 -> SlideVolume(stats)
                        2 -> SlideRatings(stats)
                        3 -> SlideGenres(stats)
                        4 -> SlideTopTitles(stats, viewModel)
                        else -> SlideSummaryCard(stats, viewModel)
                    }
                }
            }

            // Bottom action bar: Save slide / Share slide + Next/Prev hint
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CinemaPillButton(
                    text = if (isGenerating) "Generando…" else "Descargar",
                    enabled = !isGenerating,
                    modifier = Modifier.weight(1f),
                    onClick = { exportCurrentSlide(share = false) },
                )
                CinemaPillButton(
                    text = if (currentSlide == WRAPPED_SLIDE_COUNT - 1) "Compartir resumen" else "Compartir tarjeta",
                    primary = true,
                    enabled = !isGenerating,
                    modifier = Modifier.weight(1.35f),
                    onClick = { exportCurrentSlide(share = true) },
                )
            }
        }

        if (isGenerating) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = CinemaAccent)
            }
        }
    }
}

@Composable
private fun SlideIntro(stats: WrappedStats) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.78f,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "intro_scale",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "TU AÑO EN EL VIDEOCLUB",
            fontFamily = OswaldFont,
            fontSize = 15.sp,
            letterSpacing = 3.sp,
            color = Color(0xFFFFD60A),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (stats.yearLabel == "Todo") "HISTÓRICO" else stats.yearLabel,
            fontFamily = ChonburiFont,
            fontSize = if (stats.yearLabel == "Todo") 52.sp else 86.sp,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Películas y series que marcaron tu pantalla.",
            fontSize = 18.sp,
            color = Color.White.copy(alpha = 0.82f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(26.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .border(0.8.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                .padding(horizontal = 18.dp, vertical = 8.dp),
        ) {
            Text(
                text = stats.authorHandle,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
        Spacer(Modifier.height(28.dp))
        Text(
            text = "Toca a la derecha para avanzar ›",
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.45f),
        )
    }
}

@Composable
private fun SlideVolume(stats: WrappedStats) {
    val animTotal = remember { Animatable(0f) }
    LaunchedEffect(stats.totalCount) {
        animTotal.snapTo(0f)
        animTotal.animateTo(stats.totalCount.toFloat(), tween(900, easing = FastOutSlowInEasing))
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "NO PARASTE DE DARLE AL PLAY",
            fontFamily = OswaldFont,
            fontSize = 14.sp,
            letterSpacing = 2.4.sp,
            color = Color(0xFF64D2FF),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = animTotal.value.roundToInt().toString(),
            fontFamily = ChonburiFont,
            fontSize = 84.sp,
            color = Color.White,
        )
        Text(
            text = if (stats.totalCount == 1) "TÍTULO VISTO" else "TÍTULOS VISTOS",
            fontFamily = OswaldFont,
            fontSize = 20.sp,
            letterSpacing = 2.sp,
            color = Color.White.copy(alpha = 0.90f),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${stats.movieCount} películas · ${stats.tvCount} series",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFFFD60A),
        )

        if (stats.peakMonthCount > 0) {
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Tu mes récord fue ${stats.peakMonthName} con ${stats.peakMonthCount} títulos",
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.80f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            // Animated monthly bar chart
            val maxM = stats.monthCounts.maxOrNull()?.coerceAtLeast(1) ?: 1
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                for (i in 0 until 12) {
                    val cnt = stats.monthCounts[i]
                    val targetFrac = (cnt.toFloat() / maxM.toFloat()).coerceIn(0f, 1f)
                    val animFrac by animateFloatAsState(
                        targetValue = targetFrac,
                        animationSpec = tween(750 + i * 45, easing = FastOutSlowInEasing),
                        label = "bar_$i",
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (cnt > 0) {
                            Text("$cnt", fontSize = 10.sp, color = Color.White.copy(alpha = 0.78f))
                            Spacer(Modifier.height(2.dp))
                        }
                        Box(
                            modifier = Modifier
                                .width(12.dp)
                                .height((72f * animFrac).coerceAtLeast(if (cnt > 0) 6f else 2f).dp)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(
                                    if (cnt == maxM && cnt > 0) Color(0xFFFFD60A)
                                    else if (cnt > 0) Color(0xFF64D2FF)
                                    else Color.White.copy(alpha = 0.16f)
                                ),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(WRAPPED_MONTH_SHORT[i], fontSize = 10.sp, color = Color.White.copy(alpha = 0.65f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideRatings(stats: WrappedStats) {
    val animAvg = remember { Animatable(0f) }
    LaunchedEffect(stats.avgRating) {
        animAvg.snapTo(0f)
        animAvg.animateTo(stats.avgRating, tween(950, easing = FastOutSlowInEasing))
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "TU CRITERIO CINÉFILO",
            fontFamily = OswaldFont,
            fontSize = 14.sp,
            letterSpacing = 2.4.sp,
            color = Color(0xFFFFD60A),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (stats.ratedCount > 0) String.format(Locale.US, "★ %.1f", animAvg.value) else "—",
            fontFamily = ChonburiFont,
            fontSize = 76.sp,
            color = CinemaGold,
        )
        Text(
            text = "NOTA MEDIA (${stats.ratedCount} valorados)",
            fontSize = 13.sp,
            color = Color.White.copy(alpha = 0.75f),
        )
        Spacer(Modifier.height(22.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White.copy(alpha = 0.10f))
                .border(0.8.dp, Color(0x66FFD60A), RoundedCornerShape(20.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stats.personaTitle.uppercase(),
                    fontFamily = OswaldFont,
                    fontSize = 22.sp,
                    letterSpacing = 1.5.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stats.personaSubtitle,
                    fontSize = 14.sp,
                    color = Color.White.copy(alpha = 0.80f),
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (stats.fiveStarCount > 0) {
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Has coronado ${stats.fiveStarCount} obras maestras con ★ 4.5 o más",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFFFFE58F),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SlideGenres(stats: WrappedStats) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "TUS GÉNEROS REYES",
            fontFamily = OswaldFont,
            fontSize = 14.sp,
            letterSpacing = 2.4.sp,
            color = Color(0xFFDF8BFF),
        )
        Spacer(Modifier.height(10.dp))
        val topG = stats.topGenres
        if (topG.isEmpty()) {
            Text(
                text = "Aún no hay géneros registrados en este periodo.",
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
            )
        } else {
            Text(
                text = topG.first().name.uppercase(),
                fontFamily = ChonburiFont,
                fontSize = 40.sp,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "fue tu obsesión número 1",
                fontSize = 15.sp,
                color = Color.White.copy(alpha = 0.76f),
            )
            Spacer(Modifier.height(24.dp))
            val maxCnt = topG.first().count.coerceAtLeast(1)
            val barColors = listOf(Color(0xFFFF375F), Color(0xFFBF5AF2), Color(0xFF64D2FF), Color(0xFFFFD60A))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                topG.take(4).forEachIndexed { idx, g ->
                    val frac by animateFloatAsState(
                        targetValue = (g.count.toFloat() / maxCnt.toFloat()).coerceIn(0.12f, 1f),
                        animationSpec = tween(750 + idx * 120, easing = FastOutSlowInEasing),
                        label = "genre_$idx",
                    )
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "#${idx + 1}  ${g.name}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = "${g.count} (${g.percent}%)",
                                fontSize = 14.sp,
                                color = Color.White.copy(alpha = 0.78f),
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(frac)
                                    .clip(CircleShape)
                                    .background(barColors[idx % barColors.size]),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideTopTitles(stats: WrappedStats, viewModel: CinemAppViewModel) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "TUS FAVORITOS DEL AÑO",
            fontFamily = OswaldFont,
            fontSize = 14.sp,
            letterSpacing = 2.4.sp,
            color = Color(0xFF30D158),
        )
        Spacer(Modifier.height(10.dp))
        if (stats.topFilms.isEmpty()) {
            Text(
                text = "Valora tus películas o series para ver tu Top del año.",
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
            )
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                stats.topFilms.take(5).forEachIndexed { idx, film ->
                    WrappedTopRow(rank = idx + 1, film = film, viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun WrappedTopRow(rank: Int, film: Film, viewModel: CinemAppViewModel) {
    val thumb by produceState<Bitmap?>(null, film.id, film.posterPath, film.poster) {
        value = viewModel.tmdb.loadPosterBitmap(film, "w154")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (rank == 1) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f))
            .border(
                width = if (rank == 1) 1.dp else 0.5.dp,
                color = if (rank == 1) Color(0x99FFD60A) else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "#$rank",
            fontFamily = OswaldFont,
            fontSize = if (rank == 1) 22.sp else 18.sp,
            fontWeight = FontWeight.Bold,
            color = if (rank == 1) CinemaGold else Color.White.copy(alpha = 0.75f),
            modifier = Modifier.width(30.dp),
        )
        if (thumb != null) {
            Image(
                bitmap = thumb!!.asImageBitmap(),
                contentDescription = film.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(36.dp, 52.dp)
                    .clip(RoundedCornerShape(5.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp, 52.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.White.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Text("🎬", fontSize = 14.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = film.title,
                fontSize = if (rank == 1) 16.sp else 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val kind = if (film.type == "tv") "Serie" else "Película"
            val meta = listOfNotNull(kind, film.year, film.director).joinToString(" · ")
            Text(
                text = meta,
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = String.format(Locale.US, "★ %.1f", film.rating),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = CinemaGold,
        )
    }
}

@Composable
private fun SlideSummaryCard(stats: WrappedStats, viewModel: CinemAppViewModel) {
    val summaryBmp by produceState<Bitmap?>(null, stats) {
        value = runCatching { viewModel.shareGen.makeWrappedSlideCard(stats, WRAPPED_SLIDE_COUNT - 1) }.getOrNull()
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight(0.95f)
                .aspectRatio(9f / 16f)
                .shadow(22.dp, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0E091A)),
            contentAlignment = Alignment.Center,
        ) {
            if (summaryBmp != null) {
                Image(
                    bitmap = summaryBmp!!.asImageBitmap(),
                    contentDescription = "CinemApp Wrapped",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                CircularProgressIndicator(color = CinemaAccent)
            }
        }
    }
}
