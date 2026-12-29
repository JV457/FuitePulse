package com.fuitepulse.android.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val apkUrl: String,
    val apkFileName: String,
    val sizeBytes: Long
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val info: UpdateInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

sealed class UpdateInstallResult {
    data object InstallerLaunched : UpdateInstallResult()
    data object NeedsInstallPermission : UpdateInstallResult()
    data class Error(val message: String) : UpdateInstallResult()
}

class AppUpdater {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun checkForUpdate(currentVersionName: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "FuitePulse/$currentVersionName (Android)")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext UpdateCheckResult.Error("Impossible de contacter GitHub (HTTP ${resp.code})")
                }
                val body = resp.body?.string().orEmpty()
                val obj = JsonParser.parseString(body).asJsonObject
                val tag = obj.get("tag_name")?.asString?.trim().orEmpty()
                val remoteVersion = tag.removePrefix("v").removePrefix("V")
                if (remoteVersion.isBlank()) {
                    return@withContext UpdateCheckResult.Error("Version distante invalide")
                }

                if (!isRemoteNewer(remoteVersion, currentVersionName)) {
                    return@withContext UpdateCheckResult.UpToDate(currentVersionName)
                }

                val assets = obj.getAsJsonArray("assets")
                var apkUrl: String? = null
                var apkName = "FuitePulse-$tag-signed.apk"
                var apkSize = 0L

                if (assets != null) {
                    for (el in assets) {
                        val a = el.asJsonObject
                        val name = a.get("name")?.asString.orEmpty()
                        val dlUrl = a.get("browser_download_url")?.asString.orEmpty()
                        if (name.endsWith(".apk", ignoreCase = true) &&
                            dlUrl.startsWith("https://github.com/$REPO_SLUG/")
                        ) {
                            apkUrl = dlUrl
                            apkName = name
                            apkSize = a.get("size")?.asLong ?: 0L
                            break
                        }
                    }
                }

                if (apkUrl.isNullOrBlank()) {
                    return@withContext UpdateCheckResult.Error("Aucun fichier APK trouvé pour $tag")
                }

                val title = obj.get("name")?.asString?.trim().orEmpty().ifBlank { "FuitePulse $tag" }
                val notes = obj.get("body")?.asString?.trim().orEmpty()
                    .ifBlank { "Nouvelle version signée disponible sur GitHub." }

                UpdateCheckResult.UpdateAvailable(
                    UpdateInfo(
                        tagName = tag,
                        versionName = remoteVersion,
                        title = title,
                        releaseNotes = notes,
                        apkUrl = apkUrl,
                        apkFileName = apkName,
                        sizeBytes = apkSize
                    )
                )
            }
        } catch (t: Throwable) {
            UpdateCheckResult.Error(t.message?.take(80) ?: "Erreur réseau lors de la vérification")
        }
    }

    /**
     * Télécharge l'APK dans cacheDir/updates/ puis vérifie cryptographiquement :
     * 1) que le packageId est exactement com.fuitepulse.android
     * 2) que la signature SHA-256 de l'APK téléchargé est IDENTIQUE au certificat de l'application installée.
     */
    suspend fun downloadAndVerifyApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (!info.apkUrl.startsWith("https://github.com/$REPO_SLUG/")) {
                return@withContext Result.failure(SecurityException("Source APK non autorisée"))
            }

            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Nettoyer les anciens APK téléchargés
            updatesDir.listFiles()?.forEach { it.delete() }

            val targetFile = File(updatesDir, "fuitepulse-${info.versionName}.apk")
            val req = Request.Builder()
                .url(info.apkUrl)
                .header("User-Agent", "FuitePulse-Updater/1.5 (Android)")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Téléchargement échoué (HTTP ${resp.code})"))
                }
                val body = resp.body ?: return@withContext Result.failure(IllegalStateException("Fichier APK vide"))
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: info.sizeBytes

                body.byteStream().use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buf = ByteArray(16_384)
                        var downloaded = 0L
                        var lastPct = -1
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                        output.flush()
                    }
                }
            }

            onProgress(100)

            // Vérification cryptographique de la signature de l'APK téléchargé
            val sigCheck = verifyApkMatchesInstalledSigner(context, targetFile)
            if (sigCheck != null) {
                targetFile.delete()
                return@withContext Result.failure(SecurityException(sigCheck))
            }

            Result.success(targetFile)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): UpdateInstallResult {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                return UpdateInstallResult.NeedsInstallPermission
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(installIntent)
            UpdateInstallResult.InstallerLaunched
        } catch (t: Throwable) {
            UpdateInstallResult.Error(t.message?.take(80) ?: "Impossible d'ouvrir l'installateur Android")
        }
    }

    private fun verifyApkMatchesInstalledSigner(context: Context, apkFile: File): String? {
        val pm = context.packageManager
        val installedSha = readInstalledCertSha256(context)
            ?: return "Certificat de l'application introuvable"

        val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
        } ?: return "Le fichier téléchargé n'est pas un APK Android valide"

        if (archiveInfo.packageName != context.packageName) {
            return "Identifiant d'application différent (${archiveInfo.packageName})"
        }

        val apkSigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.signatures?.firstOrNull()?.toByteArray()
        } ?: return "Signature de l'APK téléchargé absente"

        val apkSha = sha256Hex(apkSigBytes)
        if (!apkSha.equals(installedSha, ignoreCase = true)) {
            return "Signature cryptographique différente — installation bloquée par sécurité"
        }
        return null
    }

    private fun readInstalledCertSha256(context: Context): String? {
        return try {
            val pm = context.packageManager
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            }
            val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.signatures?.firstOrNull()?.toByteArray()
            } ?: return null
            sha256Hex(sigBytes)
        } catch (_: Throwable) {
            null
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        return MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val REPO_SLUG = "JV457/FuitePulse"
        private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_SLUG/releases/latest"

        fun isRemoteNewer(remote: String, current: String): Boolean {
            val rParts = remote.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val cParts = current.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val maxLen = maxOf(rParts.size, cParts.size)
            for (i in 0 until maxLen) {
                val r = rParts.getOrElse(i) { 0 }
                val c = cParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
            return false
        }
    }
}
