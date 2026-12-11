const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

const past = () => new Date(Date.now() - 5000);
const future = () => new Date(Date.now() + 60000);

test("Unauthenticated user: denied across private and shared collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(unauthDb.collection("families").get());
  await assertFails(unauthDb.collection("family_invites").doc("LIFE1234").get());
});

test("User profile: owner create/update succeeds; cross-user get & shadow field fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = past();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav Sharma",
      email: "aarav@example.com",
      language: "English",
      currency: "INR",
      timeZone: "Asia/Kolkata",
      themeMode: "SYSTEM",
      interests: ["Finance", "Fitness"],
      enabledModules: ["Planner", "Money", "Goals"],
      onboardingCompleted: true,
      aiHistoryEnabled: true,
      biometricVaultLock: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currency: "USD",
      themeMode: "DARK",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" }));

  // Shadow field injection denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Tasks, Reminders, Transactions, Budgets, Bills, Goals, Habits, Vault, Notes, AI Messages: owner CRUD & cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = past();

  // Task create + partial update + future timestamp reject
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Pay electricity bill",
      notes: "BESCOM online",
      category: "Personal",
      priority: "HIGH",
      dueDateMillis: Date.now() + 86400000,
      startTimeLabel: "09:00 AM",
      recurrence: "MONTHLY",
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      completed: true,
      completedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_future").set({
      userId: ALICE_UID,
      title: "Tampered timestamp",
      category: "Work",
      priority: "LOW",
      dueDateMillis: Date.now(),
      recurrence: "NONE",
      completed: false,
      createdAt: future(),
      updatedAt: future(),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").get());

  // Reminder
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").set({
      userId: ALICE_UID,
      title: "Call father at 7 PM",
      category: "Family",
      priority: "HIGH",
      triggerAtMillis: Date.now() + 3600000,
      recurrence: "NONE",
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Transaction & Budget & Bill
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      title: "Groceries",
      amount: 1450.5,
      type: "EXPENSE",
      category: "Food",
      dateMillis: Date.now(),
      recurring: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("bud_1").set({
      userId: ALICE_UID,
      category: "Food",
      monthKey: "2026-12",
      limitAmount: 15000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_1").set({
      userId: ALICE_UID,
      title: "Broadband Fiber",
      amount: 999,
      category: "Bills",
      dueDayOfMonth: 15,
      billingCycle: "MONTHLY",
      subscription: true,
      paidThisMonth: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Goal & Habit
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("goals").doc("goal_1").set({
      userId: ALICE_UID,
      title: "Emergency Fund",
      category: "Finance",
      targetValue: 50000,
      currentValue: 12000,
      unit: "INR",
      targetDateMillis: Date.now() + 90 * 86400000,
      completed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("habits").doc("hab_1").set({
      userId: ALICE_UID,
      title: "Read 20 pages",
      frequency: "DAILY",
      targetPerWeek: 7,
      currentStreak: 3,
      bestStreak: 5,
      completedDates: ["2026-12-08", "2026-12-09", "2026-12-10"],
      category: "Growth",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Vault doc & Note & AI message
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vault_docs").doc("doc_1").set({
      userId: ALICE_UID,
      title: "Passport Scan",
      category: "Identity",
      description: "Renewed 2026",
      tags: ["travel", "id"],
      expiryDateMillis: Date.now() + 365 * 86400000,
      fileName: "passport.pdf",
      mimeType: "application/pdf",
      fileSizeBytes: 245000,
      localUri: "content://docs/passport.pdf",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Weekend Plan",
      content: "Book train tickets and visit grandparents",
      category: "Personal",
      pinned: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_messages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "user",
      content: "Organize my day",
      actionExecuted: false,
      createdAt: now,
    })
  );

  // Subcollection list succeeds for owner, fails for Bob
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("vault_docs").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vault_docs").get());
});

test("Family Space: create, invite lookup, join via code, shared items, and non-member denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = past();

  // Alice creates family & invite
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").set({
      name: "Sharma Family",
      ownerId: ALICE_UID,
      inviteCode: "SHARMA26",
      memberUids: [ALICE_UID],
      memberNames: { [ALICE_UID]: "Aarav" },
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("family_invites").doc("SHARMA26").set({
      familyId: "fam_1",
      familyName: "Sharma Family",
      ownerId: ALICE_UID,
      active: true,
      createdAt: now,
    })
  );

  // Unfiltered family list fails; filtered list succeeds for Alice
  await assertFails(aliceDb.collection("families").get());
  await assertSucceeds(aliceDb.collection("families").where("memberUids", "array-contains", ALICE_UID).get());

  // Bob cannot list invites or read Alice's family before joining
  await assertFails(bobDb.collection("family_invites").get());
  await assertFails(bobDb.collection("families").doc("fam_1").get());

  // Bob looks up exact invite code & joins family
  await assertSucceeds(bobDb.collection("family_invites").doc("SHARMA26").get());
  await assertSucceeds(
    bobDb.collection("families").doc("fam_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Aarav", [BOB_UID]: "Priya" },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Now Bob can read family & create a shared shopping item
  await assertSucceeds(bobDb.collection("families").doc("fam_1").get());
  await assertSucceeds(
    bobDb.collection("families").doc("fam_1").collection("items").doc("item_1").set({
      familyId: "fam_1",
      itemType: "SHOPPING",
      title: "Fresh vegetables & milk",
      completed: false,
      createdByUid: BOB_UID,
      createdByName: "Priya",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").collection("items")
      .where("memberUids", "array-contains", ALICE_UID).get()
  );
});
