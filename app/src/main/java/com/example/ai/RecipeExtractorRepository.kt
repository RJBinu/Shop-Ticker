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
        val cleanedUrl = RecipeHelpers.extractFirstUrl(socialUrl) ?: socialUrl.trim()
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

        if (videoPayload == null && trimmedCaption.length < 15 && !linkMetadata.hasUsableRecipeContext()) {
            val detailHint = if (cleanedUrl.isNotBlank()) {
                val base = "That ${platform.displayName} link did not expose public recipe text or caption details."
                if (linkMetadata.title.isNotBlank()) {
                    "$base (Title found: \"${linkMetadata.title}\"). Paste the post caption/ingredients below or pick the saved video clip."
                } else {
                    "$base Paste the post caption/ingredients below or upload the video clip (up to 19 MB)."
                }
            } else {
                "Please paste more recipe notes or attach a cooking video clip."
            }
            return Result.failure(RecipeExtractionException(detailHint))
        }

        val promptText = buildString {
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
            if (videoPayload != null) {
                appendLine("An attached video clip (${videoPayload.displayName}) is included. Analyze both spoken narration, visual steps, and on-screen ingredient text overlays.")
            }
        }

        val promptContent = content {
            if (videoPayload != null) {
                inlineData(videoPayload.bytes, videoPayload.mimeType)
            }
            text(promptText)
        }

        val rawJson = try {
            runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onProgress(RecipeExtractProgress.Generating(buffer.length))
                    }
                }
                buffer.toString()
            }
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
            Log.e(TAG, "Firebase AI recipe extraction failed", e)
            return Result.failure(
                RecipeExtractionException(
                    e.localizedMessage ?: "Failed to extract recipe from video.",
                    e
                )
            )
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
        var title = ""
        var author = ""
        var description = ""
        var jsonLd = ""
        var warning: String? = null

        val oEmbedEndpoint = when {
            lower.contains("youtube.com") || lower.contains("youtu.be") ->
                "https://www.youtube.com/oembed?url=${URLEncoder.encode(rawUrl, "UTF-8")}&format=json"
            lower.contains("tiktok.com") ->
                "https://www.tiktok.com/oembed?url=${URLEncoder.encode(rawUrl, "UTF-8")}"
            else -> null
        }

        if (oEmbedEndpoint != null) {
            runCatching {
                val jsonText = httpGetText(oEmbedEndpoint, maxBytes = 128 * 1024)
                val obj = JSONObject(jsonText)
                title = obj.optString("title", "").trim()
                author = obj.optString("author_name", "").trim()
            }.onFailure {
                warning = it.message
            }
        }

        runCatching {
            val html = httpGetText(rawUrl, maxBytes = 512 * 1024)
            val parsed = extractMetaContentFromHtml(html)
            if (title.isBlank() && parsed.title.isNotBlank()) title = parsed.title
            if (description.isBlank() && parsed.description.isNotBlank()) description = parsed.description
            if (jsonLd.isBlank() && parsed.jsonLdRecipeSnippet.isNotBlank()) jsonLd = parsed.jsonLdRecipeSnippet
        }.onFailure {
            if (warning == null) warning = it.message
        }

        SocialLinkMetadata(
            title = title,
            description = description,
            author = author,
            jsonLdRecipeSnippet = jsonLd,
            fetchWarning = warning
        )
    }

    private fun httpGetText(targetUrl: String, maxBytes: Int): String {
        val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 6_000
            instanceFollowRedirects = true
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
            )
            setRequestProperty("Accept", "text/html,application/json;q=0.9,*/*;q=0.8")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            val stream = conn.inputStream
            return stream.use { input ->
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
        } finally {
            conn.disconnect()
        }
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

    return SocialLinkMetadata(
        title = ogTitle.take(300),
        description = (ogDescription.ifEmpty { metaDescription }).take(4000),
        jsonLdRecipeSnippet = recipeLdSnippet
    )
}

private fun extractHtmlAttribute(tag: String, attrName: String): String? {
    val doubleQuoted = Regex("""\b$attrName\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)
        .find(tag)?.groupValues?.getOrNull(1)
    if (doubleQuoted != null) return doubleQuoted
    return Regex("""\b$attrName\s*=\s*'([^']*)'""", RegexOption.IGNORE_CASE)
        .find(tag)?.groupValues?.getOrNull(1)
}

private fun decodeHtmlEntities(input: String): String {
    return input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace(Regex("""\s+"""), " ")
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
