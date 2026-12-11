package com.example.data.ai

import android.util.Log
import com.example.core.LifeOSFormatters
import com.example.data.model.BillItem
import com.example.data.model.CalendarEvent
import com.example.data.model.GoalItem
import com.example.data.model.HabitItem
import com.example.data.model.ReminderItem
import com.example.data.model.TaskItem
import com.example.data.model.TransactionItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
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
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Calendar

private const val TAG = "LifeOSAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class ProposedAiAction(
    val actionType: String, // NONE, CREATE_TASK, CREATE_REMINDER, CREATE_GOAL
    val title: String = "",
    val category: String = "Personal",
    val priority: String = "MEDIUM",
    val recurrence: String = "NONE",
    val targetAmount: Double = 0.0,
    val unit: String = "INR",
    val daysFromNow: Int = 0,
    val hourOfDay: Int = 9,
    val minuteOfHour: Int = 0,
    val notes: String = ""
)

data class AiAssistantResponse(
    val replyText: String,
    val proposedAction: ProposedAiAction? = null
)

data class AuthorizedUserContext(
    val userName: String,
    val currency: String,
    val tasks: List<TaskItem>,
    val reminders: List<ReminderItem>,
    val events: List<CalendarEvent>,
    val transactions: List<TransactionItem>,
    val bills: List<BillItem>,
    val goals: List<GoalItem>,
    val habits: List<HabitItem>
)

class LifeOSAiService {
    private val systemPrompt = content {
        text(
            """
            You are LifeOS AI, an intelligent, concise, trustworthy personal life assistant.
            STRICT SECURITY & GROUNDING RULES:
            1. Answer ONLY using the authorized user's real data provided in the prompt context. Never fabricate transactions, appointments, tasks, or numbers.
            2. If the user has no matching records, say so clearly and offer to help create one.
            3. NEVER execute financial transactions or claim access to external bank accounts.
            4. When the user asks to create a task, reminder, or savings/personal goal, populate proposedAction and politely ask the user to confirm using the confirmation card below your message.
            5. Keep answers structured, warm, crisp, and actionable. Format money in the user's currency (default INR ₹).
            """.trimIndent()
        )
    }

    private val assistantResponseSchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string(description = "Helpful natural language answer grounded strictly in the user's authorized context."),
            "actionType" to Schema.enumeration(
                values = listOf("NONE", "CREATE_TASK", "CREATE_REMINDER", "CREATE_GOAL"),
                description = "Structured action proposal requiring user confirmation, or NONE if purely informational."
            ),
            "actionTitle" to Schema.string(description = "Short title for proposed task, reminder, or goal."),
            "actionCategory" to Schema.string(description = "Category such as Personal, Work, Bills, Finance, Health, Family."),
            "actionPriority" to Schema.enumeration(values = listOf("LOW", "MEDIUM", "HIGH", "URGENT")),
            "actionRecurrence" to Schema.enumeration(values = listOf("NONE", "DAILY", "WEEKLY", "MONTHLY")),
            "targetAmount" to Schema.double(description = "Numeric target for CREATE_GOAL (e.g., 50000)."),
            "unit" to Schema.string(description = "Unit for CREATE_GOAL (e.g., INR, pages, km)."),
            "daysFromNow" to Schema.integer(description = "Days from today for due/trigger date (0=today, 1=tomorrow)."),
            "hourOfDay" to Schema.integer(description = "24-hour clock hour (0-23) for reminder or task."),
            "minuteOfHour" to Schema.integer(description = "Minute (0-59) for reminder."),
            "actionNotes" to Schema.string(description = "Optional helpful notes for the proposed item.")
        ),
        optionalProperties = listOf(
            "actionTitle", "actionCategory", "actionPriority", "actionRecurrence",
            "targetAmount", "unit", "daysFromNow", "hourOfDay", "minuteOfHour", "actionNotes"
        )
    )

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = assistantResponseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun briefingConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val primaryBriefingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = briefingConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackBriefingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = briefingConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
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

    private fun buildContextSnapshot(ctx: AuthorizedUserContext): String {
        val now = System.currentTimeMillis()
        val monthKey = LifeOSFormatters.currentMonthKey(now)
        val monthTxs = ctx.transactions.filter { LifeOSFormatters.currentMonthKey(it.dateMillis) == monthKey }
        val monthlyExpense = monthTxs.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        val monthlyIncome = monthTxs.filter { it.type == "INCOME" }.sumOf { it.amount }
        val expenseByCategory = monthTxs.filter { it.type == "EXPENSE" }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries.joinToString("; ") { (cat, sum) -> "$cat: ${LifeOSFormatters.formatCurrency(sum, ctx.currency)}" }
            .ifBlank { "No expenses logged this month" }

        val pendingTasks = ctx.tasks.filter { !it.completed }.take(15).joinToString("\n") { t ->
            "- ${t.title} [${t.priority}, ${t.category}, due ${LifeOSFormatters.formatDate(t.dueDateMillis)}${if (t.startTimeLabel.isNotBlank()) " at ${t.startTimeLabel}" else ""}]"
        }.ifBlank { "None" }

        val upcomingReminders = ctx.reminders.filter { !it.completed }.take(10).joinToString("\n") { r ->
            "- ${r.title} (${LifeOSFormatters.formatDateTime(r.triggerAtMillis)}, ${r.recurrence})"
        }.ifBlank { "None" }

        val upcomingEvents = ctx.events.filter { it.endAtMillis >= now }.take(10).joinToString("\n") { e ->
            "- ${e.title} (${LifeOSFormatters.formatDateTime(e.startAtMillis)}${if (e.location.isNotBlank()) " @ ${e.location}" else ""})"
        }.ifBlank { "None" }

        val upcomingBills = ctx.bills.filter { !it.paidThisMonth }.take(8).joinToString("\n") { b ->
            "- ${b.title}: ${LifeOSFormatters.formatCurrency(b.amount, ctx.currency)} due day ${b.dueDayOfMonth}"
        }.ifBlank { "None" }

        val activeGoals = ctx.goals.filter { !it.completed }.take(8).joinToString("\n") { g ->
            val pct = if (g.targetValue > 0) ((g.currentValue / g.targetValue) * 100).toInt() else 0
            "- ${g.title}: ${g.currentValue}/${g.targetValue} ${g.unit} ($pct%)"
        }.ifBlank { "None" }

        val habits = ctx.habits.take(8).joinToString("\n") { h ->
            "- ${h.title}: ${h.currentStreak}d streak (${h.frequency})"
        }.ifBlank { "None" }

        return """
            Today: ${LifeOSFormatters.formatDateTime(now)} (Current month: $monthKey)
            User: ${ctx.userName}, Currency: ${ctx.currency}
            Monthly Income: ${LifeOSFormatters.formatCurrency(monthlyIncome, ctx.currency)}
            Monthly Spending: ${LifeOSFormatters.formatCurrency(monthlyExpense, ctx.currency)}
            Spending by Category This Month: $expenseByCategory
            Pending Tasks:
            $pendingTasks
            Active Reminders:
            $upcomingReminders
            Upcoming Appointments/Events:
            $upcomingEvents
            Unpaid Bills:
            $upcomingBills
            Active Goals:
            $activeGoals
            Habits:
            $habits
        """.trimIndent()
    }

    suspend fun generateDailyBriefing(ctx: AuthorizedUserContext): Result<String> {
        return try {
            val prompt = """
                Write a crisp 2-3 sentence Daily LifeOS Briefing for ${ctx.userName} based strictly on this real user data.
                Highlight the top priority today, any upcoming bill/event, and one encouraging note. No markdown headers.
                
                ${buildContextSnapshot(ctx)}
            """.trimIndent()

            val text = runWithFallback(primaryBriefingModel, fallbackBriefingModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString().trim()
            }
            if (text.isBlank()) {
                Result.failure(IllegalStateException("AI returned an empty briefing."))
            } else {
                Result.success(text)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Daily briefing failed", e)
            Result.failure(e)
        }
    }

    suspend fun sendAssistantPrompt(
        userMessage: String,
        recentHistory: List<Pair<String, String>>,
        ctx: AuthorizedUserContext
    ): Result<AiAssistantResponse> {
        return try {
            val historyText = recentHistory.takeLast(6).joinToString("\n") { (role, text) ->
                "${if (role == "user") "User" else "Assistant"}: $text"
            }
            val prompt = """
                AUTHORIZED USER CONTEXT:
                ${buildContextSnapshot(ctx)}
                
                RECENT CONVERSATION:
                ${historyText.ifBlank { "New conversation" }}
                
                USER REQUEST:
                $userMessage
            """.trimIndent()

            val jsonString = runWithFallback(primaryStructuredModel, fallbackStructuredModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString().trim()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty response."))
            }

            val json = JSONObject(jsonString)
            val replyText = json.optString("replyText").ifBlank { "Here is what I found based on your LifeOS records." }
            val actionType = json.optString("actionType", "NONE")
            val proposedAction = if (actionType != "NONE" && json.optString("actionTitle").isNotBlank()) {
                ProposedAiAction(
                    actionType = actionType,
                    title = json.optString("actionTitle").take(160),
                    category = json.optString("actionCategory", "Personal").ifBlank { "Personal" },
                    priority = json.optString("actionPriority", "MEDIUM"),
                    recurrence = json.optString("actionRecurrence", "NONE"),
                    targetAmount = json.optDouble("targetAmount", 0.0).let { if (it.isNaN()) 0.0 else it },
                    unit = json.optString("unit", ctx.currency).ifBlank { ctx.currency },
                    daysFromNow = json.optInt("daysFromNow", 0).coerceIn(0, 365),
                    hourOfDay = json.optInt("hourOfDay", 9).coerceIn(0, 23),
                    minuteOfHour = json.optInt("minuteOfHour", 0).coerceIn(0, 59),
                    notes = json.optString("actionNotes", "")
                )
            } else null

            Result.success(AiAssistantResponse(replyText = replyText, proposedAction = proposedAction))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI request timed out", e)
            Result.failure(Exception("LifeOS AI timed out. Please check your connection and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI assistant failed", e)
            Result.failure(e)
        }
    }

    companion object {
        fun computeTriggerMillis(daysFromNow: Int, hourOfDay: Int, minuteOfHour: Int): Long {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, daysFromNow)
            cal.set(Calendar.HOUR_OF_DAY, hourOfDay)
            cal.set(Calendar.MINUTE, minuteOfHour)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            if (cal.timeInMillis <= System.currentTimeMillis() && daysFromNow == 0) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            return cal.timeInMillis
        }
    }
}
