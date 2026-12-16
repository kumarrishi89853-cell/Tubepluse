package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ChannelProfile
import com.example.data.model.GrowthCategory
import com.example.data.model.GrowthTask
import com.example.data.model.PipelineStage
import com.example.data.model.TaskImpact
import com.example.data.model.VideoFormat
import com.example.data.model.VideoPlan
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CreatorRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Authenticated user changed; refusing cross-user access." }
        }
        return uid
    }

    private fun handleStreamError(error: Throwable, op: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    // --- Channel Profile (/users/{userId}) ---

    fun observeChannelProfile(userId: String): Flow<ChannelProfile?> {
        val path = "users/$userId"
        return db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        ChannelProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                handleStreamError(error, OperationType.GET, path, userId)
            }
    }

    suspend fun saveChannelProfile(
        channelName: String,
        niche: String,
        targetAudience: String,
        subscriberGoal: Long,
        currentSubscribers: Long,
        weeklyUploadTarget: Long,
        primaryChallenge: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = channelName.trim().take(60)
            val cleanNiche = niche.trim().take(80)
            val cleanAudience = targetAudience.trim().take(120)
            val cleanChallenge = primaryChallenge.trim().take(60)
            require(cleanName.isNotEmpty()) { "Channel name is required." }
            require(cleanNiche.isNotEmpty()) { "Channel niche is required." }
            require(cleanChallenge.isNotEmpty()) { "Primary challenge is required." }

            val boundedCurrent = currentSubscribers.coerceIn(0L, 100_000_000L)
            val boundedGoal = subscriberGoal.coerceIn(0L, 100_000_000L)
            val boundedWeekly = weeklyUploadTarget.coerceIn(1L, 21L)

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val exists = docRef.get().await().exists()

            if (exists) {
                docRef.update(
                    mapOf(
                        "channelName" to cleanName,
                        "niche" to cleanNiche,
                        "targetAudience" to cleanAudience,
                        "subscriberGoal" to boundedGoal,
                        "currentSubscribers" to boundedCurrent,
                        "weeklyUploadTarget" to boundedWeekly,
                        "primaryChallenge" to cleanChallenge,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "channelName" to cleanName,
                        "niche" to cleanNiche,
                        "targetAudience" to cleanAudience,
                        "subscriberGoal" to boundedGoal,
                        "currentSubscribers" to boundedCurrent,
                        "weeklyUploadTarget" to boundedWeekly,
                        "primaryChallenge" to cleanChallenge,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Video Plans (/users/{userId}/videoPlans/{planId}) ---

    fun observeVideoPlans(userId: String): Flow<List<VideoPlan>> {
        val path = "users/$userId/videoPlans"
        return db.collection("users").document(userId).collection("videoPlans")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    VideoPlan::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, path, userId)
            }
    }

    suspend fun addVideoPlan(plan: VideoPlan): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/videoPlans"
        return try {
            val uid = requireUserId()
            val cleanTitle = plan.title.trim().take(140)
            require(cleanTitle.isNotEmpty()) { "Video title is required." }

            val validFormat = VideoFormat.fromRaw(plan.format).name
            val validStage = PipelineStage.fromRaw(plan.stage).name
            val cleanHook = plan.hook.trim().take(600)
            val cleanThumb = plan.thumbnailConcept.trim().take(400)
            val cleanTags = plan.seoTags
                .map { it.trim().take(40) }
                .filter { it.isNotEmpty() }
                .take(15)
            val cleanDesc = plan.seoDescription.trim().take(2000)
            val boundedCtr = plan.estimatedCtrScore.coerceIn(0L, 100L)
            val boundedChecklist = plan.checklistDone.coerceIn(0L, 10L)
            val cleanNotes = plan.notes?.trim()?.take(2000)?.takeIf { it.isNotEmpty() }

            val docRef = db.collection("users").document(uid).collection("videoPlans").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "title" to cleanTitle,
                "format" to validFormat,
                "stage" to validStage,
                "hook" to cleanHook,
                "thumbnailConcept" to cleanThumb,
                "seoTags" to cleanTags,
                "seoDescription" to cleanDesc,
                "estimatedCtrScore" to boundedCtr,
                "checklistDone" to boundedChecklist,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNotes != null) {
                payload["notes"] = cleanNotes
            }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateVideoPlan(plan: VideoPlan): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/videoPlans/${plan.id}"
        return try {
            val uid = requireUserId()
            require(plan.id.isNotBlank()) { "Plan ID is required for update." }
            val cleanTitle = plan.title.trim().take(140)
            require(cleanTitle.isNotEmpty()) { "Video title is required." }

            val docRef = db.collection("users").document(uid)
                .collection("videoPlans").document(plan.id)
            docPath = docRef.path

            val cleanNotes = plan.notes?.trim()?.take(2000)?.takeIf { it.isNotEmpty() }
            val payload = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "format" to VideoFormat.fromRaw(plan.format).name,
                "stage" to PipelineStage.fromRaw(plan.stage).name,
                "hook" to plan.hook.trim().take(600),
                "thumbnailConcept" to plan.thumbnailConcept.trim().take(400),
                "seoTags" to plan.seoTags.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(15),
                "seoDescription" to plan.seoDescription.trim().take(2000),
                "estimatedCtrScore" to plan.estimatedCtrScore.coerceIn(0L, 100L),
                "checklistDone" to plan.checklistDone.coerceIn(0L, 10L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNotes != null) {
                payload["notes"] = cleanNotes
            }

            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun advanceVideoStage(
        planId: String,
        nextStage: PipelineStage,
        checklistDone: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/videoPlans/$planId"
        return try {
            val uid = requireUserId()
            require(planId.isNotBlank()) { "Plan ID is required." }
            val docRef = db.collection("users").document(uid)
                .collection("videoPlans").document(planId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "stage" to nextStage.name,
                    "checklistDone" to checklistDone.coerceIn(0L, 10L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVideoPlan(planId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/videoPlans/$planId"
        return try {
            val uid = requireUserId()
            require(planId.isNotBlank()) { "Plan ID is required." }
            val docRef = db.collection("users").document(uid)
                .collection("videoPlans").document(planId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Growth Tasks (/users/{userId}/growthTasks/{taskId}) ---

    fun observeGrowthTasks(userId: String): Flow<List<GrowthTask>> {
        val path = "users/$userId/growthTasks"
        return db.collection("users").document(userId).collection("growthTasks")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    GrowthTask::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(
                    compareBy<GrowthTask> { it.completed }
                        .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                )
            }
            .catch { error ->
                handleStreamError(error, OperationType.LIST, path, userId)
            }
    }

    suspend fun addGrowthTask(
        title: String,
        category: GrowthCategory,
        impact: TaskImpact
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/growthTasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(140)
            require(cleanTitle.isNotEmpty()) { "Task title is required." }
            val docRef = db.collection("users").document(uid).collection("growthTasks").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "category" to category.name,
                    "impact" to impact.name,
                    "completed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addGrowthTasksBatch(tasks: List<Triple<String, GrowthCategory, TaskImpact>>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/growthTasks"
        return try {
            val uid = requireUserId()
            val collectionRef = db.collection("users").document(uid).collection("growthTasks")
            val batch = db.batch()
            tasks.take(6).forEach { (title, category, impact) ->
                val cleanTitle = title.trim().take(140)
                if (cleanTitle.isNotEmpty()) {
                    val docRef = collectionRef.document()
                    docPath = docRef.path
                    batch.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "title" to cleanTitle,
                            "category" to category.name,
                            "impact" to impact.name,
                            "completed" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleGrowthTask(taskId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/growthTasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID is required." }
            val docRef = db.collection("users").document(uid)
                .collection("growthTasks").document(taskId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteGrowthTask(taskId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/growthTasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID is required." }
            val docRef = db.collection("users").document(uid)
                .collection("growthTasks").document(taskId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
