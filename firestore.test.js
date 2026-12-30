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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("profiles").doc("p1").set({
      userId: ALICE_UID,
      profileName: "Hack",
      gameTitle: "Game",
      cameraSensitivity: 100,
      adsSensitivity: 80,
      scope2xSensitivity: 55,
      scope4xSensitivity: 35,
      scope8xSensitivity: 18,
      gyroSensitivity: 180,
      gyroEnabled: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create and read own user doc, sessions, profiles, and snapshots", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "MT Player",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      userId: ALICE_UID,
      gameName: "FPS Arena",
      packageName: "com.fps.arena",
      durationMs: 120000,
      avgLatencyMs: 32.5,
      maxLatencyMs: 55.0,
      packetLossPercent: 0.0,
      maxTempCelsius: 39.2,
      refreshRateHz: 120,
      gyroAvailable: true,
      endpointLabel: "Cloudflare DNS (1.1.1.1)",
      status: "COMPLETED",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("sessions").get());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("profiles").doc("prof_1").set({
      userId: ALICE_UID,
      profileName: "Ranked Gyro",
      gameTitle: "Shooter",
      cameraSensitivity: 100,
      adsSensitivity: 80,
      scope2xSensitivity: 55,
      scope4xSensitivity: 35,
      scope8xSensitivity: 18,
      gyroSensitivity: 210,
      gyroEnabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("device_snapshots").doc("dev_1").set({
      userId: ALICE_UID,
      manufacturer: "HONOR",
      model: "X9b",
      androidVersion: "14",
      sdkInt: 34,
      totalRamBytes: 12884901888,
      resolution: "1200 x 2652 px",
      maxRefreshRateHz: 120,
      gyroAvailable: true,
      sensorCount: 6,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Cross-user reads and writes are strictly denied", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("sessions").doc("b1").set({
      userId: BOB_UID,
      gameName: "Bob Game",
      packageName: "com.bob.game",
      durationMs: 60000,
      refreshRateHz: 90,
      gyroAvailable: false,
      status: "COMPLETED",
      createdAt: past,
      updatedAt: past,
    });
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.collection("users").doc(BOB_UID).collection("sessions").doc("b1").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("sessions").get());
  await assertFails(alice.collection("users").doc(BOB_UID).collection("sessions").doc("b1").delete());
});

test("Shadow fields, @DocumentId id key, future timestamps, and terminal session edits are rejected", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const future = new Date(Date.now() + 60000);

  // Reject ghost field
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "MT",
      isAdmin: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject redundant id field when Kotlin uses @DocumentId
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("profiles").doc("p2").set({
      id: "p2",
      userId: ALICE_UID,
      profileName: "Bad ID",
      gameTitle: "Game",
      cameraSensitivity: 100,
      adsSensitivity: 80,
      scope2xSensitivity: 55,
      scope4xSensitivity: 35,
      scope8xSensitivity: 18,
      gyroSensitivity: 180,
      gyroEnabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Future User",
      createdAt: future,
      updatedAt: future,
    })
  );

  // Create COMPLETED session then ensure update is blocked by terminal lock
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("sessions").doc("done_1").set({
      userId: ALICE_UID,
      gameName: "Done Game",
      packageName: "com.done.game",
      durationMs: 30000,
      refreshRateHz: 120,
      gyroAvailable: true,
      status: "COMPLETED",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("sessions").doc("done_1").update({
      gameName: "Tampered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
