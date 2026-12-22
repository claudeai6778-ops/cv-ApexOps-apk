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

test("Unauthenticated users cannot read or write profiles, loadouts, or rooms", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("match_rooms").where("status", "==", "WAITING").get());
  await assertFails(
    unauth.collection("match_rooms").doc("room_ABC123").set({
      roomCode: "ABC123",
      name: "Hack Room",
      hostUserId: ALICE_UID,
      mapId: "KILLHOUSE",
      mode: "TDM",
      status: "WAITING",
      maxPlayers: 8,
      scoreLimit: 25,
      alphaScore: 0,
      bravoScore: 0,
      memberUids: [ALICE_UID],
      botsEnabled: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile & loadouts: owner allowed, cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      callsign: "GHOST-7",
      operatorId: "op_ghost",
      level: 1,
      xp: 0,
      kills: 0,
      deaths: 0,
      wins: 0,
      matches: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ callsign: "PWNED", updatedAt: new Date(Date.now() - 500) }));

  // Owner loadout CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("loadouts").doc("slot_0").set({
      slotIndex: 0,
      name: "ASSAULT OPS",
      primaryWeaponId: "m4a1",
      primaryMuzzle: "muzzle_supp",
      primaryOptic: "optic_reddot",
      primaryUnderbarrel: "ub_vert",
      primaryMag: "mag_ext",
      primaryCamo: "camo_black",
      secondaryWeaponId: "m1911",
      secondaryMuzzle: "muzzle_supp",
      secondaryOptic: "optic_iron",
      secondaryCamo: "camo_black",
      operatorId: "op_ghost",
      lethalId: "frag",
      perkId: "fast_hands",
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("loadouts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("loadouts").get());

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      callsign: "FUTURE",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Match room: host create, discovery query, Bob join, live player sync, and score update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);
  const roomRef = aliceDb.collection("match_rooms").doc("room_APEX24");

  await assertSucceeds(
    roomRef.set({
      roomCode: "APEX24",
      name: "ALPHA SQUAD",
      hostUserId: ALICE_UID,
      mapId: "KILLHOUSE",
      mode: "TDM",
      status: "WAITING",
      maxPlayers: 8,
      scoreLimit: 25,
      alphaScore: 0,
      bravoScore: 0,
      memberUids: [ALICE_UID],
      botsEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered discovery succeeds; unfiltered list fails
  await assertSucceeds(bobDb.collection("match_rooms").where("status", "==", "WAITING").get());
  await assertFails(bobDb.collection("match_rooms").get());

  // Bob joins room (adds self only)
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("room_APEX24").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot hijack host start while WAITING
  await assertFails(
    bobDb.collection("match_rooms").doc("room_APEX24").update({
      status: "PLAYING",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Host starts match
  await assertSucceeds(
    roomRef.update({
      status: "PLAYING",
      alphaScore: 0,
      bravoScore: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Player state sync
  await assertSucceeds(
    aliceDb.collection("match_rooms").doc("room_APEX24").collection("players").doc(ALICE_UID).set({
      userId: ALICE_UID,
      callsign: "GHOST-7",
      team: "ALPHA",
      operatorId: "op_ghost",
      weaponId: "m4a1",
      posX: 2.0,
      posY: 2.0,
      posZ: 0.0,
      yaw: 0.5,
      pitch: 0.0,
      hp: 100,
      alive: true,
      crouching: false,
      sliding: false,
      firing: false,
      kills: 0,
      deaths: 0,
      score: 0,
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Bob cannot impersonate Alice's player doc
  await assertFails(
    bobDb.collection("match_rooms").doc("room_APEX24").collection("players").doc(ALICE_UID).update({
      hp: 0,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Bob can query room players scoped by memberUids
  await assertSucceeds(
    bobDb.collection("match_rooms").doc("room_APEX24").collection("players").where("memberUids", "array-contains", BOB_UID).get()
  );
});
