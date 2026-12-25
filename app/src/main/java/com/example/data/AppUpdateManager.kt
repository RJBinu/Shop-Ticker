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
                val apiResult = fetchLatestReleaseFromApi(repoSlug)
                when (apiResult) {
                    is ApiFetchOutcome.Success -> apiResult.release
                    is ApiFetchOutcome.NotFound -> error("No published releases found for $repoSlug.")
                    is ApiFetchOutcome.RetryWithWebFallback -> {
                        val fallbackResult = fetchLatestReleaseFromWeb(repoSlug)
                        fallbackResult.getOrElse { fallbackErr ->
                            val detail = fallbackErr.message
                            if (!detail.isNullOrBlank() && !detail.startsWith("GitHub returned")) {
                                error(detail)
                            } else {
                                error(apiResult.fallbackMessage)
                            }
                        }
                    }
                    is ApiFetchOutcome.HttpFailure -> error(apiResult.message)
                }
            }
        }

    private sealed interface ApiFetchOutcome {
        data class Success(val release: GitHubReleaseInfo) : ApiFetchOutcome
        data object NotFound : ApiFetchOutcome
        data class RetryWithWebFallback(val fallbackMessage: String) : ApiFetchOutcome
        data class HttpFailure(val message: String) : ApiFetchOutcome
    }

    private fun fetchLatestReleaseFromApi(repoSlug: String): ApiFetchOutcome {
        val apiUrl = URL("https://api.github.com/repos/$repoSlug/releases/latest")
        val conn = (apiUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "ShopTicker-Android")
        }

        return try {
            val code = conn.responseCode
            when {
                code in 200..299 -> {
                    val bodyText = conn.inputStream.bufferedReader().use { it.readText() }
                    ApiFetchOutcome.Success(parseReleaseJson(bodyText, repoSlug))
                }
                code == HttpURLConnection.HTTP_NOT_FOUND -> ApiFetchOutcome.NotFound
                code == HttpURLConnection.HTTP_FORBIDDEN || code == 429 -> {
                    ApiFetchOutcome.RetryWithWebFallback(
                        formatRateLimitOrForbiddenMessage(code)
                    )
                }
                else -> ApiFetchOutcome.HttpFailure(
                    "GitHub returned HTTP $code while checking updates."
                )
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun fetchLatestReleaseFromWeb(repoSlug: String): Result<GitHubReleaseInfo> = runCatching {
        val latestUrl = URL("https://github.com/$repoSlug/releases/latest")
        val conn = (latestUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = false
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "ShopTicker-Android")
            setRequestProperty("Accept", "text/html")
        }

        val resolvedUrl = try {
            val code = conn.responseCode
            when {
                code in 300..399 -> {
                    val location = conn.getHeaderField("Location").orEmpty().trim()
                    if (location.isEmpty()) {
                        error("Unable to resolve latest release from GitHub.")
                    }
                    if (location.startsWith("http://") || location.startsWith("https://")) {
                        location
                    } else {
                        URL(latestUrl, location).toString()
                    }
                }
                code in 200..299 -> conn.url.toString()
                code == HttpURLConnection.HTTP_NOT_FOUND -> {
                    error("No published releases found for $repoSlug.")
                }
                code == HttpURLConnection.HTTP_FORBIDDEN || code == 429 -> {
                    error(formatRateLimitOrForbiddenMessage(code))
                }
                else -> error("GitHub returned HTTP $code while checking updates.")
            }
        } finally {
            conn.disconnect()
        }

        if (resolvedUrl.contains("/login", ignoreCase = true)) {
            error("This GitHub repository requires sign-in to check updates.")
        }

        val tagName = parseTagFromReleaseUrl(resolvedUrl)
            ?: error("No published releases found for $repoSlug.")
        val releasePageUrl = "https://github.com/$repoSlug/releases/tag/$tagName"

        val apkAsset = runCatching {
            fetchApkAssetFromExpandedAssets(repoSlug, tagName)
        }.getOrNull()

        GitHubReleaseInfo(
            tagName = tagName,
            releaseName = tagName,
            releaseNotes = "",
            releasePageUrl = releasePageUrl,
            apkDownloadUrl = apkAsset?.downloadUrl,
            apkFileName = apkAsset?.fileName,
            apkSizeBytes = null
        )
    }

    private fun fetchApkAssetFromExpandedAssets(repoSlug: String, tagName: String): ApkAssetLink? {
        val encodedTag = java.net.URLEncoder.encode(tagName, "UTF-8").replace("+", "%20")
        val assetsUrl = URL("https://github.com/$repoSlug/releases/expanded_assets/$encodedTag")
        val conn = (assetsUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", "ShopTicker-Android")
            setRequestProperty("Accept", "text/html")
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            val html = conn.inputStream.bufferedReader().use { it.readText() }
            parseApkAssetFromExpandedAssetsHtml(html, repoSlug)
        } finally {
            conn.disconnect()
        }
    }

    internal data class ApkAssetLink(
        val fileName: String,
        val downloadUrl: String
    )

    internal fun parseTagFromReleaseUrl(url: String): String? {
        val marker = "/releases/tag/"
        val idx = url.indexOf(marker, ignoreCase = true)
        if (idx < 0) return null
        val rawTag = url.substring(idx + marker.length)
            .substringBefore('?')
            .substringBefore('#')
            .trim('/')
            .trim()
        if (rawTag.isEmpty()) return null
        return runCatching {
            java.net.URLDecoder.decode(rawTag, "UTF-8")
        }.getOrDefault(rawTag).takeIf { it.isNotBlank() }
    }

    internal fun parseApkAssetFromExpandedAssetsHtml(
        html: String,
        repoSlug: String
    ): ApkAssetLink? {
        val escapedSlug = Regex.escape(repoSlug)
        val hrefRegex = Regex(
            """href=["'](/$escapedSlug/releases/download/[^"']+\.apk)["']""",
            RegexOption.IGNORE_CASE
        )
        val match = hrefRegex.find(html) ?: return null
        val relativePath = match.groupValues[1]
        val fullUrl = "https://github.com$relativePath"
        val rawFileName = relativePath.substringAfterLast('/')
        val decodedName = runCatching {
            java.net.URLDecoder.decode(rawFileName, "UTF-8")
        }.getOrDefault(rawFileName)
        if (decodedName.isBlank()) return null
        return ApkAssetLink(
            fileName = decodedName,
            downloadUrl = fullUrl
        )
    }

    internal fun formatRateLimitOrForbiddenMessage(httpCode: Int): String {
        return when (httpCode) {
            HttpURLConnection.HTTP_FORBIDDEN, 429 -> {
                "GitHub rate limit reached while checking updates. Please try again shortly or open GitHub Releases."
            }
            else -> "GitHub returned HTTP $httpCode while checking updates."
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
