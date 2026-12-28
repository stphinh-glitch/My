const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const DB_ID = "ai-studio-android-velabrow-c16490d2-ddf1-4406-8c52-5c31245ea417";
const PROJECT_ID = "demo-no-project";
const ADMIN_EMAIL = "czsk23@gmail.com";

let testEnv;

function pastDate() {
  return new Date(Date.now() - 2000);
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DB_ID,
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  await testEnv.cleanup();
});

test("unauthenticated access is denied", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("accounts").doc("u1").get());
  await assertFails(db.collection("access_keys").doc("VELA-1111-2222-3333").get());
});

test("user creates PENDING account only and cannot self-approve or inject ghost fields", async () => {
  const ctx = testEnv.authenticatedContext("u1", {
    email: "user1@example.com",
    email_verified: true,
  });
  const db = ctx.firestore();
  const now = pastDate();

  await assertFails(
    db.collection("accounts").doc("u1").set({
      userId: "u1",
      email: "user1@example.com",
      displayName: "User 1",
      status: "APPROVED",
      boundDeviceId: "dev-1",
      suspensionReason: "",
      redeemedKeyCode: "",
      createdAt: now,
      lastLoginAt: now,
    })
  );

  await assertFails(
    db.collection("accounts").doc("u1").set({
      userId: "u1",
      email: "user1@example.com",
      displayName: "User 1",
      status: "PENDING",
      boundDeviceId: "dev-1",
      suspensionReason: "",
      redeemedKeyCode: "",
      ghost: true,
      createdAt: now,
      lastLoginAt: now,
    })
  );

  await assertSucceeds(
    db.collection("accounts").doc("u1").set({
      userId: "u1",
      email: "user1@example.com",
      displayName: "User 1",
      status: "PENDING",
      boundDeviceId: "dev-1",
      suspensionReason: "",
      redeemedKeyCode: "",
      createdAt: now,
      lastLoginAt: now,
    })
  );

  await assertFails(db.collection("accounts").get());
  await assertFails(db.collection("access_keys").get());
});

test("unverified admin email spoof is denied", async () => {
  const spoofDb = testEnv
    .authenticatedContext("spoof", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofDb.collection("accounts").get());
  await assertFails(
    spoofDb.collection("access_keys").doc("VELA-AAAA-BBBB-CCCC").set({
      code: "VELA-AAAA-BBBB-CCCC",
      used: false,
      redeemedByUid: "",
      redeemedByEmail: "",
      boundDeviceId: "",
      createdAt: pastDate(),
    })
  );
});

test("admin approves, declines, resets device; second device triggers auto-suspend", async () => {
  const adminDb = testEnv
    .authenticatedContext("admin1", {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const userDb = testEnv
    .authenticatedContext("u2", {
      email: "user2@example.com",
      email_verified: true,
    })
    .firestore();

  const t0 = pastDate();
  await assertSucceeds(
    userDb.collection("accounts").doc("u2").set({
      userId: "u2",
      email: "user2@example.com",
      displayName: "User 2",
      status: "PENDING",
      boundDeviceId: "dev-A",
      suspensionReason: "",
      redeemedKeyCode: "",
      createdAt: t0,
      lastLoginAt: t0,
    })
  );

  await assertSucceeds(adminDb.collection("accounts").get());
  await assertSucceeds(
    adminDb.collection("accounts").doc("u2").update({
      status: "APPROVED",
      suspensionReason: "",
      lastLoginAt: pastDate(),
    })
  );

  // User auto-suspends own account on second-device detection
  await assertSucceeds(
    userDb.collection("accounts").doc("u2").update({
      status: "SUSPENDED",
      suspensionReason: "Multiple device login detected (dev-B vs dev-A)",
      lastLoginAt: pastDate(),
    })
  );

  // Admin resets device binding and re-approves
  await assertSucceeds(
    adminDb.collection("accounts").doc("u2").update({
      status: "APPROVED",
      boundDeviceId: "",
      suspensionReason: "",
      lastLoginAt: pastDate(),
    })
  );
});

test("atomic single-use access key redeem approves PENDING user and blocks reuse", async () => {
  const adminDb = testEnv
    .authenticatedContext("admin1", {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const u1Db = testEnv
    .authenticatedContext("u1", {
      email: "u1@example.com",
      email_verified: true,
    })
    .firestore();
  const u2Db = testEnv
    .authenticatedContext("u2", {
      email: "u2@example.com",
      email_verified: true,
    })
    .firestore();

  const code = "VELA-ABCD-EFGH-JKLM";
  const t0 = pastDate();

  await assertSucceeds(
    adminDb.collection("access_keys").doc(code).set({
      code,
      used: false,
      redeemedByUid: "",
      redeemedByEmail: "",
      boundDeviceId: "",
      createdAt: t0,
    })
  );

  await assertSucceeds(
    u1Db.collection("accounts").doc("u1").set({
      userId: "u1",
      email: "u1@example.com",
      displayName: "U1",
      status: "PENDING",
      boundDeviceId: "dev-1",
      suspensionReason: "",
      redeemedKeyCode: "",
      createdAt: t0,
      lastLoginAt: t0,
    })
  );

  await assertSucceeds(
    u2Db.collection("accounts").doc("u2").set({
      userId: "u2",
      email: "u2@example.com",
      displayName: "U2",
      status: "PENDING",
      boundDeviceId: "dev-2",
      suspensionReason: "",
      redeemedKeyCode: "",
      createdAt: t0,
      lastLoginAt: t0,
    })
  );

  // Atomic batch redeem by u1 succeeds
  const batch1 = u1Db.batch();
  batch1.update(u1Db.collection("access_keys").doc(code), {
    used: true,
    redeemedByUid: "u1",
    redeemedByEmail: "u1@example.com",
    boundDeviceId: "dev-1",
    redeemedAt: pastDate(),
  });
  batch1.update(u1Db.collection("accounts").doc("u1"), {
    status: "APPROVED",
    redeemedKeyCode: code,
    boundDeviceId: "dev-1",
    lastLoginAt: pastDate(),
  });
  await assertSucceeds(batch1.commit());

  // Reuse by u2 fails
  const batch2 = u2Db.batch();
  batch2.update(u2Db.collection("access_keys").doc(code), {
    used: true,
    redeemedByUid: "u2",
    redeemedByEmail: "u2@example.com",
    boundDeviceId: "dev-2",
    redeemedAt: pastDate(),
  });
  batch2.update(u2Db.collection("accounts").doc("u2"), {
    status: "APPROVED",
    redeemedKeyCode: code,
    boundDeviceId: "dev-2",
    lastLoginAt: pastDate(),
  });
  await assertFails(batch2.commit());
});

test("status expiry rules allow admin timers, block tampering/premature unlock, and allow expired transitions", async () => {
  const adminDb = testEnv
    .authenticatedContext("admin1", {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();
  const userDb = testEnv
    .authenticatedContext("u3", {
      email: "u3@example.com",
      email_verified: true,
    })
    .firestore();

  const t0 = pastDate();
  const futureDate = new Date(Date.now() + 3600_000);
  const expiredDate = new Date(Date.now() - 5000);

  await assertSucceeds(
    userDb.collection("accounts").doc("u3").set({
      userId: "u3",
      email: "u3@example.com",
      displayName: "U3",
      status: "PENDING",
      boundDeviceId: "dev-3",
      suspensionReason: "",
      redeemedKeyCode: "",
      createdAt: t0,
      lastLoginAt: t0,
    })
  );

  // User cannot forge statusExpiresAt on own account
  await assertFails(
    userDb.collection("accounts").doc("u3").update({
      statusExpiresAt: futureDate,
      lastLoginAt: pastDate(),
    })
  );

  // Admin approves u3 with a future expiry
  await assertSucceeds(
    adminDb.collection("accounts").doc("u3").update({
      status: "APPROVED",
      suspensionReason: "",
      statusExpiresAt: futureDate,
      lastLoginAt: pastDate(),
    })
  );

  // Admin sets an already-expired approval timestamp
  await assertSucceeds(
    adminDb.collection("accounts").doc("u3").update({
      status: "APPROVED",
      suspensionReason: "",
      statusExpiresAt: expiredDate,
      lastLoginAt: pastDate(),
    })
  );

  // User cannot extend approval expiry
  await assertFails(
    userDb.collection("accounts").doc("u3").update({
      status: "APPROVED",
      statusExpiresAt: futureDate,
      lastLoginAt: pastDate(),
    })
  );

  // User cannot transition expired APPROVED to SUSPENDED without removing statusExpiresAt
  await assertFails(
    userDb.collection("accounts").doc("u3").update({
      status: "SUSPENDED",
      suspensionReason: "Approval period expired",
      statusExpiresAt: futureDate,
      lastLoginAt: pastDate(),
    })
  );

  // Use admin set without field to verify clean clearing, and test suspended future denial
  await assertSucceeds(
    adminDb.collection("accounts").doc("u3").update({
      status: "SUSPENDED",
      suspensionReason: "Temp suspension",
      statusExpiresAt: futureDate,
      lastLoginAt: pastDate(),
    })
  );

  // Premature unlock before futureDate fails even if omitting statusExpiresAt
  const baseDoc = {
    userId: "u3",
    email: "u3@example.com",
    displayName: "U3",
    boundDeviceId: "dev-3",
    redeemedKeyCode: "",
    createdAt: t0,
    lastLoginAt: pastDate(),
  };
  await assertFails(
    userDb.collection("accounts").doc("u3").set({
      ...baseDoc,
      status: "PENDING",
      suspensionReason: "",
    })
  );

  // Admin moves suspension expiry into the past -> expired transition to PENDING succeeds
  await assertSucceeds(
    adminDb.collection("accounts").doc("u3").update({
      status: "SUSPENDED",
      suspensionReason: "Temp suspension",
      statusExpiresAt: expiredDate,
      lastLoginAt: pastDate(),
    })
  );
  await assertSucceeds(
    userDb.collection("accounts").doc("u3").set({
      ...baseDoc,
      status: "PENDING",
      suspensionReason: "",
    })
  );

  // Expired APPROVED -> SUSPENDED succeeds when statusExpiresAt is omitted
  await assertSucceeds(
    adminDb.collection("accounts").doc("u3").update({
      status: "APPROVED",
      suspensionReason: "",
      statusExpiresAt: expiredDate,
      lastLoginAt: pastDate(),
    })
  );
  await assertSucceeds(
    userDb.collection("accounts").doc("u3").set({
      ...baseDoc,
      status: "SUSPENDED",
      suspensionReason: "Approval period expired",
    })
  );
});
