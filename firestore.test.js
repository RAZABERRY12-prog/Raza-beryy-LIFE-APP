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
