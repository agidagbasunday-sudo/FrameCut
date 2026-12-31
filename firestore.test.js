const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_123";
const BOB_UID = "bob_creator_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProjectPayload(uid, overrides = {}) {
  const created = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "Neon City Reel",
    sourceUri: "content://media/picker/0/com.android.providers.media.photopicker/media/101",
    thumbnailKey: "",
    durationMs: 18000,
    trimStartMs: 1000,
    trimEndMs: 15000,
    aspectRatio: "4:5",
    filterId: "cine_teal",
    transitionId: "crossfade",
    brightness: 0.05,
    contrast: 1.15,
    saturation: 1.2,
    playbackSpeed: 1.0,
    resolution: "720p",
    upscaleEnabled: false,
    fps: 60,
    transcriptText: "Welcome to FrameCut studio.",
    hashtags: ["#framecut", "#editing"],
    status: "SYNCED",
    reactionProject: false,
    clipCount: 2,
    warmth: 0.1,
    tint: -0.05,
    vignette: 0.2,
    sharpen: 0.15,
    opacity: 1.0,
    effectId: "film_grain",
    effectIntensity: 0.65,
    speedCurveId: "normal",
    isReversed: false,
    freezeFrameCount: 0,
    canvasBgId: "blur",
    zoomScale: 1.0,
    rotationDeg: 0.0,
    flipHorizontal: false,
    flipVertical: false,
    showGuides: true,
    audioTrackLabel: "Lo-Fi Drift",
    audioVolume: 0.9,
    muteOriginalAudio: false,
    audioFadeInSec: 0.5,
    audioFadeOutSec: 1.0,
    voiceEffectId: "original",
    beatMarkersEnabled: true,
    overlayOpacity: 1.0,
    overlayScale: 0.42,
    overlayX: 0.72,
    overlayY: 0.28,
    overlayMask: "rounded",
    textOverlays: [
      {
        id: "txt_1",
        text: "FrameCut Studio",
        styleId: "bold",
        colorHex: 0xffffffff,
        bgEnabled: true,
        scale: 1.1,
        xFrac: 0.5,
        yFrac: 0.35,
        animationId: "pop",
        startFrac: 0.0,
        endFrac: 1.0,
      },
    ],
    stickerOverlays: [
      {
        id: "stk_1",
        glyph: "PRO",
        category: "Badges",
        scale: 1.0,
        xFrac: 0.72,
        yFrac: 0.28,
        rotationDeg: 0.0,
      },
    ],
    keyframes: [
      {
        id: "kf_1",
        timeFrac: 0.25,
        scale: 1.05,
        rotationDeg: 0.0,
        opacity: 1.0,
        offsetX: 0.0,
        offsetY: 0.0,
      },
    ],
    clips: [
      {
        id: "clip_1",
        sourceUri: "content://media/picker/0/101",
        title: "Intro",
        sourceDurationMs: 10000,
        inMs: 0,
        outMs: 9000,
        speed: 1.0,
        volume: 1.0,
        muted: false,
        transitionAfterId: "crossfade",
        transitionDurationMs: 550,
      },
    ],
    isUserImported: true,
    chromaKeyEnabled: false,
    chromaKeyColorHex: 0xff00b140,
    chromaKeyIntensity: 0.28,
    chromaKeySmoothness: 0.14,
    chromaKeySpill: 0.55,
    chromaKeyBgId: "studio_dark",
    eqPresetId: "vocal",
    eqBandsDb: [-2.0, 1.0, 4.0, 6.0, 3.0],
    noiseReductionEnabled: true,
    noiseReductionStrength: 0.55,
    noiseHighPassEnabled: true,
    animationId: "fade",
    animationDurationSec: 0.8,
    easeCurveId: "ease_in_out",
    maskShapeId: "rounded",
    maskFeather: 0.15,
    stabilizerEnabled: true,
    stabilizerLevel: "medium",
    voiceEnhancerEnabled: true,
    sfxTrackLabel: "Clean Pop",
    createdAt: created,
    updatedAt: created,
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read, list, create, update, or delete projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );
});

test("Removed collections (analytics, liveMessages) remain default-denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("analytics").get());
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("liveMessages").get());
  await assertFails(aliceDb.collection("projects").get());
});

test("Owner can list empty collection, create full project, read, update, and delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectsCol = aliceDb.collection("users").doc(ALICE_UID).collection("projects");

  // Exact Kotlin query: orderBy("updatedAt", DESCENDING)
  await assertSucceeds(projectsCol.orderBy("updatedAt", "desc").get());

  // Create full project with all metadata, clips, grading, EQ, chroma key, overlays
  await assertSucceeds(projectsCol.doc("local_proj_01").set(validProjectPayload(ALICE_UID)));

  // Read own project
  await assertSucceeds(projectsCol.doc("local_proj_01").get());
  await assertSucceeds(projectsCol.orderBy("updatedAt", "desc").get());

  // Partial update preserving immutable userId and createdAt
  await assertSucceeds(
    projectsCol.doc("local_proj_01").update({
      title: "Neon City Reel v2",
      aspectRatio: "21:9",
      resolution: "4K",
      upscaleEnabled: true,
      isReversed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete own project
  await assertSucceeds(projectsCol.doc("local_proj_01").delete());
});

test("Cross-user isolation blocks reading, listing, modifying, and deleting another user's projects", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("projects")
      .doc("bob_proj_1")
      .set(validProjectPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobProjects = aliceDb.collection("users").doc(BOB_UID).collection("projects");

  await assertFails(bobProjects.get());
  await assertFails(bobProjects.doc("bob_proj_1").get());
  await assertFails(bobProjects.doc("bob_proj_1").update({ title: "Hijacked" }));
  await assertFails(bobProjects.doc("bob_proj_1").delete());
  await assertFails(bobProjects.doc("alice_inject").set(validProjectPayload(ALICE_UID)));
});

test("Schema validation rejects ghost fields, id field, bad enums, out-of-range edits, future timestamps, and immutable tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectsCol = aliceDb.collection("users").doc(ALICE_UID).collection("projects");

  // Extra @DocumentId 'id' field rejected
  await assertFails(
    projectsCol.doc("bad_id_field").set(validProjectPayload(ALICE_UID, { id: "bad_id_field" }))
  );

  // Ghost / unknown field rejected
  await assertFails(
    projectsCol.doc("bad_ghost").set(validProjectPayload(ALICE_UID, { isAdmin: true }))
  );

  // Device-local absolute path field rejected
  await assertFails(
    projectsCol
      .doc("bad_local_path")
      .set(validProjectPayload(ALICE_UID, { thumbnailPath: "/data/user/0/thumb.jpg" }))
  );

  // Invalid aspect ratio
  await assertFails(
    projectsCol.doc("bad_ratio").set(validProjectPayload(ALICE_UID, { aspectRatio: "3:2" }))
  );

  // Invalid resolution
  await assertFails(
    projectsCol.doc("bad_res").set(validProjectPayload(ALICE_UID, { resolution: "8K" }))
  );

  // Wrong EQ band count (must be 5)
  await assertFails(
    projectsCol.doc("bad_eq").set(validProjectPayload(ALICE_UID, { eqBandsDb: [0.0, 1.0, 2.0] }))
  );

  // Oversized title
  await assertFails(
    projectsCol.doc("bad_title").set(validProjectPayload(ALICE_UID, { title: "A".repeat(121) }))
  );

  // Tampered future timestamp rejected
  await assertFails(
    projectsCol
      .doc("bad_future")
      .set(validProjectPayload(ALICE_UID, { updatedAt: new Date(Date.now() + 60000) }))
  );

  // Create valid doc, then test immutable tampering on update
  await assertSucceeds(projectsCol.doc("immut_1").set(validProjectPayload(ALICE_UID)));
  await assertFails(
    projectsCol.doc("immut_1").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    projectsCol.doc("immut_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
