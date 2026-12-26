package com.example.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Film
import com.example.ui.CinemAppUiState
import com.example.ui.CinemAppViewModel
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.CinemaAccent
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaGlassBorder
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaPanelBg
import com.example.ui.theme.CinemaText
import com.example.ui.theme.CinemaTextSecondary
import java.util.Locale

private val MONTH_NAMES = listOf("E", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

@Composable
fun YearStatsSheet(
    selectedYear: String,
    state: CinemAppUiState,
    viewModel: CinemAppViewModel,
    onRequestClose: () -> Unit = { viewModel.closeOverlay() },
) {
    BackHandler { onRequestClose() }
    val s = LocalStrings.current

    val tabFilms = remember(state.allFilms, state.tab) {
        state.allFilms.filter { it.type == state.tab && !it.isPending }
    }
    val availableYears = remember(tabFilms) {
        tabFilms.mapNotNull { it.watchedYear.takeIf { y -> y.length == 4 } }
            .distinct()
            .sortedDescending()
    }
    val yearChoices = remember(availableYears, selectedYear) {
        val list = availableYears.toMutableList()
        if (selectedYear != "Todo" && !list.contains(selectedYear)) {
            list.add(0, selectedYear)
        }
        listOf("Todo") + list
    }

    val yearFilms = remember(tabFilms, selectedYear) {
        if (selectedYear == "Todo") tabFilms else tabFilms.filter { it.watchedYear == selectedYear }
    }
    val ratedFilms = remember(yearFilms) { yearFilms.filter { it.rating > 0f } }
    val avgRating = remember(ratedFilms) {
        if (ratedFilms.isEmpty()) 0f else ratedFilms.map { it.rating }.average().toFloat()
    }
    val monthCounts = remember(yearFilms) {
        IntArray(12).also { arr ->
            for (f in yearFilms) {
                val m = f.watched?.drop(5)?.take(2)?.toIntOrNull()
                if (m != null && m in 1..12) arr[m - 1]++
            }
        }
    }
    val maxMonthCount = remember(monthCounts) { monthCounts.maxOrNull()?.coerceAtLeast(1) ?: 1 }
    val topFilms = remember(yearFilms) {
        yearFilms
            .filter { it.rating > 0f }
            .sortedWith(compareByDescending<Film> { it.rating }.thenByDescending { it.watched ?: "" })
            .take(6)
    }

    val noun = if (state.tab == "tv") "series" else "películas"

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

                Text(
                    text = if (selectedYear == "Todo") s.totalStatsTitle else "${s.yearStatsTitlePrefix} $selectedYear",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = CinemaText,
                )
                Text(
                    text = if (state.tab == "tv") s.seriesCollection else s.moviesCollection,
                    fontSize = 14.sp,
                    color = CinemaTextSecondary,
                )

                Spacer(Modifier.height(12.dp))

                // Year pill selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    yearChoices.forEach { y ->
                        val active = y == selectedYear
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) CinemaAccent else Color.White.copy(alpha = 0.1f))
                                .clickable { viewModel.selectStatsYear(y) }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = y,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CinemaText,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // KPI Row: Total + Nota media
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatKpiCard(
                        value = yearFilms.size.toString(),
                        label = if (yearFilms.size == 1) "Título visto" else "Títulos vistos",
                        valueColor = CinemaText,
                        modifier = Modifier.weight(1f),
                    )
                    StatKpiCard(
                        value = if (ratedFilms.isNotEmpty()) String.format(Locale.US, "★ %.1f", avgRating) else "—",
                        label = "Nota media (${ratedFilms.size})",
                        valueColor = CinemaGold,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Monthly bar chart: Títulos por mes
                GlassGroup {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Títulos por mes",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CinemaText,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(106.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            for (i in 0 until 12) {
                                val count = monthCounts[i]
                                val frac = count.toFloat() / maxMonthCount
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = if (count > 0) count.toString() else "",
                                        fontSize = 10.sp,
                                        color = CinemaTextSecondary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(12.dp)
                                            .height((62f * frac).coerceAtLeast(if (count > 0) 8f else 3f).dp)
                                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                            .background(
                                                if (count == maxMonthCount && count > 0) CinemaAmber
                                                else if (count > 0) CinemaAccent
                                                else Color.White.copy(alpha = 0.12f)
                                            ),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = MONTH_NAMES[i],
                                        fontSize = 11.sp,
                                        color = CinemaTextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Los mejores
                GlassGroup {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Los mejores",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CinemaText,
                        )
                        Spacer(Modifier.height(8.dp))
                        if (topFilms.isEmpty()) {
                            Text(
                                text = "Aún no hay $noun valoradas en este periodo.",
                                fontSize = 13.sp,
                                color = CinemaTextSecondary,
                            )
                        } else {
                            topFilms.forEachIndexed { idx, f ->
                                if (idx > 0) GlassDivider()
                                TopFilmRow(
                                    film = f,
                                    viewModel = viewModel,
                                    onClick = { viewModel.openFilmDetail(f.id) },
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Launch unified Movies + TV Series CinemApp Wrapped experience!
                val unifiedYearCount = remember(state.allFilms, selectedYear) {
                    state.allFilms.count { f -> !f.isPending && (selectedYear == "Todo" || f.watchedYear == selectedYear) }
                }
                val collageBtnText = if (selectedYear == "Todo") {
                    "Ver mi CinemApp Wrapped histórico 🎬"
                } else {
                    "Ver mi CinemApp Wrapped $selectedYear ✨"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFE5372A), Color(0xFFF5A30A))
                            )
                        )
                        .testTag("generate_year_collage_button")
                        .clickable(enabled = unifiedYearCount > 0) {
                            viewModel.openWrapped(selectedYear)
                        }
                        .padding(vertical = 13.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = collageBtnText,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }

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
}

@Composable
private fun StatKpiCard(
    value: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(vertical = 14.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = CinemaTextSecondary,
        )
    }
}

@Composable
private fun TopFilmRow(
    film: Film,
    viewModel: CinemAppViewModel,
    onClick: () -> Unit,
) {
    val thumb by produceState<Bitmap?>(null, film.id, film.posterPath, film.poster) {
        value = viewModel.tmdb.loadPosterBitmap(film, "w92")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb!!.asImageBitmap(),
                contentDescription = film.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp, 50.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(34.dp, 50.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center,
            ) {
                Text("🎬", fontSize = 14.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = film.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = CinemaText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOfNotNull(film.year, film.director).joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    fontSize = 12.sp,
                    color = CinemaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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
