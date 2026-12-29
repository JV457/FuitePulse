package com.fuitepulse.android.data

import android.text.Html
import android.util.Xml
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

class BreachRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .connectionPool(ConnectionPool(16, 2, TimeUnit.MINUTES))
        .followRedirects(true)
        .build()

    private val fetchLimiter = Semaphore(8)
    private val gson = Gson()
    private val ogImageCache = ConcurrentHashMap<String, String>()
    private val fullArticleCache = ConcurrentHashMap<String, String>()

    suspend fun fetchAll(disabledSourceIds: Set<String>): FeedResult = coroutineScope {
        val activeSources = BreachSources.all.filterNot { it.id in disabledSourceIds }
        val deferred = activeSources.map { source ->
            async(Dispatchers.IO) {
                fetchLimiter.withPermit {
                    fetchSource(source)
                }
            }
        }
        val results = deferred.awaitAll()
        val statuses = mutableMapOf<String, SourceStatus>()
        val livePool = mutableListOf<BreachItem>()
        val archivePool = mutableListOf<BreachItem>()

        // Intégrer l'encyclopédie historique 1971 → 2026 dans les archives complètes
        archivePool.addAll(HistoricalBreaches.all)

        for ((status, items) in results) {
            statuses[status.sourceId] = status
            val src = BreachSources.byId[status.sourceId]
            if (src?.feedType == FeedType.HIBP_JSON) {
                // Les 60 plus récentes HIBP dans le flux en direct, et TOUTES (1 060+, 2007–2026) dans la Chronologie !
                livePool.addAll(items.take(60))
                archivePool.addAll(items)
            } else {
                livePool.addAll(items)
                archivePool.addAll(items)
            }
        }

        val liveSorted = livePool
            .distinctBy { it.id }
            .sortedByDescending { it.publishedAtMillis }
            .take(320)

        val archiveSorted = archivePool
            .distinctBy { it.id }
            .sortedByDescending { it.breachDateMillis }

        FeedResult(
            liveItems = liveSorted,
            archiveItems = archiveSorted,
            statuses = statuses,
            fetchedAtMillis = System.currentTimeMillis()
        )
    }

    /**
     * Extrait localement le texte complet d'une actualité pour l'afficher dans une vraie
     * page d'actualité intégrée à FuitePulse (sans jamais renvoyer vers un navigateur externe).
     */
    suspend fun fetchFullArticleText(item: BreachItem): String? = withContext(Dispatchers.IO) {
        if (!item.fullArticleBody.isNullOrBlank() && item.fullArticleBody.length > 260) {
            return@withContext item.fullArticleBody
        }
        val url = item.link
        if (url.isBlank() || !url.startsWith("https://") || item.id.startsWith("hibp_") || item.isHistoricalMilestone) {
            return@withContext item.fullArticleBody
        }
        fullArticleCache[url]?.let { cached ->
            return@withContext cached.ifBlank { null }
        }
        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    fullArticleCache[url] = ""
                    return@withContext null
                }
                val stream = resp.body?.byteStream() ?: return@withContext null
                val buffer = ByteArray(180_000)
                var totalRead = 0
                while (totalRead < buffer.size) {
                    val r = stream.read(buffer, totalRead, buffer.size - totalRead)
                    if (r <= 0) break
                    totalRead += r
                }
                val html = String(buffer, 0, totalRead, Charsets.UTF_8)
                val extracted = extractArticleParagraphs(html)
                fullArticleCache[url] = extracted.orEmpty()
                extracted
            }
        } catch (_: Exception) {
            fullArticleCache[url] = ""
            null
        }
    }

    suspend fun resolveOgImage(articleUrl: String): String? = withContext(Dispatchers.IO) {
        if (articleUrl.isBlank() || !articleUrl.startsWith("https://")) return@withContext null
        ogImageCache[articleUrl]?.let { cached ->
            return@withContext cached.ifBlank { null }
        }
        try {
            val req = Request.Builder()
                .url(articleUrl)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    ogImageCache[articleUrl] = ""
                    return@withContext null
                }
                val stream = resp.body?.byteStream() ?: return@withContext null
                val buffer = ByteArray(36_000)
                var totalRead = 0
                while (totalRead < buffer.size) {
                    val r = stream.read(buffer, totalRead, buffer.size - totalRead)
                    if (r <= 0) break
                    totalRead += r
                }
                val headHtml = String(buffer, 0, totalRead, Charsets.UTF_8)
                val found = extractOgImage(headHtml)
                val normalized = normalizeImageUrl(found, articleUrl)
                ogImageCache[articleUrl] = normalized.orEmpty()
                normalized
            }
        } catch (_: Exception) {
            ogImageCache[articleUrl] = ""
            null
        }
    }

    private fun fetchSource(source: BreachSource): Pair<SourceStatus, List<BreachItem>> {
        return try {
            val req = Request.Builder()
                .url(source.url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json, application/rss+xml, application/xml, text/xml;q=0.9, */*;q=0.8")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return SourceStatus(
                        sourceId = source.id,
                        ok = false,
                        itemCount = 0,
                        errorMessage = "HTTP ${resp.code}"
                    ) to emptyList()
                }
                val stream = resp.body?.byteStream() ?: return SourceStatus(
                    sourceId = source.id,
                    ok = false,
                    itemCount = 0,
                    errorMessage = "Réponse vide"
                ) to emptyList()
                val maxBytes = if (source.feedType == FeedType.HIBP_JSON) 3_500_000 else 380_000
                val body = readBoundedString(stream, maxBytes)
                val items = when (source.feedType) {
                    FeedType.HIBP_JSON -> parseHibpJson(source, body)
                    FeedType.RSS_ATOM -> parseRssOrAtom(source, body)
                }
                SourceStatus(
                    sourceId = source.id,
                    ok = true,
                    itemCount = items.size
                ) to items
            }
        } catch (t: Throwable) {
            SourceStatus(
                sourceId = source.id,
                ok = false,
                itemCount = 0,
                errorMessage = t.message?.take(60) ?: "Erreur réseau"
            ) to emptyList()
        }
    }

    private fun readBoundedString(stream: java.io.InputStream, maxBytes: Int): String {
        val out = java.io.ByteArrayOutputStream(minOf(maxBytes, 65_536))
        val buf = ByteArray(16_384)
        var total = 0
        while (total < maxBytes) {
            val toRead = minOf(buf.size, maxBytes - total)
            val r = stream.read(buf, 0, toRead)
            if (r <= 0) break
            out.write(buf, 0, r)
            total += r
        }
        return out.toString("UTF-8")
    }

    private data class HibpBreachDto(
        val Name: String?,
        val Title: String?,
        val Domain: String?,
        val BreachDate: String?,
        val AddedDate: String?,
        val PwnCount: Long?,
        val Description: String?,
        val LogoPath: String?,
        val DataClasses: List<String>?,
        val IsVerified: Boolean?
    )

    /**
     * Charge l'INTÉGRALITÉ de la base Have I Been Pwned (plus de 1 060 fuites de 2007 à 2026)
     * avec la date réelle de la fuite (BreachDate) ET la date de publication (AddedDate).
     */
    private fun parseHibpJson(source: BreachSource, json: String): List<BreachItem> {
        val type = object : TypeToken<List<HibpBreachDto>>() {}.type
        val list: List<HibpBreachDto> = gson.fromJson(json, type) ?: return emptyList()

        return list
            .map { dto ->
                val addedMs = parseDateMillis(dto.AddedDate)
                    ?: parseDateMillis(dto.BreachDate)
                    ?: 0L
                val breachMs = parseDateMillis(dto.BreachDate) ?: addedMs
                Triple(dto, addedMs, breachMs)
            }
            .sortedByDescending { it.second }
            .map { (dto, addedMs, breachMs) ->
                val title = dto.Title?.takeIf { it.isNotBlank() } ?: dto.Name.orEmpty()
                val cleanDesc = stripHtml(dto.Description.orEmpty())
                val count = dto.PwnCount ?: 0L
                val severity = when {
                    count >= 500_000L -> BreachSeverity.CRITICAL
                    count >= 50_000L -> BreachSeverity.HIGH
                    else -> BreachSeverity.MEDIUM
                }
                val translatedClasses = (dto.DataClasses ?: emptyList())
                    .map { FrenchDictionary.translateDataClassOrNull(it) ?: it }
                    .take(10)
                val logo = dto.LogoPath?.takeIf { it.startsWith("https://") }
                val domainFavicon = dto.Domain?.takeIf { it.isNotBlank() }?.let {
                    "https://www.google.com/s2/favicons?domain=$it&sz=128"
                } ?: faviconFor(source.faviconDomain)

                BreachItem(
                    id = "hibp_${dto.Name ?: hash(title)}",
                    title = "Fuite confirmée : $title",
                    summary = cleanDesc.ifBlank { "Violation de données référencée sur Have I Been Pwned." },
                    sourceId = source.id,
                    sourceName = source.name,
                    sourceShortName = source.shortName,
                    sourceTier = source.tier,
                    category = source.category,
                    severity = severity,
                    publishedAtMillis = addedMs,
                    breachDateMillis = breachMs,
                    link = "https://haveibeenpwned.com/PwnedWebsites#${dto.Name.orEmpty()}",
                    imageUrl = logo,
                    fallbackLogoUrl = domainFavicon,
                    isLogoImage = true,
                    affectedCount = count.takeIf { it > 0L },
                    dataClasses = translatedClasses,
                    countryOrTag = dto.Domain?.takeIf { it.isNotBlank() },
                    isDirectBreach = true,
                    isVerified = dto.IsVerified == true,
                    fullArticleBody = cleanDesc.ifBlank { null },
                    needsTranslation = cleanDesc.isNotBlank()
                )
            }
    }

    private fun parseRssOrAtom(source: BreachSource, xmlText: String): List<BreachItem> {
        val items = mutableListOf<BreachItem>()
        try {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xmlText.trimStart('\uFEFF', ' ', '\n', '\r', '\t')))

        var insideEntry = false
        var title = ""
        var link = ""
        var description = ""
        var contentEncoded = ""
        var pubDate = ""
        var guid = ""
        var imageUrl: String? = null
        val categories = mutableListOf<String>()
        val isBonjour = source.url.contains("bonjourlafuite", ignoreCase = true)
        val isRansom = source.url.contains("ransomware.live", ignoreCase = true)
        val maxItems = when {
            isBonjour || isRansom -> 36
            source.breachDedicated || source.language == "FR" -> 14
            else -> 8
        }

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && items.size < maxItems) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.lowercase(Locale.ROOT)
                    when (tag) {
                        "item", "entry" -> {
                            insideEntry = true
                            title = ""
                            link = ""
                            description = ""
                            contentEncoded = ""
                            pubDate = ""
                            guid = ""
                            imageUrl = null
                            categories.clear()
                        }
                        "title" -> if (insideEntry) title = safeNextText(parser)
                        "link" -> if (insideEntry) {
                            val href = parser.getAttributeValue(null, "href")
                            val rel = parser.getAttributeValue(null, "rel")
                            val text = safeNextText(parser)
                            if (!href.isNullOrBlank() && (rel.isNullOrBlank() || rel == "alternate")) {
                                link = href
                            } else if (text.isNotBlank()) {
                                link = text
                            }
                        }
                        "description", "summary" -> if (insideEntry) {
                            val t = safeNextText(parser)
                            if (t.isNotBlank()) description = t
                        }
                        "content:encoded", "content" -> if (insideEntry) {
                            val t = safeNextText(parser)
                            if (t.isNotBlank()) contentEncoded = t
                        }
                        "pubdate", "published", "updated", "dc:date" -> if (insideEntry) {
                            val t = safeNextText(parser)
                            if (pubDate.isBlank() && t.isNotBlank()) pubDate = t
                        }
                        "guid", "id" -> if (insideEntry) guid = safeNextText(parser)
                        "category" -> if (insideEntry) {
                            val term = parser.getAttributeValue(null, "term")
                            val text = safeNextText(parser)
                            val cat = term?.takeIf { it.isNotBlank() } ?: text
                            if (cat.isNotBlank()) categories.add(cat.trim())
                        }
                        "enclosure", "media:content", "media:thumbnail", "itunes:image" -> if (insideEntry && imageUrl == null) {
                            val urlAttr = parser.getAttributeValue(null, "url")
                                ?: parser.getAttributeValue(null, "href")
                            val typeAttr = parser.getAttributeValue(null, "type").orEmpty()
                            val mediumAttr = parser.getAttributeValue(null, "medium").orEmpty()
                            if (!urlAttr.isNullOrBlank() && (
                                    tag != "enclosure" ||
                                    typeAttr.startsWith("image/") ||
                                    mediumAttr == "image" ||
                                    looksLikeImageUrl(urlAttr)
                                )
                            ) {
                                imageUrl = normalizeImageUrl(urlAttr, source.siteUrl)
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.lowercase(Locale.ROOT)
                    if ((tag == "item" || tag == "entry") && insideEntry) {
                        insideEntry = false
                        buildRssBreachItem(
                            source = source,
                            rawTitle = title,
                            rawLink = link,
                            rawDescription = description,
                            rawContent = contentEncoded,
                            rawDate = pubDate,
                            rawGuid = guid,
                            extractedImage = imageUrl,
                            categories = categories
                        )?.let { items.add(it) }
                    }
                }
            }
            eventType = parser.next()
        }
        } catch (_: Throwable) {
            // Un flux tronqué ou mal formé conserve quand même tous les articles déjà parsés
        }
        return items
    }

    private fun buildRssBreachItem(
        source: BreachSource,
        rawTitle: String,
        rawLink: String,
        rawDescription: String,
        rawContent: String,
        rawDate: String,
        rawGuid: String,
        extractedImage: String?,
        categories: List<String>
    ): BreachItem? {
        val cleanTitle = stripHtml(rawTitle)
            .replace("\u00A0", " ")
            .replace(Regex("^[🟢🔴🟡🟠🏴‍☠️\\s]+"), "")
            .trim()
        if (cleanTitle.isBlank()) return null

        // Filtrer les articles publicitaires / contenus sponsorisés des flux médias
        if (isSponsoredPost(cleanTitle, rawDescription, categories)) return null

        val richHtml = if (rawContent.length > rawDescription.length) rawContent else rawDescription
        val imgFromHtml = extractedImage
            ?: extractFirstImgSrc(rawContent)
            ?: extractFirstImgSrc(rawDescription)
        val finalImg = normalizeImageUrl(imgFromHtml, rawLink.ifBlank { source.siteUrl })

        val isBonjour = source.url.contains("bonjourlafuite", ignoreCase = true)
        val isRansom = source.url.contains("ransomware.live", ignoreCase = true)
        val isCertFrAlerte = source.url.contains("cert.ssi.gouv.fr/alerte", ignoreCase = true)

        val extractedClasses = mutableListOf<String>()
        if (isBonjour) {
            val liMatcher = LI_PATTERN.matcher(rawDescription)
            while (liMatcher.find()) {
                val item = stripHtml(liMatcher.group(1).orEmpty()).trim()
                if (item.isNotBlank()) extractedClasses.add(item)
            }
        }

        val fullFromFeed = formatHtmlParagraphs(richHtml)
            .replace(Regex("\\[AI generated]\\s*N/A", RegexOption.IGNORE_CASE), "Nouvelle victime publiée sur un site de fuite rançongiciel.")
            .replace(Regex("\\[AI generated]\\s*", RegexOption.IGNORE_CASE), "")
            .trim()

        val cleanSummary = if (isBonjour && extractedClasses.isNotEmpty()) {
            "Données exposées : ${extractedClasses.joinToString(" • ")}"
        } else {
            stripHtml(rawDescription.ifBlank { richHtml })
                .replace(Regex("\\[AI generated]\\s*N/A", RegexOption.IGNORE_CASE), "Nouvelle victime publiée sur un site de fuite rançongiciel.")
                .replace(Regex("\\[AI generated]\\s*", RegexOption.IGNORE_CASE), "")
                .trim()
                .take(420)
        }

        val combinedText = "$cleanTitle $cleanSummary ${categories.joinToString(" ")}".lowercase(Locale.ROOT)
        val isBreach = source.breachDedicated || BREACH_KEYWORDS.any { combinedText.contains(it) }

        // Filtrer strictement les sources généralistes (ex. Europol, presse généraliste, régulateurs)
        // pour ne garder QUE les actualités liées aux fuites de données et à la cybersécurité.
        val isPureCyberSource = source.breachDedicated ||
            source.category == SourceCategory.THREAT_INTEL ||
            source.category == SourceCategory.RANSOMWARE ||
            source.name.contains("CERT", ignoreCase = true) ||
            source.name.contains("CISA", ignoreCase = true) ||
            source.name.contains("CIRCL", ignoreCase = true)

        if (!isPureCyberSource && !isCyberOrBreachRelevant(combinedText)) {
            return null
        }

        val severity = when {
            isRansom -> BreachSeverity.CRITICAL
            isCertFrAlerte -> BreachSeverity.CRITICAL
            isBonjour -> BreachSeverity.HIGH
            CRITICAL_KEYWORDS.any { combinedText.contains(it) } -> BreachSeverity.CRITICAL
            isBreach -> BreachSeverity.HIGH
            source.category == SourceCategory.OFFICIAL -> BreachSeverity.MEDIUM
            else -> BreachSeverity.INFO
        }

        val ts = parseDateMillis(rawDate) ?: System.currentTimeMillis()
        val idSeed = rawGuid.ifBlank { rawLink.ifBlank { "${source.id}_$cleanTitle" } }
        val rawCountryTag = categories.firstOrNull { it.length in 2..16 && !it.equals("leak", true) }
        val countryTag = FrenchDictionary.translateCountryOrTag(rawCountryTag)

        val displayTitle = when {
            isBonjour -> "Fuite FR : $cleanTitle"
            isRansom -> rewriteRansomwareTitleFr(cleanTitle)
            else -> cleanTitle
        }

        val articleBody = if (isBonjour && extractedClasses.isNotEmpty()) {
            "Une nouvelle fuite de données touchant « $cleanTitle » a été recensée par l'observatoire français Bonjour la Fuite.\n\n" +
                "Les catégories de données personnelles potentiellement exposées comprennent : ${extractedClasses.joinToString(", ")}.\n\n" +
                "Si vous êtes client ou utilisateur de ce service, restez particulièrement vigilant face aux tentatives d'hameçonnage (e-mails, SMS ou appels téléphoniques usurpant l'identité de l'organisation) et modifiez votre mot de passe s'il est réutilisé ailleurs."
        } else {
            fullFromFeed.takeIf { it.length > cleanSummary.length + 40 }
        }

        return BreachItem(
            id = "${source.id}_${hash(idSeed)}",
            title = displayTitle,
            summary = cleanSummary.ifBlank { "Nouvelle alerte de sécurité recensée par ${source.name}." },
            sourceId = source.id,
            sourceName = source.name,
            sourceShortName = source.shortName,
            sourceTier = source.tier,
            category = source.category,
            severity = severity,
            publishedAtMillis = ts,
            breachDateMillis = ts,
            link = rawLink.trim().ifBlank { source.siteUrl },
            imageUrl = finalImg,
            fallbackLogoUrl = faviconFor(source.faviconDomain),
            isLogoImage = false,
            affectedCount = extractApproxCount(combinedText),
            dataClasses = extractedClasses.take(10),
            countryOrTag = countryTag,
            isDirectBreach = isBreach,
            isVerified = source.tier == "A" && (source.breachDedicated || source.category == SourceCategory.OFFICIAL),
            fullArticleBody = articleBody,
            needsTranslation = source.language != "FR"
        )
    }

    private fun extractArticleParagraphs(html: String): String? {
        if (html.isBlank()) return null
        val withoutNoise = html
            .replace(SCRIPT_STYLE_PATTERN, " ")
            .replace(NAV_FOOTER_PATTERN, " ")

        val articleMatcher = ARTICLE_TAG_PATTERN.matcher(withoutNoise)
        val scope = if (articleMatcher.find()) articleMatcher.group(1).orEmpty() else withoutNoise

        val paragraphs = mutableListOf<String>()
        val pMatcher = P_TAG_PATTERN.matcher(scope)
        while (pMatcher.find() && paragraphs.size < 14) {
            val text = stripHtml(pMatcher.group(1).orEmpty())
            if (text.length >= 45 && !isPromotionalParagraph(text)) {
                paragraphs.add(text)
            }
        }
        return paragraphs.distinct().joinToString("\n\n").take(3500).takeIf { it.length >= 120 }
    }

    private fun isSponsoredPost(title: String, desc: String, categories: List<String>): Boolean {
        val titleLow = title.lowercase(Locale.ROOT)
        val catsLow = categories.joinToString(" ").lowercase(Locale.ROOT)
        val descStart = stripHtml(desc).take(180).lowercase(Locale.ROOT)
        if (titleLow.contains("state-sponsored") || titleLow.contains("state sponsored")) return false
        return SPONSORED_POST_MARKERS.any { m ->
            titleLow.contains(m) || catsLow.contains(m) || descStart.startsWith(m)
        }
    }

    private fun isPromotionalParagraph(text: String): Boolean {
        val low = text.lowercase(Locale.ROOT)
        if (low.contains("state-sponsored") || low.contains("state sponsored")) return false
        return PROMO_PARAGRAPH_MARKERS.any { low.contains(it) }
    }

    private fun isCyberOrBreachRelevant(lowerText: String): Boolean {
        return STRICT_CYBER_KEYWORDS.any { lowerText.contains(it) }
    }

    private fun formatHtmlParagraphs(html: String): String {
        if (html.isBlank()) return ""
        val withBreaks = html
            .replace(Regex("</p\\s*>", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</li\\s*>", RegexOption.IGNORE_CASE), "\n• ")
        val decoded = Html.fromHtml(withBreaks, Html.FROM_HTML_MODE_LEGACY).toString()
        return decoded
            .replace('\uFFFC', ' ')
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
            .take(3500)
    }

    private fun safeNextText(parser: XmlPullParser): String {
        return try {
            if (parser.next() == XmlPullParser.TEXT) {
                val res = parser.text.orEmpty()
                parser.nextTag()
                res
            } else {
                ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun stripHtml(input: String): String {
        if (input.isBlank()) return ""
        val decoded = Html.fromHtml(input, Html.FROM_HTML_MODE_LEGACY).toString()
        return decoded
            .replace('\uFFFC', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractFirstImgSrc(html: String): String? {
        if (html.isBlank()) return null
        val m = IMG_SRC_PATTERN.matcher(html)
        while (m.find()) {
            val url = m.group(1)?.trim().orEmpty()
            if (url.isNotBlank() &&
                !url.contains("gravatar.com") &&
                !url.contains("feedburner.com/~ff") &&
                !url.contains("pixel") &&
                !url.endsWith(".ico")
            ) {
                return url
            }
        }
        return null
    }

    private fun extractOgImage(headHtml: String): String? {
        for (pattern in OG_PATTERNS) {
            val m = pattern.matcher(headHtml)
            if (m.find()) {
                val url = m.group(1)?.trim()
                if (!url.isNullOrBlank()) return Html.fromHtml(url, Html.FROM_HTML_MODE_LEGACY).toString()
            }
        }
        return null
    }

    private fun normalizeImageUrl(raw: String?, baseUrl: String): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().replace("&amp;", "&")
        return when {
            cleaned.startsWith("https://") -> cleaned
            cleaned.startsWith("http://") -> cleaned.replaceFirst("http://", "https://")
            cleaned.startsWith("//") -> "https:$cleaned"
            cleaned.startsWith("/") && baseUrl.startsWith("https://") -> {
                val hostEnd = baseUrl.indexOf('/', 8)
                val origin = if (hostEnd > 0) baseUrl.substring(0, hostEnd) else baseUrl
                origin + cleaned
            }
            else -> null
        }
    }

    private fun looksLikeImageUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return lower.contains(".png") || lower.contains(".jpg") ||
            lower.contains(".jpeg") || lower.contains(".webp") ||
            lower.contains("images.")
    }

    private fun faviconFor(domain: String): String {
        return "https://www.google.com/s2/favicons?domain=$domain&sz=128"
    }

    private fun extractApproxCount(text: String): Long? {
        val m = COUNT_PATTERN.matcher(text)
        if (m.find()) {
            val num = m.group(1)?.replace(",", ".")?.toDoubleOrNull() ?: return null
            val unit = m.group(2)?.lowercase(Locale.ROOT).orEmpty()
            return when {
                unit.startsWith("m") -> (num * 1_000_000).toLong()
                unit.startsWith("k") || unit.startsWith("mill") -> (num * 1_000).toLong()
                else -> null
            }
        }
        return null
    }

    private fun parseDateMillis(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim()
        for (fmt in DATE_FORMATS) {
            try {
                val sdf = SimpleDateFormat(fmt, Locale.ENGLISH)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val d = sdf.parse(cleaned)
                if (d != null) return d.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun rewriteRansomwareTitleFr(rawTitle: String): String {
        val m = RANSOMWARE_TITLE_PATTERN.matcher(rawTitle)
        return if (m.find()) {
            val group = m.group(1)?.trim().orEmpty()
            val victim = m.group(2)?.trim().orEmpty()
            "Rançongiciel $group : nouvelle victime publiée ($victim)"
        } else {
            rawTitle
        }
    }

    private fun hash(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.take(8).joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val USER_AGENT = "FuitePulse/1.2 (Android; DataBreachMonitor)"

        private val LI_PATTERN = Pattern.compile("<li[^>]*>(.*?)</li>", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)
        private val RANSOMWARE_TITLE_PATTERN = Pattern.compile("^(.+?)\\s+has\\s+just\\s+published\\s+a\\s+new\\s+victim\\s*:\\s*(.+)$", Pattern.CASE_INSENSITIVE)
        private val IMG_SRC_PATTERN = Pattern.compile("<img[^>]+src=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE)
        private val SCRIPT_STYLE_PATTERN = Regex("<(script|style|noscript|svg|iframe)[^>]*>.*?</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        private val NAV_FOOTER_PATTERN = Regex("<(nav|footer|aside|form)[^>]*>.*?</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        private val ARTICLE_TAG_PATTERN = Pattern.compile("<article[^>]*>(.*?)</article>", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)
        private val P_TAG_PATTERN = Pattern.compile("<p[^>]*>(.*?)</p>", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)

        private val OG_PATTERNS = listOf(
            Pattern.compile("<meta[^>]+property=[\"']og:image[\"'][^>]+content=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE),
            Pattern.compile("<meta[^>]+content=[\"']([^\"']+)[\"'][^>]+property=[\"']og:image[\"']", Pattern.CASE_INSENSITIVE),
            Pattern.compile("<meta[^>]+name=[\"']twitter:image[\"'][^>]+content=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE),
            Pattern.compile("<meta[^>]+content=[\"']([^\"']+)[\"'][^>]+name=[\"']twitter:image[\"']", Pattern.CASE_INSENSITIVE)
        )

        private val COUNT_PATTERN = Pattern.compile("\\b(\\d+(?:[.,]\\d+)?)\\s*(millions?|m|k|mille)\\s+(?:de\\s+)?(?:comptes|clients|données|users|records|victims|emails|lignes)", Pattern.CASE_INSENSITIVE)

        private val BREACH_KEYWORDS = listOf(
            "fuite", "fuites", "breach", "leak", "leaked", "ransomware", "rançongiciel",
            "pirat", "données", "data", "compromis", "exfiltr", "vol de", "stolen",
            "base de données", "database", "hack", "pwned", "exposed", "violation",
            "cyberattaque", "cyberattack", "extortion", "dark web", "darkweb",
            "stealer", "credential", "infostealer", "victime", "victim", "sanction", "cnil"
        )

        private val STRICT_CYBER_KEYWORDS = listOf(
            "fuite", "fuites", "breach", "leak", "leaked", "ransomware", "rançongiciel",
            "cyber", "pirat", "hack", "malware", "botnet", "phishing", "hameçonnage",
            "ddos", "dark web", "darkweb", "exfiltr", "données personnelles", "personal data",
            "data protection", "protection des données", "violation de données", "rgpd", "gdpr",
            "infostealer", "stealer", "trojan", "cheval de troie", "zero-day", "0-day",
            "cve-", "vulnérabilité", "vulnerability", "faille", "intrusion", "compromis",
            "extortion", "extorsion", "credential", "mot de passe", "password", "spyware",
            "logiciel espion", "backdoor", "porte dérobée", "arnaque", "scam", "pwned",
            "base de données", "database", "sécurité informatique", "anssi", "cert-fr"
        )

        private val CRITICAL_KEYWORDS = listOf(
            "million", "milliards", "massive", "critique", "critical", "ransomware",
            "rançongiciel", "zero-day", "0-day", "fuite massive", "data breach", "banque", "santé", "hôpital"
        )

        private val SPONSORED_POST_MARKERS = listOf(
            "sponsored:", "[sponsored]", "sponsored post", "sponsored content", "sponsored by",
            "sponsorisé", "publi-rédactionnel", "publirédactionnel", "contenu partenaire",
            "partner content", "webinar:", "webinaire :", "advertisement", "promoted"
        )

        private val PROMO_PARAGRAPH_MARKERS = listOf(
            "cookie", "subscribe to", "all rights reserved", "tous droits réservés",
            "sponsored by", "this article is sponsored", "this post is sponsored",
            "sponsorisé par", "contenu sponsorisé", "contenu partenaire",
            "sign up for our newsletter", "abonnez-vous à notre newsletter",
            "presented by", "register for this webinar", "advertisement"
        )

        private val DATE_FORMATS = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd"
        )
    }
}
