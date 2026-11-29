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

function sampleProductPayload(uid, created) {
  return {
    userId: uid,
    name: "Jarum Mesin High Speed Okachi (DBX1)",
    variants: [
      { id: "v1_9", size: "9", modal: 15000, jual: 18000, stock: 12 },
      { id: "v1_14", size: "14", modal: 15000, jual: 18000, stock: 25 },
    ],
    createdAt: created,
    updatedAt: created,
  };
}

test("Unauthenticated user: cannot read or write products or transactions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").doc("p1").set(
      sampleProductPayload(ALICE_UID, created)
    )
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get());
});

test("Authenticated owner: valid product create, list, and partial updates succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create product (Kotlin-aligned payload, no top-level 'id')
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p1").set(
      sampleProductPayload(ALICE_UID, created)
    )
  );

  // List subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").get()
  );

  // Edit product name & variants
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p1").update({
      name: "Jarum Okachi DBX1 Baru",
      variants: [
        { id: "v1_9", size: "9", modal: 15000, jual: 18500, stock: 10 },
      ],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Stock adjustment update (variants + updatedAt only)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p1").update({
      variants: [
        { id: "v1_9", size: "9", modal: 15000, jual: 18500, stock: 15 },
      ],
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Product security bounds: rejects shadow fields, immutable mutation, invalid stock, future timestamps, and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p1").set(
      sampleProductPayload(ALICE_UID, created)
    )
  );

  // Ghost / @DocumentId field rejected on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p2").set({
      id: "p2",
      ...sampleProductPayload(ALICE_UID, created),
    })
  );

  // Empty variants rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p3").set({
      userId: ALICE_UID,
      name: "Produk Kosong",
      variants: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Negative stock rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p4").set({
      userId: ALICE_UID,
      name: "Produk Negatif",
      variants: [{ id: "v1", size: "9", modal: 1000, jual: 2000, stock: -1 }],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p5").set(
      sampleProductPayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Immutable createdAt cannot be mutated on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").doc("p1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("products").doc("p1").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("products").doc("p1").delete());
});

test("Transactions: valid masuk/keluar and atomic batch succeed; orphaned, tampered, or cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Atomic batch: create product + initial transaction (tests existsAfter)
  const batch = aliceDb.batch();
  const pRef = aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p_batch");
  const tRef = aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("t_batch");
  batch.set(pRef, sampleProductPayload(ALICE_UID, created));
  batch.set(tRef, {
    userId: ALICE_UID,
    productId: "p_batch",
    productName: "Jarum Mesin High Speed Okachi (DBX1)",
    variantId: "v1_14",
    variantSize: "14",
    type: "masuk",
    qty: 10,
    price: 15000,
    modalPrice: 15000,
    total: 150000,
    notes: "Restock supplier",
    createdAt: created,
  });
  await assertSucceeds(batch.commit());

  // Transaction without optional notes (omitted)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("t_keluar").set({
      userId: ALICE_UID,
      productId: "p_batch",
      productName: "Jarum Mesin High Speed Okachi (DBX1)",
      variantId: "v1_14",
      variantSize: "14",
      type: "keluar",
      qty: 2,
      price: 18000,
      modalPrice: 15000,
      total: 36000,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Orphaned transaction (non-existent product) rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("t_orphan").set({
      userId: ALICE_UID,
      productId: "nonexistent_prod",
      productName: "Ghost",
      variantId: "v1",
      variantSize: "9",
      type: "masuk",
      qty: 1,
      price: 1000,
      modalPrice: 1000,
      total: 1000,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Tampered total != qty * price rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("t_tamper").set({
      userId: ALICE_UID,
      productId: "p_batch",
      productName: "Jarum Mesin High Speed Okachi (DBX1)",
      variantId: "v1_14",
      variantSize: "14",
      type: "keluar",
      qty: 2,
      price: 18000,
      modalPrice: 15000,
      total: 100,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Transactions are immutable (update rejected)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("t_keluar").update({
      qty: 99,
    })
  );

  // Cross-user read rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").get());
});
