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
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.VhsCatalog
import com.example.ui.CinemAppViewModel
import com.example.ui.SharePreviewTarget
import com.example.ui.theme.CinemaAccent
import com.example.ui.theme.CinemaText
import com.example.ui.theme.CinemaTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SharePreviewOverlay(
    target: SharePreviewTarget,
    viewModel: CinemAppViewModel,
) {
    BackHandler { viewModel.closeSharePreview() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val hasReview = target is SharePreviewTarget.FilmReview && target.film.review.isNotBlank()
    var includeReview by remember(target) { mutableStateOf(hasReview) }
    val shareHandle = remember(target) { viewModel.activeShareHandle(forVisitingIfActive = true) }
    var authorName by remember(target, shareHandle) { mutableStateOf(shareHandle) }
    val reviewDeepLink = remember(target) {
        if (target is SharePreviewTarget.FilmReview) viewModel.buildReviewShareUrl(target.film) else null
    }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingSaveFilename by remember { mutableStateOf<String?>(null) }

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val bmp = previewBitmap
        val fname = pendingSaveFilename
        pendingSaveFilename = null
        if (granted && bmp != null && fname != null) {
            scope.launch {
                val ok = viewModel.saveBitmapToGallery(bmp, fname)
                Toast.makeText(
                    context,
                    if (ok) "Imagen guardada en Imágenes/CinemApp" else "No se pudo guardar la imagen",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        } else if (!granted) {
            Toast.makeText(
                context,
                "Permiso de almacenamiento necesario para guardar en la galería",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val filename = remember(target) {
        when (target) {
            is SharePreviewTarget.FilmReview -> {
                val slug = target.film.title.lowercase()
                    .replace("[^a-z0-9]+".toRegex(), "-")
                    .trim('-')
                    .ifBlank { "resena" }
                "cinemapp-$slug.png"
            }
            is SharePreviewTarget.YearCollage -> {
                "cinemapp-${target.yearLabel.lowercase()}.png"
            }
        }
    }

    LaunchedEffect(target, includeReview, authorName) {
        delay(200)
        val cleanName = authorName.trim().ifBlank { shareHandle }
        previewBitmap = when (target) {
            is SharePreviewTarget.FilmReview -> {
                viewModel.shareGen.makeReviewCard(target.film, includeReview, cleanName)
            }
            is SharePreviewTarget.YearCollage -> {
                viewModel.shareGen.makeYearSummaryCard(target.yearLabel, target.tab, target.films, cleanName)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.8f))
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
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(44.dp))

            Column(
                modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(9f / 16f)
                        .shadow(20.dp, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0A0E2A)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap!!.asImageBitmap(),
                            contentDescription = "Vista previa",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        CircularProgressIndicator(color = CinemaAccent)
                    }
                }

                Spacer(Modifier.height(14.dp))

                GlassGroup {
                    if (target is SharePreviewTarget.FilmReview) {
                        GlassListRow {
                            Text("Incluir reseña", fontSize = 16.sp, color = CinemaText)
                            CinemaSwitch(
                                checked = includeReview,
                                onCheckedChange = { includeReview = it },
                                enabled = target.film.review.isNotBlank(),
                            )
                        }
                        GlassDivider()
                    }
                    GlassListRow {
                        Text("Alias en tarjeta", fontSize = 16.sp, color = CinemaText)
                        BasicTextField(
                            value = authorName,
                            onValueChange = { authorName = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = CinemaAccent,
                                fontSize = 16.sp,
                                textAlign = TextAlign.End,
                            ),
                            cursorBrush = SolidColor(CinemaAccent),
                            modifier = Modifier.fillMaxWidth(0.58f),
                        )
                    }
                    if (reviewDeepLink != null) {
                        GlassDivider()
                        GlassListRow {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Enlace a la reseña", fontSize = 15.sp, color = CinemaText)
                                Text(
                                    text = "Abre tu reseña en CinemApp o lleva a GitHub",
                                    fontSize = 12.sp,
                                    color = CinemaTextSecondary,
                                )
                            }
                            Text(
                                text = "Copiar",
                                fontSize = 14.sp,
                                color = CinemaAccent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CinemaAccent.copy(alpha = 0.16f))
                                    .clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("CinemApp", reviewDeepLink))
                                        Toast.makeText(context, "Enlace copiado al portapapeles", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (reviewDeepLink != null) {
                    CinemaPillButton(
                        text = "Compartir en Historia de Instagram",
                        primary = true,
                        enabled = previewBitmap != null,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val bmp = previewBitmap ?: return@CinemaPillButton
                            // Copy deep link automatically so the user can drop Instagram's Link Sticker right over the card
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("CinemApp", reviewDeepLink))
                            scope.launch {
                                val igIntent = viewModel.createInstagramStoryIntent(bmp, filename, reviewDeepLink)
                                if (igIntent != null && igIntent.resolveActivity(context.packageManager) != null) {
                                    Toast.makeText(
                                        context,
                                        "Enlace copiado: pega el sticker de Enlace en tu historia",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                    runCatching { context.startActivity(igIntent) }
                                } else {
                                    // Fallback to system share sheet with both image + clickable deep link
                                    val shareText = "Mi reseña en CinemApp: $reviewDeepLink"
                                    val fallback = viewModel.shareBitmap(bmp, filename, shareText)
                                    if (fallback != null) {
                                        runCatching {
                                            context.startActivity(Intent.createChooser(fallback, "Compartir reseña"))
                                        }
                                    } else {
                                        Toast.makeText(context, "Instagram no está instalado", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CinemaPillButton(
                        text = "Compartir",
                        primary = reviewDeepLink == null,
                        enabled = previewBitmap != null,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val bmp = previewBitmap ?: return@CinemaPillButton
                            // Copy synchronously on Main thread BEFORE opening share sheet so Android always commits clipboard!
                            if (reviewDeepLink != null) {
                                val cm = context.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("CinemApp", reviewDeepLink))
                                Toast.makeText(context, "Enlace copiado al portapapeles", Toast.LENGTH_SHORT).show()
                            }
                            scope.launch {
                                val shareText = if (target is SharePreviewTarget.FilmReview && reviewDeepLink != null) {
                                    "Mi reseña de «${target.film.title}» en CinemApp: $reviewDeepLink"
                                } else null
                                val intent = viewModel.shareBitmap(bmp, filename, shareText)
                                if (intent != null) {
                                    runCatching {
                                        context.startActivity(Intent.createChooser(intent, "Compartir imagen"))
                                    }.onFailure {
                                        Toast.makeText(context, "No hay aplicaciones disponibles para compartir", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    Toast.makeText(context, "No se pudo preparar la imagen", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                    )
                    CinemaPillButton(
                        text = "Descargar",
                        enabled = previewBitmap != null,
                        onClick = {
                            val bmp = previewBitmap ?: return@CinemaPillButton
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                            ) {
                                pendingSaveFilename = filename
                                storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                return@CinemaPillButton
                            }
                            scope.launch {
                                val ok = viewModel.saveBitmapToGallery(bmp, filename)
                                Toast.makeText(
                                    context,
                                    if (ok) "Imagen guardada en Imágenes/CinemApp" else "No se pudo guardar la imagen",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }

        GlassCircleButton(
            onClick = { viewModel.closeSharePreview() },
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
