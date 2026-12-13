const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_emp_01";
const BOB_UID = "bob_emp_02";
const ADMIN_UID = "admin_hrd_01";
const ADMIN_EMAIL = "prima.tech3009@gmail.com";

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

function buildProfilePayload(uid, email, ts) {
  return {
    userId: uid,
    fullName: "Rina Kusuma",
    email,
    employeeCode: "EMP-1024",
    department: "Teknologi",
    jobTitle: "Product Engineer",
    shiftStart: "08:30",
    shiftEnd: "17:30",
    annualLeaveQuota: 12,
    createdAt: ts,
    updatedAt: ts,
  };
}

function buildCheckInPayload(uid, dateKey, ts) {
  return {
    userId: uid,
    dateKey,
    workMode: "WFO",
    arrivalStatus: "TEPAT_WAKTU",
    sessionStatus: "AKTIF",
    checkInTimeText: "08:25",
    checkInEpochMs: 1797179100000,
    checkInLocation: "Kantor Pusat (-6.2088, 106.8456)",
    checkInNote: "Mulai sprint pagi",
    workDurationMinutes: 0,
    createdAt: ts,
    updatedAt: ts,
  };
}

function buildLeavePayload(uid, ts) {
  return {
    userId: uid,
    leaveType: "CUTI_TAHUNAN",
    startDateKey: "2026-12-21",
    endDateKey: "2026-12-22",
    totalDays: 2,
    reason: "Keperluan keluarga di luar kota",
    requestStatus: "DIAJUKAN",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .set(buildProfilePayload(ALICE_UID, "rina@perusahaan.co.id", ts))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("attendances").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("leaveRequests").get()
  );
});

test("EmployeeProfile: owner create, partial update, cross-user isolation, and ghost-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(buildProfilePayload(ALICE_UID, "rina@perusahaan.co.id", created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Non-admin cannot read another user's profile or list /users
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());

  // Non-admin cannot self-assign admin role
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "rina@perusahaan.co.id",
      addedBy: "self",
      createdAt: created,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      department: "Operasional",
      jobTitle: "Lead Engineer",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable email / createdAt mutation & ghost fields rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      email: "spoof@perusahaan.co.id",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Email spoofing test: unverified admin email is rejected", async () => {
  const spoofedAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();

  await assertFails(spoofedAdminDb.collection("users").get());
  await assertFails(spoofedAdminDb.collectionGroup("attendances").get());
  await assertFails(spoofedAdminDb.collectionGroup("leaveRequests").get());
});

test("Verified Admin: can list users, collectionGroups, update employee shift, approve leave, and grant admin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const created = new Date(Date.now() - 10000);
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(buildProfilePayload(ALICE_UID, "rina@perusahaan.co.id", created))
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("attendances")
      .doc("2026-12-13")
      .set(buildCheckInPayload(ALICE_UID, "2026-12-13", created))
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("leaveRequests")
      .doc("req_001")
      .set(buildLeavePayload(ALICE_UID, created))
  );

  // Non-admin cannot run collectionGroup queries
  await assertFails(aliceDb.collectionGroup("attendances").get());
  await assertFails(aliceDb.collectionGroup("leaveRequests").get());

  // Verified Admin can list all users & collectionGroups
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(adminDb.collectionGroup("attendances").get());
  await assertSucceeds(adminDb.collectionGroup("leaveRequests").get());

  // Admin can update employee shift & quota
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      shiftStart: "09:00",
      shiftEnd: "18:00",
      annualLeaveQuota: 15,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Employee cannot approve their own leave request
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("leaveRequests")
      .doc("req_001")
      .update({
        requestStatus: "DISETUJUI",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Admin can approve leave request with adminNote & reviewedBy
  await assertSucceeds(
    adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("leaveRequests")
      .doc("req_001")
      .update({
        requestStatus: "DISETUJUI",
        adminNote: "Disetujui oleh HRD",
        reviewedBy: ADMIN_EMAIL,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Admin can promote and revoke another admin
  await assertSucceeds(
    adminDb.collection("admins").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "rina@perusahaan.co.id",
      addedBy: ADMIN_EMAIL,
      createdAt: new Date(Date.now() - 500),
    })
  );

  // Promoted admin can now list users
  await assertSucceeds(aliceDb.collection("users").get());

  // Admin can revoke promoted admin
  await assertSucceeds(adminDb.collection("admins").doc(ALICE_UID).delete());
});

test("AttendanceRecord: check-in, check-out, terminal state lock for employee, and @DocumentId rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const dateKey = "2026-12-13";
  const attRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("attendances")
    .doc(dateKey);

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("attendances")
      .doc("2026-12-14")
      .set({
        id: "2026-12-14",
        ...buildCheckInPayload(ALICE_UID, "2026-12-14", created),
      })
  );

  await assertSucceeds(attRef.set(buildCheckInPayload(ALICE_UID, dateKey, created)));
  await assertSucceeds(
    attRef.update({
      sessionStatus: "SELESAI",
      checkOutTimeText: "17:35",
      checkOutEpochMs: 1797212100000,
      checkOutLocation: "Kantor Pusat (-6.2088, 106.8456)",
      checkOutNote: "Selesai review kode",
      workDurationMinutes: 550,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Employee cannot update once SELESAI
  await assertFails(
    attRef.update({
      sessionStatus: "SELESAI",
      checkOutTimeText: "18:00",
      checkOutEpochMs: 1797213600000,
      checkOutLocation: "Diubah",
      workDurationMinutes: 575,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(attRef.delete());
});
