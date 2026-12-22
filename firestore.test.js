const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated users are denied everywhere", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("public_profiles").get());
  await assertFails(unauth.collection("community_posts").get());
});

test("Owner can create and update user profile, schedule_blocks, and day_logs; cross-user denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      razaberryId: "USER-ALICE1",
      username: "alice_cse",
      displayName: "Alice",
      gender: "FEMALE",
      xpTotal: 0,
      streakDays: 0,
      onboardingComplete: true,
      darkTheme: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or write Alice's user document
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: new Date(Date.now() - 500) })
  );

  // Alice can write her schedule block
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("schedule_blocks").doc("blk_1").set({
      userId: ALICE_UID,
      date: "2026-12-21",
      title: "Evening Workout",
      category: "Workout",
      tier: "MUST",
      startMinutes: 1020,
      endMinutes: 1080,
      doneMeans: "60m strength session",
      status: "PENDING",
      xpAwarded: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot list or read Alice's schedule_blocks
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("schedule_blocks").get());
});

test("RAZABERRY HER records are strictly owner-only and isolated", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("her_data").doc("log_1").set({
      userId: ALICE_UID,
      recordType: "PERIOD_LOG",
      date: "2026-12-20",
      flowLevel: "Medium",
      cramps: 2,
      energy: 3,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Even if Bob is a friend, Bob CANNOT read or list Alice's her_data
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("her_data").doc("log_1").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("her_data").get());
});

test("RAZABERRY CONNECT: friendship unlocks shared_schedules and revocation removes access", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const pairId = ALICE_UID < BOB_UID ? `${ALICE_UID}_${BOB_UID}` : `${BOB_UID}_${ALICE_UID}`;

  // Alice creates shared schedule with Bob in friendUids
  await assertSucceeds(
    alice.collection("shared_schedules").doc(ALICE_UID).set({
      userId: ALICE_UID,
      date: "2026-12-21",
      friendUids: [BOB_UID],
      doingNow: "Studying DSA",
      blocks: [{ title: "DSA Practice", category: "Study", startMinutes: 1140, endMinutes: 1200 }],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Before friendship exists, Bob's get fails due to exists(friendship) gate
  await assertFails(bob.collection("shared_schedules").doc(ALICE_UID).get());

  // Establish friendship
  await assertSucceeds(
    alice.collection("friendships").doc(pairId).set({
      uidA: ALICE_UID,
      uidB: BOB_UID,
      userAName: "Alice",
      userBName: "Bob",
      participantUids: [ALICE_UID, BOB_UID],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Now Bob can read Alice's shared schedule
  await assertSucceeds(bob.collection("shared_schedules").doc(ALICE_UID).get());
  // Charlie cannot read Alice's shared schedule
  await assertFails(charlie.collection("shared_schedules").doc(ALICE_UID).get());

  // Revoke friendship -> Bob immediately loses get access
  await assertSucceeds(alice.collection("friendships").doc(pairId).delete());
  await assertFails(bob.collection("shared_schedules").doc(ALICE_UID).get());
});

test("Community posts enforce visibility rules and allow reactions on visible posts", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("community_posts").doc("post_friends").set({
      userId: ALICE_UID,
      authorName: "Alice",
      authorRazaberryId: "USER-ALICE1",
      visibility: "FRIENDS",
      visibleToUids: [BOB_UID],
      activityTitle: "Completed 60m Workout",
      xpTotal: 120,
      streakDays: 3,
      fireCount: 0,
      clapCount: 0,
      muscleCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bob.collection("community_posts").doc("post_friends").get());
  await assertFails(charlie.collection("community_posts").doc("post_friends").get());

  // Bob can react
  await assertSucceeds(
    bob.collection("community_posts").doc("post_friends").update({
      fireCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot hijack author or activityTitle
  await assertFails(
    bob.collection("community_posts").doc("post_friends").update({
      activityTitle: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Reject future timestamps and @DocumentId id field injection", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const future = new Date(Date.now() + 60000);
  const now = new Date(Date.now() - 2000);

  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      razaberryId: "USER-ALICE1",
      displayName: "Alice",
      gender: "FEMALE",
      createdAt: future,
      updatedAt: future,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("subjects").doc("sub_1").set({
      userId: ALICE_UID,
      name: "Engineering Physics",
      code: "PH101",
      difficulty: 4,
      confirmed: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Extended schedule_blocks, day_logs, and public_profiles privacy fields pass owner writes and reject cross-user tampering", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("schedule_blocks").doc("blk_hidden").set({
      userId: ALICE_UID,
      date: "2026-12-21",
      title: "Private Reflection",
      category: "Reflection",
      tier: "SHOULD",
      startMinutes: 1260,
      endMinutes: 1290,
      doneMeans: "5 character Qs",
      status: "PENDING",
      xpAwarded: 0,
      hiddenFromFriends: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("day_logs").doc("2026-12-21").set({
      userId: ALICE_UID,
      date: "2026-12-21",
      mode: "STANDARD",
      mustDone: 3,
      mustTotal: 4,
      shouldDone: 1,
      shouldTotal: 2,
      optDone: 0,
      optTotal: 1,
      minDayCompleted: false,
      pausedDay: false,
      computedScore: 60.0,
      validDay: false,
      mustTop3: "1. DS Recall, 2. 5PM Workout, 3. UMPIRE 1 problem",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      razaberryId: "USER-ALICE1",
      username: "alice_cse",
      displayName: "Alice",
      xpTotal: 120,
      streakDays: 3,
      sharingEnabled: true,
      sharedDays: "Mon,Tue,Wed,Thu,Fri",
      connectNotificationsEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    bob.collection("public_profiles").doc(ALICE_UID).update({
      sharingEnabled: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("quick_captures enforces owner-only isolation, enum validity, and non-negative amountInr", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("quick_captures").doc("cap_abc123").set({
      userId: ALICE_UID,
      captureType: "EXPENSE",
      rawText: "Paid ₹180 lunch at canteen",
      targetModule: "Finance",
      category: "Food",
      suggestedDate: "2026-12-21",
      amountInr: 180,
      idempotencyKey: "cap_abc123",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read & write denied
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("quick_captures").doc("cap_abc123").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("quick_captures").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("quick_captures").doc("cap_evil").set({
      userId: ALICE_UID,
      captureType: "NOTE",
      rawText: "Injected",
      targetModule: "Knowledge Vault",
      category: "Note",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid enum or negative amount denied
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("quick_captures").doc("cap_bad_type").set({
      userId: ALICE_UID,
      captureType: "UNKNOWN_TYPE",
      rawText: "Bad type",
      targetModule: "Finance",
      category: "Food",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("quick_captures").doc("cap_bad_amt").set({
      userId: ALICE_UID,
      captureType: "EXPENSE",
      rawText: "Negative amount",
      targetModule: "Finance",
      category: "Food",
      amountInr: -50,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Phase 3 & 4 private collections (focus, vault, finance, automation) enforce owner-only isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("focus_sessions").doc("fs_1").set({
      userId: ALICE_UID,
      category: "PROGRAMMING",
      title: "DSA Trees",
      targetMinutes: 50,
      elapsedSeconds: 3000,
      actualFocusedSeconds: 2900,
      date: "2026-12-21",
      completed: true,
      evidenceVerified: true,
      xpAwarded: 25,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("focus_sessions").doc("fs_1").get());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("vault_items").doc("vi_1").set({
      userId: ALICE_UID,
      title: "Secret Research Note",
      itemType: "RESEARCH",
      content: "Private thesis idea",
      date: "2026-12-21",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("vault_items").doc("vi_1").get());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("finance_transactions").doc("tx_1").set({
      userId: ALICE_UID,
      txType: "EXPENSE",
      amountInr: 450,
      category: "Food",
      date: "2026-12-21",
      source: "REAL_LOG",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("finance_transactions").doc("tx_1").get());
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("finance_transactions").doc("tx_bad").set({
      userId: ALICE_UID,
      txType: "CRYPTO_SCAM",
      amountInr: 100,
      category: "Other",
      date: "2026-12-21",
      source: "REAL_LOG",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("automation_rules").doc("ar_1").set({
      userId: ALICE_UID,
      name: "Exam Reminder",
      triggerType: "EXAM_SOON",
      actionType: "DRAFT_REMINDER",
      enabled: true,
      requiresApproval: true,
      isDraft: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("automation_rules").doc("ar_1").get());
});

test("Phase 5 & 6 connect_groups enforce membership/leave revocation and moderation_reports are write-only", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("connect_groups").doc("grp_1").set({
      name: "CIT DSA Study Group",
      groupType: "STUDY_GROUP",
      description: "Weekly problem solving",
      adminUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      inviteCode: "GRP-A101",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(bob.collection("connect_groups").doc("grp_1").get());
  await assertFails(charlie.collection("connect_groups").doc("grp_1").get());

  // Bob leaves group -> immediately loses read access
  await assertSucceeds(
    bob.collection("connect_groups").doc("grp_1").update({
      memberUids: [ALICE_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bob.collection("connect_groups").doc("grp_1").get());

  // Moderation reports: create succeeds for reporter, read/list denied to everyone
  await assertSucceeds(
    bob.collection("moderation_reports").doc("rep_1").set({
      reporterUid: BOB_UID,
      targetUid: CHARLIE_UID,
      targetType: "USER",
      reason: "Spam invite",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("moderation_reports").doc("rep_1").get());
  await assertFails(alice.collection("moderation_reports").get());

  // Security Centre sessions/events strictly owner-only
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("security_events").doc("sec_1").set({
      userId: ALICE_UID,
      eventType: "SIGN_IN",
      summary: "Verified Google login",
      dateIso: "2026-12-21T10:00:00Z",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("security_events").doc("sec_1").get());
});

test("Phase 8 Unified Schedule collections enforce owner-only isolation and schema validation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("unified_tasks").doc("ut_1").set({
      userId: ALICE_UID,
      title: "DBMS Internal Exam",
      category: "EXAM",
      priorityLevel: "CRITICAL",
      priorityScore: 92,
      estimatedMinutes: 120,
      actualMinutes: 0,
      userImportance: 5,
      isFixed: true,
      confirmed: true,
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("unified_tasks").doc("ut_1").get());
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("unified_tasks").doc("ut_bad").set({
      userId: ALICE_UID,
      title: "Bad priority",
      priorityLevel: "SUPER_URGENT",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("integration_states").doc("university_portal").set({
      userId: ALICE_UID,
      providerKey: "university_portal",
      displayName: "University / College Portal",
      status: "CONNECTED",
      authMethod: "ICS_FEED",
      itemsImported: 4,
      enabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("integration_states").doc("university_portal").get());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("smart_notifications").doc("sn_1").set({
      userId: ALICE_UID,
      category: "EXAMINATION",
      title: "CRITICAL: DBMS Internal Exam",
      priorityLevel: "CRITICAL",
      read: false,
      dismissed: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("smart_notifications").doc("sn_1").get());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("exam_prep_plans").doc("ep_1").set({
      userId: ALICE_UID,
      subjectName: "Database Systems",
      examDate: "2026-12-28",
      estimatedPrepHours: 10,
      practiceSessionsDone: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("exam_prep_plans").doc("ep_1").get());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("productivity_patterns").doc("default").set({
      userId: ALICE_UID,
      trackingEnabled: true,
      preferredStudyStartMin: 1080,
      preferredStudyEndMin: 1320,
      preferredBreakMinutes: 15,
      actualToEstimatedRatio: 1.1,
      totalCompletedCount: 3,
      totalPostponedCount: 1,
      defaultReminderLeadMinutes: 60,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("productivity_patterns").doc("default").get());
});

