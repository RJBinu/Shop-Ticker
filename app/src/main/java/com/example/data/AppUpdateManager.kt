package com.example.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class GitHubReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long?
)

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpdateAvailable(
        val currentVersion: String,
        val release: GitHubReleaseInfo
    ) : UpdateCheckState

    data class UpToDate(
        val currentVersion: String,
        val latestVersion: String,
        val releasePageUrl: String
    ) : UpdateCheckState

    data class Error(
        val message: String,
        val releasePageUrl: String? = null
    ) : UpdateCheckState
}

object AppUpdateManager {

    const val DEFAULT_REPO_SLUG = "RJBinu/Shop-Ticker"
    const val DEFAULT_RELEASES_URL = "https://github.com/RJBinu/Shop-Ticker/releases"

    private val SLUG_REGEX = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")

    fun parseRepoSlug(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val withoutPrefix = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .removePrefix("github.com/")
            .trim('/')

        val parts = withoutPrefix.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null

        val owner = parts[0]
        val repo = parts[1].removeSuffix(".git")
        val candidate = "$owner/$repo"
        return if (SLUG_REGEX.matches(candidate)) candidate else null
    }

    fun releasesPageUrl(repoSlug: String): String {
        return "https://github.com/$repoSlug/releases"
    }

    fun isNewerVersion(latestTag: String, currentVersionName: String): Boolean {
        val latestParts = parseNumericParts(latestTag)
        val currentParts = parseNumericParts(currentVersionName)
        if (latestParts.isEmpty() || currentParts.isEmpty()) return false

        val maxLen = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val latestVal = latestParts.getOrElse(i) { 0 }
            val currentVal = currentParts.getOrElse(i) { 0 }
            if (latestVal != currentVal) {
                return latestVal > currentVal
            }
        }
        return false
    }

    private fun parseNumericParts(version: String): List<Int> {
        val cleaned = version.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split('.').mapNotNull { segment ->
            segment.trim().takeWhile { it.isDigit() }.toIntOrNull()
        }
    }

    suspend fun fetchLatestRelease(repoSlug: String): Result<GitHubReleaseInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val apiUrl = URL("https://api.github.com/repos/$repoSlug/releases/latest")
                val conn = (apiUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "ShopTicker-Android")
                }

                try {
                    val code = conn.responseCode
                    if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                        error("No published releases found for $repoSlug.")
                    }
                    if (code !in 200..299) {
                        error("GitHub returned HTTP $code while checking updates.")
                    }

                    val bodyText = conn.inputStream.bufferedReader().use { it.readText() }
                    parseReleaseJson(bodyText, repoSlug)
                } finally {
                    conn.disconnect()
                }
            }
        }

    internal fun parseReleaseJson(jsonString: String, repoSlug: String): GitHubReleaseInfo {
        val json = JSONObject(jsonString)
        val tagName = json.optString("tag_name", "").ifBlank { json.optString("name", "") }
        val releaseName = json.optString("name", tagName).ifBlank { tagName }
        val body = json.optString("body", "").trim()
        val htmlUrl = json.optString("html_url", "").ifBlank { releasesPageUrl(repoSlug) }

        val assetsArray = json.optJSONArray("assets")
        var apkUrl: String? = null
        var apkName: String? = null
        var apkSize: Long? = null

        if (assetsArray != null) {
            for (i in 0 until assetsArray.length()) {
                val asset = assetsArray.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val downloadUrl = asset.optString("browser_download_url", "")
                if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                    apkUrl = downloadUrl
                    apkName = name
                    apkSize = asset.optLong("size", 0L).takeIf { it > 0L }
                    break
                }
            }
        }

        return GitHubReleaseInfo(
            tagName = tagName,
            releaseName = releaseName,
            releaseNotes = body,
            releasePageUrl = htmlUrl,
            apkDownloadUrl = apkUrl,
            apkFileName = apkName,
            apkSizeBytes = apkSize
        )
    }

    fun enqueueApkDownload(
        context: Context,
        downloadUrl: String,
        fileName: String
    ): Result<Long> = runCatching {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: error("System Download Manager is unavailable")
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._ -]"), "_").ifBlank {
            "shopticker-update.apk"
        }
        val request = DownloadManager.Request(Uri.parse(downloadUrl)).apply {
            setTitle("Shop Ticker Update")
            setDescription("Downloading $safeName")
            setMimeType("application/vnd.android.package-archive")
            setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            )
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
        }
        dm.enqueue(request)
    }

    fun formatByteSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(java.util.Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(java.util.Locale.US, "%.1f MB", mb)
    }
}
