const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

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

function validDevicePayload(userId, now) {
  return {
    userId,
    deviceName: "Pixel 9 Pro",
    model: "Google Pixel 9 Pro",
    battery: 82,
    torchOn: false,
    volume: 65,
    lostMode: false,
    sirenActive: false,
    adminName: "Owner",
    adminPhone: "+919876543210",
    lostMessage: "Please contact owner",
    lat: 28.6139,
    lng: 77.2090,
    onlineStatus: "ONLINE",
    lastSeenAt: now,
    createdAt: now,
    updatedAt: now,
  };
}

function validCommandPayload(userId, targetDeviceId, action, now) {
  return {
    userId,
    targetDeviceId,
    action,
    message: "Call admin",
    adminName: "Owner",
    adminPhone: "+919876543210",
    status: "PENDING",
    resultText: "",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write devices or commands", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("devices").doc("dev_1")
      .set(validDevicePayload(ALICE_UID, now))
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("commands").doc("cmd_1")
      .set(validCommandPayload(ALICE_UID, "dev_1", "LOCK_DEVICE", now))
  );
});

test("Owner can register, list, and partially update device; rejects invalid fields and ghost keys", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const devRef = alice.collection("users").doc(ALICE_UID).collection("devices").doc("dev_1");

  await assertSucceeds(devRef.set(validDevicePayload(ALICE_UID, now)));
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertSucceeds(devRef.update({
    battery: 74,
    lostMode: true,
    onlineStatus: "LOST",
    lastSeenAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Cannot include ghost field or mutate createdAt
  await assertFails(devRef.update({
    createdAt: new Date(Date.now() - 500),
    updatedAt: new Date(Date.now() - 500),
  }));
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("devices").doc("dev_2")
      .set({ ...validDevicePayload(ALICE_UID, now), extraGhost: true })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("devices").doc("dev_3")
      .set({ ...validDevicePayload(ALICE_UID, now), id: "dev_3" })
  );
  // Future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("devices").doc("dev_4")
      .set(validDevicePayload(ALICE_UID, new Date(Date.now() + 60000)))
  );
});

test("Cross-user isolation blocks Bob from reading or commanding Alice's phone", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("devices").doc("dev_1")
      .set(validDevicePayload(ALICE_UID, now));
  });

  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("devices").doc("dev_1").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("commands").doc("cmd_hack")
      .set(validCommandPayload(ALICE_UID, "dev_1", "FACTORY_RESET", now))
  );
});

test("Owner command lifecycle enforces PENDING creation and terminal state locking", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const cmdRef = alice.collection("users").doc(ALICE_UID).collection("commands").doc("cmd_1");

  // Must start PENDING
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("commands").doc("cmd_bad")
      .set({ ...validCommandPayload(ALICE_UID, "dev_1", "LOCK_DEVICE", now), status: "EXECUTED" })
  );

  await assertSucceeds(cmdRef.set(validCommandPayload(ALICE_UID, "dev_1", "LOST_MODE_ON", now)));
  await assertSucceeds(
    cmdRef.update({
      status: "EXECUTED",
      resultText: "Lost Mode popup activated",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Terminal state cannot be overwritten again
  await assertFails(
    cmdRef.update({
      status: "PENDING",
      resultText: "Replay attempt",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
