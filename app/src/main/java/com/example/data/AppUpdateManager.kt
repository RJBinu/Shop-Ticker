package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class GitHubReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val releaseNotes: String,
    val releasePageUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long?,
    val isPreRelease: Boolean = false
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

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(
        val progress: Float?,
        val downloadedBytes: Long,
        val totalBytes: Long?
    ) : UpdateDownloadState

    data class ReadyToInstall(
        val apkFile: File,
        val fileName: String,
        val sizeBytes: Long
    ) : UpdateDownloadState

    data class Failed(
        val message: String
    ) : UpdateDownloadState
}

sealed interface InstallLaunchResult {
    data object Launched : InstallLaunchResult
    data object NeedsPermission : InstallLaunchResult
    data class Failed(val message: String) : InstallLaunchResult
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

    fun isTestBuild(): Boolean {
        return BuildConfig.IS_TEST_BUILD ||
            BuildConfig.VERSION_NAME.contains("test", ignoreCase = true)
    }

    fun isNewerVersion(latestTag: String, currentVersionName: String): Boolean {
        val cmp = compareVersionTags(latestTag, currentVersionName) ?: return false
        return cmp > 0
    }

    internal fun compareVersionTags(a: String, b: String): Int? {
        val aParts = parseNumericParts(a)
        val bParts = parseNumericParts(b)
        if (aParts.isEmpty() || bParts.isEmpty()) return null

        val maxLen = maxOf(aParts.size, bParts.size)
        for (i in 0 until maxLen) {
            val aVal = aParts.getOrElse(i) { 0 }
            val bVal = bParts.getOrElse(i) { 0 }
            if (aVal != bVal) {
                return aVal.compareTo(bVal)
            }
        }
        return 0
    }

    private fun parseNumericParts(version: String): List<Int> {
        val strippedPrefix = version.trim()
            .replace(Regex("^(?:test|beta|alpha|rc)[-_ .]*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("^v(?:er)?[-_ .]*", RegexOption.IGNORE_CASE), "")
        val cleaned = strippedPrefix
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split('.').mapNotNull { segment ->
            segment.trim().takeWhile { it.isDigit() }.toIntOrNull()
        }
    }

    suspend fun fetchLatestRelease(
        repoSlug: String,
        includePreReleases: Boolean = isTestBuild()
    ): Result<GitHubReleaseInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val apiResult = if (includePreReleases) {
                    fetchLatestTestPreReleaseFromApi(repoSlug)
                } else {
                    fetchLatestReleaseFromApi(repoSlug)
                }
                when (apiResult) {
                    is ApiFetchOutcome.Success -> apiResult.release
                    is ApiFetchOutcome.NotFound -> error(
                        if (includePreReleases) {
                            "No published test pre-releases found for $repoSlug."
                        } else {
                            "No published releases found for $repoSlug."
                        }
                    )
                    is ApiFetchOutcome.RetryWithWebFallback -> {
                        val fallbackResult = if (includePreReleases) {
                            fetchLatestTestPreReleaseFromWeb(repoSlug)
                        } else {
                            fetchLatestReleaseFromWeb(repoSlug)
                        }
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

    private fun fetchLatestTestPreReleaseFromApi(repoSlug: String): ApiFetchOutcome {
        val apiUrl = URL("https://api.github.com/repos/$repoSlug/releases?per_page=20")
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
                    val selected = selectLatestTestPreReleaseFromJsonArray(bodyText, repoSlug)
                    if (selected != null) {
                        ApiFetchOutcome.Success(selected)
                    } else {
                        ApiFetchOutcome.NotFound
                    }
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

    internal fun selectLatestTestPreReleaseFromJsonArray(
        jsonArrayString: String,
        repoSlug: String
    ): GitHubReleaseInfo? {
        val array = JSONArray(jsonArrayString)
        val candidates = mutableListOf<Pair<Int, GitHubReleaseInfo>>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optBoolean("draft", false)) continue
            val tagName = obj.optString("tag_name", "").ifBlank { obj.optString("name", "") }
            val isPre = obj.optBoolean("prerelease", false) ||
                tagName.startsWith("test", ignoreCase = true)
            if (!isPre) continue
            val parsed = parseReleaseJson(obj.toString(), repoSlug, preferTestApk = true)
                .copy(isPreRelease = true)
            candidates.add(i to parsed)
        }
        if (candidates.isEmpty()) return null

        return candidates.sortedWith { (idxA, relA), (idxB, relB) ->
            val hasApkA = relA.apkDownloadUrl != null
            val hasApkB = relB.apkDownloadUrl != null
            if (hasApkA != hasApkB) return@sortedWith if (hasApkA) -1 else 1
            val versionCmp = compareVersionTags(relB.tagName, relA.tagName)
            if (versionCmp != null && versionCmp != 0) return@sortedWith versionCmp
            idxA.compareTo(idxB)
        }.first().second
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
            apkSizeBytes = null,
            isPreRelease = false
        )
    }

    private fun fetchLatestTestPreReleaseFromWeb(repoSlug: String): Result<GitHubReleaseInfo> = runCatching {
        val releasesUrl = URL("https://github.com/$repoSlug/releases")
        val conn = (releasesUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", "ShopTicker-Android")
            setRequestProperty("Accept", "text/html")
        }

        val html = try {
            val code = conn.responseCode
            when {
                code in 200..299 -> {
                    if (conn.url.toString().contains("/login", ignoreCase = true)) {
                        error("This GitHub repository requires sign-in to check updates.")
                    }
                    conn.inputStream.bufferedReader().use { it.readText() }
                }
                code == HttpURLConnection.HTTP_NOT_FOUND -> {
                    error("No published test pre-releases found for $repoSlug.")
                }
                code == HttpURLConnection.HTTP_FORBIDDEN || code == 429 -> {
                    error(formatRateLimitOrForbiddenMessage(code))
                }
                else -> error("GitHub returned HTTP $code while checking updates.")
            }
        } finally {
            conn.disconnect()
        }

        val tagName = parseLatestTestTagFromReleasesHtml(html, repoSlug)
            ?: error("No published test pre-releases found for $repoSlug.")
        val releasePageUrl = "https://github.com/$repoSlug/releases/tag/$tagName"

        val apkAsset = runCatching {
            fetchApkAssetFromExpandedAssets(repoSlug, tagName, preferTestApk = true)
        }.getOrNull()

        GitHubReleaseInfo(
            tagName = tagName,
            releaseName = tagName,
            releaseNotes = "",
            releasePageUrl = releasePageUrl,
            apkDownloadUrl = apkAsset?.downloadUrl,
            apkFileName = apkAsset?.fileName,
            apkSizeBytes = null,
            isPreRelease = true
        )
    }

    private fun fetchApkAssetFromExpandedAssets(
        repoSlug: String,
        tagName: String,
        preferTestApk: Boolean = false
    ): ApkAssetLink? {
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
            parseApkAssetFromExpandedAssetsHtml(html, repoSlug, preferTestApk = preferTestApk)
        } finally {
            conn.disconnect()
        }
    }

    internal data class ApkAssetLink(
        val fileName: String,
        val downloadUrl: String
    )

    internal fun parseLatestTestTagFromReleasesHtml(
        html: String,
        repoSlug: String
    ): String? {
        val escapedSlug = Regex.escape(repoSlug)
        val tagRegex = Regex(
            """href=["']/$escapedSlug/releases/tag/([^"'?#]+)["']""",
            RegexOption.IGNORE_CASE
        )
        val tags = tagRegex.findAll(html)
            .mapNotNull { match ->
                val rawTag = match.groupValues[1].trim('/').trim()
                runCatching {
                    java.net.URLDecoder.decode(rawTag, "UTF-8")
                }.getOrDefault(rawTag).takeIf { it.isNotBlank() }
            }
            .distinct()
            .filter { it.startsWith("test", ignoreCase = true) }
            .toList()
        if (tags.isEmpty()) return null
        return tags.sortedWith { a, b ->
            compareVersionTags(b, a) ?: 0
        }.first()
    }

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
        repoSlug: String,
        preferTestApk: Boolean = false
    ): ApkAssetLink? {
        val escapedSlug = Regex.escape(repoSlug)
        val hrefRegex = Regex(
            """href=["'](/$escapedSlug/releases/download/[^"']+\.apk)["']""",
            RegexOption.IGNORE_CASE
        )
        val matches = hrefRegex.findAll(html).mapNotNull { match ->
            val relativePath = match.groupValues[1]
            val fullUrl = "https://github.com$relativePath"
            val rawFileName = relativePath.substringAfterLast('/')
            val decodedName = runCatching {
                java.net.URLDecoder.decode(rawFileName, "UTF-8")
            }.getOrDefault(rawFileName)
            if (decodedName.isBlank()) null else ApkAssetLink(decodedName, fullUrl)
        }.toList()
        if (matches.isEmpty()) return null
        if (preferTestApk) {
            matches.firstOrNull { it.fileName.contains("test", ignoreCase = true) }?.let { return it }
        }
        return matches.first()
    }

    internal fun formatRateLimitOrForbiddenMessage(httpCode: Int): String {
        return when (httpCode) {
            HttpURLConnection.HTTP_FORBIDDEN, 429 -> {
                "GitHub rate limit reached while checking updates. Please try again shortly or open GitHub Releases."
            }
            else -> "GitHub returned HTTP $httpCode while checking updates."
        }
    }

    internal fun parseReleaseJson(
        jsonString: String,
        repoSlug: String,
        preferTestApk: Boolean = false
    ): GitHubReleaseInfo {
        val json = JSONObject(jsonString)
        val tagName = json.optString("tag_name", "").ifBlank { json.optString("name", "") }
        val releaseName = json.optString("name", tagName).ifBlank { tagName }
        val body = json.optString("body", "").trim()
        val htmlUrl = json.optString("html_url", "").ifBlank { releasesPageUrl(repoSlug) }
        val isPreRelease = json.optBoolean("prerelease", false) ||
            tagName.startsWith("test", ignoreCase = true)

        val assetsArray = json.optJSONArray("assets")
        val apkCandidates = mutableListOf<Triple<String, String, Long?>>()

        if (assetsArray != null) {
            for (i in 0 until assetsArray.length()) {
                val asset = assetsArray.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val downloadUrl = asset.optString("browser_download_url", "")
                if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                    val size = asset.optLong("size", 0L).takeIf { it > 0L }
                    apkCandidates.add(Triple(name, downloadUrl, size))
                }
            }
        }

        val chosenApk = if (preferTestApk || isPreRelease) {
            apkCandidates.firstOrNull { it.first.contains("test", ignoreCase = true) }
                ?: apkCandidates.firstOrNull()
        } else {
            apkCandidates.firstOrNull()
        }

        return GitHubReleaseInfo(
            tagName = tagName,
            releaseName = releaseName,
            releaseNotes = body,
            releasePageUrl = htmlUrl,
            apkDownloadUrl = chosenApk?.second,
            apkFileName = chosenApk?.first,
            apkSizeBytes = chosenApk?.third,
            isPreRelease = isPreRelease
        )
    }

    fun sanitizeApkFileName(rawName: String, tagName: String? = null): String {
        val fallback = if (!tagName.isNullOrBlank()) {
            "shopticker-$tagName.apk"
        } else {
            "shopticker-update.apk"
        }
        val cleaned = rawName.trim()
            .ifBlank { fallback }
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        return if (cleaned.endsWith(".apk", ignoreCase = true)) cleaned else "$cleaned.apk"
    }

    fun getCachedApkIfExists(
        context: Context,
        fileName: String,
        expectedSizeBytes: Long?
    ): File? {
        val safeName = sanitizeApkFileName(fileName)
        val file = File(File(context.cacheDir, "updates"), safeName)
        if (!file.exists() || file.length() <= 0L) return null
        if (expectedSizeBytes != null && expectedSizeBytes > 0L && file.length() != expectedSizeBytes) {
            return null
        }
        return file
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        fileName: String,
        expectedSizeBytes: Long? = null,
        onProgress: (UpdateDownloadState.Downloading) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeName = sanitizeApkFileName(fileName)
        val targetFile = File(updatesDir, safeName)
        val tempFile = File(updatesDir, "$safeName.part")

        runCatching {
            // Remove stale APKs/temp files from previous updates
            updatesDir.listFiles()?.forEach { existing ->
                if (existing.name != safeName && existing.name != tempFile.name) {
                    existing.delete()
                }
            }
            if (tempFile.exists()) tempFile.delete()

            val conn = openConnectionFollowingRedirects(downloadUrl)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("Download failed (HTTP $code).")
                }
                val contentLength = conn.contentLengthLong.takeIf { it > 0L }
                    ?: expectedSizeBytes?.takeIf { it > 0L }
                var downloaded = 0L
                var lastReportTime = 0L
                var lastReportedPercent = -1

                onProgress(
                    UpdateDownloadState.Downloading(
                        progress = if (contentLength != null) 0f else null,
                        downloadedBytes = 0L,
                        totalBytes = contentLength
                    )
                )

                conn.inputStream.buffered().use { input ->
                    FileOutputStream(tempFile).buffered().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            val percent = if (contentLength != null && contentLength > 0L) {
                                ((downloaded * 100L) / contentLength).toInt().coerceIn(0, 100)
                            } else {
                                -1
                            }
                            if (now - lastReportTime >= 100L || (percent >= 0 && percent != lastReportedPercent)) {
                                lastReportTime = now
                                lastReportedPercent = percent
                                onProgress(
                                    UpdateDownloadState.Downloading(
                                        progress = contentLength?.let {
                                            (downloaded.toFloat() / it.toFloat()).coerceIn(0f, 1f)
                                        },
                                        downloadedBytes = downloaded,
                                        totalBytes = contentLength
                                    )
                                )
                            }
                        }
                        output.flush()
                    }
                }

                if (downloaded <= 0L) {
                    error("Downloaded file was empty.")
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                onProgress(
                    UpdateDownloadState.Downloading(
                        progress = 1f,
                        downloadedBytes = downloaded,
                        totalBytes = contentLength ?: downloaded
                    )
                )

                targetFile
            } finally {
                conn.disconnect()
            }
        }.onFailure {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    private fun openConnectionFollowingRedirects(
        startUrl: String,
        maxRedirects: Int = 6
    ): HttpURLConnection {
        var currentUrl = startUrl
        repeat(maxRedirects) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "ShopTicker-Android")
                setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location").orEmpty().trim()
                conn.disconnect()
                if (location.isEmpty()) error("Download redirect was missing a location header.")
                currentUrl = if (location.startsWith("http://") || location.startsWith("https://")) {
                    location
                } else {
                    URL(URL(currentUrl), location).toString()
                }
            } else {
                return conn
            }
        }
        error("Too many redirects while downloading update.")
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun installApk(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return InstallLaunchResult.Failed("Update file not found. Please download it again.")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            return runCatching {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                InstallLaunchResult.NeedsPermission
            }.getOrElse {
                val appTitle = if (isTestBuild()) "Shop Ticker Test" else "Shop Ticker"
                InstallLaunchResult.Failed("Allow installing unknown apps for $appTitle in Settings.")
            }
        }

        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallLaunchResult.Launched
        }.getOrElse { err ->
            InstallLaunchResult.Failed(err.message ?: "Unable to launch package installer.")
        }
    }

    fun formatByteSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(java.util.Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(java.util.Locale.US, "%.1f MB", mb)
    }
}
