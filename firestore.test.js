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
const CART_ID = "cart_weekly";
const ITEM_ID = "item_milk";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCartPayload(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    name: "Despensa Semanal",
    budgetLimit: 1500.0,
    preferredStore: "AUTO",
    createdAt: now,
    updatedAt: now,
  };
}

function validItemPayload(uid, cartId, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    cartId: cartId,
    productId: "lala_entera_1l",
    name: "Leche Lala Entera 1L",
    brand: "Lala",
    category: "Lácteos",
    unit: "1 L",
    quantity: 2,
    checked: false,
    priceAlsuper: 26.5,
    priceWalmart: 28.0,
    priceChedraui: 25.9,
    priceSoriana: 27.5,
    promoNote: "2x$48 en Chedraui",
    cheaperAltName: "Leche Selecto Chedraui 1L",
    cheaperAltPrice: 21.5,
    cheaperAltStore: "Chedraui",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user: cannot read or write carts or items", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("carts").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("carts").doc(CART_ID).set(validCartPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("carts")
      .doc(CART_ID)
      .collection("items")
      .doc(ITEM_ID)
      .set(validItemPayload(ALICE_UID, CART_ID))
  );
});

test("Authenticated owner: valid cart and item creation, list, and partial updates succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const cartRef = aliceDb.collection("users").doc(ALICE_UID).collection("carts").doc(CART_ID);
  const itemRef = cartRef.collection("items").doc(ITEM_ID);

  await assertSucceeds(cartRef.set(validCartPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("carts").get());

  await assertSucceeds(itemRef.set(validItemPayload(ALICE_UID, CART_ID)));
  await assertSucceeds(cartRef.collection("items").get());

  // Partial update: toggle checked
  await assertSucceeds(itemRef.update({ checked: true, updatedAt: new Date(Date.now() - 500) }));

  // Partial update: adjust quantity
  await assertSucceeds(itemRef.update({ quantity: 4, updatedAt: new Date(Date.now() - 400) }));

  // Partial update: cart budget & store
  await assertSucceeds(cartRef.update({ budgetLimit: 2000.0, preferredStore: "CHEDRAUI", updatedAt: new Date(Date.now() - 300) }));
});

test("Owner validation guards: rejects shadow fields, @DocumentId id field, future timestamps, and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const cartRef = aliceDb.collection("users").doc(ALICE_UID).collection("carts").doc(CART_ID);
  await assertSucceeds(cartRef.set(validCartPayload(ALICE_UID)));

  // Reject ghost field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("carts").doc("cart_bad").set({
      ...validCartPayload(ALICE_UID),
      isAdmin: true,
    })
  );

  // Reject explicit @DocumentId "id" field
  await assertFails(
    cartRef.collection("items").doc("item_bad_id").set({
      ...validItemPayload(ALICE_UID, CART_ID),
      id: "item_bad_id",
    })
  );

  // Reject orphan item without existing parent cart
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("carts")
      .doc("nonexistent_cart")
      .collection("items")
      .doc("orphan_item")
      .set(validItemPayload(ALICE_UID, "nonexistent_cart"))
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("carts").doc("cart_future").set(
      validCartPayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Reject immutable createdAt modification
  await assertFails(
    cartRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's carts or items", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("carts").doc(CART_ID).set(validCartPayload(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("carts")
      .doc(CART_ID)
      .collection("items")
      .doc(ITEM_ID)
      .set(validItemPayload(ALICE_UID, CART_ID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceCartRef = bobDb.collection("users").doc(ALICE_UID).collection("carts").doc(CART_ID);
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("carts").get());
  await assertFails(aliceCartRef.get());
  await assertFails(aliceCartRef.update({ name: "Hacked", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(aliceCartRef.collection("items").get());
  await assertFails(aliceCartRef.collection("items").doc(ITEM_ID).delete());
});
