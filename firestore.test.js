const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_racer_01";
const BOB_UID = "bob_racer_02";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "AK Racer",
    avatarCode: "helmet_saffron",
    language: "en",
    globalXp: 0,
    globalLevel: 1,
    coins: 1500,
    gems: 50,
    totalStars: 0,
    totalWins: 0,
    selectedVehicleId: "hw_swift",
    ownedVehicleIds: ["hw_swift", "st_pulse", "of_thar", "rl_jan", "is_dune"],
    graphicsQuality: "HIGH",
    soundEnabled: true,
    hapticsEnabled: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write profiles, progress, or leaderboards", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(db.collection("leaderboards").where("worldId", "==", 0).get());
});

test("Owner can create and partially update profile; cross-user and extra keys denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      globalXp: 240,
      globalLevel: 2,
      coins: 1750,
      totalStars: 3,
      totalWins: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ coins: 99999 }));

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 2000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Shadow extra field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Progress, Vehicle, Transaction ledger, and Achievement owner-only rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 3000);

  // Level progress create & update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("progress").doc("w1_l001").set({
      userId: ALICE_UID,
      levelId: "w1_l001",
      worldId: 1,
      levelNumber: 1,
      bestScore: 2400,
      stars: 3,
      bestTimeMs: 28500,
      completed: true,
      attempts: 1,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("progress").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("progress").get());

  // Vehicle upgrade create & update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("hw_swift").set({
      userId: ALICE_UID,
      vehicleId: "hw_swift",
      engineLevel: 2,
      handlingLevel: 1,
      brakesLevel: 1,
      boostLevel: 1,
      selectedSkin: "midnight",
      unlocked: true,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("hw_swift").update({
      engineLevel: 99,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable transaction ledger
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("w1_evt_001").set({
      userId: ALICE_UID,
      eventId: "w1_evt_001",
      currency: "COINS",
      delta: 250,
      reason: "Level w1_l001",
      worldId: 1,
      levelId: "w1_l001",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("w1_evt_001").update({
      delta: 99999,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("w1_evt_001").delete()
  );

  // Achievement create & claim update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("achievements").doc("first_win").set({
      userId: ALICE_UID,
      achievementId: "first_win",
      claimed: false,
      unlockedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("achievements").doc("first_win").update({
      claimed: true,
    })
  );
});

test("Leaderboard scoped query succeeds; forging another user's entry fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("leaderboards").doc(`1_${ALICE_UID}`).set({
      userId: ALICE_UID,
      displayName: "Alice",
      worldId: 1,
      score: 4500,
      stars: 12,
      globalLevel: 3,
      vehicleId: "hw_swift",
      updatedAt: ts,
    })
  );

  // Matches Kotlin repository query: .whereEqualTo("worldId", 1).orderBy("score", DESC).limit(25)
  await assertSucceeds(
    bobDb.collection("leaderboards").where("worldId", "==", 1).orderBy("score", "desc").limit(25).get()
  );

  // Cross-user spoof rejected
  await assertFails(
    bobDb.collection("leaderboards").doc(`1_${ALICE_UID}`).update({
      score: 100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Wrong document ID prefix rejected
  await assertFails(
    bobDb.collection("leaderboards").doc(`2_${BOB_UID}`).set({
      userId: BOB_UID,
      displayName: "Bob",
      worldId: 1,
      score: 999,
      stars: 3,
      globalLevel: 1,
      vehicleId: "hw_swift",
      updatedAt: ts,
    })
  );
});
