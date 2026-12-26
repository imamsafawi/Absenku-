const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const TEACHER_A = "teacher_alpha_123";
const TEACHER_B = "teacher_beta_456";
const CLASS_ID = "class_7a";
const STUDENT_ID = "student_ahmad";
const DATE_KEY = "2026-12-24";
const RECORD_ID = "20261224_student_ahmad";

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

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
}

async function seedClassAndStudent() {
  const created = pastDate(20000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(TEACHER_A).set({
      userId: TEACHER_A,
      displayName: "Imam Santoso",
      schoolName: "SMPN 1 Nusantara",
      createdAt: created,
      updatedAt: created,
    });
    await db
      .collection("users")
      .doc(TEACHER_A)
      .collection("classes")
      .doc(CLASS_ID)
      .set({
        userId: TEACHER_A,
        name: "VII-A",
        subject: "Matematika",
        academicYear: "2026/2027",
        colorIndex: 0,
        studentCount: 1,
        createdAt: created,
        updatedAt: created,
      });
    await db
      .collection("users")
      .doc(TEACHER_A)
      .collection("classes")
      .doc(CLASS_ID)
      .collection("students")
      .doc(STUDENT_ID)
      .set({
        userId: TEACHER_A,
        classId: CLASS_ID,
        nis: "2026001",
        fullName: "Ahmad Fauzan",
        gender: "L",
        guardianPhone: "081234567890",
        createdAt: created,
        updatedAt: created,
      });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  await seedClassAndStudent();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastDate();

  await assertFails(unauthDb.collection("users").doc(TEACHER_A).get());
  await assertFails(
    unauthDb.collection("users").doc(TEACHER_A).collection("classes").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(TEACHER_A)
      .collection("classes")
      .doc(CLASS_ID)
      .collection("students")
      .get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(TEACHER_A)
      .collection("classes")
      .doc(CLASS_ID)
      .collection("attendance")
      .doc(RECORD_ID)
      .set({
        userId: TEACHER_A,
        classId: CLASS_ID,
        studentId: STUDENT_ID,
        studentName: "Ahmad Fauzan",
        dateKey: DATE_KEY,
        status: "HADIR",
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("Cross-user isolation blocks Teacher B from Teacher A workspace", async () => {
  await seedClassAndStudent();
  const bobDb = testEnv.authenticatedContext(TEACHER_B).firestore();

  await assertFails(bobDb.collection("users").doc(TEACHER_A).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(TEACHER_A).collection("classes").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(TEACHER_A)
      .collection("classes")
      .doc(CLASS_ID)
      .update({ name: "Hacked" })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(TEACHER_A)
      .collection("classes")
      .doc(CLASS_ID)
      .collection("students")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(TEACHER_A)
      .collection("classes")
      .doc(CLASS_ID)
      .collection("attendance")
      .get()
  );
});

test("Teacher profile create and partial update succeed, ghost fields fail", async () => {
  const db = testEnv.authenticatedContext(TEACHER_A).firestore();
  const created = pastDate(10000);
  const ref = db.collection("users").doc(TEACHER_A);

  await assertSucceeds(
    ref.set({
      userId: TEACHER_A,
      displayName: "Imam Santoso",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    ref.update({
      displayName: "Imam Santoso, S.Pd",
      schoolName: "SMPN 1 Nusantara",
      updatedAt: pastDate(1000),
    })
  );

  // Ghost field rejected
  await assertFails(
    ref.update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Immutable createdAt rejected
  await assertFails(
    ref.update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("SchoolClass create/update/list match Kotlin repository & reject invalid payloads", async () => {
  const db = testEnv.authenticatedContext(TEACHER_A).firestore();
  const created = pastDate(10000);
  const classesCol = db.collection("users").doc(TEACHER_A).collection("classes");

  // Empty subcollection list succeeds
  await assertSucceeds(classesCol.get());

  // Valid create (no 'id' field)
  await assertSucceeds(
    classesCol.doc(CLASS_ID).set({
      userId: TEACHER_A,
      name: "VII-A",
      subject: "Matematika",
      academicYear: "2026/2027",
      colorIndex: 2,
      studentCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject extra 'id' field
  await assertFails(
    classesCol.doc("class_bad_id").set({
      id: "class_bad_id",
      userId: TEACHER_A,
      name: "VII-B",
      colorIndex: 0,
      studentCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject colorIndex out of bounds
  await assertFails(
    classesCol.doc("class_bad_color").set({
      userId: TEACHER_A,
      name: "VII-C",
      colorIndex: 9,
      studentCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future updatedAt timestamp
  await assertFails(
    classesCol.doc(CLASS_ID).update({
      name: "VII-A Unggulan",
      updatedAt: futureDate(),
    })
  );

  // Valid partial update
  await assertSucceeds(
    classesCol.doc(CLASS_ID).update({
      name: "VII-A",
      subject: "IPA",
      academicYear: "2026/2027",
      colorIndex: 1,
      updatedAt: pastDate(1000),
    })
  );
});

test("Student CRUD enforces parent class existence and gender enum", async () => {
  await seedClassAndStudent();
  const db = testEnv.authenticatedContext(TEACHER_A).firestore();
  const now = pastDate();

  // Valid student under existing class
  await assertSucceeds(
    db
      .collection("users")
      .doc(TEACHER_A)
      .collection("classes")
      .doc(CLASS_ID)
      .collection("students")
      .doc("student_siti")
      .set({
        userId: TEACHER_A,
        classId: CLASS_ID,
        fullName: "Siti Rahmawati",
        gender: "P",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Orphaned student under non-existent class fails
  await assertFails(
    db
      .collection("users")
      .doc(TEACHER_A)
      .collection("classes")
      .doc("non_existent")
      .collection("students")
      .doc("student_orphan")
      .set({
        userId: TEACHER_A,
        classId: "non_existent",
        fullName: "Orphan Student",
        gender: "L",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Invalid gender enum fails
  await assertFails(
    db
      .collection("users")
      .doc(TEACHER_A)
      .collection("classes")
      .doc(CLASS_ID)
      .collection("students")
      .doc("student_bad_gender")
      .set({
        userId: TEACHER_A,
        classId: CLASS_ID,
        fullName: "Bad Gender",
        gender: "X",
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("Attendance record CRUD, dateKey query, status enum & immutability", async () => {
  await seedClassAndStudent();
  const db = testEnv.authenticatedContext(TEACHER_A).firestore();
  const created = pastDate(8000);
  const attCol = db
    .collection("users")
    .doc(TEACHER_A)
    .collection("classes")
    .doc(CLASS_ID)
    .collection("attendance");

  // Exact Kotlin query with whereEqualTo("dateKey", dateKey) succeeds even when empty
  await assertSucceeds(attCol.where("dateKey", "==", DATE_KEY).get());
  await assertSucceeds(attCol.get());

  // Valid create
  await assertSucceeds(
    attCol.doc(RECORD_ID).set({
      userId: TEACHER_A,
      classId: CLASS_ID,
      studentId: STUDENT_ID,
      studentName: "Ahmad Fauzan",
      dateKey: DATE_KEY,
      status: "SAKIT",
      note: "Demam ringan",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update (status & note)
  await assertSucceeds(
    attCol.doc(RECORD_ID).update({
      studentName: "Ahmad Fauzan",
      status: "HADIR",
      note: "",
      updatedAt: pastDate(1000),
    })
  );

  // Reject invalid status casing/value
  await assertFails(
    attCol.doc(RECORD_ID).update({
      status: "hadir",
      updatedAt: pastDate(500),
    })
  );

  // Reject mutating dateKey (immutable)
  await assertFails(
    attCol.doc(RECORD_ID).update({
      dateKey: "2026-12-25",
      updatedAt: pastDate(500),
    })
  );

  // Reject invalid dateKey format on create
  await assertFails(
    attCol.doc("bad_date_record").set({
      userId: TEACHER_A,
      classId: CLASS_ID,
      studentId: STUDENT_ID,
      studentName: "Ahmad Fauzan",
      dateKey: "24/12/2026",
      status: "HADIR",
      createdAt: created,
      updatedAt: created,
    })
  );
});
