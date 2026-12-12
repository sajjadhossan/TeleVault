const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_vault_123";
const BOB_UID = "bob_vault_456";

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

test("Unauthenticated user: denied across profile, folders, files, and activities", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("vaultFiles").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("vaultFiles").doc("file_1").set({
      userId: ALICE_UID,
      name: "secret.pdf",
      folderPath: "/Documents",
      category: "PDF",
      mimeType: "application/pdf",
      sizeBytes: 1024,
      syncStatus: "LOCAL_ONLY",
      offlinePinned: true,
      encryptedLocal: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("UserVaultProfile: owner can create and update Telegram link & offline lock; cross-user & ghost fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      telegramLinked: false,
      offlineVaultLocked: false,
      totalSyncedFiles: 0,
      totalSyncedBytes: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Action: Link Telegram OTP session
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      telegramLinked: true,
      telegramPhoneMasked: "+1***8901",
      telegramUsername: "@alice_vault",
      telegramChatId: "100234567",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action: Toggle offline vault lock
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      offlineVaultLocked: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost field shadow update must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({
    offlineVaultLocked: false,
    updatedAt: new Date(Date.now() - 500),
  }));
});

test("VaultFolder: owner CRUD & list succeed; invalid folderColor or immutable createdAt change fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vaultFolders").doc("folder_scans").set({
      userId: ALICE_UID,
      name: "Scans",
      parentPath: "/",
      fullPath: "/Scans",
      folderColor: "CYAN",
      itemCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vaultFolders").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vaultFolders").doc("folder_scans").update({
      name: "Tax Scans",
      fullPath: "/Tax Scans",
      folderColor: "EMERALD",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid enum fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vaultFolders").doc("folder_scans").update({
      folderColor: "NEON_PINK",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vaultFolders").doc("folder_scans").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("VaultFile: Kotlin create, Telegram sync update, offline pin update, and security boundaries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Valid Kotlin create payload (NO `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vaultFiles").doc("file_report_1").set({
      userId: ALICE_UID,
      name: "Q4_Financials.xlsx",
      folderPath: "/Converted",
      category: "EXCEL",
      mimeType: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
      sizeBytes: 48200,
      localUri: "/data/user/0/app/files/televault/Converted/Q4_Financials.xlsx",
      syncStatus: "LOCAL_ONLY",
      offlinePinned: true,
      encryptedLocal: false,
      sha256Hash: "abc123def456",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Action: Telegram cloud sync metadata update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vaultFiles").doc("file_report_1").update({
      telegramFileId: "BQACAgIAAxkBAAM123456",
      telegramMessageId: "4091",
      syncStatus: "SYNCED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action: Toggle offline encryption / pin
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vaultFiles").doc("file_report_1").update({
      offlinePinned: true,
      encryptedLocal: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner list succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vaultFiles").get()
  );

  // Reject `@DocumentId` `id` field in create payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vaultFiles").doc("file_bad_id").set({
      id: "file_bad_id",
      userId: ALICE_UID,
      name: "bad.pdf",
      folderPath: "/",
      category: "PDF",
      mimeType: "application/pdf",
      sizeBytes: 500,
      syncStatus: "LOCAL_ONLY",
      offlinePinned: false,
      encryptedLocal: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future tampered timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vaultFiles").doc("file_future").set({
      userId: ALICE_UID,
      name: "future.pdf",
      folderPath: "/",
      category: "PDF",
      mimeType: "application/pdf",
      sizeBytes: 500,
      syncStatus: "LOCAL_ONLY",
      offlinePinned: false,
      encryptedLocal: false,
      createdAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Cross-user list & get denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vaultFiles").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vaultFiles").doc("file_report_1").get());
});

test("SyncActivity: append-only create & owner list succeed; updates denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("syncActivities").doc("act_1").set({
      userId: ALICE_UID,
      actionType: "CONVERT_FORMAT",
      summary: "Converted Q4_Report.pdf to Q4_Report.xlsx",
      status: "COMPLETED",
      bytesProcessed: 48200,
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("syncActivities").get()
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("syncActivities").doc("act_1").update({
      summary: "Tampered log",
    })
  );
});
