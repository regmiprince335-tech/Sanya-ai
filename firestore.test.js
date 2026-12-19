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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write Sanya messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/messages`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/messages`).doc("msg_1").set({
      userId: ALICE_UID,
      role: "USER",
      text: "Hello Sanya",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, list, update, and delete messages matching Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const msgRef = aliceDb.collection(`users/${ALICE_UID}/messages`).doc("msg_1");

  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      role: "ASSISTANT",
      text: "Prince and chahat boss created me!",
      modeLabel: "Smart",
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/messages`).orderBy("createdAt", "asc").get()
  );

  await assertSucceeds(
    msgRef.update({
      text: "Updated reply text",
      modeLabel: "Search",
    })
  );

  // Reject ghost field / @DocumentId id injection
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/messages`).doc("msg_2").set({
      id: "msg_2",
      userId: ALICE_UID,
      role: "USER",
      text: "Bad payload",
      createdAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/messages`).doc("msg_3").set({
      userId: ALICE_UID,
      role: "USER",
      text: "Future message",
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid role enum casing
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/messages`).doc("msg_4").set({
      userId: ALICE_UID,
      role: "assistant",
      text: "Wrong enum",
      createdAt: created,
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    msgRef.update({
      createdAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(msgRef.delete());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/messages`).doc("msg_a").set({
      userId: ALICE_UID,
      role: "USER",
      text: "Private thought",
      createdAt: new Date(Date.now() - 2000),
    })
  );

  await assertFails(bobDb.collection(`users/${ALICE_UID}/messages`).doc("msg_a").get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/messages`).get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/messages`).doc("msg_a").delete()
  );
});

test("Owner can save and update Neural Pulse high score; invalid scores rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const scoreRef = aliceDb.collection(`users/${ALICE_UID}/gameStats`).doc("neural_pulse");

  await assertSucceeds(
    scoreRef.set({
      userId: ALICE_UID,
      bestScore: 140,
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  await assertSucceeds(
    scoreRef.update({
      bestScore: 280,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    scoreRef.update({
      bestScore: -5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/gameStats`).doc("neural_pulse").get()
  );
});
