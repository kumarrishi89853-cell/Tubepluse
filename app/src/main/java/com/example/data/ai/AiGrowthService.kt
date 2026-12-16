package com.example.data.ai

import android.util.Log
import com.example.data.model.ChannelProfile
import com.example.data.model.GrowthCategory
import com.example.data.model.SeoPackResult
import com.example.data.model.SuggestedGrowthTask
import com.example.data.model.TaskImpact
import com.example.data.model.TitlePackResult
import com.example.data.model.TitleVariation
import com.example.data.model.VideoBlueprintResult
import com.example.data.model.VideoFormat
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiGrowthService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

class AiGrowthService {

    private val blueprintSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string(description = "High-CTR YouTube video title under 75 characters"),
                "estimatedCtrScore" to Schema.integer(description = "Estimated CTR appeal score from 60 to 99"),
                "hookScript" to Schema.string(description = "Compelling opening 3 to 15 second spoken hook"),
                "thumbnailConcept" to Schema.string(description = "Concrete visual composition and facial expression/subject for the thumbnail"),
                "thumbnailOverlayText" to Schema.string(description = "2 to 4 bold words for thumbnail text overlay"),
                "retentionBeats" to Schema.array(
                    items = Schema.string(),
                    description = "4 to 5 sequential pacing beats to hold viewer retention"
                ),
                "seoDescription" to Schema.string(description = "YouTube SEO description first 2-3 sentences plus timestamps teaser"),
                "seoTags" to Schema.array(
                    items = Schema.string(),
                    description = "8 to 12 searchable YouTube tags"
                )
            )
        )
    }

    private val titlePackSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "variations" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string(description = "Optimized YouTube title"),
                            "angle" to Schema.string(description = "Psychological hook angle such as Curiosity Gap, How-To, Bold Claim, Story, or Contrarian"),
                            "ctrScore" to Schema.integer(description = "Estimated CTR score from 65 to 99"),
                            "thumbnailText" to Schema.string(description = "Short 2-4 word thumbnail overlay"),
                            "whyItWorks" to Schema.string(description = "One-sentence explanation of why viewers click")
                        )
                    ),
                    description = "5 distinct high-CTR title variations"
                )
            )
        )
    }

    private val seoPackSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "seoDescription" to Schema.string(description = "Ready-to-paste YouTube description with search keywords in the first 150 characters"),
                "tags" to Schema.array(
                    items = Schema.string(),
                    description = "10 to 14 relevant YouTube search tags"
                ),
                "hashtags" to Schema.array(
                    items = Schema.string(),
                    description = "3 to 5 YouTube hashtags starting with #"
                ),
                "pinnedCommentCta" to Schema.string(description = "Engaging pinned comment question to boost comment velocity")
            )
        )
    }

    private val weeklyPlanSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "tasks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string(description = "Specific actionable growth task under 110 characters"),
                            "category" to Schema.enumeration(
                                values = listOf("CTR", "RETENTION", "SEO", "CONSISTENCY", "COMMUNITY"),
                                description = "Growth lever category"
                            ),
                            "impact" to Schema.enumeration(
                                values = listOf("HIGH", "MEDIUM"),
                                description = "Expected growth impact"
                            )
                        )
                    ),
                    description = "4 actionable weekly YouTube growth tasks"
                )
            )
        )
    }

    private fun createStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        tokens: Int = 4096
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = tokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemPrompt) },
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryBlueprintModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, blueprintSchema, 4096)
    }
    private val fallbackBlueprintModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, blueprintSchema, 4096)
    }

    private val primaryTitleModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, titlePackSchema, 8192)
    }
    private val fallbackTitleModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, titlePackSchema, 8192)
    }

    private val primarySeoModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, seoPackSchema, 4096)
    }
    private val fallbackSeoModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, seoPackSchema, 4096)
    }

    private val primaryWeeklyModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, weeklyPlanSchema, 4096)
    }
    private val fallbackWeeklyModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, weeklyPlanSchema, 4096)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamStructuredJson(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String = runWithFallback(primary, fallback) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        buffer.toString()
    }

    private fun channelContextSnippet(profile: ChannelProfile?): String {
        if (profile == null) {
            return "General YouTube creator aiming to grow views, CTR, retention, and subscribers."
        }
        return buildString {
            append("Channel: ${profile.channelName}. ")
            append("Niche: ${profile.niche}. ")
            if (profile.targetAudience.isNotBlank()) {
                append("Target audience: ${profile.targetAudience}. ")
            }
            append("Current subscribers: ${profile.currentSubscribers}, Goal: ${profile.subscriberGoal}. ")
            append("Weekly upload target: ${profile.weeklyUploadTarget}. ")
            append("Primary challenge: ${profile.primaryChallenge}.")
        }
    }

    suspend fun generateVideoBlueprint(
        topic: String,
        format: VideoFormat,
        profile: ChannelProfile?
    ): VideoBlueprintResult {
        val prompt = """
            You are an elite YouTube growth strategist and retention scriptwriter.
            Channel context: ${channelContextSnippet(profile)}
            Format: ${format.label} (${format.name})
            Video topic / seed idea: "$topic"

            Create a complete high-CTR, high-retention video blueprint tailored specifically to this format and channel context.
            For Shorts, keep the hook ultra-punchy (under 3 seconds) and retention beats fast-paced.
            For Long-form, craft a curiosity-driven packaging (title + thumbnail concept) and strong 15-second hook.
        """.trimIndent()

        val rawJson = streamStructuredJson(primaryBlueprintModel, fallbackBlueprintModel, prompt)
        if (rawJson.isBlank()) throw IllegalStateException("AI returned an empty blueprint response.")

        val json = JSONObject(rawJson)
        val beatsArray = json.optJSONArray("retentionBeats")
        val beats = if (beatsArray != null) {
            (0 until beatsArray.length()).mapNotNull { beatsArray.optString(it).takeIf { s -> s.isNotBlank() } }
        } else emptyList()

        val tagsArray = json.optJSONArray("seoTags")
        val tags = if (tagsArray != null) {
            (0 until tagsArray.length()).mapNotNull { tagsArray.optString(it).takeIf { s -> s.isNotBlank() } }.take(15)
        } else emptyList()

        return VideoBlueprintResult(
            title = json.getString("title").trim(),
            format = format,
            estimatedCtrScore = json.optInt("estimatedCtrScore", 84).coerceIn(0, 100),
            hookScript = json.optString("hookScript", "").trim(),
            thumbnailConcept = json.optString("thumbnailConcept", "").trim(),
            thumbnailOverlayText = json.optString("thumbnailOverlayText", "").trim(),
            retentionBeats = beats,
            seoDescription = json.optString("seoDescription", "").trim(),
            seoTags = tags
        )
    }

    suspend fun generateTitleVariations(
        draftTitle: String,
        format: VideoFormat,
        profile: ChannelProfile?
    ): TitlePackResult {
        val prompt = """
            You are a YouTube packaging & CTR optimization expert.
            Channel context: ${channelContextSnippet(profile)}
            Video format: ${format.label}
            Draft title or topic: "$draftTitle"

            Generate 5 distinct, click-worthy YouTube title variations using proven angles
            (Curiosity Gap, Bold Claim, Actionable How-To, Story/Transformation, Contrarian).
            Keep titles concise, avoid spammy all-caps clickbait, and pair each with short thumbnail overlay text (2-4 words).
        """.trimIndent()

        val rawJson = streamStructuredJson(primaryTitleModel, fallbackTitleModel, prompt)
        if (rawJson.isBlank()) throw IllegalStateException("AI returned an empty title pack response.")

        val json = JSONObject(rawJson)
        val array = json.getJSONArray("variations")
        val list = (0 until array.length()).map { idx ->
            val obj = array.getJSONObject(idx)
            TitleVariation(
                title = obj.getString("title").trim(),
                angle = obj.optString("angle", "Curiosity").trim(),
                ctrScore = obj.optInt("ctrScore", 82).coerceIn(0, 100),
                thumbnailText = obj.optString("thumbnailText", "").trim(),
                whyItWorks = obj.optString("whyItWorks", "").trim()
            )
        }
        return TitlePackResult(topic = draftTitle, variations = list)
    }

    suspend fun generateSeoPack(
        videoTitle: String,
        summary: String,
        profile: ChannelProfile?
    ): SeoPackResult {
        val prompt = """
            You are a YouTube Search & Discovery SEO specialist.
            Channel context: ${channelContextSnippet(profile)}
            Video title: "$videoTitle"
            Summary / key points: "$summary"

            Generate an algorithm-friendly YouTube description (putting primary keywords naturally in the first 2 lines),
            12 high-intent search tags, 4 hashtags, and an engaging pinned comment CTA question.
        """.trimIndent()

        val rawJson = streamStructuredJson(primarySeoModel, fallbackSeoModel, prompt)
        if (rawJson.isBlank()) throw IllegalStateException("AI returned an empty SEO pack response.")

        val json = JSONObject(rawJson)
        val tagsArr = json.optJSONArray("tags")
        val tags = if (tagsArr != null) {
            (0 until tagsArr.length()).mapNotNull { tagsArr.optString(it).takeIf { s -> s.isNotBlank() } }.take(15)
        } else emptyList()

        val hashArr = json.optJSONArray("hashtags")
        val hashtags = if (hashArr != null) {
            (0 until hashArr.length()).mapNotNull { hashArr.optString(it).takeIf { s -> s.isNotBlank() } }.take(6)
        } else emptyList()

        return SeoPackResult(
            seoDescription = json.optString("seoDescription", "").trim(),
            tags = tags,
            hashtags = hashtags,
            pinnedCommentCta = json.optString("pinnedCommentCta", "").trim()
        )
    }

    suspend fun generateWeeklyGrowthPlan(profile: ChannelProfile?): List<SuggestedGrowthTask> {
        val prompt = """
            You are a YouTube growth coach creating a focused weekly action sprint.
            Channel context: ${channelContextSnippet(profile)}

            Generate 4 concrete, specific, high-leverage tasks this creator can complete this week to grow their channel,
            directly addressing their primary challenge and upload cadence.
        """.trimIndent()

        val rawJson = streamStructuredJson(primaryWeeklyModel, fallbackWeeklyModel, prompt)
        if (rawJson.isBlank()) throw IllegalStateException("AI returned an empty weekly plan response.")

        val json = JSONObject(rawJson)
        val arr = json.getJSONArray("tasks")
        return (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            SuggestedGrowthTask(
                title = obj.getString("title").trim().take(140),
                category = GrowthCategory.fromRaw(obj.optString("category")),
                impact = TaskImpact.fromRaw(obj.optString("impact"))
            )
        }
    }

    fun streamCoachReply(
        history: List<Content>,
        userMessage: String,
        profile: ChannelProfile?
    ): Flow<String> = flow {
        val systemPrompt = """
            You are TubePulse AI Coach, an expert YouTube channel growth strategist specializing in packaging (titles & thumbnails),
            viewer retention, Shorts-to-long-form funnels, and sustainable creator workflows.
            Channel context: ${channelContextSnippet(profile)}
            Give practical, specific, step-by-step advice tailored to this creator's niche and challenge.
            Keep responses structured, scannable with bullet points, and encouraging without fluff.
        """.trimIndent()

        val primaryChatModel = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemPrompt)
        val fallbackChatModel = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemPrompt)

        val accumulated = StringBuilder()
        var emittedAny = false

        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = primaryChatModel.startChat(history = history)
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAny = true
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (emittedAny) {
                Log.w(TAG, "Primary chat timed out mid-stream; returning partial or retrying fallback", e)
            }
            Log.w(TAG, "Primary chat timed out; switching to fallback model", e)
            accumulated.clear()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallbackChatModel.startChat(history = history)
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary chat hit transient failure; switching to fallback model", e)
            accumulated.clear()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallbackChatModel.startChat(history = history)
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
        }
    }
}
