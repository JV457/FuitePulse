package com.fuitepulse.android.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class PreferencesStore(context: Context) {

    private val prefs = context.getSharedPreferences("fuitepulse_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    /**
     * DTO entièrement nullable pour désérialiser le cache en toute sécurité
     * sans jamais provoquer de NullPointerException lors d'une mise à jour de schéma.
     */
    private data class CachedBreachDto(
        val id: String?,
        val title: String?,
        val summary: String?,
        val sourceId: String?,
        val sourceName: String?,
        val sourceShortName: String?,
        val sourceTier: String?,
        val category: String?,
        val severity: String?,
        val publishedAtMillis: Long?,
        val breachDateMillis: Long?,
        val link: String?,
        val imageUrl: String?,
        val fallbackLogoUrl: String?,
        val isLogoImage: Boolean?,
        val affectedCount: Long?,
        val dataClasses: List<String>?,
        val countryOrTag: String?,
        val isDirectBreach: Boolean?,
        val isVerified: Boolean?,
        val isHistoricalMilestone: Boolean?,
        val fullArticleBody: String?,
        val needsTranslation: Boolean?,
        val isTranslated: Boolean?,
        val originalTitle: String?,
        val originalSummary: String?
    )

    fun getDisabledSourceIds(): Set<String> {
        return prefs.getStringSet(KEY_DISABLED_SOURCES, emptySet())?.toSet() ?: emptySet()
    }

    fun setSourceEnabled(sourceId: String, enabled: Boolean) {
        val current = getDisabledSourceIds().toMutableSet()
        if (enabled) current.remove(sourceId) else current.add(sourceId)
        prefs.edit().putStringSet(KEY_DISABLED_SOURCES, current).apply()
    }

    fun setDisabledSourceIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_DISABLED_SOURCES, ids).apply()
    }

    fun getWatchlist(): List<String> {
        val raw = prefs.getString(KEY_WATCHLIST, null) ?: return defaultWatchlist
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            val parsed: List<String>? = gson.fromJson(raw, type)
            parsed?.filterNotNull()?.filter { it.isNotBlank() } ?: defaultWatchlist
        } catch (_: Throwable) {
            defaultWatchlist
        }
    }

    fun setWatchlist(words: List<String>) {
        prefs.edit().putString(KEY_WATCHLIST, gson.toJson(words.distinct())).apply()
    }

    fun isBackgroundMonitoringEnabled(): Boolean {
        return prefs.getBoolean(KEY_BG_ENABLED, true)
    }

    fun setBackgroundMonitoringEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BG_ENABLED, enabled).apply()
    }

    fun isOnlyDirectBreaches(): Boolean {
        return prefs.getBoolean(KEY_ONLY_BREACHES, false)
    }

    fun setOnlyDirectBreaches(only: Boolean) {
        prefs.edit().putBoolean(KEY_ONLY_BREACHES, only).apply()
    }

    fun isAutoUpdateCheckEnabled(): Boolean {
        return prefs.getBoolean(KEY_AUTO_UPDATE, true)
    }

    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_UPDATE, enabled).apply()
    }

    fun getSeenIds(): Set<String> {
        return prefs.getStringSet(KEY_SEEN_IDS, emptySet())?.toSet() ?: emptySet()
    }

    fun markSeenIds(ids: Collection<String>) {
        val merged = (getSeenIds() + ids).toList().takeLast(600).toSet()
        prefs.edit().putStringSet(KEY_SEEN_IDS, merged).apply()
    }

    fun saveCachedItems(items: List<BreachItem>) {
        try {
            val dtos = items.take(120).map { item ->
                CachedBreachDto(
                    id = item.id,
                    title = item.title,
                    summary = item.summary,
                    sourceId = item.sourceId,
                    sourceName = item.sourceName,
                    sourceShortName = item.sourceShortName,
                    sourceTier = item.sourceTier,
                    category = item.category.name,
                    severity = item.severity.name,
                    publishedAtMillis = item.publishedAtMillis,
                    breachDateMillis = item.breachDateMillis,
                    link = item.link,
                    imageUrl = item.imageUrl,
                    fallbackLogoUrl = item.fallbackLogoUrl,
                    isLogoImage = item.isLogoImage,
                    affectedCount = item.affectedCount,
                    dataClasses = item.dataClasses,
                    countryOrTag = item.countryOrTag,
                    isDirectBreach = item.isDirectBreach,
                    isVerified = item.isVerified,
                    isHistoricalMilestone = item.isHistoricalMilestone,
                    fullArticleBody = item.fullArticleBody?.take(1800),
                    needsTranslation = item.needsTranslation,
                    isTranslated = item.isTranslated,
                    originalTitle = item.originalTitle,
                    originalSummary = item.originalSummary
                )
            }
            prefs.edit()
                .putString(KEY_CACHE_ITEMS_V3, gson.toJson(dtos))
                .putLong(KEY_CACHE_TIME, System.currentTimeMillis())
                .remove(KEY_CACHE_ITEMS_OLD)
                .apply()
        } catch (_: Throwable) {
        }
    }

    fun loadCachedItems(): Pair<List<BreachItem>, Long> {
        val raw = prefs.getString(KEY_CACHE_ITEMS_V3, null) ?: return emptyList<BreachItem>() to 0L
        val time = prefs.getLong(KEY_CACHE_TIME, 0L)
        return try {
            val type = object : TypeToken<List<CachedBreachDto>>() {}.type
            val dtos: List<CachedBreachDto> = gson.fromJson(raw, type) ?: emptyList()
            val safeItems = dtos.mapNotNull { dto ->
                val id = dto.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val title = dto.title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val pub = dto.publishedAtMillis ?: 0L
                val cat = dto.category?.let { runCatching { SourceCategory.valueOf(it) }.getOrNull() }
                    ?: SourceCategory.PRESS
                val sev = dto.severity?.let { runCatching { BreachSeverity.valueOf(it) }.getOrNull() }
                    ?: BreachSeverity.MEDIUM

                BreachItem(
                    id = id,
                    title = title,
                    summary = dto.summary.orEmpty(),
                    sourceId = dto.sourceId.orEmpty(),
                    sourceName = dto.sourceName.orEmpty().ifBlank { "Source vérifiée" },
                    sourceShortName = dto.sourceShortName.orEmpty().ifBlank { "Source" },
                    sourceTier = dto.sourceTier?.takeIf { it.isNotBlank() } ?: "B",
                    category = cat,
                    severity = sev,
                    publishedAtMillis = pub,
                    breachDateMillis = dto.breachDateMillis?.takeIf { it > 0L } ?: pub,
                    link = dto.link.orEmpty(),
                    imageUrl = dto.imageUrl,
                    fallbackLogoUrl = dto.fallbackLogoUrl,
                    isLogoImage = dto.isLogoImage == true,
                    affectedCount = dto.affectedCount,
                    dataClasses = dto.dataClasses?.filterNotNull() ?: emptyList(),
                    countryOrTag = dto.countryOrTag,
                    isDirectBreach = dto.isDirectBreach != false,
                    isVerified = dto.isVerified == true,
                    isHistoricalMilestone = dto.isHistoricalMilestone == true,
                    fullArticleBody = dto.fullArticleBody,
                    needsTranslation = dto.needsTranslation == true,
                    isTranslated = dto.isTranslated == true,
                    originalTitle = dto.originalTitle,
                    originalSummary = dto.originalSummary
                )
            }
            safeItems.distinctBy { it.id } to time
        } catch (_: Throwable) {
            prefs.edit().remove(KEY_CACHE_ITEMS_V3).apply()
            emptyList<BreachItem>() to 0L
        }
    }

    companion object {
        private const val KEY_DISABLED_SOURCES = "disabled_sources"
        private const val KEY_WATCHLIST = "watchlist_keywords"
        private const val KEY_BG_ENABLED = "bg_monitoring_enabled"
        private const val KEY_ONLY_BREACHES = "only_direct_breaches"
        private const val KEY_AUTO_UPDATE = "auto_update_check_enabled"
        private const val KEY_SEEN_IDS = "seen_breach_ids"
        private const val KEY_CACHE_ITEMS_OLD = "cached_breaches_json"
        private const val KEY_CACHE_ITEMS_V3 = "cached_breaches_v3_json"
        private const val KEY_CACHE_TIME = "cached_breaches_time"

        private val defaultWatchlist = listOf("France", "Free", "SFR", "Orange", "Ameli", "Banque")
    }
}
