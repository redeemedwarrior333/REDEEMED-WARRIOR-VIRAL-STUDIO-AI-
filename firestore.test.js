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
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "godsredeemedwarrior@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

function validUserProfile(uid, overrides = {}) {
  const now = pastDate(3000);
  return {
    userId: uid,
    displayName: "Creator Alice",
    email: "alice@example.com",
    role: "CREATOR",
    subscriptionTier: "FREE",
    accountStatus: "ACTIVE",
    aiCreditsRemaining: 25,
    aiCreditsUsed: 0,
    totalAnalyses: 0,
    averageScore: 0,
    streakDays: 1,
    weeklyScores: [72, 78, 84],
    privacyShareAnalytics: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated requests are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("appConfig").doc("studio").get());
  await assertFails(unauth.collection("supportTickets").get());
  await assertFails(unauth.collection("telemetryLogs").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID))
  );
});

test("User profile create/update enforces RBAC, shadow-field blocking, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID))
  );

  // Reject self-assigned ADMIN role on create
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .set(validUserProfile(BOB_UID, { role: "ADMIN" }))
  );

  // Reject ghost/shadow field on create
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .set({ ...validUserProfile(BOB_UID), isVerified: true })
  );

  // Reject Bob reading or updating Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" })
  );

  // Alice can update safe profile & credit fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      aiCreditsRemaining: 23,
      aiCreditsUsed: 2,
      totalAnalyses: 1,
      averageScore: 86,
      updatedAt: pastDate(500),
    })
  );

  // Alice cannot escalate her own role
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: pastDate(500),
    })
  );

  // Alice cannot list all users
  await assertFails(aliceDb.collection("users").get());
});

test("Email spoofing test: unverified admin email is rejected, verified admin succeeds", async () => {
  const spoofedAdmin = testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();

  const verifiedAdmin = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const configPayload = {
    freePriceUsd: 0,
    proPriceUsd: 29.0,
    elitePriceUsd: 79.0,
    freeMonthlyCredits: 25,
    proMonthlyCredits: 250,
    eliteMonthlyCredits: 1000,
    primaryAiModel: "gemini-4-hydrogen",
    fallbackAiModel: "gemini-3.5-flash-lite",
    trendRadarEnabled: true,
    competitorIntelEnabled: true,
    coverPickerEnabled: true,
    videoComparisonEnabled: true,
    maintenanceMode: false,
    updatedAt: pastDate(1000),
  };

  // Spoofed email with email_verified=false MUST FAIL
  await assertFails(
    spoofedAdmin.collection("appConfig").doc("studio").set(configPayload)
  );

  // Verified admin succeeds
  await assertSucceeds(
    verifiedAdmin.collection("appConfig").doc("studio").set(configPayload)
  );

  // Signed-in creator can get appConfig/studio, cannot write or list
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("appConfig").doc("studio").get());
  await assertFails(
    aliceDb.collection("appConfig").doc("studio").update({ proPriceUsd: 0 })
  );
});

test("User subcollections (brandVoice, history, calendar, coachMessages) enforce strict ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(2000);

  // Brand Voice
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("brandVoice")
      .doc("profile")
      .set({
        brandName: "Redeemed Glow",
        businessDescription: "Faith-driven beauty & wellness studio",
        niche: "Beauty & Lifestyle",
        targetAudience: "Women founders 25-45",
        brandColors: "Hot Pink, Champagne Gold, Obsidian",
        toneOfVoice: "Bold, warm, empowering",
        signaturePhrases: "Rise and radiate",
        productsServices: "Coaching & courses",
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("brandVoice")
      .doc("profile")
      .get()
  );

  // History
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("history")
      .doc("hist_1")
      .set({
        type: "VIDEO_ANALYSIS",
        title: "Morning Routine Hook Test",
        summary: "Score 88/100",
        contentBody: "{\"overallScore\":88}",
        platform: "TikTok",
        score: 88,
        favorite: true,
        notes: "Re-shoot first 2s",
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("history").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("history").get()
  );

  // Reject @DocumentId `id` inside payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("history")
      .doc("hist_2")
      .set({
        id: "hist_2",
        type: "SCRIPT",
        title: "Bad ID Field",
        summary: "Test",
        contentBody: "Body",
        platform: "Instagram",
        score: 70,
        favorite: false,
        notes: "",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Calendar
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("calendar")
      .doc("cal_1")
      .set({
        dayLabel: "Day 1",
        scheduledDate: "2026-12-08",
        topic: "3 Hook Mistakes",
        hook: "Stop losing viewers in 1.5 seconds",
        script: "Scene 1...",
        caption: "Save this!",
        hashtags: "#creator #viral",
        platform: "TikTok",
        completed: false,
        reminderEnabled: true,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("calendar")
      .doc("cal_1")
      .update({
        completed: true,
        updatedAt: pastDate(500),
      })
  );

  // Coach Messages
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("coachMessages")
      .doc("msg_1")
      .set({
        sender: "USER",
        message: "How do I improve retention?",
        createdAt: now,
      })
  );
});

test("Support tickets and telemetry logs enforce user-scoped queries and admin visibility", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const verifiedAdmin = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const now = pastDate(2000);

  await assertSucceeds(
    aliceDb.collection("supportTickets").doc("tkt_1").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      subject: "Export question",
      message: "How do I export scripts?",
      status: "OPEN",
      adminReply: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Unfiltered list by creator must fail; filtered list succeeds
  await assertFails(aliceDb.collection("supportTickets").get());
  await assertSucceeds(
    aliceDb.collection("supportTickets").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(
    bobDb.collection("supportTickets").where("userId", "==", ALICE_UID).get()
  );

  // Creator cannot self-resolve ticket; admin can
  await assertFails(
    aliceDb.collection("supportTickets").doc("tkt_1").update({
      status: "RESOLVED",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    verifiedAdmin.collection("supportTickets").doc("tkt_1").update({
      status: "RESOLVED",
      adminReply: "Use Export button inside History!",
      updatedAt: pastDate(500),
    })
  );

  // Telemetry logs
  await assertSucceeds(
    aliceDb.collection("telemetryLogs").doc("log_1").set({
      userId: ALICE_UID,
      feature: "VIDEO_ANALYZER",
      modelUsed: "gemini-4-hydrogen",
      estimatedTokens: 1200,
      estimatedCostUsd: 0.0024,
      status: "SUCCESS",
      errorMessage: "",
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("telemetryLogs").get());
  await assertSucceeds(verifiedAdmin.collection("telemetryLogs").get());
});
