package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.art.WoodTextures
import com.example.art.drawFiveStarSpineSticker
import com.example.model.Film
import com.example.model.ShelfItem
import com.example.model.SortOrder
import com.example.model.TrophyProgress
import com.example.model.VhsCatalog
import com.example.ui.CinemAppUiState
import com.example.ui.CinemAppViewModel
import com.example.ui.ShelfRow
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.ChonburiFont
import com.example.ui.theme.CinemaAccent
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaGlass
import com.example.ui.theme.CinemaGlassBorder
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaSeparator
import com.example.ui.theme.CinemaText
import com.example.ui.theme.CinemaTextSecondary
import com.example.ui.theme.OswaldFont
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private data class LampSpec(
    val xUnits: Float,
    val cordUnits: Float,
    val shadeWidthUnits: Float,
    val shadeHeightUnits: Float,
)

private val LAMPS = listOf(
    LampSpec(xUnits = 135f, cordUnits = 112f, shadeWidthUnits = 86f, shadeHeightUnits = 38f),
    LampSpec(xUnits = 350f, cordUnits = 84f, shadeWidthUnits = 94f, shadeHeightUnits = 42f),
    LampSpec(xUnits = 565f, cordUnits = 120f, shadeWidthUnits = 86f, shadeHeightUnits = 38f),
)

private enum class MenuPage { MAIN, YEARS, GENRES }

@Composable
fun ShelfScreen(
    state: CinemAppUiState,
    viewModel: CinemAppViewModel,
) {
    val spineVersion by viewModel.spineVersion.collectAsState()
    var menuOpen by remember { mutableStateOf(false) }
    var menuPage by remember { mutableStateOf(MenuPage.MAIN) }
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current

        BackHandler(enabled = menuOpen || state.isVisiting) {
            if (menuOpen) {
                menuOpen = false
            } else if (state.isVisiting) {
                viewModel.exitVisitMode()
            }
        }

    val isArrakis = state.effectiveSceneId == com.example.model.SceneCatalog.ID_ARRAKIS
    val rootBg = if (isArrakis) {
        Brush.verticalGradient(
            0f to Color(0xFFDED1BF),
            0.22f to Color(0xFFD1BEA7),
            0.55f to Color(0xFF8C6239),
            1f to Color(0xFF5A3B1F),
        )
    } else {
        Brush.verticalGradient(
            0f to Color(0xFF070709),
            0.35f to Color(0xFF09090B),
            1f to Color(0xFF050507),
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(rootBg),
    ) {
        val baseDensity = LocalDensity.current
        val viewportW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val viewportH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // Logical cabinet width is 700 units (1 unit = 1dp at fontScale=1f, scaled via graphicsLayer)
        val wuPx = with(baseDensity) { 700.dp.toPx() }
        val fitZ = remember(viewportW, wuPx) { max(0.25f, viewportW / wuPx) }
        val maxZ = 3.2f

        val statusBarTopPx = WindowInsets.statusBars.getTop(baseDensity).toFloat()
        val navBarBottomPx = WindowInsets.navigationBars.getBottom(baseDensity).toFloat()
        val topSafePx = statusBarTopPx + with(baseDensity) { 48.dp.toPx() }
        val bottomPadPx = navBarBottomPx + with(baseDensity) { 96.dp.toPx() }

        val rowCount = state.shelfRows.size.coerceAtLeast(4)
        // Total logical cabinet height: lamps(250) + sign(170) + rail(28) + rows(352*n) + base(26) + feet(24) + floor(80)
        val totalLogicalH = 250f + 170f + 28f + rowCount * 352f + 26f + 24f + 80f
        val totalLogicalHPx = with(baseDensity) { totalLogicalH.dp.toPx() }

        var zoom by remember(fitZ) { mutableFloatStateOf(fitZ) }
        var panX by remember(fitZ) { mutableFloatStateOf(0f) }
        var panY by remember(topSafePx) { mutableFloatStateOf(topSafePx) }
        val zoomAnim = remember { Animatable(fitZ) }

        fun clampOffsets(targetZ: Float, rawX: Float, rawY: Float): Pair<Float, Float> {
            val contentW = wuPx * targetZ
            val contentH = totalLogicalHPx * targetZ
            val clampedX = if (contentW <= viewportW) {
                (viewportW - contentW) / 2f
            } else {
                rawX.coerceIn(viewportW - contentW, 0f)
            }
            val minY = min(topSafePx, viewportH - contentH - bottomPadPx)
            val clampedY = rawY.coerceIn(minY, topSafePx)
            return clampedX to clampedY
        }

        LaunchedEffect(fitZ, totalLogicalHPx, topSafePx) {
            if (zoom < fitZ) {
                zoom = fitZ
            }
            val (cx, cy) = clampOffsets(zoom, panX, panY)
            panX = cx
            panY = cy
        }

        fun animateZoomTo(targetZ: Float, focusContentPxX: Float? = null, focusContentPxY: Float? = null) {
            val nz = targetZ.coerceIn(fitZ, maxZ)
            val vx = viewportW / 2f
            val vy = viewportH / 2f
            val cx = focusContentPxX ?: ((vx - panX) / zoom)
            val cy = focusContentPxY ?: ((vy - panY) / zoom)
            scope.launch {
                val startZ = zoom
                zoomAnim.snapTo(startZ)
                zoomAnim.animateTo(nz, tween(300, easing = FastOutSlowInEasing)) {
                    val curZ = value
                    zoom = curZ
                    val rawX = vx - cx * curZ
                    val rawY = vy - cy * curZ
                    val (clX, clY) = clampOffsets(curZ, rawX, rawY)
                    panX = clX
                    panY = clY
                }
            }
        }

        val latestClamp by rememberUpdatedState<(Float, Float, Float) -> Pair<Float, Float>> { zVal, rx, ry ->
            clampOffsets(zVal, rx, ry)
        }
        val latestFitZ by rememberUpdatedState(fitZ)

        // Scrollable + Zoomable Shelf Surface
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var zoomGesture = 1f
                        var panMotion = Offset.Zero
                        var pastTouchSlop = false
                        val touchSlop = viewConfiguration.touchSlop

                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val canceled = event.changes.any { !it.pressed && !it.changedToUpIgnoreConsumed() }
                            if (!canceled) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (!pastTouchSlop) {
                                    zoomGesture *= zoomChange
                                    panMotion += panChange
                                    val centroidSize = event.calculateCentroidSize(useCurrent = false)
                                    val zoomMotion = abs(1f - zoomGesture) * centroidSize
                                    val panDist = panMotion.getDistance()
                                    if (event.changes.size >= 2 || zoomMotion > touchSlop || panDist > touchSlop) {
                                        pastTouchSlop = true
                                    }
                                }
                                if (pastTouchSlop) {
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    if (centroid != Offset.Unspecified && (zoomChange != 1f || panChange != Offset.Zero)) {
                                        if (menuOpen) menuOpen = false
                                        val oldZ = zoom
                                        val nz = (oldZ * zoomChange).coerceIn(latestFitZ, maxZ)
                                        val ratio = nz / oldZ
                                        val rawX = centroid.x - (centroid.x - panX) * ratio + panChange.x
                                        val rawY = centroid.y - (centroid.y - panY) * ratio + panChange.y
                                        zoom = nz
                                        val (cx, cy) = latestClamp(nz, rawX, rawY)
                                        panX = cx
                                        panY = cy
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            val (clX, clY) = clampOffsets(zoom, panX, panY)

            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1f),
            ) {
                Box(
                    modifier = Modifier
                        .wrapContentSize(unbounded = true, align = Alignment.TopStart)
                        .width(700.dp)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = zoom
                            scaleY = zoom
                            translationX = clX
                            translationY = clY
                        },
                ) {
                    if (isArrakis) {
                        // Seamless desert sky extension far above y=0 (behind any status bar / tall display — zero cutoff line!)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                                .offset(y = (-355).dp)
                                .background(
                                    Brush.verticalGradient(
                                        0f to Color(0xFFD8C8B4),
                                        0.55f to Color(0xFFD4C2AC),
                                        1f to Color(0xFFD1BEA7),
                                    )
                                ),
                        )
                        // Zoomed-in immersive Arrakeen panorama extending all the way behind the status bar down to shelf crown
                        Image(
                            painter = painterResource(id = com.example.R.drawable.scene_arrakis),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.BottomCenter,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(600.dp)
                                .offset(y = (-175).dp),
                        )
                        // Ultra-soft feathered top sky blend so there is ZERO horizontal seam anywhere near the status bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .offset(y = (-175).dp)
                                .background(
                                    Brush.verticalGradient(
                                        0f to Color(0xFFD1BEA7),
                                        0.35f to Color(0x99D1BEA7),
                                        1f to Color.Transparent,
                                    )
                                ),
                        )
                        // Infinite seamless perspective dunes continuing behind the wooden shelf & base
                        val loopTileH = 938.dp
                        val remH = (totalLogicalH - 415f).coerceAtLeast(0f)
                        val loopCount = ((remH / 938f).toInt() + 1).coerceAtLeast(1)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = 415.dp),
                        ) {
                            repeat(loopCount) {
                                Image(
                                    painter = painterResource(id = com.example.R.drawable.scene_arrakis_dunes_loop),
                                    contentDescription = null,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(loopTileH),
                                )
                            }
                        }
                    } else {
                        // Physically rendered matte plaster wall illuminated per-pixel by the 3 downward pendant cones & crimson neon
                        val wallImg = remember(state.woodTextures) {
                            state.woodTextures?.wall?.takeIf { !it.isRecycled }?.asImageBitmap()
                        }
                        if (wallImg != null) {
                            Image(
                                bitmap = wallImg,
                                contentDescription = null,
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(440.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(440.dp)
                                    .background(Color(0xFF0A090B)),
                            )
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Ceiling space above Neon Sign (250dp)
                        Spacer(modifier = Modifier.fillMaxWidth().height(250.dp))

                        // Neon CINEMAPP Sign (170dp) + Wooden Cabinet
                        Column(modifier = Modifier.fillMaxWidth()) {
                            NeonSign(isArrakis = isArrakis)

                            WoodenCabinet(
                                rows = state.shelfRows,
                                wood = state.woodTextures,
                                showFiveStar = state.showFiveStarStickers,
                                searchQuery = state.searchQuery,
                                spineVersion = spineVersion,
                                viewModel = viewModel,
                                isEmptyMessage = when {
                                    state.visibleCount == 0 && state.isFilterActive -> s.emptyFiltered
                                    state.visibleCount == 0 -> s.emptyShelf
                                    else -> null
                                },
                                onTapeTap = { film ->
                                    if (menuOpen) {
                                        menuOpen = false
                                    } else {
                                        viewModel.openFilmDetail(film.id)
                                    }
                                },
                                onTrophyTap = { trophyId ->
                                    if (menuOpen) {
                                        menuOpen = false
                                    } else {
                                        viewModel.openTrophyDetail(trophyId)
                                    }
                                },
                                onRowDoubleTap = { rowIdx ->
                                    if (menuOpen) {
                                        menuOpen = false
                                        return@WoodenCabinet
                                    }
                                    if (zoom < 1.15f) {
                                        val rowCenterY = 250f + 170f + 28f + rowIdx * 352f + 176f
                                        val focusPxX = with(baseDensity) { 350.dp.toPx() }
                                        val focusPxY = with(baseDensity) { rowCenterY.dp.toPx() }
                                        animateZoomTo(1.75f, focusContentPxX = focusPxX, focusContentPxY = focusPxY)
                                    } else {
                                        animateZoomTo(fitZ)
                                    }
                                },
                            )
                        }

                        // Base & Feet (50dp)
                        CabinetBase(wood = state.woodTextures)

                        // Floor subtle shadow & ambient grounding (80dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .background(
                                    Brush.verticalGradient(
                                        0f to Color(0x99000000),
                                        0.35f to Color(0x33000000),
                                        1f to Color.Transparent,
                                    )
                                ),
                        )
                    }

                    // Physical ceiling pendant fixtures (only in classic indoor Videoclub)
                    if (!isArrakis) {
                        HangingLamps()
                    }
                }
            }
        }

        // Click outside menu scrim
        if (menuOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { menuOpen = false }
                    },
            )
        }

        // Visit Mode Banner or Top-Center Counter Pill (#cnt)
        if (state.isVisiting && state.visitingProfile != null) {
            val vp = state.visitingProfile
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GlassSurface(
                    containerColor = CinemaAccent.copy(alpha = 0.34f),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ProfileAvatarBadge(vp.displayName, vp.avatarColor, vp.photoBase64, size = 20.dp)
                        Text(
                            text = "@${vp.handle}" + if (state.commonTitlesCount > 0) " · ${state.commonTitlesCount} ${s.inCommonSuffix}" else "",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CinemaText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f))
                                .clickable { viewModel.exitVisitMode() }
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = s.backToMine,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CinemaText,
                            )
                        }
                    }
                }
                val visitStatsInteraction = remember { MutableInteractionSource() }
                GlassSurface(
                    modifier = Modifier
                        .liquidPress(visitStatsInteraction)
                        .testTag("stats_counter_pill")
                        .clickable(
                            interactionSource = visitStatsInteraction,
                            indication = null,
                        ) {
                            menuOpen = false
                            viewModel.openYearStats()
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = state.counterLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CinemaText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(text = "📊", fontSize = 11.sp)
                    }
                }
            }
        } else {
            val statsInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 10.dp),
            ) {
                GlassSurface(
                    modifier = Modifier
                        .liquidPress(statsInteraction)
                        .testTag("stats_counter_pill")
                        .clickable(
                            interactionSource = statsInteraction,
                            indication = null,
                        ) {
                            menuOpen = false
                            viewModel.openYearStats()
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = state.counterLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CinemaText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (state.searchQuery.isNotBlank()) {
                            Text(
                                text = "✕",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CinemaTextSecondary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { viewModel.setSearchQuery("") }
                                    .padding(horizontal = 4.dp),
                            )
                        } else {
                            Text(
                                text = "📊",
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }
        }

        // Filter & Sort Popover Menu morphing up from bottom-left Filters button
        val menuProgress by animateFloatAsState(
            targetValue = if (menuOpen) 1f else 0f,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = 400f,
            ),
            label = "filterMenuMorph",
        )
        if (menuProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 14.dp, bottom = 74.dp)
                    .widthIn(min = 248.dp, max = 300.dp)
                    .heightIn(max = 460.dp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.18f, 1f)
                        val sc = 0.2f + 0.8f * menuProgress
                        scaleX = sc
                        scaleY = sc
                        alpha = menuProgress.coerceIn(0f, 1f)
                    },
            ) {
                FilterDropdownMenu(
                    state = state,
                    page = menuPage,
                    onPageChange = { menuPage = it },
                    onDismiss = { menuOpen = false },
                    viewModel = viewModel,
                )
            }
        }

        // Bottom Floating Apple Liquid Glass Dock
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Far-left: Profile (includes Settings inside)
            GlassCircleButton(
                onClick = {
                    menuOpen = false
                    viewModel.openProfile()
                },
                size = 48.dp,
                modifier = Modifier.testTag("profile_button"),
                containerColor = if (state.incomingRequests.isNotEmpty()) CinemaAccent.copy(alpha = 0.55f) else CinemaGlass,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val own = state.ownProfile
                    if (own != null) {
                        ProfileAvatarBadge(
                            displayName = own.displayName,
                            colorIndex = own.avatarColor,
                            photoBase64 = own.photoBase64,
                            size = 30.dp,
                        )
                    } else {
                        Text("👤", fontSize = 17.sp, color = CinemaText)
                    }
                    if (state.incomingRequests.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF453A)),
                        )
                    }
                }
            }

            // Left: Filters only
            GlassCircleButton(
                onClick = {
                    menuPage = MenuPage.MAIN
                    menuOpen = !menuOpen
                },
                size = 48.dp,
                modifier = Modifier.testTag("sort_menu_button"),
                containerColor = if (state.isFilterActive || menuOpen) CinemaAccent.copy(alpha = 0.55f) else CinemaGlass,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = s.filtersHeader,
                    tint = CinemaText,
                    modifier = Modifier.size(21.dp),
                )
            }

            // Center: Películas | Series Liquid Glass capsule
            GlassSurface(
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    SegmentedTabButton(
                        label = s.moviesTab,
                        selected = state.tab == "movie",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tab_movies"),
                        onClick = {
                            menuOpen = false
                            viewModel.setTab("movie")
                        },
                    )
                    SegmentedTabButton(
                        label = s.tvTab,
                        selected = state.tab == "tv",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tab_tv"),
                        onClick = {
                            menuOpen = false
                            viewModel.setTab("tv")
                        },
                    )
                }
            }

            // Far-right: Add (+) Liquid Glass button (hidden in Visit Mode)
            if (!state.isVisiting) {
                GlassCircleButton(
                    onClick = {
                        menuOpen = false
                        viewModel.openAddFilm()
                    },
                    size = 48.dp,
                    modifier = Modifier.testTag("add_film_fab"),
                    containerColor = CinemaAccent.copy(alpha = 0.88f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = s.addButton,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }
        }
    }
}

@Composable
private fun SegmentedTabButton(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .liquidPress(interactionSource, pressedScale = 0.94f)
            .clip(CircleShape)
            .background(
                if (selected) {
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.30f),
                            Color.White.copy(alpha = 0.16f),
                        )
                    )
                } else {
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                }
            )
            .then(
                if (selected) Modifier.border(0.6.dp, Color.White.copy(alpha = 0.36f), CircleShape)
                else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else CinemaTextSecondary,
            maxLines = 1,
        )
    }
}

/* ---------- Hanging Lamps, Neon Sign & Wooden Cabinet ---------- */

@Composable
private fun HangingLamps() {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp),
    ) {
        val u = size.width / 700f

        // Physical minimalist pendant fixtures ONLY — zero floating ovals or rays in the air!
        for (lamp in LAMPS) {
            val cx = lamp.xUnits * u
            val cordBottom = lamp.cordUnits * u
            val sw = lamp.shadeWidthUnits * u
            val sh = lamp.shadeHeightUnits * u
            val rimY = cordBottom + sh

            // Soft physical shadow of suspension cord & conical shade cast slightly down/back onto the dark wall
            drawRect(
                color = Color(0x45000000),
                topLeft = Offset(cx + 3f * u, 4f * u),
                size = androidx.compose.ui.geometry.Size(2.6f * u, cordBottom - 4f * u),
            )

            // Ceiling canopy rose (in deep ceiling shadow)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF0E0F12), Color(0xFF212328), Color(0xFF0C0D10)),
                    startX = cx - 9f * u,
                    endX = cx + 9f * u,
                ),
                topLeft = Offset(cx - 9f * u, 0f),
                size = androidx.compose.ui.geometry.Size(18f * u, 4.5f * u),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5f * u, 1.5f * u),
            )

            // Braided matte fabric suspension cord (unlit above the opaque shade)
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF101114), Color(0xFF26282E), Color(0xFF0E0F12)),
                    startX = cx - 1.3f * u,
                    endX = cx + 1.3f * u,
                ),
                topLeft = Offset(cx - 1.3f * u, 4f * u),
                size = androidx.compose.ui.geometry.Size(2.6f * u, cordBottom - 4f * u),
            )

            // Machined brushed brass collar / socket neck
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF4E3A1F), Color(0xFFA68250), Color(0xFF70542F), Color(0xFF382814)),
                    startX = cx - 5.2f * u,
                    endX = cx + 5.2f * u,
                ),
                topLeft = Offset(cx - 5.2f * u, cordBottom - 6f * u),
                size = androidx.compose.ui.geometry.Size(10.4f * u, 8.5f * u),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * u, 2f * u),
            )

            // Minimalist tapered conical matte-black/charcoal aluminum shade (self-shadowed on top, subtle ambient sheen)
            val neckHalf = 6.2f * u
            val rimHalf = sw * 0.5f
            val conePath = Path().apply {
                moveTo(cx - neckHalf, cordBottom + 2f * u)
                lineTo(cx + neckHalf, cordBottom + 2f * u)
                cubicTo(
                    cx + neckHalf + rimHalf * 0.25f, cordBottom + sh * 0.36f,
                    cx + rimHalf * 0.92f, cordBottom + sh * 0.78f,
                    cx + rimHalf, rimY,
                )
                lineTo(cx - rimHalf, rimY)
                cubicTo(
                    cx - rimHalf * 0.92f, cordBottom + sh * 0.78f,
                    cx - neckHalf - rimHalf * 0.25f, cordBottom + sh * 0.36f,
                    cx - neckHalf, cordBottom + 2f * u,
                )
                close()
            }
            drawPath(
                path = conePath,
                brush = Brush.horizontalGradient(
                    0f to Color(0xFF0E0F12),
                    0.24f to Color(0xFF1F2126),
                    0.38f to Color(0xFF2D3037),
                    0.58f to Color(0xFF181A1E),
                    0.86f to Color(0xFF0D0E11),
                    1f to Color(0xFF16181C),
                    startX = cx - rimHalf,
                    endX = cx + rimHalf,
                ),
            )

            // Warm brushed brass inner reflector visible inside the bottom opening of the cone
            val ovalH = 9.6f * u
            drawOval(
                brush = Brush.radialGradient(
                    0f to Color(0xFFFFF6E3),
                    0.44f to Color(0xFFFFDB9E),
                    0.78f to Color(0xFFB8833D),
                    1f to Color(0xFF4D3416),
                    center = Offset(cx, rimY - 1f * u),
                    radius = rimHalf,
                ),
                topLeft = Offset(cx - rimHalf + 1.2f * u, rimY - ovalH * 0.5f),
                size = androidx.compose.ui.geometry.Size((rimHalf - 1.2f * u) * 2f, ovalH),
            )

            // Diffused warm opal bulb recessed inside the cone reflector
            val bulbHalf = rimHalf * 0.38f
            val bulbH = 4.6f * u
            drawOval(
                brush = Brush.radialGradient(
                    0f to Color(0xFFFFFFFF),
                    0.60f to Color(0xFFFFEFC8),
                    1f to Color(0x00FFD996),
                    center = Offset(cx, rimY - 1.2f * u),
                    radius = bulbHalf,
                ),
                topLeft = Offset(cx - bulbHalf, rimY - bulbH * 0.6f),
                size = androidx.compose.ui.geometry.Size(bulbHalf * 2f, bulbH),
            )

            // Thin dark anodized outer rim lip around the cone opening
            drawOval(
                color = Color(0xFF141519),
                topLeft = Offset(cx - rimHalf, rimY - ovalH * 0.5f),
                size = androidx.compose.ui.geometry.Size(rimHalf * 2f, ovalH),
                style = Stroke(width = 1.2f * u),
            )
        }
    }
}

@Composable
private fun NeonSign(isArrakis: Boolean = false) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val fontSizeSp = remember(density) {
        val maxW = with(density) { 560.dp.toPx() }
        val measured = textMeasurer.measure(
            text = "CINEMAPP",
            style = TextStyle(
                fontFamily = ChonburiFont,
                fontSize = 94.sp,
                letterSpacing = (-1.5).sp,
            ),
            maxLines = 1,
            softWrap = false,
        )
        val rawW = measured.size.width.toFloat().coerceAtLeast(1f)
        val sz = min(94f, 94f * maxW / rawW)
        sz.sp
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Physical mounting frame rails behind glass neon letters — catching localized crimson specular reflections from the tubes!
        Canvas(modifier = Modifier.fillMaxSize()) {
            val u = size.width / 700f
            val left = 72f * u
            val right = size.width - 72f * u
            val railGlintMid = if (isArrakis) Color(0xEBFFC45C) else Color(0xD9FF3B2B)
            val railGlintSide = if (isArrakis) Color(0xAAD97706) else Color(0x99B81D13)
            if (isArrakis) {
                val pLeft = left + (right - left) * 0.08f
                val pRight = left + (right - left) * 0.92f
                val topPostY = size.height * 0.34f
                for (px in listOf(pLeft, pRight)) {
                    drawRoundRect(
                        color = Color(0xFF261910),
                        topLeft = Offset(px - 3.2f * u, topPostY),
                        size = androidx.compose.ui.geometry.Size(6.4f * u, size.height - topPostY + 4f * u),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * u, 2f * u),
                    )
                }
            }
            for (ry in listOf(size.height * 0.36f, size.height * 0.66f)) {
                drawRoundRect(
                    color = Color(0xA6000000),
                    topLeft = Offset(left, ry + 3.4f * u),
                    size = androidx.compose.ui.geometry.Size(right - left, 4.2f * u),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * u, 2f * u),
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF28272B), Color(0xFF121215)),
                        startY = ry,
                        endY = ry + 3.8f * u,
                    ),
                    topLeft = Offset(left, ry),
                    size = androidx.compose.ui.geometry.Size(right - left, 3.8f * u),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * u, 2f * u),
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        0f to Color.Transparent,
                        0.08f to railGlintSide,
                        0.50f to railGlintMid,
                        0.92f to railGlintSide,
                        1f to Color.Transparent,
                        startX = left,
                        endX = right,
                    ),
                    topLeft = Offset(left, ry + 0.3f * u),
                    size = androidx.compose.ui.geometry.Size(right - left, 1.5f * u),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(1f * u, 1f * u),
                )
            }
        }

        val glowColor = if (isArrakis) Color(0xFFD97706) else Color(0xFFE5281B)
        val shadowGlow = if (isArrakis) Color(0xE6F59E0B) else Color(0xD9F0281A)
        val tubeColor = if (isArrakis) Color(0xFFFFB347) else Color(0xFFFF4636)
        val coreColor = if (isArrakis) Color(0xFFFFF7E0) else Color(0xFFFFEAE3)

        Text(
            text = "CINEMAPP",
            fontFamily = ChonburiFont,
            fontSize = fontSizeSp,
            letterSpacing = (-1.5).sp,
            color = Color(0x66060202),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.offset(x = 2.dp, y = 4.dp),
            style = TextStyle(
                drawStyle = Stroke(width = with(density) { 3.4.dp.toPx() }.coerceAtLeast(2f)),
                shadow = Shadow(
                    color = Color(0x73000000),
                    offset = Offset(0f, with(density) { 3.dp.toPx() }),
                    blurRadius = with(density) { 5.dp.toPx() }.coerceAtLeast(2f),
                ),
            ),
        )

        Text(
            text = "CINEMAPP",
            fontFamily = ChonburiFont,
            fontSize = fontSizeSp,
            letterSpacing = (-1.5).sp,
            color = glowColor,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                drawStyle = Stroke(width = with(density) { 3.2.dp.toPx() }.coerceAtLeast(2f)),
                shadow = Shadow(
                    color = shadowGlow,
                    blurRadius = with(density) { 9.dp.toPx() }.coerceAtLeast(3f),
                ),
            ),
        )

        Text(
            text = "CINEMAPP",
            fontFamily = ChonburiFont,
            fontSize = fontSizeSp,
            letterSpacing = (-1.5).sp,
            color = tubeColor,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                drawStyle = Stroke(width = with(density) { 2.2.dp.toPx() }.coerceAtLeast(1.5f)),
            ),
        )

        Text(
            text = "CINEMAPP",
            fontFamily = ChonburiFont,
            fontSize = fontSizeSp,
            letterSpacing = (-1.5).sp,
            color = coreColor,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                drawStyle = Stroke(width = with(density) { 0.95.dp.toPx() }.coerceAtLeast(0.75f)),
            ),
        )
    }
}

@Composable
private fun WoodenCabinet(
    rows: List<ShelfRow>,
    wood: WoodTextures?,
    showFiveStar: Boolean,
    searchQuery: String,
    spineVersion: Int,
    viewModel: CinemAppViewModel,
    isEmptyMessage: String?,
    onTapeTap: (Film) -> Unit,
    onTrophyTap: (String) -> Unit,
    onRowDoubleTap: (Int) -> Unit,
) {
    val wkImg = remember(wood) { wood?.wk?.takeIf { !it.isRecycled }?.asImageBitmap() }
    val wtImg = remember(wood) { wood?.wt?.takeIf { !it.isRecycled }?.asImageBitmap() }
    val wpImg = remember(wood) { wood?.wp?.takeIf { !it.isRecycled }?.asImageBitmap() }
    val wpoImg = remember(wood) { wood?.wpo?.takeIf { !it.isRecycled }?.asImageBitmap() }

    val hasSearch = searchQuery.isNotBlank()
    val density = LocalDensity.current
    val cabinetHeightDp = (28f + rows.size.coerceAtLeast(1) * 352f).dp

    Box(
        modifier = Modifier
            .width(700.dp)
            .height(cabinetHeightDp)
            .clipToBounds()
            .background(Color(0xFF0B0806)),
    ) {
        // Back wall wood tiled at exact 360dp x 360dp + subtle architectural join seams + natural top-down ceiling light falloff
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (wkImg != null) {
                val tilePx = with(density) { 360.dp.toPx() }.roundToInt().coerceAtLeast(1)
                val maxH = size.height.roundToInt()
                val maxW = size.width.roundToInt()
                var ty = 0
                while (ty < maxH) {
                    var tx = 0
                    while (tx < maxW) {
                        drawImage(
                            image = wkImg,
                            dstOffset = IntOffset(tx, ty),
                            dstSize = IntSize(tilePx, tilePx),
                        )
                        tx += tilePx
                    }
                    ty += tilePx
                }
            }
            val grooveStep = with(density) { 116.dp.toPx() }
            val grooveW = with(density) { 1.8.dp.toPx() }.coerceAtLeast(1.1f)
            var gx = grooveStep
            while (gx < size.width - 20f) {
                // Dark aged tongue-and-groove shadow seam + faint worn wood edge highlight next to it
                drawRect(
                    color = Color(0x9E050302),
                    topLeft = Offset(gx, 0f),
                    size = androidx.compose.ui.geometry.Size(grooveW, size.height),
                )
                drawRect(
                    color = Color(0x1FFFD8A8),
                    topLeft = Offset(gx + grooveW, 0f),
                    size = androidx.compose.ui.geometry.Size(grooveW * 0.65f, size.height),
                )
                gx += grooveStep
            }
        }

        // Rows Column (with top padding for rail and horizontal padding for posts) — uniform illumination across all rows!
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 28.dp, start = 26.dp, end = 26.dp),
        ) {
            rows.forEachIndexed { rowIdx, shelfRow ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(352.dp)
                        .pointerInput(rowIdx) {
                            detectTapGestures(onDoubleTap = { onRowDoubleTap(rowIdx) })
                        },
                ) {
                    // Inner side stile ambient occlusion shadows
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to Color(0x9E000000),
                                    0.06f to Color(0x26000000),
                                    0.14f to Color.Transparent,
                                    0.86f to Color.Transparent,
                                    0.94f to Color(0x26000000),
                                    1f to Color(0x9E000000),
                                )
                            ),
                    )
                    // Deep natural shadow cast downward by the shelf plank ABOVE (no LED strips inside shelves!)
                    // Plus subtle ambient bounce near the bottom shelf surface
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color(0xD9000000),
                                    0.13f to Color(0x78000000),
                                    0.30f to Color(0x1F000000),
                                    0.84f to Color.Transparent,
                                    1f to Color(0x52000000),
                                )
                            ),
                    )

                    // Tapes & miniature trophies row sitting on the shelf plank (bottom = 27dp)
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 8.dp, bottom = 27.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        for (item in shelfRow.items) {
                            when (item) {
                                is ShelfItem.Tape -> {
                                    val film = item.film
                                    val sw = VhsCatalog.spineWidth(film).toFloat()
                                    val tl = VhsCatalog.tiltOf(film)
                                    val leftMargin = if (tl != null && tl.angleDeg < 0f) tl.extraWidth else 0f
                                    val rightMargin = 1.6f + (if (tl != null && tl.angleDeg > 0f) tl.extraWidth else 0f)

                                    val matches = if (hasSearch) viewModel.matchesSearch(film, searchQuery) else true
                                    val dimAlpha = if (matches) 1f else 0.16f

                                    key(film.id) {
                                        VhsTapeItem(
                                            film = film,
                                            spineWidthUnits = sw,
                                            leftMarginUnits = leftMargin,
                                            rightMarginUnits = rightMargin,
                                            tiltAngle = tl?.angleDeg ?: 0f,
                                            dimAlpha = dimAlpha,
                                            localExposure = 1.04f,
                                            showFiveStar = showFiveStar,
                                            spineVersion = spineVersion,
                                            viewModel = viewModel,
                                            onClick = { onTapeTap(film) },
                                        )
                                    }
                                }
                                is ShelfItem.Trophy -> {
                                    key("trophy_${item.progress.spec.id}") {
                                        ShelfTrophyItem(
                                            progress = item.progress,
                                            dimAlpha = if (hasSearch) 0.35f else 1f,
                                            onClick = { onTrophyTap(item.progress.spec.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Left & Right side posts (full height of cabinet, behind shelf planks)
        WoodPost(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxHeight()
                .width(26.dp),
            woodBmp = wpoImg,
            isLeft = true,
        )
        WoodPost(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxHeight()
                .width(26.dp),
            woodBmp = wpoImg,
            isLeft = false,
        )

        // Shelf Planks + Labels drawn over the posts (uniform bright warm lighting on every shelf row!)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 28.dp),
        ) {
            rows.forEachIndexed { _, shelfRow ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(352.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(24.dp)
                            .shadow(14.dp),
                    ) {
                        if (wpImg != null) {
                            Image(
                                bitmap = wpImg,
                                contentDescription = null,
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(Modifier.fillMaxSize().background(Color(0xFF342319)))
                        }
                        // Physical underside shadow + woodworking joinery seams at side posts (NO milky white/cream overlay!)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val u = size.width / 700f
                            // Crisp 1px specular oil glint right along the very top edge + natural dark underside shadow
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color(0xFFFFE5BD).copy(alpha = 0.18f),
                                    0.06f to Color.Transparent,
                                    0.74f to Color.Transparent,
                                    0.90f to Color(0x66000000),
                                    1f to Color(0xAD000000),
                                ),
                            )
                            val postW = 26f * u
                            val seamW = (1.3f * u).coerceAtLeast(1f)
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0f to Color(0x78000000),
                                    0.75f to Color(0x34000000),
                                    1f to Color.Transparent,
                                    startX = 0f,
                                    endX = postW + 14f * u,
                                ),
                                topLeft = Offset.Zero,
                                size = androidx.compose.ui.geometry.Size(postW + 14f * u, size.height),
                            )
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0f to Color.Transparent,
                                    0.25f to Color(0x34000000),
                                    1f to Color(0x78000000),
                                    startX = size.width - postW - 14f * u,
                                    endX = size.width,
                                ),
                                topLeft = Offset(size.width - postW - 14f * u, 0f),
                                size = androidx.compose.ui.geometry.Size(postW + 14f * u, size.height),
                            )
                            drawRect(
                                color = Color(0x88080402),
                                topLeft = Offset(postW - seamW * 0.5f, 0f),
                                size = androidx.compose.ui.geometry.Size(seamW, size.height),
                            )
                            drawRect(
                                color = Color(0x88080402),
                                topLeft = Offset(size.width - postW - seamW * 0.5f, 0f),
                                size = androidx.compose.ui.geometry.Size(seamW, size.height),
                            )
                        }
                        // Minimalist brushed anodized videoclub section plaque
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 42.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xE01A191C))
                                .border(0.6.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(3.dp))
                                .padding(horizontal = 8.dp, vertical = 1.5.dp),
                        ) {
                            Text(
                                text = shelfRow.label,
                                fontFamily = OswaldFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.5.sp,
                                letterSpacing = 1.4.sp,
                                color = Color(0xFFE8E2D5),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Top Wooden Crown Rail (.rail) — warm lamp + crimson neon illumination is physically baked into wtImg's wood fibers!
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(26.dp)
                .shadow(12.dp),
        ) {
            if (wtImg != null) {
                Image(
                    bitmap = wtImg,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.fillMaxSize().background(Color(0xFF342319)))
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val u = size.width / 700f
                // Only physical underside shadow + carved moulding groove (zero milky Screen fog!)
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.72f to Color.Transparent,
                        0.88f to Color(0x52000000),
                        1f to Color(0xA8000000),
                    ),
                )
                val grooveY = size.height * 0.54f
                drawRect(
                    color = Color(0x6E070301),
                    topLeft = Offset(8f * u, grooveY),
                    size = androidx.compose.ui.geometry.Size(size.width - 16f * u, (1.4f * u).coerceAtLeast(1f)),
                )
            }
        }

        // Empty hint
        if (!isEmptyMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 60.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = isEmptyMessage,
                    color = CinemaTextSecondary,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun WoodPost(modifier: Modifier, woodBmp: ImageBitmap?, isLeft: Boolean) {
    Box(modifier = modifier) {
        if (woodBmp != null) {
            Image(
                bitmap = woodBmp,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(Modifier.fillMaxSize().background(Color(0xFF4A2F1C)))
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (isLeft) {
                        Brush.horizontalGradient(
                            0f to Color(0x42000000),
                            0.10f to Color(0x42FFD7A0),
                            0.30f to Color.Transparent,
                            0.68f to Color.Transparent,
                            0.92f to Color(0x78000000),
                            1f to Color(0xBA000000),
                        )
                    } else {
                        Brush.horizontalGradient(
                            0f to Color(0xBA000000),
                            0.08f to Color(0x78000000),
                            0.32f to Color.Transparent,
                            0.70f to Color.Transparent,
                            0.90f to Color(0x36FFD7A0),
                            1f to Color(0x42000000),
                        )
                    }
                ),
        )
    }
}

@Composable
private fun CabinetBase(wood: WoodTextures?) {
    val wpImg = remember(wood) { wood?.wp?.takeIf { !it.isRecycled }?.asImageBitmap() }
    val wpoImg = remember(wood) { wood?.wpo?.takeIf { !it.isRecycled }?.asImageBitmap() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Overhanging wooden base (708dp centered over 700dp cabinet, matching margin 0 -4u)
        Box(
            modifier = Modifier
                .requiredWidth(708.dp)
                .height(26.dp)
                .shadow(12.dp),
        ) {
            if (wpImg != null) {
                Image(
                    bitmap = wpImg,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.fillMaxSize().background(Color(0xFF4A2F1C)))
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.65f to Color.Transparent,
                            1f to Color(0x99000000),
                        )
                    ),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 30.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            repeat(2) {
                Box(
                    modifier = Modifier.size(34.dp, 24.dp),
                ) {
                    if (wpoImg != null) {
                        Image(bitmap = wpoImg, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                    } else {
                        Box(Modifier.fillMaxSize().background(Color(0xFF3A2414)))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(0f to Color(0x80000000), 0.4f to Color.Transparent)),
                    )
                }
            }
        }
    }
}

@Composable
private fun VhsTapeItem(
    film: Film,
    spineWidthUnits: Float,
    leftMarginUnits: Float,
    rightMarginUnits: Float,
    tiltAngle: Float,
    dimAlpha: Float,
    localExposure: Float,
    showFiveStar: Boolean,
    spineVersion: Int,
    viewModel: CinemAppViewModel,
    onClick: () -> Unit,
) {
    val textMeasurer = rememberTextMeasurer()
    val artKey = remember(film, spineVersion) {
        "${viewModel.storage.spineKey(film)}:$spineVersion"
    }
    val spineBmp by produceState<Bitmap?>(
        initialValue = viewModel.getCachedSpineSync(film),
        key1 = artKey,
    ) {
        val syncHit = viewModel.getCachedSpineSync(film)
        value = syncHit ?: runCatching { viewModel.loadSpineBitmap(film) }.getOrNull()
    }
    val safeBmp = spineBmp?.takeIf { !it.isRecycled }
    val imageBitmap = remember(safeBmp) { safeBmp?.asImageBitmap() }

    // Multiply actual VHS spine artwork exposure by local lamp illumination (brightens colors & paper without washing out blacks!)
    val spineExposureFilter = remember(localExposure) {
        val rGain = (localExposure * 1.03f).coerceIn(0.60f, 1.26f)
        val gGain = (localExposure * 0.99f).coerceIn(0.58f, 1.20f)
        val bGain = (localExposure * 0.93f).coerceIn(0.55f, 1.12f)
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    rGain, 0f, 0f, 0f, 0f,
                    0f, gGain, 0f, 0f, 0f,
                    0f, 0f, bGain, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
        )
    }

    // Subtle organic height variation (+/- 1.2dp) among worn vintage cardboard slipcases
    val tapeHeightDp = remember(film.id) {
        val hVar = ((VhsCatalog.hashStr("${film.id}:h") % 25L).toFloat() / 24f - 0.5f) * 2.2f
        (300f + hVar).dp
    }

    Box(
        modifier = Modifier
            .padding(start = leftMarginUnits.dp, end = rightMarginUnits.dp)
            .width(spineWidthUnits.dp)
            .height(tapeHeightDp)
            .graphicsLayer {
                alpha = dimAlpha
                if (tiltAngle != 0f) {
                    rotationZ = tiltAngle
                    transformOrigin = TransformOrigin(
                        pivotFractionX = if (tiltAngle > 0f) 1f else 0f,
                        pivotFractionY = 1f,
                    )
                }
            }
            .testTag("vhs_tape_${film.id}")
            .clickable(onClick = onClick),
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = film.title,
                contentScale = ContentScale.FillBounds,
                colorFilter = spineExposureFilter,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Immediate placeholder with title while spine renders
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(2.5.dp))
                    .background(Color(0xFF221B15))
                    .padding(horizontal = 2.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = film.title.take(12).uppercase(),
                    color = Color(0xFFE9D9B3),
                    fontSize = 8.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (showFiveStar && film.isFiveStarBadgeEligible) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawFiveStarSpineSticker(
                    film = film,
                    textMeasurer = textMeasurer,
                    dimAlpha = dimAlpha,
                )
            }
        }
        // Pure physical shadow occlusion clipped to soft slipcase corners so worn rounded edges stay crisp!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(2.5.dp))
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x54000000),
                        0.11f to Color(0x18000000),
                        0.24f to Color.Transparent,
                        0.92f to Color.Transparent,
                        1f to Color(0x4D000000),
                    )
                ),
        )
    }
}

/* ---------- Compact Filter & Sort Menu with Submenus ---------- */

@Composable
private fun FilterDropdownMenu(
    state: CinemAppUiState,
    page: MenuPage,
    onPageChange: (MenuPage) -> Unit,
    onDismiss: () -> Unit,
    viewModel: CinemAppViewModel,
) {
    val tabFilms = remember(state.allFilms, state.tab) {
        state.allFilms.filter { it.type == state.tab }
    }
    val yearCounts = remember(tabFilms) {
        val map = sortedMapOf<String, Int>(reverseOrder())
        var noDate = 0
        for (f in tabFilms) {
            val y = f.watchedYear
            if (y.length == 4) map[y] = (map[y] ?: 0) + 1 else noDate++
        }
        map to noDate
    }
    val genreCounts = remember(tabFilms) {
        val map = linkedMapOf<Int, Int>()
        for (f in tabFilms) {
            for (g in f.genres) {
                map[g] = (map[g] ?: 0) + 1
            }
        }
        map.entries.sortedBy { VhsCatalog.genreName(it.key) }
    }
    val pendingCount = remember(tabFilms) { tabFilms.count { it.isPending } }
    val s = LocalStrings.current

    GlassSurface(
        shape = RoundedCornerShape(20.dp),
        containerColor = Color(0xEB222227),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(6.dp),
        ) {
            when (page) {
                MenuPage.MAIN -> {
                    // Feature #4: Collection Search right inside the menu
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.09f))
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🔍", fontSize = 14.sp)
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (state.searchQuery.isEmpty()) {
                                Text(
                                    s.searchCollectionHint,
                                    color = CinemaTextSecondary,
                                    fontSize = 14.sp,
                                )
                            }
                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = { viewModel.setSearchQuery(it) },
                                singleLine = true,
                                textStyle = TextStyle(color = CinemaText, fontSize = 14.sp),
                                cursorBrush = SolidColor(CinemaAccent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("collection_search_input"),
                            )
                        }
                        if (state.searchQuery.isNotEmpty()) {
                            Text(
                                "✕",
                                color = CinemaTextSecondary,
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { viewModel.setSearchQuery("") }
                                    .padding(horizontal = 4.dp),
                            )
                        }
                    }

                    MenuHeader(s.sortByHeader)
                    SortOrder.entries.forEach { order ->
                        val orderLabel = when (order) {
                            SortOrder.ADDED -> s.sortAdded
                            SortOrder.WATCHED_DESC -> s.sortWatchedDesc
                            SortOrder.RATING_DESC -> s.sortRatingDesc
                            SortOrder.RATING_ASC -> s.sortRatingAsc
                            SortOrder.TITLE_AZ -> s.sortTitleAz
                            SortOrder.BY_GENRE -> s.sortByGenre
                            SortOrder.MANUAL -> s.sortManual
                        }
                        MenuItemRow(
                            title = orderLabel,
                            trailing = if (state.sortOrder == order) "✓" else "",
                            trailingColor = CinemaAccent,
                            onClick = {
                                viewModel.setSortOrder(order)
                                onDismiss()
                            },
                        )
                    }

                    MenuHeader(s.filtersHeader)
                    // Year submenu trigger (Feature #8: years live inside submenu!)
                    val yearSummary = when (state.yearFilter) {
                        "all" -> s.filterAll
                        "none" -> s.noDate
                        else -> state.yearFilter
                    }
                    MenuItemRow(
                        title = s.filterYearWatched,
                        trailing = "$yearSummary ›",
                        trailingColor = if (state.yearFilter != "all") CinemaAccent else CinemaTextSecondary,
                        modifier = Modifier.testTag("menu_years_submenu"),
                        onClick = { onPageChange(MenuPage.YEARS) },
                    )

                    // Genre submenu trigger (Feature #8: genres live inside submenu!)
                    val genreSummary = state.genreFilter?.let { VhsCatalog.genreName(it) } ?: s.filterAll
                    MenuItemRow(
                        title = s.filterGenre,
                        trailing = "$genreSummary ›",
                        trailingColor = if (state.genreFilter != null) CinemaAccent else CinemaTextSecondary,
                        modifier = Modifier.testTag("menu_genres_submenu"),
                        onClick = { onPageChange(MenuPage.GENRES) },
                    )

                    // Pendientes quick filter (Feature #6)
                    MenuItemRow(
                        title = "${s.filterPendingOnly} ($pendingCount)",
                        trailing = if (state.pendingOnly) "✓" else "",
                        trailingColor = CinemaAccent,
                        onClick = {
                            viewModel.setPendingOnly(!state.pendingOnly)
                            onDismiss()
                        },
                    )

                    // Pegatina ★ 5 toggle (Feature #7)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewModel.toggleFiveStarStickers(!state.showFiveStarStickers) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(s.fiveStarStickerToggle, fontSize = 15.sp, color = CinemaText)
                        Text(
                            text = if (state.showFiveStarStickers) "ON" else "OFF",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (state.showFiveStarStickers) CinemaGold else CinemaTextSecondary,
                        )
                    }

                    if (state.isFilterActive) {
                        MenuItemRow(
                            title = s.clearFilters,
                            trailing = "↺",
                            trailingColor = CinemaAccent,
                            onClick = {
                                viewModel.clearAllFilters()
                                onDismiss()
                            },
                        )
                    }
                }

                MenuPage.YEARS -> {
                    MenuItemRow(
                        title = "‹ Año de visionado",
                        trailing = "",
                        titleWeight = FontWeight.Bold,
                        onClick = { onPageChange(MenuPage.MAIN) },
                    )
                    Box(Modifier.fillMaxWidth().height(0.5.dp).background(CinemaSeparator))
                    MenuItemRow(
                        title = "Todos",
                        trailing = if (state.yearFilter == "all") "✓" else tabFilms.size.toString(),
                        trailingColor = if (state.yearFilter == "all") CinemaAccent else CinemaTextSecondary,
                        onClick = {
                            viewModel.setYearFilter("all")
                            onDismiss()
                        },
                    )
                    yearCounts.first.forEach { (y, cnt) ->
                        MenuItemRow(
                            title = y,
                            trailing = if (state.yearFilter == y) "✓" else cnt.toString(),
                            trailingColor = if (state.yearFilter == y) CinemaAccent else CinemaTextSecondary,
                            onClick = {
                                viewModel.setYearFilter(y)
                                onDismiss()
                            },
                        )
                    }
                    if (yearCounts.second > 0) {
                        MenuItemRow(
                            title = "Sin fecha",
                            trailing = if (state.yearFilter == "none") "✓" else yearCounts.second.toString(),
                            trailingColor = if (state.yearFilter == "none") CinemaAccent else CinemaTextSecondary,
                            onClick = {
                                viewModel.setYearFilter("none")
                                onDismiss()
                            },
                        )
                    }
                }

                MenuPage.GENRES -> {
                    MenuItemRow(
                        title = "‹ Género",
                        trailing = "",
                        titleWeight = FontWeight.Bold,
                        onClick = { onPageChange(MenuPage.MAIN) },
                    )
                    Box(Modifier.fillMaxWidth().height(0.5.dp).background(CinemaSeparator))
                    MenuItemRow(
                        title = "Todos",
                        trailing = if (state.genreFilter == null) "✓" else tabFilms.size.toString(),
                        trailingColor = if (state.genreFilter == null) CinemaAccent else CinemaTextSecondary,
                        onClick = {
                            viewModel.setGenreFilter(null)
                            onDismiss()
                        },
                    )
                    if (genreCounts.isEmpty()) {
                        Text(
                            text = "Sin géneros cargados aún (usa Datos de TMDB en la ficha).",
                            color = CinemaTextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp),
                        )
                    } else {
                        genreCounts.forEach { (gid, cnt) ->
                            val selected = state.genreFilter == gid
                            MenuItemRow(
                                title = VhsCatalog.genreName(gid),
                                trailing = if (selected) "✓" else cnt.toString(),
                                trailingColor = if (selected) CinemaAccent else CinemaTextSecondary,
                                onClick = {
                                    viewModel.setGenreFilter(gid)
                                    onDismiss()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuHeader(text: String) {
    Text(
        text = text.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        color = CinemaTextSecondary,
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 3.dp),
    )
}

@Composable
private fun MenuItemRow(
    title: String,
    trailing: String,
    modifier: Modifier = Modifier,
    trailingColor: Color = CinemaText,
    titleWeight: FontWeight = FontWeight.Normal,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 42.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = titleWeight,
            color = CinemaText,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailing.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailing,
                fontSize = 14.sp,
                color = trailingColor,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun ShelfTrophyItem(
    progress: TrophyProgress,
    dimAlpha: Float,
    onClick: () -> Unit,
) {
    val spec = progress.spec
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .padding(horizontal = 5.dp)
            .width(spec.widthUnits.dp)
            .height(spec.heightUnits.dp)
            .alpha(dimAlpha)
            .liquidPress(interaction, pressedScale = 0.94f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Soft realistic contact shadow grounded right on the aged wood plank
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.86f)
                .height(8.dp),
        ) {
            drawOval(
                brush = Brush.radialGradient(
                    0f to Color(0xBF000000),
                    0.65f to Color(0x66000000),
                    1f to Color.Transparent,
                ),
            )
        }
        Image(
            painter = painterResource(spec.drawableRes),
            contentDescription = spec.title,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 2.dp),
        )
    }
}
