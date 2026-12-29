package com.fuitepulse.android.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Moteur de traduction 100 % Kotlin pur (zéro librairie native JNI, zéro crash ABI/Play Services).
 * Combine dictionnaire cybersécurité FR complet + traduction neuronale HTTPS + cache disque persistant.
 */
class FrenchTranslator(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("fuitepulse_fr_cache", Context.MODE_PRIVATE)
    private val gson = Gson()

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val memoryCache = ConcurrentHashMap<String, String>()
    private val httpLimiter = Semaphore(4)

    init {
        loadCacheFromDisk()
    }

    fun isOfflineModelReady(): Boolean = true

    suspend fun translateBreach(item: BreachItem): BreachItem {
        if (!item.needsTranslation || item.isTranslated) return item

        val source = BreachSources.byId[item.sourceId]
        if (source?.language == "FR") {
            return item.copy(needsTranslation = false)
        }

        val translatedTitle = translateText(item.title)
        val translatedSummary = translateText(item.summary)
        val translatedClasses = item.dataClasses.map { dc ->
            val mapped = FrenchDictionary.translateDataClassOrNull(dc)
            mapped ?: if (looksEnglish(dc)) translateText(dc) else dc
        }

        val changed = translatedTitle != item.title || translatedSummary != item.summary
        return item.copy(
            originalTitle = if (changed) item.title else item.originalTitle,
            originalSummary = if (changed) item.summary else item.originalSummary,
            title = translatedTitle,
            summary = translatedSummary,
            dataClasses = translatedClasses,
            needsTranslation = false,
            isTranslated = changed
        )
    }

    suspend fun translateParagraphs(body: String): String {
        val parts = body.split("\n\n").map { it.trim() }.filter { it.isNotBlank() }
        if (parts.isEmpty()) return body
        return parts.map { part -> translateText(part) }.joinToString("\n\n")
    }

    suspend fun translateText(text: String): String = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.length < 3) return@withContext clean

        val key = sha256(clean)
        memoryCache[key]?.let { return@withContext it }

        val remote = try {
            httpLimiter.withPermit {
                translateWithGoogleHttps(clean) ?: translateWithMyMemory(clean)
            }
        } catch (_: Throwable) {
            null
        }
        if (!remote.isNullOrBlank()) {
            putCache(key, remote)
            return@withContext remote
        }

        clean
    }

    private fun translateWithGoogleHttps(text: String): String? {
        return try {
            val encoded = URLEncoder.encode(text.take(900), "UTF-8")
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=fr&dt=t&q=$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FuitePulse/1.3 (Android)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                val root = JsonParser.parseString(body).asJsonArray
                val segments = root.get(0).asJsonArray
                val sb = StringBuilder()
                for (el in segments) {
                    val part = el.asJsonArray.get(0)
                    if (!part.isJsonNull) {
                        sb.append(part.asString)
                    }
                }
                sb.toString().trim().takeIf { it.isNotBlank() }
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun translateWithMyMemory(text: String): String? {
        return try {
            val encoded = URLEncoder.encode(text.take(450), "UTF-8")
            val url = "https://api.mymemory.translated.net/get?q=$encoded&langpair=en|fr"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FuitePulse/1.3 (Android)")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                val obj = JsonParser.parseString(body).asJsonObject
                val status = obj.get("responseStatus")?.asInt ?: 0
                if (status != 200) return null
                val translated = obj.getAsJsonObject("responseData")
                    ?.get("translatedText")?.asString?.trim()
                if (!translated.isNullOrBlank() && !translated.contains("MYMEMORY WARNING", true)) {
                    translated
                } else {
                    null
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun looksEnglish(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return lower.any { it in 'a'..'z' } &&
            !lower.any { it in "éèêëàâäîïôöùûüçœ" }
    }

    private fun putCache(key: String, value: String) {
        memoryCache[key] = value
        if (memoryCache.size % 10 == 0) {
            saveCacheToDisk()
        }
    }

    fun persistCache() {
        saveCacheToDisk()
    }

    private fun loadCacheFromDisk() {
        try {
            val raw = prefs.getString(KEY_MAP, null) ?: return
            val type = object : TypeToken<Map<String?, String?>>() {}.type
            val map: Map<String?, String?> = gson.fromJson(raw, type) ?: return
            map.forEach { (k, v) ->
                if (k != null && v != null) memoryCache[k] = v
            }
        } catch (_: Throwable) {
            prefs.edit().remove(KEY_MAP).apply()
        }
    }

    private fun saveCacheToDisk() {
        try {
            val snapshot = memoryCache.entries.take(500).associate { it.key to it.value }
            prefs.edit().putString(KEY_MAP, gson.toJson(snapshot)).apply()
        } catch (_: Throwable) {
        }
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.take(10).joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val KEY_MAP = "fr_translations_v2"
    }
}

object FrenchDictionary {

    private val dataClassMap: Map<String, String> = mapOf(
        "account balances" to "Soldes bancaires",
        "address book contacts" to "Contacts du carnet",
        "age groups" to "Tranches d'âge",
        "ages" to "Âges",
        "apps installed on devices" to "Applications installées",
        "astrological signs" to "Signes astrologiques",
        "audio recordings" to "Enregistrements audio",
        "auth tokens" to "Jetons d'authentification",
        "avatars" to "Avatars",
        "bank account numbers" to "IBAN / Comptes bancaires",
        "banking pins" to "Codes PIN bancaires",
        "beauty ratings" to "Évaluations",
        "biometric data" to "Données biométriques",
        "bios" to "Biographies",
        "browser user agent details" to "Détails du navigateur",
        "browsing histories" to "Historiques de navigation",
        "buying preferences" to "Préférences d'achat",
        "car ownership statuses" to "Infos véhicules",
        "career levels" to "Niveaux de carrière",
        "cellular network names" to "Opérateurs mobiles",
        "charitable donations" to "Dons caritatifs",
        "chat logs" to "Historiques de discussion",
        "credit card cvv" to "Cryptogrammes CVV",
        "credit cards" to "Cartes bancaires",
        "credit status information" to "Infos de crédit",
        "cryptocurrency wallet hashes" to "Portefeuilles crypto",
        "customer feedback" to "Avis clients",
        "customer interactions" to "Échanges clients",
        "dates of birth" to "Dates de naissance",
        "deceased date" to "Dates de décès",
        "deceased statuses" to "Statuts de décès",
        "device information" to "Infos appareil",
        "device serial numbers" to "Numéros de série",
        "device usage tracking data" to "Suivi d'utilisation",
        "drinking habits" to "Habitudes",
        "driver's licenses" to "Permis de conduire",
        "drug habits" to "Données sensibles",
        "eating habits" to "Habitudes alimentaires",
        "education levels" to "Niveaux d'études",
        "email addresses" to "Adresses e-mail",
        "email messages" to "Messages e-mail",
        "employers" to "Employeurs",
        "encrypted keys" to "Clés chiffrées",
        "ethnicities" to "Origines",
        "family members' names" to "Noms de la famille",
        "family plans" to "Situations familiales",
        "family structure" to "Composition familiale",
        "financial investments" to "Investissements",
        "financial transactions" to "Transactions financières",
        "fitness levels" to "Données forme/santé",
        "genders" to "Genre",
        "geographic locations" to "Localisations",
        "government issued ids" to "Pièces d'identité",
        "health insurance information" to "Assurance santé",
        "historical passwords" to "Anciens mots de passe",
        "hiv statuses" to "Données médicales",
        "home loan information" to "Prêts immobiliers",
        "home ownership statuses" to "Statuts immobiliers",
        "homepage urls" to "Sites personnels",
        "imei numbers" to "Numéros IMEI",
        "imsi numbers" to "Numéros IMSI",
        "income levels" to "Revenus",
        "instant messenger identities" to "Messageries instantanées",
        "ip addresses" to "Adresses IP",
        "job applications" to "Candidatures",
        "job titles" to "Intitulés de poste",
        "licence plates" to "Plaques d'immatriculation",
        "living costs" to "Dépenses",
        "login histories" to "Historiques de connexion",
        "mac addresses" to "Adresses MAC",
        "marital statuses" to "Situations matrimoniales",
        "mnemonic phrases" to "Phrases secrètes",
        "mothers maiden names" to "Noms de jeune fille",
        "names" to "Noms & Prénoms",
        "nationalities" to "Nationalités",
        "net worths" to "Patrimoines",
        "nicknames" to "Pseudonymes",
        "occupations" to "Professions",
        "parenting plans" to "Infos familiales",
        "partial credit card data" to "Données partielles de CB",
        "partial dates of birth" to "Dates de naissance partielles",
        "passport numbers" to "Numéros de passeport",
        "password hints" to "Indices de mot de passe",
        "password strengths" to "Robustesse mot de passe",
        "passwords" to "Mots de passe",
        "payment histories" to "Historiques de paiement",
        "payment methods" to "Moyens de paiement",
        "personal descriptions" to "Descriptions personnelles",
        "personal health data" to "Données de santé",
        "personal interests" to "Centres d'intérêt",
        "phone numbers" to "Numéros de téléphone",
        "photos" to "Photos",
        "physical addresses" to "Adresses postales",
        "physical attributes" to "Caractéristiques physiques",
        "pins" to "Codes PIN",
        "places of birth" to "Lieux de naissance",
        "political donations" to "Dons politiques",
        "political views" to "Opinions politiques",
        "private messages" to "Messages privés",
        "professional skills" to "Compétences pro",
        "profile photos" to "Photos de profil",
        "purchases" to "Historiques d'achats",
        "purchasing habits" to "Habitudes d'achat",
        "races" to "Origines",
        "recovery email addresses" to "E-mails de récupération",
        "relationship statuses" to "Statuts relationnels",
        "religions" to "Religions",
        "reward program balances" to "Points de fidélité",
        "salutations" to "Civilités",
        "school grades (class levels)" to "Niveaux scolaires",
        "security questions and answers" to "Questions de sécurité",
        "sexual fetishes" to "Vie privée",
        "sexual orientations" to "Orientations",
        "smoking habits" to "Habitudes",
        "sms messages" to "Messages SMS",
        "social connections" to "Relations sociales",
        "social media profiles" to "Profils réseaux sociaux",
        "social security numbers" to "Numéros de Sécurité sociale",
        "spoken languages" to "Langues parlées",
        "support tickets" to "Tickets de support",
        "survey results" to "Réponses aux sondages",
        "taxation records" to "Données fiscales",
        "time zones" to "Fuseaux horaires",
        "travel habits" to "Voyages",
        "user statuses" to "Statuts utilisateur",
        "user website urls" to "Liens web",
        "usernames" to "Identifiants",
        "utility bills" to "Factures",
        "vehicle details" to "Détails véhicules",
        "vehicle identification numbers (vins)" to "Numéros VIN",
        "website activity" to "Activité web",
        "work habits" to "Infos professionnelles",
        "years of birth" to "Années de naissance",
        "years of professional experience" to "Expérience pro"
    )

    private val countryMap: Map<String, String> = mapOf(
        "FR" to "France",
        "US" to "États-Unis",
        "GB" to "Royaume-Uni",
        "UK" to "Royaume-Uni",
        "DE" to "Allemagne",
        "ES" to "Espagne",
        "IT" to "Italie",
        "PT" to "Portugal",
        "BE" to "Belgique",
        "CH" to "Suisse",
        "CA" to "Canada",
        "NL" to "Pays-Bas",
        "BR" to "Brésil",
        "AU" to "Australie",
        "JP" to "Japon",
        "IN" to "Inde",
        "MX" to "Mexique",
        "PL" to "Pologne",
        "SE" to "Suède",
        "NO" to "Norvège",
        "FI" to "Finlande",
        "DK" to "Danemark",
        "IE" to "Irlande",
        "AT" to "Autriche",
        "KR" to "Corée du Sud",
        "SG" to "Singapour",
        "AE" to "Émirats arabes unis",
        "ZA" to "Afrique du Sud",
        "AR" to "Argentine",
        "CL" to "Chili",
        "CO" to "Colombie",
        "TW" to "Taïwan",
        "TR" to "Turquie",
        "IL" to "Israël",
        "NZ" to "Nouvelle-Zélande",
        "LU" to "Luxembourg",
        "MA" to "Maroc",
        "TN" to "Tunisie",
        "DZ" to "Algérie"
    )

    fun translateDataClassOrNull(raw: String): String? {
        return dataClassMap[raw.trim().lowercase(Locale.ROOT)]
    }

    fun translateCountryOrTag(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val upper = raw.trim().uppercase(Locale.ROOT)
        return countryMap[upper] ?: raw.trim()
    }
}
