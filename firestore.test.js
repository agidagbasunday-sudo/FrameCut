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

function validProjectPayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "Tokyo Rain Night Reel",
    thumbnailKey: "neon_city",
    durationMs: 24000,
    trimStartMs: 0,
    trimEndMs: 21000,
    aspectRatio: "9:16",
    filterId: "cine_teal",
    transitionId: "whip_zoom",
    brightness: 0.0,
    contrast: 1.15,
    saturation: 1.12,
    playbackSpeed: 1.0,
    resolution: "4K",
    upscaleEnabled: true,
    fps: 60,
    hashtags: ["#CineTeal", "#4K"],
    status: "SYNCED",
    reactionProject: false,
    clipCount: 3,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauth
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("p1")
      .set(validProjectPayload(ALICE_UID))
  );
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("analytics").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("liveMessages").get());
});

test("Owner can create, list, partially update, and delete VideoProject matching Kotlin payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projects = aliceDb.collection("users").doc(ALICE_UID).collection("projects");

  await assertSucceeds(projects.doc("proj_1").set(validProjectPayload(ALICE_UID)));
  await assertSucceeds(projects.orderBy("updatedAt", "desc").get());
  await assertSucceeds(
    projects.doc("proj_1").update({
      title: "Tokyo Rain Cut v2",
      filterId: "golden_hour",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    projects.doc("proj_2").set(validProjectPayload(ALICE_UID, { id: "proj_2" }))
  );
  // Reject future timestamp
  await assertFails(
    projects.doc("proj_3").set(
      validProjectPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );
  // Reject immutable createdAt mutation
  await assertFails(
    projects.doc("proj_1").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(projects.doc("proj_1").delete());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice projects", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("p1").set(validProjectPayload(ALICE_UID))
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("p1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("p1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can manage analytics records and live chat messages", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("analytics").doc("a1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      title: "Tokyo Rain Reel",
      platform: "YOUTUBE",
      views: 18420,
      likes: 2140,
      comments: 186,
      shares: 412,
      avgWatchPercent: 78.4,
      resolution: "4K",
      publishedAtLabel: "Dec 24",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("analytics").doc("a1").update({
      views: 19200,
      likes: 2210,
      comments: 190,
      shares: 430,
      avgWatchPercent: 79.1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("liveMessages").doc("m1").set({
      userId: ALICE_UID,
      senderName: "Alex",
      platform: "HOST",
      text: "Welcome to the 4K edit stream!",
      pinned: false,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("liveMessages").doc("m1").update({
      pinned: true,
    })
  );
  // Reject mutating chat text after send
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("liveMessages").doc("m1").update({
      text: "Edited",
    })
  );
});
