package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AuthorizedUserContext
import com.example.data.ai.LifeOSAiService
import com.example.data.ai.ProposedAiAction
import com.example.data.model.AiMessage
import com.example.data.model.FamilyGroup
import com.example.data.model.FamilySharedItem
import com.example.data.model.GoalItem
import com.example.data.model.ReminderItem
import com.example.data.model.TaskItem
import com.example.data.repository.FamilyRepository
import com.example.data.repository.FinanceGoalsRepository
import com.example.data.repository.LifeOSRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "FamilyAiVM"
private const val SESSION_AI_LIMIT = 25

@OptIn(ExperimentalCoroutinesApi::class)
class FamilyAiViewModel(
    val currentUserId: String,
    private val lifeOSRepo: LifeOSRepository,
    private val financeRepo: FinanceGoalsRepository,
    private val familyRepo: FamilyRepository,
    private val aiService: LifeOSAiService = LifeOSAiService()
) : ViewModel() {

    private val _selectedFamilyId = MutableStateFlow<String?>(null)
    val selectedFamilyId: StateFlow<String?> = _selectedFamilyId.asStateFlow()

    private val _familyMessage = MutableStateFlow<String?>(null)
    val familyMessage: StateFlow<String?> = _familyMessage.asStateFlow()

    private val _familyError = MutableStateFlow<String?>(null)
    val familyError: StateFlow<String?> = _familyError.asStateFlow()

    val families: StateFlow<List<FamilyGroup>> = familyRepo.observeUserFamilies(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing families", fsErr ?: error)
            _familyError.value = (fsErr ?: error).localizedMessage ?: "Failed to load families."
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val sharedItems: StateFlow<List<FamilySharedItem>> = _selectedFamilyId
        .flatMapLatest { famId ->
            if (famId.isNullOrBlank()) flowOf(emptyList())
            else familyRepo.observeFamilyItems(famId, currentUserId)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    Log.w(TAG, "Error observing family items", fsErr ?: error)
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // --- AI Assistant State ---

    val aiMessages: StateFlow<List<AiMessage>> = lifeOSRepo.observeAiMessages(currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing AI history", fsErr ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _localEphemeralMessages = MutableStateFlow<List<AiMessage>>(emptyList())
    val localEphemeralMessages: StateFlow<List<AiMessage>> = _localEphemeralMessages.asStateFlow()

    private val _isAiLoading = MutableStateFlow(false)
    val isAiLoading: StateFlow<Boolean> = _isAiLoading.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _pendingProposal = MutableStateFlow<ProposedAiAction?>(null)
    val pendingProposal: StateFlow<ProposedAiAction?> = _pendingProposal.asStateFlow()

    private val _sessionRequestsUsed = MutableStateFlow(0)
    val sessionRequestsUsed: StateFlow<Int> = _sessionRequestsUsed.asStateFlow()

    val maxSessionRequests: Int = SESSION_AI_LIMIT

    init {
        viewModelScope.launch {
            families.collect { list ->
                if (_selectedFamilyId.value == null && list.isNotEmpty()) {
                    _selectedFamilyId.value = list.first().id
                } else if (_selectedFamilyId.value != null && list.none { it.id == _selectedFamilyId.value }) {
                    _selectedFamilyId.value = list.firstOrNull()?.id
                }
            }
        }
    }

    fun selectFamily(familyId: String) {
        _selectedFamilyId.value = familyId
    }

    fun clearFamilyFeedback() {
        _familyMessage.value = null
        _familyError.value = null
    }

    fun createFamily(name: String, ownerName: String) {
        viewModelScope.launch {
            familyRepo.createFamilyGroup(name, ownerName)
                .onSuccess { created ->
                    _selectedFamilyId.value = created.id
                    _familyMessage.value = "Created ${created.name} • Invite code: ${created.inviteCode}"
                }
                .onFailure { e -> _familyError.value = e.localizedMessage ?: "Could not create family." }
        }
    }

    fun joinFamily(inviteCode: String, memberName: String) {
        viewModelScope.launch {
            familyRepo.joinFamilyByInviteCode(inviteCode, memberName)
                .onSuccess { famName -> _familyMessage.value = "Joined $famName!" }
                .onFailure { e -> _familyError.value = e.localizedMessage ?: "Invalid or expired invite code." }
        }
    }

    fun removeMember(family: FamilyGroup, memberUid: String) {
        viewModelScope.launch {
            familyRepo.removeMember(family, memberUid)
                .onSuccess { _familyMessage.value = "Member updated" }
                .onFailure { e -> _familyError.value = e.localizedMessage ?: "Could not remove member." }
        }
    }

    fun addSharedItem(
        family: FamilyGroup,
        itemType: String,
        title: String,
        notes: String = "",
        dueAtMillis: Long = 0L,
        creatorName: String
    ) {
        viewModelScope.launch {
            familyRepo.addSharedItem(family, itemType, title, notes, dueAtMillis, creatorName)
                .onSuccess { _familyMessage.value = "Added to ${family.name}" }
                .onFailure { e -> _familyError.value = e.localizedMessage ?: "Could not add shared item." }
        }
    }

    fun toggleSharedItem(family: FamilyGroup, item: FamilySharedItem) {
        viewModelScope.launch {
            familyRepo.toggleSharedItem(family, item)
                .onFailure { e -> _familyError.value = e.localizedMessage ?: "Could not update item." }
        }
    }

    fun deleteSharedItem(familyId: String, itemId: String) {
        viewModelScope.launch {
            familyRepo.deleteSharedItem(familyId, itemId)
                .onFailure { e -> _familyError.value = e.localizedMessage ?: "Could not delete item." }
        }
    }

    // --- LifeOS AI Assistant ---

    fun sendAiPrompt(
        prompt: String,
        isOnline: Boolean,
        saveHistory: Boolean,
        ctx: AuthorizedUserContext
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return
        if (!isOnline) {
            _aiError.value = "LifeOS AI Assistant requires an active internet connection."
            return
        }
        if (_sessionRequestsUsed.value >= SESSION_AI_LIMIT) {
            _aiError.value = "Session AI usage limit ($SESSION_AI_LIMIT prompts) reached. Please restart later."
            return
        }

        viewModelScope.launch {
            _isAiLoading.value = true
            _aiError.value = null
            _pendingProposal.value = null

            if (saveHistory) {
                lifeOSRepo.saveAiMessage(role = "user", content = cleanPrompt)
            } else {
                _localEphemeralMessages.value = _localEphemeralMessages.value + AiMessage(
                    id = "local_u_${System.currentTimeMillis()}",
                    userId = currentUserId,
                    role = "user",
                    content = cleanPrompt
                )
            }

            val historySource = if (saveHistory) aiMessages.value else _localEphemeralMessages.value
            val recentPairs = historySource.takeLast(6).map { it.role to it.content }

            _sessionRequestsUsed.value += 1

            aiService.sendAssistantPrompt(cleanPrompt, recentPairs, ctx)
                .onSuccess { response ->
                    val actionType = response.proposedAction?.actionType ?: ""
                    if (saveHistory) {
                        lifeOSRepo.saveAiMessage(
                            role = "model",
                            content = response.replyText,
                            actionType = actionType,
                            actionExecuted = false
                        )
                    } else {
                        _localEphemeralMessages.value = _localEphemeralMessages.value + AiMessage(
                            id = "local_m_${System.currentTimeMillis()}",
                            userId = currentUserId,
                            role = "model",
                            content = response.replyText,
                            actionType = actionType
                        )
                    }
                    _pendingProposal.value = response.proposedAction
                }
                .onFailure { e ->
                    _aiError.value = e.localizedMessage ?: "LifeOS AI is currently unavailable."
                }
            _isAiLoading.value = false
        }
    }

    fun confirmPendingProposal(onFeedback: (String) -> Unit) {
        val proposal = _pendingProposal.value ?: return
        viewModelScope.launch {
            val triggerMillis = LifeOSAiService.computeTriggerMillis(
                daysFromNow = proposal.daysFromNow,
                hourOfDay = proposal.hourOfDay,
                minuteOfHour = proposal.minuteOfHour
            )
            val result: Result<String> = when (proposal.actionType) {
                "CREATE_TASK" -> lifeOSRepo.saveTask(
                    TaskItem(
                        title = proposal.title,
                        category = proposal.category,
                        priority = proposal.priority,
                        dueDateMillis = triggerMillis,
                        recurrence = proposal.recurrence,
                        notes = proposal.notes
                    )
                )
                "CREATE_REMINDER" -> lifeOSRepo.saveReminder(
                    ReminderItem(
                        title = proposal.title,
                        category = proposal.category,
                        priority = proposal.priority,
                        triggerAtMillis = triggerMillis,
                        recurrence = proposal.recurrence,
                        notes = proposal.notes
                    )
                )
                "CREATE_GOAL" -> financeRepo.saveGoal(
                    GoalItem(
                        title = proposal.title,
                        category = proposal.category,
                        targetValue = proposal.targetAmount.takeIf { it > 0 } ?: 10000.0,
                        currentValue = 0.0,
                        unit = proposal.unit.ifBlank { "INR" },
                        targetDateMillis = System.currentTimeMillis() + (proposal.daysFromNow.coerceAtLeast(30).toLong() * 86_400_000L),
                        notes = proposal.notes
                    )
                )
                else -> Result.failure(IllegalArgumentException("Unsupported action"))
            }
            result.onSuccess {
                _pendingProposal.value = null
                onFeedback("Confirmed and saved: ${proposal.title}")
            }.onFailure { e ->
                _aiError.value = e.localizedMessage ?: "Failed to save proposed item."
            }
        }
    }

    fun dismissPendingProposal() {
        _pendingProposal.value = null
    }

    fun clearAiConversation() {
        viewModelScope.launch {
            _localEphemeralMessages.value = emptyList()
            _pendingProposal.value = null
            lifeOSRepo.clearAiHistory()
        }
    }
}
