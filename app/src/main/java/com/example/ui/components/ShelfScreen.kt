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
import com.example.model.SortOrder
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF161316),
                    0.32f to Color(0xFF0E0C0E),
                    1f to Color(0xFF060507),
                )
            ),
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
                    // Background plaster wall softly washed by the 3 ceiling lamps (NO visible rays/cones in the air!)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(520.dp),
                    ) {
                        val u = size.width / 700f
                        for (lamp in LAMPS) {
                            val cx = lamp.xUnits * u
                            val rimY = (lamp.cordUnits + lamp.shadeHeightUnits) * u
                            // Wide, ultra-smooth inverse-square warm light pool on the wall behind the sign & top crown
                            drawOval(
                                brush = Brush.radialGradient(
                                    0f to Color(0x1FFFE5BA),
                                    0.36f to Color(0x0FFFDDA8),
                                    0.72f to Color(0x05FFD494),
                                    1f to Color.Transparent,
                                    center = Offset(cx, rimY + 135f * u),
                                    radius = 270f * u,
                                ),
                                topLeft = Offset(cx - 250f * u, rimY - 20f * u),
                                size = androidx.compose.ui.geometry.Size(500f * u, 370f * u),
                                blendMode = BlendMode.Screen,
                            )
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Ceiling space above Neon Sign (250dp)
                        Spacer(modifier = Modifier.fillMaxWidth().height(250.dp))

                        // Neon CINEMAPP Sign (170dp) + Wooden Cabinet with atmospheric neon bloom
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                NeonSign()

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

                            // Realistic inverse-square crimson neon atmospheric bloom + subtle reflection on top wooden crown
                            Canvas(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .offset(y = (-30).dp)
                                    .requiredWidth(820.dp)
                                    .height(280.dp),
                            ) {
                                // Wide soft wall bloom around sign
                                drawOval(
                                    brush = Brush.radialGradient(
                                        0f to Color(0x3BE52E20),
                                        0.38f to Color(0x16C82015),
                                        0.78f to Color(0x05A0140C),
                                        1f to Color.Transparent,
                                        center = Offset(size.width / 2f, size.height * 0.42f),
                                        radius = size.width * 0.44f,
                                    ),
                                    blendMode = BlendMode.Screen,
                                )
                                // Crisp specular red grazing reflection strictly along the top lip of the wooden crown rail
                                drawOval(
                                    brush = Brush.radialGradient(
                                        0f to Color(0x44FF4436),
                                        0.45f to Color(0x14D42418),
                                        1f to Color.Transparent,
                                        center = Offset(size.width / 2f, size.height * 0.72f),
                                        radius = size.width * 0.36f,
                                    ),
                                    topLeft = Offset(size.width * 0.1f, size.height * 0.67f),
                                    size = androidx.compose.ui.geometry.Size(size.width * 0.8f, size.height * 0.12f),
                                    blendMode = BlendMode.Screen,
                                )
                            }
                        }

                        // Base & Feet (50dp)
                        CabinetBase(wood = state.woodTextures)

                        // Floor subtle warm ambient bounce (80dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(Color(0x16FFDCA8), Color.Transparent),
                                        center = Offset(with(LocalDensity.current) { 350.dp.toPx() }, 0f),
                                        radius = with(LocalDensity.current) { 360.dp.toPx() },
                                    )
                                ),
                        )
                    }

                    // D2 Minimalist Ceiling Pendant Cones + Long Volumetric Overhead Light Beams
                    // Placed as an overlay across the top 1050dp so warm ceiling light naturally crosses the wall, sign, and upper shelves!
                    HangingLamps()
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
            .height(270.dp),
    ) {
        val u = size.width / 700f

        // 1. Only a subtle, physically realistic optical halo right around the recessed warm emitter (NO visible rays/cones in the air!)
        for (lamp in LAMPS) {
            val cx = lamp.xUnits * u
            val rimY = (lamp.cordUnits + lamp.shadeHeightUnits) * u
            drawOval(
                brush = Brush.radialGradient(
                    0f to Color(0x38FFF1D4),
                    0.38f to Color(0x14FFE3B3),
                    0.75f to Color(0x04FFD99E),
                    1f to Color.Transparent,
                    center = Offset(cx, rimY + 6f * u),
                    radius = 74f * u,
                ),
                topLeft = Offset(cx - 74f * u, rimY - 40f * u),
                size = androidx.compose.ui.geometry.Size(148f * u, 98f * u),
                blendMode = BlendMode.Screen,
            )
        }

        // 2. Physical minimalist pendant fixtures (matte anodized aluminum cones + warm brass interior)
        for (lamp in LAMPS) {
            val cx = lamp.xUnits * u
            val cordBottom = lamp.cordUnits * u
            val sw = lamp.shadeWidthUnits * u
            val sh = lamp.shadeHeightUnits * u
            val rimY = cordBottom + sh

            // Ceiling canopy rose
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF141518), Color(0xFF2C2E34), Color(0xFF121316)),
                    startX = cx - 9f * u,
                    endX = cx + 9f * u,
                ),
                topLeft = Offset(cx - 9f * u, 0f),
                size = androidx.compose.ui.geometry.Size(18f * u, 4.5f * u),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5f * u, 1.5f * u),
            )

            // Braided matte fabric suspension cord with subtle cylindrical highlight
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF17181B), Color(0xFF34363D), Color(0xFF141518)),
                    startX = cx - 1.4f * u,
                    endX = cx + 1.4f * u,
                ),
                topLeft = Offset(cx - 1.4f * u, 4f * u),
                size = androidx.compose.ui.geometry.Size(2.8f * u, cordBottom - 4f * u),
            )

            // Machined brushed brass collar / socket neck
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0xFF6E532F), Color(0xFFC8A06A), Color(0xFF8C6B3E), Color(0xFF4E391E)),
                    startX = cx - 5.5f * u,
                    endX = cx + 5.5f * u,
                ),
                topLeft = Offset(cx - 5.5f * u, cordBottom - 6f * u),
                size = androidx.compose.ui.geometry.Size(11f * u, 9f * u),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * u, 2f * u),
            )

            // Minimalist tapered conical aluminum shade (3D cylindrical metallic gradient)
            val neckHalf = 6.5f * u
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
                    0f to Color(0xFF131417),
                    0.24f to Color(0xFF282A30),
                    0.38f to Color(0xFF393C44),
                    0.58f to Color(0xFF202227),
                    0.86f to Color(0xFF121316),
                    1f to Color(0xFF1D1F24),
                    startX = cx - rimHalf,
                    endX = cx + rimHalf,
                ),
            )

            // Warm brushed brass inner reflector ellipse visible at the bottom opening of the cone
            val ovalH = 10.5f * u
            drawOval(
                brush = Brush.radialGradient(
                    0f to Color(0xFFFFF8E8),
                    0.42f to Color(0xFFFFDFA6),
                    0.78f to Color(0xFFC28E46),
                    1f to Color(0xFF5E411D),
                    center = Offset(cx, rimY - 1f * u),
                    radius = rimHalf,
                ),
                topLeft = Offset(cx - rimHalf + 1.2f * u, rimY - ovalH * 0.5f),
                size = androidx.compose.ui.geometry.Size((rimHalf - 1.2f * u) * 2f, ovalH),
            )

            // Diffused warm opal LED emitter recessed inside the cone
            val bulbHalf = rimHalf * 0.44f
            val bulbH = 5.4f * u
            drawOval(
                brush = Brush.radialGradient(
                    0f to Color(0xFFFFFFFF),
                    0.55f to Color(0xFFFFF1D0),
                    1f to Color(0x00FFE0A3),
                    center = Offset(cx, rimY - 1.2f * u),
                    radius = bulbHalf,
                ),
                topLeft = Offset(cx - bulbHalf, rimY - bulbH * 0.6f),
                size = androidx.compose.ui.geometry.Size(bulbHalf * 2f, bulbH),
            )

            // Thin dark anodized outer rim bevel around the cone opening
            drawOval(
                color = Color(0xFF18191D),
                topLeft = Offset(cx - rimHalf, rimY - ovalH * 0.5f),
                size = androidx.compose.ui.geometry.Size(rimHalf * 2f, ovalH),
                style = Stroke(width = 1.3f * u),
            )
        }
    }
}

@Composable
private fun NeonSign() {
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
        // Discrete matte black physical mounting frame rails behind glass neon letters
        Canvas(modifier = Modifier.fillMaxSize()) {
            val u = size.width / 700f
            val left = 72f * u
            val right = size.width - 72f * u
            for (ry in listOf(size.height * 0.36f, size.height * 0.66f)) {
                // Soft drop shadow of metal support bar on the dark wall
                drawRoundRect(
                    color = Color(0x99000000),
                    topLeft = Offset(left, ry + 3f * u),
                    size = androidx.compose.ui.geometry.Size(right - left, 4.5f * u),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * u, 2f * u),
                )
                // Matte gunmetal mounting bar
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF26272B), Color(0xFF131417)),
                        startY = ry,
                        endY = ry + 3.8f * u,
                    ),
                    topLeft = Offset(left, ry),
                    size = androidx.compose.ui.geometry.Size(right - left, 3.8f * u),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * u, 2f * u),
                )
            }
        }

        // Layer 1: Wide soft crimson atmospheric halo around glass tubes
        Text(
            text = "CINEMAPP",
            fontFamily = ChonburiFont,
            fontSize = fontSizeSp,
            letterSpacing = (-1.5).sp,
            color = Color(0x38E5281B),
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                drawStyle = Stroke(width = with(density) { 6.5.dp.toPx() }.coerceAtLeast(3f)),
                shadow = Shadow(
                    color = Color(0xCCE5281B),
                    blurRadius = with(density) { 32.dp.toPx() }.coerceAtLeast(8f),
                ),
            ),
        )

        // Layer 2: Physical glass tube body (saturated crimson-red neon gas)
        Text(
            text = "CINEMAPP",
            fontFamily = ChonburiFont,
            fontSize = fontSizeSp,
            letterSpacing = (-1.5).sp,
            color = Color(0xFFFF4638),
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                drawStyle = Stroke(width = with(density) { 2.8.dp.toPx() }.coerceAtLeast(1.8f)),
                shadow = Shadow(
                    color = Color(0xFFFF3122),
                    blurRadius = with(density) { 12.dp.toPx() }.coerceAtLeast(4f),
                ),
            ),
        )

        // Layer 3: Subtle translucent dark glass interior tint (unlit depth inside letterforms)
        Text(
            text = "CINEMAPP",
            fontFamily = ChonburiFont,
            fontSize = fontSizeSp,
            letterSpacing = (-1.5).sp,
            color = Color(0x33660A05),
            maxLines = 1,
            softWrap = false,
        )

        // Layer 4: Crisp incandescent warm-white plasma core inside the glass tube
        Text(
            text = "CINEMAPP",
            fontFamily = ChonburiFont,
            fontSize = fontSizeSp,
            letterSpacing = (-1.5).sp,
            color = Color(0xFFFFE3DC),
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                drawStyle = Stroke(width = with(density) { 1.05.dp.toPx() }.coerceAtLeast(0.8f)),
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
            // Natural ceiling light attenuation down the cabinet interior
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color(0x1CFFE2B8),
                    0.30f to Color(0x08FFE2B8),
                    1f to Color(0x4D000000),
                ),
            )
        }

        // Rows Column (with top padding for rail and horizontal padding for posts)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 28.dp, start = 26.dp, end = 26.dp),
        ) {
            rows.forEachIndexed { rowIdx, shelfRow ->
                // Ceiling light reaches upper shelves more strongly and attenuates naturally on lower shelves
                val rowLightFactor = (1f - rowIdx * 0.24f).coerceIn(0.28f, 1f)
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

                    // Tapes row sitting on the shelf plank (bottom = 27dp)
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 8.dp, bottom = 27.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        for (film in shelfRow.films) {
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
                                    rowLightFactor = rowLightFactor,
                                    showFiveStar = showFiveStar,
                                    spineVersion = spineVersion,
                                    viewModel = viewModel,
                                    onClick = { onTapeTap(film) },
                                )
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

        // Shelf Planks + Labels drawn over the posts
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 28.dp),
        ) {
            rows.forEachIndexed { rowIdx, shelfRow ->
                val rowLightFactor = (1f - rowIdx * 0.24f).coerceIn(0.28f, 1f)
                val topSpecularAlpha = (0.34f * rowLightFactor).coerceIn(0.08f, 0.34f)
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
                        // Aged solid wood 3D plank bevel + subtle localized ceiling-lamp reflections + mortise join shadows at side posts
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val u = size.width / 700f
                            // Crisp worn top lip catching overhead ceiling light + dark underside bevel
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color(0xFFFFE2B5).copy(alpha = topSpecularAlpha),
                                    0.12f to Color(0x22FFD79E),
                                    0.26f to Color.Transparent,
                                    0.72f to Color(0x3D000000),
                                    0.90f to Color(0x78000000),
                                    1f to Color(0xB8000000),
                                ),
                            )
                            // Subtle warm surface pools along the top edge directly beneath the 3 ceiling lamps (surface reflection, not air rays!)
                            for (lamp in LAMPS) {
                                val lx = lamp.xUnits * u
                                drawRect(
                                    brush = Brush.radialGradient(
                                        0f to Color(0xFFFFE8C2).copy(alpha = (0.20f * rowLightFactor).coerceIn(0.04f, 0.20f)),
                                        0.55f to Color(0xFFFFDCA6).copy(alpha = (0.07f * rowLightFactor).coerceIn(0.01f, 0.07f)),
                                        1f to Color.Transparent,
                                        center = Offset(lx, 1.5f * u),
                                        radius = 125f * u,
                                    ),
                                    blendMode = BlendMode.Screen,
                                )
                            }
                            // Physical woodworking joinery seams & aged corner shadows where plank meets the 26u left/right vertical posts
                            val postW = 26f * u
                            val seamW = (1.3f * u).coerceAtLeast(1f)
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0f to Color(0x78000000),
                                    0.75f to Color(0x38000000),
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
                                    0.25f to Color(0x38000000),
                                    1f to Color(0x78000000),
                                    startX = size.width - postW - 14f * u,
                                    endX = size.width,
                                ),
                                topLeft = Offset(size.width - postW - 14f * u, 0f),
                                size = androidx.compose.ui.geometry.Size(postW + 14f * u, size.height),
                            )
                            // Thin dark joinery seam lines at x = 26u and x = 674u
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

        // Top Wooden Crown Rail (.rail) catching both ceiling warm light and crimson neon rim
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
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color(0x54FFDFB8),
                        0.13f to Color(0x1EFF4A3A),
                        0.32f to Color.Transparent,
                        0.74f to Color(0x42000000),
                        1f to Color(0xAD000000),
                    ),
                )
                // Warm overhead lamp reflections on the top crown wood surface
                for (lamp in LAMPS) {
                    val lx = lamp.xUnits * u
                    drawRect(
                        brush = Brush.radialGradient(
                            0f to Color(0x38FFE8C2),
                            0.55f to Color(0x12FFDCA6),
                            1f to Color.Transparent,
                            center = Offset(lx, 2f * u),
                            radius = 135f * u,
                        ),
                        blendMode = BlendMode.Screen,
                    )
                }
                // Aged recessed trim groove along middle of top crown moulding
                val grooveY = size.height * 0.54f
                drawRect(
                    color = Color(0x66070301),
                    topLeft = Offset(8f * u, grooveY),
                    size = androidx.compose.ui.geometry.Size(size.width - 16f * u, (1.4f * u).coerceAtLeast(1f)),
                )
                drawRect(
                    color = Color(0x24FFE0B5),
                    topLeft = Offset(8f * u, grooveY + (1.4f * u).coerceAtLeast(1f)),
                    size = androidx.compose.ui.geometry.Size(size.width - 16f * u, (0.9f * u).coerceAtLeast(0.7f)),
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
    val wtImg = remember(wood) { wood?.wt?.takeIf { !it.isRecycled }?.asImageBitmap() }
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
            if (wtImg != null) {
                Image(bitmap = wtImg, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize().background(Color(0xFF4A2F1C)))
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0x4DFFD7A0),
                            0.20f to Color.Transparent,
                            0.70f to Color.Transparent,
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
    rowLightFactor: Float,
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

    Box(
        modifier = Modifier
            .padding(start = leftMarginUnits.dp, end = rightMarginUnits.dp)
            .width(spineWidthUnits.dp)
            .height(300.dp)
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
            .shadow(6.dp, RoundedCornerShape(1.5.dp))
            .background(Color(0xFF241D17))
            .testTag("vhs_tape_${film.id}")
            .clickable(onClick = onClick),
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = film.title,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Immediate placeholder with title while spine renders
            Box(
                modifier = Modifier
                    .fillMaxSize()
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
        // Physical ceiling-light interaction on the VHS spine:
        // Top ~8% tucked under the shadow of the shelf overhang above, upper-front face catching angled ceiling lamp light,
        // and subtle contact occlusion where the cassette meets the wooden shelf below.
        val grazeAlpha = (0.14f * rowLightFactor).coerceIn(0.03f, 0.14f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x47000000),
                        0.09f to Color(0x12000000),
                        0.22f to Color(0xFFFFE6C2).copy(alpha = grazeAlpha),
                        0.56f to Color.Transparent,
                        0.92f to Color(0x1A000000),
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
