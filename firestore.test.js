const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_tn_001";
const BOB_UID = "bob_tn_002";
const OWNER_UID = "owner_kaliraj";
const OWNER_EMAIL = "kaliraj143144@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validOrderPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    orderCode: "VX-2026-1042",
    customerName: "Arun Kumar",
    customerPhone: "9876543210",
    deliveryAddress: "14 Anna Salai, T Nagar, Chennai",
    district: "Chennai",
    pinCode: "600017",
    fileName: "semester_notes.pdf",
    fileMimeType: "application/pdf",
    fileSizeBytes: 245000,
    fileSha256: "a1b2c3d4e5f600112233445566778899",
    totalPagesInDoc: 20,
    pageRangeSpec: "1-20",
    effectivePages: 20,
    colorMode: "BW",
    printSide: "DOUBLE",
    paperSize: "A4",
    copies: 2,
    bindingOption: "SPIRAL",
    laminated: false,
    specialNotes: "Leave at security gate",
    printCostPaise: 6000,
    finishingCostPaise: 8000,
    deliveryCostPaise: 5000,
    totalAmountPaise: 19000,
    paymentMethod: "UPI",
    paymentStatus: "UPI_PENDING_VERIFICATION",
    upiTransactionRef: "",
    orderStatus: "PLACED",
    courierName: "",
    trackingNumber: "",
    ownerNote: "",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validShopConfigPayload(overrides = {}) {
  return {
    shopName: "VEL XEROX",
    ownerName: "KALIRAJ",
    contactPhone: "7825878523",
    whatsappNumber: "917825878523",
    shopLocation: "Tamil Nadu, India",
    upiId: "velxerox@okaxis",
    bwSingleA4Paise: 200,
    bwDoubleA4Paise: 150,
    colorSingleA4Paise: 1000,
    colorDoubleA4Paise: 900,
    a3MultiplierPercent: 200,
    legalMultiplierPercent: 125,
    a5MultiplierPercent: 80,
    bondMultiplierPercent: 150,
    stapleFeePaise: 1000,
    spiralFeePaise: 4000,
    softBindFeePaise: 8000,
    hardBindFeePaise: 20000,
    laminationPerPagePaise: 2500,
    deliveryFeePaise: 5000,
    freeDeliveryMinPaise: 50000,
    updatedAt: new Date(Date.now() - 1000),
    ...overrides,
  };
}

function validProfilePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    fullName: "Arun Kumar",
    mobileNumber: "9876543210",
    deliveryAddress: "14 Anna Salai, T Nagar, Chennai",
    district: "Chennai",
    pinCode: "600017",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("shop_config").doc("pricing").get());
  await assertFails(unauthDb.collection("orders").get());
  await assertFails(unauthDb.collection("orders").doc("order_1").set(validOrderPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("Customer can create valid print order, submit UPI UTR, cancel PLACED order, and query own orders", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("orders").doc("order_1").set(validOrderPayload(ALICE_UID))
  );

  // Scoped query matching Kotlin repository
  await assertSucceeds(
    aliceDb.collection("orders").where("userId", "==", ALICE_UID).get()
  );

  // Unfiltered query must fail for non-admin customer
  await assertFails(aliceDb.collection("orders").get());

  // Customer submits UPI UTR reference
  await assertSucceeds(
    aliceDb.collection("orders").doc("order_1").update({
      upiTransactionRef: "432198765432",
      paymentStatus: "UPI_PENDING_VERIFICATION",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Customer cannot self-verify payment or skip status to DELIVERED
  await assertFails(
    aliceDb.collection("orders").doc("order_1").update({
      paymentStatus: "VERIFIED",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    aliceDb.collection("orders").doc("order_1").update({
      orderStatus: "DELIVERED",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Customer can cancel own order while PLACED
  await assertSucceeds(
    aliceDb.collection("orders").doc("order_1").update({
      orderStatus: "CANCELLED",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Terminal state locking: customer cannot mutate CANCELLED order
  await assertFails(
    aliceDb.collection("orders").doc("order_1").update({
      upiTransactionRef: "999999999999",
      paymentStatus: "UPI_PENDING_VERIFICATION",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Rejects non-Tamil-Nadu PIN code, ghost fields, extra @DocumentId id key, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Invalid non-TN PIN (e.g. Delhi 110001)
  await assertFails(
    aliceDb.collection("orders").doc("bad_pin").set(validOrderPayload(ALICE_UID, { pinCode: "110001" }))
  );

  // Extra id key forbidden
  await assertFails(
    aliceDb.collection("orders").doc("extra_id").set(validOrderPayload(ALICE_UID, { id: "extra_id" }))
  );

  // Ghost field forbidden (Shadow Update Test)
  await assertFails(
    aliceDb.collection("orders").doc("ghost").set(validOrderPayload(ALICE_UID, { isVerified: true }))
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("orders").doc("future_ts").set(
      validOrderPayload(ALICE_UID, { createdAt: new Date(Date.now() + 120000) })
    )
  );
});

test("Cross-user isolation: Bob cannot read or mutate Alice's order or profile", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("orders").doc("alice_ord").set(validOrderPayload(ALICE_UID));
    await db.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("orders").doc("alice_ord").get());
  await assertFails(bobDb.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(
    bobDb.collection("orders").doc("alice_ord").update({
      orderStatus: "CANCELLED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
});

test("Shop Owner (verified email) can manage shop pricing & all orders; unverified spoofed email is denied", async () => {
  const spoofedOwnerDb = testEnv.authenticatedContext("spoof_uid", {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();

  const verifiedOwnerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Spoofed email (email_verified: false) MUST be rejected
  await assertFails(
    spoofedOwnerDb.collection("shop_config").doc("pricing").set(validShopConfigPayload())
  );

  // Regular customer cannot edit pricing
  await assertFails(
    aliceDb.collection("shop_config").doc("pricing").set(validShopConfigPayload())
  );

  // Verified owner can save shop_config/pricing
  await assertSucceeds(
    verifiedOwnerDb.collection("shop_config").doc("pricing").set(validShopConfigPayload())
  );

  // Authenticated customer can read shop_config/pricing
  await assertSucceeds(aliceDb.collection("shop_config").doc("pricing").get());

  // Customer places order, verified owner lists all orders, verifies payment & dispatches
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_tn_1").set(validOrderPayload(ALICE_UID))
  );
  await assertSucceeds(verifiedOwnerDb.collection("orders").get());
  await assertSucceeds(
    verifiedOwnerDb.collection("orders").doc("ord_tn_1").update({
      paymentStatus: "VERIFIED",
      orderStatus: "DISPATCHED",
      courierName: "ST Courier",
      trackingNumber: "ST99887766",
      ownerNote: "Packed in waterproof sleeve",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Owner cannot mutate immutable orderCode or userId
  await assertFails(
    verifiedOwnerDb.collection("orders").doc("ord_tn_1").update({
      orderCode: "HACKED",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Customer delivery profile CRUD isolated to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      district: "Madurai",
      pinCode: "625001",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 400),
    })
  );
});
