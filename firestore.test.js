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

test("Unauthenticated user: cannot read or write settings or readings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("readings").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("readings")
      .doc("r1")
      .set({
        userId: ALICE_UID,
        valueMgDl: 105,
        context: "FASTING",
        recordedAt: new Date(Date.now() - 1000),
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Authenticated owner: can create, update, query, and delete glucose readings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const readingsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("readings");

  // Create without optional note (mirrors .filterValues { it != null })
  await assertSucceeds(
    readingsCol.doc("reading_1").set({
      userId: ALICE_UID,
      valueMgDl: 98,
      context: "FASTING",
      recordedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create with optional note
  await assertSucceeds(
    readingsCol.doc("reading_2").set({
      userId: ALICE_UID,
      valueMgDl: 142,
      context: "AFTER_MEAL",
      note: "Oatmeal and berries",
      recordedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Query list aligned with Kotlin repository
  await assertSucceeds(readingsCol.orderBy("recordedAt", "desc").get());

  // Partial update on mutable fields
  await assertSucceeds(
    readingsCol.doc("reading_1").update({
      valueMgDl: 102,
      note: "Morning walk",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete own reading
  await assertSucceeds(readingsCol.doc("reading_2").delete());
});

test("Security bounds: reject ghost fields, @DocumentId id key, invalid ranges, and immutable mutation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const readingsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("readings");

  await assertSucceeds(
    readingsCol.doc("reading_1").set({
      userId: ALICE_UID,
      valueMgDl: 110,
      context: "BEFORE_MEAL",
      recordedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject 'id' field in document body
  await assertFails(
    readingsCol.doc("reading_bad_id").set({
      id: "reading_bad_id",
      userId: ALICE_UID,
      valueMgDl: 110,
      context: "FASTING",
      recordedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ghost field
  await assertFails(
    readingsCol.doc("reading_ghost").set({
      userId: ALICE_UID,
      valueMgDl: 110,
      context: "FASTING",
      isAdmin: true,
      recordedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject out-of-range blood sugar
  await assertFails(
    readingsCol.doc("reading_low").set({
      userId: ALICE_UID,
      valueMgDl: 5,
      context: "FASTING",
      recordedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    readingsCol.doc("reading_high").set({
      userId: ALICE_UID,
      valueMgDl: 1200,
      context: "AFTER_MEAL",
      recordedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject invalid context enum
  await assertFails(
    readingsCol.doc("reading_ctx").set({
      userId: ALICE_UID,
      valueMgDl: 115,
      context: "SNACK",
      recordedAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject tampered future createdAt
  await assertFails(
    readingsCol.doc("reading_future").set({
      userId: ALICE_UID,
      valueMgDl: 115,
      context: "RANDOM",
      recordedAt: now,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    readingsCol.doc("reading_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("User settings: owner can create and update valid target ranges; invalid bounds fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const settingsRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    settingsRef.set({
      userId: ALICE_UID,
      preferredUnit: "MG_DL",
      targetLowMgDl: 70,
      targetHighMgDl: 180,
      fastingTargetHighMgDl: 100,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    settingsRef.update({
      preferredUnit: "MMOL_L",
      targetLowMgDl: 75,
      targetHighMgDl: 165,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject inverted targets (high <= low)
  await assertFails(
    settingsRef.update({
      targetLowMgDl: 150,
      targetHighMgDl: 140,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's settings or readings", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const now = new Date(Date.now() - 5000);
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      preferredUnit: "MG_DL",
      targetLowMgDl: 70,
      targetHighMgDl: 180,
      fastingTargetHighMgDl: 100,
      createdAt: now,
      updatedAt: now,
    });
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("readings")
      .doc("alice_r1")
      .set({
        userId: ALICE_UID,
        valueMgDl: 104,
        context: "FASTING",
        recordedAt: now,
        createdAt: now,
        updatedAt: now,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("readings").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("readings")
      .doc("alice_r1")
      .update({ valueMgDl: 999 })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("readings")
      .doc("bob_spoof")
      .set({
        userId: ALICE_UID,
        valueMgDl: 100,
        context: "FASTING",
        recordedAt: new Date(Date.now() - 1000),
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});
