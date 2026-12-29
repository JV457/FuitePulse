package com.fuitepulse.android.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fuitepulse.android.BuildConfig
import com.fuitepulse.android.FuitePulseApp
import com.fuitepulse.android.data.AppUpdater
import com.fuitepulse.android.data.BreachItem
import com.fuitepulse.android.data.BreachRepository
import com.fuitepulse.android.data.BreachSeverity
import com.fuitepulse.android.data.BreachSources
import com.fuitepulse.android.data.FrenchTranslator
import com.fuitepulse.android.data.HistoricalBreaches
import com.fuitepulse.android.data.PreferencesStore
import com.fuitepulse.android.data.SourceCategory
import com.fuitepulse.android.data.SourceStatus
import com.fuitepulse.android.data.UpdateCheckResult
import com.fuitepulse.android.data.UpdateInfo
import com.fuitepulse.android.data.UpdateInstallResult
import com.fuitepulse.android.worker.BreachCheckWorker
import com.fuitepulse.android.worker.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

enum class TimelineEra(val label: String, val startYear: Int, val endYear: Int) {
    ALL("1971–2026", 1970, 2026),
    Y2026("2026", 2026, 2026),
    Y2025("2025", 2025, 2025),
    Y2024("2024", 2024, 2024),
    Y2020_2023("2020–2023", 2020, 2023),
    Y2010_2019("2010–2019", 2010, 2019),
    Y2000_2009("2000–2009", 2000, 2009),
    PIONEERS("1971–1999", 1970, 1999)
}

data class FuitePulseUiState(
    val liveItems: List<BreachItem> = emptyList(),
    val archiveItems: List<BreachItem> = HistoricalBreaches.all,
    val statuses: Map<String, SourceStatus> = emptyMap(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isTranslating: Boolean = false,
    val offlineTranslatorReady: Boolean = false,
    val lastUpdatedMillis: Long = 0L,
    val searchQuery: String = "",
    val selectedCategory: SourceCategory? = null,
    val onlyDirectBreaches: Boolean = false,
    // Chronologie 1971 → 2026
    val timelineSearchQuery: String = "",
    val selectedEra: TimelineEra = TimelineEra.ALL,
    val timelineOldestFirst: Boolean = false,
    // Page d'actualité native (sans renvoi externe)
    val openArticleId: String? = null,
    val articleBodiesFr: Map<String, String> = emptyMap(),
    val loadingArticleId: String? = null,
    // Préférences
    val disabledSourceIds: Set<String> = emptySet(),
    val watchlist: List<String> = emptyList(),
    val backgroundMonitoring: Boolean = true,
    val nextRefreshSeconds: Int = 90,
    val resolvedImages: Map<String, String> = emptyMap(),
    // Mise à jour automatique APK (GitHub Releases + vérification signature)
    val autoUpdateCheck: Boolean = true,
    val availableUpdate: UpdateInfo? = null,
    val isCheckingUpdate: Boolean = false,
    val isDownloadingUpdate: Boolean = false,
    val updateDownloadProgress: Int = 0,
    val updateStatusMessage: String? = null,
    val downloadedApkPath: String? = null
) {
    val activeSourcesCount: Int
        get() = BreachSources.all.count { it.id !in disabledSourceIds }

    val healthySourcesCount: Int
        get() = statuses.values.count { it.ok }

    val openArticle: BreachItem?
        get() {
            val id = openArticleId ?: return null
            return liveItems.firstOrNull { it.id == id }
                ?: archiveItems.firstOrNull { it.id == id }
        }

    val filteredLiveItems: List<BreachItem>
        get() {
            val q = searchQuery.trim().lowercase(Locale.ROOT)
            return liveItems.filter { item ->
                if (item.sourceId in disabledSourceIds) return@filter false
                if (onlyDirectBreaches && !item.isDirectBreach) return@filter false
                if (selectedCategory != null && item.category != selectedCategory) return@filter false
                if (q.isNotBlank() && !matchesQuery(item, q)) return@filter false
                true
            }.distinctBy { it.id }
        }

    val filteredArchiveItems: List<BreachItem>
        get() {
            val q = timelineSearchQuery.trim().lowercase(Locale.ROOT)
            val filtered = archiveItems.filter { item ->
                if (item.sourceId != "archives_histoire" && item.sourceId in disabledSourceIds) return@filter false
                val year = extractYearUtc(item.breachDateMillis)
                if (year < selectedEra.startYear || year > selectedEra.endYear) return@filter false
                if (q.isNotBlank() && !matchesQuery(item, q)) return@filter false
                true
            }.distinctBy { it.id }
            return if (timelineOldestFirst) {
                filtered.sortedBy { it.breachDateMillis }
            } else {
                filtered.sortedByDescending { it.breachDateMillis }
            }
        }

    private fun matchesQuery(item: BreachItem, q: String): Boolean {
        val year = extractYearUtc(item.breachDateMillis).toString()
        val hay = buildString {
            append(year)
            append(' ')
            append(item.title)
            append(' ')
            append(item.summary)
            append(' ')
            append(item.originalTitle.orEmpty())
            append(' ')
            append(item.sourceName)
            append(' ')
            append(item.dataClasses.joinToString(" "))
            append(' ')
            append(item.countryOrTag.orEmpty())
        }.lowercase(Locale.ROOT)
        return hay.contains(q)
    }
}

fun extractYearUtc(millis: Long): Int {
    if (millis <= 0L) return 2026
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    cal.timeInMillis = millis
    return cal.get(Calendar.YEAR)
}

class FuitePulseViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = BreachRepository()
    private val updater = AppUpdater()
    private val prefs = PreferencesStore(application)
    private val translator: FrenchTranslator =
        (application as? FuitePulseApp)?.translator ?: FrenchTranslator(application)

    private val ogRequested = ConcurrentHashMap.newKeySet<String>()
    private val translationRequested = ConcurrentHashMap.newKeySet<String>()

    private val _uiState = MutableStateFlow(
        FuitePulseUiState(
            disabledSourceIds = prefs.getDisabledSourceIds(),
            watchlist = prefs.getWatchlist(),
            backgroundMonitoring = prefs.isBackgroundMonitoringEnabled(),
            onlyDirectBreaches = prefs.isOnlyDirectBreaches(),
            autoUpdateCheck = prefs.isAutoUpdateCheckEnabled(),
            offlineTranslatorReady = translator.isOfflineModelReady()
        )
    )
    val uiState: StateFlow<FuitePulseUiState> = _uiState.asStateFlow()

    init {
        BreachSources.init(application)
        viewModelScope.launch {
            val (cached, cachedTime) = withContext(Dispatchers.IO) {
                prefs.loadCachedItems()
            }
            if (cached.isNotEmpty()) {
                _uiState.update {
                    it.copy(
                        liveItems = cached,
                        archiveItems = (HistoricalBreaches.all + cached)
                            .distinctBy { b -> b.id }
                            .sortedByDescending { b -> b.breachDateMillis },
                        lastUpdatedMillis = cachedTime,
                        isLoading = false
                    )
                }
                translateBatch(cached.take(16))
            }
            refresh(silent = false)
        }
        if (prefs.isAutoUpdateCheckEnabled()) {
            checkForAppUpdate(manual = false)
        }
        startLiveTicker()
    }

    private fun startLiveTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val ready = translator.isOfflineModelReady()
                val next = _uiState.value.nextRefreshSeconds - 1
                if (next <= 0) {
                    _uiState.update {
                        it.copy(
                            nextRefreshSeconds = LIVE_REFRESH_INTERVAL_SEC,
                            offlineTranslatorReady = ready
                        )
                    }
                    refresh(silent = true)
                } else {
                    _uiState.update {
                        it.copy(
                            nextRefreshSeconds = next,
                            offlineTranslatorReady = ready
                        )
                    }
                }
            }
        }
    }

    fun refresh(silent: Boolean = false) {
        viewModelScope.launch {
            try {
            _uiState.update {
                it.copy(
                    isLoading = !silent && it.liveItems.isEmpty(),
                    isRefreshing = true
                )
            }
            val result = repo.fetchAll(_uiState.value.disabledSourceIds)
            val seen = withContext(Dispatchers.IO) { prefs.getSeenIds() }

            val existingTranslated = (_uiState.value.liveItems + _uiState.value.archiveItems)
                .filter { it.isTranslated }
                .associateBy { it.id }

            fun reuseTranslation(item: BreachItem): BreachItem {
                val prev = existingTranslated[item.id] ?: return item
                return item.copy(
                    title = prev.title,
                    summary = prev.summary,
                    dataClasses = prev.dataClasses,
                    needsTranslation = false,
                    isTranslated = true,
                    originalTitle = prev.originalTitle,
                    originalSummary = prev.originalSummary
                )
            }

            val mergedLive = result.liveItems.map(::reuseTranslation)
            val headTranslated = translateListNow(mergedLive.take(12))
            val combinedLive = headTranslated + mergedLive.drop(12)

            val liveById = combinedLive.associateBy { it.id }
            val combinedArchive = result.archiveItems.map { item ->
                liveById[item.id] ?: reuseTranslation(item)
            }

            if (combinedLive.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    prefs.saveCachedItems(combinedLive)
                    if (seen.isEmpty()) {
                        prefs.markSeenIds(combinedLive.map { it.id })
                    } else {
                        val fresh = combinedLive.filter { it.id !in seen }
                        if (silent && fresh.isNotEmpty()) {
                            val wl = _uiState.value.watchlist
                            fresh.filter { item ->
                                findWatchlistMatch(item, wl) != null ||
                                    (item.isDirectBreach && item.severity.priority >= BreachSeverity.HIGH.priority)
                            }.take(2).forEach { item ->
                                val frItem = translator.translateBreach(item)
                                NotificationHelper.notifyBreach(
                                    getApplication(),
                                    frItem,
                                    findWatchlistMatch(frItem, wl)
                                )
                            }
                        }
                        if (fresh.isNotEmpty()) {
                            prefs.markSeenIds(fresh.map { it.id })
                        }
                    }
                }
            }

            _uiState.update { state ->
                state.copy(
                    liveItems = if (combinedLive.isNotEmpty()) combinedLive else state.liveItems,
                    archiveItems = if (combinedArchive.isNotEmpty()) combinedArchive else state.archiveItems,
                    statuses = result.statuses,
                    isLoading = false,
                    isRefreshing = false,
                    offlineTranslatorReady = translator.isOfflineModelReady(),
                    lastUpdatedMillis = if (combinedLive.isNotEmpty()) result.fetchedAtMillis else state.lastUpdatedMillis,
                    nextRefreshSeconds = LIVE_REFRESH_INTERVAL_SEC
                )
            }

            enrichMissingImages(combinedLive.take(18))
            translateBatch(combinedLive.drop(12).take(30))
            } catch (_: Throwable) {
                _uiState.update { it.copy(isLoading = false, isRefreshing = false, isTranslating = false) }
            }
        }
    }

    /**
     * Ouvre une vraie page d'actualité intégrée dans l'application (sans jamais ouvrir un site externe),
     * extrait l'article complet si disponible et le traduit intégralement en français.
     */
    fun openNewsPage(item: BreachItem) {
        _uiState.update { it.copy(openArticleId = item.id) }
        requestOgImageIfNeeded(item)
        requestTranslationIfNeeded(item)

        if (_uiState.value.articleBodiesFr.containsKey(item.id)) return

        viewModelScope.launch {
            _uiState.update { it.copy(loadingArticleId = item.id) }

            // 1. S'assurer que l'item lui-même est traduit
            val translatedItem = if (item.needsTranslation && !item.isTranslated) {
                translator.translateBreach(item).also { tr ->
                    applyTranslatedItem(tr)
                }
            } else {
                item
            }

            // 2. Récupérer le corps complet (soit intégré pour Archives/HIBP/BonjourLaFuite, soit extrait localement)
            val rawFullBody = repo.fetchFullArticleText(translatedItem)
            val finalFrBody = when {
                rawFullBody.isNullOrBlank() -> translatedItem.summary
                translatedItem.isHistoricalMilestone -> rawFullBody
                BreachSources.byId[translatedItem.sourceId]?.language == "FR" -> rawFullBody
                else -> translator.translateParagraphs(rawFullBody)
            }

            translator.persistCache()
            _uiState.update { state ->
                state.copy(
                    articleBodiesFr = state.articleBodiesFr + (item.id to finalFrBody),
                    loadingArticleId = if (state.loadingArticleId == item.id) null else state.loadingArticleId
                )
            }
        }
    }

    fun closeNewsPage() {
        _uiState.update { it.copy(openArticleId = null) }
    }

    private fun applyTranslatedItem(tr: BreachItem) {
        _uiState.update { state ->
            state.copy(
                liveItems = state.liveItems.map { if (it.id == tr.id) tr else it },
                archiveItems = state.archiveItems.map { if (it.id == tr.id) tr else it },
                offlineTranslatorReady = translator.isOfflineModelReady()
            )
        }
    }

    private suspend fun translateListNow(batch: List<BreachItem>): List<BreachItem> = coroutineScope {
        val toTranslate = batch.filter { it.needsTranslation && !it.isTranslated }
        if (toTranslate.isEmpty()) return@coroutineScope batch

        _uiState.update { it.copy(isTranslating = true) }
        val translatedMap = toTranslate.map { item ->
            async { item.id to translator.translateBreach(item) }
        }.awaitAll().toMap()
        translator.persistCache()
        _uiState.update {
            it.copy(
                isTranslating = false,
                offlineTranslatorReady = translator.isOfflineModelReady()
            )
        }
        batch.map { translatedMap[it.id] ?: it }
    }

    private fun translateBatch(batch: List<BreachItem>) {
        val pending = batch.filter { it.needsTranslation && !it.isTranslated }
        if (pending.isEmpty()) return
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isTranslating = true) }
                for (chunk in pending.chunked(6)) {
                    val results = coroutineScope {
                        chunk.map { item ->
                            async {
                                item.id to runCatching { translator.translateBreach(item) }.getOrDefault(item)
                            }
                        }.awaitAll().toMap()
                    }
                    _uiState.update { state ->
                        val updatedLive = state.liveItems.map { results[it.id] ?: it }
                        val updatedArchive = state.archiveItems.map { results[it.id] ?: it }
                        state.copy(
                            liveItems = updatedLive,
                            archiveItems = updatedArchive,
                            offlineTranslatorReady = translator.isOfflineModelReady()
                        )
                    }
                }
                withContext(Dispatchers.IO) {
                    translator.persistCache()
                    prefs.saveCachedItems(_uiState.value.liveItems)
                }
            } catch (_: Throwable) {
            } finally {
                _uiState.update { it.copy(isTranslating = false) }
            }
        }
    }

    fun requestTranslationIfNeeded(item: BreachItem) {
        if (!item.needsTranslation || item.isTranslated) return
        if (!translationRequested.add(item.id)) return

        viewModelScope.launch {
            val translated = translator.translateBreach(item)
            if (translated.isTranslated || !translated.needsTranslation) {
                applyTranslatedItem(translated)
            }
        }
    }

    fun requestOgImageIfNeeded(item: BreachItem) {
        if (item.imageUrl != null) return
        if (_uiState.value.resolvedImages.containsKey(item.id)) return
        if (!ogRequested.add(item.id)) return

        viewModelScope.launch {
            val found = repo.resolveOgImage(item.link)
            if (!found.isNullOrBlank()) {
                _uiState.update { state ->
                    state.copy(resolvedImages = state.resolvedImages + (item.id to found))
                }
            }
        }
    }

    private fun enrichMissingImages(items: List<BreachItem>) {
        items.filter { it.imageUrl == null }.take(12).forEach { item ->
            requestOgImageIfNeeded(item)
        }
    }

    fun onSearchChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onSelectCategory(category: SourceCategory?) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun onToggleOnlyDirectBreaches(only: Boolean) {
        prefs.setOnlyDirectBreaches(only)
        _uiState.update { it.copy(onlyDirectBreaches = only) }
    }

    fun onTimelineSearchChange(query: String) {
        _uiState.update { it.copy(timelineSearchQuery = query) }
    }

    fun onSelectEra(era: TimelineEra) {
        _uiState.update { it.copy(selectedEra = era) }
    }

    fun onToggleTimelineOrder() {
        _uiState.update { it.copy(timelineOldestFirst = !it.timelineOldestFirst) }
    }

    fun onToggleSource(sourceId: String, enabled: Boolean) {
        prefs.setSourceEnabled(sourceId, enabled)
        _uiState.update { it.copy(disabledSourceIds = prefs.getDisabledSourceIds()) }
        if (enabled) refresh(silent = false)
    }

    fun onEnableAllSources() {
        prefs.setDisabledSourceIds(emptySet())
        _uiState.update { it.copy(disabledSourceIds = emptySet()) }
        refresh(silent = false)
    }

    fun onEnableTierAOnly() {
        val nonA = BreachSources.all.filter { it.tier != "A" }.map { it.id }.toSet()
        prefs.setDisabledSourceIds(nonA)
        _uiState.update { it.copy(disabledSourceIds = nonA) }
        refresh(silent = false)
    }

    fun onAddWatchlistKeyword(keyword: String) {
        val clean = keyword.trim()
        if (clean.length < 2) return
        val updated = (_uiState.value.watchlist + clean).distinct()
        prefs.setWatchlist(updated)
        _uiState.update { it.copy(watchlist = updated) }
    }

    fun onRemoveWatchlistKeyword(keyword: String) {
        val updated = _uiState.value.watchlist.filterNot { it.equals(keyword, ignoreCase = true) }
        prefs.setWatchlist(updated)
        _uiState.update { it.copy(watchlist = updated) }
    }

    fun onToggleBackgroundMonitoring(enabled: Boolean) {
        prefs.setBackgroundMonitoringEnabled(enabled)
        if (enabled) BreachCheckWorker.schedule(getApplication())
        else BreachCheckWorker.cancel(getApplication())
        _uiState.update { it.copy(backgroundMonitoring = enabled) }
    }

    fun onToggleAutoUpdateCheck(enabled: Boolean) {
        prefs.setAutoUpdateCheckEnabled(enabled)
        _uiState.update { it.copy(autoUpdateCheck = enabled) }
        if (enabled) checkForAppUpdate(manual = false)
    }

    fun checkForAppUpdate(manual: Boolean = true) {
        if (_uiState.value.isCheckingUpdate || _uiState.value.isDownloadingUpdate) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCheckingUpdate = true,
                    updateStatusMessage = if (manual) "Recherche d'une nouvelle version..." else it.updateStatusMessage
                )
            }
            when (val res = updater.checkForUpdate(BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            availableUpdate = res.info,
                            updateStatusMessage = "Nouvelle version ${res.info.tagName} disponible !"
                        )
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            availableUpdate = null,
                            updateStatusMessage = if (manual) "Vous utilisez déjà la dernière version (v${res.currentVersion})." else null
                        )
                    }
                }
                is UpdateCheckResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateStatusMessage = if (manual) res.message else null
                        )
                    }
                }
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val info = _uiState.value.availableUpdate ?: return
        if (_uiState.value.isDownloadingUpdate) return

        // Si l'APK a déjà été téléchargé et vérifié (ex. après avoir autorisé "Sources inconnues"), relancer l'installateur direct
        val existingPath = _uiState.value.downloadedApkPath
        if (!existingPath.isNullOrBlank()) {
            val file = java.io.File(existingPath)
            if (file.exists()) {
                handleInstallLaunch(file)
                return
            }
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDownloadingUpdate = true,
                    updateDownloadProgress = 0,
                    updateStatusMessage = "Téléchargement de ${info.tagName}..."
                )
            }
            val result = updater.downloadAndVerifyApk(getApplication(), info) { pct ->
                _uiState.update {
                    it.copy(
                        updateDownloadProgress = pct,
                        updateStatusMessage = if (pct < 100) "Téléchargement... $pct %" else "Vérification de la signature cryptographique..."
                    )
                }
            }

            result.onSuccess { apkFile ->
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateDownloadProgress = 100,
                        downloadedApkPath = apkFile.absolutePath
                    )
                }
                handleInstallLaunch(apkFile)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateDownloadProgress = 0,
                        updateStatusMessage = "Échec : ${err.message ?: "erreur inconnue"}"
                    )
                }
            }
        }
    }

    private fun handleInstallLaunch(apkFile: java.io.File) {
        when (val res = updater.launchApkInstaller(getApplication(), apkFile)) {
            UpdateInstallResult.InstallerLaunched -> {
                _uiState.update {
                    it.copy(updateStatusMessage = "Signature vérifiée ✓ — Confirmez la mise à jour dans Android.")
                }
            }
            UpdateInstallResult.NeedsInstallPermission -> {
                _uiState.update {
                    it.copy(updateStatusMessage = "Activez « Autoriser cette source » dans les paramètres, puis appuyez à nouveau sur Installer.")
                }
            }
            is UpdateInstallResult.Error -> {
                _uiState.update {
                    it.copy(updateStatusMessage = res.message)
                }
            }
        }
    }

    fun findWatchlistMatch(item: BreachItem, watchlist: List<String> = _uiState.value.watchlist): String? {
        val hay = "${item.title} ${item.summary} ${item.originalTitle.orEmpty()} ${item.countryOrTag.orEmpty()}".lowercase(Locale.ROOT)
        return watchlist.firstOrNull { kw ->
            kw.length >= 2 && hay.contains(kw.lowercase(Locale.ROOT))
        }
    }

    companion object {
        private const val LIVE_REFRESH_INTERVAL_SEC = 90
    }
}
