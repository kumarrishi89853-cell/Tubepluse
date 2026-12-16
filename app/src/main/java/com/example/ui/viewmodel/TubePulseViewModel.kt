package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiGrowthService
import com.example.data.model.ChannelProfile
import com.example.data.model.CoachMessage
import com.example.data.model.GrowthCategory
import com.example.data.model.GrowthTask
import com.example.data.model.PipelineStage
import com.example.data.model.SeoPackResult
import com.example.data.model.TaskImpact
import com.example.data.model.TitlePackResult
import com.example.data.model.TitleVariation
import com.example.data.model.VideoBlueprintResult
import com.example.data.model.VideoFormat
import com.example.data.model.VideoPlan
import com.example.data.repository.CreatorRepository
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface StreamState<out T> {
    data object Loading : StreamState<Nothing>
    data class Success<T>(val data: T) : StreamState<T>
    data class Error(val message: String) : StreamState<Nothing>
}

sealed interface AiResultState<out T> {
    data object Idle : AiResultState<Nothing>
    data object Loading : AiResultState<Nothing>
    data class Success<T>(val data: T) : AiResultState<T>
    data class Error(val message: String) : AiResultState<Nothing>
}

class TubePulseViewModel(
    private val repository: CreatorRepository,
    private val aiService: AiGrowthService,
    private val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "TubePulseVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    val channelProfileState: StateFlow<StreamState<ChannelProfile?>> =
        repository.observeChannelProfile(currentUserId)
            .map<ChannelProfile?, StreamState<ChannelProfile?>> { StreamState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing channel profile", root)
                emit(StreamState.Error(root.message ?: "Failed to load channel profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = StreamState.Loading
            )

    val videoPlansState: StateFlow<StreamState<List<VideoPlan>>> =
        repository.observeVideoPlans(currentUserId)
            .map<List<VideoPlan>, StreamState<List<VideoPlan>>> { StreamState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing video plans", root)
                emit(StreamState.Error(root.message ?: "Failed to load video pipeline"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = StreamState.Loading
            )

    val growthTasksState: StateFlow<StreamState<List<GrowthTask>>> =
        repository.observeGrowthTasks(currentUserId)
            .map<List<GrowthTask>, StreamState<List<GrowthTask>>> { StreamState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing growth tasks", root)
                emit(StreamState.Error(root.message ?: "Failed to load growth tasks"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = StreamState.Loading
            )

    private val _blueprintState = MutableStateFlow<AiResultState<VideoBlueprintResult>>(AiResultState.Idle)
    val blueprintState: StateFlow<AiResultState<VideoBlueprintResult>> = _blueprintState.asStateFlow()

    private val _titlePackState = MutableStateFlow<AiResultState<TitlePackResult>>(AiResultState.Idle)
    val titlePackState: StateFlow<AiResultState<TitlePackResult>> = _titlePackState.asStateFlow()

    private val _seoPackState = MutableStateFlow<AiResultState<SeoPackResult>>(AiResultState.Idle)
    val seoPackState: StateFlow<AiResultState<SeoPackResult>> = _seoPackState.asStateFlow()

    private val _isGeneratingWeeklyPlan = MutableStateFlow(false)
    val isGeneratingWeeklyPlan: StateFlow<Boolean> = _isGeneratingWeeklyPlan.asStateFlow()

    private val _coachMessages = MutableStateFlow(
        listOf(
            CoachMessage(
                id = "welcome",
                isFromUser = false,
                text = "Welcome to TubePulse AI Coach. Tell me what video you are planning or which metric you want to lift (CTR, 30s retention, or Shorts reach) and I will map out your next growth play."
            )
        )
    )
    val coachMessages: StateFlow<List<CoachMessage>> = _coachMessages.asStateFlow()

    private val _isCoachStreaming = MutableStateFlow(false)
    val isCoachStreaming: StateFlow<Boolean> = _isCoachStreaming.asStateFlow()

    private val _coachError = MutableStateFlow<String?>(null)
    val coachError: StateFlow<String?> = _coachError.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val chatHistory = mutableListOf<Content>()

    private fun unwrapFirestoreError(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    private fun currentProfileOrNull(): ChannelProfile? =
        (channelProfileState.value as? StreamState.Success)?.data

    fun consumeFeedbackMessage() {
        _feedbackMessage.value = null
    }

    fun dismissCoachError() {
        _coachError.value = null
    }

    // --- Channel Profile & Growth Tasks ---

    fun saveChannelProfile(
        channelName: String,
        niche: String,
        targetAudience: String,
        subscriberGoal: Long,
        currentSubscribers: Long,
        weeklyUploadTarget: Long,
        primaryChallenge: String
    ) {
        viewModelScope.launch {
            val result = repository.saveChannelProfile(
                channelName = channelName,
                niche = niche,
                targetAudience = targetAudience,
                subscriberGoal = subscriberGoal,
                currentSubscribers = currentSubscribers,
                weeklyUploadTarget = weeklyUploadTarget,
                primaryChallenge = primaryChallenge
            )
            _feedbackMessage.value = result.fold(
                onSuccess = { "Channel profile saved" },
                onFailure = { it.localizedMessage ?: "Failed to save channel profile" }
            )
        }
    }

    fun addCustomGrowthTask(title: String, category: GrowthCategory, impact: TaskImpact) {
        viewModelScope.launch {
            val result = repository.addGrowthTask(title, category, impact)
            result.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Could not add growth task"
            }
        }
    }

    fun toggleGrowthTask(task: GrowthTask) {
        viewModelScope.launch {
            val result = repository.toggleGrowthTask(task.id, !task.completed)
            result.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Could not update task"
            }
        }
    }

    fun deleteGrowthTask(taskId: String) {
        viewModelScope.launch {
            val result = repository.deleteGrowthTask(taskId)
            result.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Could not delete task"
            }
        }
    }

    fun generateWeeklyGrowthPlan() {
        if (_isGeneratingWeeklyPlan.value) return
        viewModelScope.launch {
            _isGeneratingWeeklyPlan.value = true
            try {
                val suggested = aiService.generateWeeklyGrowthPlan(currentProfileOrNull())
                if (suggested.isEmpty()) {
                    _feedbackMessage.value = "AI returned no growth tasks. Please try again."
                } else {
                    val saveResult = repository.addGrowthTasksBatch(
                        suggested.map { Triple(it.title, it.category, it.impact) }
                    )
                    _feedbackMessage.value = saveResult.fold(
                        onSuccess = { "Added ${suggested.size} AI growth actions" },
                        onFailure = { it.localizedMessage ?: "Failed to save AI tasks" }
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Weekly plan timed out", e)
                _feedbackMessage.value = "AI request timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate weekly growth plan", e)
                _feedbackMessage.value = e.localizedMessage ?: "Failed to generate weekly plan"
            } finally {
                _isGeneratingWeeklyPlan.value = false
            }
        }
    }

    // --- AI Lab ---

    fun generateBlueprint(topic: String, format: VideoFormat) {
        val clean = topic.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _blueprintState.value = AiResultState.Loading
            try {
                val result = aiService.generateVideoBlueprint(clean, format, currentProfileOrNull())
                _blueprintState.value = AiResultState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Blueprint timed out", e)
                _blueprintState.value = AiResultState.Error("Generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Blueprint generation failed", e)
                _blueprintState.value = AiResultState.Error(
                    e.localizedMessage ?: "Failed to generate video blueprint."
                )
            }
        }
    }

    fun generateTitlePack(draftTitle: String, format: VideoFormat) {
        val clean = draftTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _titlePackState.value = AiResultState.Loading
            try {
                val result = aiService.generateTitleVariations(clean, format, currentProfileOrNull())
                _titlePackState.value = AiResultState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Title pack timed out", e)
                _titlePackState.value = AiResultState.Error("Title generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Title generation failed", e)
                _titlePackState.value = AiResultState.Error(
                    e.localizedMessage ?: "Failed to generate titles."
                )
            }
        }
    }

    fun generateSeoPack(videoTitle: String, summary: String) {
        val cleanTitle = videoTitle.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            _seoPackState.value = AiResultState.Loading
            try {
                val result = aiService.generateSeoPack(cleanTitle, summary.trim(), currentProfileOrNull())
                _seoPackState.value = AiResultState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "SEO pack timed out", e)
                _seoPackState.value = AiResultState.Error("SEO generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "SEO generation failed", e)
                _seoPackState.value = AiResultState.Error(
                    e.localizedMessage ?: "Failed to generate SEO pack."
                )
            }
        }
    }

    fun saveBlueprintToPipeline(blueprint: VideoBlueprintResult) {
        val beatsText = if (blueprint.retentionBeats.isNotEmpty()) {
            "Retention Beats:\n" + blueprint.retentionBeats.mapIndexed { idx, b -> "${idx + 1}. $b" }.joinToString("\n")
        } else null

        val thumb = if (blueprint.thumbnailOverlayText.isNotBlank()) {
            "${blueprint.thumbnailConcept} [Text: ${blueprint.thumbnailOverlayText}]"
        } else {
            blueprint.thumbnailConcept
        }

        viewModelScope.launch {
            val result = repository.addVideoPlan(
                VideoPlan(
                    title = blueprint.title,
                    format = blueprint.format.name,
                    stage = PipelineStage.IDEA.name,
                    hook = blueprint.hookScript,
                    thumbnailConcept = thumb,
                    seoTags = blueprint.seoTags,
                    seoDescription = blueprint.seoDescription,
                    estimatedCtrScore = blueprint.estimatedCtrScore.toLong(),
                    checklistDone = 1L,
                    notes = beatsText
                )
            )
            _feedbackMessage.value = result.fold(
                onSuccess = { "Saved \"${blueprint.title.take(28)}\" to Pipeline" },
                onFailure = { it.localizedMessage ?: "Could not save video plan" }
            )
        }
    }

    fun saveTitleVariationToPipeline(variation: TitleVariation, format: VideoFormat) {
        viewModelScope.launch {
            val result = repository.addVideoPlan(
                VideoPlan(
                    title = variation.title,
                    format = format.name,
                    stage = PipelineStage.IDEA.name,
                    hook = variation.whyItWorks,
                    thumbnailConcept = "Overlay: ${variation.thumbnailText} (${variation.angle} angle)",
                    seoTags = emptyList(),
                    seoDescription = "",
                    estimatedCtrScore = variation.ctrScore.toLong(),
                    checklistDone = 1L
                )
            )
            _feedbackMessage.value = result.fold(
                onSuccess = { "Saved title to Pipeline" },
                onFailure = { it.localizedMessage ?: "Could not save title" }
            )
        }
    }

    fun saveSeoPackToPipeline(videoTitle: String, seoPack: SeoPackResult) {
        viewModelScope.launch {
            val hashtagsLine = if (seoPack.hashtags.isNotEmpty()) {
                "\n\n" + seoPack.hashtags.joinToString(" ")
            } else ""
            val result = repository.addVideoPlan(
                VideoPlan(
                    title = videoTitle,
                    format = VideoFormat.LONG_FORM.name,
                    stage = PipelineStage.SCRIPTING.name,
                    hook = "",
                    thumbnailConcept = "",
                    seoTags = seoPack.tags,
                    seoDescription = (seoPack.seoDescription + hashtagsLine).take(2000),
                    estimatedCtrScore = 84L,
                    checklistDone = 2L,
                    notes = "Pinned Comment CTA: ${seoPack.pinnedCommentCta}".takeIf {
                        seoPack.pinnedCommentCta.isNotBlank()
                    }
                )
            )
            _feedbackMessage.value = result.fold(
                onSuccess = { "Saved SEO pack to Pipeline" },
                onFailure = { it.localizedMessage ?: "Could not save SEO pack" }
            )
        }
    }

    // --- Content Pipeline CRUD ---

    fun addManualVideoPlan(
        title: String,
        format: VideoFormat,
        hook: String,
        thumbnailConcept: String
    ) {
        viewModelScope.launch {
            val result = repository.addVideoPlan(
                VideoPlan(
                    title = title,
                    format = format.name,
                    stage = PipelineStage.IDEA.name,
                    hook = hook,
                    thumbnailConcept = thumbnailConcept,
                    estimatedCtrScore = 78L,
                    checklistDone = 0L
                )
            )
            _feedbackMessage.value = result.fold(
                onSuccess = { "Added video to Pipeline" },
                onFailure = { it.localizedMessage ?: "Could not add video" }
            )
        }
    }

    fun updateVideoPlan(plan: VideoPlan) {
        viewModelScope.launch {
            val result = repository.updateVideoPlan(plan)
            _feedbackMessage.value = result.fold(
                onSuccess = { "Updated video plan" },
                onFailure = { it.localizedMessage ?: "Could not update video plan" }
            )
        }
    }

    fun advanceVideoStage(plan: VideoPlan) {
        val current = PipelineStage.fromRaw(plan.stage)
        val next = current.next()
        val updatedChecklist = when (next) {
            PipelineStage.IDEA -> plan.checklistDone
            PipelineStage.SCRIPTING -> maxOf(plan.checklistDone, 2L)
            PipelineStage.FILMING -> maxOf(plan.checklistDone, 4L)
            PipelineStage.PUBLISHED -> 5L
        }
        viewModelScope.launch {
            val result = repository.advanceVideoStage(plan.id, next, updatedChecklist)
            result.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Failed to advance stage"
            }
        }
    }

    fun deleteVideoPlan(planId: String) {
        viewModelScope.launch {
            val result = repository.deleteVideoPlan(planId)
            _feedbackMessage.value = result.fold(
                onSuccess = { "Removed from Pipeline" },
                onFailure = { it.localizedMessage ?: "Could not delete video plan" }
            )
        }
    }

    // --- AI Coach Multi-Turn Streaming Chat ---

    fun sendCoachMessage(message: String) {
        val clean = message.trim()
        if (clean.isEmpty() || _isCoachStreaming.value) return

        val userMsg = CoachMessage(
            id = UUID.randomUUID().toString(),
            isFromUser = true,
            text = clean
        )
        val aiMsgId = UUID.randomUUID().toString()
        val placeholderAiMsg = CoachMessage(
            id = aiMsgId,
            isFromUser = false,
            text = "",
            isStreaming = true
        )

        _coachError.value = null
        _isCoachStreaming.value = true
        _coachMessages.update { it + userMsg + placeholderAiMsg }

        viewModelScope.launch {
            var latestReply = ""
            try {
                aiService.streamCoachReply(
                    history = chatHistory.toList(),
                    userMessage = clean,
                    profile = currentProfileOrNull()
                ).collect { partialText ->
                    latestReply = partialText
                    _coachMessages.update { list ->
                        list.map { msg ->
                            if (msg.id == aiMsgId) {
                                msg.copy(text = partialText, isStreaming = true)
                            } else msg
                        }
                    }
                }

                if (latestReply.isBlank()) {
                    _coachMessages.update { list -> list.filterNot { it.id == aiMsgId } }
                    _coachError.value = "AI Coach returned an empty response. Please try again."
                } else {
                    chatHistory.add(content("user") { text(clean) })
                    chatHistory.add(content("model") { text(latestReply) })
                    _coachMessages.update { list ->
                        list.map { msg ->
                            if (msg.id == aiMsgId) msg.copy(isStreaming = false) else msg
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Coach timed out", e)
                _coachMessages.update { list -> list.filterNot { it.id == aiMsgId && it.text.isBlank() } }
                _coachError.value = "AI Coach timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Coach failed", e)
                _coachMessages.update { list -> list.filterNot { it.id == aiMsgId } }
                _coachError.value = e.localizedMessage ?: "AI Coach failed to respond."
            } finally {
                _isCoachStreaming.value = false
            }
        }
    }

    fun clearCoachChat() {
        if (_isCoachStreaming.value) return
        chatHistory.clear()
        _coachError.value = null
        _coachMessages.value = listOf(
            CoachMessage(
                id = "welcome_${System.currentTimeMillis()}",
                isFromUser = false,
                text = "Fresh strategy session started. Ask me anything about your next upload, thumbnail CTR, or audience retention."
            )
        )
    }
}
