package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VideoFormat(val label: String) {
    LONG_FORM("Long-form"),
    SHORTS("Shorts"),
    LIVE("Live");

    companion object {
        fun fromRaw(raw: String?): VideoFormat =
            entries.firstOrNull { it.name == raw } ?: LONG_FORM
    }
}

enum class PipelineStage(val label: String) {
    IDEA("Idea"),
    SCRIPTING("Scripting"),
    FILMING("Filming"),
    PUBLISHED("Published");

    fun next(): PipelineStage = when (this) {
        IDEA -> SCRIPTING
        SCRIPTING -> FILMING
        FILMING -> PUBLISHED
        PUBLISHED -> PUBLISHED
    }

    companion object {
        fun fromRaw(raw: String?): PipelineStage =
            entries.firstOrNull { it.name == raw } ?: IDEA
    }
}

enum class GrowthCategory(val label: String) {
    CTR("CTR"),
    RETENTION("Retention"),
    SEO("SEO"),
    CONSISTENCY("Cadence"),
    COMMUNITY("Community");

    companion object {
        fun fromRaw(raw: String?): GrowthCategory =
            entries.firstOrNull { it.name == raw } ?: CTR
    }
}

enum class TaskImpact(val label: String) {
    HIGH("High Impact"),
    MEDIUM("Medium Impact");

    companion object {
        fun fromRaw(raw: String?): TaskImpact =
            entries.firstOrNull { it.name == raw } ?: HIGH
    }
}

@Keep
@IgnoreExtraProperties
data class ChannelProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val channelName: String = "",
    val niche: String = "",
    val targetAudience: String = "",
    val subscriberGoal: Long = 10000L,
    val currentSubscribers: Long = 0L,
    val weeklyUploadTarget: Long = 2L,
    val primaryChallenge: String = "Click-Through Rate",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoPlan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val format: String = VideoFormat.LONG_FORM.name,
    val stage: String = PipelineStage.IDEA.name,
    val hook: String = "",
    val thumbnailConcept: String = "",
    val seoTags: List<String> = emptyList(),
    val seoDescription: String = "",
    val estimatedCtrScore: Long = 80L,
    val checklistDone: Long = 0L,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GrowthTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = GrowthCategory.CTR.name,
    val impact: String = TaskImpact.HIGH.name,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- AI Generation Result Models ---

data class VideoBlueprintResult(
    val title: String,
    val format: VideoFormat,
    val estimatedCtrScore: Int,
    val hookScript: String,
    val thumbnailConcept: String,
    val thumbnailOverlayText: String,
    val retentionBeats: List<String>,
    val seoDescription: String,
    val seoTags: List<String>
)

data class TitleVariation(
    val title: String,
    val angle: String,
    val ctrScore: Int,
    val thumbnailText: String,
    val whyItWorks: String
)

data class TitlePackResult(
    val topic: String,
    val variations: List<TitleVariation>
)

data class SeoPackResult(
    val seoDescription: String,
    val tags: List<String>,
    val hashtags: List<String>,
    val pinnedCommentCta: String
)

data class SuggestedGrowthTask(
    val title: String,
    val category: GrowthCategory,
    val impact: TaskImpact
)

data class CoachMessage(
    val id: String,
    val isFromUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)
