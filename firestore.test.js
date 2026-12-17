const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PARENT_UID = "parent_001";
const CHILD_UID = "child_001";
const STRANGER_UID = "stranger_999";
const PAIRING_CODE = "FG7429K2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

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

async function seedLinkedFamily() {
  const now = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("parents").doc(PARENT_UID).set({
      parentId: PARENT_UID,
      displayName: "Alex Mercer",
      email: "alex@familyguard.test",
      familyName: "Mercer Family",
      linkedChildIds: [CHILD_UID],
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("pairingRequests").doc(PAIRING_CODE).set({
      code: PAIRING_CODE,
      parentId: PARENT_UID,
      parentName: "Alex Mercer",
      familyName: "Mercer Family",
      status: "APPROVED",
      childId: CHILD_UID,
      childDeviceName: "Pixel 8a",
      expiresAtMillis: Date.now() + 600000,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("children").doc(CHILD_UID).set({
      childId: CHILD_UID,
      parentId: PARENT_UID,
      pairingCode: PAIRING_CODE,
      childName: "Maya",
      deviceName: "Pixel 8a",
      deviceModel: "Google Pixel 8a",
      androidVersion: "15",
      connectionStatus: "CONNECTED",
      locationSharingEnabled: true,
      createdAt: now,
      updatedAt: now,
    });
  });
}

test("Unauthenticated users cannot read or write any FamilyGuard collection", async () => {
  await seedLinkedFamily();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(PARENT_UID).get());
  await assertFails(unauth.collection("parents").doc(PARENT_UID).get());
  await assertFails(unauth.collection("children").where("parentId", "==", PARENT_UID).get());
  await assertFails(unauth.collection("pairingRequests").doc(PAIRING_CODE).get());
  await assertFails(unauth.collection("sharedFiles").where("parentId", "==", PARENT_UID).get());
  await assertFails(unauth.collection("activityLogs").where("parentId", "==", PARENT_UID).get());
});

test("Users and Parents collections enforce strict ownership and schema", async () => {
  const parentDb = testEnv.authenticatedContext(PARENT_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    parentDb.collection("users").doc(PARENT_UID).set({
      userId: PARENT_UID,
      role: "PARENT",
      displayName: "Alex Mercer",
      email: "alex@example.com",
      familyName: "Mercer Family",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    parentDb.collection("parents").doc(PARENT_UID).set({
      parentId: PARENT_UID,
      displayName: "Alex Mercer",
      email: "alex@example.com",
      familyName: "Mercer Family",
      linkedChildIds: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Stranger cannot read or tamper with parent profile
  await assertFails(strangerDb.collection("users").doc(PARENT_UID).get());
  await assertFails(strangerDb.collection("parents").doc(PARENT_UID).get());
  await assertFails(
    strangerDb.collection("parents").doc(PARENT_UID).update({
      familyName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );

  // Reject ghost field and future timestamp
  await assertFails(
    parentDb.collection("users").doc("bad_user").set({
      userId: "bad_user",
      role: "PARENT",
      displayName: "Alex",
      email: "a@b.com",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    parentDb.collection("parents").doc(PARENT_UID).update({
      displayName: "Alex Updated",
      isAdmin: true,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    parentDb.collection("parents").doc(PARENT_UID).update({
      displayName: "Alex Future",
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Pairing authorization prevents unauthorized child linking and allows valid approval", async () => {
  const parentDb = testEnv.authenticatedContext(PARENT_UID).firestore();
  const childDb = testEnv.authenticatedContext(CHILD_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const now = pastDate(8000);

  // Parent creates pairing request
  await assertSucceeds(
    parentDb.collection("pairingRequests").doc(PAIRING_CODE).set({
      code: PAIRING_CODE,
      parentId: PARENT_UID,
      parentName: "Alex Mercer",
      familyName: "Mercer Family",
      status: "PENDING",
      expiresAtMillis: Date.now() + 600000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Child looks up pairing request by exact code (get succeeds, unfiltered list fails)
  await assertSucceeds(childDb.collection("pairingRequests").doc(PAIRING_CODE).get());
  await assertFails(childDb.collection("pairingRequests").get());

  // Stranger cannot link to parent without a valid pairing code
  await assertFails(
    strangerDb.collection("children").doc(STRANGER_UID).set({
      childId: STRANGER_UID,
      parentId: PARENT_UID,
      pairingCode: "FAKE9999",
      childName: "Intruder",
      deviceName: "FakePhone",
      deviceModel: "Fake",
      androidVersion: "15",
      connectionStatus: "CONNECTED",
      locationSharingEnabled: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Child approves pairing request and creates linked child record
  await assertSucceeds(
    childDb.collection("pairingRequests").doc(PAIRING_CODE).update({
      status: "APPROVED",
      childId: CHILD_UID,
      childDeviceName: "Pixel 8a",
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    childDb.collection("children").doc(CHILD_UID).set({
      childId: CHILD_UID,
      parentId: PARENT_UID,
      pairingCode: PAIRING_CODE,
      childName: "Maya",
      deviceName: "Pixel 8a",
      deviceModel: "Google Pixel 8a",
      androidVersion: "15",
      connectionStatus: "CONNECTED",
      locationSharingEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Parent can request disconnect; stranger cannot
  await assertSucceeds(
    parentDb.collection("children").doc(CHILD_UID).update({
      connectionStatus: "DISCONNECT_REQUESTED",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    strangerDb.collection("children").doc(CHILD_UID).update({
      connectionStatus: "DISCONNECTED",
      updatedAt: pastDate(500),
    })
  );
});

test("Child telemetry, media, contacts, location, permissions, and activityLogs enforce parent-child isolation", async () => {
  await seedLinkedFamily();
  const parentDb = testEnv.authenticatedContext(PARENT_UID).firestore();
  const childDb = testEnv.authenticatedContext(CHILD_UID).firestore();
  const strangerDb = testEnv.authenticatedContext(STRANGER_UID).firestore();
  const now = pastDate(4000);

  // Child writes deviceStatus, permissions, sharedFiles, sharedContacts, locationUpdates, appUsage, activityLogs
  await assertSucceeds(
    childDb.collection("deviceStatus").doc(CHILD_UID).set({
      childId: CHILD_UID,
      parentId: PARENT_UID,
      deviceModel: "Google Pixel 8a",
      manufacturer: "Google",
      androidVersion: "15",
      sdkInt: 35,
      batteryPercent: 84,
      charging: false,
      online: true,
      lastSyncEpochMs: Date.now() - 1000,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    childDb.collection("permissions").doc(CHILD_UID).set({
      childId: CHILD_UID,
      parentId: PARENT_UID,
      cameraGranted: false,
      microphoneGranted: false,
      locationGranted: true,
      contactsGranted: true,
      notificationsGranted: true,
      selectedMediaMode: "PHOTO_PICKER",
      usageAccessGranted: true,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    childDb.collection("sharedFiles").doc("file_01").set({
      childId: CHILD_UID,
      parentId: PARENT_UID,
      fileName: "science_project.pdf",
      mimeType: "application/pdf",
      category: "DOCUMENT",
      sizeBytes: 245760,
      storageBackend: "METADATA_ONLY",
      sharedAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    childDb.collection("sharedContacts").doc("contact_01").set({
      childId: CHILD_UID,
      parentId: PARENT_UID,
      displayName: "Coach Rivera",
      phoneNumber: "+1-555-0199",
      email: "rivera@school.edu",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    childDb.collection("locationUpdates").doc("loc_01").set({
      childId: CHILD_UID,
      parentId: PARENT_UID,
      latitude: 37.422,
      longitude: -122.084,
      accuracyMeters: 12.5,
      providerName: "gps",
      addressLabel: "Mountain View, CA",
      sharingActive: true,
      recordedAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    childDb.collection("appUsage").doc("usage_01").set({
      childId: CHILD_UID,
      parentId: PARENT_UID,
      periodType: "DAILY",
      packageName: "com.google.android.youtube",
      appLabel: "YouTube",
      foregroundTimeMs: 1800000,
      totalScreenTimeMs: 5400000,
      dateKey: "2026-12-16",
      updatedAt: now,
    })
  );

  await assertSucceeds(
    childDb.collection("activityLogs").doc("log_01").set({
      childId: CHILD_UID,
      parentId: PARENT_UID,
      actorUid: CHILD_UID,
      actorRole: "CHILD",
      eventType: "FILE_SHARED",
      title: "Shared science_project.pdf",
      details: "Child shared a document via picker",
      createdAt: now,
    })
  );

  // Parent filtered queries succeed; unfiltered queries fail
  await assertSucceeds(parentDb.collection("sharedFiles").where("parentId", "==", PARENT_UID).get());
  await assertSucceeds(parentDb.collection("sharedContacts").where("parentId", "==", PARENT_UID).get());
  await assertSucceeds(parentDb.collection("locationUpdates").where("parentId", "==", PARENT_UID).get());
  await assertSucceeds(parentDb.collection("deviceStatus").where("parentId", "==", PARENT_UID).get());
  await assertSucceeds(parentDb.collection("appUsage").where("parentId", "==", PARENT_UID).get());
  await assertSucceeds(parentDb.collection("permissions").where("parentId", "==", PARENT_UID).get());
  await assertSucceeds(parentDb.collection("activityLogs").where("parentId", "==", PARENT_UID).get());

  await assertFails(parentDb.collection("sharedFiles").get());
  await assertFails(strangerDb.collection("sharedFiles").where("parentId", "==", PARENT_UID).get());
  await assertFails(strangerDb.collection("locationUpdates").doc("loc_01").get());
  await assertFails(strangerDb.collection("deviceStatus").doc(CHILD_UID).get());

  // Parent can delete shared file / contact
  await assertSucceeds(parentDb.collection("sharedFiles").doc("file_01").delete());
  await assertSucceeds(childDb.collection("sharedContacts").doc("contact_01").delete());
});
