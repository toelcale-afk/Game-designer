const test = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "demo-no-project";
const DATABASE_ID = "ai-studio-android-theragen-a93a70f8-cb53-4186-aaef-2cef94b316e5";
const ALICE_UID = "practitioner_alice_uid";
const BOB_UID = "client_tablet_bob_uid";
const CHARLIE_UID = "unauthorized_charlie_uid";
const SESSION_CODE = "K7M4P2";
const VALID_HASH = "a".repeat(64);

let testEnv;

function getDb(context) {
  return context.firestore(DATABASE_ID);
}

function nowPast() {
  return new Date(Date.now() - 2000);
}

function buildValidSessionDoc(overrides = {}) {
  const ts = nowPast();
  return {
    hostUid: ALICE_UID,
    viewerUid: "",
    sessionCode: SESSION_CODE,
    passcodeHash: VALID_HASH,
    status: "ACTIVE",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function buildValidClientViewDoc(overrides = {}) {
  const ts = nowPast();
  return {
    hostUid: ALICE_UID,
    viewerUid: "",
    sessionCode: SESSION_CODE,
    passcodeHash: VALID_HASH,
    status: "ACTIVE",
    activeViewMode: "GUIDED_STEP",
    paused: false,
    allowClientSpelling: false,
    spellingPromptLabel: "Type how to spell a name",
    unlockRegionActive: false,
    unlockRegionLeft: 0.0,
    unlockRegionTop: 0.0,
    unlockRegionRight: 1.0,
    unlockRegionBottom: 1.0,
    domainTitle: "Biological Determinants",
    stepTitle: "Physical Health & Medications",
    stepNumber: 5,
    totalSteps: 21,
    promptText: "Current physical health conditions, illnesses, or injuries?",
    secondaryPromptText: "Current medications, use of pharmaceuticals, and compliance?",
    clientLabel: "Jordan",
    genogramNodes: [
      {
        id: "p1",
        firstName: "Jordan",
        gender: "FEMALE",
        age: 34,
        indexPerson: true,
        deceased: false,
        generation: 2,
        birthOrder: 1,
        substanceUse: false,
      },
    ],
    genogramUnions: [],
    genogramRelationships: [],
    ecoMapNodes: [
      {
        id: "e1",
        label: "Community Choir",
        category: "FRIENDS_SOCIAL",
        strength: "STRONG",
        energyFlow: "MUTUAL",
      },
    ],
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function buildValidPointerDoc(overrides = {}) {
  return {
    hostUid: ALICE_UID,
    viewerUid: "",
    x: 0.5,
    y: 0.5,
    active: false,
    viewMode: "GUIDED_STEP",
    clientTimestampMs: 0,
    spellingText: "",
    spellingTimestampMs: 0,
    updatedAt: nowPast(),
    ...overrides,
  };
}

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: "127.0.0.1",
      port: 8085,
      rules: fs.readFileSync("firestore.rules", "utf8"),
    },
  });
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

test.after(async () => {
  await testEnv.cleanup();
});

async function seedActiveSession() {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("sessions").doc(SESSION_CODE), buildValidSessionDoc());
  batch.set(
    aliceDb.collection("sessions").doc(SESSION_CODE).collection("public").doc("clientView"),
    buildValidClientViewDoc()
  );
  batch.set(
    aliceDb.collection("sessions").doc(SESSION_CODE).collection("pointer").doc("client"),
    buildValidPointerDoc()
  );
  await assertSucceeds(batch.commit());
}

test("unauthenticated users cannot read or write any live session documents", async () => {
  await seedActiveSession();
  const anonDb = getDb(testEnv.unauthenticatedContext());

  await assertFails(anonDb.collection("sessions").doc(SESSION_CODE).get());
  await assertFails(
    anonDb.collection("sessions").doc(SESSION_CODE).collection("public").doc("clientView").get()
  );
  await assertFails(
    anonDb.collection("sessions").doc(SESSION_CODE).collection("pointer").doc("client").get()
  );
  await assertFails(
    anonDb.collection("sessions").doc("ABC123").set(buildValidSessionDoc({ sessionCode: "ABC123" }))
  );
});

test("host creates valid session, public client view, and pointer atomically; rejects future timestamps & private fields", async () => {
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));

  // Valid batch creation succeeds
  await seedActiveSession();

  // Rejects future updatedAt timestamp
  await assertFails(
    aliceDb
      .collection("sessions")
      .doc("NEW999")
      .set(buildValidSessionDoc({ sessionCode: "NEW999", updatedAt: new Date(Date.now() + 60000) }))
  );

  // Rejects ghost / private clinical fields on public/clientView
  await assertFails(
    aliceDb
      .collection("sessions")
      .doc(SESSION_CODE)
      .collection("public")
      .doc("clientView")
      .update({
        impressions: "Private clinical formulation should never sync",
        updatedAt: nowPast(),
      })
  );

  await assertFails(
    aliceDb
      .collection("sessions")
      .doc(SESSION_CODE)
      .collection("public")
      .doc("clientView")
      .update({
        interviewerCues: "Private interviewer cue",
        updatedAt: nowPast(),
      })
  );
});

test("client viewer joins unclaimed session, sends normalized pointer, and third party is blocked", async () => {
  await seedActiveSession();
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID));
  const charlieDb = getDb(testEnv.authenticatedContext(CHARLIE_UID));

  const bobClientViewRef = bobDb
    .collection("sessions")
    .doc(SESSION_CODE)
    .collection("public")
    .doc("clientView");
  const bobPointerRef = bobDb
    .collection("sessions")
    .doc(SESSION_CODE)
    .collection("pointer")
    .doc("client");

  // Bob reads unclaimed public/clientView and claims viewerUid
  await assertSucceeds(bobClientViewRef.get());
  await assertSucceeds(
    bobClientViewRef.update({
      viewerUid: BOB_UID,
      updatedAt: nowPast(),
    })
  );

  // Bob cannot mutate promptText or paused on public/clientView
  await assertFails(
    bobClientViewRef.update({
      promptText: "Hijacked prompt",
      updatedAt: nowPast(),
    })
  );

  // Charlie cannot read or hijack the claimed clientView
  await assertFails(
    charlieDb
      .collection("sessions")
      .doc(SESSION_CODE)
      .collection("public")
      .doc("clientView")
      .get()
  );
  await assertFails(
    charlieDb
      .collection("sessions")
      .doc(SESSION_CODE)
      .collection("public")
      .doc("clientView")
      .update({
        viewerUid: CHARLIE_UID,
        updatedAt: nowPast(),
      })
  );

  // Bob sends valid normalized touch pointer coordinates
  await assertSucceeds(
    bobPointerRef.update({
      viewerUid: BOB_UID,
      x: 0.42,
      y: 0.68,
      active: true,
      viewMode: "GENOGRAM",
      clientTimestampMs: 1733750000000,
      updatedAt: nowPast(),
    })
  );

  // Out-of-bounds pointer coordinates are rejected
  await assertFails(
    bobPointerRef.update({
      viewerUid: BOB_UID,
      x: 1.5,
      y: 0.5,
      active: true,
      viewMode: "GENOGRAM",
      clientTimestampMs: 1733750001000,
      updatedAt: nowPast(),
    })
  );

  // Host enables the Client Name Spelling helper; client submits a valid spelling; >120 chars is rejected
  const aliceViewRef = getDb(testEnv.authenticatedContext(ALICE_UID))
    .collection("sessions")
    .doc(SESSION_CODE)
    .collection("public")
    .doc("clientView");

  await assertSucceeds(
    aliceViewRef.update({
      allowClientSpelling: true,
      spellingPromptLabel: "Help spell your name",
      updatedAt: nowPast(),
    })
  );

  await assertSucceeds(
    bobPointerRef.update({
      viewerUid: BOB_UID,
      spellingText: "Siobhan O'Connor",
      spellingTimestampMs: 1733750002000,
      updatedAt: nowPast(),
    })
  );

  await assertFails(
    bobPointerRef.update({
      viewerUid: BOB_UID,
      spellingText: "A".repeat(121),
      spellingTimestampMs: 1733750003000,
      updatedAt: nowPast(),
    })
  );
});

test("host syncs view updates, toggles pause, queries own sessions, and locks session upon ENDED", async () => {
  await seedActiveSession();
  const aliceDb = getDb(testEnv.authenticatedContext(ALICE_UID));
  const bobDb = getDb(testEnv.authenticatedContext(BOB_UID));

  const sessionRef = aliceDb.collection("sessions").doc(SESSION_CODE);
  const viewRef = sessionRef.collection("public").doc("clientView");

  // Host can list own sessions with hostUid filter, but cannot run unfiltered list
  await assertSucceeds(aliceDb.collection("sessions").where("hostUid", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("sessions").get());
  await assertFails(bobDb.collection("sessions").doc(SESSION_CODE).get());

  // Host toggles pause and updates active view mode
  await assertSucceeds(
    viewRef.update({
      paused: true,
      activeViewMode: "ECO_MAP",
      updatedAt: nowPast(),
    })
  );

  // Host ends the session atomically
  const endBatch = aliceDb.batch();
  endBatch.update(sessionRef, { status: "ENDED", updatedAt: nowPast() });
  endBatch.update(viewRef, { status: "ENDED", updatedAt: nowPast() });
  await assertSucceeds(endBatch.commit());

  // Terminal state lock: no further writes allowed once ENDED
  await assertFails(
    viewRef.update({
      paused: false,
      updatedAt: nowPast(),
    })
  );
  await assertFails(
    bobDb
      .collection("sessions")
      .doc(SESSION_CODE)
      .collection("public")
      .doc("clientView")
      .update({
        viewerUid: BOB_UID,
        updatedAt: nowPast(),
      })
  );
});

test("host drag-box unlocked region enforces geometric bounds and prevents client tampering", async () => {
  await seedActiveSession();
  const aliceViewRef = getDb(testEnv.authenticatedContext(ALICE_UID))
    .collection("sessions")
    .doc(SESSION_CODE)
    .collection("public")
    .doc("clientView");
  const bobViewRef = getDb(testEnv.authenticatedContext(BOB_UID))
    .collection("sessions")
    .doc(SESSION_CODE)
    .collection("public")
    .doc("clientView");

  // Client claims viewer slot first
  await assertSucceeds(bobViewRef.update({ viewerUid: BOB_UID, updatedAt: nowPast() }));

  // Host sets a valid normalized drag-box region
  await assertSucceeds(
    aliceViewRef.update({
      unlockRegionActive: true,
      unlockRegionLeft: 0.15,
      unlockRegionTop: 0.2,
      unlockRegionRight: 0.78,
      unlockRegionBottom: 0.68,
      updatedAt: nowPast(),
    })
  );

  // Inverted rectangle (left > right) is rejected by security rules
  await assertFails(
    aliceViewRef.update({
      unlockRegionActive: true,
      unlockRegionLeft: 0.8,
      unlockRegionTop: 0.2,
      unlockRegionRight: 0.2,
      unlockRegionBottom: 0.68,
      updatedAt: nowPast(),
    })
  );

  // Out-of-bounds rectangle (> 1.0) is rejected by security rules
  await assertFails(
    aliceViewRef.update({
      unlockRegionActive: true,
      unlockRegionLeft: 0.1,
      unlockRegionTop: 0.1,
      unlockRegionRight: 1.25,
      unlockRegionBottom: 0.8,
      updatedAt: nowPast(),
    })
  );

  // Client viewer cannot mutate unlockRegionActive
  await assertFails(
    bobViewRef.update({
      unlockRegionActive: false,
      updatedAt: nowPast(),
    })
  );
});
