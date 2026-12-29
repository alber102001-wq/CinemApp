package com.example.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.LruCache
import androidx.core.content.FileProvider
import com.example.BuildConfig
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.art.ShareImageGenerator
import com.example.art.VhsArtEngine
import com.example.art.WoodTextures
import com.example.data.AppUpdateInfo
import com.example.data.AppUpdater
import com.example.data.FilmStorage
import com.example.data.FirestoreFilmRepository
import com.example.data.SocialRepository
import com.example.data.TmdbClient
import com.example.model.Film
import com.example.model.FriendEntry
import com.example.model.FriendRequest
import com.example.model.ShelfItem
import com.example.model.SortOrder
import com.example.model.TmdbDetailsResult
import com.example.model.TrophyCatalog
import com.example.model.TrophyPlacement
import com.example.model.TrophyProgress
import com.example.model.UserProfile
import com.example.model.VhsCatalog
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.stringsFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ShelfRow(
    val label: String,
    val items: List<ShelfItem>,
) {
    val films: List<Film> get() = items.mapNotNull { (it as? ShelfItem.Tape)?.film }
}

sealed interface ActiveOverlay {
    data object None : ActiveOverlay
    data class FilmDetail(val filmId: String) : ActiveOverlay
    data object AddFilm : ActiveOverlay
    data object Settings : ActiveOverlay
    data object Profile : ActiveOverlay
    data object Trophies : ActiveOverlay
    data object Scenes : ActiveOverlay
    data class TrophyDetail(val trophyId: String) : ActiveOverlay
    data class YearStats(val selectedYear: String) : ActiveOverlay
    data class Wrapped(val yearLabel: String) : ActiveOverlay
}

sealed interface SharePreviewTarget {
    data class FilmReview(val film: Film) : SharePreviewTarget
    data class YearCollage(val yearLabel: String, val tab: String, val films: List<Film>) : SharePreviewTarget
}

data class CinemAppUiState(
    val ownFilms: List<Film> = emptyList(),
    val allFilms: List<Film> = emptyList(),
    val tab: String = "movie",
    val sortOrder: SortOrder = SortOrder.ADDED,
    val yearFilter: String = "all",
    val genreFilter: Int? = null,
    val pendingOnly: Boolean = false,
    val searchQuery: String = "",
    val showFiveStarStickers: Boolean = true,
    val shelfRows: List<ShelfRow> = emptyList(),
    val visibleCount: Int = 0,
    val isFilterActive: Boolean = false,
    val counterLabel: String = "0 películas",
    val woodTextures: WoodTextures? = null,
    val activeOverlay: ActiveOverlay = ActiveOverlay.None,
    val shareTarget: SharePreviewTarget? = null,
    val userEmail: String = "",
    val userDisplayName: String = "",
    val isTmdbConfigured: Boolean = false,
    val isSyncing: Boolean = true,
    val syncStatus: String = "Sincronizando con Google…",
    val syncError: String? = null,
    val authorName: String = VhsCatalog.DEFAULT_AUTHOR,
    val cacheBytes: Long = 0L,
    val toastMessage: String? = null,
    val ownProfile: UserProfile? = null,
    val following: List<FriendEntry> = emptyList(),
    val incomingRequests: List<FriendRequest> = emptyList(),
    val visitingProfile: UserProfile? = null,
    val isLoadingFriend: Boolean = false,
    val commonTitlesCount: Int = 0,
    val appLanguage: AppLanguage = AppLanguage.AUTO,
    val availableUpdate: AppUpdateInfo? = null,
    val updateDownloadProgress: Float? = null,
    val trophies: List<TrophyProgress> = emptyList(),
    val trophyPlacements: Map<String, TrophyPlacement> = emptyMap(),
    val selectedSceneId: String = com.example.model.SceneCatalog.ID_VIDEOCLUB,
    val previewSceneId: String? = null,
    val isCreator: Boolean = false,
    val hasProScenesAccess: Boolean = false,
) {
    val isVisiting: Boolean get() = visitingProfile != null
    val effectiveSceneId: String
        get() = previewSceneId
            ?: if (hasProScenesAccess || selectedSceneId == com.example.model.SceneCatalog.ID_VIDEOCLUB) selectedSceneId
            else com.example.model.SceneCatalog.ID_VIDEOCLUB
}

class CinemAppViewModel(
    private val appContext: Context,
    val storage: FilmStorage,
    val tmdb: TmdbClient,
    val artEngine: VhsArtEngine,
    val shareGen: ShareImageGenerator,
    private val firestoreRepo: FirestoreFilmRepository,
    private val socialRepo: SocialRepository,
    val currentUserId: String,
    val userDisplayName: String?,
    val userEmail: String?,
) : ViewModel() {

    private val spineMemCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        minOf(36 * 1024, (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt().coerceAtLeast(8 * 1024))
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }
    private val _spineVersion = MutableStateFlow(0)
    val spineVersion: StateFlow<Int> = _spineVersion.asStateFlow()

    private val initialAuthor = userDisplayName?.takeIf { it.isNotBlank() }
        ?: "cinéfilo"

    private val _uiState = MutableStateFlow(
        CinemAppUiState(
            sortOrder = storage.sortOrder,
            yearFilter = storage.yearFilter,
            genreFilter = storage.genreFilter,
            pendingOnly = storage.pendingOnly,
            showFiveStarStickers = storage.showFiveStarStickers,
            userEmail = userEmail.orEmpty(),
            userDisplayName = userDisplayName.orEmpty(),
            isTmdbConfigured = storage.tmdbKey.isNotBlank(),
            authorName = initialAuthor,
            appLanguage = AppLanguage.fromCode(storage.appLanguageCode),
            trophyPlacements = storage.loadTrophyPlacements(),
            selectedSceneId = storage.selectedSceneId,
            isCreator = com.example.model.SceneCatalog.isCreatorEmail(userEmail),
            hasProScenesAccess = com.example.model.SceneCatalog.isCreatorEmail(userEmail),
        )
    )
    val uiState: StateFlow<CinemAppUiState> = _uiState.asStateFlow()

    private var scenePreviewJob: Job? = null

    private var observeJob: Job? = null
    private var enrichJob: Job? = null
    private var profileJob: Job? = null
    private var followingJob: Job? = null
    private var requestsJob: Job? = null
    private var initialMigrationChecked = false
    private var initialEnrichStarted = false
    private var profileEnsured = false

    init {
        boot()
    }

    private fun boot() {
        // Generate/load wood textures off UI thread
        viewModelScope.launch {
            val wood = artEngine.ensureWoodTextures()
            _uiState.update { it.copy(woodTextures = wood) }
        }
        refreshCacheSize()
        startCloudObservation()
        startSocialObservation()
        checkForUpdates(manual = false)
        refreshSupporterStatus(showFeedback = false)
    }

    fun refreshSupporterStatus(showFeedback: Boolean = true) {
        val email = userEmail?.trim()?.lowercase().orEmpty()
        if (email.isEmpty()) return
        if (com.example.model.SceneCatalog.isCreatorEmail(email)) {
            _uiState.update { it.copy(isCreator = true, hasProScenesAccess = true) }
            return
        }
        viewModelScope.launch {
            val unlocked = withContext(Dispatchers.IO) {
                runCatching {
                    val encoded = java.net.URLEncoder.encode(email, "UTF-8")
                    val conn = java.net.URL("${com.example.model.SceneCatalog.SUPPORTER_STATUS_URL}?email=$encoded")
                        .openConnection() as java.net.HttpURLConnection
                    conn.connectTimeout = 8000
                    conn.readTimeout = 8000
                    conn.setRequestProperty("Accept", "application/json")
                    try {
                        if (conn.responseCode != 200) return@runCatching false
                        val txt = conn.inputStream.bufferedReader().use { it.readText() }
                        org.json.JSONObject(txt).optBoolean("supporter", false)
                    } finally {
                        conn.disconnect()
                    }
                }.getOrDefault(false)
            }
            _uiState.update {
                it.copy(
                    hasProScenesAccess = it.isCreator || unlocked,
                    toastMessage = if (showFeedback) {
                        if (unlocked) "¡Gracias por tu apoyo! Escenarios desbloqueados"
                        else "Aún no aparece tu apoyo con este correo"
                    } else it.toastMessage,
                )
            }
        }
    }

    fun openScenes() {
        _uiState.update { it.copy(activeOverlay = ActiveOverlay.Scenes) }
    }

    fun selectScene(sceneId: String) {
        scenePreviewJob?.cancel()
        storage.selectedSceneId = sceneId
        val name = com.example.model.SceneCatalog.byId(sceneId).name
        _uiState.update {
            it.copy(
                selectedSceneId = sceneId,
                previewSceneId = null,
                toastMessage = "Escenario: $name",
            )
        }
    }

    fun previewScene(sceneId: String) {
        scenePreviewJob?.cancel()
        val name = com.example.model.SceneCatalog.byId(sceneId).name
        _uiState.update {
            it.copy(
                previewSceneId = sceneId,
                toastMessage = "Vista previa: $name (15s)",
            )
        }
        scenePreviewJob = viewModelScope.launch {
            delay(15_000L)
            _uiState.update { cur ->
                if (cur.previewSceneId == sceneId) cur.copy(previewSceneId = null) else cur
            }
        }
    }

    fun checkForUpdates(manual: Boolean = false) {
        viewModelScope.launch {
            val info = AppUpdater.checkForUpdate()
            if (info != null) {
                _uiState.update { it.copy(availableUpdate = info, updateDownloadProgress = null) }
            } else if (manual) {
                val s = stringsFor(_uiState.value.appLanguage)
                _uiState.update { it.copy(toastMessage = s.upToDateToast) }
            }
        }
    }

    fun dismissUpdatePrompt() {
        _uiState.update { it.copy(availableUpdate = null, updateDownloadProgress = null) }
    }

    fun setUpdateDownloadProgress(progress: Float?) {
        _uiState.update { it.copy(updateDownloadProgress = progress) }
    }

    fun setAppLanguage(lang: AppLanguage) {
        storage.appLanguageCode = lang.code
        _uiState.update { recomputeShelf(it.copy(appLanguage = lang)) }
    }

    private fun startSocialObservation() {
        profileJob?.cancel()
        profileJob = viewModelScope.launch {
            if (!profileEnsured) {
                profileEnsured = true
                val cur = _uiState.value.ownFilms
                val movies = cur.count { it.type == "movie" }
                val tvs = cur.count { it.type == "tv" }
                socialRepo.ensureOwnProfile(currentUserId, userDisplayName, movies, tvs)
            }
            socialRepo.observeOwnProfile(currentUserId).collect { prof ->
                if (prof != null) {
                    _uiState.update { st ->
                        val effectiveAuthor = resolveShareHandle(prof, userDisplayName)
                        st.copy(ownProfile = prof, authorName = effectiveAuthor)
                    }
                }
            }
        }
        followingJob?.cancel()
        followingJob = viewModelScope.launch {
            socialRepo.observeFollowing(currentUserId).collect { list ->
                _uiState.update { it.copy(following = list) }
            }
        }
        requestsJob?.cancel()
        requestsJob = viewModelScope.launch {
            socialRepo.observeIncomingRequests(currentUserId).collect { list ->
                _uiState.update { it.copy(incomingRequests = list) }
            }
        }
    }

    private fun startCloudObservation() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            firestoreRepo.observeFilms(currentUserId)
                .catch { throwable ->
                    if (throwable is CancellationException) throw throwable
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            syncStatus = "No se pudo sincronizar con Google",
                            syncError = if (BuildConfig.DEBUG) {
                                throwable.localizedMessage ?: "Error al sincronizar"
                            } else {
                                "No se pudo sincronizar con Google. Comprueba tu conexión."
                            },
                        )
                    }
                }
                .collect { cloudFilms ->
                    if (!initialMigrationChecked) {
                        initialMigrationChecked = true
                        if (cloudFilms.isEmpty() && !storage.isLocalMigrated(currentUserId)) {
                            val localFilms = storage.loadFilms()
                            storage.markLocalMigrated(currentUserId)
                            if (localFilms.isNotEmpty()) {
                                _uiState.update {
                                    it.copy(syncStatus = "Subiendo colección local a Google…")
                                }
                                val res = firestoreRepo.importMissingFilms(currentUserId, localFilms)
                                if (res.isSuccess) {
                                    _uiState.update {
                                        it.copy(toastMessage = "Colección migrada a tu cuenta de Google (${localFilms.size})")
                                    }
                                    return@collect
                                }
                            }
                        } else if (cloudFilms.isNotEmpty() && !storage.isLocalMigrated(currentUserId)) {
                            storage.markLocalMigrated(currentUserId)
                        }
                    }

                    val cleanedCount = withContext(Dispatchers.IO) { storage.pruneOrphanArt(cloudFilms) }
                    updateOwnFilmsState(
                        films = cloudFilms,
                        syncStatus = "Sincronizado con Google",
                    )
                    val moviesCount = cloudFilms.count { it.type == "movie" }
                    val tvCount = cloudFilms.count { it.type == "tv" }
                    val curProf = _uiState.value.ownProfile
                    if (curProf != null && (curProf.movieCount != moviesCount || curProf.tvCount != tvCount)) {
                        viewModelScope.launch {
                            socialRepo.syncFilmCounts(currentUserId, moviesCount, tvCount)
                        }
                    }
                    if (cleanedCount > 0) {
                        refreshCacheSize()
                    }
                    viewModelScope.launch(Dispatchers.IO) {
                        storage.saveFilms(cloudFilms, System.currentTimeMillis())
                    }

                    if (!initialEnrichStarted && storage.tmdbKey.isNotBlank()) {
                        initialEnrichStarted = true
                        launchEnrichMissing()
                    }
                }
        }
    }

    fun prepareForSignOut() {
        observeJob?.cancel()
        observeJob = null
        enrichJob?.cancel()
        enrichJob = null
        profileJob?.cancel()
        profileJob = null
        followingJob?.cancel()
        followingJob = null
        requestsJob?.cancel()
        requestsJob = null
        spineMemCache.evictAll()
        storage.clearLocalFilms()
    }

    fun retrySync() {
        _uiState.update { it.copy(isSyncing = true, syncError = null, syncStatus = "Sincronizando con Google…") }
        startCloudObservation()
    }

    fun getCachedSpineSync(film: Film): Bitmap? {
        val key = storage.spineKey(film)
        return spineMemCache.get(key)?.takeIf { !it.isRecycled }
    }

    suspend fun loadSpineBitmap(film: Film): Bitmap {
        val key = storage.spineKey(film)
        spineMemCache.get(key)?.takeIf { !it.isRecycled }?.let { return it }
        val res = artEngine.getOrGenerateSpineResult(film)
        if (res.isComplete && !res.bitmap.isRecycled) {
            spineMemCache.put(key, res.bitmap)
        }
        return res.bitmap
    }

    private fun evictMemorySpineFor(filmId: String) {
        val prefix = "s_${filmId.replace("[^a-zA-Z0-9_-]".toRegex(), "_")}_"
        spineMemCache.snapshot().keys.filter { it.startsWith(prefix) }.forEach { spineMemCache.remove(it) }
    }

    private fun updateOwnFilmsState(films: List<Film>, syncStatus: String? = null) {
        _uiState.update { st ->
            val nextOwn = films
            if (st.isVisiting) {
                st.copy(
                    ownFilms = nextOwn,
                    isSyncing = false,
                    syncError = null,
                    syncStatus = syncStatus ?: st.syncStatus,
                    commonTitlesCount = computeCommonCount(nextOwn, st.allFilms),
                )
            } else {
                recomputeShelf(
                    st.copy(
                        ownFilms = nextOwn,
                        allFilms = nextOwn,
                        isSyncing = false,
                        syncError = null,
                        syncStatus = syncStatus ?: st.syncStatus,
                    )
                )
            }
        }
    }

    private fun recomputeShelf(st: CinemAppUiState): CinemAppUiState {
        var yf = st.yearFilter
        if (yf != "all" && yf != "none" && st.allFilms.none { it.type == st.tab && it.watchedYear == yf }) {
            yf = "all"
            if (!st.isVisiting) storage.yearFilter = yf
        }
        var gf = st.genreFilter
        if (gf != null && st.allFilms.none { it.type == st.tab && it.genres.contains(gf) }) {
            gf = null
            if (!st.isVisiting) storage.genreFilter = null
        }

        val filtered = st.allFilms.filter { f ->
            if (f.type != st.tab) return@filter false
            if (st.pendingOnly && !f.isPending) return@filter false
            if (gf != null && !f.genres.contains(gf)) return@filter false
            when (yf) {
                "all" -> true
                "none" -> f.watched.isNullOrBlank()
                else -> f.watchedYear == yf
            }
        }

        val comparator: Comparator<Film> = when (st.sortOrder) {
            SortOrder.ADDED -> compareBy<Film> { it.addedAt }
            SortOrder.WATCHED_DESC -> compareByDescending<Film> { it.watched.orEmpty() }.thenBy { it.addedAt }
            SortOrder.RATING_DESC -> compareByDescending<Film> { it.rating }.thenBy { it.addedAt }
            SortOrder.RATING_ASC -> compareBy<Film> { it.rating }.thenBy { it.addedAt }
            SortOrder.TITLE_AZ -> compareBy<Film> { VhsCatalog.normalizeText(it.title) }
            SortOrder.BY_GENRE -> compareBy<Film> { VhsCatalog.genreSectionName(it) }.thenBy { VhsCatalog.normalizeText(it.title) }
            SortOrder.MANUAL -> compareBy<Film> { it.pos }
        }

        val sortedList = filtered.sortedWith(comparator)
        val evaluatedTrophies = TrophyCatalog.evaluateAll(st.allFilms)
        val activeTrophies = if (st.isVisiting) {
            evaluatedTrophies.filter { it.unlocked }.map { it to TrophyPlacement(it.spec.id, visible = true, slotIndex = -1) }
        } else {
            evaluatedTrophies.filter { it.unlocked }.map { prog ->
                val pl = st.trophyPlacements[prog.spec.id] ?: TrophyPlacement(prog.spec.id, visible = true, slotIndex = -1)
                prog to pl
            }.filter { it.second.visible }
        }
        val rows = buildShelfRows(
            films = sortedList,
            placedTrophies = activeTrophies,
            tab = st.tab,
            sort = st.sortOrder,
            yf = yf,
            pendingOnly = st.pendingOnly,
            gf = gf,
            appLanguage = st.appLanguage,
        )

        val s = stringsFor(st.appLanguage)
        val count = sortedList.size
        val noun = if (st.tab == "movie") {
            if (count == 1) s.movieSingular else s.moviePlural
        } else {
            if (count == 1) s.tvSingular else s.tvPlural
        }

        val prefixParts = buildList {
            if (st.pendingOnly) add(s.pendingLabel)
            when (yf) {
                "none" -> add(s.noDate)
                "all" -> Unit
                else -> add(yf)
            }
            if (gf != null) add(VhsCatalog.genreName(gf))
            if (st.searchQuery.isNotBlank()) add("«${st.searchQuery.trim()}»")
        }
        val counterText = if (prefixParts.isEmpty()) {
            "$count $noun"
        } else {
            "${prefixParts.joinToString(" · ")} · $count $noun"
        }

        val filterOn = yf != "all" || gf != null || st.pendingOnly || st.searchQuery.isNotBlank()

        return st.copy(
            yearFilter = yf,
            genreFilter = gf,
            shelfRows = rows,
            visibleCount = count,
            counterLabel = counterText,
            isFilterActive = filterOn,
            trophies = evaluatedTrophies,
        )
    }

    private fun mergeFilmsAndTrophies(
        films: List<Film>,
        placedTrophies: List<Pair<TrophyProgress, TrophyPlacement>>,
    ): List<ShelfItem> {
        val result = films.map { ShelfItem.Tape(it) as ShelfItem }.toMutableList()
        if (placedTrophies.isEmpty()) return result

        val explicit = placedTrophies.filter { it.second.slotIndex >= 0 }.sortedBy { it.second.slotIndex }
        val auto = placedTrophies.filter { it.second.slotIndex < 0 }

        if (auto.isNotEmpty()) {
            val baseCount = result.size
            auto.forEachIndexed { idx, (prog, _) ->
                val targetIdx = if (baseCount == 0) {
                    result.size
                } else {
                    val step = (baseCount.toFloat() / (auto.size + 1f))
                    val rawPos = ((idx + 1) * step).toInt().coerceIn(0, result.size)
                    (rawPos + idx).coerceIn(0, result.size)
                }
                result.add(targetIdx, ShelfItem.Trophy(prog, targetIdx))
            }
        }

        for ((prog, pl) in explicit) {
            val clamped = pl.slotIndex.coerceIn(0, result.size)
            result.add(clamped, ShelfItem.Trophy(prog, clamped))
        }

        return result.mapIndexed { idx, item ->
            if (item is ShelfItem.Trophy) item.copy(linearIndex = idx) else item
        }
    }

    private fun buildShelfRows(
        films: List<Film>,
        placedTrophies: List<Pair<TrophyProgress, TrophyPlacement>>,
        tab: String,
        sort: SortOrder,
        yf: String,
        pendingOnly: Boolean,
        gf: Int?,
        appLanguage: AppLanguage,
    ): List<ShelfRow> {
        val rows = mutableListOf<ShelfRow>()
        val s = stringsFor(appLanguage)
        val baseTitle = when {
            pendingOnly -> s.pendingUpper
            gf != null -> VhsCatalog.genreName(gf).uppercase()
            tab == "movie" -> s.moviesUpper
            else -> s.seriesUpper
        }
        val yearSuffix = if (yf != "all" && yf != "none") " $yf" else ""

        if (sort == SortOrder.BY_GENRE && films.isNotEmpty()) {
            val grouped = linkedMapOf<String, MutableList<Film>>()
            for (f in films) {
                val sec = VhsCatalog.genreSectionName(f)
                grouped.getOrPut(sec) { mutableListOf() }.add(f)
            }
            val sectionNames = grouped.keys.sortedWith(compareBy<String> { it == "SIN GÉNERO" }.thenBy { it })
            for (sec in sectionNames) {
                val secFilms = grouped[sec] ?: continue
                var rw = mutableListOf<ShelfItem>()
                var sum = 0f
                var subIndex = 1
                for (f in secFilms) {
                    val tl = VhsCatalog.tiltOf(f)
                    val w = VhsCatalog.spineWidth(f) + 1.6f + (tl?.extraWidth ?: 0f)
                    if (sum + w > 636f && rw.isNotEmpty()) {
                        val lbl = if (subIndex == 1) sec else "$sec · ${subIndex.toString().padStart(2, '0')}"
                        rows.add(ShelfRow(lbl, rw))
                        rw = mutableListOf()
                        sum = 0f
                        subIndex++
                    }
                    rw.add(ShelfItem.Tape(f))
                    sum += w
                }
                if (rw.isNotEmpty()) {
                    val lbl = if (subIndex == 1) sec else "$sec · ${subIndex.toString().padStart(2, '0')}"
                    rows.add(ShelfRow(lbl, rw))
                }
            }
            if (placedTrophies.isNotEmpty()) {
                val trophyItems = placedTrophies.mapIndexed { idx, (prog, _) -> ShelfItem.Trophy(prog, idx) }
                rows.add(ShelfRow("TROFEOS", trophyItems))
            }
        } else {
            val merged = mergeFilmsAndTrophies(films, placedTrophies)
            var rw = mutableListOf<ShelfItem>()
            var sum = 0f
            for (item in merged) {
                val w = when (item) {
                    is ShelfItem.Tape -> {
                        val tl = VhsCatalog.tiltOf(item.film)
                        VhsCatalog.spineWidth(item.film) + 1.6f + (tl?.extraWidth ?: 0f)
                    }
                    is ShelfItem.Trophy -> item.progress.spec.widthUnits + 10f
                }
                if (sum + w > 636f && rw.isNotEmpty()) {
                    val idx = rows.size + 1
                    rows.add(ShelfRow("$baseTitle$yearSuffix · ${idx.toString().padStart(2, '0')}", rw))
                    rw = mutableListOf()
                    sum = 0f
                }
                rw.add(item)
                sum += w
            }
            if (rw.isNotEmpty()) {
                val idx = rows.size + 1
                rows.add(ShelfRow("$baseTitle$yearSuffix · ${idx.toString().padStart(2, '0')}", rw))
            }
        }

        while (rows.size < 4) {
            val idx = rows.size + 1
            rows.add(ShelfRow("$baseTitle$yearSuffix · ${idx.toString().padStart(2, '0')}", emptyList()))
        }
        return rows
    }

    /* ---------- Trophies & Achievements ---------- */

    fun openTrophies() {
        _uiState.update { it.copy(activeOverlay = ActiveOverlay.Trophies) }
    }

    fun openTrophyDetail(trophyId: String) {
        _uiState.update { it.copy(activeOverlay = ActiveOverlay.TrophyDetail(trophyId)) }
    }

    fun setTrophyVisible(trophyId: String, visible: Boolean) {
        if (_uiState.value.isVisiting) return
        _uiState.update { st ->
            val cur = st.trophyPlacements[trophyId] ?: TrophyPlacement(trophyId)
            val updated = st.trophyPlacements + (trophyId to cur.copy(visible = visible))
            storage.saveTrophyPlacements(updated)
            recomputeShelf(st.copy(trophyPlacements = updated))
        }
    }

    fun moveTrophyBy(trophyId: String, delta: Int) {
        if (_uiState.value.isVisiting) return
        _uiState.update { st ->
            val allItems = st.shelfRows.flatMap { it.items }
            val currentIdx = allItems.indexOfFirst { it is ShelfItem.Trophy && it.progress.spec.id == trophyId }
            val baseIdx = if (currentIdx >= 0) currentIdx else 0
            val maxSlot = allItems.size.coerceAtLeast(1)
            val nextSlot = (baseIdx + delta).coerceIn(0, maxSlot)
            val cur = st.trophyPlacements[trophyId] ?: TrophyPlacement(trophyId, visible = true)
            val updated = st.trophyPlacements + (trophyId to cur.copy(visible = true, slotIndex = nextSlot))
            storage.saveTrophyPlacements(updated)
            recomputeShelf(st.copy(trophyPlacements = updated))
        }
    }

    fun resetTrophyPosition(trophyId: String) {
        if (_uiState.value.isVisiting) return
        _uiState.update { st ->
            val cur = st.trophyPlacements[trophyId] ?: TrophyPlacement(trophyId, visible = true)
            val updated = st.trophyPlacements + (trophyId to cur.copy(visible = true, slotIndex = -1))
            storage.saveTrophyPlacements(updated)
            recomputeShelf(st.copy(trophyPlacements = updated))
        }
    }

    /* ---------- Filters, Sort & Search ---------- */

    fun setTab(tab: String) {
        _uiState.update { recomputeShelf(it.copy(tab = tab)) }
    }

    fun setSortOrder(order: SortOrder) {
        storage.sortOrder = order
        _uiState.update { recomputeShelf(it.copy(sortOrder = order)) }
    }

    fun setYearFilter(year: String) {
        if (!_uiState.value.isVisiting) storage.yearFilter = year
        _uiState.update { recomputeShelf(it.copy(yearFilter = year)) }
    }

    fun setGenreFilter(genreId: Int?) {
        if (!_uiState.value.isVisiting) storage.genreFilter = genreId
        _uiState.update { recomputeShelf(it.copy(genreFilter = genreId)) }
    }

    fun setPendingOnly(pending: Boolean) {
        if (!_uiState.value.isVisiting) storage.pendingOnly = pending
        _uiState.update { recomputeShelf(it.copy(pendingOnly = pending)) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { recomputeShelf(it.copy(searchQuery = query)) }
    }

    fun clearAllFilters() {
        if (!_uiState.value.isVisiting) {
            storage.yearFilter = "all"
            storage.genreFilter = null
            storage.pendingOnly = false
        }
        _uiState.update {
            recomputeShelf(it.copy(yearFilter = "all", genreFilter = null, pendingOnly = false, searchQuery = ""))
        }
    }

    fun toggleFiveStarStickers(enabled: Boolean) {
        storage.showFiveStarStickers = enabled
        _uiState.update { it.copy(showFiveStarStickers = enabled) }
    }

    fun matchesSearch(film: Film, query: String): Boolean {
        val q = VhsCatalog.normalizeText(query)
        if (q.isBlank()) return true
        if (VhsCatalog.normalizeText(film.title).contains(q)) return true
        if (film.year?.contains(q) == true) return true
        if (!film.director.isNullOrBlank() && VhsCatalog.normalizeText(film.director).contains(q)) return true
        if (film.cast.any { VhsCatalog.normalizeText(it).contains(q) }) return true
        if (VhsCatalog.normalizeText(film.review).contains(q)) return true
        if (film.genres.any { VhsCatalog.normalizeText(VhsCatalog.genreName(it)).contains(q) }) return true
        return false
    }

    fun findDuplicate(tmdbId: Int?, title: String, type: String): Film? {
        val normTitle = VhsCatalog.normalizeText(title)
        return _uiState.value.ownFilms.firstOrNull { existing ->
            if (tmdbId != null && existing.tmdbId != null && existing.tmdbId == tmdbId && existing.type == type) {
                true
            } else if (normTitle.isNotBlank() && existing.type == type) {
                VhsCatalog.normalizeText(existing.title) == normTitle
            } else {
                false
            }
        }
    }

    fun findOwnMatch(film: Film): Film? = findDuplicate(film.tmdbId, film.title, film.type)

    private fun computeCommonCount(mine: List<Film>, theirs: List<Film>): Int {
        if (mine.isEmpty() || theirs.isEmpty()) return 0
        val myTmdb = mine.mapNotNull { f -> f.tmdbId?.let { "${f.type}:$it" } }.toHashSet()
        val myTitles = mine.map { "${it.type}:${VhsCatalog.normalizeText(it.title)}" }.toHashSet()
        return theirs.count { f ->
            val byId = f.tmdbId != null && "${f.type}:${f.tmdbId}" in myTmdb
            val byTitle = "${f.type}:${VhsCatalog.normalizeText(f.title)}" in myTitles
            byId || byTitle
        }
    }

    /* ---------- Overlays ---------- */

    fun openFilmDetail(filmId: String) {
        _uiState.update { it.copy(activeOverlay = ActiveOverlay.FilmDetail(filmId)) }
    }

    fun openAddFilm() {
        _uiState.update { it.copy(activeOverlay = ActiveOverlay.AddFilm) }
    }

    fun openSettings() {
        refreshCacheSize()
        _uiState.update { it.copy(activeOverlay = ActiveOverlay.Settings) }
    }

    fun openProfile() {
        _uiState.update { it.copy(activeOverlay = ActiveOverlay.Profile) }
        if (_uiState.value.ownProfile == null) {
            viewModelScope.launch {
                val cur = _uiState.value.ownFilms
                socialRepo.ensureOwnProfile(
                    userId = currentUserId,
                    defaultDisplayName = userDisplayName,
                    movieCount = cur.count { it.type == "movie" },
                    tvCount = cur.count { it.type == "tv" },
                )
            }
        }
    }

    fun openYearStats() {
        val st = _uiState.value
        val currentYear = SimpleDateFormat("yyyy", Locale.US).format(Date())
        val availableYears = st.allFilms
            .filter { it.type == st.tab && it.watchedYear.length == 4 }
            .map { it.watchedYear }
            .distinct()
            .sortedDescending()
        val chosen = when {
            st.yearFilter.length == 4 -> st.yearFilter
            availableYears.contains(currentYear) -> currentYear
            availableYears.isNotEmpty() -> availableYears.first()
            else -> currentYear
        }
        _uiState.update { it.copy(activeOverlay = ActiveOverlay.YearStats(chosen)) }
    }

    fun selectStatsYear(year: String) {
        _uiState.update {
            if (it.activeOverlay is ActiveOverlay.YearStats) {
                it.copy(activeOverlay = ActiveOverlay.YearStats(year))
            } else it
        }
    }

    fun closeOverlay() {
        _uiState.update { it.copy(activeOverlay = ActiveOverlay.None) }
    }

    fun openReviewShare(film: Film) {
        _uiState.update { it.copy(shareTarget = SharePreviewTarget.FilmReview(film)) }
    }

    fun openYearCollageShare(yearLabel: String) {
        _uiState.update {
            it.copy(activeOverlay = ActiveOverlay.Wrapped(yearLabel))
        }
    }

    fun openWrapped(yearLabel: String) {
        _uiState.update {
            it.copy(activeOverlay = ActiveOverlay.Wrapped(yearLabel))
        }
    }

    /** Returns the active share signature (@handle of the currently signed-in account, or visited user when viewing a friend's review). */
    fun activeShareHandle(forVisitingIfActive: Boolean = true): String {
        val st = _uiState.value
        if (forVisitingIfActive && st.visitingProfile != null) {
            return resolveShareHandle(st.visitingProfile, st.visitingProfile.displayName)
        }
        return resolveShareHandle(st.ownProfile, userDisplayName)
    }

    /** Builds the smart deep-link URL for a specific film review in a user's profile. */
    fun buildReviewShareUrl(film: Film): String {
        val st = _uiState.value
        val ownerId = st.visitingProfile?.userId ?: currentUserId
        val base = storage.tmdbProxyUrl.ifBlank { "https://cinemapp-tmdb-proxy.alber102001.workers.dev" }
        val encodedTitle = Uri.encode(film.title)
        val handle = Uri.encode(activeShareHandle(forVisitingIfActive = true))
        val ratingStr = if (film.rating > 0f) String.format(Locale.US, "%.1f", film.rating) else ""
        return "$base/r/${Uri.encode(ownerId)}/${Uri.encode(film.id)}?t=$encodedTitle&u=$handle&r=$ratingStr"
    }

    /** Handles an incoming deep link (https://.../r/{uid}/{filmId} or cinemapp://review/{uid}/{filmId}). */
    fun handleDeepLink(uri: Uri?) {
        if (uri == null) return
        val segments = uri.pathSegments.orEmpty()
        var targetUid: String? = null
        var targetFilmId: String? = null
        if (uri.scheme.equals("cinemapp", ignoreCase = true) && uri.host.equals("review", ignoreCase = true)) {
            targetUid = segments.getOrNull(0)
            targetFilmId = segments.getOrNull(1)
        } else if (segments.size >= 3 && segments[0] == "r") {
            targetUid = segments[1]
            targetFilmId = segments[2]
        }
        val idPattern = Regex("^[a-zA-Z0-9_-]{1,128}$")
        val uid = targetUid?.trim()?.takeIf { idPattern.matches(it) } ?: return
        val fid = targetFilmId?.trim()?.takeIf { idPattern.matches(it) } ?: return

        if (uid == currentUserId) {
            val ownMatch = _uiState.value.ownFilms.firstOrNull { it.id == fid }
            if (ownMatch != null) {
                _uiState.update { st ->
                    recomputeShelf(
                        st.copy(
                            visitingProfile = null,
                            allFilms = st.ownFilms,
                            tab = ownMatch.type,
                            activeOverlay = ActiveOverlay.FilmDetail(ownMatch.id),
                        )
                    )
                }
            } else {
                // Own films might still be loading; open detail anyway once loaded
                _uiState.update { it.copy(activeOverlay = ActiveOverlay.FilmDetail(fid)) }
            }
        } else {
            visitFriend(targetUserId = uid, openFilmIdAfterLoad = fid)
        }
    }

    private fun resolveShareHandle(profile: UserProfile?, fallbackDisplay: String?): String {
        val h = profile?.handle?.trim().orEmpty()
        if (h.isNotBlank()) return "@$h"
        val dn = profile?.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: fallbackDisplay?.trim()?.takeIf { it.isNotBlank() }
            ?: "cinéfilo"
        return dn
    }

    fun closeSharePreview() {
        _uiState.update { it.copy(shareTarget = null) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    /* ---------- CRUD & Cache Management (Firestore-backed) ---------- */

    fun addFilm(
        type: String,
        title: String,
        year: String?,
        rating: Float,
        review: String,
        watched: String?,
        pending: Boolean,
        posterDataUrl: String?,
        tmdbDetails: TmdbDetailsResult?,
    ) {
        val now = System.currentTimeMillis()
        val id = "f" + now.toString(36) + (100..999).random().toString(36)
        val finalPending = pending
        val finalRating = if (finalPending) 0f else rating
        val finalWatched = if (finalPending) null else watched?.takeIf { it.isNotBlank() }

        val film = Film(
            id = id,
            type = type,
            title = title.trim(),
            year = year?.takeIf { it.isNotBlank() } ?: tmdbDetails?.year,
            rating = finalRating,
            review = review.trim(),
            watched = finalWatched,
            addedAt = now,
            pos = now,
            tmdbId = tmdbDetails?.tmdbId,
            mt = tmdbDetails?.mt,
            posterPath = tmdbDetails?.posterPath,
            poster = posterDataUrl,
            logoPath = tmdbDetails?.logoPath,
            director = tmdbDetails?.director,
            cast = tmdbDetails?.cast ?: emptyList(),
            genres = tmdbDetails?.genres ?: emptyList(),
            pending = finalPending,
            v = 1,
        )

        val updated = _uiState.value.ownFilms + film

        // Ensure newly added film is visible even if a different year/pending filter was active!
        val curState = _uiState.value
        val matchesCurYear = when (curState.yearFilter) {
            "all" -> true
            "none" -> film.watched.isNullOrBlank()
            else -> film.watchedYear == curState.yearFilter
        }
        var nextYearFilter = curState.yearFilter
        var nextPendingOnly = curState.pendingOnly
        if (!matchesCurYear) {
            nextYearFilter = "all"
            storage.yearFilter = "all"
        }
        if (curState.pendingOnly && !film.isPending) {
            nextPendingOnly = false
            storage.pendingOnly = false
        }

        _uiState.update { st ->
            recomputeShelf(
                st.copy(
                    ownFilms = updated,
                    allFilms = if (st.isVisiting) st.allFilms else updated,
                    tab = if (st.isVisiting) st.tab else film.type,
                    yearFilter = nextYearFilter,
                    pendingOnly = nextPendingOnly,
                    activeOverlay = ActiveOverlay.None,
                    syncStatus = "Guardando en Google…",
                    toastMessage = if (film.isPending) "Añadida a Pendientes (RESERVADA)" else "Cinta añadida",
                )
            )
        }

        viewModelScope.launch {
            val res = firestoreRepo.addFilm(currentUserId, film)
            if (res.isFailure) {
                _uiState.update {
                    it.copy(
                        syncStatus = "Error al guardar en Google",
                        toastMessage = "No se pudo guardar en tu cuenta de Google",
                    )
                }
            } else {
                _uiState.update { it.copy(syncStatus = "Sincronizado con Google") }
                if (tmdbDetails == null && storage.tmdbKey.isNotBlank()) {
                    enrichFilmNow(film.id)
                }
            }
        }
    }

    fun updateFilm(updatedFilm: Film, regenerateArt: Boolean = false) {
        val current = _uiState.value.ownFilms
        val old = current.firstOrNull { it.id == updatedFilm.id } ?: return
        val contentChanged = regenerateArt ||
            old.title != updatedFilm.title ||
            old.year != updatedFilm.year ||
            old.pending != updatedFilm.pending ||
            old.isPending != updatedFilm.isPending ||
            old.posterPath != updatedFilm.posterPath ||
            old.poster != updatedFilm.poster ||
            old.logoPath != updatedFilm.logoPath ||
            old.director != updatedFilm.director ||
            old.cast != updatedFilm.cast ||
            old.genres != updatedFilm.genres ||
            old.arch != updatedFilm.arch ||
            old.font != updatedFilm.font ||
            old.scheme != updatedFilm.scheme ||
            old.detail != updatedFilm.detail ||
            old.fx != updatedFilm.fx ||
            old.fy != updatedFilm.fy ||
            old.seed != updatedFilm.seed

        val finalFilm = if (contentChanged) {
            evictMemorySpineFor(updatedFilm.id)
            viewModelScope.launch(Dispatchers.IO) {
                storage.invalidateFilmArt(updatedFilm.id)
                refreshCacheSize()
            }
            updatedFilm.copy(v = maxOf(updatedFilm.v, old.v) + 1)
        } else {
            updatedFilm
        }

        val list = current.map { if (it.id == finalFilm.id) finalFilm else it }
        _uiState.update { st ->
            if (st.isVisiting) {
                st.copy(ownFilms = list, syncStatus = "Guardando en Google…")
            } else {
                recomputeShelf(st.copy(ownFilms = list, allFilms = list, syncStatus = "Guardando en Google…"))
            }
        }
        if (contentChanged) {
            _spineVersion.update { it + 1 }
        }

        viewModelScope.launch {
            val res = firestoreRepo.updateFilm(currentUserId, old, finalFilm)
            if (res.isFailure) {
                _uiState.update {
                    it.copy(
                        syncStatus = "Error al guardar en Google",
                        toastMessage = "No se pudo actualizar en tu cuenta de Google",
                    )
                }
            } else {
                _uiState.update { it.copy(syncStatus = "Sincronizado con Google") }
            }
        }
    }

    fun deleteFilm(filmId: String) {
        evictMemorySpineFor(filmId)
        viewModelScope.launch(Dispatchers.IO) {
            storage.invalidateFilmArt(filmId)
            refreshCacheSize()
        }
        val list = _uiState.value.ownFilms.filterNot { it.id == filmId }
        _uiState.update { st ->
            if (st.isVisiting) {
                st.copy(ownFilms = list, activeOverlay = ActiveOverlay.None, syncStatus = "Eliminando de Google…")
            } else {
                recomputeShelf(
                    st.copy(
                        ownFilms = list,
                        allFilms = list,
                        activeOverlay = ActiveOverlay.None,
                        syncStatus = "Eliminando de Google…",
                    )
                )
            }
        }
        viewModelScope.launch {
            val res = firestoreRepo.deleteFilm(currentUserId, filmId)
            if (res.isFailure) {
                _uiState.update {
                    it.copy(
                        syncStatus = "Error al eliminar de Google",
                        toastMessage = "No se pudo borrar en tu cuenta de Google",
                    )
                }
            } else {
                _uiState.update { it.copy(syncStatus = "Sincronizado con Google") }
            }
        }
    }

    fun moveFilm(filmId: String, direction: Int) {
        if (_uiState.value.isVisiting) return
        if (_uiState.value.sortOrder != SortOrder.MANUAL) {
            storage.sortOrder = SortOrder.MANUAL
            _uiState.update { recomputeShelf(it.copy(sortOrder = SortOrder.MANUAL)) }
        }
        val visibleOrdered = _uiState.value.shelfRows.flatMap { it.films }
        val idx = visibleOrdered.indexOfFirst { it.id == filmId }
        if (idx < 0) return
        val targetIdx = idx + direction
        if (targetIdx !in visibleOrdered.indices) return
        val f = visibleOrdered[idx]
        val o = visibleOrdered[targetIdx]
        val newFPos: Long
        val newOPos: Long
        if (f.pos != o.pos) {
            newFPos = o.pos
            newOPos = f.pos
        } else {
            val base = System.currentTimeMillis()
            if (direction < 0) {
                newFPos = base
                newOPos = base + 1L
            } else {
                newOPos = base
                newFPos = base + 1L
            }
        }
        val list = _uiState.value.ownFilms.map { item ->
            when (item.id) {
                f.id -> item.copy(pos = newFPos)
                o.id -> item.copy(pos = newOPos)
                else -> item
            }
        }
        _uiState.update { recomputeShelf(it.copy(ownFilms = list, allFilms = list, syncStatus = "Guardando orden…")) }
        viewModelScope.launch {
            val res = firestoreRepo.swapPositions(
                userId = currentUserId,
                firstId = f.id,
                firstNewPos = newFPos,
                secondId = o.id,
                secondNewPos = newOPos,
            )
            if (res.isFailure) {
                _uiState.update { it.copy(syncStatus = "Error al guardar orden") }
            } else {
                _uiState.update { it.copy(syncStatus = "Sincronizado con Google") }
            }
        }
    }

    suspend fun enrichFilmNow(filmId: String): Boolean {
        val key = storage.tmdbKey
        if (key.isBlank()) return false
        val current = _uiState.value.allFilms.firstOrNull { it.id == filmId } ?: return false
        val enriched = tmdb.enrichFilm(key, current) ?: return false
        updateFilm(enriched, regenerateArt = true)
        return true
    }

    private fun launchEnrichMissing() {
        val key = storage.tmdbKey
        if (key.isBlank()) return
        enrichJob?.cancel()
        enrichJob = viewModelScope.launch {
            val snapshotList = _uiState.value.allFilms
            var anyEnriched = false
            for (f in snapshotList) {
                if ((f.tmdbId != null && !f.posterPath.isNullOrBlank()) || f.enr == 1) continue
                val latest = _uiState.value.allFilms.firstOrNull { it.id == f.id } ?: continue
                if ((latest.tmdbId != null && !latest.posterPath.isNullOrBlank()) || latest.enr == 1) continue
                val enriched = tmdb.enrichFilm(key, latest)
                val currentAfterNet = _uiState.value.allFilms.firstOrNull { it.id == f.id } ?: continue
                if (enriched != null) {
                    val merged = currentAfterNet.copy(
                        tmdbId = enriched.tmdbId,
                        mt = enriched.mt,
                        posterPath = enriched.posterPath ?: currentAfterNet.posterPath,
                        logoPath = enriched.logoPath ?: currentAfterNet.logoPath,
                        director = enriched.director ?: currentAfterNet.director,
                        cast = enriched.cast.ifEmpty { currentAfterNet.cast },
                        genres = enriched.genres.ifEmpty { currentAfterNet.genres },
                        year = currentAfterNet.year ?: enriched.year,
                        v = currentAfterNet.v + 1,
                        enr = 1,
                    )
                    storage.invalidateFilmArt(f.id)
                    evictMemorySpineFor(f.id)
                    firestoreRepo.updateFilm(currentUserId, currentAfterNet, merged)
                    anyEnriched = true
                } else if (currentAfterNet.enr != 1) {
                    firestoreRepo.updateFilm(currentUserId, currentAfterNet, currentAfterNet.copy(enr = 1))
                }
                delay(300)
            }
            if (anyEnriched) {
                _spineVersion.update { it + 1 }
            }
            refreshCacheSize()
        }
    }

    fun clearAllCacheManually() {
        spineMemCache.evictAll()
        viewModelScope.launch(Dispatchers.IO) {
            storage.clearAllArtCache()
            refreshCacheSize()
        }
        _spineVersion.update { it + 1 }
        _uiState.update { it.copy(toastMessage = "Caché de lomos limpiada") }
    }

    fun refreshCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = storage.cacheSizeBytes()
            _uiState.update { it.copy(cacheBytes = bytes) }
        }
    }

    fun setAuthorName(name: String) {
        storage.authorName = name
        _uiState.update { it.copy(authorName = storage.authorName) }
    }

    /* ---------- Social: Profile, Friends, Requests & Visit Mode ---------- */

    fun addFriendFilmToPending(source: Film) {
        if (findOwnMatch(source) != null) {
            _uiState.update { it.copy(toastMessage = "Ya la tienes en tu colección") }
            return
        }
        val now = System.currentTimeMillis()
        val id = "f" + now.toString(36) + (100..999).random().toString(36)
        val copied = source.copy(
            id = id,
            rating = 0f,
            review = "",
            watched = null,
            addedAt = now,
            pos = now,
            pending = true,
            v = 1,
        )
        val updatedOwn = _uiState.value.ownFilms + copied
        _uiState.update { st ->
            st.copy(
                ownFilms = updatedOwn,
                commonTitlesCount = computeCommonCount(updatedOwn, st.allFilms),
                toastMessage = "Añadida a tus Pendientes (RESERVADA)",
            )
        }
        viewModelScope.launch {
            val res = firestoreRepo.addFilm(currentUserId, copied)
            if (res.isFailure) {
                _uiState.update { it.copy(toastMessage = "No se pudo guardar en tu cuenta") }
            }
        }
    }

    fun saveOwnProfile(
        handle: String,
        displayName: String,
        bio: String,
        avatarColor: Int,
        photoBase64: String?,
        isPublic: Boolean,
        onResult: (Result<UserProfile>) -> Unit,
    ) {
        val current = _uiState.value.ownProfile ?: UserProfile(
            userId = currentUserId,
            movieCount = _uiState.value.ownFilms.count { it.type == "movie" },
            tvCount = _uiState.value.ownFilms.count { it.type == "tv" },
        )
        val candidate = current.copy(
            handle = handle,
            displayName = displayName,
            bio = bio,
            avatarColor = avatarColor,
            photoBase64 = photoBase64,
            isPublic = isPublic,
        )
        viewModelScope.launch {
            val res = socialRepo.updateOwnProfile(candidate)
            res.onSuccess { updated ->
                _uiState.update { st ->
                    val effectiveAuthor = resolveShareHandle(updated, userDisplayName)
                    st.copy(ownProfile = updated, authorName = effectiveAuthor, toastMessage = "Perfil guardado")
                }
            }
            onResult(res)
        }
    }

    suspend fun searchUsers(query: String): Result<List<UserProfile>> =
        socialRepo.searchProfiles(query, currentUserId)

    suspend fun hasPendingRequestTo(targetId: String): Boolean =
        socialRepo.hasPendingRequestTo(currentUserId, targetId)

    fun followPublicUser(target: UserProfile, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val res = socialRepo.followPublicUser(currentUserId, target)
            if (res.isSuccess) {
                _uiState.update { it.copy(toastMessage = "Ahora sigues a @${target.handle}") }
            } else {
                _uiState.update { it.copy(toastMessage = "No se pudo seguir al usuario") }
            }
            onDone(res.isSuccess)
        }
    }

    fun unfollowUser(targetId: String, handle: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val res = socialRepo.unfollowUser(currentUserId, targetId)
            if (res.isSuccess) {
                _uiState.update { st ->
                    val exitVisit = st.visitingProfile?.userId == targetId
                    if (exitVisit) {
                        recomputeShelf(
                            st.copy(
                                visitingProfile = null,
                                allFilms = st.ownFilms,
                                commonTitlesCount = 0,
                                toastMessage = "Dejaste de seguir a @$handle",
                            )
                        )
                    } else {
                        st.copy(toastMessage = "Dejaste de seguir a @$handle")
                    }
                }
            }
            onDone(res.isSuccess)
        }
    }

    fun sendFriendRequest(target: UserProfile, onDone: (Boolean) -> Unit = {}) {
        val me = _uiState.value.ownProfile ?: return
        viewModelScope.launch {
            val res = socialRepo.sendFriendRequest(me, target.userId)
            if (res.isSuccess) {
                _uiState.update { it.copy(toastMessage = "Solicitud enviada a @${target.handle}") }
            } else {
                _uiState.update { it.copy(toastMessage = "No se pudo enviar la solicitud") }
            }
            onDone(res.isSuccess)
        }
    }

    fun cancelFriendRequest(targetId: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val res = socialRepo.cancelFriendRequest(currentUserId, targetId)
            if (res.isSuccess) {
                _uiState.update { it.copy(toastMessage = "Solicitud cancelada") }
            }
            onDone(res.isSuccess)
        }
    }

    fun acceptFriendRequest(req: FriendRequest) {
        val me = _uiState.value.ownProfile ?: return
        viewModelScope.launch {
            val res = socialRepo.acceptFriendRequest(me, req)
            if (res.isSuccess) {
                _uiState.update { it.copy(toastMessage = "@${req.handle} ahora puede ver tu videoteca") }
            } else {
                _uiState.update { it.copy(toastMessage = "No se pudo aceptar la solicitud") }
            }
        }
    }

    fun rejectFriendRequest(req: FriendRequest) {
        viewModelScope.launch {
            val res = socialRepo.rejectFriendRequest(currentUserId, req.requesterId)
            if (res.isSuccess) {
                _uiState.update { it.copy(toastMessage = "Solicitud rechazada") }
            }
        }
    }

    fun visitFriend(
        targetUserId: String,
        fallbackName: String = "",
        fallbackHandle: String = "",
        openFilmIdAfterLoad: String? = null,
    ) {
        _uiState.update { it.copy(isLoadingFriend = true) }
        viewModelScope.launch {
            val profile = socialRepo.getProfile(targetUserId) ?: UserProfile(
                userId = targetUserId,
                handle = fallbackHandle.ifBlank { "amigo" },
                displayName = fallbackName.ifBlank { "Amigo" },
            )
            val filmsRes = socialRepo.loadFriendFilms(targetUserId)
            if (filmsRes.isSuccess) {
                val friendFilms = filmsRes.getOrThrow()
                val targetFilm = openFilmIdAfterLoad?.let { fid -> friendFilms.firstOrNull { it.id == fid } }
                _uiState.update { st ->
                    recomputeShelf(
                        st.copy(
                            visitingProfile = profile,
                            allFilms = friendFilms,
                            tab = targetFilm?.type ?: st.tab,
                            commonTitlesCount = computeCommonCount(st.ownFilms, friendFilms),
                            activeOverlay = if (targetFilm != null) {
                                ActiveOverlay.FilmDetail(targetFilm.id)
                            } else {
                                ActiveOverlay.None
                            },
                            isLoadingFriend = false,
                            yearFilter = "all",
                            genreFilter = null,
                            pendingOnly = false,
                            searchQuery = "",
                            toastMessage = if (openFilmIdAfterLoad != null && targetFilm == null) {
                                "No se encontró esa reseña en el perfil de @${profile.handle}"
                            } else {
                                st.toastMessage
                            },
                        )
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoadingFriend = false,
                        toastMessage = "Esta videoteca es privada o no está disponible",
                    )
                }
            }
        }
    }

    fun exitVisitMode() {
        _uiState.update { st ->
            recomputeShelf(
                st.copy(
                    visitingProfile = null,
                    allFilms = st.ownFilms,
                    commonTitlesCount = 0,
                    activeOverlay = ActiveOverlay.None,
                    yearFilter = storage.yearFilter,
                    genreFilter = storage.genreFilter,
                    pendingOnly = storage.pendingOnly,
                    searchQuery = "",
                )
            )
        }
    }

    /* ---------- Export / Import JSON & Share / Save PNG ---------- */

    fun buildExportJson(): String {
        val arr = JSONArray()
        _uiState.value.ownFilms.forEach { arr.put(it.toJson(stripPosterIfPathExists = false)) }
        return arr.toString()
    }

    fun importJson(rawText: String, onDone: (Int?) -> Unit) {
        viewModelScope.launch {
            val imported: List<Film>? = withContext(Dispatchers.Default) {
                runCatching<List<Film>?> {
                    val trimmed = rawText.trim()
                    val arr = if (trimmed.startsWith("[")) {
                        JSONArray(trimmed)
                    } else {
                        JSONObject(trimmed).optJSONArray("films") ?: return@runCatching null
                    }
                    if (arr.length() == 0) return@runCatching null
                    val limit = minOf(arr.length(), 5000)
                    buildList<Film> {
                        for (i in 0 until limit) {
                            val obj = arr.optJSONObject(i) ?: continue
                            add(Film.fromJson(obj))
                        }
                    }.takeIf { it.isNotEmpty() }
                }.getOrNull()
            }
            if (imported == null) {
                onDone(null)
                return@launch
            }
            val existingIds = _uiState.value.ownFilms.map { it.id }
            _uiState.update { it.copy(syncStatus = "Importando a Google…") }
            val res = firestoreRepo.replaceAllFilms(currentUserId, existingIds, imported)
            if (res.isSuccess) {
                spineMemCache.evictAll()
                _spineVersion.update { it + 1 }
                storage.markLocalMigrated(currentUserId)
                _uiState.update {
                    it.copy(
                        syncStatus = "Sincronizado con Google",
                        toastMessage = "Importados ${imported.size} títulos en tu cuenta",
                    )
                }
                onDone(imported.size)
            } else {
                _uiState.update {
                    it.copy(
                        syncStatus = "Error al importar en Google",
                        toastMessage = "No se pudo subir la copia importada",
                    )
                }
                onDone(null)
            }
        }
    }

    suspend fun shareBitmap(bitmap: Bitmap, filename: String, shareText: String? = null): Intent? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(appContext.cacheDir, "shared").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, filename)
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri: Uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                if (!shareText.isNullOrBlank()) {
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }.getOrNull()
    }

    suspend fun createInstagramStoryIntent(bitmap: Bitmap, filename: String, attributionUrl: String? = null): Intent? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(appContext.cacheDir, "shared").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                val file = File(dir, filename)
                FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                val uri: Uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
                appContext.grantUriPermission("com.instagram.android", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                Intent("com.instagram.share.ADD_TO_STORY").apply {
                    setDataAndType(uri, "image/png")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if (!attributionUrl.isNullOrBlank()) {
                        putExtra("content_url", attributionUrl)
                    }
                }
            }.getOrNull()
        }

    suspend fun saveBitmapToGallery(bitmap: Bitmap, filename: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = appContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/CinemApp")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            true
        }.getOrDefault(false)
    }

    companion object {
        fun provideFactory(
            appContext: Context,
            userId: String,
            userDisplayName: String?,
            userEmail: String?,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val ctx = appContext.applicationContext
                val storage = FilmStorage(ctx)
                val tmdb = TmdbClient(storage)
                val artEngine = VhsArtEngine(ctx, storage, tmdb)
                val shareGen = ShareImageGenerator(ctx, tmdb)
                val repo = FirestoreFilmRepository(ctx)
                val socialRepo = SocialRepository(ctx)
                CinemAppViewModel(
                    appContext = ctx,
                    storage = storage,
                    tmdb = tmdb,
                    artEngine = artEngine,
                    shareGen = shareGen,
                    firestoreRepo = repo,
                    socialRepo = socialRepo,
                    currentUserId = userId,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                )
            }
        }

        fun todayIsoDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
}
