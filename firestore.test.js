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

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated users cannot read or write any Guidelight collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("subjects").get()
  );
  await assertFails(
    unauth
      .collection("users")
      .doc(ALICE_UID)
      .collection("subjects")
      .doc("sub_1")
      .set({
        userId: ALICE_UID,
        title: "Math",
        pillar: "SCHOOL",
        sourceApp: "Google Classroom",
        scorePercent: 62,
        previousScorePercent: 58,
        focusNeeded: true,
        teacherNote: "Review fractions",
        lessonsCompleted: 5,
        lessonsTotal: 10,
        createdAt: pastDate(),
        updatedAt: pastDate(),
      })
  );
});

test("Owner can create, update, and list profile with strict schema and immutable fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const profileRef = alice.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      displayName: "Sarah Johnson",
      studentName: "Lucas",
      gradeLevel: "4th Grade",
      role: "PARENT",
      autoNotifyParents: true,
      autoNotifyTeachers: true,
      dailyDigestTime: "5:30 PM",
      focusThresholdPct: 75,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    profileRef.update({
      autoNotifyTeachers: false,
      focusThresholdPct: 80,
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field injection
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    profileRef.update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("Owner can manage subjects, lessons, contacts, alerts, and tutor messages; cross-user blocked", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  // SubjectTrack
  const subRef = alice.collection("users").doc(ALICE_UID).collection("subjects").doc("sub_math");
  await assertSucceeds(
    subRef.set({
      userId: ALICE_UID,
      title: "Fractions & Decimals",
      pillar: "SCHOOL",
      sourceApp: "Khan Academy",
      scorePercent: 64,
      previousScorePercent: 59,
      focusNeeded: true,
      teacherNote: "Needs practice with unlike denominators.",
      lessonsCompleted: 7,
      lessonsTotal: 12,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    subRef.update({
      scorePercent: 72,
      previousScorePercent: 64,
      focusNeeded: true,
      lessonsCompleted: 8,
      updatedAt: pastDate(1000),
    })
  );
  // Reject @DocumentId "id" key injection
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("subjects").doc("sub_bad").set({
      id: "sub_bad",
      userId: ALICE_UID,
      title: "Bad",
      pillar: "SCHOOL",
      sourceApp: "IXL",
      scorePercent: 80,
      previousScorePercent: 75,
      focusNeeded: false,
      teacherNote: "",
      lessonsCompleted: 1,
      lessonsTotal: 5,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("subjects").doc("sub_future").set({
      userId: ALICE_UID,
      title: "Future",
      pillar: "SCHOOL",
      sourceApp: "IXL",
      scorePercent: 80,
      previousScorePercent: 75,
      focusNeeded: false,
      teacherNote: "",
      lessonsCompleted: 1,
      lessonsTotal: 5,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );
  // Cross-user access denied
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("subjects").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("subjects").doc("sub_math").get());

  // DailyLesson
  const lessonRef = alice.collection("users").doc(ALICE_UID).collection("lessons").doc("les_1");
  await assertSucceeds(
    lessonRef.set({
      userId: ALICE_UID,
      subjectId: "sub_math",
      subjectTitle: "Fractions & Decimals",
      pillar: "HOMEWORK",
      title: "Equivalent Fractions Worksheet",
      dateKey: "2026-12-25",
      completed: false,
      scorePercent: 65,
      minutesSpent: 20,
      note: "Got stuck on #4 and #7.",
      sourceApp: "Google Classroom",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    lessonRef.update({
      completed: true,
      scorePercent: 78,
      updatedAt: pastDate(1000),
    })
  );

  // CareContact
  const contactRef = alice.collection("users").doc(ALICE_UID).collection("contacts").doc("c_mom");
  await assertSucceeds(
    contactRef.set({
      userId: ALICE_UID,
      name: "Mom (Sarah)",
      relation: "MOM",
      email: "mom@example.com",
      channelLabel: "Daily Email & Digest",
      notifyDaily: true,
      notifyGrowthAlerts: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("contacts").get());

  // ParentTeacherAlert
  const alertRef = alice.collection("users").doc(ALICE_UID).collection("alerts").doc("al_1");
  await assertSucceeds(
    alertRef.set({
      userId: ALICE_UID,
      title: "Growth Alert: Fractions",
      summary: "Lucas scored 64% on Fractions. AI Tutor plan started.",
      category: "GROWTH_ALERT",
      pillar: "SCHOOL",
      recipientsSummary: "Mom, Dad, Ms. Carter",
      sentCount: 3,
      dateKey: "2026-12-25",
      acknowledged: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alertRef.update({
      acknowledged: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    alertRef.update({
      summary: "Tampered summary",
      updatedAt: pastDate(500),
    })
  );

  // TutorMessage (immutable after create)
  const msgRef = alice.collection("users").doc(ALICE_UID).collection("tutorSessions").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      subjectId: "sub_math",
      subjectTitle: "Fractions & Decimals",
      role: "USER",
      text: "Can you help me understand adding fractions?",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(msgRef.update({ text: "Changed" }));
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("tutorSessions")
      .where("subjectId", "==", "sub_math")
      .get()
  );
});
