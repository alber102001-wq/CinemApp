package com.example

import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.ActiveOverlay
import com.example.ui.CinemAppViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.GoogleAuthHelper
import com.example.ui.auth.GoogleAuthOutcome
import com.example.ui.auth.authStateFlow
import com.example.ui.components.AddFilmOverlay
import com.example.ui.components.FilmDetailOverlay
import com.example.ui.components.ProfileOverlay
import com.example.ui.components.SettingsOverlay
import com.example.ui.components.SharePreviewOverlay
import com.example.ui.components.ShelfScreen
import com.example.ui.components.YearStatsSheet
import com.example.ui.theme.CinemAppTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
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

                        LaunchedEffect(state.toastMessage) {
                            val msg = state.toastMessage
                            if (!msg.isNullOrBlank()) {
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                viewModel.clearToast()
                            }
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            ShelfScreen(state = state, viewModel = viewModel)

                            when (val ov = state.activeOverlay) {
                                ActiveOverlay.None -> Unit
                                is ActiveOverlay.FilmDetail -> {
                                    val film = state.allFilms.firstOrNull { it.id == ov.filmId }
                                    if (film != null) {
                                        FilmDetailOverlay(
                                            film = film,
                                            isReadOnlyVisit = state.isVisiting,
                                            ownMatch = if (state.isVisiting) viewModel.findOwnMatch(film) else null,
                                            viewModel = viewModel,
                                        )
                                    }
                                }
                                ActiveOverlay.AddFilm -> {
                                    AddFilmOverlay(initialTab = state.tab, viewModel = viewModel)
                                }
                                ActiveOverlay.Settings -> {
                                    SettingsOverlay(
                                        state = state,
                                        viewModel = viewModel,
                                        onSignOut = {
                                            viewModel.prepareForSignOut()
                                            scope.launch {
                                                GoogleAuthHelper.signOut(this@MainActivity)
                                            }
                                        },
                                    )
                                }
                                ActiveOverlay.Profile -> {
                                    ProfileOverlay(
                                        state = state,
                                        viewModel = viewModel,
                                    )
                                }
                                is ActiveOverlay.YearStats -> {
                                    YearStatsSheet(
                                        selectedYear = ov.selectedYear,
                                        state = state,
                                        viewModel = viewModel,
                                    )
                                }
                            }

                            state.shareTarget?.let { target ->
                                SharePreviewOverlay(target = target, viewModel = viewModel)
                            }
                        }
                    }
                }
            }
        }
    }
}
