package com.example.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.domain.ExtractedRecipeDraft
import com.example.domain.RecipeHelpers
import com.example.domain.RecipeIngredient
import com.example.domain.RecipeStep
import com.example.domain.ShoppingCategory
import com.example.domain.SocialPlatform
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "RecipeExtractorRepo"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_REDIRECTS = 6
private const val MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
private const val FACEBOOK_PREVIEW_USER_AGENT =
    "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
private const val WHATSAPP_PREVIEW_USER_AGENT = "WhatsApp/2.23.20.0 A"
internal const val MAX_INLINE_VIDEO_BYTES = 19 * 1024 * 1024

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class SocialLinkMetadata(
    val title: String = "",
    val description: String = "",
    val author: String = "",
    val jsonLdRecipeSnippet: String = "",
    val videoUrl: String = "",
    val fetchWarning: String? = null
) {
    fun hasUsableRecipeContext(): Boolean {
        return description.length >= 25 ||
            jsonLdRecipeSnippet.isNotBlank() ||
            (title.length >= 12 && (title.contains("recipe", ignoreCase = true) || title.contains("ingredient", ignoreCase = true)))
    }
}

data class VideoMediaInfo(
    val displayName: String,
    val sizeBytes: Long,
    val mimeType: String
)

private data class VideoPayload(
    val bytes: ByteArray,
    val mimeType: String,
    val displayName: String
)

sealed interface RecipeExtractProgress {
    data class FetchingLink(val label: String) : RecipeExtractProgress
    data class ReadingVideo(val label: String) : RecipeExtractProgress
    data class Generating(val charsReceived: Int) : RecipeExtractProgress
}

class RecipeExtractionException(message: String, cause: Throwable? = null) : Exception(message, cause)

class RecipeExtractorRepository {

    private val allowedCategoryCodes = listOf(
        ShoppingCategory.PRODUCE.code,
        ShoppingCategory.DAIRY.code,
        ShoppingCategory.BAKERY.code,
        ShoppingCategory.MEAT_SEAFOOD.code,
        ShoppingCategory.PANTRY.code,
        ShoppingCategory.BEVERAGES.code,
        ShoppingCategory.FROZEN.code,
        ShoppingCategory.HOUSEHOLD.code,
        ShoppingCategory.OTHER.code
    )

    private val recipeSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "status" to Schema.enumeration(
                    values = listOf("OK", "NEEDS_MORE_CONTEXT"),
                    description = "Use OK when concrete ingredients and cooking steps are present in the video/text; use NEEDS_MORE_CONTEXT when source material lacks recipe details."
                ),
                "errorReason" to Schema.string(
                    description = "Clear explanation when status is NEEDS_MORE_CONTEXT.",
                    nullable = true
                ),
                "recipeTitle" to Schema.string(
                    description = "Concise dish name (max 80 chars)"
                ),
                "summary" to Schema.string(
                    description = "Short 1-2 sentence dish summary for meal planning"
                ),
                "servings" to Schema.integer(
                    description = "Estimated number of servings (minimum 1)"
                ),
                "prepTimeMinutes" to Schema.integer(
                    description = "Active preparation time in minutes (0 if unknown)"
                ),
                "cookTimeMinutes" to Schema.integer(
                    description = "Cooking/baking time in minutes (0 if unknown)"
                ),
                "ingredients" to Schema.array(
                    description = "Complete grocery-ready list of ingredients extracted from the recipe",
                    items = Schema.obj(
                        properties = mapOf(
                            "name" to Schema.string(description = "Clean grocery item name without leading quantity"),
                            "quantity" to Schema.double(description = "Numeric quantity (use 1.0 when to taste or unmeasured)"),
                            "unit" to Schema.string(description = "Short culinary/grocery unit like pcs, g, kg, ml, L, tbsp, tsp, cup, cloves, slices, can, pack, oz, lb"),
                            "category" to Schema.enumeration(
                                values = allowedCategoryCodes,
                                description = "Best grocery store aisle category"
                            ),
                            "prepNote" to Schema.string(
                                description = "Optional short prep note like diced, minced, melted, room temp",
                                nullable = true
                            )
                        ),
                        optionalProperties = listOf("prepNote")
                    )
                ),
                "steps" to Schema.array(
                    description = "Clear sequential cooking instructions",
                    items = Schema.obj(
                        properties = mapOf(
                            "stepNumber" to Schema.integer(description = "1-based step index"),
                            "title" to Schema.string(description = "Short action heading like Sear the chicken or Simmer sauce"),
                            "instruction" to Schema.string(description = "Clear cooking instruction with temperatures/cues if shown"),
                            "durationMinutes" to Schema.integer(
                                description = "Optional timer duration in minutes for this step",
                                nullable = true
                            )
                        ),
                        optionalProperties = listOf("durationMinutes")
                    )
                )
            ),
            optionalProperties = listOf("errorReason", "prepTimeMinutes", "cookTimeMinutes")
        )
    }

    private fun buildSystemInstruction(): Content = content {
        text(
            """
            You extract grocery-ready recipes from cooking videos, captions, and webpage/oEmbed snippets.
            Strict rules:
            1. Ground every ingredient and step ONLY in what is spoken, shown on-screen, or explicitly written in the provided inputs (video audio/frames, metadata, or pasted caption/notes).
            2. NEVER invent or guess a recipe from a bare social media URL ID or generic dish title if actual ingredients and preparation steps are missing. In that case, set status="NEEDS_MORE_CONTEXT" and explain briefly in errorReason that the post's ingredients/steps were not visible so the user can paste the caption or upload the video clip.
            3. Normalize ingredients so they work directly on a grocery shopping list: clean singular/plural item names, numeric quantities (use decimals like 0.5 or 1.5 instead of fractions), concise units (pcs, g, kg, ml, L, tbsp, tsp, cup, cloves, slices, can, pack, oz, lb), and the best grocery category code.
            4. Put preparation adjectives (e.g., "finely diced", "divided", "room temperature") into prepNote rather than cluttering name.
            5. Keep cooking steps practical, concise, and ordered sequentially.
            """.trimIndent()
        )
    }

    private fun buildGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = recipeSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = buildGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = buildSystemInstruction()
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = buildGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = buildSystemInstruction()
        )
    }

    suspend fun inspectVideoUri(context: Context, uri: Uri): VideoMediaInfo = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri)?.takeIf { it.startsWith("video/") } ?: "video/mp4"
        var name = "Selected recipe clip"
        var size = -1L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        VideoMediaInfo(displayName = name, sizeBytes = size, mimeType = mimeType)
    }

    suspend fun extractRecipe(
        context: Context,
        videoUri: Uri?,
        socialUrl: String,
        pastedCaption: String,
        mealPlanDay: String,
        onProgress: (RecipeExtractProgress) -> Unit = {}
    ): Result<ExtractedRecipeDraft> {
        val cleanedUrl = normalizeHttpUrl(RecipeHelpers.extractFirstUrl(socialUrl) ?: socialUrl.trim())
        val trimmedCaption = pastedCaption.trim()
        if (videoUri == null && cleanedUrl.isBlank() && trimmedCaption.isBlank()) {
            return Result.failure(
                RecipeExtractionException("Pick a recipe video clip, paste a social video link, or enter caption notes.")
            )
        }

        val platform = RecipeHelpers.detectSocialPlatform(cleanedUrl, hasVideoFile = videoUri != null)

        var videoPayload: VideoPayload? = null
        if (videoUri != null) {
            onProgress(RecipeExtractProgress.ReadingVideo("Preparing video clip…"))
            val readResult = runCatching { readVideoPayload(context, videoUri) }
            if (readResult.isFailure) {
                return Result.failure(readResult.exceptionOrNull()!!)
            }
            videoPayload = readResult.getOrThrow()
        }

        var linkMetadata = SocialLinkMetadata()
        if (cleanedUrl.isNotBlank()) {
            onProgress(RecipeExtractProgress.FetchingLink("Reading link details…"))
            linkMetadata = fetchPublicSocialMetadata(cleanedUrl)
        }

        val youtubeWatchUrl = if (videoPayload == null && platform == SocialPlatform.YOUTUBE) {
            normalizeYouTubeWatchUrl(cleanedUrl)
        } else {
            null
        }

        if (youtubeWatchUrl != null) {
            onProgress(RecipeExtractProgress.ReadingVideo("Connecting YouTube video…"))
        } else if (videoPayload == null && linkMetadata.videoUrl.isNotBlank()) {
            onProgress(RecipeExtractProgress.ReadingVideo("Fetching public video clip…"))
            val fetchedVideo = runCatching {
                downloadRemoteVideoPayload(linkMetadata.videoUrl, platform)
            }.onFailure {
                Log.w(TAG, "Public video download skipped; falling back to text/caption", it)
            }.getOrNull()
            if (fetchedVideo != null) {
                videoPayload = fetchedVideo
            }
        }

        val hasTextContext = trimmedCaption.length >= 15 || linkMetadata.hasUsableRecipeContext()
        if (videoPayload == null && youtubeWatchUrl == null && !hasTextContext) {
            val detailHint = if (cleanedUrl.isNotBlank()) {
                val base = if (platform == SocialPlatform.INSTAGRAM) {
                    "Instagram did not expose this post's public video, caption, or ingredients (it often login-gates /share/ links and automated previews)."
                } else {
                    "That ${platform.displayName} link did not expose public recipe text or a downloadable video."
                }
                val usefulTitle = linkMetadata.title.takeIf {
                    it.isNotBlank() && !isGenericPlatformTitle(it, platform)
                }
                if (usefulTitle != null) {
                    "$base (Title found: \"$usefulTitle\"). Paste the post caption above or pick the saved video clip."
                } else {
                    "$base Paste the post caption above or pick the saved video clip (up to 19 MB)."
                }
            } else {
                "Please paste more recipe notes or attach a cooking video clip."
            }
            return Result.failure(RecipeExtractionException(detailHint))
        }

        fun buildPromptText(includeVideoNote: Boolean): String = buildString {
            appendLine("Extract the complete ingredient list and step-by-step recipe instructions from the inputs below.")
            if (cleanedUrl.isNotBlank()) {
                appendLine("Source URL ($platform): $cleanedUrl")
            }
            if (linkMetadata.title.isNotBlank()) {
                appendLine("Page/Video Title: ${linkMetadata.title}")
            }
            if (linkMetadata.author.isNotBlank()) {
                appendLine("Creator: ${linkMetadata.author}")
            }
            if (linkMetadata.description.isNotBlank()) {
                appendLine("Public Description / Snippet:")
                appendLine(linkMetadata.description.take(4000))
            }
            if (linkMetadata.jsonLdRecipeSnippet.isNotBlank()) {
                appendLine("Structured Page Data:")
                appendLine(linkMetadata.jsonLdRecipeSnippet.take(4000))
            }
            if (trimmedCaption.isNotBlank()) {
                appendLine("User Pasted Caption / Notes:")
                appendLine(trimmedCaption.take(6000))
            }
            if (includeVideoNote && videoPayload != null) {
                appendLine("An attached video clip (${videoPayload.displayName}) is included. Analyze spoken narration, visual cooking steps, and on-screen ingredient text overlays.")
            } else if (includeVideoNote && youtubeWatchUrl != null) {
                appendLine("A YouTube video is attached directly. Watch the video frames, listen to spoken narration, and read on-screen ingredient overlays to extract the full recipe.")
            }
        }

        suspend fun streamFromPrompt(prompt: Content): String {
            return runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onProgress(RecipeExtractProgress.Generating(buffer.length))
                    }
                }
                buffer.toString()
            }
        }

        val promptContent = content {
            when {
                videoPayload != null -> inlineData(videoPayload.bytes, videoPayload.mimeType)
                youtubeWatchUrl != null -> fileData(youtubeWatchUrl, "video/mp4")
            }
            text(buildPromptText(includeVideoNote = true))
        }

        val rawJson = try {
            streamFromPrompt(promptContent)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Recipe extraction timed out after fallback attempt", e)
            return Result.failure(
                RecipeExtractionException(
                    "Recipe extraction timed out. Try a shorter clip or paste the video caption.",
                    e
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (youtubeWatchUrl != null && hasTextContext) {
                Log.w(TAG, "Direct YouTube video analysis failed; retrying with text metadata", e)
                try {
                    val textOnlyPrompt = content {
                        text(buildPromptText(includeVideoNote = false))
                    }
                    streamFromPrompt(textOnlyPrompt)
                } catch (fallbackErr: CancellationException) {
                    throw fallbackErr
                } catch (fallbackErr: Exception) {
                    Log.e(TAG, "Text fallback after YouTube failure also failed", fallbackErr)
                    return Result.failure(
                        RecipeExtractionException(
                            fallbackErr.localizedMessage ?: "Failed to extract recipe from YouTube link.",
                            fallbackErr
                        )
                    )
                }
            } else {
                Log.e(TAG, "Firebase AI recipe extraction failed", e)
                return Result.failure(
                    RecipeExtractionException(
                        e.localizedMessage ?: "Failed to extract recipe from video.",
                        e
                    )
                )
            }
        }

        if (rawJson.isBlank()) {
            return Result.failure(RecipeExtractionException("AI returned an empty response. Please try again."))
        }

        return parseExtractedRecipeJson(
            rawJson = rawJson,
            sourceUrl = cleanedUrl,
            sourcePlatform = platform,
            sourceCaption = buildString {
                if (trimmedCaption.isNotBlank()) append(trimmedCaption)
                else if (linkMetadata.description.isNotBlank()) append(linkMetadata.description)
                else if (linkMetadata.title.isNotBlank()) append(linkMetadata.title)
            }.take(2000),
            mealPlanDay = mealPlanDay
        )
    }

    private suspend fun readVideoPayload(context: Context, uri: Uri): VideoPayload = withContext(Dispatchers.IO) {
        val info = inspectVideoUri(context, uri)
        if (info.sizeBytes > MAX_INLINE_VIDEO_BYTES) {
            val sizeMb = String.format(Locale.US, "%.1f", info.sizeBytes / (1024.0 * 1024.0))
            throw RecipeExtractionException(
                "Video clip is ${sizeMb} MB, which exceeds the 19 MB limit. Trim the clip or paste its caption."
            )
        }
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw RecipeExtractionException("Could not open the selected video file.")
        val bytes = inputStream.use { stream ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buf)
                if (read < 0) break
                total += read
                if (total > MAX_INLINE_VIDEO_BYTES) {
                    throw RecipeExtractionException(
                        "Video clip exceeds the 19 MB limit. Trim the clip or paste its caption."
                    )
                }
                out.write(buf, 0, read)
            }
            out.toByteArray()
        }
        if (bytes.isEmpty()) {
            throw RecipeExtractionException("The selected video file is empty.")
        }
        VideoPayload(
            bytes = bytes,
            mimeType = info.mimeType,
            displayName = info.displayName
        )
    }

    private suspend fun fetchPublicSocialMetadata(rawUrl: String): SocialLinkMetadata = withContext(Dispatchers.IO) {
        val lower = rawUrl.lowercase(Locale.ROOT)
        val isInstagram = lower.contains("instagram.com") || lower.contains("instagr.am")
        var title = ""
        var author = ""
        var description = ""
        var jsonLd = ""
        var videoUrl = ""
        var warning: String? = null

        fun merge(candidate: SocialLinkMetadata) {
            if (isGenericPlatformTitle(title, SocialPlatform.INSTAGRAM) || title.isBlank()) {
                if (candidate.title.isNotBlank()) title = candidate.title
            }
            if (author.isBlank() && candidate.author.isNotBlank()) author = candidate.author
            if (candidate.description.length > description.length) description = candidate.description
            if (jsonLd.isBlank() && candidate.jsonLdRecipeSnippet.isNotBlank()) jsonLd = candidate.jsonLdRecipeSnippet
            if (videoUrl.isBlank() && candidate.videoUrl.isNotBlank()) videoUrl = candidate.videoUrl
        }

        val oEmbedEndpoint = when {
            lower.contains("youtube.com") || lower.contains("youtu.be") ->
                "https://www.youtube.com/oembed?url=${URLEncoder.encode(rawUrl, "UTF-8")}&format=json"
            lower.contains("tiktok.com") ->
                "https://www.tiktok.com/oembed?url=${URLEncoder.encode(rawUrl, "UTF-8")}"
            else -> null
        }

        if (oEmbedEndpoint != null) {
            runCatching {
                val jsonText = httpGetWithRedirects(oEmbedEndpoint, maxBytes = 128 * 1024, userAgent = MOBILE_USER_AGENT).body
                val obj = JSONObject(jsonText)
                title = obj.optString("title", "").trim()
                author = obj.optString("author_name", "").trim()
            }.onFailure {
                warning = it.message
            }
        }

        if (isInstagram) {
            var resolvedUrl = rawUrl
            var canonicalUrl: String? = null

            // 1) Follow /share/ redirects and request Open Graph preview metadata with a link-preview UA.
            runCatching {
                val result = httpGetWithRedirects(
                    targetUrl = rawUrl,
                    maxBytes = 512 * 1024,
                    userAgent = FACEBOOK_PREVIEW_USER_AGENT
                )
                resolvedUrl = result.finalUrl
                canonicalUrl = extractCanonicalUrlFromHtml(result.body)
                merge(extractInstagramEmbedCaption(result.body))
            }.onFailure {
                if (warning == null) warning = it.message
            }

            // 2) Try canonical URL with WhatsApp preview UA if /share/ redirected to a login shell or bare title.
            val currentMeta = SocialLinkMetadata(title = title, description = description, author = author, jsonLdRecipeSnippet = jsonLd)
            val fallbackCanonical = canonicalUrl?.takeIf { it.isNotBlank() && it != rawUrl }
                ?: resolvedUrl.takeIf { it != rawUrl }
            if (!currentMeta.hasUsableRecipeContext() && fallbackCanonical != null) {
                runCatching {
                    val result = httpGetWithRedirects(
                        targetUrl = fallbackCanonical,
                        maxBytes = 512 * 1024,
                        userAgent = WHATSAPP_PREVIEW_USER_AGENT
                    )
                    if (canonicalUrl.isNullOrBlank()) {
                        canonicalUrl = extractCanonicalUrlFromHtml(result.body)
                    }
                    merge(extractInstagramEmbedCaption(result.body))
                }.onFailure {
                    if (warning == null) warning = it.message
                }
            }

            // 3) Try Instagram's public /embed/captioned/ endpoints when we have a shortcode.
            val shortcode = extractInstagramShortcode(canonicalUrl.orEmpty())
                ?: extractInstagramShortcode(resolvedUrl)
                ?: extractInstagramShortcode(rawUrl)
            if (shortcode != null && !SocialLinkMetadata(title, description, author, jsonLd).hasUsableRecipeContext()) {
                val embedUrls = listOf(
                    "https://www.instagram.com/reel/$shortcode/embed/captioned/",
                    "https://www.instagram.com/p/$shortcode/embed/captioned/"
                )
                for (embedUrl in embedUrls) {
                    if (SocialLinkMetadata(title, description, author, jsonLd).hasUsableRecipeContext()) break
                    runCatching {
                        val embedHtml = httpGetWithRedirects(
                            targetUrl = embedUrl,
                            maxBytes = 512 * 1024,
                            userAgent = MOBILE_USER_AGENT
                        ).body
                        merge(extractInstagramEmbedCaption(embedHtml))
                    }.onFailure {
                        if (warning == null) warning = it.message
                    }
                }
            }
        } else {
            runCatching {
                val html = httpGetWithRedirects(
                    targetUrl = rawUrl,
                    maxBytes = 512 * 1024,
                    userAgent = MOBILE_USER_AGENT
                ).body
                merge(extractMetaContentFromHtml(html))
            }.onFailure {
                if (warning == null) warning = it.message
            }
        }

        SocialLinkMetadata(
            title = title,
            description = description,
            author = author,
            jsonLdRecipeSnippet = jsonLd,
            videoUrl = videoUrl,
            fetchWarning = warning
        )
    }

    private suspend fun downloadRemoteVideoPayload(
        videoUrl: String,
        platform: SocialPlatform
    ): VideoPayload = withContext(Dispatchers.IO) {
        var currentUrl = videoUrl
        repeat(MAX_REDIRECTS + 1) { hop ->
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 15_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", MOBILE_USER_AGENT)
                setRequestProperty("Accept", "video/mp4,video/*;q=0.9,*/*;q=0.1")
            }
            try {
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")?.trim()
                    if (location.isNullOrEmpty() || hop == MAX_REDIRECTS) {
                        throw IllegalStateException("Video redirect failed (HTTP $code)")
                    }
                    val nextUrl = URL(URL(currentUrl), location)
                    if (nextUrl.protocol != "https" && nextUrl.protocol != "http") {
                        throw IllegalStateException("Unsupported video redirect protocol")
                    }
                    currentUrl = nextUrl.toString()
                    return@repeat
                }
                if (code !in 200..299) {
                    throw IllegalStateException("Video HTTP $code")
                }
                val contentLength = conn.contentLengthLong
                if (contentLength > MAX_INLINE_VIDEO_BYTES) {
                    throw IllegalStateException("Remote video exceeds 19 MB limit")
                }
                val rawContentType = conn.contentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
                if (rawContentType.startsWith("text/") || rawContentType.contains("html") || rawContentType.contains("json")) {
                    throw IllegalStateException("Remote URL returned $rawContentType instead of video")
                }
                val bytes = conn.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        total += read
                        if (total > MAX_INLINE_VIDEO_BYTES) {
                            throw IllegalStateException("Remote video exceeds 19 MB limit")
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                }
                if (bytes.size < 1024) {
                    throw IllegalStateException("Remote video payload too small")
                }
                val headerPrefix = String(bytes, 0, minOf(bytes.size, 64), Charsets.UTF_8).trimStart().lowercase(Locale.ROOT)
                if (headerPrefix.startsWith("<!doctype") || headerPrefix.startsWith("<html")) {
                    throw IllegalStateException("Remote URL returned HTML login page")
                }
                val mimeType = rawContentType.takeIf { it.startsWith("video/") } ?: "video/mp4"
                return@withContext VideoPayload(
                    bytes = bytes,
                    mimeType = mimeType,
                    displayName = "${platform.displayName} video"
                )
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("Too many redirects while fetching video")
    }

    private data class HttpFetchResult(val finalUrl: String, val body: String)

    private fun httpGetWithRedirects(
        targetUrl: String,
        maxBytes: Int,
        userAgent: String
    ): HttpFetchResult {
        var currentUrl = targetUrl
        repeat(MAX_REDIRECTS + 1) { hop ->
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 6_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8")
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            }
            try {
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")?.trim()
                    if (location.isNullOrEmpty() || hop == MAX_REDIRECTS) {
                        throw IllegalStateException("Redirect failed (HTTP $code)")
                    }
                    val nextUrl = URL(URL(currentUrl), location)
                    if (nextUrl.protocol != "https" && nextUrl.protocol != "http") {
                        throw IllegalStateException("Unsupported redirect protocol: ${nextUrl.protocol}")
                    }
                    currentUrl = nextUrl.toString()
                    return@repeat
                }
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")
                }
                val stream = conn.inputStream
                val body = stream.use { input ->
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    var total = 0
                    while (total < maxBytes) {
                        val read = input.read(chunk, 0, minOf(chunk.size, maxBytes - total))
                        if (read <= 0) break
                        buffer.write(chunk, 0, read)
                        total += read
                    }
                    buffer.toString("UTF-8")
                }
                return HttpFetchResult(finalUrl = currentUrl, body = body)
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.ROOT)
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }
}

internal fun extractMetaContentFromHtml(html: String): SocialLinkMetadata {
    if (html.isBlank()) return SocialLinkMetadata()
    val metaTags = Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(html)
    var ogTitle = ""
    var ogDescription = ""
    var metaDescription = ""

    for (match in metaTags) {
        val tag = match.value
        val key = extractHtmlAttribute(tag, "property")?.lowercase(Locale.ROOT)
            ?: extractHtmlAttribute(tag, "name")?.lowercase(Locale.ROOT)
            ?: continue
        val content = extractHtmlAttribute(tag, "content")?.let(::decodeHtmlEntities)?.trim().orEmpty()
        if (content.isEmpty()) continue
        when (key) {
            "og:title", "twitter:title" -> if (ogTitle.isEmpty()) ogTitle = content
            "og:description", "twitter:description" -> if (ogDescription.isEmpty()) ogDescription = content
            "description" -> if (metaDescription.isEmpty()) metaDescription = content
        }
    }

    if (ogTitle.isEmpty()) {
        val titleMatch = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)
        ogTitle = titleMatch?.groupValues?.getOrNull(1)?.let(::decodeHtmlEntities)?.trim().orEmpty()
    }

    val ldJsonBlocks = Regex(
        """<script[^>]*type=["']application/ld\+json["'][^>]*>(.*?)</script>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    ).findAll(html)
    var recipeLdSnippet = ""
    for (block in ldJsonBlocks) {
        val candidate = block.groupValues.getOrNull(1)?.trim().orEmpty()
        if (candidate.contains("recipeIngredient", ignoreCase = true) ||
            candidate.contains("recipeInstructions", ignoreCase = true)
        ) {
            recipeLdSnippet = candidate.take(4000)
            break
        }
    }

    val directVideoUrl = extractDirectVideoUrlFromHtml(html)

    return SocialLinkMetadata(
        title = ogTitle.take(300),
        description = (ogDescription.ifEmpty { metaDescription }).take(4000),
        jsonLdRecipeSnippet = recipeLdSnippet,
        videoUrl = directVideoUrl
    )
}

internal fun normalizeYouTubeWatchUrl(rawUrl: String): String? {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return null
    val patterns = listOf(
        Regex("""https?://(?:www\.|m\.)?youtube\.com/shorts/([A-Za-z0-9_-]{6,16})""", RegexOption.IGNORE_CASE),
        Regex("""https?://(?:www\.|m\.)?youtube\.com/watch\?(?:[^#\s]*&)?v=([A-Za-z0-9_-]{6,16})""", RegexOption.IGNORE_CASE),
        Regex("""https?://youtu\.be/([A-Za-z0-9_-]{6,16})""", RegexOption.IGNORE_CASE),
        Regex("""https?://(?:www\.|m\.)?youtube\.com/embed/([A-Za-z0-9_-]{6,16})""", RegexOption.IGNORE_CASE)
    )
    for (pattern in patterns) {
        val videoId = pattern.find(trimmed)?.groupValues?.getOrNull(1)
        if (!videoId.isNullOrBlank()) {
            return "https://www.youtube.com/watch?v=$videoId"
        }
    }
    return null
}

internal fun extractDirectVideoUrlFromHtml(html: String): String {
    if (html.isBlank()) return ""
    val metaTags = Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(html)
    for (match in metaTags) {
        val tag = match.value
        val key = extractHtmlAttribute(tag, "property")?.lowercase(Locale.ROOT)
            ?: extractHtmlAttribute(tag, "name")?.lowercase(Locale.ROOT)
            ?: continue
        if (key == "og:video:secure_url" || key == "og:video:url" || key == "og:video" || key == "twitter:player:stream") {
            val candidate = sanitizeDirectVideoUrl(extractHtmlAttribute(tag, "content"))
            if (candidate.isNotEmpty()) return candidate
        }
    }

    val jsonVideoMatch = Regex(""""video_url"\s*:\s*"((?:\\.|[^"\\])*)"""").find(html)
    if (jsonVideoMatch != null) {
        val decoded = runCatching {
            JSONObject("{\"v\":\"${jsonVideoMatch.groupValues[1]}\"}").optString("v", "")
        }.getOrNull().orEmpty()
        val candidate = sanitizeDirectVideoUrl(decoded)
        if (candidate.isNotEmpty()) return candidate
    }

    val videoTagMatch = Regex(
        """<(?:video|source)\b[^>]*\bsrc=["']([^"']+)["'][^>]*>""",
        RegexOption.IGNORE_CASE
    ).find(html)
    if (videoTagMatch != null) {
        val candidate = sanitizeDirectVideoUrl(videoTagMatch.groupValues[1])
        if (candidate.isNotEmpty()) return candidate
    }
    return ""
}

private fun sanitizeDirectVideoUrl(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val decoded = decodeHtmlEntities(raw).trim()
    if (!decoded.startsWith("https://", ignoreCase = true) &&
        !decoded.startsWith("http://", ignoreCase = true)
    ) {
        return ""
    }
    val lower = decoded.lowercase(Locale.ROOT)
    val looksLikeVideo = lower.contains(".mp4") ||
        lower.contains(".webm") ||
        lower.contains("mime_type=video") ||
        lower.contains("cdninstagram.com") ||
        lower.contains("fbcdn.net") ||
        lower.contains("tiktokcdn")
    return if (looksLikeVideo) decoded else ""
}

internal fun normalizeHttpUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return if (
        trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else if (trimmed.contains('.') && !trimmed.contains(' ')) {
        "https://$trimmed"
    } else {
        trimmed
    }
}

internal fun extractInstagramShortcode(url: String): String? {
    if (url.isBlank()) return null
    val match = Regex(
        """instagram\.com/(?:reel|reels|p|tv)/([A-Za-z0-9_-]+)""",
        RegexOption.IGNORE_CASE
    ).find(url)
    return match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
}

internal fun isGenericPlatformTitle(title: String, platform: SocialPlatform): Boolean {
    val normalized = title.trim().lowercase(Locale.ROOT)
    if (normalized.isEmpty()) return true
    return when (platform) {
        SocialPlatform.INSTAGRAM -> normalized == "instagram" ||
            normalized == "login • instagram" ||
            normalized == "log in • instagram" ||
            normalized == "instagram • login" ||
            normalized == "sign up • instagram" ||
            normalized.startsWith("instagram photos and videos")
        SocialPlatform.TIKTOK -> normalized == "tiktok" || normalized == "tiktok - make your day"
        SocialPlatform.YOUTUBE -> normalized == "youtube"
        SocialPlatform.FACEBOOK -> normalized == "facebook" || normalized == "log in to facebook"
        SocialPlatform.PINTEREST -> normalized == "pinterest"
        else -> false
    }
}

internal fun extractCanonicalUrlFromHtml(html: String): String? {
    if (html.isBlank()) return null
    val canonicalTag = Regex(
        """<link\b[^>]*rel=["']canonical["'][^>]*>""",
        RegexOption.IGNORE_CASE
    ).find(html)?.value
    if (canonicalTag != null) {
        val href = extractHtmlAttribute(canonicalTag, "href")?.let(::decodeHtmlEntities)?.trim()
        if (!href.isNullOrBlank()) return href
    }
    val metaTags = Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(html)
    for (match in metaTags) {
        val tag = match.value
        val key = extractHtmlAttribute(tag, "property")?.lowercase(Locale.ROOT)
        if (key == "og:url") {
            val content = extractHtmlAttribute(tag, "content")?.let(::decodeHtmlEntities)?.trim()
            if (!content.isNullOrBlank()) return content
        }
    }
    return null
}

internal fun extractInstagramEmbedCaption(html: String): SocialLinkMetadata {
    val base = extractMetaContentFromHtml(html)
    var author = base.author
    var caption = base.description

    val authorMatch = Regex(
        """<a\b[^>]*class=["'][^"']*CaptionUsername[^"']*["'][^>]*>(.*?)</a>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    ).find(html)
    if (authorMatch != null) {
        val extractedAuthor = stripHtmlTags(authorMatch.groupValues[1]).trim()
        if (extractedAuthor.isNotEmpty() && author.isBlank()) {
            author = extractedAuthor
        }
    }

    val captionBlockMatch = Regex(
        """<div\b[^>]*class=["'][^"']*\bCaption\b[^"']*["'][^>]*>(.*?)(?:<div\b[^>]*class=["'][^"']*CaptionComments|</div>)""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    ).find(html)
    if (captionBlockMatch != null) {
        val cleaned = captionBlockMatch.groupValues[1]
            .replace(Regex("""<a\b[^>]*class=["'][^"']*CaptionUsername[^"']*["'][^>]*>.*?</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .let(::stripHtmlTags)
            .replace(Regex("""\s*View all\s+\d+[\d,.]*\s+comments?.*$""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
            .trim()
        if (cleaned.length > caption.length) {
            caption = cleaned.take(4000)
        }
    }

    if (caption.length < 25) {
        val jsonCaptionPatterns = listOf(
            Regex(""""edge_media_to_caption"\s*:\s*\{\s*"edges"\s*:\s*\[\s*\{\s*"node"\s*:\s*\{\s*"text"\s*:\s*"((?:\\.|[^"\\])*)""""),
            Regex(""""caption"\s*:\s*\{\s*"text"\s*:\s*"((?:\\.|[^"\\])*)"""")
        )
        for (pattern in jsonCaptionPatterns) {
            val rawEscaped = pattern.find(html)?.groupValues?.getOrNull(1) ?: continue
            val decoded = runCatching {
                JSONObject("{\"v\":\"$rawEscaped\"}").optString("v", "")
            }.getOrNull().orEmpty().trim()
            if (decoded.length > caption.length) {
                caption = decoded.take(4000)
                break
            }
        }
    }

    val usefulTitle = base.title.takeUnless { isGenericPlatformTitle(it, SocialPlatform.INSTAGRAM) }.orEmpty()
    return base.copy(
        title = usefulTitle,
        description = caption,
        author = author
    )
}

private fun stripHtmlTags(input: String): String {
    return input
        .replace(Regex("<[^>]+>"), " ")
        .let(::decodeHtmlEntities)
        .replace(Regex("""[ \t]+\n"""), "\n")
        .replace(Regex("""\n[ \t]+"""), "\n")
        .replace(Regex("""\n{3,}"""), "\n\n")
        .trim()
}

private fun extractHtmlAttribute(tag: String, attrName: String): String? {
    val doubleQuoted = Regex("""\b$attrName\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)
        .find(tag)?.groupValues?.getOrNull(1)
    if (doubleQuoted != null) return doubleQuoted
    return Regex("""\b$attrName\s*=\s*'([^']*)'""", RegexOption.IGNORE_CASE)
        .find(tag)?.groupValues?.getOrNull(1)
}

private fun decodeHtmlEntities(input: String): String {
    val withNamed = input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace("&hellip;", "...")
        .replace("&mdash;", "—")
        .replace("&ndash;", "–")
        .replace("&bull;", "•")
        .replace("&frac12;", "1/2")
        .replace("&frac14;", "1/4")
        .replace("&frac34;", "3/4")
    val withHex = Regex("""&#x([0-9a-fA-F]+);""").replace(withNamed) { match ->
        val codePoint = match.groupValues[1].toIntOrNull(16) ?: return@replace match.value
        runCatching { String(Character.toChars(codePoint)) }.getOrDefault(match.value)
    }
    val withDecimal = Regex("""&#(\d+);""").replace(withHex) { match ->
        val codePoint = match.groupValues[1].toIntOrNull() ?: return@replace match.value
        runCatching { String(Character.toChars(codePoint)) }.getOrDefault(match.value)
    }
    return withDecimal.replace(Regex("""[ \t\r\f]+"""), " ")
}

internal fun parseExtractedRecipeJson(
    rawJson: String,
    sourceUrl: String,
    sourcePlatform: SocialPlatform,
    sourceCaption: String,
    mealPlanDay: String
): Result<ExtractedRecipeDraft> {
    return runCatching {
        val json = JSONObject(rawJson)
        val status = json.optString("status", "OK").trim().uppercase(Locale.ROOT)
        if (status == "NEEDS_MORE_CONTEXT") {
            val reason = json.optString("errorReason", "").trim().ifEmpty {
                "Not enough recipe details were found in that video or link. Try pasting the caption or uploading the video clip."
            }
            throw RecipeExtractionException(reason)
        }

        val title = json.optString("recipeTitle", "").trim()
            .ifEmpty { throw RecipeExtractionException("Could not determine a recipe title from the input.") }
            .take(160)
        val summary = json.optString("summary", "").trim().take(500)
        val servings = json.optInt("servings", 2).coerceIn(1, 100)
        val prepMinutes = json.optInt("prepTimeMinutes", 0).coerceIn(0, 1440)
        val cookMinutes = json.optInt("cookTimeMinutes", 0).coerceIn(0, 1440)

        val ingArray = json.optJSONArray("ingredients")
        val ingredients = buildList {
            if (ingArray != null) {
                for (i in 0 until ingArray.length()) {
                    val obj = ingArray.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    val qty = obj.optDouble("quantity", 1.0)
                        .let { if (it.isNaN() || it <= 0.0) 1.0 else it }
                        .coerceIn(0.05, 100_000.0)
                    val unit = RecipeHelpers.normalizeCulinaryUnit(obj.optString("unit", "pcs"))
                    val rawCat = obj.optString("category", "").trim()
                    val cat = if (rawCat.isNotEmpty() && ShoppingCategory.entries.any { it.code == rawCat }) {
                        rawCat
                    } else {
                        ShoppingCategory.inferFromName(name).code
                    }
                    val prepNote = obj.optString("prepNote", "").trim().take(200)
                    add(
                        RecipeIngredient(
                            id = "ing_${size + 1}",
                            name = name.take(200),
                            quantity = qty,
                            unit = unit,
                            category = cat,
                            prepNote = prepNote
                        )
                    )
                }
            }
        }

        val stepArray = json.optJSONArray("steps")
        val steps = buildList {
            if (stepArray != null) {
                for (i in 0 until stepArray.length()) {
                    val obj = stepArray.optJSONObject(i) ?: continue
                    val instruction = obj.optString("instruction", "").trim().take(1200)
                    if (instruction.isEmpty()) continue
                    val stepNum = obj.optInt("stepNumber", size + 1).coerceAtLeast(1)
                    val stepTitle = obj.optString("title", "Step $stepNum").trim()
                        .ifEmpty { "Step $stepNum" }
                        .take(120)
                    val duration = if (obj.has("durationMinutes") && !obj.isNull("durationMinutes")) {
                        obj.optInt("durationMinutes", 0).takeIf { it > 0 }
                    } else {
                        null
                    }
                    add(
                        RecipeStep(
                            stepNumber = stepNum,
                            title = stepTitle,
                            instruction = instruction,
                            durationMinutes = duration
                        )
                    )
                }
            }
        }.sortedBy { it.stepNumber }.mapIndexed { index, step ->
            step.copy(stepNumber = index + 1)
        }

        if (ingredients.isEmpty() && steps.isEmpty()) {
            throw RecipeExtractionException(
                "No ingredients or instructions could be found in that video or text. Try pasting the caption or picking another clip."
            )
        }

        ExtractedRecipeDraft(
            title = title,
            summary = summary,
            sourceUrl = sourceUrl.take(500),
            sourcePlatform = sourcePlatform,
            sourceCaption = sourceCaption.take(2000),
            servings = servings,
            prepTimeMinutes = prepMinutes,
            cookTimeMinutes = cookMinutes,
            ingredients = ingredients,
            steps = steps,
            mealPlanDay = mealPlanDay.trim().take(32)
        )
    }
}
