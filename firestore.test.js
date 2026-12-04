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

test("Unauthenticated user cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("exchangeBatches").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("purchases").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sales").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exchangeBatches")
      .doc("batch_1")
      .set({
        userId: ALICE_UID,
        exchangeDateMillis: 1700000000000,
        spentRub: 134500,
        receivedCny: 10000,
        remainingCny: 10000,
        effectiveRate: 13.45,
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );
});

test("Cross-user isolation prevents Bob from reading or writing Alice's data", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exchangeBatches")
      .doc("batch_alice")
      .set({
        userId: ALICE_UID,
        exchangeDateMillis: 1700000000000,
        spentRub: 67250,
        receivedCny: 5000,
        remainingCny: 5000,
        effectiveRate: 13.45,
        createdAt: now,
        updatedAt: now,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exchangeBatches")
      .doc("batch_alice")
      .get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("exchangeBatches").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exchangeBatches")
      .doc("batch_alice")
      .update({ remainingCny: 0, updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Owner can manage UserProfile and rejects ghost fields / immutable edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      displayName: "Александр",
      email: "alex@example.com",
      customCategories: ["Автотовары", "Электроника"],
      customPlatforms: ["Авито", "Личная встреча / Наличные"],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    profileRef.update({
      customCategories: ["Автотовары", "Электроника", "Инструменты"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can create ExchangeBatch, PurchaseItem, and SaleRecord matching Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const batchRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("exchangeBatches")
    .doc("batch_1");

  await assertSucceeds(
    batchRef.set({
      userId: ALICE_UID,
      exchangeDateMillis: 1732924800000,
      spentRub: 134500.0,
      receivedCny: 10000.0,
      remainingCny: 10000.0,
      effectiveRate: 13.45,
      note: "Bybit P2P",
      createdAt: created,
      updatedAt: created,
    })
  );

  const purchaseRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("purchases")
    .doc("purchase_1");

  await assertSucceeds(
    purchaseRef.set({
      userId: ALICE_UID,
      purchaseDateMillis: 1732928400000,
      productName: "Видеорегистратор 70mai",
      category: "Автотовары",
      exchangeBatchId: "batch_1",
      exchangeRateUsed: 13.45,
      unitPriceCny: 200.0,
      quantity: 10,
      remainingQuantity: 10,
      agentFeePercent: 5.0,
      totalCnyDeducted: 2100.0,
      deliveryCurrency: "RUB",
      deliveryInputMode: "TOTAL",
      deliveryInputAmount: 5500.0,
      deliveryCostRub: 5500.0,
      baseCostRub: 28245.0,
      totalLandedCostRub: 33745.0,
      landedCostPerUnitRub: 3374.5,
      status: "IN_STOCK",
      note: "Карго Москва",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Simulate atomic batch deduction on exchange batch & partial sale update on purchase
  const batchWrite = aliceDb.batch();
  batchWrite.update(batchRef, {
    remainingCny: 7900.0,
    updatedAt: new Date(Date.now() - 2000),
  });
  batchWrite.update(purchaseRef, {
    remainingQuantity: 8,
    status: "IN_STOCK",
    updatedAt: new Date(Date.now() - 2000),
  });
  const saleRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("sales")
    .doc("sale_1");
  batchWrite.set(saleRef, {
    userId: ALICE_UID,
    purchaseId: "purchase_1",
    productName: "Видеорегистратор 70mai",
    category: "Автотовары",
    saleDateMillis: 1733011200000,
    soldQuantity: 2,
    salePricePerUnitRub: 5900.0,
    platform: "Авито",
    extraExpensesRub: 740.0,
    expensesBreakdown: "Комиссия Авито 5% + упаковка 150 ₽",
    expenseTags: ["Комиссия Авито 5%: 590 ₽", "Упаковка: 150 ₽"],
    grossRevenueRub: 11800.0,
    cogsRub: 6749.0,
    netProfitRub: 4311.0,
    roiPercent: 57.56,
    createdAt: new Date(Date.now() - 2000),
    updatedAt: new Date(Date.now() - 2000),
  });
  await assertSucceeds(batchWrite.commit());

  // List queries succeed for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("exchangeBatches").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("purchases").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sales").get()
  );
});

test("Rejects invalid payloads, @DocumentId 'id' leak, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Reject 'id' field inside document body
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exchangeBatches")
      .doc("batch_bad")
      .set({
        id: "batch_bad",
        userId: ALICE_UID,
        exchangeDateMillis: 1732924800000,
        spentRub: 10000,
        receivedCny: 800,
        remainingCny: 800,
        effectiveRate: 12.5,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject future timestamp (> request.time)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exchangeBatches")
      .doc("batch_future")
      .set({
        userId: ALICE_UID,
        exchangeDateMillis: 1732924800000,
        spentRub: 10000,
        receivedCny: 800,
        remainingCny: 800,
        effectiveRate: 12.5,
        createdAt: new Date(Date.now() + 120000),
        updatedAt: created,
      })
  );

  // Reject negative remainingCny
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("exchangeBatches")
      .doc("batch_neg")
      .set({
        userId: ALICE_UID,
        exchangeDateMillis: 1732924800000,
        spentRub: 10000,
        receivedCny: 800,
        remainingCny: -10,
        effectiveRate: 12.5,
        createdAt: created,
        updatedAt: created,
      })
  );
});

test("Owner can deduct CNY from balance and record CnyDeduction; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const batchRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("exchangeBatches")
    .doc("batch_ded");

  await assertSucceeds(
    batchRef.set({
      userId: ALICE_UID,
      exchangeDateMillis: 1732924800000,
      spentRub: 67250.0,
      receivedCny: 5000.0,
      remainingCny: 5000.0,
      effectiveRate: 13.45,
      createdAt: created,
      updatedAt: created,
    })
  );

  const dedRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("cnyDeductions")
    .doc("ded_1");

  const writeBatch = aliceDb.batch();
  writeBatch.update(batchRef, {
    remainingCny: 4500.0,
    updatedAt: new Date(Date.now() - 1000),
  });
  writeBatch.set(dedRef, {
    userId: ALICE_UID,
    deductionDateMillis: 1733011200000,
    amountCny: 500.0,
    equivalentRub: 6725.0,
    batchId: "batch_ded",
    batchSummary: "Партия от 30.11.2024",
    reason: "Неучтённая покупка",
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(writeBatch.commit());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cnyDeductions").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cnyDeductions").get()
  );
});

test("Owner can write off stock to PersonalUseRecord and update purchase status; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const purchaseRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("purchases")
    .doc("purchase_pu");

  await assertSucceeds(
    purchaseRef.set({
      userId: ALICE_UID,
      purchaseDateMillis: 1732928400000,
      productName: "Компрессор Xiaomi",
      category: "Автотовары",
      exchangeBatchId: "",
      exchangeRateUsed: 13.45,
      unitPriceCny: 150.0,
      quantity: 2,
      remainingQuantity: 2,
      agentFeePercent: 0.0,
      totalCnyDeducted: 0.0,
      deliveryCurrency: "RUB",
      deliveryInputMode: "TOTAL",
      deliveryInputAmount: 500.0,
      deliveryCostRub: 500.0,
      baseCostRub: 4035.0,
      totalLandedCostRub: 4535.0,
      landedCostPerUnitRub: 2267.5,
      status: "IN_STOCK",
      createdAt: created,
      updatedAt: created,
    })
  );

  const puRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("personalUses")
    .doc("pu_1");

  const batchWrite = aliceDb.batch();
  batchWrite.set(puRef, {
    userId: ALICE_UID,
    purchaseId: "purchase_pu",
    productName: "Компрессор Xiaomi",
    category: "Автотовары",
    dateMillis: 1733011200000,
    quantity: 2,
    unitCostRub: 2267.5,
    totalCostRub: 4535.0,
    note: "В машину себе",
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  });
  batchWrite.update(purchaseRef, {
    remainingQuantity: 0,
    status: "PERSONAL_USE",
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(batchWrite.commit());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("personalUses").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("personalUses").get()
  );
});

test("Owner can create CNY TOP_UP, consume its remainingCny FIFO, and store allocationsJson on purchase", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 8000);

  const topUpRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("cnyDeductions")
    .doc("topup_1");

  await assertSucceeds(
    topUpRef.set({
      userId: ALICE_UID,
      deductionDateMillis: 1733011200000,
      amountCny: 1000.0,
      equivalentRub: 12900.0,
      batchId: "",
      batchSummary: "Приход на общий баланс",
      reason: "Возврат от поставщика",
      operationType: "TOP_UP",
      remainingCny: 1000.0,
      effectiveRate: 12.9,
      allocationsJson: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid FIFO consumption update on TOP_UP remainingCny
  await assertSucceeds(
    topUpRef.update({
      remainingCny: 400.0,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Reject immutable amountCny modification or negative/oversized remainingCny
  await assertFails(
    topUpRef.update({
      amountCny: 5000.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    topUpRef.update({
      remainingCny: 1200.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cnyDeductions")
      .doc("topup_1")
      .update({
        remainingCny: 0.0,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Purchase with multi-source allocationsJson
  const purchaseRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("purchases")
    .doc("purchase_fifo");

  await assertSucceeds(
    purchaseRef.set({
      userId: ALICE_UID,
      purchaseDateMillis: 1733020000000,
      productName: "Наушники TWS",
      category: "Электроника",
      exchangeBatchId: "",
      exchangeRateUsed: 12.9,
      unitPriceCny: 60.0,
      quantity: 10,
      remainingQuantity: 10,
      agentFeePercent: 0.0,
      totalCnyDeducted: 600.0,
      deliveryCurrency: "RUB",
      deliveryInputMode: "TOTAL",
      deliveryInputAmount: 1000.0,
      deliveryCostRub: 1000.0,
      baseCostRub: 7740.0,
      totalLandedCostRub: 8740.0,
      landedCostPerUnitRub: 874.0,
      status: "IN_TRANSIT",
      allocationsJson: "T:topup_1:600.000000",
      createdAt: created,
      updatedAt: created,
    })
  );
});


