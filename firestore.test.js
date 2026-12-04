const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Alice Sentinel",
    email: "alice@example.com",
    points: 120,
    lifetimePoints: 250,
    streakDays: 3,
    streakFreezes: 1,
    claimedMilestoneDays: ["3"],
    lastCheckupDate: "2026-12-02",
    activeThemeId: "obsidian_sentinel",
    unlockedThemeIds: ["obsidian_sentinel"],
    unlockedBadgeIds: ["first_shield"],
    completedCheckupIdsToday: ["screen_lock", "biometrics"],
    readArticleIds: ["art_1"],
    quizCompletedArticleIds: ["art_1"],
    totalCheckupsCompleted: 5,
    totalArticlesRead: 1,
    proUnlocked: false,
    proProductId: "",
    rankCardStyleId: "classic",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLeaderboardEntry(uid, ts) {
  return {
    userId: uid,
    displayName: "Alice Sentinel",
    avatarInitials: "AS",
    lifetimePoints: 250,
    streakDays: 3,
    checkupsCompleted: 5,
    articlesRead: 1,
    badgeCount: 1,
    rankTier: "Guardian",
    featuredBadgeId: "first_shield",
    publicVisible: true,
    proSupporter: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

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

test("Unauthenticated user: cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("leaderboard").where("publicVisible", "==", true).get());
  await assertFails(unauthDb.collection("leaderboard").doc(ALICE_UID).set(validLeaderboardEntry(ALICE_UID, ts)));
});

test("Owner: valid UserProfile create, partial update with streakFreezes/quizzes, and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, created))
  );

  // Partial update mirroring CheckupRepository + quiz mastery + Pro activation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      points: 185,
      lifetimePoints: 315,
      streakFreezes: 3,
      claimedMilestoneDays: ["3", "7"],
      quizCompletedArticleIds: ["art_1", "art_2"],
      completedCheckupIdsToday: ["screen_lock", "biometrics", "app_updates"],
      totalCheckupsCompleted: 6,
      proUnlocked: true,
      proProductId: "shieldpulse_pro_lifetime",
      rankCardStyleId: "gold_apex",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid rankCardStyleId
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      rankCardStyleId: "neon_hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject streakFreezes > 3
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      streakFreezes: 4,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      points: 200,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice private profile, redemptions, or checkup_logs", async () => {
  const ts = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, ts));
    await db.collection("users").doc(ALICE_UID).collection("redemptions").doc("red_1").set({
      userId: ALICE_UID,
      rewardId: "streak_freeze_shield",
      title: "Streak Freeze Shield",
      partnerName: "ShieldPulse Studio",
      category: "STREAK_PERK",
      promoCode: "FREEZE-ARMED",
      pointsSpent: 120,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ points: 9999, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("redemptions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("checkup_logs").get());
});

test("Owner: subcollections redemptions (including STREAK_PERK) and checkup_logs succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("redemptions").doc("red_1").set({
      userId: ALICE_UID,
      rewardId: "streak_freeze_shield",
      title: "Streak Freeze Shield",
      partnerName: "ShieldPulse Studio",
      category: "STREAK_PERK",
      promoCode: "SHIELD-ARMED-421",
      pointsSpent: 120,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("redemptions").get()
  );

  // Reject @DocumentId 'id' inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("redemptions").doc("red_2").set({
      id: "red_2",
      userId: ALICE_UID,
      rewardId: "bitwarden_20",
      title: "20% Off Bitwarden Premium",
      partnerName: "Bitwarden",
      category: "COUPON",
      promoCode: "BW-SHIELD-20",
      pointsSpent: 150,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("checkup_logs").doc("2026-12-02").set({
      userId: ALICE_UID,
      dateKey: "2026-12-02",
      completedIds: ["screen_lock", "biometrics"],
      pointsEarned: 50,
      allCompleted: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_checkups").doc("cust_1").set({
      userId: ALICE_UID,
      title: "Check Home Router Firmware",
      note: "Verify automatic security updates",
      category: "Network",
      lastCompletedDate: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_checkups").doc("cust_1").update({
      lastCompletedDate: "2026-12-02",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Leaderboard: owner writes, signed-in users query publicVisible == true, unfiltered query fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set(validLeaderboardEntry(ALICE_UID, ts))
  );

  await assertSucceeds(
    bobDb.collection("leaderboard").where("publicVisible", "==", true).get()
  );
  await assertFails(bobDb.collection("leaderboard").get());
  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).update({
      lifetimePoints: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
