package com.fuitepulse.android.data

enum class SourceCategory(val label: String) {
    VERIFIED_BREACHES("Fuites confirmées"),
    FRANCE("France"),
    RANSOMWARE("Rançongiciels"),
    OFFICIAL("Officiel & CERT"),
    THREAT_INTEL("Labos & Menaces"),
    PRESS("Presse Cyber"),
    HISTORY("Archives 1971–2026")
}

enum class BreachSeverity(val label: String, val priority: Int) {
    CRITICAL("CRITIQUE", 4),
    HIGH("ÉLEVÉE", 3),
    MEDIUM("ALERTE", 2),
    INFO("VEILLE", 1)
}

enum class FeedType {
    HIBP_JSON,
    RSS_ATOM
}

data class BreachSource(
    val id: String,
    val name: String,
    val shortName: String,
    val url: String,
    val siteUrl: String,
    val faviconDomain: String,
    val category: SourceCategory,
    val feedType: FeedType,
    val language: String,
    val tier: String = "B",
    val trustScore: Int = 4,
    val description: String,
    val breachDedicated: Boolean = false
)

data class BreachItem(
    val id: String,
    val title: String,
    val summary: String,
    val sourceId: String,
    val sourceName: String,
    val sourceShortName: String,
    val sourceTier: String = "B",
    val category: SourceCategory,
    val severity: BreachSeverity,
    val publishedAtMillis: Long,
    val breachDateMillis: Long = publishedAtMillis,
    val link: String,
    val imageUrl: String?,
    val fallbackLogoUrl: String?,
    val isLogoImage: Boolean = false,
    val affectedCount: Long? = null,
    val dataClasses: List<String> = emptyList(),
    val countryOrTag: String? = null,
    val isDirectBreach: Boolean = true,
    val isVerified: Boolean = false,
    val isHistoricalMilestone: Boolean = false,
    val fullArticleBody: String? = null,
    val needsTranslation: Boolean = false,
    val isTranslated: Boolean = false,
    val originalTitle: String? = null,
    val originalSummary: String? = null
)

data class SourceStatus(
    val sourceId: String,
    val ok: Boolean,
    val itemCount: Int,
    val errorMessage: String? = null,
    val lastUpdatedMillis: Long = System.currentTimeMillis()
)

data class FeedResult(
    val liveItems: List<BreachItem>,
    val archiveItems: List<BreachItem>,
    val statuses: Map<String, SourceStatus>,
    val fetchedAtMillis: Long
)
