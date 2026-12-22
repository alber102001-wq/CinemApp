package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.TmdbClient
import com.example.model.TmdbDetailsResult
import com.example.model.TmdbSearchResult
import com.example.ui.CinemAppViewModel
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.CinemaAccent
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaGlassBorder
import com.example.ui.theme.CinemaPanelBg
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaText
import com.example.ui.theme.CinemaTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale

@Composable
fun AddFilmOverlay(
    initialTab: String,
    viewModel: CinemAppViewModel,
) {
    BackHandler { viewModel.closeOverlay() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current

    var type by remember { mutableStateOf(initialTab) }
    var title by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var rating by remember { mutableFloatStateOf(0f) }
    var pending by remember { mutableStateOf(false) }
    // Feature #2: Default to today's date when adding a new tape!
    var watched by remember { mutableStateOf<String?>(CinemAppViewModel.todayIsoDate()) }
    var review by remember { mutableStateOf("") }
    var manualPosterDataUrl by remember { mutableStateOf<String?>(null) }
    var selectedDetails by remember { mutableStateOf<TmdbDetailsResult?>(null) }
    var skipNextSearch by remember { mutableStateOf(false) }

    var searchMessage by remember { mutableStateOf<String?>(null) }
    var searchResults by remember { mutableStateOf<List<TmdbSearchResult>>(emptyList()) }
    var fetchDetailsJob by remember { mutableStateOf<Job?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val dataUrl = withContext(Dispatchers.IO) {
                    runCatching {
                        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
                        if (mime.isNotBlank() && mime !in setOf("image/jpeg", "image/jpg", "image/png", "image/webp")) {
                            return@runCatching null
                        }
                        val maxInputBytes = 10L * 1024L * 1024L
                        val fileSize = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
                        if (fileSize > maxInputBytes) return@runCatching null

                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

                        var sample = 1
                        while (bounds.outWidth / sample > 680 || bounds.outHeight / sample > 1020) {
                            sample *= 2
                        }
                        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val bmp = BitmapFactory.decodeStream(stream, null, decodeOpts) ?: return@use null
                            val w = 170
                            val h = (w.toFloat() * bmp.height / bmp.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
                            val scaled = Bitmap.createScaledBitmap(bmp, w, h, true)
                            if (scaled !== bmp) bmp.recycle()
                            val baos = ByteArrayOutputStream()
                            scaled.compress(Bitmap.CompressFormat.JPEG, 72, baos)
                            scaled.recycle()
                            val encoded = "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                            if (encoded.length <= 200_000) encoded else null
                        }
                    }.getOrNull()
                }
                if (dataUrl != null) {
                    manualPosterDataUrl = dataUrl
                } else {
                    android.widget.Toast.makeText(
                        context,
                        "Imagen no válida o demasiado grande (máx. 10 MB, JPG/PNG/WEBP).",
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    // Debounced TMDB search
    LaunchedEffect(title) {
        if (skipNextSearch) {
            skipNextSearch = false
            return@LaunchedEffect
        }
        val q = title.trim()
        if (q.length < 2) {
            searchResults = emptyList()
            searchMessage = null
            return@LaunchedEffect
        }
        delay(400)
        val key = viewModel.storage.tmdbKey
        if (key.isBlank()) {
            searchResults = emptyList()
            searchMessage = if (BuildConfig.DEBUG) {
                "Falta configurar TMDB_API_KEY en el panel Secrets para buscar."
            } else {
                "El buscador de TMDB no está disponible en este momento."
            }
            return@LaunchedEffect
        }
        searchMessage = "Buscando…"
        when (val res = viewModel.tmdb.searchMulti(key, q)) {
            is TmdbClient.SearchOutcome.InvalidKey -> {
                searchResults = emptyList()
                searchMessage = "La clave TMDB_API_KEY configurada no es válida."
            }
            is TmdbClient.SearchOutcome.Error -> {
                searchResults = emptyList()
                searchMessage = res.message
            }
            is TmdbClient.SearchOutcome.Results -> {
                if (res.items.isEmpty()) {
                    searchResults = emptyList()
                    searchMessage = "Sin resultados"
                } else {
                    searchMessage = null
                    searchResults = res.items
                }
            }
        }
    }

    // Feature #3: Live duplicate check on current title
    val duplicateMatch = remember(title, type, selectedDetails) {
        if (title.trim().length >= 2) {
            viewModel.findDuplicate(selectedDetails?.tmdbId, title, type)
        } else null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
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
                .padding(horizontal = 14.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(36.dp))

            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(CinemaPanelBg)
                    .border(0.6.dp, CinemaGlassBorder, RoundedCornerShape(28.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.3f)),
                )
                Spacer(Modifier.height(12.dp))

                Text(s.newTapeTitle, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = CinemaText)
                Spacer(Modifier.height(10.dp))

                // Película / Serie selector (.seg2)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(3.dp),
                ) {
                    listOf("movie" to s.movieOption, "tv" to s.tvOption).forEach { (k, label) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (type == k) Color.White.copy(alpha = 0.2f) else Color.Transparent)
                                .clickable { type = k }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CinemaText)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Title search input
                GlassGroup {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                    ) {
                        if (title.isEmpty()) {
                            Text(
                                s.titleSearchPlaceholder,
                                color = CinemaTextSecondary.copy(alpha = 0.4f),
                                fontSize = 16.sp,
                            )
                        }
                        BasicTextField(
                            value = title,
                            onValueChange = {
                                title = it
                                selectedDetails = null
                            },
                            singleLine = true,
                            textStyle = TextStyle(color = CinemaText, fontSize = 16.sp),
                            cursorBrush = SolidColor(CinemaAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_title_input"),
                        )
                    }
                }

                // Feature #3: Inline duplicate warning ("Ya la tienes")
                if (duplicateMatch != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CinemaAmber.copy(alpha = 0.16f))
                            .border(0.6.dp, CinemaAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Ya la tienes en tu colección" +
                                if (duplicateMatch.isPending) " (Pendiente)" else if (duplicateMatch.rating > 0f) " (★ ${String.format(Locale.US, "%.1f", duplicateMatch.rating)})" else "",
                            color = CinemaAmber,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                // TMDB Search Results
                if (searchMessage != null || searchResults.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    GlassGroup(modifier = Modifier.padding(vertical = 2.dp)) {
                        if (searchMessage != null) {
                            Text(
                                text = searchMessage!!,
                                fontSize = 13.sp,
                                color = CinemaTextSecondary,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                        searchResults.forEachIndexed { idx, item ->
                            if (idx > 0) GlassDivider()
                            val isDup = remember(item.id, item.mediaType, item.title) {
                                viewModel.findDuplicate(item.id, item.title, item.mediaType) != null
                            }
                            TmdbResultRow(
                                item = item,
                                isDuplicate = isDup,
                                viewModel = viewModel,
                                onClick = {
                                    if (item.title != title) {
                                        skipNextSearch = true
                                    }
                                    title = item.title
                                    type = item.mediaType
                                    year = item.year.orEmpty()
                                    searchResults = emptyList()
                                    searchMessage = "Cargando datos y póster…"
                                    fetchDetailsJob?.cancel()
                                    fetchDetailsJob = scope.launch {
                                        val key = viewModel.storage.tmdbKey
                                        val details = viewModel.tmdb.fetchDetails(key, item.mediaType, item.id)
                                        if (details != null) {
                                            selectedDetails = details
                                            year = details.year ?: year
                                            // Pre-cache poster in background
                                            details.posterPath?.let { pp ->
                                                viewModel.tmdb.loadPosterBitmap(
                                                    com.example.model.Film(id = "tmp", posterPath = pp),
                                                    "w342",
                                                )
                                            }
                                            searchMessage = "Listo: póster" +
                                                (if (details.logoPath != null) ", logo oficial" else "") +
                                                (if (details.director != null) " y reparto" else "") +
                                                " cargados ✓"
                                        } else {
                                            searchMessage = "No se pudieron cargar todos los datos (puedes añadirla igualmente)."
                                        }
                                    }
                                },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Year input
                GlassGroup {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                    ) {
                        if (year.isEmpty()) {
                            Text(
                                "Año (opcional)",
                                color = CinemaTextSecondary.copy(alpha = 0.4f),
                                fontSize = 16.sp,
                            )
                        }
                        BasicTextField(
                            value = year,
                            onValueChange = { if (it.length <= 4) year = it.filter { ch -> ch.isDigit() } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = TextStyle(color = CinemaText, fontSize = 16.sp),
                            cursorBrush = SolidColor(CinemaAccent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Manual poster + Pending toggle + Rating
                GlassGroup {
                    GlassListRow(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    ) {
                        Text("Póster manual", fontSize = 16.sp, color = CinemaText)
                        Text(
                            text = if (manualPosterDataUrl != null) "Seleccionado ✓" else "Elegir imagen",
                            fontSize = 14.sp,
                            color = CinemaAccent,
                        )
                    }
                    GlassDivider()
                    // Feature #6: Pendientes toggle ("RESERVADA", sin nota)
                    GlassListRow {
                        Column(Modifier.weight(1f)) {
                            Text("Pendiente por ver", fontSize = 16.sp, color = CinemaText)
                            Text("Pegatina RESERVADA, sin nota", fontSize = 12.sp, color = CinemaTextSecondary)
                        }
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
                    GlassDivider()
                    GlassListRow {
                        Text("Valoración", fontSize = 16.sp, color = CinemaText)
                        Text(
                            text = if (pending) "Pendiente" else String.format(Locale.US, "%.1f", rating),
                            fontSize = 16.sp,
                            color = CinemaTextSecondary,
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Date (default today!) & Review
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

                Spacer(Modifier.height(14.dp))

                CinemaPillButton(
                    text = s.addButton,
                    primary = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_add_button"),
                    onClick = {
                        val t = title.trim()
                        if (t.isNotEmpty()) {
                            viewModel.addFilm(
                                type = type,
                                title = t,
                                year = year.trim().ifBlank { null },
                                rating = rating,
                                review = review.trim(),
                                watched = watched,
                                pending = pending,
                                posterDataUrl = manualPosterDataUrl,
                                tmdbDetails = selectedDetails,
                            )
                        }
                    },
                )

                Spacer(Modifier.height(24.dp))
            }
        }

        GlassCircleButton(
            onClick = { viewModel.closeOverlay() },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 10.dp, end = 14.dp),
            size = 40.dp,
        ) {
            Text("✕", fontSize = 16.sp, color = CinemaText)
        }
    }
}

@Composable
private fun TmdbResultRow(
    item: TmdbSearchResult,
    isDuplicate: Boolean,
    viewModel: CinemAppViewModel,
    onClick: () -> Unit,
) {
    val thumb by produceState<Bitmap?>(null, item.posterPath) {
        value = viewModel.tmdb.loadThumbnailUrl(item.posterPath)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb!!.asImageBitmap(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp, 50.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${item.title} (${item.year ?: "s/f"})",
                fontSize = 15.sp,
                color = CinemaText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (item.mediaType == "tv") "Serie" else "Película",
                fontSize = 12.sp,
                color = CinemaTextSecondary,
            )
        }
        if (isDuplicate) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(CinemaRed.copy(alpha = 0.22f))
                    .border(0.6.dp, CinemaRed.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "Ya la tienes",
                    color = Color(0xFFFF8A80),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
