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

function validFilmCreate(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    type: "movie",
    title: "Blade Runner",
    year: "1982",
    rating: 5.0,
    review: "Obra maestra.",
    watched: "2026-11-18",
    addedAt: 1700000000000,
    pos: 1700000000000,
    tmdbId: 78,
    mt: "movie",
    posterPath: "/abc123.jpg",
    cast: ["Harrison Ford", "Rutger Hauer"],
    genres: [878, 18],
    v: 1,
    pending: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write films", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("films").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("films").doc("f_1").set(validFilmCreate(ALICE_UID))
  );
});

test("Authenticated owner can list empty collection and create/update/delete films", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const filmsCol = aliceDb.collection("users").doc(ALICE_UID).collection("films");

  // Empty list query succeeds (no existing() reference in allow list)
  await assertSucceeds(filmsCol.get());

  // Create valid Kotlin-mirrored film payload (no @DocumentId 'id' field)
  await assertSucceeds(filmsCol.doc("f_1").set(validFilmCreate(ALICE_UID)));

  // List non-empty collection succeeds
  await assertSucceeds(filmsCol.get());

  // Partial reorder update succeeds
  await assertSucceeds(
    filmsCol.doc("f_1").update({
      pos: 1700000005000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Edit film fields update succeeds
  await assertSucceeds(
    filmsCol.doc("f_1").update({
      rating: 4.5,
      review: "Revisada",
      v: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete succeeds
  await assertSucceeds(filmsCol.doc("f_1").delete());
});

test("Rejects @DocumentId id field, ghost fields, invalid types, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const filmsCol = aliceDb.collection("users").doc(ALICE_UID).collection("films");

  // Rejects explicit 'id' field
  await assertFails(filmsCol.doc("f_bad_id").set(validFilmCreate(ALICE_UID, { id: "f_bad_id" })));

  // Rejects ghost field
  await assertFails(filmsCol.doc("f_ghost").set(validFilmCreate(ALICE_UID, { isAdmin: true })));

  // Rejects out-of-bounds rating
  await assertFails(filmsCol.doc("f_rating").set(validFilmCreate(ALICE_UID, { rating: 6.0 })));

  // Rejects tampered future timestamp
  await assertFails(
    filmsCol.doc("f_future").set(validFilmCreate(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Create valid doc then reject mutating createdAt or userId
  await assertSucceeds(filmsCol.doc("f_imm").set(validFilmCreate(ALICE_UID)));
  await assertFails(
    filmsCol.doc("f_imm").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    filmsCol.doc("f_imm").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Bob cannot read, create, update, or delete Alice's films", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("films").doc("f_alice")
      .set(validFilmCreate(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceFilms = bobDb.collection("users").doc(ALICE_UID).collection("films");

  await assertFails(aliceFilms.get());
  await assertFails(aliceFilms.doc("f_alice").get());
  await assertFails(aliceFilms.doc("f_new").set(validFilmCreate(BOB_UID)));
  await assertFails(aliceFilms.doc("f_alice").update({ title: "Hijacked", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(aliceFilms.doc("f_alice").delete());
});
