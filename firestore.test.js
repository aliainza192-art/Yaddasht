const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validNotePayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "لیست خرید هفتگی",
    body: "یادت نره کیف پارچه‌ای ببری.",
    category: "SHOPPING",
    colorKey: "SAGE",
    noteKind: "MIXED",
    pinned: true,
    archived: false,
    trashed: false,
    tags: ["خرید", "خانه"],
    checklist: [
      { itemId: "item_1", text: "شیر و ماست", done: false, order: 0 },
      { itemId: "item_2", text: "نان سنگک", done: true, order: 1 },
    ],
    createdAt: past,
    updatedAt: past,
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

test("Unauthenticated user cannot read, list, or write notes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set(validNotePayload(ALICE_UID))
  );
});

test("Owner can list empty collection, create, edit, toggle checklist, trash, restore, and delete note", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const notesCol = aliceDb.collection("users").doc(ALICE_UID).collection("notes");

  // Empty collection list query must succeed
  await assertSucceeds(notesCol.get());

  // Create valid note (no @DocumentId id key, no trashedAt)
  await assertSucceeds(notesCol.doc("note_1").set(validNotePayload(ALICE_UID)));

  // Partial update: content + checklist
  await assertSucceeds(
    notesCol.doc("note_1").update({
      title: "لیست خرید آخر هفته",
      checklist: [
        { itemId: "item_1", text: "شیر و ماست", done: true, order: 0 },
        { itemId: "item_2", text: "نان سنگک", done: true, order: 1 },
      ],
      noteKind: "MIXED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Move to trash
  await assertSucceeds(
    notesCol.doc("note_1").update({
      trashed: true,
      archived: false,
      pinned: false,
      trashedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Archive toggle
  await assertSucceeds(
    notesCol.doc("note_1").update({
      trashed: false,
      archived: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Delete permanently
  await assertSucceeds(notesCol.doc("note_1").delete());
});

test("Cross-user read, list, create, update, and delete are strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("notes").doc("bob_note").set(validNotePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobNotes = aliceDb.collection("users").doc(BOB_UID).collection("notes");

  await assertFails(bobNotes.get());
  await assertFails(bobNotes.doc("bob_note").get());
  await assertFails(bobNotes.doc("bob_note").update({ title: "Hijacked", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobNotes.doc("bob_note").delete());
  await assertFails(bobNotes.doc("injected").set(validNotePayload(BOB_UID)));
});

test("Security rule invariants block ghost fields, @DocumentId id key, bad enums, oversized text, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const notesCol = aliceDb.collection("users").doc(ALICE_UID).collection("notes");

  // Extra ghost field
  await assertFails(notesCol.doc("bad_ghost").set(validNotePayload(ALICE_UID, { isAdmin: true })));

  // @DocumentId `id` field must be rejected
  await assertFails(notesCol.doc("bad_id_field").set(validNotePayload(ALICE_UID, { id: "bad_id_field" })));

  // Wrong userId inside body
  await assertFails(notesCol.doc("bad_uid").set(validNotePayload(BOB_UID)));

  // Invalid category enum
  await assertFails(notesCol.doc("bad_cat").set(validNotePayload(ALICE_UID, { category: "UNKNOWN" })));

  // Oversized title (> 120 chars)
  await assertFails(notesCol.doc("bad_title").set(validNotePayload(ALICE_UID, { title: "آ".repeat(121) })));

  // Future timestamp
  await assertFails(
    notesCol.doc("bad_future").set(validNotePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Too many tags (> 10)
  await assertFails(
    notesCol.doc("bad_tags").set(validNotePayload(ALICE_UID, { tags: Array.from({ length: 11 }, (_, i) => `tag${i}`) }))
  );

  // Immutable createdAt change denied on update
  await assertSucceeds(notesCol.doc("note_imm").set(validNotePayload(ALICE_UID)));
  await assertFails(
    notesCol.doc("note_imm").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
