package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.NetworkMonitor
import com.example.data.ai.AuthorizedUserContext
import com.example.data.ai.LifeOSAiService
import com.example.data.local.PreferencesManager
import com.example.data.model.BillItem
import com.example.data.model.BudgetItem
import com.example.data.model.CalendarEvent
import com.example.data.model.GoalItem
import com.example.data.model.HabitItem
import com.example.data.model.PersonalNote
import com.example.data.model.ReminderItem
import com.example.data.model.TaskItem
import com.example.data.model.TransactionItem
import com.example.data.model.UserProfile
import com.example.data.model.VaultDocument
import com.example.data.repository.FinanceGoalsRepository
import com.example.data.repository.LifeOSRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "LifeOSVM"

class LifeOSViewModel(
    val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String,
    private val userPhotoUrl: String,
    private val repo: LifeOSRepository,
    private val financeRepo: FinanceGoalsRepository,
    private val prefsManager: PreferencesManager,
    private val networkMonitor: NetworkMonitor,
    private val aiService: LifeOSAiService = LifeOSAiService()
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _briefingText = MutableStateFlow<String?>(null)
    val briefingText: StateFlow<String?> = _briefingText.asStateFlow()

    private val _briefingLoading = MutableStateFlow(false)
    val briefingLoading: StateFlow<Boolean> = _briefingLoading.asStateFlow()

    private val _briefingError = MutableStateFlow<String?>(null)
    val briefingError: StateFlow<String?> = _briefingError.asStateFlow()

    private val _profileLoaded = MutableStateFlow(false)
    val profileLoaded: StateFlow<Boolean> = _profileLoaded.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnlineFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), networkMonitor.isCurrentlyOnline())

    val pendingSyncCount: StateFlow<Int> = repo.observePendingSyncCount(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val profile: StateFlow<UserProfile?> = repo.observeUserProfile(currentUserId)
        .safeFirestoreFlow(fallback = null, label = "profile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val remoteTasks = repo.observeTasks(currentUserId)
        .safeFirestoreFlow(fallback = emptyList(), label = "tasks")
    private val cachedTasks = repo.observeCachedTasks(currentUserId)

    val tasks: StateFlow<List<TaskItem>> = combine(isOnline, remoteTasks, cachedTasks) { online, remote, cached ->
        if (online && remote.isNotEmpty()) remote else if (!online) cached else remote
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val reminders: StateFlow<List<ReminderItem>> = repo.observeReminders(currentUserId)
        .safeFirestoreFlow(fallback = emptyList(), label = "reminders")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val events: StateFlow<List<CalendarEvent>> = repo.observeEvents(currentUserId)
        .safeFirestoreFlow(fallback = emptyList(), label = "events")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val remoteTransactions = financeRepo.observeTransactions(currentUserId)
        .safeFirestoreFlow(fallback = emptyList(), label = "transactions")
    private val cachedTransactions = financeRepo.observeCachedTransactions(currentUserId)

    val transactions: StateFlow<List<TransactionItem>> =
        combine(isOnline, remoteTransactions, cachedTransactions) { online, remote, cached ->
            if (online && remote.isNotEmpty()) remote else if (!online) cached else remote
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val budgets: StateFlow<List<BudgetItem>> = financeRepo.observeBudgets(currentUserId)
        .safeFirestoreFlow(fallback = emptyList(), label = "budgets")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val bills: StateFlow<List<BillItem>> = financeRepo.observeBills(currentUserId)
        .safeFirestoreFlow(fallback = emptyList(), label = "bills")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val goals: StateFlow<List<GoalItem>> = financeRepo.observeGoals(currentUserId)
        .safeFirestoreFlow(fallback = emptyList(), label = "goals")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val remoteHabits = financeRepo.observeHabits(currentUserId)
        .safeFirestoreFlow(fallback = emptyList(), label = "habits")
    private val cachedHabits = financeRepo.observeCachedHabits(currentUserId)

    val habits: StateFlow<List<HabitItem>> =
        combine(isOnline, remoteHabits, cachedHabits) { online, remote, cached ->
            if (online && remote.isNotEmpty()) remote else if (!online) cached else remote
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val vaultDocs: StateFlow<List<VaultDocument>> = financeRepo.observeVaultDocs(currentUserId)
        .safeFirestoreFlow(fallback = emptyList(), label = "vault_docs")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notes: StateFlow<List<PersonalNote>> = repo.observeNotes(currentUserId)
        .safeFirestoreFlow(fallback = emptyList(), label = "notes")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            repo.ensureUserProfileExists(
                userId = currentUserId,
                displayName = userDisplayName,
                email = userEmail,
                photoUrl = userPhotoUrl
            ).onFailure { err ->
                _errorBanner.value = err.localizedMessage ?: "Failed to initialize user profile."
            }
            _profileLoaded.value = true
        }

        viewModelScope.launch {
            isOnline.collect { online ->
                if (online) {
                    val synced = repo.flushPendingSyncQueue(currentUserId)
                    if (synced > 0) {
                        prefsManager.setLastSyncMillis(System.currentTimeMillis())
                        _statusMessage.value = "Synced $synced offline change(s) to cloud."
                    }
                }
            }
        }

        viewModelScope.launch {
            profile.collect { p ->
                if (p != null) {
                    prefsManager.setThemeMode(p.themeMode)
                    prefsManager.setCurrency(p.currency)
                    prefsManager.setBiometricVaultLock(p.biometricVaultLock)
                    prefsManager.setAiHistoryEnabled(p.aiHistoryEnabled)
                }
            }
        }
    }

    private fun <T> Flow<T>.safeFirestoreFlow(fallback: T, label: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing $label", rootError)
            _errorBanner.value = rootError.localizedMessage ?: "Failed to sync $label."
            emit(fallback)
        }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun clearErrorBanner() {
        _errorBanner.value = null
    }

    fun buildAuthorizedContext(): AuthorizedUserContext = AuthorizedUserContext(
        userName = profile.value?.displayName?.ifBlank { userDisplayName } ?: userDisplayName.ifBlank { "Friend" },
        currency = profile.value?.currency ?: "INR",
        tasks = tasks.value,
        reminders = reminders.value,
        events = events.value,
        transactions = transactions.value,
        bills = bills.value,
        goals = goals.value,
        habits = habits.value
    )

    fun refreshDailyBriefing() {
        if (!isOnline.value) {
            _briefingError.value = "Daily AI Briefing requires an internet connection."
            return
        }
        viewModelScope.launch {
            _briefingLoading.value = true
            _briefingError.value = null
            aiService.generateDailyBriefing(buildAuthorizedContext())
                .onSuccess { _briefingText.value = it }
                .onFailure { e ->
                    _briefingError.value = e.localizedMessage ?: "AI briefing is temporarily unavailable."
                }
            _briefingLoading.value = false
        }
    }

    fun saveOnboarding(
        displayName: String,
        language: String,
        currency: String,
        timeZone: String,
        themeMode: String,
        interests: List<String>,
        enabledModules: List<String>
    ) {
        viewModelScope.launch {
            repo.updateUserProfile(
                displayName = displayName,
                language = language,
                currency = currency,
                timeZone = timeZone,
                themeMode = themeMode,
                interests = interests,
                enabledModules = enabledModules,
                onboardingCompleted = true
            ).onSuccess {
                prefsManager.setThemeMode(themeMode)
                prefsManager.setCurrency(currency)
                _statusMessage.value = "Welcome to LifeOS, $displayName!"
            }.onFailure { e ->
                _errorBanner.value = e.localizedMessage ?: "Could not save onboarding preferences."
            }
        }
    }

    fun skipOnboarding() {
        viewModelScope.launch {
            repo.updateUserProfile(onboardingCompleted = true)
        }
    }

    fun updateProfileSettings(
        displayName: String? = null,
        language: String? = null,
        currency: String? = null,
        timeZone: String? = null,
        themeMode: String? = null,
        enabledModules: List<String>? = null,
        aiHistoryEnabled: Boolean? = null,
        biometricVaultLock: Boolean? = null
    ) {
        viewModelScope.launch {
            repo.updateUserProfile(
                displayName = displayName,
                language = language,
                currency = currency,
                timeZone = timeZone,
                themeMode = themeMode,
                enabledModules = enabledModules,
                aiHistoryEnabled = aiHistoryEnabled,
                biometricVaultLock = biometricVaultLock
            ).onSuccess {
                themeMode?.let { prefsManager.setThemeMode(it) }
                currency?.let { prefsManager.setCurrency(it) }
                aiHistoryEnabled?.let { prefsManager.setAiHistoryEnabled(it) }
                biometricVaultLock?.let { prefsManager.setBiometricVaultLock(it) }
                _statusMessage.value = "Settings updated"
            }.onFailure { e ->
                _errorBanner.value = e.localizedMessage ?: "Failed to update settings."
            }
        }
    }

    fun triggerManualSync() {
        viewModelScope.launch {
            if (!isOnline.value) {
                _statusMessage.value = "Device is offline. Changes will sync automatically when connected."
                return@launch
            }
            val synced = repo.flushPendingSyncQueue(currentUserId)
            prefsManager.setLastSyncMillis(System.currentTimeMillis())
            _statusMessage.value = if (synced > 0) "Synced $synced queued change(s)" else "All data is up to date"
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repo.deleteUserAccountAndData()
                .onSuccess { onDeleted() }
                .onFailure { e ->
                    _errorBanner.value = e.localizedMessage
                        ?: "Account deletion requires a recent sign-in. Sign out and sign in again to delete."
                }
        }
    }

    // --- Tasks ---
    fun saveTask(task: TaskItem) = launchMutation("Task saved") { repo.saveTask(task).map { Unit } }
    fun toggleTask(task: TaskItem) = launchMutation(null) { repo.toggleTaskCompleted(task) }
    fun deleteTask(taskId: String) = launchMutation("Task deleted") { repo.deleteTask(taskId) }

    // --- Reminders ---
    fun saveReminder(reminder: ReminderItem) = launchMutation("Reminder scheduled") { repo.saveReminder(reminder).map { Unit } }
    fun snoozeReminder(reminder: ReminderItem, minutes: Int = 15) =
        launchMutation("Snoozed for $minutes minutes") { repo.snoozeReminder(reminder, minutes) }
    fun toggleReminder(reminder: ReminderItem) =
        launchMutation(null) { repo.saveReminder(reminder.copy(completed = !reminder.completed)).map { Unit } }
    fun deleteReminder(reminderId: String) = launchMutation("Reminder deleted") { repo.deleteReminder(reminderId) }

    // --- Events ---
    fun saveEvent(event: CalendarEvent) = launchMutation("Event saved") { repo.saveEvent(event).map { Unit } }
    fun deleteEvent(eventId: String) = launchMutation("Event deleted") { repo.deleteEvent(eventId) }

    // --- Notes ---
    fun saveNote(note: PersonalNote) = launchMutation("Note saved") { repo.saveNote(note).map { Unit } }
    fun deleteNote(noteId: String) = launchMutation("Note deleted") { repo.deleteNote(noteId) }

    // --- Money Manager ---
    fun saveTransaction(tx: TransactionItem) = launchMutation("Transaction saved") { financeRepo.saveTransaction(tx).map { Unit } }
    fun deleteTransaction(txId: String) = launchMutation("Transaction deleted") { financeRepo.deleteTransaction(txId) }
    fun saveBudget(budget: BudgetItem) = launchMutation("Budget saved") { financeRepo.saveBudget(budget).map { Unit } }
    fun deleteBudget(budgetId: String) = launchMutation("Budget removed") { financeRepo.deleteBudget(budgetId) }
    fun saveBill(bill: BillItem) = launchMutation("Bill saved") { financeRepo.saveBill(bill).map { Unit } }
    fun toggleBillPaid(bill: BillItem) =
        launchMutation(null) { financeRepo.saveBill(bill.copy(paidThisMonth = !bill.paidThisMonth)).map { Unit } }
    fun deleteBill(billId: String) = launchMutation("Bill deleted") { financeRepo.deleteBill(billId) }

    fun exportCsv(onFileReady: (File) -> Unit) {
        viewModelScope.launch {
            val currency = profile.value?.currency ?: "INR"
            financeRepo.exportTransactionsCsv(transactions.value, currency)
                .onSuccess { onFileReady(it) }
                .onFailure { e -> _errorBanner.value = e.localizedMessage ?: "CSV export failed." }
        }
    }

    // --- Goals & Habits ---
    fun saveGoal(goal: GoalItem) = launchMutation("Goal saved") { financeRepo.saveGoal(goal).map { Unit } }
    fun addGoalProgress(goal: GoalItem, delta: Double) {
        val next = (goal.currentValue + delta).coerceAtLeast(0.0)
        saveGoal(goal.copy(currentValue = next, completed = next >= goal.targetValue))
    }
    fun deleteGoal(goalId: String) = launchMutation("Goal deleted") { financeRepo.deleteGoal(goalId) }

    fun saveHabit(habit: HabitItem) = launchMutation("Habit saved") { financeRepo.saveHabit(habit).map { Unit } }
    fun toggleHabitToday(habit: HabitItem, dateKey: String) =
        launchMutation(null) { financeRepo.toggleHabitForDate(habit, dateKey) }
    fun deleteHabit(habitId: String) = launchMutation("Habit deleted") { financeRepo.deleteHabit(habitId) }

    // --- Life Vault ---
    fun importAndSaveVaultDocument(
        uri: Uri,
        title: String,
        category: String,
        description: String,
        tags: List<String>,
        expiryDateMillis: Long
    ) {
        viewModelScope.launch {
            financeRepo.copyDocumentToPrivateVault(uri)
                .onSuccess { (fileName, mimeType, sizeAndPath) ->
                    val (fileSize, localPath) = sizeAndPath
                    financeRepo.saveVaultDoc(
                        VaultDocument(
                            title = title.ifBlank { fileName.substringBeforeLast(".") },
                            category = category,
                            description = description,
                            tags = tags,
                            expiryDateMillis = expiryDateMillis,
                            fileName = fileName,
                            mimeType = mimeType,
                            fileSizeBytes = fileSize,
                            localUri = localPath
                        )
                    ).onSuccess {
                        _statusMessage.value = "Document saved to Life Vault"
                    }.onFailure { e ->
                        _errorBanner.value = e.localizedMessage ?: "Failed to save document metadata."
                    }
                }
                .onFailure { e ->
                    _errorBanner.value = e.localizedMessage ?: "Failed to import selected file."
                }
        }
    }

    fun updateVaultDoc(doc: VaultDocument) = launchMutation("Document updated") { financeRepo.saveVaultDoc(doc).map { Unit } }
    fun deleteVaultDoc(doc: VaultDocument) = launchMutation("Document deleted") { financeRepo.deleteVaultDoc(doc) }

    private fun launchMutation(successMsg: String?, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            block()
                .onSuccess { if (successMsg != null) _statusMessage.value = successMsg }
                .onFailure { e -> _errorBanner.value = e.localizedMessage ?: "Operation failed." }
        }
    }
}
