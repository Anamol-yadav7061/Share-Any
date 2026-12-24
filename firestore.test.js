const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_shareany_1";
const BOB_UID = "bob_shareany_2";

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

test("Unauthenticated users cannot read or write any Share Any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("transfers").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("clips").doc("clip_1").set({
      userId: ALICE_UID,
      content: "hello",
      kind: "TEXT",
      favorite: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can manage profile, transfers, clips, and shares; cross-user denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      deviceName: "Pixel-9",
      themeMode: "DARK",
      defaultExpiryMinutes: 60,
      defaultDownloadLimit: 10,
      createdAt: created,
      updatedAt: created,
    })
  );

  // User list enumeration is blocked
  await assertFails(alice.collection("users").get());
  // Bob cannot read Alice profile
  await assertFails(bob.collection("users").doc(ALICE_UID).get());

  // Valid transfer creation (no `id` field!)
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("transfers").doc("tx_1").set({
      userId: ALICE_UID,
      fileName: "report.pdf",
      fileSize: 204800,
      mimeType: "application/pdf",
      category: "PDF",
      mode: "OFFLINE_HTTP",
      direction: "SENT",
      status: "COMPLETED",
      sha256: "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
      peerDeviceName: "MacBook-Air",
      downloadCount: 1,
      downloadLimit: 5,
      passwordProtected: false,
      favorite: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject ghost `id` field on create
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("transfers").doc("tx_ghost").set({
      id: "tx_ghost",
      userId: ALICE_UID,
      fileName: "bad.pdf",
      fileSize: 10,
      mimeType: "application/pdf",
      category: "PDF",
      mode: "OFFLINE_HTTP",
      direction: "SENT",
      status: "COMPLETED",
      downloadCount: 0,
      downloadLimit: 0,
      passwordProtected: false,
      favorite: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial favorite update allowed
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("transfers").doc("tx_1").update({
      favorite: true,
      updatedAt: updated,
    })
  );

  // Immutable createdAt mutation blocked
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("transfers").doc("tx_1").update({
      favorite: false,
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("clips").doc("clip_future").set({
      userId: ALICE_UID,
      content: "tampered time",
      kind: "TEXT",
      favorite: false,
      createdAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Valid clip & share creation and Bob denied
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("clips").doc("clip_1").set({
      userId: ALICE_UID,
      title: "Meeting link",
      content: "https://example.org/notes",
      kind: "LINK",
      favorite: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("shares").doc("share_1").set({
      userId: ALICE_UID,
      shareCode: "SA8492K1",
      summaryName: "photos.zip",
      totalSize: 1024000,
      itemCount: 3,
      expiresAtMillis: Date.now() + 3600000,
      downloadLimit: 10,
      downloadCount: 0,
      passwordProtected: true,
      passwordHash: "abc123def456",
      storageMode: "LOCAL_LAN",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("transfers").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("transfers").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("clips").doc("clip_1").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("shares").doc("share_1").delete());
});
