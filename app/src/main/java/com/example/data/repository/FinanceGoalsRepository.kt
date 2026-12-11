package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.R
import com.example.core.LifeOSFormatters
import com.example.core.NetworkMonitor
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.local.CachedHabitEntity
import com.example.data.local.CachedTransactionEntity
import com.example.data.local.LifeOSCacheDao
import com.example.data.local.LifeOSDatabase
import com.example.data.local.PendingSyncActionEntity
import com.example.data.model.BillItem
import com.example.data.model.BudgetItem
import com.example.data.model.GoalItem
import com.example.data.model.HabitItem
import com.example.data.model.TransactionItem
import com.example.data.model.VaultDocument
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class FinanceGoalsRepository(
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

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    // --- Transactions ---

    fun observeTransactions(userId: String): Flow<List<TransactionItem>> = flow {
        val path = "users/$userId/transactions"
        emitAll(
            userDoc(userId).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TransactionItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateMillis }
                }
                .onEach { list ->
                    cacheDao.upsertTransactions(list.map { it.toCacheEntity() })
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeCachedTransactions(userId: String): Flow<List<TransactionItem>> =
        cacheDao.observeTransactions(userId).map { list -> list.map { it.toDomain() } }

    suspend fun saveTransaction(tx: TransactionItem): Result<String> {
        var path = "users/unauthenticated/transactions"
        return try {
            val uid = requireUserId()
            val cleanTitle = tx.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Transaction title is required." }
            require(tx.amount > 0.0 && tx.amount <= 1_000_000_000.0) { "Enter a valid positive amount." }
            val safeType = if (tx.type.uppercase() == "INCOME") "INCOME" else "EXPENSE"
            val isNew = tx.id.isBlank()
            val col = userDoc(uid).collection("transactions")
            val docRef = if (isNew) col.document() else col.document(tx.id)
            path = docRef.path

            val saved = tx.copy(id = docRef.id, userId = uid, title = cleanTitle, type = safeType)
            cacheDao.upsertTransaction(saved.toCacheEntity())

            if (isNew) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "amount" to tx.amount,
                        "type" to safeType,
                        "category" to tx.category.ifBlank { "Other" }.take(40),
                        "notes" to tx.notes.trim().take(1000),
                        "dateMillis" to tx.dateMillis.coerceAtLeast(0L),
                        "recurring" to tx.recurring,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "amount" to tx.amount,
                        "type" to safeType,
                        "category" to tx.category.ifBlank { "Other" }.take(40),
                        "notes" to tx.notes.trim().take(1000),
                        "dateMillis" to tx.dateMillis.coerceAtLeast(0L),
                        "recurring" to tx.recurring,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (tx.id.isBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(txId: String): Result<Unit> {
        var path = "users/unauthenticated/transactions/$txId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/transactions/$txId"
            cacheDao.deleteTransaction(uid, txId)
            userDoc(uid).collection("transactions").document(txId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun exportTransactionsCsv(transactions: List<TransactionItem>, currency: String): Result<File> =
        withContext(Dispatchers.IO) {
            try {
                val exportDir = File(appContext.cacheDir, "exports").apply { mkdirs() }
                val fileName = "lifeos_transactions_${SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())}.csv"
                val file = File(exportDir, fileName)
                val sb = StringBuilder()
                sb.appendLine("Date,Type,Category,Title,Amount ($currency),Notes")
                transactions.forEach { tx ->
                    val safeTitle = tx.title.replace("\"", "\"\"")
                    val safeNotes = tx.notes.replace("\"", "\"\"")
                    sb.appendLine(
                        "\"${LifeOSFormatters.formatDate(tx.dateMillis)}\",\"${tx.type}\",\"${tx.category}\",\"$safeTitle\",${tx.amount},\"$safeNotes\""
                    )
                }
                file.writeText(sb.toString())
                Result.success(file)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // --- Budgets ---

    fun observeBudgets(userId: String): Flow<List<BudgetItem>> = flow {
        val path = "users/$userId/budgets"
        emitAll(
            userDoc(userId).collection("budgets")
                .snapshots()
                .map { it.toObjects(BudgetItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveBudget(budget: BudgetItem): Result<String> {
        var path = "users/unauthenticated/budgets"
        return try {
            val uid = requireUserId()
            require(budget.limitAmount > 0.0 && budget.limitAmount <= 1_000_000_000.0) { "Enter a valid budget limit." }
            val monthKey = budget.monthKey.takeIf { it.length == 7 } ?: LifeOSFormatters.currentMonthKey()
            val isNew = budget.id.isBlank()
            val col = userDoc(uid).collection("budgets")
            val docRef = if (isNew) col.document() else col.document(budget.id)
            path = docRef.path
            if (isNew) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "category" to budget.category.ifBlank { "Food" }.take(40),
                        "monthKey" to monthKey,
                        "limitAmount" to budget.limitAmount,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "category" to budget.category.ifBlank { "Food" }.take(40),
                        "monthKey" to monthKey,
                        "limitAmount" to budget.limitAmount,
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

    suspend fun deleteBudget(budgetId: String): Result<Unit> {
        var path = "users/unauthenticated/budgets/$budgetId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/budgets/$budgetId"
            userDoc(uid).collection("budgets").document(budgetId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Bills & Subscriptions ---

    fun observeBills(userId: String): Flow<List<BillItem>> = flow {
        val path = "users/$userId/bills"
        emitAll(
            userDoc(userId).collection("bills")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BillItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.dueDayOfMonth }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveBill(bill: BillItem): Result<String> {
        var path = "users/unauthenticated/bills"
        return try {
            val uid = requireUserId()
            val cleanTitle = bill.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Bill title is required." }
            require(bill.amount > 0.0 && bill.amount <= 1_000_000_000.0) { "Enter a valid bill amount." }
            val dueDay = bill.dueDayOfMonth.coerceIn(1, 31)
            val cycle = bill.billingCycle.takeIf { it in listOf("MONTHLY", "QUARTERLY", "YEARLY") } ?: "MONTHLY"
            val isNew = bill.id.isBlank()
            val col = userDoc(uid).collection("bills")
            val docRef = if (isNew) col.document() else col.document(bill.id)
            path = docRef.path
            if (isNew) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "amount" to bill.amount,
                        "category" to bill.category.ifBlank { "Bills" }.take(40),
                        "dueDayOfMonth" to dueDay,
                        "billingCycle" to cycle,
                        "subscription" to bill.subscription,
                        "paidThisMonth" to bill.paidThisMonth,
                        "notes" to bill.notes.trim().take(1000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "amount" to bill.amount,
                        "category" to bill.category.ifBlank { "Bills" }.take(40),
                        "dueDayOfMonth" to dueDay,
                        "billingCycle" to cycle,
                        "subscription" to bill.subscription,
                        "paidThisMonth" to bill.paidThisMonth,
                        "notes" to bill.notes.trim().take(1000),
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

    suspend fun deleteBill(billId: String): Result<Unit> {
        var path = "users/unauthenticated/bills/$billId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/bills/$billId"
            userDoc(uid).collection("bills").document(billId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Goals ---

    fun observeGoals(userId: String): Flow<List<GoalItem>> = flow {
        val path = "users/$userId/goals"
        emitAll(
            userDoc(userId).collection("goals")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GoalItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<GoalItem> { it.completed }.thenBy { it.targetDateMillis })
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveGoal(goal: GoalItem): Result<String> {
        var path = "users/unauthenticated/goals"
        return try {
            val uid = requireUserId()
            val cleanTitle = goal.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Goal title is required." }
            require(goal.targetValue > 0.0 && goal.targetValue <= 1_000_000_000.0) { "Target value must be positive." }
            val currentVal = goal.currentValue.coerceIn(0.0, 1_000_000_000.0)
            val isDone = goal.completed || currentVal >= goal.targetValue
            val isNew = goal.id.isBlank()
            val col = userDoc(uid).collection("goals")
            val docRef = if (isNew) col.document() else col.document(goal.id)
            path = docRef.path
            if (isNew) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "category" to goal.category.ifBlank { "Finance" }.take(40),
                        "targetValue" to goal.targetValue,
                        "currentValue" to currentVal,
                        "unit" to goal.unit.ifBlank { "INR" }.take(32),
                        "targetDateMillis" to goal.targetDateMillis.coerceAtLeast(0L),
                        "notes" to goal.notes.trim().take(1000),
                        "completed" to isDone,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "category" to goal.category.ifBlank { "Finance" }.take(40),
                        "targetValue" to goal.targetValue,
                        "currentValue" to currentVal,
                        "unit" to goal.unit.ifBlank { "INR" }.take(32),
                        "targetDateMillis" to goal.targetDateMillis.coerceAtLeast(0L),
                        "notes" to goal.notes.trim().take(1000),
                        "completed" to isDone,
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

    suspend fun deleteGoal(goalId: String): Result<Unit> {
        var path = "users/unauthenticated/goals/$goalId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/goals/$goalId"
            userDoc(uid).collection("goals").document(goalId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Habits ---

    fun observeHabits(userId: String): Flow<List<HabitItem>> = flow {
        val path = "users/$userId/habits"
        emitAll(
            userDoc(userId).collection("habits")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(HabitItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.title }
                }
                .onEach { list ->
                    cacheDao.upsertHabits(list.map { it.toCacheEntity() })
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeCachedHabits(userId: String): Flow<List<HabitItem>> =
        cacheDao.observeHabits(userId).map { list -> list.map { it.toDomain() } }

    suspend fun saveHabit(habit: HabitItem): Result<String> {
        var path = "users/unauthenticated/habits"
        return try {
            val uid = requireUserId()
            val cleanTitle = habit.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Habit title is required." }
            val freq = if (habit.frequency == "WEEKLY") "WEEKLY" else "DAILY"
            val targetPerWeek = habit.targetPerWeek.coerceIn(1, 7)
            val isNew = habit.id.isBlank()
            val col = userDoc(uid).collection("habits")
            val docRef = if (isNew) col.document() else col.document(habit.id)
            path = docRef.path
            val dates = habit.completedDates.distinct().sorted().takeLast(400)
            val streak = calculateDailyStreak(dates)
            val best = maxOf(habit.bestStreak, streak)

            cacheDao.upsertHabit(
                habit.copy(
                    id = docRef.id,
                    userId = uid,
                    title = cleanTitle,
                    frequency = freq,
                    targetPerWeek = targetPerWeek,
                    completedDates = dates,
                    currentStreak = streak,
                    bestStreak = best
                ).toCacheEntity()
            )

            if (isNew) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "frequency" to freq,
                        "targetPerWeek" to targetPerWeek,
                        "currentStreak" to streak,
                        "bestStreak" to best,
                        "completedDates" to dates,
                        "category" to habit.category.ifBlank { "Health" }.take(40),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "frequency" to freq,
                        "targetPerWeek" to targetPerWeek,
                        "currentStreak" to streak,
                        "bestStreak" to best,
                        "completedDates" to dates,
                        "category" to habit.category.ifBlank { "Health" }.take(40),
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

    suspend fun toggleHabitForDate(habit: HabitItem, dateKey: String = LifeOSFormatters.todayDateKey()): Result<Unit> {
        var path = "users/unauthenticated/habits/${habit.id}"
        return try {
            val uid = requireUserId()
            path = "users/$uid/habits/${habit.id}"
            val updatedDates = if (dateKey in habit.completedDates) {
                habit.completedDates.filterNot { it == dateKey }
            } else {
                (habit.completedDates + dateKey).distinct().sorted().takeLast(400)
            }
            val streak = calculateDailyStreak(updatedDates)
            val best = maxOf(habit.bestStreak, streak)
            val updatedHabit = habit.copy(
                completedDates = updatedDates,
                currentStreak = streak,
                bestStreak = best
            )
            cacheDao.upsertHabit(updatedHabit.toCacheEntity(pendingSync = !networkMonitor.isCurrentlyOnline()))

            if (!networkMonitor.isCurrentlyOnline()) {
                val json = JSONObject().apply {
                    put("completedDatesCsv", updatedDates.joinToString(","))
                    put("currentStreak", streak)
                    put("bestStreak", best)
                }
                cacheDao.enqueueSyncAction(
                    PendingSyncActionEntity(
                        userId = uid,
                        entityType = "HABIT",
                        entityId = habit.id,
                        operation = "UPSERT",
                        payloadJson = json.toString()
                    )
                )
                return Result.success(Unit)
            }

            userDoc(uid).collection("habits").document(habit.id).update(
                mapOf(
                    "completedDates" to updatedDates,
                    "currentStreak" to streak,
                    "bestStreak" to best,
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

    suspend fun deleteHabit(habitId: String): Result<Unit> {
        var path = "users/unauthenticated/habits/$habitId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/habits/$habitId"
            cacheDao.deleteHabit(uid, habitId)
            userDoc(uid).collection("habits").document(habitId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Life Vault Documents ---

    fun observeVaultDocs(userId: String): Flow<List<VaultDocument>> = flow {
        val path = "users/$userId/vault_docs"
        emitAll(
            userDoc(userId).collection("vault_docs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VaultDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun copyDocumentToPrivateVault(sourceUri: Uri): Result<Triple<String, String, Pair<Long, String>>> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = appContext.contentResolver
                var fileName = "document_${System.currentTimeMillis()}"
                var fileSize = 0L
                resolver.query(sourceUri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                        if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                    }
                }
                val mimeType = resolver.getType(sourceUri) ?: "application/octet-stream"
                val vaultDir = File(appContext.filesDir, "vault").apply { mkdirs() }
                val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(120)
                val destFile = File(vaultDir, "${System.currentTimeMillis()}_$safeName")
                resolver.openInputStream(sourceUri)?.use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: error("Unable to read selected document.")
                val actualSize = destFile.length().coerceAtLeast(fileSize)
                Result.success(Triple(fileName.take(255), mimeType.take(128), Pair(actualSize, destFile.absolutePath)))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun saveVaultDoc(doc: VaultDocument): Result<String> {
        var path = "users/unauthenticated/vault_docs"
        return try {
            val uid = requireUserId()
            val cleanTitle = doc.title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Document title is required." }
            val isNew = doc.id.isBlank()
            val col = userDoc(uid).collection("vault_docs")
            val docRef = if (isNew) col.document() else col.document(doc.id)
            path = docRef.path
            val cleanTags = doc.tags.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(15)
            val safeFileName = doc.fileName.ifBlank { "${cleanTitle}.pdf" }.take(255)
            val safeMime = doc.mimeType.ifBlank { "application/octet-stream" }.take(128)
            val safeSize = doc.fileSizeBytes.coerceIn(0L, 104_857_600L)

            if (isNew) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to cleanTitle,
                        "category" to doc.category.ifBlank { "Identity" }.take(40),
                        "description" to doc.description.trim().take(1500),
                        "tags" to cleanTags,
                        "expiryDateMillis" to doc.expiryDateMillis.coerceAtLeast(0L),
                        "fileName" to safeFileName,
                        "mimeType" to safeMime,
                        "fileSizeBytes" to safeSize,
                        "localUri" to doc.localUri.take(1000),
                        "storagePath" to doc.storagePath.take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "category" to doc.category.ifBlank { "Identity" }.take(40),
                        "description" to doc.description.trim().take(1500),
                        "tags" to cleanTags,
                        "expiryDateMillis" to doc.expiryDateMillis.coerceAtLeast(0L),
                        "fileName" to safeFileName,
                        "mimeType" to safeMime,
                        "fileSizeBytes" to safeSize,
                        "localUri" to doc.localUri.take(1000),
                        "storagePath" to doc.storagePath.take(500),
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

    suspend fun deleteVaultDoc(doc: VaultDocument): Result<Unit> {
        var path = "users/unauthenticated/vault_docs/${doc.id}"
        return try {
            val uid = requireUserId()
            path = "users/$uid/vault_docs/${doc.id}"
            if (doc.localUri.startsWith(appContext.filesDir.absolutePath)) {
                runCatching { File(doc.localUri).delete() }
            }
            userDoc(uid).collection("vault_docs").document(doc.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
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

    companion object {
        fun calculateDailyStreak(completedDates: List<String>): Int {
            if (completedDates.isEmpty()) return 0
            val dateSet = completedDates.toSet()
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val cal = Calendar.getInstance()
            val todayKey = sdf.format(cal.time)
            if (todayKey !in dateSet) {
                cal.add(Calendar.DAY_OF_YEAR, -1)
                val yesterdayKey = sdf.format(cal.time)
                if (yesterdayKey !in dateSet) return 0
            }
            var streak = 0
            while (sdf.format(cal.time) in dateSet) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            }
            return streak
        }
    }
}

private fun TransactionItem.toCacheEntity(pendingSync: Boolean = false) = CachedTransactionEntity(
    id = id,
    userId = userId,
    title = title,
    amount = amount,
    type = type,
    category = category,
    notes = notes,
    dateMillis = dateMillis,
    recurring = recurring,
    pendingSync = pendingSync
)

private fun CachedTransactionEntity.toDomain() = TransactionItem(
    id = id,
    userId = userId,
    title = title,
    amount = amount,
    type = type,
    category = category,
    notes = notes,
    dateMillis = dateMillis,
    recurring = recurring
)

private fun HabitItem.toCacheEntity(pendingSync: Boolean = false) = CachedHabitEntity(
    id = id,
    userId = userId,
    title = title,
    frequency = frequency,
    targetPerWeek = targetPerWeek,
    currentStreak = currentStreak,
    bestStreak = bestStreak,
    completedDatesCsv = completedDates.joinToString(","),
    category = category,
    pendingSync = pendingSync
)

private fun CachedHabitEntity.toDomain() = HabitItem(
    id = id,
    userId = userId,
    title = title,
    frequency = frequency,
    targetPerWeek = targetPerWeek,
    currentStreak = currentStreak,
    bestStreak = bestStreak,
    completedDates = completedDatesCsv.split(",").filter { it.isNotBlank() },
    category = category
)
