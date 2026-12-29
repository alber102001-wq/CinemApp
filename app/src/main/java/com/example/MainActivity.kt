package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppUpdater
import com.example.ui.ActiveOverlay
import com.example.ui.CinemAppViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.GoogleAuthHelper
import com.example.ui.auth.GoogleAuthOutcome
import com.example.ui.auth.authStateFlow
import com.example.ui.components.AddFilmOverlay
import com.example.ui.components.FilmDetailOverlay
import com.example.ui.components.LiquidMorphOverlay
import com.example.ui.components.ProfileOverlay
import com.example.ui.components.SharePreviewOverlay
import com.example.ui.components.ShelfScreen
import com.example.ui.components.TrophyDetailOverlay
import com.example.ui.components.TrophyShowcaseOverlay
import com.example.ui.components.SceneOverlay
import com.example.ui.components.WrappedOverlay
import com.example.ui.components.YearStatsSheet
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.theme.CinemaAccent
import com.example.ui.theme.CinemaText
import com.example.ui.theme.CinemaTextSecondary
import com.example.ui.theme.CinemAppTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val pendingDeepLink = mutableStateOf<Uri?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.let { pendingDeepLink.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intent?.data?.let { pendingDeepLink.value = it }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            CinemAppTheme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val authUser by Firebase.auth.authStateFlow()
                    .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

                var isSigningIn by remember { mutableStateOf(false) }
                var authError by remember { mutableStateOf<String?>(null) }
                var autoSignInJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

                LaunchedEffect(Unit) {
                    if (Firebase.auth.currentUser == null) {
                        autoSignInJob = launch {
                            GoogleAuthHelper.attemptAutoSignIn(this@MainActivity)
                        }
                    }
                }

                val currentUser = authUser
                if (currentUser == null) {
                    val autoStrings = remember { stringsFor(AppLanguage.AUTO) }
                    CompositionLocalProvider(LocalStrings provides autoStrings) {
                        AuthScreen(
                        isSigningIn = isSigningIn,
                        errorMessage = authError,
                        onGoogleSignInClick = {
                            if (isSigningIn) return@AuthScreen
                            autoSignInJob?.cancel()
                            autoSignInJob = null
                            isSigningIn = true
                            authError = null
                            scope.launch {
                                when (val res = GoogleAuthHelper.signInWithGoogle(this@MainActivity)) {
                                    GoogleAuthOutcome.Success -> {
                                        isSigningIn = false
                                    }
                                    GoogleAuthOutcome.Cancelled -> {
                                        isSigningIn = false
                                    }
                                    is GoogleAuthOutcome.Error -> {
                                        isSigningIn = false
                                        authError = res.message
                                    }
                                }
                            }
                        },
                    )
                    }
                } else {
                    key(currentUser.uid) {
                        val viewModel: CinemAppViewModel = viewModel(
                            key = currentUser.uid,
                            factory = CinemAppViewModel.provideFactory(
                                appContext = context.applicationContext,
                                userId = currentUser.uid,
                                userDisplayName = currentUser.displayName,
                                userEmail = currentUser.email,
                            ),
                        )
                        val state by viewModel.uiState.collectAsStateWithLifecycle()
                        val appStrings = remember(state.appLanguage) { stringsFor(state.appLanguage) }
                        val deepLinkUri by pendingDeepLink

                        LaunchedEffect(deepLinkUri) {
                            val uri = deepLinkUri
                            if (uri != null) {
                                viewModel.handleDeepLink(uri)
                                pendingDeepLink.value = null
                            }
                        }

                        LaunchedEffect(state.toastMessage) {
                            val msg = state.toastMessage
                            if (!msg.isNullOrBlank()) {
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                viewModel.clearToast()
                            }
                        }

                        CompositionLocalProvider(LocalStrings provides appStrings) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            ShelfScreen(state = state, viewModel = viewModel)

                            when (val ov = state.activeOverlay) {
                                ActiveOverlay.None -> Unit
                                is ActiveOverlay.FilmDetail -> {
                                    val film = state.allFilms.firstOrNull { it.id == ov.filmId }
                                    if (film != null) {
                                        LiquidMorphOverlay(
                                            origin = TransformOrigin(0.5f, 0.5f),
                                            onDismiss = { viewModel.closeOverlay() },
                                        ) { requestClose ->
                                            FilmDetailOverlay(
                                                film = film,
                                                isReadOnlyVisit = state.isVisiting,
                                                ownMatch = if (state.isVisiting) viewModel.findOwnMatch(film) else null,
                                                viewModel = viewModel,
                                                onRequestClose = requestClose,
                                            )
                                        }
                                    }
                                }
                                ActiveOverlay.AddFilm -> {
                                    LiquidMorphOverlay(
                                        origin = TransformOrigin(0.92f, 0.94f),
                                        onDismiss = { viewModel.closeOverlay() },
                                    ) { requestClose ->
                                        AddFilmOverlay(
                                            initialTab = state.tab,
                                            viewModel = viewModel,
                                            onRequestClose = requestClose,
                                        )
                                    }
                                }
                                ActiveOverlay.Settings, ActiveOverlay.Profile -> {
                                    LiquidMorphOverlay(
                                        origin = TransformOrigin(0.08f, 0.94f),
                                        onDismiss = { viewModel.closeOverlay() },
                                    ) { requestClose ->
                                        ProfileOverlay(
                                            state = state,
                                            viewModel = viewModel,
                                            initialTab = if (ov == ActiveOverlay.Settings) 1 else 0,
                                            onRequestClose = requestClose,
                                            onSignOut = {
                                                viewModel.prepareForSignOut()
                                                scope.launch {
                                                    GoogleAuthHelper.signOut(this@MainActivity)
                                                }
                                            },
                                        )
                                    }
                                }
                                is ActiveOverlay.YearStats -> {
                                    LiquidMorphOverlay(
                                        origin = TransformOrigin(0.50f, 0.08f),
                                        onDismiss = { viewModel.closeOverlay() },
                                    ) { requestClose ->
                                        YearStatsSheet(
                                            selectedYear = ov.selectedYear,
                                            state = state,
                                            viewModel = viewModel,
                                            onRequestClose = requestClose,
                                        )
                                    }
                                }
                                is ActiveOverlay.Wrapped -> {
                                    WrappedOverlay(
                                        yearLabel = ov.yearLabel,
                                        state = state,
                                        viewModel = viewModel,
                                        onClose = { viewModel.closeOverlay() },
                                    )
                                }
                                ActiveOverlay.Trophies -> {
                                    LiquidMorphOverlay(
                                        origin = TransformOrigin(0.08f, 0.94f),
                                        onDismiss = { viewModel.closeOverlay() },
                                    ) { requestClose ->
                                        TrophyShowcaseOverlay(
                                            state = state,
                                            viewModel = viewModel,
                                            onRequestClose = requestClose,
                                        )
                                    }
                                }
                                ActiveOverlay.Scenes -> {
                                    LiquidMorphOverlay(
                                        origin = TransformOrigin(0.08f, 0.94f),
                                        onDismiss = { viewModel.closeOverlay() },
                                    ) { requestClose ->
                                        SceneOverlay(
                                            state = state,
                                            viewModel = viewModel,
                                            onRequestClose = requestClose,
                                        )
                                    }
                                }
                                is ActiveOverlay.TrophyDetail -> {
                                    TrophyDetailOverlay(
                                        trophyId = ov.trophyId,
                                        state = state,
                                        viewModel = viewModel,
                                        onRequestClose = { viewModel.closeOverlay() },
                                    )
                                }
                            }

                            state.shareTarget?.let { target ->
                                SharePreviewOverlay(target = target, viewModel = viewModel)
                            }

                            state.availableUpdate?.let { update ->
                                val dlProgress = state.updateDownloadProgress
                                AlertDialog(
                                    onDismissRequest = {
                                        if (dlProgress == null) viewModel.dismissUpdatePrompt()
                                    },
                                    containerColor = Color(0xFF1F1F24),
                                    title = { Text(appStrings.updateAvailableTitle, color = CinemaText) },
                                    text = {
                                        Column {
                                            Text(
                                                text = String.format(appStrings.updateAvailableBody, update.versionName),
                                                color = CinemaTextSecondary,
                                                fontSize = 14.sp,
                                            )
                                            if (dlProgress != null) {
                                                Spacer(Modifier.height(12.dp))
                                                Text(
                                                    text = "${appStrings.downloadingUpdate} ${(dlProgress * 100).toInt()}%",
                                                    color = CinemaAccent,
                                                    fontSize = 13.sp,
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                LinearProgressIndicator(
                                                    progress = { dlProgress },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    color = CinemaAccent,
                                                )
                                            }
                                        }
                                    },
                                    confirmButton = {
                                        TextButton(
                                            enabled = dlProgress == null,
                                            onClick = {
                                                if (!AppUpdater.canInstallPackages(context)) {
                                                    Toast.makeText(context, appStrings.installPermissionToast, Toast.LENGTH_LONG).show()
                                                    AppUpdater.createInstallPermissionIntent(context)?.let { permIntent ->
                                                        runCatching { context.startActivity(permIntent) }
                                                    }
                                                    return@TextButton
                                                }
                                                viewModel.setUpdateDownloadProgress(0f)
                                                scope.launch {
                                                    val apkFile = AppUpdater.downloadApk(context, update.apkUrl) { prog ->
                                                        viewModel.setUpdateDownloadProgress(prog)
                                                    }
                                                    if (apkFile != null) {
                                                        viewModel.dismissUpdatePrompt()
                                                        runCatching {
                                                            context.startActivity(AppUpdater.createInstallApkIntent(context, apkFile))
                                                        }.onFailure {
                                                            Toast.makeText(context, appStrings.updateFailedToast, Toast.LENGTH_SHORT).show()
                                                        }
                                                    } else {
                                                        viewModel.setUpdateDownloadProgress(null)
                                                        Toast.makeText(context, appStrings.updateFailedToast, Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                        ) {
                                            Text(appStrings.updateNowButton, color = CinemaAccent)
                                        }
                                    },
                                    dismissButton = {
                                        if (dlProgress == null) {
                                            TextButton(onClick = { viewModel.dismissUpdatePrompt() }) {
                                                Text(appStrings.updateLaterButton, color = CinemaTextSecondary)
                                            }
                                        }
                                    },
                                )
                            }
                        }
                        }
                    }
                }
            }
        }
    }
}
