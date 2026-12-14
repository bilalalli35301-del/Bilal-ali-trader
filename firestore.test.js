const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_trader_01";
const BOB_UID = "bob_trader_02";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validSignalPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    pair: "XAU/USD",
    timeframe: "15m",
    direction: "BUY",
    marketPrice: 2652.40,
    entryPrice: 2652.40,
    stopLoss: 2641.20,
    takeProfit: 2674.80,
    riskRewardRatio: 2.0,
    confidenceScore: 78,
    analysisMode: "BALANCED",
    candlestickPattern: "Bullish Engulfing",
    trendDirection: "BULLISH",
    reasonSummary: "Price bounced off support with RSI recovery and EMA 20 > EMA 50.",
    urduSummary: "بلال صاحب، سونے کی قیمت سپورٹ سے اوپر جا رہی ہے اور BUY کا سگنل بنا ہے۔",
    whySelected: "Multiple technical confirmations aligned above key support.",
    supportingIndicators: ["RSI(14): 56.2 Rising", "MACD Bullish Crossover", "EMA20 > EMA50"],
    entryRationale: "At market close above bullish engulfing candle.",
    slRationale: "Placed 1.5x ATR below recent swing low.",
    tpRationale: "Targeted at nearest major resistance for 1:2 R:R.",
    invalidationConditions: "15m candle close below 2641.20 invalidates setup.",
    outcome: "PENDING",
    verifiedPnlPips: 0.0,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validBrokerPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    brokerId: "OANDA",
    brokerName: "OANDA v20 Practice",
    environment: "PRACTICE",
    maskedAccountId: "•••8421",
    bridgeEndpointHost: "api-fxpractice.oanda.com",
    connectionStatus: "CONNECTED",
    supportedSymbols: ["XAU/USD", "EUR/USD", "GBP/USD", "USD/JPY"],
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validSettingsPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    analysisMode: "BALANCED",
    minConfidenceThreshold: 65,
    maxDailyLossUsd: 250.0,
    autoTradeAuthorized: false,
    voiceEnabled: true,
    voiceSpeed: 1.0,
    voiceVolume: 1.0,
    createdAt: past,
    updatedAt: past,
    ...overrides,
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

test("Unauthenticated access is denied across all user subcollections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("signals").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("signals").doc("sig_1").set(validSignalPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("brokerConnections").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("settings").get());
});

test("Owner can create, list, update PENDING outcome, and lock terminal signal outcome", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const signalsCol = aliceDb.collection("users").doc(ALICE_UID).collection("signals");

  // Empty list query succeeds
  await assertSucceeds(signalsCol.get());

  // Valid create succeeds (no @DocumentId 'id' field)
  await assertSucceeds(signalsCol.doc("sig_101").set(validSignalPayload(ALICE_UID)));

  // Reject ghost field / @DocumentId 'id' injection
  await assertFails(
    signalsCol.doc("sig_102").set(validSignalPayload(ALICE_UID, { id: "sig_102" }))
  );

  // Reject future timestamp
  await assertFails(
    signalsCol.doc("sig_103").set(validSignalPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Partial update from PENDING -> TP_HIT succeeds
  await assertSucceeds(
    signalsCol.doc("sig_101").update({
      outcome: "TP_HIT",
      verifiedPnlPips: 224.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal State Locking: subsequent update after TP_HIT must fail
  await assertFails(
    signalsCol.doc("sig_101").update({
      outcome: "SL_HIT",
      verifiedPnlPips: -110.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation blocks reading or writing another trader's signals, broker, and settings", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).collection("signals").doc("bob_sig").set(validSignalPayload(BOB_UID));
    await db.collection("users").doc(BOB_UID).collection("brokerConnections").doc("active_broker").set(validBrokerPayload(BOB_UID));
    await db.collection("users").doc(BOB_UID).collection("settings").doc("trading_prefs").set(validSettingsPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("signals").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("signals").doc("bob_sig").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("brokerConnections").doc("active_broker").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("settings").doc("trading_prefs").get());
});

test("Broker connection and trading settings enforce bounds and partial update rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const brokerRef = aliceDb.collection("users").doc(ALICE_UID).collection("brokerConnections").doc("active_broker");
  const prefsRef = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("trading_prefs");

  await assertSucceeds(brokerRef.set(validBrokerPayload(ALICE_UID)));
  await assertSucceeds(
    brokerRef.update({
      connectionStatus: "DISCONNECTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost secret field like apiKey or password
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("brokerConnections").doc("bad_broker").set(
      validBrokerPayload(ALICE_UID, { password: "secret" })
    )
  );

  await assertSucceeds(prefsRef.set(validSettingsPayload(ALICE_UID)));
  await assertSucceeds(
    prefsRef.update({
      analysisMode: "CONSERVATIVE",
      minConfidenceThreshold: 75,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Out-of-bounds confidence threshold fails
  await assertFails(
    prefsRef.update({
      minConfidenceThreshold: 100,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
