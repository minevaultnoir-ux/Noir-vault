const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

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

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("items").get());
  await assertFails(unauthDb.collection("sharedVaults").get());
  await assertFails(unauthDb.collection("sharedVaultInvites").get());
  await assertFails(unauthDb.collection("secureShares").get());
  await assertFails(unauthDb.collection("emergencyGrants").get());
  await assertFails(unauthDb.collection("userDirectory").doc("abc123").get());
});

test("UserDirectory allows get-by-hash and owner writes, forbids listing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("userDirectory").doc("hash_alice_email").set({
      uid: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      ecdhPublicKey: "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtestkey",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Listing directory is forbidden to prevent email scraping
  await assertFails(bobDb.collection("userDirectory").get());
  // Get by exact email hash succeeds for signed-in user
  await assertSucceeds(bobDb.collection("userDirectory").doc("hash_alice_email").get());
  // Bob cannot overwrite Alice's directory entry
  await assertFails(
    bobDb.collection("userDirectory").doc("hash_alice_email").update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );
});

test("Per-user root config, personal vaults, encrypted items, tags, deleteHistory, logs, sessions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      kdfSalt: "salt_base64_1234",
      kdfIterations: 120000,
      wrappedDek: "wrapped_dek_ciphertext_1234",
      wrappedDekIv: "iv_base64_1234",
      verifierHash: "verifier_hash_123456",
      ecdhPublicKey: "pub_key_base64_123456",
      encryptedEcdhPrivateKey: "enc_priv_key_123456",
      ecdhPrivateKeyIv: "priv_iv_1234",
      autoSync: true,
      trashRetentionDays: 30,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("items").get());

  // Personal Vault CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vaults").doc("vault_personal").set({
      userId: ALICE_UID,
      name: "Personal Vault",
      iconName: "shield",
      accentHex: "#D4AF37",
      wrappedVaultKey: "wrapped_vk_ciphertext",
      vaultKeyIv: "vk_iv_1234",
      locked: false,
      defaultVault: true,
      sortOrder: 0,
      version: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Encrypted Item CRUD (no @DocumentId id key, no ghost fields)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("items").doc("item_1").set({
      userId: ALICE_UID,
      vaultId: "vault_personal",
      category: "PASSWORDS_LOGINS",
      encryptedPayload: "ciphertext_base64_blob_1234",
      payloadIv: "item_iv_1234",
      favorite: true,
      trashed: false,
      version: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("items").doc("item_bad").set({
      id: "item_bad",
      userId: ALICE_UID,
      vaultId: "vault_personal",
      category: "PASSWORDS_LOGINS",
      encryptedPayload: "ciphertext_base64_blob_1234",
      payloadIv: "item_iv_1234",
      favorite: false,
      trashed: false,
      version: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("items").doc("item_1").update({
      favorite: false,
      version: 2,
      updatedAt: pastDate(1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("items").doc("item_1").update({
      favorite: true,
      updatedAt: new Date(Date.now() + 120000),
    })
  );

  // Tags, DeleteHistory, ActivityLogs, Sessions
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tags").doc("tag_work").set({
      userId: ALICE_UID,
      name: "Work",
      colorHex: "#4C8DFF",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("deleteHistory").doc("hist_1").set({
      userId: ALICE_UID,
      itemName: "GitHub",
      category: "PASSWORDS_LOGINS",
      deletionType: "TRASHED",
      deletedAtEpochMs: Date.now() - 2000,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activityLogs").doc("log_1").set({
      userId: ALICE_UID,
      eventType: "AUTH_SUCCESS",
      summary: "Vault unlocked via Master Password",
      deviceName: "Pixel 9 Pro",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      userId: ALICE_UID,
      deviceName: "Pixel 9 Pro",
      deviceModel: "Pixel 9 Pro",
      osVersion: "Android 16",
      active: true,
      lastActiveAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Shared vaults, members, invites, items, and permissions enforce membership & role bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("sharedVaults").doc("sv_team").set({
      name: "Engineering Vault",
      iconName: "group",
      accentHex: "#2FD388",
      ownerUid: ALICE_UID,
      adminUids: [],
      memberUids: [ALICE_UID],
      memberCount: 1,
      maxMembers: 10,
      keyVersion: 1,
      version: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unfiltered list on sharedVaults rejected
  await assertFails(aliceDb.collection("sharedVaults").get());
  // Filtered list for member succeeds; non-member Charlie gets empty or denied
  await assertSucceeds(
    aliceDb.collection("sharedVaults").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(charlieDb.collection("sharedVaults").doc("sv_team").get());

  // Owner member doc
  await assertSucceeds(
    aliceDb.collection("sharedVaults").doc("sv_team").collection("members").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      role: "OWNER",
      wrappedVaultKey: "wrapped_svk_alice",
      keyWrapIv: "svk_iv_alice",
      senderPublicKey: "alice_pub_key_base64",
      keyVersion: 1,
      canView: true,
      canEdit: true,
      canCopy: true,
      canShare: true,
      canDelete: true,
      canDownload: true,
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invite Bob
  await assertSucceeds(
    aliceDb.collection("sharedVaultInvites").doc("inv_bob").set({
      vaultId: "sv_team",
      vaultName: "Engineering Vault",
      inviterUid: ALICE_UID,
      inviterEmail: "alice@example.com",
      inviteeUid: BOB_UID,
      inviteeEmail: "bob@example.com",
      role: "MEMBER",
      wrappedVaultKey: "wrapped_svk_bob_ciphertext_1234",
      keyWrapIv: "svk_iv_bob_1234",
      senderPublicKey: "alice_pub_key_base64_1234",
      keyVersion: 1,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Charlie cannot read Bob's invite
  await assertFails(charlieDb.collection("sharedVaultInvites").doc("inv_bob").get());

  // Bob accepts invite
  await assertSucceeds(
    bobDb.collection("sharedVaultInvites").doc("inv_bob").update({
      status: "ACCEPTED",
      updatedAt: pastDate(1000),
    })
  );

  // Add Bob to sharedVault and verify shared item permissions
  await assertSucceeds(
    aliceDb.collection("sharedVaults").doc("sv_team").update({
      memberUids: [ALICE_UID, BOB_UID],
      memberCount: 2,
      updatedAt: pastDate(900),
    })
  );
  await assertSucceeds(
    bobDb.collection("sharedVaults").doc("sv_team").collection("items").doc("sv_item_1").set({
      vaultId: "sv_team",
      category: "PASSWORDS_LOGINS",
      encryptedPayload: "shared_item_ciphertext_12345",
      payloadIv: "shared_item_iv_1234",
      keyVersion: 1,
      version: 1,
      createdByUid: BOB_UID,
      updatedByUid: BOB_UID,
      ownerUid: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      editableUids: [ALICE_UID, BOB_UID],
      deletableUids: [ALICE_UID],
      trashed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("sharedVaults").doc("sv_team").collection("items").doc("sv_item_1").delete()
  );
  await assertFails(
    charlieDb.collection("sharedVaults").doc("sv_team").collection("items").doc("sv_item_1").get()
  );
});

test("Secure shares & emergency grants enforce ownership, recipients, and waiting-period states", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("secureShares").doc("share_1").set({
      ownerUid: ALICE_UID,
      ownerEmail: "alice@example.com",
      recipientUid: BOB_UID,
      recipientEmail: "bob@example.com",
      title: "AWS Root Credentials",
      itemCount: 1,
      encryptedBundle: "encrypted_bundle_ciphertext",
      bundleIv: "bundle_iv_1234",
      wrappedShareKey: "wrapped_share_key_bob",
      shareKeyIv: "share_iv_1234",
      senderPublicKey: "alice_pub_key_base64",
      viewOnly: false,
      allowCopy: true,
      allowDownload: false,
      includeAttachments: false,
      passwordProtected: false,
      oneTime: true,
      accessCount: 0,
      maxAccessCount: 1,
      expiresAtEpochMs: Date.now() + 86400000,
      revoked: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(bobDb.collection("secureShares").doc("share_1").get());
  await assertFails(charlieDb.collection("secureShares").doc("share_1").get());

  // Emergency Grant
  await assertSucceeds(
    aliceDb.collection("emergencyGrants").doc("grant_1").set({
      ownerUid: ALICE_UID,
      ownerEmail: "alice@example.com",
      contactUid: BOB_UID,
      contactEmail: "bob@example.com",
      contactVerified: true,
      scope: "SELECTED_ITEMS",
      vaultId: "vault_personal",
      selectedItemIds: ["item_1"],
      waitingPeriodHours: 48,
      encryptedEmergencyBundle: "encrypted_emerg_bundle",
      bundleIv: "emerg_iv_1234",
      wrappedEmergencyKey: "wrapped_emerg_key",
      keyWrapIv: "emerg_wrap_iv",
      senderPublicKey: "alice_pub_key_base64",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob requests emergency access
  await assertSucceeds(
    bobDb.collection("emergencyGrants").doc("grant_1").update({
      status: "REQUESTED",
      requestedAtEpochMs: Date.now() - 1000,
      unlockEligibleAtEpochMs: Date.now() + 48 * 3600 * 1000,
      updatedAt: pastDate(500),
    })
  );

  // Charlie cannot read or tamper with grant
  await assertFails(charlieDb.collection("emergencyGrants").doc("grant_1").get());
});
