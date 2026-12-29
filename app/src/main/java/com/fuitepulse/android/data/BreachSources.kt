package com.fuitepulse.android.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

object BreachSources {

    private data class CatalogEntryDto(
        val id: String,
        val name: String,
        val shortName: String,
        val url: String,
        val siteUrl: String,
        val faviconDomain: String,
        val category: String,
        val feedType: String,
        val language: String,
        val tier: String?,
        val trustScore: Int?,
        val description: String,
        val breachDedicated: Boolean?
    )

    @Volatile
    var all: List<BreachSource> = emptyList()
        private set

    @Volatile
    var byId: Map<String, BreachSource> = emptyMap()
        private set

    fun init(context: Context) {
        if (all.isNotEmpty()) return
        synchronized(this) {
            if (all.isNotEmpty()) return
            try {
                val json = context.applicationContext.assets
                    .open("sources_catalog.json")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                val type = object : TypeToken<List<CatalogEntryDto>>() {}.type
                val entries: List<CatalogEntryDto> = Gson().fromJson(json, type) ?: emptyList()
                val loaded = entries.map { dto ->
                    val cat = runCatching { SourceCategory.valueOf(dto.category) }
                        .getOrDefault(SourceCategory.PRESS)
                    val ft = runCatching { FeedType.valueOf(dto.feedType) }
                        .getOrDefault(FeedType.RSS_ATOM)
                    BreachSource(
                        id = dto.id,
                        name = dto.name,
                        shortName = dto.shortName,
                        url = dto.url,
                        siteUrl = dto.siteUrl,
                        faviconDomain = dto.faviconDomain,
                        category = cat,
                        feedType = ft,
                        language = dto.language,
                        tier = dto.tier ?: "B",
                        trustScore = dto.trustScore ?: 4,
                        description = dto.description,
                        breachDedicated = dto.breachDedicated == true
                    )
                }
                all = loaded
                byId = loaded.associateBy { it.id }
            } catch (_: Exception) {
                all = fallbackSources()
                byId = all.associateBy { it.id }
            }
        }
    }

    private fun fallbackSources(): List<BreachSource> = listOf(
        BreachSource(
            id = "src_1_have_i_been_pwned",
            name = "Have I Been Pwned",
            shortName = "HIBP",
            url = "https://haveibeenpwned.com/api/v3/breaches",
            siteUrl = "https://haveibeenpwned.com/",
            faviconDomain = "haveibeenpwned.com",
            category = SourceCategory.VERIFIED_BREACHES,
            feedType = FeedType.HIBP_JSON,
            language = "INTL",
            tier = "A",
            trustScore = 5,
            description = "Base de fuites de données (Monde) — Fiabilité niveau A.",
            breachDedicated = true
        ),
        BreachSource(
            id = "src_2_bonjour_la_fuite",
            name = "Bonjour la Fuite",
            shortName = "Bonjour la Fuite",
            url = "https://bonjourlafuite.eu.org/feed.xml",
            siteUrl = "https://bonjourlafuite.eu.org/",
            faviconDomain = "bonjourlafuite.eu.org",
            category = SourceCategory.FRANCE,
            feedType = FeedType.RSS_ATOM,
            language = "FR",
            tier = "B",
            trustScore = 4,
            description = "Veille fuites France (France / Europe) — Fiabilité niveau B.",
            breachDedicated = true
        )
    )
}
