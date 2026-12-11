package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.NetworkMonitor
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.local.CachedReminderEntity
import com.example.data.local.CachedTaskEntity
import com.example.data.local.LifeOSCacheDao
import com.example.data.local.LifeOSDatabase
import com.example.data.local.PendingSyncActionEntity
import com.example.data.model.AiMessage
import com.example.data.model.CalendarEvent
import com.example.data.model.LifeOSConstants
import com.example.data.model.PersonalNote
import com.example.data.model.ReminderItem
import com.example.data.model.TaskItem
import com.example.data.model.UserProfile
import com.example.notifications.ReminderScheduler
import com.google.firebase.Firebase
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

class LifeOSRepository(
    private val db: FirebaseFirestore,
    private val cacheDao: LifeOSCacheDao,
    private val networkMonitor: NetworkMonitor,
    private val appContext: Context,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        cacheDao = LifeOSDatabase.getInstance(context.applicationContext).cacheDao(),
        networkMonitor = NetworkMonitor(context.applicationContext),
        appContext = context.applicationContext
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    // --- User Profile & Onboarding ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfileExists(
        userId: String,
        displayName: String,
        email: String,
        photoUrl: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user profile access denied." }
            val ref = userDoc(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { email.substringBefore("@").ifBlank { "LifeOS User" } }.take(80)
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email.take(160),
                    "photoUrl" to photoUrl.take(500),
                    "language" to "English",
                    "currency" to "INR",
                    "timeZone" to "Asia/Kolkata",
                    "themeMode" to "SYSTEM",
                    "interests" to emptyList<String>(),
                    "enabledModules" to LifeOSConstants.DASHBOARD_MODULES,
                    "onboardingCompleted" to false,
                    "aiHistoryEnabled" to true,
                    "biometricVaultLock" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        displayName: String? = null,
        language: String? = null,
        currency: String? = null,
        timeZone: String? = null,
        themeMode: String? = null,
        interests: List<String>? = null,
        enabledModules: List<String>? = null,
        onboardingCompleted: Boolean? = null,
        aiHistoryEnabled: Boolean? = null,
        biometricVaultLock: Boolean? = null
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            displayName?.trim()?.takeIf { it.isNotBlank() }?.let { updates["displayName"] = it.take(80) }
            language?.takeIf { it.isNotBlank() }?.let { updates["language"] = it.take(40) }
            currency?.takeIf { it.length in 3..6 }?.let { updates["currency"] = it.uppercase() }
            timeZone?.takeIf { it.isNotBlank() }?.let { updates["timeZone"] = it.take(64) }
            themeMode?.takeIf { it in listOf("SYSTEM", "LIGHT", "DARK") }?.let { updates["themeMode"] = it }
            interests?.let { updates["interests"] = it.take(20) }
            enabledModules?.let { updates["enabledModules"] = it.take(12) }
            onboardingCompleted?.let { updates["onboardingCompleted"] = it }
            aiHistoryEnabled?.let { updates["aiHistoryEnabled"] = it }
            biometricVaultLock?.let { updates["biometricVaultLock"] = it }

            userDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUserAccountAndData(): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val subcollections = listOf(
                "tasks", "reminders", "events", "transactions", "budgets",
                "bills", "goals", "habits", "vault_docs", "notes", "ai_messages"
            )
            for (sub in subcollections) {
                val docs = userDoc(uid).collection(sub).get().await().documents
                docs.chunked(200).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            userDoc(uid).delete().await()
            clearLocalCache(uid)
            auth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearLocalCache(userId: String) {
        cacheDao.clearUserTasks(userId)
        cacheDao.clearUserTransactions(userId)
        cacheDao.clearUserHabits(userId)
        cacheDao.clearUserReminders(userId)
        cacheDao.clearUserSyncActions(userId)
    }

    fun observePendingSyncCount(userId: String): Flow<Int> = cacheDao.observePendingSyncCount(userId)

    // --- Smart Planner Tasks (Firestore + Room Offline Cache) ---

    fun observeTasks(userId: String): Flow<List<TaskItem>> = flow {
        val path = "users/$userId/tasks"
        emitAll(
            userDoc(userId).collection("tasks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TaskItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<TaskItem> { it.completed }.thenBy { it.dueDateMillis })
                }
                .onEach { tasks ->
                    cacheDao.upsertTasks(tasks.map { it.toCacheEntity() })
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeCachedTasks(userId: String): Flow<List<TaskItem>> =
        cacheDao.observeTasks(userId).map { list -> list.map { it.toDomain() } }

    suspend fun saveTask(task: TaskItem): Result<String> {
        var path = "users/unauthenticated/tasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = task.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Task title is required." }
            val isNew = task.id.isBlank()
            val col = userDoc(uid).collection("tasks")
            val docRef = if (isNew) col.document() else col.document(task.id)
            path = docRef.path
            val entityId = docRef.id

            val cacheEntity = task.copy(id = entityId, userId = uid, title = cleanTitle).toCacheEntity(
                pendingSync = !networkMonitor.isCurrentlyOnline()
            )
            cacheDao.upsertTask(cacheEntity)

            if (!networkMonitor.isCurrentlyOnline()) {
                val json = JSONObject().apply {
                    put("isNew", isNew)
                    put("title", cleanTitle)
                    put("notes", task.notes.trim().take(2000))
                    put("category", task.category.ifBlank { "Personal" }.take(40))
                    put("priority", task.priority.takeIf { it in LifeOSConstants.PRIORITIES } ?: "MEDIUM")
                    put("dueDateMillis", task.dueDateMillis.coerceAtLeast(0L))
                    put("startTimeLabel", task.startTimeLabel.take(32))
                    put("recurrence", task.recurrence.takeIf { it in LifeOSConstants.RECURRENCES } ?: "NONE")
                    put("completed", task.completed)
                    put("completedAtMillis", task.completedAtMillis.coerceAtLeast(0L))
                }
                cacheDao.enqueueSyncAction(
                    PendingSyncActionEntity(
                        userId = uid,
                        entityType = "TASK",
                        entityId = entityId,
                        operation = "UPSERT",
                        payloadJson = json.toString()
                    )
                )
                return Result.success(entityId)
            }

            if (isNew) {
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "notes" to task.notes.trim().take(2000),
                    "category" to task.category.ifBlank { "Personal" }.take(40),
                    "priority" to (task.priority.takeIf { it in LifeOSConstants.PRIORITIES } ?: "MEDIUM"),
                    "dueDateMillis" to task.dueDateMillis.coerceAtLeast(0L),
                    "startTimeLabel" to task.startTimeLabel.take(32),
                    "recurrence" to (task.recurrence.takeIf { it in LifeOSConstants.RECURRENCES } ?: "NONE"),
                    "completed" to task.completed,
                    "completedAtMillis" to task.completedAtMillis.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val payload = mapOf<String, Any>(
                    "title" to cleanTitle,
                    "notes" to task.notes.trim().take(2000),
                    "category" to task.category.ifBlank { "Personal" }.take(40),
                    "priority" to (task.priority.takeIf { it in LifeOSConstants.PRIORITIES } ?: "MEDIUM"),
                    "dueDateMillis" to task.dueDateMillis.coerceAtLeast(0L),
                    "startTimeLabel" to task.startTimeLabel.take(32),
                    "recurrence" to (task.recurrence.takeIf { it in LifeOSConstants.RECURRENCES } ?: "NONE"),
                    "completed" to task.completed,
                    "completedAtMillis" to task.completedAtMillis.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(entityId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (task.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(task: TaskItem): Result<Unit> {
        val nextDone = !task.completed
        val completedAt = if (nextDone) System.currentTimeMillis() else 0L
        return saveTask(task.copy(completed = nextDone, completedAtMillis = completedAt)).map { Unit }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var path = "users/unauthenticated/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID required" }
            path = "users/$uid/tasks/$taskId"
            cacheDao.deleteTask(uid, taskId)
            if (!networkMonitor.isCurrentlyOnline()) {
                cacheDao.enqueueSyncAction(
                    PendingSyncActionEntity(
                        userId = uid,
                        entityType = "TASK",
                        entityId = taskId,
                        operation = "DELETE",
                        payloadJson = "{}"
                    )
                )
                return Result.success(Unit)
            }
            userDoc(uid).collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Smart Reminders ---

    fun observeReminders(userId: String): Flow<List<ReminderItem>> = flow {
        val path = "users/$userId/reminders"
        emitAll(
            userDoc(userId).collection("reminders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ReminderItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<ReminderItem> { it.completed }.thenBy { it.triggerAtMillis })
                }
                .onEach { reminders ->
                    cacheDao.upsertReminders(reminders.map { it.toCacheEntity() })
                    reminders.forEach { r ->
                        if (r.completed) ReminderScheduler.cancelReminder(appContext, r.id)
                        else ReminderScheduler.scheduleReminder(appContext, r)
                    }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveReminder(reminder: ReminderItem): Result<String> {
        var path = "users/unauthenticated/reminders"
        return try {
            val uid = requireUserId()
            val cleanTitle = reminder.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Reminder title is required." }
            val isNew = reminder.id.isBlank()
            val col = userDoc(uid).collection("reminders")
            val docRef = if (isNew) col.document() else col.document(reminder.id)
            path = docRef.path

            val finalReminder = reminder.copy(id = docRef.id, userId = uid, title = cleanTitle)
            cacheDao.upsertReminder(finalReminder.toCacheEntity())
            if (finalReminder.completed) {
                ReminderScheduler.cancelReminder(appContext, finalReminder.id)
            } else {
                ReminderScheduler.scheduleReminder(appContext, finalReminder)
            }

            if (isNew) {
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "notes" to reminder.notes.trim().take(1000),
                    "category" to reminder.category.ifBlank { "Personal" }.take(40),
                    "priority" to (reminder.priority.takeIf { it in LifeOSConstants.PRIORITIES } ?: "MEDIUM"),
                    "triggerAtMillis" to reminder.triggerAtMillis.coerceAtLeast(0L),
                    "recurrence" to (reminder.recurrence.takeIf { it in LifeOSConstants.RECURRENCES } ?: "NONE"),
                    "completed" to reminder.completed,
                    "snoozedUntilMillis" to reminder.snoozedUntilMillis.coerceAtLeast(0L),
                    "notifiedAtMillis" to reminder.notifiedAtMillis.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val payload = mapOf<String, Any>(
                    "title" to cleanTitle,
                    "notes" to reminder.notes.trim().take(1000),
                    "category" to reminder.category.ifBlank { "Personal" }.take(40),
                    "priority" to (reminder.priority.takeIf { it in LifeOSConstants.PRIORITIES } ?: "MEDIUM"),
                    "triggerAtMillis" to reminder.triggerAtMillis.coerceAtLeast(0L),
                    "recurrence" to (reminder.recurrence.takeIf { it in LifeOSConstants.RECURRENCES } ?: "NONE"),
                    "completed" to reminder.completed,
                    "snoozedUntilMillis" to reminder.snoozedUntilMillis.coerceAtLeast(0L),
                    "notifiedAtMillis" to reminder.notifiedAtMillis.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (reminder.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun snoozeReminder(reminder: ReminderItem, minutes: Int = 15): Result<Unit> {
        val nextMillis = System.currentTimeMillis() + minutes * 60_000L
        return saveReminder(reminder.copy(triggerAtMillis = nextMillis, snoozedUntilMillis = nextMillis)).map { Unit }
    }

    suspend fun deleteReminder(reminderId: String): Result<Unit> {
        var path = "users/unauthenticated/reminders/$reminderId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/reminders/$reminderId"
            ReminderScheduler.cancelReminder(appContext, reminderId)
            cacheDao.deleteReminder(uid, reminderId)
            userDoc(uid).collection("reminders").document(reminderId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Calendar Events ---

    fun observeEvents(userId: String): Flow<List<CalendarEvent>> = flow {
        val path = "users/$userId/events"
        emitAll(
            userDoc(userId).collection("events")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CalendarEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.startAtMillis }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveEvent(event: CalendarEvent): Result<String> {
        var path = "users/unauthenticated/events"
        return try {
            val uid = requireUserId()
            val cleanTitle = event.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Event title is required." }
            val start = event.startAtMillis.coerceAtLeast(0L)
            val end = event.endAtMillis.coerceAtLeast(start)
            val isNew = event.id.isBlank()
            val col = userDoc(uid).collection("events")
            val docRef = if (isNew) col.document() else col.document(event.id)
            path = docRef.path
            if (isNew) {
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "notes" to event.notes.trim().take(1500),
                    "location" to event.location.trim().take(200),
                    "startAtMillis" to start,
                    "endAtMillis" to end,
                    "category" to event.category.ifBlank { "Personal" }.take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "notes" to event.notes.trim().take(1500),
                        "location" to event.location.trim().take(200),
                        "startAtMillis" to start,
                        "endAtMillis" to end,
                        "category" to event.category.ifBlank { "Personal" }.take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (event.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEvent(eventId: String): Result<Unit> {
        var path = "users/unauthenticated/events/$eventId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/events/$eventId"
            userDoc(uid).collection("events").document(eventId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Personal Notes ---

    fun observeNotes(userId: String): Flow<List<PersonalNote>> = flow {
        val path = "users/$userId/notes"
        emitAll(
            userDoc(userId).collection("notes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PersonalNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<PersonalNote> { it.pinned }.thenByDescending { it.updatedAt?.seconds ?: 0L })
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveNote(note: PersonalNote): Result<String> {
        var path = "users/unauthenticated/notes"
        return try {
            val uid = requireUserId()
            val cleanTitle = note.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Note title required" }
            val isNew = note.id.isBlank()
            val col = userDoc(uid).collection("notes")
            val docRef = if (isNew) col.document() else col.document(note.id)
            path = docRef.path
            if (isNew) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "content" to note.content.trim().take(5000),
                        "category" to note.category.ifBlank { "Personal" }.take(40),
                        "pinned" to note.pinned,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "content" to note.content.trim().take(5000),
                        "category" to note.category.ifBlank { "Personal" }.take(40),
                        "pinned" to note.pinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        var path = "users/unauthenticated/notes/$noteId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notes/$noteId"
            userDoc(uid).collection("notes").document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AI Message History ---

    fun observeAiMessages(userId: String): Flow<List<AiMessage>> = flow {
        val path = "users/$userId/ai_messages"
        emitAll(
            userDoc(userId).collection("ai_messages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AiMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveAiMessage(
        role: String,
        content: String,
        actionType: String = "",
        actionExecuted: Boolean = false
    ): Result<String> {
        var path = "users/unauthenticated/ai_messages"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("ai_messages").document()
            path = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "role" to (role.takeIf { it in listOf("user", "model") } ?: "user"),
                "content" to content.take(12000).ifBlank { "..." },
                "actionType" to actionType.take(40),
                "actionExecuted" to actionExecuted,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAiHistory(): Result<Unit> {
        var path = "users/unauthenticated/ai_messages"
        return try {
            val uid = requireUserId()
            path = "users/$uid/ai_messages"
            val docs = userDoc(uid).collection("ai_messages").get().await().documents
            docs.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Offline Sync Queue Flush ---

    suspend fun flushPendingSyncQueue(userId: String): Int {
        if (!networkMonitor.isCurrentlyOnline()) return 0
        if (auth.currentUser?.uid != userId) return 0
        val actions = cacheDao.getPendingSyncActions(userId)
        var syncedCount = 0
        for (action in actions) {
            try {
                when (action.entityType) {
                    "TASK" -> {
                        val ref = userDoc(userId).collection("tasks").document(action.entityId)
                        if (action.operation == "DELETE") {
                            ref.delete().await()
                        } else {
                            val json = JSONObject(action.payloadJson)
                            val payload = mapOf<String, Any>(
                                "userId" to userId,
                                "title" to json.optString("title", "Task"),
                                "notes" to json.optString("notes", ""),
                                "category" to json.optString("category", "Personal"),
                                "priority" to json.optString("priority", "MEDIUM"),
                                "dueDateMillis" to json.optLong("dueDateMillis", System.currentTimeMillis()),
                                "startTimeLabel" to json.optString("startTimeLabel", ""),
                                "recurrence" to json.optString("recurrence", "NONE"),
                                "completed" to json.optBoolean("completed", false),
                                "completedAtMillis" to json.optLong("completedAtMillis", 0L),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            val exists = ref.get().await().exists()
                            if (exists) {
                                ref.update(payload.filterKeys { it != "userId" && it != "createdAt" }).await()
                            } else {
                                ref.set(payload).await()
                            }
                        }
                        cacheDao.removeSyncAction(action.queueId)
                        syncedCount++
                    }
                    "HABIT" -> {
                        val ref = userDoc(userId).collection("habits").document(action.entityId)
                        val json = JSONObject(action.payloadJson)
                        val datesCsv = json.optString("completedDatesCsv", "")
                        val dates = datesCsv.split(",").filter { it.isNotBlank() }.takeLast(400)
                        ref.update(
                            mapOf(
                                "completedDates" to dates,
                                "currentStreak" to json.optInt("currentStreak", 0),
                                "bestStreak" to json.optInt("bestStreak", 0),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        cacheDao.removeSyncAction(action.queueId)
                        syncedCount++
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, "sync/${action.entityType}/${action.entityId}")
            }
        }
        return syncedCount
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}

private fun TaskItem.toCacheEntity(pendingSync: Boolean = false) = CachedTaskEntity(
    id = id,
    userId = userId,
    title = title,
    notes = notes,
    category = category,
    priority = priority,
    dueDateMillis = dueDateMillis,
    startTimeLabel = startTimeLabel,
    recurrence = recurrence,
    completed = completed,
    completedAtMillis = completedAtMillis,
    pendingSync = pendingSync
)

private fun CachedTaskEntity.toDomain() = TaskItem(
    id = id,
    userId = userId,
    title = title,
    notes = notes,
    category = category,
    priority = priority,
    dueDateMillis = dueDateMillis,
    startTimeLabel = startTimeLabel,
    recurrence = recurrence,
    completed = completed,
    completedAtMillis = completedAtMillis
)

private fun ReminderItem.toCacheEntity() = CachedReminderEntity(
    id = id,
    userId = userId,
    title = title,
    notes = notes,
    category = category,
    priority = priority,
    triggerAtMillis = triggerAtMillis,
    recurrence = recurrence,
    completed = completed,
    snoozedUntilMillis = snoozedUntilMillis
)
