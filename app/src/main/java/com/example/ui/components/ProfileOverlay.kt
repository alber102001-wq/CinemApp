package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.UserProfile
import com.example.ui.CinemAppUiState
import com.example.ui.CinemAppViewModel
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.CinemaAccent
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CinemaGlassBorder
import com.example.ui.theme.CinemaGreen
import com.example.ui.theme.CinemaPanelBg
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.CinemaText
import com.example.ui.theme.CinemaTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min

@Composable
fun ProfileOverlay(
    state: CinemAppUiState,
    viewModel: CinemAppViewModel,
    onSignOut: () -> Unit,
    initialTab: Int = 0,
    onRequestClose: () -> Unit = { viewModel.closeOverlay() },
) {
    BackHandler { onRequestClose() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val own = state.ownProfile

    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    var editOpen by remember { mutableStateOf(false) }
    var editName by remember(own?.displayName) { mutableStateOf(own?.displayName ?: state.authorName) }
    var editHandle by remember(own?.handle) { mutableStateOf(own?.handle.orEmpty()) }
    var editBio by remember(own?.bio) { mutableStateOf(own?.bio.orEmpty()) }
    var editColor by remember(own?.avatarColor) { mutableIntStateOf(own?.avatarColor ?: 0) }
    var editPhoto by remember(own?.photoBase64) { mutableStateOf(own?.photoBase64) }
    var editPublic by remember(own?.isPublic) { mutableStateOf(own?.isPublic ?: true) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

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
                        while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) {
                            sample *= 2
                        }
                        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val bmp = BitmapFactory.decodeStream(stream, null, opts) ?: return@use null
                            val side = min(bmp.width, bmp.height).coerceAtLeast(1)
                            val cx = (bmp.width - side) / 2
                            val cy = (bmp.height - side) / 2
                            val square = Bitmap.createBitmap(bmp, cx, cy, side, side)
                            if (square !== bmp) bmp.recycle()
                            val scaled = Bitmap.createScaledBitmap(square, 160, 160, true)
                            if (scaled !== square) square.recycle()
                            val baos = ByteArrayOutputStream()
                            scaled.compress(Bitmap.CompressFormat.JPEG, 75, baos)
                            scaled.recycle()
                            val encoded = "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                            if (encoded.length <= 95_000) encoded else null
                        }
                    }.getOrNull()
                }
                if (dataUrl != null) {
                    editPhoto = dataUrl
                } else {
                    Toast.makeText(
                        context,
                        "Imagen no válida o demasiado grande (máx. 10 MB, JPG/PNG/WEBP).",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<UserProfile>>(emptyList()) }
    var searchStatus by remember { mutableStateOf<String?>(null) }
    val pendingSentMap = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim().removePrefix("@")
        if (q.length < 2) {
            searchResults = emptyList()
            searchStatus = null
            return@LaunchedEffect
        }
        delay(350)
        searchStatus = "Buscando usuarios…"
        val res = viewModel.searchUsers(q)
        if (res.isSuccess) {
            val list = res.getOrThrow()
            searchResults = list
            searchStatus = if (list.isEmpty()) "No se encontraron usuarios" else null
            list.filter { !it.isPublic }.forEach { u ->
                if (!pendingSentMap.containsKey(u.userId)) {
                    pendingSentMap[u.userId] = viewModel.hasPendingRequestTo(u.userId)
                }
            }
        } else {
            searchResults = emptyList()
            searchStatus = "Error al buscar usuarios"
        }
    }

    val followingIds = remember(state.following) { state.following.map { it.targetId }.toHashSet() }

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
                    text = if (activeTab == 0) s.profileTitle else s.settingsTitle,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = CinemaText,
                )
                Spacer(Modifier.height(10.dp))

                // Liquid Glass 2-tab switcher: Perfil y Amigos | Ajustes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(0 to s.profileTitle, 1 to s.settingsTitle).forEach { (idx, label) ->
                        val selected = activeTab == idx
                        val tabInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .liquidPress(tabInteraction, pressedScale = 0.95f)
                                .clip(CircleShape)
                                .background(
                                    if (selected) Color.White.copy(alpha = 0.22f) else Color.Transparent
                                )
                                .then(
                                    if (selected) Modifier.border(0.6.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                                    else Modifier
                                )
                                .clickable(
                                    interactionSource = tabInteraction,
                                    indication = null,
                                ) { activeTab = idx }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) Color.White else CinemaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                if (activeTab == 1) {
                    SettingsContent(state = state, viewModel = viewModel, onSignOut = onSignOut)
                } else {
                // Own Profile Card
                GlassGroup {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ProfileAvatarBadge(
                            displayName = own?.displayName ?: state.authorName,
                            colorIndex = own?.avatarColor ?: 0,
                            photoBase64 = own?.photoBase64,
                            size = 50.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = own?.displayName ?: state.authorName,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = CinemaText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "@${own?.handle ?: "..."} · " + if (own?.isPublic != false) "Público" else "Privado",
                                fontSize = 13.sp,
                                color = if (own?.isPublic != false) CinemaGreen else CinemaAmber,
                            )
                            val ownBio = own?.bio
                            if (!ownBio.isNullOrBlank()) {
                                Text(
                                    text = ownBio,
                                    fontSize = 13.sp,
                                    color = CinemaTextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                            Text(
                                text = "${state.ownFilms.count { it.type == "movie" }} películas · ${state.ownFilms.count { it.type == "tv" }} series",
                                fontSize = 12.sp,
                                color = CinemaTextSecondary,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                    GlassDivider()
                    GlassListRow(onClick = { viewModel.openTrophies() }) {
                        val unlockedCount = state.trophies.count { it.unlocked }
                        Text("🏆 Vitrina de Logros ($unlockedCount/${state.trophies.size})", fontSize = 15.sp, color = CinemaAmber, fontWeight = FontWeight.SemiBold)
                        Text("›", fontSize = 18.sp, color = CinemaTextSecondary)
                    }
                    GlassDivider()
                    GlassListRow(onClick = { viewModel.openScenes() }) {
                        val sceneName = com.example.model.SceneCatalog.byId(state.effectiveSceneId).name
                        val creatorTag = if (state.isCreator) " · 👑" else ""
                        Text("🌍 Escenarios 3D ($sceneName$creatorTag)", fontSize = 15.sp, color = Color(0xFFFFB347), fontWeight = FontWeight.SemiBold)
                        Text("›", fontSize = 18.sp, color = CinemaTextSecondary)
                    }
                    GlassDivider()
                    GlassListRow(onClick = { editOpen = !editOpen }) {
                        Text(s.editProfilePrivacy, fontSize = 15.sp, color = CinemaAccent)
                        Text(if (editOpen) "⌄" else "›", fontSize = 18.sp, color = CinemaTextSecondary)
                    }
                    AnimatedVisibility(visible = editOpen) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            ProfileFieldLabel("Nombre visible")
                            ProfileInputBox(
                                value = editName,
                                placeholder = "Tu nombre",
                                onValueChange = { if (it.length <= 60) editName = it },
                            )
                            Spacer(Modifier.height(8.dp))

                            ProfileFieldLabel("Alias único (@)")
                            ProfileInputBox(
                                value = editHandle,
                                placeholder = "tu_alias",
                                onValueChange = { if (it.length <= 30) editHandle = it.replace(" ", "_") },
                            )
                            Spacer(Modifier.height(8.dp))

                            ProfileFieldLabel("Biografía (opcional)")
                            ProfileInputBox(
                                value = editBio,
                                placeholder = "Ej. Fan del terror de los 80",
                                onValueChange = { if (it.length <= 160) editBio = it },
                            )
                            Spacer(Modifier.height(10.dp))

                            ProfileFieldLabel("Foto de perfil")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ProfileAvatarBadge(
                                    displayName = editName.ifBlank { state.authorName },
                                    colorIndex = editColor,
                                    photoBase64 = editPhoto,
                                    size = 42.dp,
                                )
                                SmallActionPill("Elegir foto", bg = CinemaAccent.copy(alpha = 0.22f), fg = CinemaAccent) {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                if (!editPhoto.isNullOrBlank()) {
                                    SmallActionPill("Quitar", bg = CinemaRed.copy(alpha = 0.18f), fg = CinemaRed) {
                                        editPhoto = null
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))

                            ProfileFieldLabel("Color de avatar")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                UserProfile.AVATAR_COLORS.forEachIndexed { idx, hex ->
                                    val selected = editColor == idx
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(hex))
                                            .then(
                                                if (selected) Modifier.border(2.5.dp, Color.White, CircleShape)
                                                else Modifier
                                            )
                                            .clickable { editColor = idx },
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Perfil público", fontSize = 15.sp, color = CinemaText)
                                    Text(
                                        text = if (editPublic) {
                                            "Cualquiera puede seguirte y ver tu estantería"
                                        } else {
                                            "Privado: solo te ven tras aceptar solicitud"
                                        },
                                        fontSize = 12.sp,
                                        color = CinemaTextSecondary,
                                    )
                                }
                                CinemaSwitch(
                                    checked = editPublic,
                                    onCheckedChange = { editPublic = it },
                                )
                            }

                            if (!saveError.isNullOrBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(saveError!!, fontSize = 12.sp, color = CinemaRed)
                            }
                            Spacer(Modifier.height(10.dp))
                            CinemaPillButton(
                                text = if (isSaving) s.savingLabel else s.saveProfileButton,
                                primary = true,
                                enabled = !isSaving,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    isSaving = true
                                    saveError = null
                                    viewModel.saveOwnProfile(
                                        handle = editHandle,
                                        displayName = editName,
                                        bio = editBio,
                                        avatarColor = editColor,
                                        photoBase64 = editPhoto,
                                        isPublic = editPublic,
                                    ) { res ->
                                        isSaving = false
                                        if (res.isSuccess) {
                                            editOpen = false
                                        } else {
                                            saveError = res.exceptionOrNull()?.localizedMessage ?: "No se pudo guardar"
                                        }
                                    }
                                },
                            )
                        }
                    }
                }

                // Incoming Friend Requests
                if (state.incomingRequests.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Solicitudes de amistad (${state.incomingRequests.size})",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = CinemaAmber,
                    )
                    Spacer(Modifier.height(6.dp))
                    GlassGroup {
                        state.incomingRequests.forEachIndexed { idx, req ->
                            if (idx > 0) GlassDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ProfileAvatarBadge(req.displayName, req.avatarColor, size = 36.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.displayName, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = CinemaText)
                                    Text("@${req.handle}", fontSize = 12.sp, color = CinemaTextSecondary)
                                }
                                SmallActionPill("Aceptar", bg = CinemaGreen.copy(alpha = 0.22f), fg = CinemaGreen) {
                                    viewModel.acceptFriendRequest(req)
                                }
                                Spacer(Modifier.width(6.dp))
                                SmallActionPill("✕", bg = CinemaRed.copy(alpha = 0.18f), fg = CinemaRed) {
                                    viewModel.rejectFriendRequest(req)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(s.searchUsersTitle, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = CinemaTextSecondary)
                Spacer(Modifier.height(6.dp))

                // User Search Bar
                GlassGroup {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("🔍", fontSize = 14.sp)
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(s.searchUsersPlaceholder, fontSize = 15.sp, color = CinemaTextSecondary.copy(alpha = 0.45f))
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(color = CinemaText, fontSize = 15.sp),
                                cursorBrush = SolidColor(CinemaAccent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Text(
                                "✕",
                                color = CinemaTextSecondary,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { searchQuery = "" }
                                    .padding(horizontal = 4.dp),
                            )
                        }
                    }

                    if (searchStatus != null) {
                        GlassDivider()
                        Text(
                            text = searchStatus!!,
                            fontSize = 13.sp,
                            color = CinemaTextSecondary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }

                    searchResults.forEach { user ->
                        GlassDivider()
                        val isFollowing = user.userId in followingIds
                        val isPending = pendingSentMap[user.userId] == true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ProfileAvatarBadge(user.displayName, user.avatarColor, user.photoBase64, size = 38.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.displayName,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CinemaText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "@${user.handle} · ${user.movieCount + user.tvCount} títulos" +
                                        if (!user.isPublic) " · 🔒" else "",
                                    fontSize = 12.sp,
                                    color = CinemaTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            when {
                                isFollowing -> {
                                    SmallActionPill("Ver", bg = CinemaAccent.copy(alpha = 0.22f), fg = CinemaAccent) {
                                        viewModel.visitFriend(user.userId, user.displayName, user.handle)
                                    }
                                }
                                user.isPublic -> {
                                    SmallActionPill("Seguir", bg = CinemaAccent, fg = Color.White) {
                                        viewModel.followPublicUser(user)
                                    }
                                }
                                isPending -> {
                                    SmallActionPill("Solicitado", bg = CinemaAmber.copy(alpha = 0.2f), fg = CinemaAmber) {
                                        viewModel.cancelFriendRequest(user.userId) { ok ->
                                            if (ok) pendingSentMap[user.userId] = false
                                        }
                                    }
                                }
                                else -> {
                                    SmallActionPill("Solicitar", bg = Color.White.copy(alpha = 0.16f), fg = CinemaText) {
                                        viewModel.sendFriendRequest(user) { ok ->
                                            if (ok) pendingSentMap[user.userId] = true
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "${s.followingTitle} (${state.following.size})",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = CinemaTextSecondary,
                )
                Spacer(Modifier.height(6.dp))

                GlassGroup {
                    if (state.following.isEmpty()) {
                        Text(
                            text = "Aún no sigues a nadie. Busca un usuario arriba para ver su estantería.",
                            fontSize = 13.sp,
                            color = CinemaTextSecondary,
                            modifier = Modifier.padding(14.dp),
                        )
                    } else {
                        state.following.forEachIndexed { idx, friend ->
                            if (idx > 0) GlassDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.visitFriend(friend.targetId, friend.displayName, friend.handle)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ProfileAvatarBadge(friend.displayName, friend.avatarColor, size = 38.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = friend.displayName,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CinemaText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text("@${friend.handle}", fontSize = 12.sp, color = CinemaTextSecondary)
                                }
                                if (state.isLoadingFriend) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CinemaAccent)
                                } else {
                                    SmallActionPill("Ver", bg = CinemaAccent.copy(alpha = 0.22f), fg = CinemaAccent) {
                                        viewModel.visitFriend(friend.targetId, friend.displayName, friend.handle)
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    SmallActionPill("✕", bg = Color.White.copy(alpha = 0.1f), fg = CinemaTextSecondary) {
                                        viewModel.unfollowUser(friend.targetId, friend.handle)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
                } // end activeTab == 0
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
fun ProfileAvatarBadge(
    displayName: String,
    colorIndex: Int,
    photoBase64: String? = null,
    size: Dp = 36.dp,
) {
    val bgHex = UserProfile.AVATAR_COLORS[colorIndex.coerceIn(0, UserProfile.AVATAR_COLORS.lastIndex)]
    val initial = displayName.trim().firstOrNull()?.uppercase() ?: "C"
    val photoBitmap = remember(photoBase64) {
            if (photoBase64.isNullOrBlank() ||
                photoBase64.length > 100_000 ||
                !photoBase64.startsWith("data:image/", ignoreCase = true)
            ) {
                null
            } else {
                runCatching {
                    val comma = photoBase64.indexOf(',')
                    val b64 = if (comma >= 0) photoBase64.substring(comma + 1) else photoBase64
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    if (bytes.isEmpty() || bytes.size > 80_000) return@runCatching null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                    var sample = 1
                    while (bounds.outWidth / sample > 256 || bounds.outHeight / sample > 256) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
                }.getOrNull()
            }
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(bgHex)),
        contentAlignment = Alignment.Center,
    ) {
        if (photoBitmap != null) {
            Image(
                bitmap = photoBitmap,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = initial,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.44f).sp,
            )
        }
    }
}

@Composable
private fun ProfileFieldLabel(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = CinemaTextSecondary,
        modifier = Modifier.padding(bottom = 4.dp),
    )
}

@Composable
private fun ProfileInputBox(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (value.isEmpty()) {
            Text(placeholder, fontSize = 14.sp, color = CinemaTextSecondary.copy(alpha = 0.4f))
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = CinemaText, fontSize = 14.sp),
            cursorBrush = SolidColor(CinemaAccent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SmallActionPill(
    text: String,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = fg)
    }
}
