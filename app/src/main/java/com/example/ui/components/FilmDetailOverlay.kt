package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.model.Film
import com.example.model.VhsCatalog
import com.example.ui.CinemAppViewModel
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.CinemaAccent
import com.example.ui.theme.CinemaGlassBorder
import com.example.ui.theme.CinemaPanelBg
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaText
import com.example.ui.theme.CinemaTextSecondary
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun FilmDetailOverlay(
    film: Film,
    viewModel: CinemAppViewModel,
    isReadOnlyVisit: Boolean = false,
    ownMatch: Film? = null,
    onRequestClose: () -> Unit = { viewModel.closeOverlay() },
) {
    BackHandler { onRequestClose() }

    var rating by remember(film.id) { mutableFloatStateOf(film.rating) }
    var pending by remember(film.id) { mutableStateOf(film.isPending) }
    var watched by remember(film.id) { mutableStateOf(film.watched) }
    var review by remember(film.id) { mutableStateOf(film.review) }
    var customOpen by remember(film.id) { mutableStateOf(false) }
    var tmdbMsg by remember(film.id) { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val spineVersion by viewModel.spineVersion.collectAsState()
    val artKey = remember(film, spineVersion) {
        "${viewModel.storage.spineKey(film)}:$spineVersion"
    }

    val spineBmp by produceState<Bitmap?>(
        initialValue = viewModel.getCachedSpineSync(film),
        key1 = artKey,
    ) {
        value = runCatching { viewModel.loadSpineBitmap(film) }.getOrNull()
    }
    val frontBmp by produceState<Bitmap?>(null, artKey) {
        value = runCatching { viewModel.artEngine.getOrGenerateFront(film) }.getOrNull()
    }
    val computedArch by produceState<String?>(null, film.id, film.arch, film.genres, film.year) {
        value = runCatching { viewModel.artEngine.styleOf(film, loadImages = false).ak }.getOrNull()
    }

    // 3D rotation animation from +85deg (spine facing viewer) to +18deg (front + left spine 3D box)
    val rotY = remember(film.id) { Animatable(85f) }
    val panelAlpha = remember(film.id) { Animatable(0.2f) }
    LaunchedEffect(film.id) {
        launch {
            rotY.animateTo(18f, tween(750, easing = FastOutSlowInEasing))
        }
        launch {
            panelAlpha.animateTo(1f, tween(350))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(14.dp))

            // 3D VHS Box Stage
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                val scale = min(1f, min(maxWidth.value / 240f, 300f / 300f))
                val fwDp = (164f * scale).dp
                val fhDp = (300f * scale).dp
                val dwDp = (VhsCatalog.spineWidth(film) * scale).dp

                val density = LocalDensity.current
                val angleDeg = rotY.value
                val fwPx = with(density) { fwDp.toPx() }
                val dwPx = with(density) { dwDp.toPx() }
                val camDist = 14f * density.density

                val safeSpine = spineBmp?.takeIf { !it.isRecycled }
                val safeSpineImageBitmap = remember(safeSpine) { safeSpine?.asImageBitmap() }
                val safeFront = frontBmp?.takeIf { !it.isRecycled }
                val safeFrontImageBitmap = remember(safeFront) { safeFront?.asImageBitmap() }

                Box(
                    modifier = Modifier
                        .size(fwDp + dwDp, fhDp),
                    contentAlignment = Alignment.Center,
                ) {
                    // Left spine face
                    if (angleDeg in 0f..90f) {
                        Box(
                            modifier = Modifier
                                .size(dwDp, fhDp)
                                .graphicsLayer {
                                    cameraDistance = camDist
                                    val rad = Math.toRadians(angleDeg.toDouble())
                                    translationX = (-fwPx / 2f * cos(rad)).toFloat()
                                    rotationY = angleDeg - 90f
                                },
                        ) {
                            if (safeSpineImageBitmap != null) {
                                Image(
                                    bitmap = safeSpineImageBitmap,
                                    contentDescription = "Lomo de ${film.title}",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color(0xFF2A221B)),
                                )
                            }
                        }
                    }

                    // Front cover face
                    if (angleDeg < 89f) {
                        Box(
                            modifier = Modifier
                                .size(fwDp, fhDp)
                                .graphicsLayer {
                                    cameraDistance = camDist
                                    val rad = Math.toRadians(angleDeg.toDouble())
                                    translationX = (dwPx / 2f * sin(rad)).toFloat()
                                    rotationY = angleDeg
                                },
                        ) {
                            if (safeFrontImageBitmap != null) {
                                Image(
                                    bitmap = safeFrontImageBitmap,
                                    contentDescription = "Carátula de ${film.title}",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color(0xFF1A1512))
                                        .padding(12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = film.title.uppercase(),
                                        color = Color(0xFFF1E2BD),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Details Glass Panel
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .graphicsLayer { alpha = panelAlpha.value }
                    .clip(RoundedCornerShape(28.dp))
                    .background(CinemaPanelBg)
                    .border(0.6.dp, CinemaGlassBorder, RoundedCornerShape(28.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                // Grabber
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.3f)),
                )
                Spacer(Modifier.height(12.dp))

                Text(
                    text = film.title,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = CinemaText,
                )

                val subParts = buildList {
                    add(if (film.type == "tv") "Serie" else "Película")
                    if (!film.year.isNullOrBlank()) add(film.year)
                    if (!film.director.isNullOrBlank()) add(film.director)
                    if (pending) {
                        add("Pendiente (RESERVADA)")
                    } else if (!watched.isNullOrBlank()) {
                        add("Visto ${formatShortSpanishDate(watched!!)}")
                    }
                }
                Text(
                    text = subParts.joinToString(" · "),
                    fontSize = 14.sp,
                    color = CinemaTextSecondary,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                )

                if (isReadOnlyVisit) {
                    // Read-only Visit Mode: Rating + Review + Comparison + Add to Pending
                    if (ownMatch != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(CinemaAccent.copy(alpha = 0.16f))
                                .border(0.6.dp, CinemaAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            val matchText = when {
                                ownMatch.isPending -> "Ya la tienes en tus Pendientes"
                                ownMatch.rating > 0f -> "Tú también la viste · Tu nota: ★ ${String.format(Locale.US, "%.1f", ownMatch.rating)}"
                                else -> "Ya la tienes en tu videoteca"
                            }
                            Text(
                                text = matchText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CinemaText,
                            )
                        }
                    }

                    GlassGroup {
                        GlassListRow {
                            Text(s.ratingLabel, fontSize = 16.sp, color = CinemaText)
                            Text(
                                text = if (film.isPending) s.pendingLabel else String.format(Locale.US, "★ %.1f / 5", film.rating),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (film.isPending) CinemaTextSecondary else com.example.ui.theme.CinemaGold,
                            )
                        }
                        if (film.review.isNotBlank()) {
                            GlassDivider()
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                Text(s.reviewSectionTitle, fontSize = 12.sp, color = CinemaTextSecondary)
                                Spacer(Modifier.height(4.dp))
                                Text(film.review, fontSize = 15.sp, color = CinemaText, lineHeight = 21.sp)
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    if (ownMatch == null) {
                        CinemaPillButton(
                            text = s.addToPendingButton,
                            primary = true,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { viewModel.addFriendFilmToPending(film) },
                        )
                    }
                } else {
                // Rating & Pending card
                GlassGroup {
                    GlassListRow {
                        Text("Pendiente por ver", fontSize = 16.sp, color = CinemaText)
                        CinemaSwitch(
                            checked = pending,
                            onCheckedChange = { isPend ->
                                pending = isPend
                                if (isPend) {
                                    rating = 0f
                                    watched = null
                                } else if (watched.isNullOrBlank()) {
                                    watched = CinemAppViewModel.todayIsoDate()
                                }
                            },
                        )
                    }
                    GlassDivider()
                    GlassListRow {
                        Text(
                            text = "Valoración",
                            fontSize = 16.sp,
                            color = if (pending) CinemaTextSecondary.copy(alpha = 0.45f) else CinemaText,
                        )
                        Text(
                            text = if (pending) "Sin nota" else String.format(Locale.US, "%.1f", rating),
                            fontSize = 16.sp,
                            color = CinemaTextSecondary,
                        )
                    }
                    GlassDivider()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        InteractiveStarInput(
                            rating = if (pending) 0f else rating,
                            onRatingChange = { n ->
                                pending = false
                                rating = n
                                if (watched.isNullOrBlank()) watched = CinemAppViewModel.todayIsoDate()
                            },
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Date & Review card
                GlassGroup {
                    DatePickerRow(
                        label = "Fecha de visionado",
                        isoDate = watched,
                        enabled = !pending,
                        onDateChange = { d ->
                            watched = d
                            if (!d.isNullOrBlank()) pending = false
                        },
                    )
                    GlassDivider()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .padding(14.dp),
                    ) {
                        if (review.isEmpty()) {
                            Text("Reseña (opcional)", color = CinemaTextSecondary.copy(alpha = 0.4f), fontSize = 16.sp)
                        }
                        BasicTextField(
                            value = review,
                            onValueChange = { review = it },
                            textStyle = TextStyle(color = CinemaText, fontSize = 16.sp),
                            cursorBrush = SolidColor(CinemaAccent),
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Action Row: Guardar, ‹, ›, Borrar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CinemaPillButton(
                        text = s.saveButton,
                        primary = true,
                        modifier = Modifier.testTag("save_film_button"),
                        onClick = {
                            viewModel.updateFilm(
                                film.copy(
                                    rating = if (pending) 0f else rating,
                                    review = review.trim(),
                                    watched = if (pending) null else watched,
                                    pending = pending,
                                )
                            )
                            viewModel.closeOverlay()
                        },
                    )
                    CinemaPillButton(text = "‹", onClick = { viewModel.moveFilm(film.id, -1) })
                    CinemaPillButton(text = "›", onClick = { viewModel.moveFilm(film.id, 1) })
                    Spacer(Modifier.weight(1f))
                    CinemaPillButton(
                        text = s.deleteButton,
                        danger = true,
                        onClick = { confirmDelete = true },
                    )
                }

                Spacer(Modifier.height(10.dp))

                CinemaPillButton(
                    text = s.shareImageButton,
                    modifier = Modifier.fillMaxWidth().testTag("share_review_button"),
                    onClick = {
                        viewModel.openReviewShare(
                            film.copy(
                                rating = if (pending) 0f else rating,
                                review = review.trim(),
                                watched = if (pending) null else watched,
                                pending = pending,
                            )
                        )
                    },
                )

                Spacer(Modifier.height(10.dp))

                // Expandable Spine Customization
                GlassGroup {
                    GlassListRow(onClick = { customOpen = !customOpen }) {
                        Text("Personalizar el lomo", fontSize = 16.sp, color = CinemaText)
                        Text(if (customOpen) "⌄" else "›", fontSize = 18.sp, color = CinemaTextSecondary)
                    }

                    AnimatedVisibility(visible = customOpen) {
                        Column {
                            GlassDivider()
                            val akLabel = computedArch?.let { VhsCatalog.ARCH[it]?.label } ?: "Auto"
                            DropdownSelectorRow(
                                label = "Estilo",
                                selectedLabel = film.arch?.let { VhsCatalog.ARCH[it]?.label } ?: "Automático ($akLabel)",
                                options = listOf("" to "Automático ($akLabel)") +
                                    VhsCatalog.ARCH.entries.map { it.key to it.value.label },
                                onSelect = { key ->
                                    viewModel.updateFilm(film.copy(arch = key.ifBlank { null }, font = null), regenerateArt = true)
                                },
                            )
                            GlassDivider()
                            DropdownSelectorRow(
                                label = "Tipografía",
                                selectedLabel = film.font?.takeIf { it in VhsCatalog.FONTS.indices }?.let { VhsCatalog.FONTS[it].name } ?: "Automática",
                                options = listOf(-1 to "Automática") + VhsCatalog.FONTS.mapIndexed { idx, fs -> idx to fs.name },
                                onSelect = { idx ->
                                    viewModel.updateFilm(film.copy(font = if (idx < 0) null else idx), regenerateArt = true)
                                },
                            )
                            GlassDivider()
                            DropdownSelectorRow(
                                label = "Aspecto",
                                selectedLabel = film.scheme?.takeIf { it in VhsCatalog.SCHEMES.indices }?.let { VhsCatalog.SCHEMES[it] } ?: "Automático",
                                options = listOf(-1 to "Automático") + VhsCatalog.SCHEMES.mapIndexed { idx, s -> idx to s },
                                onSelect = { idx ->
                                    viewModel.updateFilm(film.copy(scheme = if (idx < 0) null else idx), regenerateArt = true)
                                },
                            )
                            GlassDivider()
                            DropdownSelectorRow(
                                label = "Recorte del póster",
                                selectedLabel = when (film.detail) {
                                    true -> "Sí"
                                    false -> "No"
                                    null -> "Automático"
                                },
                                options = listOf("a" to "Automático", "y" to "Sí", "n" to "No"),
                                onSelect = { v ->
                                    val det = when (v) {
                                        "y" -> true
                                        "n" -> false
                                        else -> null
                                    }
                                    viewModel.updateFilm(film.copy(detail = det), regenerateArt = true)
                                },
                            )
                            GlassDivider()
                            var fxVal by remember(film.id, film.fx) { mutableFloatStateOf((film.fx ?: 0.5f) * 100f) }
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                Text("Zona horizontal", fontSize = 13.sp, color = CinemaTextSecondary)
                                Slider(
                                    value = fxVal,
                                    onValueChange = { fxVal = it },
                                    onValueChangeFinished = {
                                        viewModel.updateFilm(film.copy(fx = fxVal / 100f), regenerateArt = true)
                                    },
                                    valueRange = 0f..100f,
                                    colors = SliderDefaults.colors(thumbColor = CinemaAccent, activeTrackColor = CinemaAccent),
                                )
                            }
                            GlassDivider()
                            var fyVal by remember(film.id, film.fy) { mutableFloatStateOf((film.fy ?: 0.35f) * 100f) }
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                Text("Zona vertical", fontSize = 13.sp, color = CinemaTextSecondary)
                                Slider(
                                    value = fyVal,
                                    onValueChange = { fyVal = it },
                                    onValueChangeFinished = {
                                        viewModel.updateFilm(film.copy(fy = fyVal / 100f), regenerateArt = true)
                                    },
                                    valueRange = 0f..100f,
                                    colors = SliderDefaults.colors(thumbColor = CinemaAccent, activeTrackColor = CinemaAccent),
                                )
                            }
                            GlassDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CinemaPillButton(
                                    text = "Rehacer desgaste",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        viewModel.updateFilm(film.copy(seed = (film.seed ?: 0) + 1), regenerateArt = true)
                                    },
                                )
                                CinemaPillButton(
                                    text = "Datos de TMDB",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if (viewModel.storage.tmdbKey.isBlank()) {
                                            tmdbMsg = if (BuildConfig.DEBUG) {
                                                "Falta configurar TMDB_API_KEY en el panel Secrets."
                                            } else {
                                                "El buscador de TMDB no está disponible en este momento."
                                            }
                                        } else {
                                            tmdbMsg = "Buscando…"
                                            scope.launch {
                                                val ok = viewModel.enrichFilmNow(film.id)
                                                tmdbMsg = if (ok) {
                                                    "Datos actualizados y caché limpiada ✓"
                                                } else {
                                                    "No encontrada o sin conexión con TMDB."
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                            if (!tmdbMsg.isNullOrBlank()) {
                                Text(
                                    text = tmdbMsg!!,
                                    fontSize = 13.sp,
                                    color = CinemaTextSecondary,
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                                )
                            }
                        }
                    }
                }
                } // end !isReadOnlyVisit

                Spacer(Modifier.height(32.dp))
            }
        }

        // Top-right Close Button (✕)
        GlassCircleButton(
            onClick = { onRequestClose() },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 10.dp, end = 14.dp),
            size = 40.dp,
        ) {
            Text("✕", fontSize = 16.sp, color = CinemaText)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Color(0xFF1F1F24),
            title = { Text("Borrar cinta", color = CinemaText) },
            text = { Text("¿Borrar «${film.title}»?", color = CinemaTextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        viewModel.deleteFilm(film.id)
                    },
                ) {
                    Text("Borrar", color = CinemaRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancelar", color = CinemaAccent)
                }
            },
        )
    }
}

@Composable
private fun <T> DropdownSelectorRow(
    label: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        GlassListRow(onClick = { expanded = true }) {
            Text(label, fontSize = 16.sp, color = CinemaText)
            Text(
                text = selectedLabel,
                fontSize = 15.sp,
                color = CinemaAccent,
                maxLines = 1,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .background(Color(0xFF28282E))
                .height(280.dp),
        ) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text, color = CinemaText, fontSize = 14.sp) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}

private fun formatShortSpanishDate(iso: String): String {
    return runCatching {
        val p = iso.split("-")
        val cal = Calendar.getInstance().apply { set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt()) }
        SimpleDateFormat("d MMM yyyy", Locale("es", "ES")).format(cal.time)
    }.getOrDefault(iso)
}
