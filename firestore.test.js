const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_repuestos_123";
const BOB_UID = "bob_repuestos_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

function validProductPayload(userId, now) {
  return {
    userId,
    title: "Pastillas de freno delanteras Toyota Corolla 2015-2020",
    description: "Juego de pastillas cerámicas de alta duración, nuevas en su caja.",
    sku: "TY-04465-02220",
    vehicleCompatibility: "Toyota Corolla 1.8L 2015-2020",
    costUsd: 18.5,
    salePriceUsd: 32.0,
    stock: 6,
    lowStockThreshold: 2,
    channels: ["ML", "FB"],
    photoUrls: ["https://http2.mlstatic.com/D_NQ_NP_123456-MLV.jpg"],
    localPhotoIds: [],
    mlUrl: "https://articulo.mercadolibre.com.ve/MLV-123456789",
    mlItemId: "MLV123456789",
    createdAt: now,
    updatedAt: now,
  };
}

function validSalePayload(userId, productId, now) {
  return {
    userId,
    productId,
    productTitle: "Pastillas de freno delanteras Toyota Corolla 2015-2020",
    productThumbUrl: "https://http2.mlstatic.com/D_NQ_NP_123456-MLV.jpg",
    quantity: 2,
    unitCostUsd: 18.5,
    unitSalePriceUsd: 32.0,
    totalRevenueUsd: 64.0,
    totalProfitUsd: 27.0,
    channel: "ML",
    dayKey: "2026-12-13",
    customerNote: "Envío por Zoom Valencia",
    soldAt: now,
  };
}

test("Unauthenticated user cannot read or write products, photos, or sales", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/products`)
      .doc("prod_1")
      .set(validProductPayload(ALICE_UID, now))
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/sales`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_1")
      .set(validSalePayload(ALICE_UID, "prod_1", now))
  );
});

test("Authenticated owner: valid product create, stock update, details update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/products`)
      .doc("prod_1")
      .set(validProductPayload(ALICE_UID, created))
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/products`).get());

  // Stock deduction action
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").update({
      stock: 4,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Full details update action (createdAt preserved)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").update({
      title: "Pastillas de freno cerámicas Toyota Corolla",
      salePriceUsd: 34.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").delete()
  );
});

test("Rejects invalid product payloads, @DocumentId 'id', ghost fields, and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // @DocumentId 'id' key forbidden
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/products`)
      .doc("prod_bad_id")
      .set({
        id: "prod_bad_id",
        ...validProductPayload(ALICE_UID, created),
      })
  );

  // Ghost field forbidden
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/products`)
      .doc("prod_ghost")
      .set({
        ...validProductPayload(ALICE_UID, created),
        isAdminApproved: true,
      })
  );

  // Invalid channel
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/products`)
      .doc("prod_bad_channel")
      .set({
        ...validProductPayload(ALICE_UID, created),
        channels: ["AMAZON"],
      })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/products`)
      .doc("prod_future")
      .set(validProductPayload(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Seed valid product then attempt createdAt mutation
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/products`)
      .doc("prod_1")
      .set(validProductPayload(ALICE_UID, created))
  );

  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Bob cannot access or modify Alice's products, photos, or sales", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection(`users/${ALICE_UID}/products`)
      .doc("prod_alice")
      .set(validProductPayload(ALICE_UID, created));
    await db
      .collection(`users/${ALICE_UID}/products/prod_alice/photos`)
      .doc("photo_1")
      .set({
        userId: ALICE_UID,
        productId: "prod_alice",
        imageBase64: "data_base64_sample_string_12345",
        orderIndex: 0,
        createdAt: created,
      });
    await db
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_alice")
      .set(validSalePayload(ALICE_UID, "prod_alice", created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertFails(bobDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/products`).doc("prod_alice").get()
  );
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/products`)
      .doc("prod_alice")
      .update({ stock: 0, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/products`).doc("prod_alice").delete()
  );
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/products/prod_alice/photos`).get()
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/sales`).get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/sales`).doc("sale_alice").delete()
  );
});

test("ProductPhoto subcollection: owner create/list/delete and mismatch guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/products/prod_1/photos`)
      .doc("photo_1")
      .set({
        userId: ALICE_UID,
        productId: "prod_1",
        imageBase64: "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAA==",
        orderIndex: 0,
        createdAt: now,
      })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products/prod_1/photos`).get()
  );

  // Mismatched productId rejected
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/products/prod_1/photos`)
      .doc("photo_2")
      .set({
        userId: ALICE_UID,
        productId: "other_prod",
        imageBase64: "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAA==",
        orderIndex: 1,
        createdAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/products/prod_1/photos`)
      .doc("photo_1")
      .delete()
  );
});

test("SaleRecord: owner create, query, delete, and invalid bounds check", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_1")
      .set(validSalePayload(ALICE_UID, "prod_1", now))
  );

  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .where("dayKey", "==", "2026-12-13")
      .get()
  );

  // Invalid dayKey format rejected
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_bad_date")
      .set({
        ...validSalePayload(ALICE_UID, "prod_1", now),
        dayKey: "13-12-2026",
      })
  );

  // Zero quantity rejected
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_zero_qty")
      .set({
        ...validSalePayload(ALICE_UID, "prod_1", now),
        quantity: 0,
      })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/sales`).doc("sale_1").delete()
  );
});
