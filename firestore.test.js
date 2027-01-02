const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "demo-shop-ticker-test";
const DB_ID = "ai-studio-android-daycart-56290ac5-4e17-4e2e-ad72-c6d99b5fe49e";
let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync("firestore.rules", "utf8"),
      host: "127.0.0.1",
      port: 8085,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

const serverTs = () => new Date();

function validListPayload(overrides = {}) {
  const now = serverTs();
  return {
    title: "Weekly Groceries",
    pinned: false,
    clientCreatedAt: 1700000000000,
    clientUpdatedAt: 1700000000000,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validItemPayload(overrides = {}) {
  const now = serverTs();
  return {
    listSyncId: "l_1",
    name: "Butter",
    note: "Unsalted",
    quantity: 2,
    unit: "packs",
    category: "DAIRY",
    checked: false,
    sortOrder: 0,
    clientCreatedAt: 1700000000000,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("unauthenticated users cannot read or write any user document", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore(DB_ID);
  await assertFails(unauthDb.doc("users/alice").get());
  await assertFails(unauthDb.doc("users/alice/shoppingLists/l_1").set(validListPayload()));
  await assertFails(unauthDb.collection("users/alice/shoppingLists").get());
});

test("owner can create, read, list, update, and delete shopping lists", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const ref = aliceDb.doc("users/alice/shoppingLists/l_1");
  const initialCreatedAt = new Date(Date.now() - 5000);
  await assertSucceeds(ref.set(validListPayload({ createdAt: initialCreatedAt, updatedAt: initialCreatedAt })));
  await assertSucceeds(ref.get());
  await assertSucceeds(aliceDb.collection("users/alice/shoppingLists").get());
  await assertSucceeds(ref.update({ title: "Sunday Market", updatedAt: serverTs() }));
  await assertSucceeds(ref.delete());
});

test("cross-user access is strictly denied for read, list, write, and delete", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const bobDb = testEnv.authenticatedContext("bob").firestore(DB_ID);
  const aliceRef = aliceDb.doc("users/alice/shoppingLists/l_1");
  await assertSucceeds(aliceRef.set(validListPayload()));

  await assertFails(bobDb.doc("users/alice/shoppingLists/l_1").get());
  await assertFails(bobDb.collection("users/alice/shoppingLists").get());
  await assertFails(bobDb.doc("users/alice/shoppingLists/l_1").update({ title: "Hacked", updatedAt: serverTs() }));
  await assertFails(bobDb.doc("users/alice/shoppingLists/l_1").delete());
  await assertFails(bobDb.doc("users/alice").get());
});

test("users cannot list root users collection", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
  await assertFails(aliceDb.collection("users").get());
});

test("rejects extra keys like id and rejects oversized strings", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
  await assertFails(
    aliceDb.doc("users/alice/shoppingLists/l_bad").set(validListPayload({ id: "l_bad" }))
  );
  await assertFails(
    aliceDb.doc("users/alice/shoppingLists/l_long").set(validListPayload({ title: "x".repeat(161) }))
  );
});

test("rejects mutating createdAt or setting future updatedAt", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const ref = aliceDb.doc("users/alice/shoppingLists/l_1");
  const past = new Date(Date.now() - 10000);
  await assertSucceeds(ref.set(validListPayload({ createdAt: past, updatedAt: past })));

  await assertFails(ref.update({ createdAt: new Date(Date.now() - 1000), updatedAt: serverTs() }));
  await assertFails(ref.update({ title: "Future", updatedAt: new Date(Date.now() + 600000) }));
});

test("owner can write and update shopping items with valid fields", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const itemRef = aliceDb.doc("users/alice/shoppingItems/i_1");
  await assertSucceeds(itemRef.set(validItemPayload()));
  await assertSucceeds(itemRef.update({ checked: true, checkedAtMs: 1700000005000, updatedAt: serverTs() }));
  await assertFails(aliceDb.doc("users/alice/shoppingItems/i_bad").set(validItemPayload({ quantity: -1 })));
});

test("owner can manage profile doc, notes, audit records, templates, and custom categories", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const now = serverTs();

  await assertSucceeds(
    aliceDb.doc("users/alice").set({
      displayName: "Alice",
      email: "alice@example.com",
      schemaVersion: 1,
      lastSyncRevision: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.doc("users/alice/notes/n_1").set({
      header: "Recipe",
      body: "Eggs and flour",
      clientCreatedAt: 1700000000000,
      clientUpdatedAt: 1700000000000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.doc("users/alice/auditRecords/a_1").set({
      listSyncId: "l_1",
      listTitle: "Weekly Groceries",
      itemName: "Milk",
      quantity: 1,
      unit: "l",
      category: "DAIRY",
      shoppedAtMs: 1700000000000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.doc("users/alice/templates/t_1").set({
      title: "Essentials",
      clientCreatedAt: 1700000000000,
      clientUpdatedAt: 1700000000000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.doc("users/alice/templateItems/ti_1").set({
      templateSyncId: "t_1",
      name: "Bread",
      note: "",
      quantity: 1,
      unit: "pack",
      category: "BAKERY",
      sortOrder: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.doc("users/alice/customCategories/c_1").set({
      code: "CUSTOM_PETS",
      label: "Pets",
      colorIndex: 2,
      createdAt: now,
      updatedAt: now,
    })
  );
});

function validRecipePayload(overrides = {}) {
  const now = serverTs();
  return {
    title: "Crispy Garlic Noodles",
    summary: "Quick 15-minute weeknight noodles",
    sourceUrl: "https://www.tiktok.com/@chef/video/123456",
    sourcePlatform: "TIKTOK",
    sourceCaption: "Boil noodles, sear garlic butter.",
    servings: 2,
    desiredServings: 4,
    prepTimeMinutes: 5,
    cookTimeMinutes: 10,
    mealPlanDay: "MON",
    ingredientsJson: '[{"name":"Ramen noodles","quantity":2,"unit":"packs","category":"PANTRY","prepNote":""}]',
    stepsJson: '[{"stepNumber":1,"title":"Boil","instruction":"Cook noodles 3 minutes.","durationMinutes":3}]',
    completedStepNumbersCsv: "1",
    clientCreatedAt: 1700000000000,
    clientUpdatedAt: 1700000000000,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("owner can create, read, list, update, and delete saved recipes", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const ref = aliceDb.doc("users/alice/recipes/r_1");
  const past = new Date(Date.now() - 5000);
  await assertSucceeds(ref.set(validRecipePayload({ createdAt: past, updatedAt: past })));
  await assertSucceeds(ref.get());
  await assertSucceeds(aliceDb.collection("users/alice/recipes").get());
  await assertSucceeds(
    ref.update({
      desiredServings: 6,
      mealPlanDay: "FRI",
      completedStepNumbersCsv: "1,2",
      clientUpdatedAt: 1700000005000,
      updatedAt: serverTs(),
    })
  );
  await assertSucceeds(ref.delete());
});

test("unauthenticated and cross-user access to recipes is denied, and validation rules apply", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const bobDb = testEnv.authenticatedContext("bob").firestore(DB_ID);
  const unauthDb = testEnv.unauthenticatedContext().firestore(DB_ID);

  const past = new Date(Date.now() - 10000);
  const ref = aliceDb.doc("users/alice/recipes/r_1");
  await assertSucceeds(ref.set(validRecipePayload({ createdAt: past, updatedAt: past })));

  await assertFails(unauthDb.doc("users/alice/recipes/r_1").get());
  await assertFails(unauthDb.doc("users/alice/recipes/r_2").set(validRecipePayload()));

  await assertFails(bobDb.doc("users/alice/recipes/r_1").get());
  await assertFails(bobDb.collection("users/alice/recipes").get());
  await assertFails(bobDb.doc("users/alice/recipes/r_1").update({ title: "Hacked", updatedAt: serverTs() }));
  await assertFails(bobDb.doc("users/alice/recipes/r_1").delete());

  await assertFails(ref.update({ createdAt: serverTs(), updatedAt: serverTs() }));
  await assertFails(ref.update({ title: "Future", updatedAt: new Date(Date.now() + 600000) }));
  await assertFails(aliceDb.doc("users/alice/recipes/r_bad_servings").set(validRecipePayload({ servings: 0 })));
  await assertFails(aliceDb.doc("users/alice/recipes/r_bad_title").set(validRecipePayload({ title: "x".repeat(161) })));
});

test("owner can create, update, list, and delete workspace accounts and scope lists, notes, and audits", async () => {
  const aliceDb = testEnv.authenticatedContext("alice").firestore(DB_ID);
  const bobDb = testEnv.authenticatedContext("bob").firestore(DB_ID);
  const unauthDb = testEnv.unauthenticatedContext().firestore(DB_ID);
  const past = new Date(Date.now() - 5000);

  const wsRef = aliceDb.doc("users/alice/workspaces/work");
  await assertSucceeds(
    wsRef.set({
      name: "Work",
      iconKey: "WORK",
      colorIndex: 1,
      sortOrder: 0,
      clientCreatedAt: 1700000000000,
      clientUpdatedAt: 1700000000000,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(aliceDb.collection("users/alice/workspaces").get());
  await assertSucceeds(
    wsRef.update({
      name: "Office",
      clientUpdatedAt: 1700000002000,
      updatedAt: serverTs(),
    })
  );

  // Scoped writes with workspaceId
  await assertSucceeds(
    aliceDb.doc("users/alice/shoppingLists/l_ws").set(validListPayload({ workspaceId: "work" }))
  );
  await assertSucceeds(
    aliceDb.doc("users/alice/notes/n_ws").set({
      header: "Meeting supplies",
      body: "Coffee pods",
      workspaceId: "work",
      clientCreatedAt: 1700000000000,
      clientUpdatedAt: 1700000000000,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.doc("users/alice/auditRecords/a_ws").set({
      listSyncId: "l_ws",
      listTitle: "Office Supplies",
      itemName: "Paper",
      quantity: 2,
      unit: "packs",
      category: "OTHER",
      shoppedAtMs: 1700000000000,
      workspaceId: "work",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject cross-user / unauthenticated / invalid workspace payloads
  await assertFails(unauthDb.collection("users/alice/workspaces").get());
  await assertFails(bobDb.doc("users/alice/workspaces/work").get());
  await assertFails(bobDb.doc("users/alice/workspaces/work").update({ name: "Steal", updatedAt: serverTs() }));
  await assertFails(
    aliceDb.doc("users/alice/shoppingLists/l_bad_ws").set(validListPayload({ workspaceId: "bad id!" }))
  );
  await assertFails(
    aliceDb.doc("users/alice/workspaces/ws_bad").set({
      name: "",
      iconKey: "WORK",
      colorIndex: 1,
      sortOrder: 0,
      clientCreatedAt: 1700000000000,
      clientUpdatedAt: 1700000000000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(wsRef.delete());
});


