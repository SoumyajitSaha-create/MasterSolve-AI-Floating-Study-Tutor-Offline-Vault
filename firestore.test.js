const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_123";
const BOB_UID = "bob_student_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Aarav Sharma",
    streakCount: 5,
    lastStudyDay: "2026-11-26",
    todaySolvedCount: 4,
    totalSolvedCount: 42,
    examFocusList: ["JEE Main", "JEE Advanced"],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validQuestion(uid, ts) {
  return {
    userId: uid,
    subject: "Physics",
    chapter: "Rotational Motion",
    topic: "Rolling without slipping on an incline",
    examCategory: "JEE Advanced",
    difficulty: "TOUGH",
    targetTimeMinutes: 4,
    importanceLevel: "VERY_IMPORTANT",
    importanceReasoning: "Core mechanics concept tested almost every year in JEE.",
    questionSummary: "Find minimum coefficient of static friction for pure rolling.",
    finalAnswer: "\\mu_s \\ge \\frac{\\tan\\theta}{1 + mR^2/I}",
    solutionBody: "Step 1: Draw FBD along incline...",
    theorySummary: "Static friction provides torque without doing work in pure rolling.",
    formulasSummary: "a = g sin(theta) / (1 + I/(mR^2))",
    cheatRules: ["Check static vs kinetic friction", "Use I_cm carefully"],
    masteryStatus: "NEED_REVISION",
    repetitionStage: 0,
    nextReviewAtMillis: Date.now() + 86400000,
    mistakeTag: "Forgot moment of inertia factor",
    userNote: "Revise hollow vs solid sphere ratios",
    practiceCompletedMask: 0,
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

test("Unauthenticated users cannot read or write profiles or questions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("questions").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("questions").doc("q_1").set(validQuestion(ALICE_UID, ts))
  );
});

test("Owner can create, read, update, and delete own profile; shadow & future-timestamp writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Listing /users collection is denied
  await assertFails(aliceDb.collection("users").get());

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      streakCount: 6,
      todaySolvedCount: 5,
      totalSolvedCount: 43,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt cannot be modified
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      streakCount: 9,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner can create, list, update mastery/notes, and delete own questions; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("questions").doc("q_rot_1").set(validQuestion(ALICE_UID, created))
  );

  // Matches Kotlin query: collection("users").document(uid).collection("questions").get()
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("questions").get()
  );

  // Partial mastery/note update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("questions").doc("q_rot_1").update({
      masteryStatus: "MASTERED",
      repetitionStage: 2,
      practiceCompletedMask: 7,
      userNote: "Nailed the torque equation",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Extra @DocumentId 'id' field on create must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("questions").doc("q_rot_2").set({
      ...validQuestion(ALICE_UID, created),
      id: "q_rot_2",
    })
  );

  // Invalid importance enum must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("questions").doc("q_rot_3").set({
      ...validQuestion(ALICE_UID, created),
      importanceLevel: "SUPER_MEGA_IMPORTANT",
    })
  );

  // Bob cannot read, list, update, or delete Alice's questions
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("questions").doc("q_rot_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("questions").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("questions").doc("q_rot_1").update({
      masteryStatus: "NEED_REVISION",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("questions").doc("q_rot_1").delete());

  // Alice can delete her own question
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("questions").doc("q_rot_1").delete()
  );
});
