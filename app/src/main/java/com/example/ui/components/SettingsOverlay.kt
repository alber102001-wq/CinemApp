package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.CinemAppUiState
import com.example.ui.CinemAppViewModel
import com.example.ui.theme.CinemaAccent
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaGlassBorder
import com.example.ui.theme.CinemaGreen
import com.example.ui.theme.CinemaPanelBg
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaText
import com.example.ui.theme.CinemaTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun SettingsOverlay(
    state: CinemAppUiState,
    viewModel: CinemAppViewModel,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var author by remember(state.authorName) { mutableStateOf(state.authorName) }
    var manualOpen by remember { mutableStateOf(false) }
    var pendingImportText by remember { mutableStateOf<String?>(null) }

    fun closeSettings() {
        viewModel.closeOverlay()
    }

    BackHandler { closeSettings() }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(viewModel.buildExportJson().toByteArray(Charsets.UTF_8))
                    }
                    true
                }.getOrDefault(false)
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        if (ok) "Copia exportada" else "No se pudo exportar",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val txt = runCatching {
                    val maxBytes = 5L * 1024L * 1024L
                    val size = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
                    if (size > maxBytes) return@runCatching null
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                        val sb = StringBuilder()
                        val buf = CharArray(8192)
                        var total = 0
                        while (true) {
                            val n = reader.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > 5 * 1024 * 1024) return@use null
                            sb.append(buf, 0, n)
                        }
                        val raw = sb.toString()
                        val trimmed = raw.trimStart()
                        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) return@use null
                        raw
                    }
                }.getOrNull()
                withContext(Dispatchers.Main) {
                    if (txt != null) {
                        pendingImportText = txt
                    } else {
                        Toast.makeText(context, "Archivo JSON no válido o mayor de 5 MB", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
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

                Text("Ajustes", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = CinemaText)
                Spacer(Modifier.height(10.dp))

                GlassGroup {
                    GlassListRow {
                        Text("API de TMDB", fontSize = 16.sp, color = CinemaText)
                        Text(
                            text = if (state.isTmdbConfigured) "Integrada ✓" else "Configurar TMDB_API_KEY",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (state.isTmdbConfigured) CinemaGreen else CinemaAmber,
                        )
                    }
                    GlassDivider()
                    GlassListRow {
                        Text("Tu nombre (imágenes)", fontSize = 16.sp, color = CinemaText)
                        Box(modifier = Modifier.fillMaxWidth(0.54f), contentAlignment = Alignment.CenterEnd) {
                            if (author.isEmpty()) {
                                Text("Nombre", color = CinemaTextSecondary.copy(alpha = 0.35f), fontSize = 15.sp)
                            }
                            BasicTextField(
                                value = author,
                                onValueChange = {
                                    author = it
                                    viewModel.setAuthorName(it)
                                },
                                singleLine = true,
                                textStyle = TextStyle(color = CinemaAccent, fontSize = 15.sp, textAlign = TextAlign.End),
                                cursorBrush = SolidColor(CinemaAccent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Cuenta de Google", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CinemaTextSecondary)
                Text(
                    text = "Tu videoteca se guarda automáticamente en la nube asociada a tu cuenta de Google.",
                    fontSize = 13.sp,
                    color = CinemaTextSecondary,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                )

                GlassGroup {
                    GlassListRow {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.userDisplayName.ifBlank { "Sesión iniciada" },
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CinemaText,
                            )
                            if (state.userEmail.isNotBlank()) {
                                Text(
                                    text = state.userEmail,
                                    fontSize = 13.sp,
                                    color = CinemaTextSecondary,
                                )
                            }
                            Text(
                                text = state.syncStatus,
                                fontSize = 12.sp,
                                color = if (state.syncError != null) CinemaRed else CinemaGreen,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                        if (state.syncError != null) {
                            CinemaPillButton(
                                text = "Reintentar",
                                primary = true,
                                onClick = { viewModel.retrySync() },
                            )
                        }
                    }
                    GlassDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        CinemaPillButton(
                            text = "Cerrar sesión",
                            danger = true,
                            modifier = Modifier.testTag("sign_out_button"),
                            onClick = onSignOut,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Manual backup expandable
                GlassGroup {
                    GlassListRow(onClick = { manualOpen = !manualOpen }) {
                        Text("Copia manual (archivo)", fontSize = 16.sp, color = CinemaText)
                        Text(if (manualOpen) "⌄" else "›", fontSize = 18.sp, color = CinemaTextSecondary)
                    }
                    AnimatedVisibility(visible = manualOpen) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CinemaPillButton(
                                text = "Exportar",
                                modifier = Modifier.weight(1f),
                                onClick = { exportLauncher.launch("cinemapp-copia.json") },
                            )
                            CinemaPillButton(
                                text = "Importar",
                                modifier = Modifier.weight(1f),
                                onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Cache management status & manual clear (Feature #1)
                val cacheMb = String.format(Locale.US, "%.2f MB", state.cacheBytes / (1024f * 1024f))
                GlassGroup {
                    GlassListRow {
                        Column(Modifier.weight(1f)) {
                            Text("Caché local de lomos", fontSize = 16.sp, color = CinemaText)
                            Text("Ocupando $cacheMb · Limpieza automática activa", fontSize = 12.sp, color = CinemaTextSecondary)
                        }
                        CinemaPillButton(
                            text = "Limpiar",
                            onClick = { viewModel.clearAllCacheManually() },
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }

        GlassCircleButton(
            onClick = { closeSettings() },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 10.dp, end = 14.dp),
            size = 40.dp,
        ) {
            Text("✕", fontSize = 16.sp, color = CinemaText)
        }
    }

    if (pendingImportText != null) {
        AlertDialog(
            onDismissRequest = { pendingImportText = null },
            containerColor = Color(0xFF1F1F24),
            title = { Text("Importar copia", color = CinemaText) },
            text = { Text("Esto reemplaza tu colección actual en tu cuenta de Google. ¿Seguir?", color = CinemaTextSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val txt = pendingImportText!!
                        pendingImportText = null
                        viewModel.importJson(txt) { count ->
                            Toast.makeText(
                                context,
                                if (count != null) "Copia importada: $count títulos." else "Archivo no válido",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                ) {
                    Text("Importar", color = CinemaRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportText = null }) {
                    Text("Cancelar", color = CinemaAccent)
                }
            },
        )
    }
}
