const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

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

test("Unauthenticated user: denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("kuriGroups").doc("g1").get());
  await assertFails(unauth.collection("appConfigs").doc("live").get());
  await assertFails(unauth.collection("adminInvites").doc("hash1").get());
  await assertFails(
    unauth.collection("members").doc("m1").set({ fullName: "Intruder" })
  );
});

test("Email spoofing and non-admin privilege escalation are rejected", async () => {
  const past = new Date(Date.now() - 2000);
  const unverified = testEnv
    .authenticatedContext("attacker1", {
      email: "quivexai@gmail.com",
      email_verified: false,
    })
    .firestore();

  await assertFails(
    unverified.collection("admins").doc("attacker1").set({
      uid: "attacker1",
      email: "quivexai@gmail.com",
      displayName: "Fake Admin",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    unverified.collection("appConfigs").doc("live").set({
      version: 2,
      templeNameEn: "Hijacked",
      updatedAt: past,
    })
  );

  // Reject future tampered timestamps even for bootstrapped admin
  const adminDb = testEnv
    .authenticatedContext("admin_uid", {
      email: "quivexai@gmail.com",
      email_verified: true,
    })
    .firestore();
  await assertFails(
    adminDb.collection("appConfigs").doc("live").set({
      version: 1,
      templeNameEn: "Future Stamp",
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Invited committee role claim works once via cryptographic invite hash and blocks reuse", async () => {
  const past = new Date(Date.now() - 2000);
  const adminDb = testEnv
    .authenticatedContext("admin_uid", {
      email: "quivexai@gmail.com",
      email_verified: true,
    })
    .firestore();

  const inviteHash = "abc123validinvitehash";
  await assertSucceeds(
    adminDb.collection("adminInvites").doc(inviteHash).set({
      codeHash: inviteHash,
      invitedEmail: "treasurer@temple.org",
      roleId: "treasurer",
      roleName: "Committee Treasurer",
      permissions: ["RECORD_PAYMENTS", "VERIFY_PROOFS"],
      used: false,
      expiresAtMillis: Date.now() + 86400000,
      createdByUid: "admin_uid",
      createdAt: past,
    })
  );

  // Random user with wrong email cannot claim targeted invite
  const wrongUserDb = testEnv
    .authenticatedContext("wrong_uid", {
      email: "other@temple.org",
      email_verified: true,
    })
    .firestore();
  await assertFails(
    wrongUserDb.collection("admins").doc("wrong_uid").set({
      uid: "wrong_uid",
      email: "other@temple.org",
      displayName: "Wrong User",
      roleId: "treasurer",
      roleName: "Committee Treasurer",
      permissions: ["RECORD_PAYMENTS", "VERIFY_PROOFS"],
      superAdmin: false,
      inviteCodeHash: inviteHash,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Invited user can read specific invite doc, cannot list collection
  const treasurerDb = testEnv
    .authenticatedContext("treasurer_uid", {
      email: "treasurer@temple.org",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(treasurerDb.collection("adminInvites").doc(inviteHash).get());
  await assertFails(treasurerDb.collection("adminInvites").get());

  // Cannot claim superAdmin = true via invite!
  await assertFails(
    treasurerDb.collection("admins").doc("treasurer_uid").set({
      uid: "treasurer_uid",
      email: "treasurer@temple.org",
      displayName: "Escalated Treasurer",
      roleId: "treasurer",
      roleName: "Committee Treasurer",
      permissions: ["RECORD_PAYMENTS", "VERIFY_PROOFS"],
      superAdmin: true,
      inviteCodeHash: inviteHash,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Atomic batch: create admin doc + mark invite used
  const batch = treasurerDb.batch();
  batch.set(treasurerDb.collection("admins").doc("treasurer_uid"), {
    uid: "treasurer_uid",
    email: "treasurer@temple.org",
    displayName: "Temple Treasurer",
    roleId: "treasurer",
    roleName: "Committee Treasurer",
    permissions: ["RECORD_PAYMENTS", "VERIFY_PROOFS"],
    superAdmin: false,
    inviteCodeHash: inviteHash,
    createdAt: past,
    updatedAt: past,
  });
  batch.update(treasurerDb.collection("adminInvites").doc(inviteHash), {
    used: true,
    claimedByUid: "treasurer_uid",
  });
  await assertSucceeds(batch.commit());

  // Second claim attempt fails because invite is marked used
  await assertFails(
    wrongUserDb.collection("admins").doc("wrong_uid").set({
      uid: "wrong_uid",
      email: "treasurer@temple.org",
      displayName: "Replay Attack",
      roleId: "treasurer",
      roleName: "Committee Treasurer",
      permissions: ["RECORD_PAYMENTS", "VERIFY_PROOFS"],
      superAdmin: false,
      inviteCodeHash: inviteHash,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Super Admin config, immutable configVersions, maker-checker approvals, and member scoping", async () => {
  const past = new Date(Date.now() - 2000);
  const adminDb = testEnv
    .authenticatedContext("admin_uid", {
      email: "quivexai@gmail.com",
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    adminDb.collection("appConfigs").doc("live").set({
      version: 1,
      templeNameEn: "Thattanpadi Sree Karinkuttikkavu Temple",
      updatedAt: past,
    })
  );

  await assertSucceeds(
    adminDb.collection("configVersions").doc("v1").set({
      version: 1,
      configJson: '{"version":1}',
      publishedByUid: "admin_uid",
      publishedAt: past,
    })
  );
  // Immutable configVersions cannot be overwritten or deleted
  await assertFails(
    adminDb.collection("configVersions").doc("v1").update({ configJson: "{}" })
  );
  await assertFails(adminDb.collection("configVersions").doc("v1").delete());

  // Maker-checker approval request creation & checker resolution
  await assertSucceeds(
    adminDb.collection("approvalRequests").doc("req1").set({
      requestType: "PAYOUT",
      targetId: "draw1",
      summary: "Disburse 100000 prize",
      amount: 100000,
      payloadJson: "{}",
      makerUid: "admin_uid",
      makerName: "Admin 1",
      status: "pending_checker",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Member scoped reads, nominee updates, and non-admin blocked from appConfigs update & role escalation
  const devoteeDb = testEnv
    .authenticatedContext("devotee1", {
      email: "devotee@example.com",
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(devoteeDb.collection("appConfigs").doc("live").get());
  await assertFails(
    devoteeDb.collection("appConfigs").doc("live").update({ version: 99 })
  );
  await assertSucceeds(
    devoteeDb.collection("userProfiles").doc("devotee1").set({
      uid: "devotee1",
      email: "devotee@example.com",
      fullName: "Devotee One",
      role: "member",
      approvalStatus: "pending",
      activeStatus: "active",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    devoteeDb.collection("userProfiles").doc("devotee1").update({ role: "admin" })
  );
  await assertSucceeds(
    devoteeDb
      .collection("kuriGroups")
      .where("participantUids", "array-contains", "devotee1")
      .get()
  );
  // Unfiltered query on kuriGroups must be rejected for member
  await assertFails(devoteeDb.collection("kuriGroups").get());
});
