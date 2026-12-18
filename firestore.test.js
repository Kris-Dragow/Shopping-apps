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
const EVE_UID = "eve_789";
const CART_ID = "cart_weekly";
const ITEM_ID = "item_milk";
const INVITE_CODE = "FAM123AB";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCartPayload(ownerId, now = new Date(Date.now() - 2000), inviteCode = INVITE_CODE) {
  return {
    ownerId,
    memberUids: [ownerId],
    inviteCode,
    name: "Despensa Semanal",
    budgetLimit: 1500.0,
    preferredStore: "AUTO",
    createdAt: now,
    updatedAt: now,
  };
}

function validItemPayload(ownerId, memberUids, cartId, now = new Date(Date.now() - 2000)) {
  return {
    ownerId,
    memberUids,
    cartId,
    productId: "lala_entera_1l",
    barcode: "7501020548228",
    name: "Leche Lala Entera 1L",
    brand: "Lala",
    category: "Lácteos",
    unit: "1 L",
    quantity: 2,
    checked: false,
    priceAlsuper: 26.5,
    priceWalmart: 28.0,
    priceChedraui: 24.9,
    priceSoriana: 27.5,
    priceHeb: 27.0,
    priceCostco: 22.9,
    priceAurrera: 25.5,
    promoNote: "Caja Costco $22.90/L",
    cheaperAltName: "Leche Selecto 1L",
    cheaperAltPrice: 20.5,
    cheaperAltStore: "CHEDRAUI",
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

test("Unauthenticated user: cannot read or write carts, invites, or items", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("carts").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("carts").doc(CART_ID).set(validCartPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("cart_invites").doc(INVITE_CODE).get());
  await assertFails(unauthDb.collection("cart_invites").get());
  await assertFails(
    unauthDb.collection("carts").doc(CART_ID).collection("items").doc(ITEM_ID)
      .set(validItemPayload(ALICE_UID, [ALICE_UID], CART_ID))
  );
});

test("Owner: create cart + invite + items, list with array-contains, and update items", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const cartRef = aliceDb.collection("carts").doc(CART_ID);
  const inviteRef = aliceDb.collection("cart_invites").doc(INVITE_CODE);
  const itemRef = cartRef.collection("items").doc(ITEM_ID);

  await assertSucceeds(cartRef.set(validCartPayload(ALICE_UID)));
  await assertSucceeds(inviteRef.set({
    cartId: CART_ID,
    ownerId: ALICE_UID,
    cartName: "Despensa Semanal",
    createdAt: new Date(Date.now() - 2000),
  }));
  await assertSucceeds(aliceDb.collection("carts").where("memberUids", "array-contains", ALICE_UID).get());

  await assertSucceeds(itemRef.set(validItemPayload(ALICE_UID, [ALICE_UID], CART_ID)));
  await assertSucceeds(cartRef.collection("items").where("memberUids", "array-contains", ALICE_UID).get());

  await assertSucceeds(itemRef.update({ checked: true, updatedAt: new Date(Date.now() - 500) }));
  await assertSucceeds(itemRef.update({ quantity: 5, updatedAt: new Date(Date.now() - 400) }));
  await assertSucceeds(cartRef.update({ preferredStore: "COSTCO", budgetLimit: 2200, updatedAt: new Date(Date.now() - 300) }));
});

test("Family sharing: Bob joins via invite code, syncs memberUids onto items, and collaborates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const cartRef = aliceDb.collection("carts").doc(CART_ID);
  await assertSucceeds(cartRef.set(validCartPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("cart_invites").doc(INVITE_CODE).set({
    cartId: CART_ID,
    ownerId: ALICE_UID,
    cartName: "Despensa Semanal",
    createdAt: new Date(Date.now() - 2000),
  }));
  await assertSucceeds(cartRef.collection("items").doc(ITEM_ID).set(validItemPayload(ALICE_UID, [ALICE_UID], CART_ID)));

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  // Bob cannot list invites or read cart before joining
  await assertFails(bobDb.collection("cart_invites").get());
  await assertFails(bobDb.collection("carts").doc(CART_ID).get());

  // Bob looks up exact invite code, then joins cart
  const inviteSnap = await assertSucceeds(bobDb.collection("cart_invites").doc(INVITE_CODE).get());
  const targetCartId = inviteSnap.data().cartId;
  await assertSucceeds(
    bobDb.collection("carts").doc(targetCartId).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Now Bob can read cart, sync memberUids onto item, check items, and add items
  await assertSucceeds(bobDb.collection("carts").doc(targetCartId).get());
  await assertSucceeds(
    bobDb.collection("carts").doc(targetCartId).collection("items").doc(ITEM_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    bobDb.collection("carts").doc(targetCartId).collection("items").doc(ITEM_ID).update({
      checked: true,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    bobDb.collection("carts").doc(targetCartId).collection("items").doc("item_bread")
      .set(validItemPayload(ALICE_UID, [ALICE_UID, BOB_UID], targetCartId))
  );

  // Bob cannot delete Alice's cart (only owner can delete cart)
  await assertFails(bobDb.collection("carts").doc(targetCartId).delete());
});

test("Security guards: Eve cannot access, hijack, or inject shadow/@DocumentId fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("carts").doc(CART_ID).set(validCartPayload(ALICE_UID)));

  // Reject ghost field & @DocumentId id field
  await assertFails(
    aliceDb.collection("carts").doc("cart_bad").set({
      ...validCartPayload(ALICE_UID, new Date(Date.now() - 2000), "BADCODE1"),
      isAdmin: true,
    })
  );
  await assertFails(
    aliceDb.collection("carts").doc(CART_ID).collection("items").doc("bad_id").set({
      ...validItemPayload(ALICE_UID, [ALICE_UID], CART_ID),
      id: "bad_id",
    })
  );

  // Eve cannot join without an existing invite or list Alice's carts
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  await assertFails(eveDb.collection("carts").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(eveDb.collection("carts").doc(CART_ID).get());
  await assertFails(
    eveDb.collection("carts").doc(CART_ID).update({
      memberUids: [ALICE_UID, EVE_UID],
      updatedAt: new Date(Date.now() - 200),
    })
  );
});
