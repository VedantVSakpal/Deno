package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ActivityLog
import com.example.data.model.ActivityStatus
import com.example.data.model.ChatMessage
import com.example.data.model.DenoLanguage
import com.example.data.model.DenoMemory
import com.example.data.model.DenoNote
import com.example.data.model.DenoTask
import com.example.data.model.DeviceType
import com.example.data.model.PairedDevice
import com.example.data.model.ResponseLength
import com.example.data.model.TaskPriority
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Firestore repository strictly scoped to the signed-in Google user's UID
 * and bound exclusively to the provisioned named database ID.
 */
class DenoRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access DENO data.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> Flow<T>.guardFirestore(
        uid: String,
        operation: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
        throw error
    }

    // --- Profile ---

    fun observeProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .guardFirestore(uid, OperationType.GET, "users/$uid")
        )
    }

    suspend fun ensureProfile(defaultDisplayName: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val cleanName = defaultDisplayName.trim().take(80).ifBlank { "Sir" }
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "preferredLanguage" to DenoLanguage.ENGLISH.name,
                        "addressAs" to "Sir",
                        "responseLength" to ResponseLength.BALANCED.name,
                        "autoSpeak" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        preferredLanguage: DenoLanguage,
        addressAs: String,
        responseLength: ResponseLength,
        autoSpeak: Boolean
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "displayName" to displayName.trim().take(80).ifBlank { "Sir" },
                    "preferredLanguage" to preferredLanguage.name,
                    "addressAs" to addressAs.trim().take(30).ifBlank { "Sir" },
                    "responseLength" to responseLength.name,
                    "autoSpeak" to autoSpeak,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Messages ---

    fun observeMessages(): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/messages"
        emitAll(
            userDoc(uid).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(100)
                .snapshots()
                .map { snap -> snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    suspend fun addMessage(
        role: String,
        content: String,
        provider: String,
        model: String,
        latencyMs: Long,
        sources: List<String> = emptyList()
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/messages"
        return try {
            val uid = requireUserId()
            val safeRole = role.uppercase().takeIf { it in listOf("USER", "ASSISTANT", "SYSTEM") } ?: "ASSISTANT"
            val ref = userDoc(uid).collection("messages").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "role" to safeRole,
                    "content" to content.trim().take(16000).ifBlank { "(empty)" },
                    "provider" to provider.trim().take(60).ifBlank { "DENO" },
                    "model" to model.trim().take(120).ifBlank { "local" },
                    "latencyMs" to latencyMs.coerceIn(0L, 600000L),
                    "sources" to sources.take(20),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(messageId: String): Result<Unit> = deleteDoc("messages", messageId)

    // --- Tasks ---

    fun observeTasks(): Flow<List<DenoTask>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/tasks"
        emitAll(
            userDoc(uid).collection("tasks")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(DenoTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    suspend fun addTask(
        title: String,
        details: String = "",
        dueLabel: String = "",
        priority: TaskPriority = TaskPriority.NORMAL
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks"
        return try {
            val uid = requireUserId()
            require(title.isNotBlank()) { "Task title is required" }
            val ref = userDoc(uid).collection("tasks").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(200),
                    "details" to details.trim().take(2000),
                    "dueLabel" to dueLabel.trim().take(80),
                    "completed" to false,
                    "priority" to priority.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(taskId: String, completed: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("tasks").document(taskId)
            path = ref.path
            ref.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> = deleteDoc("tasks", taskId)

    // --- Notes ---

    fun observeNotes(): Flow<List<DenoNote>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notes"
        emitAll(
            userDoc(uid).collection("notes")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(DenoNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    suspend fun addNote(title: String, content: String, category: String = "General"): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes"
        return try {
            val uid = requireUserId()
            require(title.isNotBlank()) { "Note title is required" }
            val ref = userDoc(uid).collection("notes").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(200),
                    "content" to content.trim().take(12000),
                    "category" to category.trim().take(50).ifBlank { "General" },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateNote(noteId: String, title: String, content: String, category: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("notes").document(noteId)
            path = ref.path
            ref.update(
                mapOf(
                    "title" to title.trim().take(200).ifBlank { "Untitled" },
                    "content" to content.trim().take(12000),
                    "category" to category.trim().take(50).ifBlank { "General" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> = deleteDoc("notes", noteId)

    // --- Memories ---

    fun observeMemories(): Flow<List<DenoMemory>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/memories"
        emitAll(
            userDoc(uid).collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(DenoMemory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    suspend fun addMemory(
        key: String,
        value: String,
        category: String = "Preferences"
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories"
        return try {
            val uid = requireUserId()
            require(key.isNotBlank() && value.isNotBlank()) { "Memory key and value are required" }
            val ref = userDoc(uid).collection("memories").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "memoryKey" to key.trim().take(100),
                    "memoryValue" to value.trim().take(1000),
                    "category" to category.trim().take(50).ifBlank { "Preferences" },
                    "enabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemory(
        memoryId: String,
        key: String,
        value: String,
        category: String,
        enabled: Boolean
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$memoryId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("memories").document(memoryId)
            path = ref.path
            ref.update(
                mapOf(
                    "memoryKey" to key.trim().take(100).ifBlank { "Preference" },
                    "memoryValue" to value.trim().take(1000).ifBlank { "-" },
                    "category" to category.trim().take(50).ifBlank { "Preferences" },
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> = deleteDoc("memories", memoryId)

    // --- Paired Devices ---

    fun observeDevices(): Flow<List<PairedDevice>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/devices"
        emitAll(
            userDoc(uid).collection("devices")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap -> snap.toObjects(PairedDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveDevice(
        name: String,
        deviceType: DeviceType,
        hostAddress: String,
        port: Int,
        macAddress: String,
        useTls: Boolean,
        capabilities: List<String> = listOf("apps", "volume", "media", "power", "telemetry", "screenshot")
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/devices"
        return try {
            val uid = requireUserId()
            require(name.isNotBlank() && hostAddress.isNotBlank()) { "Device name and host are required" }
            val ref = userDoc(uid).collection("devices").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "name" to name.trim().take(80),
                    "deviceType" to deviceType.name,
                    "hostAddress" to hostAddress.trim().take(255),
                    "port" to port.coerceIn(1, 65535).toLong(),
                    "macAddress" to macAddress.trim().take(32),
                    "capabilities" to capabilities.take(30),
                    "useTls" to useTls,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDevice(deviceId: String): Result<Unit> = deleteDoc("devices", deviceId)

    // --- Activity Logs ---

    fun observeActivity(): Flow<List<ActivityLog>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/activity"
        emitAll(
            userDoc(uid).collection("activity")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap -> snap.toObjects(ActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardFirestore(uid, OperationType.LIST, path)
        )
    }

    suspend fun logActivity(
        action: String,
        targetDevice: String,
        status: ActivityStatus,
        detail: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/activity"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("activity").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "action" to action.trim().take(120).ifBlank { "Command" },
                    "targetDevice" to targetDevice.trim().take(80).ifBlank { "Android Phone" },
                    "status" to status.name,
                    "detail" to detail.trim().take(1000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteDoc(collection: String, docId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/$collection/$docId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection(collection).document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
