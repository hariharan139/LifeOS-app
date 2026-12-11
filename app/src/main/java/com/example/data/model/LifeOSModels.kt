package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object LifeOSConstants {
    val EXPENSE_CATEGORIES = listOf(
        "Food", "Shopping", "Transport", "Entertainment",
        "Health", "Education", "Bills", "Housing", "Other"
    )
    val INCOME_CATEGORIES = listOf(
        "Salary", "Freelance", "Business", "Investments", "Gift", "Other"
    )
    val TASK_CATEGORIES = listOf(
        "Personal", "Work", "Study", "Finance", "Health", "Family", "Errands"
    )
    val VAULT_CATEGORIES = listOf(
        "Identity", "Financial", "Medical", "Education",
        "Vehicle", "Property", "Insurance", "Other"
    )
    val GOAL_CATEGORIES = listOf(
        "Finance", "Health", "Career", "Learning", "Lifestyle", "Family"
    )
    val PRIORITIES = listOf("LOW", "MEDIUM", "HIGH", "URGENT")
    val RECURRENCES = listOf("NONE", "DAILY", "WEEKLY", "MONTHLY")
    val CURRENCIES = listOf("INR", "USD", "EUR", "GBP", "AED")
    val LANGUAGES = listOf("English", "Hindi", "Tamil", "Telugu", "Kannada", "Marathi", "Bengali")
    val DASHBOARD_MODULES = listOf(
        "AI Briefing", "Tasks", "Reminders", "Events", "Money", "Bills", "Goals", "Habits"
    )
    val INTERESTS = listOf(
        "Personal Finance", "Productivity", "Fitness & Health",
        "Learning & Skills", "Family Organization", "Document Security"
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val language: String = "English",
    val currency: String = "INR",
    val timeZone: String = "Asia/Kolkata",
    val themeMode: String = "SYSTEM",
    val interests: List<String> = emptyList(),
    val enabledModules: List<String> = LifeOSConstants.DASHBOARD_MODULES,
    val onboardingCompleted: Boolean = false,
    val aiHistoryEnabled: Boolean = true,
    val biometricVaultLock: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String = "",
    val category: String = "Personal",
    val priority: String = "MEDIUM",
    val dueDateMillis: Long = System.currentTimeMillis(),
    val startTimeLabel: String = "",
    val recurrence: String = "NONE",
    val completed: Boolean = false,
    val completedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReminderItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String = "",
    val category: String = "Personal",
    val priority: String = "MEDIUM",
    val triggerAtMillis: Long = System.currentTimeMillis() + 3_600_000L,
    val recurrence: String = "NONE",
    val completed: Boolean = false,
    val snoozedUntilMillis: Long = 0L,
    val notifiedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CalendarEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String = "",
    val location: String = "",
    val startAtMillis: Long = System.currentTimeMillis(),
    val endAtMillis: Long = System.currentTimeMillis() + 3_600_000L,
    val category: String = "Personal",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TransactionItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val type: String = "EXPENSE",
    val category: String = "Food",
    val notes: String = "",
    val dateMillis: Long = System.currentTimeMillis(),
    val recurring: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BudgetItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "Food",
    val monthKey: String = "",
    val limitAmount: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BillItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val category: String = "Bills",
    val dueDayOfMonth: Int = 15,
    val billingCycle: String = "MONTHLY",
    val subscription: Boolean = false,
    val paidThisMonth: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GoalItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Finance",
    val targetValue: Double = 100.0,
    val currentValue: Double = 0.0,
    val unit: String = "INR",
    val targetDateMillis: Long = System.currentTimeMillis() + 90L * 86_400_000L,
    val notes: String = "",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HabitItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val frequency: String = "DAILY",
    val targetPerWeek: Int = 7,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val completedDates: List<String> = emptyList(),
    val category: String = "Health",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VaultDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Identity",
    val description: String = "",
    val tags: List<String> = emptyList(),
    val expiryDateMillis: Long = 0L,
    val fileName: String = "",
    val mimeType: String = "application/octet-stream",
    val fileSizeBytes: Long = 0L,
    val localUri: String = "",
    val storagePath: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PersonalNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = "Personal",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val content: String = "",
    val actionType: String = "",
    val actionExecuted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FamilyGroup(
    @DocumentId val id: String = "",
    val name: String = "",
    val ownerId: String = "",
    val inviteCode: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FamilySharedItem(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val itemType: String = "SHOPPING",
    val title: String = "",
    val notes: String = "",
    val dueAtMillis: Long = 0L,
    val completed: Boolean = false,
    val createdByUid: String = "",
    val createdByName: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FamilyInvite(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val familyName: String = "",
    val ownerId: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)
