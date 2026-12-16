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

test("Unauthenticated user cannot read or write expenses, budgets, or loans", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/expenses`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/budgets`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/loans`).get());

  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").set({
      userId: ALICE_UID,
      title: "Coffee",
      amountCents: 450,
      category: "FOOD",
      monthKey: "2026-12",
      spentAtMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's collections", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").set({
      userId: ALICE_UID,
      title: "Lunch",
      amountCents: 1500,
      category: "FOOD",
      monthKey: "2026-12",
      spentAtMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    });
    await db.collection(`users/${ALICE_UID}/loans`).doc("loan_1").set({
      userId: ALICE_UID,
      personName: "Chris",
      direction: "LENT",
      principalCents: 5000,
      paidCents: 0,
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/expenses`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").update({
      title: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/loans`).doc("loan_1").delete());
});

test("Owner expense create, partial update, list, delete, and validation bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Valid create matching Kotlin payload (no id field)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").set({
      userId: ALICE_UID,
      title: "Organic Groceries",
      amountCents: 6425,
      category: "GROCERIES",
      monthKey: "2026-12",
      spentAtMillis: 1797393881000,
      note: "Weekly market run",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid list query
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/expenses`).get());

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").update({
      amountCents: 6850,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost `id` field on create
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_bad_id").set({
      id: "exp_bad_id",
      userId: ALICE_UID,
      title: "Invalid",
      amountCents: 500,
      category: "OTHER",
      monthKey: "2026-12",
      spentAtMillis: 1797393881000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_future").set({
      userId: ALICE_UID,
      title: "Future",
      amountCents: 100,
      category: "FOOD",
      monthKey: "2026-12",
      spentAtMillis: 1797393881000,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid category or non-positive amount
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_neg").set({
      userId: ALICE_UID,
      title: "Negative",
      amountCents: 0,
      category: "FOOD",
      monthKey: "2026-12",
      spentAtMillis: 1797393881000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").delete()
  );
});

test("Owner budget create, update, and immutable monthKey/category enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/budgets`).doc("2026-12_FOOD").set({
      userId: ALICE_UID,
      monthKey: "2026-12",
      category: "FOOD",
      limitCents: 45000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/budgets`).doc("2026-12_FOOD").update({
      limitCents: 50000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject changing category on existing budget
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/budgets`).doc("2026-12_FOOD").update({
      category: "SHOPPING",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner loan create, partial repayment, settlement terminal lock, and delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/loans`).doc("loan_1").set({
      userId: ALICE_UID,
      personName: "Maya Lin",
      direction: "LENT",
      principalCents: 10000,
      paidCents: 0,
      status: "ACTIVE",
      dueDateMillis: 1798500000000,
      note: "Concert tickets split",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Record partial payment
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/loans`).doc("loan_1").update({
      paidCents: 4000,
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Reject paidCents > principalCents
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/loans`).doc("loan_1").update({
      paidCents: 15000,
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Settle loan
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/loans`).doc("loan_1").update({
      paidCents: 10000,
      status: "SETTLED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: once SETTLED, subsequent updates fail
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/loans`).doc("loan_1").update({
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/loans`).doc("loan_1").delete()
  );
});

test("Owner savings goal create, deposit, target update, cross-user denial, and delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/savings_goals`).doc("2026-12").set({
      userId: ALICE_UID,
      monthKey: "2026-12",
      targetCents: 50000,
      savedCents: 10000,
      note: "Emergency Fund",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid list query
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/savings_goals`).get());

  // Valid deposit update (savedCents can exceed targetCents)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/savings_goals`).doc("2026-12").update({
      savedCents: 60000,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Reject cross-user read or write
  await assertFails(bobDb.collection(`users/${ALICE_UID}/savings_goals`).get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/savings_goals`).doc("2026-12").update({
      savedCents: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable monthKey mutation
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/savings_goals`).doc("2026-12").update({
      monthKey: "2027-01",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject zero targetCents
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/savings_goals`).doc("2026-11").set({
      userId: ALICE_UID,
      monthKey: "2026-11",
      targetCents: 0,
      savedCents: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/savings_goals`).doc("2026-12").delete()
  );
});

test("Owner income, transfer, account, and recurring transaction CRUD and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create Bank & Cash accounts
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/accounts`).doc("acc_bank").set({
      userId: ALICE_UID,
      name: "HDFC Bank",
      accountType: "BANK",
      initialBalanceCents: 2500000,
      colorIndex: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/accounts`).doc("acc_card").set({
      userId: ALICE_UID,
      name: "Visa Card",
      accountType: "CARD",
      initialBalanceCents: -15000,
      colorIndex: 3,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Update account
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/accounts`).doc("acc_bank").update({
      name: "HDFC Salary",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Create Income & Transfer transactions
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("inc_1").set({
      userId: ALICE_UID,
      title: "December Salary",
      amountCents: 8500000,
      entryType: "INCOME",
      category: "SALARY",
      monthKey: "2026-12",
      spentAtMillis: 1797393881000,
      accountId: "acc_bank",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("tr_1").set({
      userId: ALICE_UID,
      title: "Card Bill Payment",
      amountCents: 15000,
      entryType: "TRANSFER",
      category: "TRANSFER",
      monthKey: "2026-12",
      spentAtMillis: 1797393881000,
      accountId: "acc_bank",
      toAccountId: "acc_card",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create, update, and delete Recurring transaction
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/recurring`).doc("rec_1").set({
      userId: ALICE_UID,
      title: "Apartment Rent",
      amountCents: 1800000,
      entryType: "EXPENSE",
      category: "HOUSING",
      frequency: "MONTHLY",
      nextDueMillis: 1798500000000,
      accountId: "acc_bank",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/recurring`).doc("rec_1").update({
      active: false,
      nextDueMillis: 1801178400000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user isolation on accounts and recurring
  await assertFails(bobDb.collection(`users/${ALICE_UID}/accounts`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/recurring`).get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/accounts`).doc("acc_bank").delete()
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/recurring`).doc("rec_1").delete()
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/accounts`).doc("acc_bank").delete()
  );
});

test("Custom categories CRUD, immutable entryType, usage in expense/budget/recurring, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const customId = "custom_pets_01";

  // Reject categoryId without custom_ prefix
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/categories`).doc("pets_01").set({
      userId: ALICE_UID,
      name: "Pet Care",
      entryType: "EXPENSE",
      iconKey: "PETS",
      colorIndex: 4,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create valid custom category
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/categories`).doc(customId).set({
      userId: ALICE_UID,
      name: "Pet Care",
      entryType: "EXPENSE",
      iconKey: "PETS",
      colorIndex: 4,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Update name & colorIndex
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/categories`).doc(customId).update({
      name: "Pets & Vet",
      colorIndex: 6,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Reject mutating entryType
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/categories`).doc(customId).update({
      entryType: "INCOME",
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Use custom category ID in Expense, Budget, and Recurring
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_custom_1").set({
      userId: ALICE_UID,
      title: "Vet Visit",
      amountCents: 4500,
      entryType: "EXPENSE",
      category: customId,
      monthKey: "2026-12",
      spentAtMillis: 1797393881000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/budgets`).doc(`2026-12_${customId}`).set({
      userId: ALICE_UID,
      monthKey: "2026-12",
      category: customId,
      limitCents: 20000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/recurring`).doc("rec_custom_1").set({
      userId: ALICE_UID,
      title: "Pet Food Delivery",
      amountCents: 3000,
      entryType: "EXPENSE",
      category: customId,
      frequency: "MONTHLY",
      nextDueMillis: 1798500000000,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection(`users/${ALICE_UID}/categories`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/categories`).doc(customId).delete());

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/categories`).doc(customId).delete()
  );
});

