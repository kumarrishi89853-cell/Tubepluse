const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_123";
const BOB_UID = "bob_creator_456";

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

test("Unauthenticated user: cannot read or write any creator data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("videoPlans").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("videoPlans").doc("plan_1").set({
      userId: ALICE_UID,
      title: "Unauthorized Video",
      format: "LONG_FORM",
      stage: "IDEA",
      hook: "Wait until you see this",
      thumbnailConcept: "Split screen red arrow",
      seoTags: ["tech", "youtube"],
      seoDescription: "Description",
      estimatedCtrScore: 85,
      checklistDone: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("ChannelProfile: owner can create and update, cross-user and ghost-field writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      channelName: "TechCraft Daily",
      niche: "Android & AI Tutorials",
      targetAudience: "Indie developers and creators",
      subscriberGoal: 10000,
      currentSubscribers: 1250,
      weeklyUploadTarget: 2,
      primaryChallenge: "Click-Through Rate",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      currentSubscribers: 1400,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field injection fails
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      channelName: "Bob Channel",
      niche: "Gaming",
      targetAudience: "Gamers",
      subscriberGoal: 5000,
      currentSubscribers: 100,
      weeklyUploadTarget: 3,
      primaryChallenge: "Consistency",
      isVerified: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user read/write fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      channelName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("VideoPlan: owner create, partial update, list, delete succeed; invalid payloads and cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Valid create without @DocumentId 'id' field
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("videoPlans").doc("plan_1").set({
      userId: ALICE_UID,
      title: "I Built an AI Studio in 24 Hours",
      format: "LONG_FORM",
      stage: "IDEA",
      hook: "Most creators spend 6 hours writing titles—here is a 30-second workflow.",
      thumbnailConcept: "Shocked expression + glowing analytics arrow + text: 30 SEC CTR",
      seoTags: ["youtube growth", "ai workflow", "ctr tips"],
      seoDescription: "Full breakdown of how to optimize your channel workflow.",
      estimatedCtrScore: 89,
      checklistDone: 2,
      notes: "Mention retention spike at 0:45",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid list query on user subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("videoPlans").get()
  );

  // Valid stage progression update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("videoPlans").doc("plan_1").update({
      stage: "SCRIPTING",
      checklistDone: 4,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject extra @DocumentId 'id' key on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("videoPlans").doc("plan_2").set({
      id: "plan_2",
      userId: ALICE_UID,
      title: "Bad ID Field",
      format: "SHORTS",
      stage: "IDEA",
      hook: "",
      thumbnailConcept: "",
      seoTags: [],
      seoDescription: "",
      estimatedCtrScore: 70,
      checklistDone: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("videoPlans").doc("plan_3").set({
      userId: ALICE_UID,
      title: "Future Plan",
      format: "SHORTS",
      stage: "IDEA",
      hook: "",
      thumbnailConcept: "",
      seoTags: [],
      seoDescription: "",
      estimatedCtrScore: 70,
      checklistDone: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user list/get/update/delete denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("videoPlans").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("videoPlans").doc("plan_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("videoPlans").doc("plan_1").delete()
  );

  // Owner delete succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("videoPlans").doc("plan_1").delete()
  );
});

test("GrowthTask: owner create, toggle completion, list, and delete succeed; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("growthTasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "A/B test 3 thumbnail variations on latest upload",
      category: "CTR",
      impact: "HIGH",
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("growthTasks").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("growthTasks").doc("task_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("growthTasks").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("growthTasks").doc("task_1").update({
      completed: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("growthTasks").doc("task_1").delete()
  );
});
