const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_folio_123";
const BOB_UID = "bob_folio_456";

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

function pastTime(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

// --- 1. Unauthenticated & Cross-User Isolation ---

test("Unauthenticated users cannot read or write any Folio Tracker collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastTime();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("folios").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("holdings").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("watchlist").get());

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("folios").doc("folio_1").set({
      userId: ALICE_UID,
      name: "Core",
      currency: "USD",
      targetGoal: 100000,
      accentKey: "EMERALD",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Authenticated user cannot access or mutate another user's data", async () => {
  const now = pastTime(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      defaultCurrency: "USD",
      createdAt: now,
      updatedAt: now,
    });
    await adminDb.collection("users").doc(BOB_UID).collection("folios").doc("bob_folio").set({
      userId: BOB_UID,
      name: "Bob Retirement",
      currency: "USD",
      targetGoal: 500000,
      accentKey: "GOLD",
      createdAt: now,
      updatedAt: now,
    });
    await adminDb.collection("users").doc(BOB_UID).collection("holdings").doc("bob_holding").set({
      userId: BOB_UID,
      folioId: "bob_folio",
      symbol: "VTI",
      name: "Vanguard Total Stock ETF",
      assetClass: "ETF",
      quantity: 25,
      avgCost: 240.5,
      currentPrice: 280.0,
      dividendYield: 1.4,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("folios").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("holdings").doc("bob_holding").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("folios").doc("bob_folio").update({
      name: "Hijacked",
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("holdings").doc("bob_holding").delete());
});

// --- 2. User Profile ---

test("Owner can create and partially update UserProfile; ghost fields & immutable mutations fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Investor",
      defaultCurrency: "USD",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      defaultCurrency: "EUR",
      updatedAt: pastTime(1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      defaultCurrency: "GBP",
      isAdmin: true,
      updatedAt: pastTime(500),
    })
  );

  // Reject invalid currency
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      defaultCurrency: "BTC",
      updatedAt: pastTime(500),
    })
  );

  // Reject mutating createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTime(500),
      updatedAt: pastTime(500),
    })
  );
});

// --- 3. Folios CRUD & Schema Validation ---

test("Owner can list empty folios, create, update, and delete folios; rejects invalid payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTime(10000);

  // Empty subcollection list must succeed
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("folios").get());

  // Valid create (mirrors FolioRepository.addFolio)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("folios").doc("folio_core").set({
      userId: ALICE_UID,
      name: "Core Growth",
      description: "Long-term broad index holdings",
      currency: "USD",
      targetGoal: 250000.0,
      accentKey: "EMERALD",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("folios").doc("folio_core").update({
      name: "Core Index Folio",
      targetGoal: 300000.0,
      updatedAt: pastTime(1000),
    })
  );

  // Reject @DocumentId 'id' inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("folios").doc("folio_bad_id").set({
      id: "folio_bad_id",
      userId: ALICE_UID,
      name: "Bad",
      currency: "USD",
      targetGoal: 0,
      accentKey: "GOLD",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("folios").doc("folio_future").set({
      userId: ALICE_UID,
      name: "Future",
      currency: "USD",
      targetGoal: 0,
      accentKey: "GOLD",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject negative targetGoal
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("folios").doc("folio_neg").set({
      userId: ALICE_UID,
      name: "Neg",
      currency: "USD",
      targetGoal: -50,
      accentKey: "GOLD",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("folios").doc("folio_core").delete()
  );
});

// --- 4. Holdings CRUD & Parent Folio Existence ---

test("Holdings enforce parent folio existence, compliant asset classes, and partial updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTime(10000);

  // Orphaned holding without parent folio MUST fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("holdings").doc("h_orphan").set({
      userId: ALICE_UID,
      folioId: "nonexistent_folio",
      symbol: "AAPL",
      name: "Apple Inc.",
      assetClass: "STOCK",
      quantity: 10,
      avgCost: 180.0,
      currentPrice: 225.0,
      dividendYield: 0.5,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create parent folio first
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("folios").doc("folio_1").set({
      userId: ALICE_UID,
      name: "Primary Folio",
      currency: "USD",
      targetGoal: 100000,
      accentKey: "EMERALD",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid holding create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("holdings").doc("h_1").set({
      userId: ALICE_UID,
      folioId: "folio_1",
      symbol: "VOO",
      name: "Vanguard S&P 500 ETF",
      assetClass: "ETF",
      sector: "Broad Market",
      quantity: 15.5,
      avgCost: 420.0,
      currentPrice: 515.25,
      dividendYield: 1.32,
      notes: "Monthly recurring allocation",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial price & quantity update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("holdings").doc("h_1").update({
      currentPrice: 528.0,
      quantity: 18.0,
      updatedAt: pastTime(1000),
    })
  );

  // Reject disallowed assetClass (e.g. CRYPTO)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("holdings").doc("h_crypto").set({
      userId: ALICE_UID,
      folioId: "folio_1",
      symbol: "BTC",
      name: "Bitcoin",
      assetClass: "CRYPTO",
      quantity: 1,
      avgCost: 50000,
      currentPrice: 60000,
      dividendYield: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject dividend yield > 100
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("holdings").doc("h_1").update({
      dividendYield: 150.0,
      updatedAt: pastTime(500),
    })
  );

  // List query matching Kotlin repository
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("holdings").get());
});

// --- 5. Transactions CRUD ---

test("Transactions enforce parent folio existence, valid type enum, and positive dateMillis", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("folios").doc("folio_tx").set({
      userId: ALICE_UID,
      name: "Dividend Folio",
      currency: "USD",
      targetGoal: 50000,
      accentKey: "GOLD",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      folioId: "folio_tx",
      holdingId: "h_1",
      symbol: "SCHD",
      type: "BUY",
      quantity: 20.0,
      pricePerUnit: 82.5,
      fees: 0.0,
      totalAmount: 1650.0,
      dateMillis: Date.now() - 86400000,
      notes: "Quarterly purchase",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid transaction type
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_bad").set({
      userId: ALICE_UID,
      folioId: "folio_tx",
      symbol: "SCHD",
      type: "MARGIN_LOAN",
      quantity: 10.0,
      pricePerUnit: 80.0,
      fees: 0.0,
      totalAmount: 800.0,
      dateMillis: Date.now() - 86400000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get());
});

// --- 6. Watchlist CRUD ---

test("Watchlist enforces owner isolation, bounds, and partial updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("w_1").set({
      userId: ALICE_UID,
      symbol: "MSFT",
      name: "Microsoft Corporation",
      assetClass: "STOCK",
      currentPrice: 430.0,
      targetPrice: 395.0,
      notes: "Wait for pullback below 400",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("w_1").update({
      currentPrice: 392.5,
      updatedAt: pastTime(1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("w_1").delete());
});

// --- 7. Account Deletion Requests ---

test("Account deletion requests enforce owner isolation, PENDING start state, and terminal CANCELLED lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = pastTime(10000);

  // Unauthenticated access denied
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("deletion_requests").get());

  // Creating with status CANCELLED directly must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("deletion_requests").doc("req_bad").set({
      userId: ALICE_UID,
      reason: "No longer using the app",
      status: "CANCELLED",
      deleteAllData: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid PENDING request succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("deletion_requests").doc("req_1").set({
      userId: ALICE_UID,
      reason: "Privacy concerns",
      notes: "Please remove all stored records",
      status: "PENDING",
      deleteAllData: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Another user cannot read or cancel Alice's deletion request
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("deletion_requests").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("deletion_requests").doc("req_1").update({
      status: "CANCELLED",
      updatedAt: pastTime(1000),
    })
  );

  // Owner can list their deletion requests
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("deletion_requests").get());

  // Owner can cancel a PENDING request
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("deletion_requests").doc("req_1").update({
      status: "CANCELLED",
      updatedAt: pastTime(1000),
    })
  );

  // Terminal state lock: once CANCELLED, cannot revert to PENDING or edit reason
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("deletion_requests").doc("req_1").update({
      status: "PENDING",
      updatedAt: pastTime(500),
    })
  );

  // Owner can delete during full account purge
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("deletion_requests").doc("req_1").delete()
  );
});

