# LifeOS Database Architecture & Security Rules

## Cloud Firestore Structure
Database ID: Configured via `app/src/main/res/values/firebase_applet_config.xml` (`R.string.firestore_database_id`), using a dedicated named Firestore Enterprise database provisioned via Google AI Studio Firebase Integration.

### 1. User-Private Subcollections (`/users/{userId}/...`)
All personal data is strictly scoped under the authenticated user's Firebase UID (`request.auth.uid == userId`). No user can read, list, create, update, or delete another user's private records.

- `/users/{userId}` — **UserProfile**: `displayName`, `email`, `photoUrl`, `language`, `currency` (default `INR`), `timeZone` (default `Asia/Kolkata`), `themeMode` (`SYSTEM`/`LIGHT`/`DARK`), `interests`, `enabledModules`, `onboardingCompleted`, `aiHistoryEnabled`, `biometricVaultLock`, `createdAt`, `updatedAt`.
- `/users/{userId}/tasks/{taskId}` — **TaskItem**: Smart Planner tasks with priority, category, due date, start time label, recurrence, completion state, and timestamps.
- `/users/{userId}/reminders/{reminderId}` — **ReminderItem**: Local notification-backed reminders with trigger time, recurrence, snooze timestamp, priority, and category.
- `/users/{userId}/events/{eventId}` — **CalendarEvent**: Scheduled events with start/end timestamps, location, and category.
- `/users/{userId}/transactions/{txId}` — **TransactionItem**: Income and expense records with amount, category, date, and recurring flag.
- `/users/{userId}/budgets/{budgetId}` — **BudgetItem**: Monthly category budget limits (`monthKey`, `category`, `limitAmount`).
- `/users/{userId}/bills/{billId}` — **BillItem**: Recurring bills and subscriptions with due day of month, billing cycle, and monthly paid status.
- `/users/{userId}/goals/{goalId}` — **GoalItem**: Measurable financial or personal goals with target value, current progress, unit, and target date.
- `/users/{userId}/habits/{habitId}` — **HabitItem**: Daily/weekly habits with `currentStreak`, `bestStreak`, and `completedDates` (`yyyy-MM-dd`).
- `/users/{userId}/vault_docs/{docId}` — **VaultDocument**: Document metadata (`title`, `category`, `description`, `tags`, `expiryDateMillis`, `fileName`, `mimeType`, `fileSizeBytes`, `localUri`, `storagePath`). Actual files are stored privately inside the app's sandboxed `filesDir/life_vault/`.
- `/users/{userId}/notes/{noteId}` — **PersonalNote**: Private personal notes with pinned flag and category.
- `/users/{userId}/ai_messages/{msgId}` — **AiMessage**: Optional persisted LifeOS AI Assistant conversation history (controlled by `aiHistoryEnabled`).

### 2. Collaborative Family Space
- `/families/{familyId}` — **FamilyGroup**: Shared family space storing `name`, `ownerId`, `inviteCode`, `memberUids` (array of authorized UIDs), and `memberNames`.
  - Reads are restricted to users whose UID is in `memberUids`.
  - Updates allow the owner to manage members/name, or an authenticated user to self-join via invite code (adding only their own UID) or self-leave (removing only their own UID).
- `/families/{familyId}/items/{itemId}` — **FamilySharedItem**: Shared shopping list items, family events, and family reminders. Denormalizes `memberUids` from the parent family group so security rules enforce membership cleanly on list queries without expensive cross-document reads.
- `/family_invites/{inviteCode}` — **FamilyInvite**: Invite lookup record permitting single-document `get` by authenticated users (disabling collection `list` enumeration) so members can join securely by 6-character code.

## Local Persistence (Room + DataStore)
- **Room (`LifeOSDatabase`)**: Caches `CachedTaskEntity`, `CachedTransactionEntity`, `CachedHabitEntity`, `CachedReminderEntity`, and `PendingSyncActionEntity` for instant offline reads and automatic background sync-queue flushing when `NetworkMonitor` detects connectivity restoration.
- **DataStore (`PreferencesManager`)**: Stores fast local UI preferences (`themeMode`, `currency`, `biometricVaultLock`, `aiHistoryEnabled`, `lastSyncMillis`) to eliminate theme flicker on startup.

## Zero-Trust Security Rules (`firestore.rules`)
- Default deny-all fallback (`match /{document=**} { allow read, write: if false; }`).
- Strict field allowlists (`hasOnly` on create, `affectedKeys().hasOnly` on update) and immutable field protection (`userId`, `ownerId`, `createdAt`).
- Server-timestamp validation (`<= request.time`) and string length/numeric range bounds on all entities.
- Verified with automated Firestore emulator test suite (`firestore.test.js`).
