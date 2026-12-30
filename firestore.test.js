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

test("Unauthenticated user cannot read or write any DENO collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set({
      userId: ALICE_UID,
      title: "Bad task",
      details: "",
      dueLabel: "",
      completed: false,
      priority: "NORMAL",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can CRUD profile, tasks, notes, memories, messages, devices, and activity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Vedant",
      preferredLanguage: "ENGLISH",
      addressAs: "Sir",
      responseLength: "BALANCED",
      autoSpeak: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "HINGLISH",
      updatedAt: updated,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Prepare briefing",
      details: "Morning deck",
      dueLabel: "Tomorrow 9 AM",
      completed: false,
      priority: "HIGH",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      completed: true,
      updatedAt: updated,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Project DENO",
      content: "Voice + Windows bridge architecture",
      category: "Engineering",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      memoryKey: "Preferred editor",
      memoryValue: "Visual Studio Code",
      category: "Preferences",
      enabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "USER",
      content: "Hello Deno",
      provider: "Firebase AI Logic",
      model: "gemini-4-hydrogen",
      latencyMs: 420,
      sources: ["https://example.com"],
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_1").set({
      userId: ALICE_UID,
      name: "Workstation",
      deviceType: "WINDOWS_LAPTOP",
      hostAddress: "192.168.1.42",
      port: 8765,
      macAddress: "AA:BB:CC:DD:EE:FF",
      capabilities: ["volume", "apps", "telemetry"],
      useTls: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity").doc("act_1").set({
      userId: ALICE_UID,
      action: "Toggle Flashlight",
      targetDevice: "Android Phone",
      status: "SUCCESS",
      detail: "Torch enabled",
      createdAt: created,
    })
  );
});

test("Cross-user access, ghost fields, future timestamps, and immutable mutations are denied", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("notes").doc("bob_note").set({
      userId: BOB_UID,
      title: "Private",
      content: "Secret",
      category: "Personal",
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").doc("bob_note").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").get());

  // Ghost field / @DocumentId injection rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("n_bad").set({
      id: "n_bad",
      userId: ALICE_UID,
      title: "Bad",
      content: "Has id key",
      category: "General",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("n_future").set({
      userId: ALICE_UID,
      title: "Future",
      content: "Bad clock",
      category: "General",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("n_imm").set({
      userId: ALICE_UID,
      title: "Original",
      content: "Body",
      category: "General",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("n_imm").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
