const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_store_owner";
const BOB_UID = "bob_other_owner";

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

test("Unauthenticated users cannot read or write any store data", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("store").doc("profile").set({
      userId: ALICE_UID,
      storeName: "Blocked",
      ownerName: "Hacker",
      currency: "PKR",
      language: "en",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("One Google account = one store ('profile') and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Valid single store profile succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("store").doc("profile").set({
      userId: ALICE_UID,
      storeName: "Soomro General Store",
      ownerName: "Zahid Soomro",
      country: "Pakistan",
      city: "Karachi",
      currency: "PKR",
      language: "ur",
      address: "Main Bazaar",
      phone: "03001234567",
      taxPercent: 0,
      receiptFooter: "Thank you for shopping!",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Second store doc ID is rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("store").doc("branch_2").set({
      userId: ALICE_UID,
      storeName: "Second Branch",
      ownerName: "Zahid",
      currency: "PKR",
      language: "en",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or overwrite Alice's store
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("store").doc("profile").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("store").doc("profile").update({
      storeName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Products: valid create, partial update, shadow field reject, future timestamp reject", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Basmati Rice 5kg",
      barcode: "8961001001001",
      category: "Grocery",
      purchasePrice: 1200,
      sellingPrice: 1450,
      wholesalePrice: 1380,
      unit: "Packet",
      currentStock: 20,
      minStock: 5,
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_1").update({
      currentStock: 18,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List succeeds on user-scoped subcollection
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("products").get());

  // Shadow/extra 'id' field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_2").set({
      id: "prod_2",
      userId: ALICE_UID,
      name: "Sugar",
      purchasePrice: 100,
      sellingPrice: 120,
      unit: "Kilogram",
      currentStock: 10,
      minStock: 2,
      status: "ACTIVE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("prod_3").set({
      userId: ALICE_UID,
      name: "Salt",
      purchasePrice: 40,
      sellingPrice: 60,
      unit: "Packet",
      currentStock: 15,
      minStock: 5,
      status: "ACTIVE",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Immutable payments and stock movements cannot be overwritten or deleted", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1").set({
      userId: ALICE_UID,
      partyType: "CUSTOMER",
      partyId: "cust_1",
      partyName: "Ali Khan",
      direction: "IN",
      amount: 500,
      paymentMethod: "CASH",
      referenceNote: "Partial Udhaar recovery",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1").update({
      amount: 50,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1").delete());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("mov_1").set({
      userId: ALICE_UID,
      productId: "prod_1",
      productName: "Basmati Rice 5kg",
      movementType: "STOCK_OUT",
      quantityDelta: -2,
      reason: "POS Sale INV-1001",
      referenceId: "sale_1",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("mov_1").delete());
});

test("Sales terminal status locking prevents edits after RETURNED", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sales").doc("sale_1").set({
      userId: ALICE_UID,
      invoiceNumber: "INV-1001",
      subtotal: 1450,
      discountAmount: 0,
      taxAmount: 0,
      grandTotal: 1450,
      costOfGoodsSold: 1200,
      grossProfit: 250,
      paidAmount: 1450,
      remainingBalance: 0,
      paymentMethod: "CASH",
      status: "COMPLETED",
      itemCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid transition COMPLETED -> RETURNED succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sales").doc("sale_1").update({
      status: "RETURNED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Any further update after RETURNED is rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sales").doc("sale_1").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
