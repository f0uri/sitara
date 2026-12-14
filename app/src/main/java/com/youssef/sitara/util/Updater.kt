package com.youssef.sitara.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

@Serializable
data class Release(
    val version: String = "",
    val notes: String? = null,
    val apkUrl: String = "",
)

@Serializable
private data class GhAsset(
    @SerialName("browser_download_url") val url: String = "",
    val name: String = "",
)

@Serializable
private data class GhRelease(
    @SerialName("tag_name") val tag: String = "",
    val body: String? = null,
    val assets: List<GhAsset> = emptyList(),
)

enum class InstallResult { LAUNCHED, NEEDS_PERMISSION, BAD_SIGNATURE, FAILED }

/**
 * Updates come from this repository's GitHub releases and nowhere else.
 *
 * Three rules, all of them enforced here rather than hoped for: the release is only ever read
 * over https from a GitHub host, the download has to stay on GitHub after redirects, and the
 * APK is refused unless it carries this package name and the same signer as the copy already
 * installed. A substituted response, a redirect off GitHub or an HTML error page therefore
 * ends before the install prompt instead of after it.
 */
class Updater(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun latest(): Release = withContext(Dispatchers.IO) {
        val conn = (URL(LATEST_RELEASE).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Accept", "application/vnd.github+json")
            connectTimeout = 15000
            readTimeout = 15000
        }
        try {
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            val release = json.decodeFromString<GhRelease>(body)
            val apk = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                ?: throw IllegalStateException("release has no apk")
            Release(
                version = release.tag.removePrefix("v"),
                notes = release.body,
                apkUrl = apk.url,
            )
        } finally {
            conn.disconnect()
        }
    }

    suspend fun download(url: String, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            val target = trustedUrl(url) ?: throw IllegalArgumentException("untrusted update url")
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val file = File(dir, "sitara-update.apk")
            val conn = (target.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 30000
                readTimeout = 120000
            }
            try {
                if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
                if (!isGitHubHost(conn.url?.host)) throw IllegalStateException("redirected off GitHub")
                val total = conn.contentLengthLong
                if (total > MAX_BYTES) throw IllegalStateException("update too large")
                var read = 0L
                var lastPercent = -1
                conn.inputStream.use { input ->
                    file.outputStream().use { out ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            read += count
                            if (read > MAX_BYTES) throw IllegalStateException("update too large")
                            out.write(buffer, 0, count)
                            if (total > 0) {
                                val percent = ((read * 100) / total).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    onProgress(percent)
                                }
                            }
                        }
                    }
                }
                file
            } finally {
                conn.disconnect()
            }
        }

    fun install(apk: File): InstallResult {
        if (!isSignedByThisApp(apk)) {
            apk.delete()
            return InstallResult.BAD_SIGNATURE
        }
        val manager = context.packageManager
        if (!manager.canRequestPackageInstalls()) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + context.packageName)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            return InstallResult.NEEDS_PERMISSION
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", apk)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallResult.LAUNCHED
        }.getOrDefault(InstallResult.FAILED)
    }

    /** True only for this package, signed by the same certificate as the installed copy. */
    fun isSignedByThisApp(apk: File): Boolean {
        if (!apk.isFile || apk.length() == 0L) return false
        val manager = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val archive = runCatching { manager.getPackageArchiveInfo(apk.absolutePath, flags) }
            .getOrNull() ?: return false
        if (archive.packageName != context.packageName) return false
        val incoming = digests(archive) ?: return false
        val installed = runCatching { manager.getPackageInfo(context.packageName, flags) }
            .getOrNull() ?: return false
        val current = digests(installed) ?: return false
        return incoming.isNotEmpty() && incoming == current
    }

    private fun digests(info: android.content.pm.PackageInfo): Set<String>? {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: return null
        if (signatures.isEmpty()) return null
        return signatures.mapNotNull { signature ->
            runCatching {
                MessageDigest.getInstance("SHA-256")
                    .digest(signature.toByteArray())
                    .joinToString("") { byte -> String.format(Locale.ROOT, "%02x", byte) }
            }.getOrNull()
        }.toSet()
    }

    private fun trustedUrl(raw: String): URL? = runCatching {
        val url = URL(raw)
        if (!url.protocol.equals("https", ignoreCase = true)) return@runCatching null
        if (!isGitHubHost(url.host)) return@runCatching null
        url
    }.getOrNull()

    private fun isGitHubHost(host: String?): Boolean {
        val name = host?.lowercase(Locale.ROOT) ?: return false
        return name == "github.com" || name.endsWith(".github.com") ||
            name == "githubusercontent.com" || name.endsWith(".githubusercontent.com")
    }

    companion object {
        private const val LATEST_RELEASE = "https://api.github.com/repos/f0uri/sitara/releases/latest"

        /** An APK for this app is well under 30 MB; anything past this is not our update. */
        private const val MAX_BYTES = 200L * 1024 * 1024

        /** 1.0.1 > 1.0.0, and a non-numeric tag never looks newer. */
        fun isNewerVersion(latest: String, current: String): Boolean = Version.isNewer(latest, current)
    }
}
