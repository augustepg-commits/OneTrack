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
const BOB_UID = "bob_colab_456";
const CHARLIE_UID = "charlie_intruder_789";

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

function validProductPayload(userId, now, extra = {}) {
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
    ...extra,
  };
}

function validSalePayload(userId, productId, now, extra = {}) {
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
    ...extra,
  };
}

test("Unauthenticated user cannot read or write products, photos, sales, or invites", async () => {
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
  await assertFails(unauthDb.collection("workspace_invites").doc("RT-ABC123").get());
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

  // Full details update action (createdAt preserved) + warehouseLocation
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").update({
      title: "Pastillas de freno cerámicas Toyota Corolla",
      warehouseLocation: "Estante B-04",
      salePriceUsd: 34.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Oversized warehouseLocation (>120 chars) rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").update({
      warehouseLocation: "X".repeat(121),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Multi-URL (>10 photoUrls), warehouseLocation, and batch creation succeed without arbitrary cap
  const manyPhotoUrls = Array.from({ length: 15 }, (_, idx) => `https://http2.mlstatic.com/D_NQ_NP_${idx}-MLV.jpg`);
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/products`)
      .doc("prod_many_urls")
      .set(
        validProductPayload(ALICE_UID, created, {
          photoUrls: manyPhotoUrls,
          warehouseLocation: "Pasillo 3 · Caja 2",
        })
      )
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_many_urls").delete()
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

test("Cross-user isolation: unrelated Bob cannot access or modify Alice's products, photos, or sales", async () => {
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

  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();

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

  // Pending shipment sale create + owner-only status toggles & order edit
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .set(
        validSalePayload(ALICE_UID, "prod_1", now, {
          customerName: "Carlos Pérez",
          customerPhone: "04141234567",
          orderGroupId: "grp_abc_123",
          isPendingShipment: true,
          wasShipped: false,
          isPaid: false,
        })
      )
  );
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({ isPaid: true })
  );
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({
        quantity: 3,
        unitSalePriceUsd: 30.0,
        totalRevenueUsd: 90.0,
        totalProfitUsd: 34.5,
        channel: "DIRECT",
        customerName: "Carlos A. Pérez",
        customerPhone: "04129876543",
        customerNote: "Carlos A. Pérez · 04129876543 · MRW",
        isPaid: false,
      })
  );
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({ isPendingShipment: false, wasShipped: true })
  );
  // Owner can return a shipped order back to pending shipments
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({ isPendingShipment: true, wasShipped: false })
  );
  // Owner can edit order fields alongside shipment flags
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({
        quantity: 2,
        unitSalePriceUsd: 30.0,
        totalRevenueUsd: 60.0,
        totalProfitUsd: 23.0,
        isPendingShipment: false,
        wasShipped: true,
      })
  );

  // Reject mutating immutable fields (unitCostUsd, productId, soldAt, userId, dayKey, productThumbUrl)
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({ unitCostUsd: 1.0 })
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({ productId: "other_prod" })
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({ dayKey: "2026-12-18" })
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({ isPendingShipment: "no" })
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({ isPaid: "yes" })
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({ wasShipped: "yes" })
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({ quantity: 0 })
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({ customerPhone: null })
  );

  // Reject oversized customer fields or wrong isPaid type on create
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_bad_phone")
      .set(
        validSalePayload(ALICE_UID, "prod_1", now, {
          customerPhone: "9".repeat(41),
          isPendingShipment: true,
        })
      )
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_bad_paid")
      .set(
        validSalePayload(ALICE_UID, "prod_1", now, {
          isPaid: 1,
        })
      )
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_bad_shipped")
      .set(
        validSalePayload(ALICE_UID, "prod_1", now, {
          wasShipped: 1,
        })
      )
  );

  // Other user cannot update Alice's shipment/paid flags or order details
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({ isPendingShipment: false })
  );
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({ isPaid: true })
  );
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ship_1")
      .update({ wasShipped: true })
  );
});

test("Collaborator workflow: email-verified invite acceptance, product/photo edits, least-privilege & revocation", async () => {
  const now = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  // 1. Alice creates an invite for bob.colab@gmail.com
  await assertSucceeds(
    aliceDb.collection("workspace_invites").doc("RT-TEAM99").set({
      ownerUid: ALICE_UID,
      ownerName: "Repuestos Alice",
      ownerEmail: "alice@example.com",
      collaboratorEmail: "bob.colab@gmail.com",
      status: "PENDING",
      createdAt: now,
    })
  );

  // 2. Spoofed / unverified email or wrong user CANNOT read, accept, or self-join
  const unverifiedBobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob.colab@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(unverifiedBobDb.collection("workspace_invites").doc("RT-TEAM99").get());
  await assertFails(
    unverifiedBobDb
      .collection(`users/${ALICE_UID}/collaborators`)
      .doc(BOB_UID)
      .set({
        ownerUid: ALICE_UID,
        collaboratorUid: BOB_UID,
        collaboratorEmail: "bob.colab@gmail.com",
        collaboratorName: "Bob",
        role: "EDITOR",
        inviteCode: "RT-TEAM99",
        joinedAt: new Date(Date.now() - 1000),
      })
  );

  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID, {
    email: "charlie@gmail.com",
    email_verified: true,
  }).firestore();
  await assertFails(charlieDb.collection("workspace_invites").doc("RT-TEAM99").get());
  await assertFails(
    charlieDb
      .collection("workspace_invites")
      .where("collaboratorEmail", "==", "bob.colab@gmail.com")
      .get()
  );

  // 3. Verified Bob CAN discover invite, accept membership, mark invite ACCEPTED, and save joined workspace
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "Bob.Colab@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    bobDb
      .collection("workspace_invites")
      .where("collaboratorEmail", "==", "bob.colab@gmail.com")
      .get()
  );
  await assertSucceeds(
    bobDb.collection(`users/${ALICE_UID}/collaborators`).doc(BOB_UID).set({
      ownerUid: ALICE_UID,
      collaboratorUid: BOB_UID,
      collaboratorEmail: "bob.colab@gmail.com",
      collaboratorName: "Bob Mecánico",
      role: "EDITOR",
      inviteCode: "RT-TEAM99",
      joinedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("workspace_invites").doc("RT-TEAM99").update({
      status: "ACCEPTED",
      acceptedByUid: BOB_UID,
    })
  );
  await assertSucceeds(
    bobDb.collection(`users/${BOB_UID}/joined_workspaces`).doc(ALICE_UID).set({
      ownerUid: ALICE_UID,
      ownerName: "Repuestos Alice",
      ownerEmail: "alice@example.com",
      inviteCode: "RT-TEAM99",
      joinedAt: new Date(Date.now() - 1000),
    })
  );

  // 4. Alice creates an existing product and syncs collaboratorUids = [BOB_UID]
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/products`)
      .doc("prod_shared")
      .set(validProductPayload(ALICE_UID, now, { collaboratorUids: [BOB_UID] }))
  );
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/products/prod_shared/photos`)
      .doc("photo_shared")
      .set({
        userId: ALICE_UID,
        productId: "prod_shared",
        imageBase64: "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAA==",
        orderIndex: 0,
        collaboratorUids: [BOB_UID],
        createdAt: now,
      })
  );

  // 5. Bob CAN list shared products via whereArrayContains, get product/photos, update details, create new product & photo
  await assertSucceeds(
    bobDb
      .collection(`users/${ALICE_UID}/products`)
      .where("collaboratorUids", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    bobDb.collection(`users/${ALICE_UID}/products`).doc("prod_shared").get()
  );
  await assertSucceeds(
    bobDb.collection(`users/${ALICE_UID}/products`).doc("prod_shared").update({
      title: "Pastillas Toyota Corolla Editadas por Bob",
      salePriceUsd: 35.0,
      updatedByUid: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    bobDb
      .collection(`users/${ALICE_UID}/products/prod_shared/photos`)
      .where("collaboratorUids", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    bobDb
      .collection(`users/${ALICE_UID}/products`)
      .doc("prod_by_bob")
      .set(
        validProductPayload(ALICE_UID, new Date(Date.now() - 500), {
          collaboratorUids: [BOB_UID],
          createdByUid: BOB_UID,
          updatedByUid: BOB_UID,
        })
      )
  );
  await assertSucceeds(
    bobDb
      .collection(`users/${ALICE_UID}/products/prod_by_bob/photos`)
      .doc("photo_by_bob")
      .set({
        userId: ALICE_UID,
        productId: "prod_by_bob",
        imageBase64: "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAA==",
        orderIndex: 0,
        collaboratorUids: [BOB_UID],
        createdAt: new Date(Date.now() - 500),
      })
  );

  // 6. Least-privilege: Bob CANNOT delete products, escalate collaboratorUids, or read/write Alice's sales
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/products`).doc("prod_shared").delete()
  );
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/products`).doc("prod_shared").update({
      collaboratorUids: [BOB_UID, CHARLIE_UID],
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/sales`).get());
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_by_bob")
      .set(validSalePayload(ALICE_UID, "prod_shared", new Date(Date.now() - 300)))
  );

  // 7. Alice revokes Bob and strips collaboratorUids -> Bob immediately loses access
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/collaborators`).doc(BOB_UID).delete()
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_shared").update({
      collaboratorUids: [],
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/products`).doc("prod_shared").get()
  );
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/products`).doc("prod_shared").update({
      stock: 99,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("SaleRecord extended fields + documents, expenses, and business_profile rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Extended SaleRecord create + dispatch & partial payment updates
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ext_1")
      .set(
        validSalePayload(ALICE_UID, "prod_1", now, {
          isPendingShipment: true,
          wasShipped: false,
          isPaid: false,
          paymentMethod: "Zelle",
          paidAmountUsd: 10.0,
          commissionRate: 0.13,
        })
      )
  );
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ext_1")
      .update({
        isPendingShipment: false,
        wasShipped: true,
        shippingCarrier: "MRW",
        trackingNumber: "MRW-998877",
        dispatchProofBase64: "/9j/4AAQSkZJRgABAQAAAQ==",
      })
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ext_bad_rate")
      .set(validSalePayload(ALICE_UID, "prod_1", now, { commissionRate: 1.5 }))
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ext_1")
      .update({ paidAmountUsd: -5.0 })
  );
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ext_bs")
      .set(
        validSalePayload(ALICE_UID, "prod_1", now, {
          paymentMethod: "Pago Móvil",
          bsRateType: "EUR",
          bsRateValue: 1006.78,
        })
      )
  );
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ext_bs")
      .update({
        bsRateType: "USDT",
        bsRateValue: 1075.85,
      })
  );
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sales`)
      .doc("sale_ext_bad_bs")
      .set(
        validSalePayload(ALICE_UID, "prod_1", now, {
          bsRateType: "BTC",
          bsRateValue: 100.0,
        })
      )
  );

  // Business documents
  const validDoc = {
    userId: ALICE_UID,
    type: "QUOTATION",
    sequenceNumber: 1,
    docNumber: "COT-0001",
    dateText: "San Diego, 18 de Diciembre 2026",
    customerName: "Carlos Pérez",
    customerAddress: "Valencia",
    customerPhone: "0414-1234567",
    customerTaxId: "V-12345678",
    itemsEncoded: "Mica Stop\\t2\\t35.0000",
    discountUsd: 5.0,
    totalUsd: 65.0,
    note: "Válida por 7 días",
    status: "ACTIVE",
    createdAt: now,
  };
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/documents`).doc("doc_1").set(validDoc)
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/documents`).get()
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/documents`).doc("doc_1").update({ status: "CONVERTED" })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/documents`).doc("doc_1").update({ docNumber: "COT-9999" })
  );
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/documents`).get()
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/documents`).doc("doc_1").delete()
  );

  // Expenses
  const validExpense = {
    userId: ALICE_UID,
    title: "Bolsas de embalaje",
    category: "Embalaje",
    amountUsd: 12.5,
    dayKey: "2026-12-18",
    note: "Pack de 100",
    createdAt: now,
  };
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").set(validExpense)
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_zero").set({
      ...validExpense,
      amountUsd: 0,
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/expenses`).get());
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").delete()
  );

  // Business profile
  const validProfile = {
    userId: ALICE_UID,
    companyName: "Marauno Parts C.A",
    taxId: "J-29766904-3",
    phone: "0412-4431998",
    email: "Maraunopartsca@gmail.com",
    socialHandle: "@maraunopartsca",
    city: "San Diego",
    defaultQuotationNote: "Válida por 7 días.",
    defaultDeliveryNote: "",
    mlCommissionPercent: 14.5,
    pagoMovilInfo: "Banco 0102 · 0412-4431998 · J-29766904-3",
    bankAccountInfo: "Banco Provincial · 0108-1234-56-0000000001",
    binanceInfo: "Pay ID: 987654321",
    updatedAt: now,
  };
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/settings`).doc("business_profile").set(validProfile)
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/settings`).doc("business_profile").set({
      ...validProfile,
      city: "",
    })
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/settings`).doc("business_profile").get()
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/settings`).doc("other_doc").set(validProfile)
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/settings`).doc("business_profile").set({
      ...validProfile,
      mlCommissionPercent: 150,
    })
  );
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/settings`).doc("business_profile").set({
      ...validProfile,
      pagoMovilInfo: "x".repeat(301),
    })
  );
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/settings`).doc("business_profile").get()
  );
});

test("public_catalogs, sanitized items, and customer web_orders rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  const slug = "mi-tienda-alice1";

  const validStore = {
    ownerUid: ALICE_UID,
    storeName: "Mi Tienda Repuestos",
    phone: "0412-1234567",
    city: "Caracas",
    enabled: true,
    createdAt: now,
    updatedAt: now,
  };

  // Owner can publish store
  await assertSucceeds(aliceDb.collection("public_catalogs").doc(slug).set(validStore));
  // Stranger cannot overwrite owner's store
  await assertFails(bobDb.collection("public_catalogs").doc(slug).set({ ...validStore, ownerUid: BOB_UID }));
  // Unauthenticated cannot list stores
  await assertFails(anonDb.collection("public_catalogs").get());
  // Unauthenticated can get enabled store
  await assertSucceeds(anonDb.collection("public_catalogs").doc(slug).get());

  // Owner can publish sanitized item (without costUsd)
  const validItem = {
    ownerUid: ALICE_UID,
    title: "Bujía Iridium",
    description: "Compatible con Corolla",
    sku: "BUJ-001",
    vehicleCompatibility: "Toyota Corolla 2015-2022",
    salePriceUsd: 18.5,
    stock: 6,
    photoUrl: "https://example.com/bujia.jpg",
    updatedAt: now,
  };
  await assertSucceeds(aliceDb.collection(`public_catalogs/${slug}/items`).doc("prod_1").set(validItem));
  // Reject leaking private costUsd field into public catalog
  await assertFails(
    aliceDb.collection(`public_catalogs/${slug}/items`).doc("prod_bad").set({ ...validItem, costUsd: 9.0 })
  );
  // Reject javascript: photoUrl
  await assertFails(
    aliceDb.collection(`public_catalogs/${slug}/items`).doc("prod_xss").set({ ...validItem, photoUrl: "javascript:alert(1)" })
  );
  // Public visitor can list/read items when enabled
  await assertSucceeds(anonDb.collection(`public_catalogs/${slug}/items`).get());
  // Stranger cannot edit items
  await assertFails(bobDb.collection(`public_catalogs/${slug}/items`).doc("prod_1").update({ stock: 999 }));

  // Public visitor can submit a valid web order
  const validOrder = {
    ownerUid: ALICE_UID,
    storeSlug: slug,
    customerName: "Pedro Gómez",
    customerPhone: "0414-7654321",
    customerNote: "Retiro en tienda",
    items: [
      { productId: "prod_1", title: "Bujía Iridium", quantity: 2, unitPriceUsd: 18.5 },
    ],
    itemsSummary: "2x Bujía Iridium",
    estimatedTotalUsd: 37.0,
    status: "NEW",
    createdAt: now,
  };
  await assertSucceeds(anonDb.collection(`public_catalogs/${slug}/web_orders`).doc("ord_web_1").set(validOrder));
  // Reject pre-approved status from visitor
  await assertFails(
    anonDb.collection(`public_catalogs/${slug}/web_orders`).doc("ord_web_bad").set({ ...validOrder, status: "CONFIRMED" })
  );
  // Reject mismatched ownerUid
  await assertFails(
    anonDb.collection(`public_catalogs/${slug}/web_orders`).doc("ord_web_bad2").set({ ...validOrder, ownerUid: BOB_UID })
  );
  // Public visitor and Bob cannot read customer web orders
  await assertFails(anonDb.collection(`public_catalogs/${slug}/web_orders`).doc("ord_web_1").get());
  await assertFails(bobDb.collection(`public_catalogs/${slug}/web_orders`).where("ownerUid", "==", ALICE_UID).get());
  // Owner can list (with ownerUid filter) and update status
  await assertSucceeds(aliceDb.collection(`public_catalogs/${slug}/web_orders`).where("ownerUid", "==", ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection(`public_catalogs/${slug}/web_orders`).doc("ord_web_1").update({ status: "CONVERTED", updatedAt: now })
  );
  // Owner cannot mutate order customer data via partial update rule (only status/updatedAt)
  await assertFails(
    aliceDb.collection(`public_catalogs/${slug}/web_orders`).doc("ord_web_1").update({ estimatedTotalUsd: 1.0 })
  );
  // When store is disabled, public cannot read items or create orders
  await assertSucceeds(aliceDb.collection("public_catalogs").doc(slug).update({ enabled: false, updatedAt: now }));
  await assertFails(anonDb.collection(`public_catalogs/${slug}/items`).get());
  await assertFails(anonDb.collection(`public_catalogs/${slug}/web_orders`).doc("ord_web_closed").set(validOrder));
});

