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
  await assertFails(
    unauthDb.collection("carts").where("memberUids", "array-contains", ALICE_UID).orderBy("updatedAt", "desc").limit(15).get()
  );
  await assertFails(unauthDb.collection("carts").doc(CART_ID).set(validCartPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("cart_invites").doc(INVITE_CODE).get());
  await assertFails(unauthDb.collection("cart_invites").get());
  await assertFails(
    unauthDb.collection("carts").doc(CART_ID).collection("items").doc(ITEM_ID)
      .set(validItemPayload(ALICE_UID, [ALICE_UID], CART_ID))
  );
});

test("Owner: paginated ordered queries, batch writes, and atomic cart deletion succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const cartRef = aliceDb.collection("carts").doc(CART_ID);
  const inviteRef = aliceDb.collection("cart_invites").doc(INVITE_CODE);
  const itemRef = cartRef.collection("items").doc(ITEM_ID);
  const item2Ref = cartRef.collection("items").doc("item_egg");

  const createBatch = aliceDb.batch();
  createBatch.set(cartRef, validCartPayload(ALICE_UID));
  createBatch.set(inviteRef, {
    cartId: CART_ID,
    ownerId: ALICE_UID,
    cartName: "Despensa Semanal",
    createdAt: new Date(Date.now() - 2000),
  });
  createBatch.set(itemRef, validItemPayload(ALICE_UID, [ALICE_UID], CART_ID));
  createBatch.set(item2Ref, {
    ...validItemPayload(ALICE_UID, [ALICE_UID], CART_ID),
    productId: "huevo_30",
    name: "Huevo 30 pzas",
    category: "Abarrotes",
  });
  await assertSucceeds(createBatch.commit());

  // Mirrors paginated CartRepository.observeCarts query
  await assertSucceeds(
    aliceDb.collection("carts")
      .where("memberUids", "array-contains", ALICE_UID)
      .orderBy("updatedAt", "desc")
      .limit(15)
      .get()
  );

  // Mirrors paginated CartRepository.observeCartItems query
  await assertSucceeds(
    cartRef.collection("items")
      .where("memberUids", "array-contains", ALICE_UID)
      .orderBy("checked", "asc")
      .orderBy("category", "asc")
      .orderBy("name", "asc")
      .limit(30)
      .get()
  );

  // Unfiltered queries without memberUids must fail
  await assertFails(aliceDb.collection("carts").orderBy("updatedAt", "desc").limit(15).get());
  await assertFails(cartRef.collection("items").limit(30).get());

  // Atomic delete batch (items + invite + cart)
  const delBatch = aliceDb.batch();
  delBatch.delete(itemRef);
  delBatch.delete(item2Ref);
  delBatch.delete(inviteRef);
  delBatch.delete(cartRef);
  await assertSucceeds(delBatch.commit());
});

test("Family sharing: Bob joins via verified invite, collaborates, and can safely leave without deleting Alice's cart", async () => {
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
  await assertFails(bobDb.collection("cart_invites").get());
  await assertFails(bobDb.collection("carts").doc(CART_ID).get());

  const inviteSnap = await assertSucceeds(bobDb.collection("cart_invites").doc(INVITE_CODE).get());
  const targetCartId = inviteSnap.data().cartId;
  await assertSucceeds(
    bobDb.collection("carts").doc(targetCartId).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot kick Alice (owner) or delete Alice's cart
  await assertFails(
    bobDb.collection("carts").doc(targetCartId).update({
      memberUids: [BOB_UID],
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(bobDb.collection("carts").doc(targetCartId).delete());

  // Bob can safely remove only himself
  await assertSucceeds(
    bobDb.collection("carts").doc(targetCartId).update({
      memberUids: [ALICE_UID],
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Once Bob leaves, he loses read access
  await assertFails(bobDb.collection("carts").doc(targetCartId).get());
});

test("Security guards: Eve cannot access, hijack, or inject shadow/@DocumentId fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("carts").doc(CART_ID).set(validCartPayload(ALICE_UID)));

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

  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  await assertFails(
    eveDb.collection("carts").where("memberUids", "array-contains", ALICE_UID).orderBy("updatedAt", "desc").limit(15).get()
  );
  await assertFails(eveDb.collection("carts").doc(CART_ID).get());
  await assertFails(
    eveDb.collection("carts").doc(CART_ID).update({
      memberUids: [ALICE_UID, EVE_UID],
      updatedAt: new Date(Date.now() - 200),
    })
  );
});
