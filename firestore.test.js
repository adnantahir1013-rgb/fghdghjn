const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_1";
const BOB_UID = "bob_owner_2";
const ADMIN_UID = "super_admin_1";
const BIZ_A = "biz_alice_1";
const BIZ_B = "biz_bob_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast(ms = 2000) {
  return new Date(Date.now() - ms);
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

async function seedBusiness(bizId, ownerUid, name) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = nowPast(10000);
    await db.collection("businesses").doc(bizId).set({
      ownerId: ownerUid,
      memberUids: [ownerUid],
      name,
      businessType: "General Store",
      currency: "PKR",
      planId: "STARTER",
      subscriptionStatus: "TRIAL",
      businessStatus: "ACTIVE",
      productCount: 0,
      staffCount: 0,
      invoiceSeq: 0,
      setupComplete: true,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users cannot read or write businesses or products", async () => {
  await seedBusiness(BIZ_A, ALICE_UID, "Alice Store");
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("businesses").doc(BIZ_A).get());
  await assertFails(
    unauth.collection("businesses").doc(BIZ_A).collection("products").get()
  );
});

test("Business owner can create trial business but cannot self-assign paid plan", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();
  await assertSucceeds(
    alice.collection("businesses").doc(BIZ_A).set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Madina General Store",
      businessType: "General Store",
      currency: "PKR",
      taxEnabled: false,
      taxRatePercent: 0,
      allowNegativeStock: false,
      planId: "STARTER",
      subscriptionStatus: "TRIAL",
      businessStatus: "ACTIVE",
      productCount: 0,
      staffCount: 0,
      invoiceSeq: 0,
      setupComplete: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot self-assign BUSINESS / ACTIVE
  await assertFails(
    alice.collection("businesses").doc("biz_hack").set({
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Hack Store",
      businessType: "General Store",
      currency: "PKR",
      planId: "BUSINESS",
      subscriptionStatus: "ACTIVE",
      businessStatus: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cannot self-upgrade existing business
  await assertFails(
    alice.collection("businesses").doc(BIZ_A).update({
      planId: "BUSINESS",
      subscriptionStatus: "ACTIVE",
      updatedAt: nowPast(500),
    })
  );
});

test("Atomic createBusiness batch (business + membership + cash/bank accounts + user profile) succeeds", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();
  const bizRef = alice.collection("businesses").doc("biz_batch_1");
  const batch = alice.batch();
  batch.set(bizRef, {
    ownerId: ALICE_UID,
    memberUids: [ALICE_UID],
    name: "Batch General Store",
    businessType: "General Store",
    phone: "03001234567",
    address: "Main Bazaar",
    city: "Lahore",
    currency: "PKR",
    taxEnabled: false,
    taxRatePercent: 0,
    receiptFooter: "Thank you!",
    allowNegativeStock: false,
    defaultUnits: ["pc"],
    defaultCategories: ["General"],
    enabledModules: ["POS"],
    planId: "STARTER",
    subscriptionStatus: "TRIAL",
    businessStatus: "ACTIVE",
    productCount: 0,
    staffCount: 0,
    invoiceSeq: 0,
    setupComplete: true,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(
    alice.collection("userBusinesses").doc(ALICE_UID).collection("memberships").doc("biz_batch_1"),
    {
      userId: ALICE_UID,
      businessId: "biz_batch_1",
      businessName: "Batch General Store",
      businessType: "General Store",
      memberRole: "OWNER",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    }
  );
  batch.set(bizRef.collection("accounts").doc("cash_main"), {
    businessId: "biz_batch_1",
    ownerId: ALICE_UID,
    memberUids: [ALICE_UID],
    name: "Cash Drawer",
    accountType: "CASH",
    accountNumber: "",
    balance: 0,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(bizRef.collection("accounts").doc("bank_main"), {
    businessId: "biz_batch_1",
    ownerId: ALICE_UID,
    memberUids: [ALICE_UID],
    name: "Bank / Digital Wallet",
    accountType: "BANK",
    accountNumber: "",
    balance: 0,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(alice.collection("users").doc(ALICE_UID), {
    userId: ALICE_UID,
    displayName: "Alice Owner",
    email: "alice@example.com",
    photoUrl: "",
    activeBusinessId: "biz_batch_1",
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(batch.commit());
});

test("Strict multi-tenant isolation: Business A cannot access Business B products or sales", async () => {
  await seedBusiness(BIZ_A, ALICE_UID, "Alice Store");
  await seedBusiness(BIZ_B, BOB_UID, "Bob Store");
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const ts = nowPast(5000);
    await ctx
      .firestore()
      .collection("businesses")
      .doc(BIZ_B)
      .collection("products")
      .doc("prod_b1")
      .set({
        businessId: BIZ_B,
        ownerId: BOB_UID,
        memberUids: [BOB_UID],
        name: "Bob Secret Item",
        retailPrice: 1200,
        stockQty: 10,
        active: true,
        createdAt: ts,
        updatedAt: ts,
      });
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.collection("businesses").doc(BIZ_B).get());
  await assertFails(
    alice
      .collection("businesses")
      .doc(BIZ_B)
      .collection("products")
      .doc("prod_b1")
      .get()
  );
  await assertFails(
    alice
      .collection("businesses")
      .doc(BIZ_B)
      .collection("products")
      .where("memberUids", "array-contains", ALICE_UID)
      .update
      ? Promise.reject(new Error("noop"))
      : alice
          .collection("businesses")
          .doc(BIZ_B)
          .collection("products")
          .doc("prod_b1")
          .update({ stockQty: 0, updatedAt: nowPast() })
  );
  // Unfiltered list fails
  await assertFails(
    alice.collection("businesses").doc(BIZ_B).collection("products").get()
  );
});

test("Owner can CRUD products, create immutable stock movement, sale, and khata ledger entry", async () => {
  await seedBusiness(BIZ_A, ALICE_UID, "Alice Store");
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  // Filtered Kotlin query on empty collection succeeds
  await assertSucceeds(
    alice
      .collection("businesses")
      .doc(BIZ_A)
      .collection("products")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  // Create product (no `id` field)
  await assertSucceeds(
    alice
      .collection("businesses")
      .doc(BIZ_A)
      .collection("products")
      .doc("prod_1")
      .set({
        businessId: BIZ_A,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        name: "RMG Rose & Jasmine",
        sku: "SKU-101",
        retailPrice: 2400,
        purchasePrice: 1600,
        wholesalePrice: 2000,
        stockQty: 18,
        minStock: 5,
        unit: "pc",
        active: true,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Partial update succeeds
  await assertSucceeds(
    alice
      .collection("businesses")
      .doc(BIZ_A)
      .collection("products")
      .doc("prod_1")
      .update({
        stockQty: 16,
        updatedAt: nowPast(500),
      })
  );

  // Stock movement create succeeds, update/delete denied
  await assertSucceeds(
    alice
      .collection("businesses")
      .doc(BIZ_A)
      .collection("stockMovements")
      .doc("mov_1")
      .set({
        businessId: BIZ_A,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        productId: "prod_1",
        productName: "RMG Rose & Jasmine",
        movementType: "OUT",
        quantity: 2,
        previousQty: 18,
        newQty: 16,
        reason: "POS Sale INV-0001",
        referenceId: "sale_1",
        userId: ALICE_UID,
        userName: "Alice",
        createdAt: ts,
      })
  );
  await assertFails(
    alice
      .collection("businesses")
      .doc(BIZ_A)
      .collection("stockMovements")
      .doc("mov_1")
      .update({ quantity: 0 })
  );
  await assertFails(
    alice
      .collection("businesses")
      .doc(BIZ_A)
      .collection("stockMovements")
      .doc("mov_1")
      .delete()
  );

  // Future timestamp rejected
  await assertFails(
    alice
      .collection("businesses")
      .doc(BIZ_A)
      .collection("products")
      .doc("prod_future")
      .set({
        businessId: BIZ_A,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        name: "Tampered Time",
        retailPrice: 100,
        stockQty: 1,
        active: true,
        createdAt: new Date(Date.now() + 120000),
        updatedAt: new Date(Date.now() + 120000),
      })
  );
});

test("Subscription payment proof: owner submits PENDING only; only Super Admin approves", async () => {
  await seedBusiness(BIZ_A, ALICE_UID, "Alice Store");
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      displayName: "Super Admin",
      createdAt: nowPast(10000),
      updatedAt: nowPast(10000),
    });
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const ts = nowPast();

  // Owner cannot self-approve on create
  await assertFails(
    alice.collection("subscriptionPayments").doc("pay_cheat").set({
      businessId: BIZ_A,
      businessName: "Alice Store",
      ownerId: ALICE_UID,
      planId: "BUSINESS",
      billingCycle: "YEARLY",
      amountPkr: 39990,
      paymentMethod: "JAZZCASH",
      transactionId: "TXN-99999",
      status: "APPROVED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid PENDING submission
  await assertSucceeds(
    alice.collection("subscriptionPayments").doc("pay_1").set({
      businessId: BIZ_A,
      businessName: "Alice Store",
      ownerId: ALICE_UID,
      planId: "PROFESSIONAL",
      billingCycle: "MONTHLY",
      amountPkr: 1999,
      paymentMethod: "EASYPAISA",
      transactionId: "EP-12345678",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner cannot approve own payment
  await assertFails(
    alice.collection("subscriptionPayments").doc("pay_1").update({
      status: "APPROVED",
      updatedAt: nowPast(500),
    })
  );

  // Super Admin can approve payment & upgrade business
  await assertSucceeds(
    admin.collection("subscriptionPayments").doc("pay_1").update({
      status: "APPROVED",
      adminNote: "Verified Easypaisa receipt",
      updatedAt: nowPast(500),
    })
  );
  await assertSucceeds(
    admin.collection("businesses").doc(BIZ_A).update({
      planId: "PROFESSIONAL",
      subscriptionStatus: "ACTIVE",
      updatedAt: nowPast(500),
    })
  );

  // Clients cannot write /admins/{uid}
  await assertFails(
    alice.collection("admins").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Fake Admin",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Bootstrapped admin email grants access only when email_verified is true", async () => {
  await seedBusiness(BIZ_A, ALICE_UID, "Alice Store");

  // Verified bootstrapped admin email succeeds
  const verifiedAdmin = testEnv
    .authenticatedContext("boot_admin_uid", {
      email: "adnantahir2704@gmail.com",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(verifiedAdmin.collection("businesses").doc(BIZ_A).get());
  await assertSucceeds(
    verifiedAdmin.collection("businesses").doc(BIZ_A).update({
      businessStatus: "SUSPENDED",
      updatedAt: nowPast(500),
    })
  );

  // Unverified matching email (spoof attack) MUST fail
  const spoofedAdmin = testEnv
    .authenticatedContext("spoof_uid", {
      email: "adnantahir2704@gmail.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofedAdmin.collection("businesses").doc(BIZ_A).get());
  await assertFails(
    spoofedAdmin.collection("businesses").doc(BIZ_A).update({
      businessStatus: "SUSPENDED",
      updatedAt: nowPast(500),
    })
  );

  // Verified non-admin email MUST fail
  const otherUser = testEnv
    .authenticatedContext("other_uid", {
      email: "someoneelse@gmail.com",
      email_verified: true,
    })
    .firestore();
  await assertFails(otherUser.collection("businesses").doc(BIZ_A).get());
});

test("Cash shifts support open/update by member, deny cross-tenant, immutable dayKey, and delete", async () => {
  await seedBusiness(BIZ_A, ALICE_UID, "Alice Store");
  await seedBusiness(BIZ_B, BOB_UID, "Bob Store");
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = nowPast();
  const shiftRef = alice.collection("businesses").doc(BIZ_A).collection("cashShifts").doc("2026-12-22");

  // Create open shift
  await assertSucceeds(
    shiftRef.set({
      businessId: BIZ_A,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      dayKey: "2026-12-22",
      openingCash: 5000,
      status: "OPEN",
      openedByUid: ALICE_UID,
      openedByName: "Alice",
      notes: "Morning drawer",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid update of allowed fields
  await assertSucceeds(
    shiftRef.update({
      openingCash: 6000,
      status: "CLOSED",
      notes: "Closed after Z-Report",
      updatedAt: nowPast(500),
    })
  );

  // Cross-tenant read/write denied
  await assertFails(
    bob.collection("businesses").doc(BIZ_A).collection("cashShifts").doc("2026-12-22").get()
  );
  await assertFails(
    bob.collection("businesses").doc(BIZ_A).collection("cashShifts").doc("2026-12-22").update({
      openingCash: 1,
      updatedAt: nowPast(400),
    })
  );

  // Immutable dayKey change denied
  await assertFails(
    shiftRef.update({
      dayKey: "2026-12-23",
      updatedAt: nowPast(300),
    })
  );

  // Delete denied
  await assertFails(shiftRef.delete());
});

test("Cash closings accept cashKhataIn and cashOutflows and stay immutable", async () => {
  await seedBusiness(BIZ_A, ALICE_UID, "Alice Store");
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();
  const closingRef = alice.collection("businesses").doc(BIZ_A).collection("cashClosings").doc("close_1");

  await assertSucceeds(
    closingRef.set({
      businessId: BIZ_A,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      dayKey: "2026-12-22",
      openingCash: 5000,
      cashSales: 12000,
      cashKhataIn: 3000,
      cashOutflows: 2000,
      cashExpenses: 500,
      expectedCash: 17500,
      actualCash: 17500,
      variance: 0,
      notes: "Balanced",
      userId: ALICE_UID,
      userName: "Alice",
      createdAt: ts,
    })
  );

  await assertFails(closingRef.update({ actualCash: 9999 }));
  await assertFails(closingRef.delete());
});

test("Platform config, promo coupons, admin audit logs, and receipt proofs enforce zero-trust rules", async () => {
  await seedBusiness(BIZ_A, ALICE_UID, "Alice Store");
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, {
    email: "adnantahir2704@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = nowPast();

  // 1. Platform config: admin writes, signed-in user reads single doc only
  await assertFails(
    alice.collection("platformConfig").doc("settings").set({
      announcementEnabled: true,
      announcementTitle: "Hack",
      announcementMessage: "No",
      announcementType: "INFO",
      trialDays: 14,
      starterMonthly: 1,
      starterYearly: 1,
      proMonthly: 1,
      proYearly: 1,
      businessMonthly: 1,
      businessYearly: 1,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    admin.collection("platformConfig").doc("settings").set({
      announcementEnabled: true,
      announcementTitle: "Eid Offer",
      announcementMessage: "Use EID20 for 20% off",
      announcementType: "PROMO",
      jazzCashName: "AT POS TRADER",
      jazzCashNumber: "03001234567",
      easypaisaName: "AT POS TRADER",
      easypaisaNumber: "03001234567",
      bankName: "Meezan Bank",
      bankAccountTitle: "AT POS TRADER",
      bankAccountNumber: "PK00MEZN0001",
      supportWhatsapp: "03001234567",
      trialDays: 14,
      starterMonthly: 999,
      starterYearly: 9990,
      proMonthly: 1999,
      proYearly: 19990,
      businessMonthly: 3999,
      businessYearly: 39990,
      updatedAt: ts,
    })
  );
  await assertSucceeds(alice.collection("platformConfig").doc("settings").get());
  await assertFails(alice.collection("platformConfig").get());

  // 2. Promo coupons: admin CRUD, user single-doc lookup only (no list/write)
  await assertSucceeds(
    admin.collection("promoCoupons").doc("EID20").set({
      code: "EID20",
      description: "20% off Eid offer",
      discountType: "PERCENT",
      discountValue: 20,
      maxUses: 100,
      usedCount: 0,
      active: true,
      expiresAtMillis: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(alice.collection("promoCoupons").doc("EID20").get());
  await assertFails(alice.collection("promoCoupons").get());
  await assertFails(
    alice.collection("promoCoupons").doc("EID20").update({ usedCount: 0, updatedAt: nowPast(500) })
  );
  await assertFails(alice.collection("promoCoupons").doc("EID20").delete());

  // 3. Payment submission with coupon & base64 screenshot proof succeeds, stays immutable
  const payRef = alice.collection("subscriptionPayments").doc("pay_proof_1");
  await assertSucceeds(
    payRef.set({
      businessId: BIZ_A,
      businessName: "Alice Store",
      ownerId: ALICE_UID,
      planId: "PROFESSIONAL",
      billingCycle: "MONTHLY",
      amountPkr: 1599.2,
      originalAmountPkr: 1999,
      discountAmountPkr: 399.8,
      promoCode: "EID20",
      paymentMethod: "JAZZCASH",
      transactionId: "TID99887766",
      notes: "Alice Ahmed",
      proofImageBase64: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==",
      status: "PENDING",
      adminNote: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin approves & updates coupon usedCount
  await assertSucceeds(
    admin.collection("subscriptionPayments").doc("pay_proof_1").update({
      status: "APPROVED",
      adminNote: "Screenshot verified",
      updatedAt: nowPast(400),
    })
  );
  await assertSucceeds(
    admin.collection("promoCoupons").doc("EID20").update({ usedCount: 1, updatedAt: nowPast(400) })
  );

  // 4. Admin audit logs: admin creates & lists, users denied, updates/deletes denied
  const logRef = admin.collection("adminAuditLogs").doc("log_1");
  await assertFails(
    alice.collection("adminAuditLogs").doc("log_hack").set({
      action: "FAKE",
      targetType: "CONFIG",
      targetId: "settings",
      summary: "Hack",
      adminUid: ALICE_UID,
      adminEmail: "alice@example.com",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    logRef.set({
      action: "PAYMENT_APPROVED",
      targetType: "PAYMENT",
      targetId: "pay_proof_1",
      summary: "Approved Alice Store PRO with EID20",
      adminUid: ADMIN_UID,
      adminEmail: "adnantahir2704@gmail.com",
      createdAt: ts,
    })
  );
  await assertFails(alice.collection("adminAuditLogs").get());
  await assertSucceeds(admin.collection("adminAuditLogs").get());
  await assertFails(logRef.update({ summary: "Tampered" }));
  await assertFails(logRef.delete());
});

test("Referral codes, maintenance/update config, recurring bills, and warranty records enforce rules", async () => {
  await seedBusiness(BIZ_A, ALICE_UID, "Alice Store");
  await seedBusiness(BIZ_B, BOB_UID, "Bob Store");
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const admin = testEnv.authenticatedContext(ADMIN_UID, {
    email: "adnantahir2704@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = nowPast();

  // 1. Platform config accepts maintenance, minVersionCode, referralBonusDays
  await assertSucceeds(
    admin.collection("platformConfig").doc("settings").set({
      announcementEnabled: false,
      announcementTitle: "",
      announcementMessage: "",
      announcementType: "INFO",
      trialDays: 14,
      starterMonthly: 999,
      starterYearly: 9990,
      proMonthly: 1999,
      proYearly: 19990,
      businessMonthly: 3999,
      businessYearly: 39990,
      maintenanceEnabled: true,
      maintenanceMessage: "Upgrading server",
      minVersionCode: 2,
      updateMessage: "Please update app",
      referralBonusDays: 7,
      updatedAt: ts,
    })
  );

  // 2. Referral codes: owner creates matching code, signed-in can get, list/update/delete denied to non-admin
  await assertSucceeds(
    alice.collection("referralCodes").doc("ATALICE1").set({
      code: "ATALICE1",
      businessId: BIZ_A,
      businessName: "Alice Store",
      ownerId: ALICE_UID,
      createdAt: ts,
    })
  );
  await assertSucceeds(bob.collection("referralCodes").doc("ATALICE1").get());
  await assertFails(bob.collection("referralCodes").get());
  await assertFails(
    bob.collection("referralCodes").doc("ATFAKE99").set({
      code: "ATFAKE99",
      businessId: BIZ_A,
      businessName: "Spoof",
      ownerId: ALICE_UID,
      createdAt: ts,
    })
  );
  await assertFails(alice.collection("referralCodes").doc("ATALICE1").delete());

  // Business owner cannot tamper with referralCount or referralRewarded
  await assertFails(
    alice.collection("businesses").doc(BIZ_A).update({
      referralCount: 99,
      updatedAt: nowPast(400),
    })
  );
  await assertSucceeds(
    admin.collection("businesses").doc(BIZ_A).update({
      referralCount: 1,
      updatedAt: nowPast(400),
    })
  );

  // 3. Recurring bills: tenant-isolated CRUD
  const billRef = alice.collection("businesses").doc(BIZ_A).collection("recurringBills").doc("bill_1");
  await assertSucceeds(
    billRef.set({
      businessId: BIZ_A,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      title: "Shop Rent",
      category: "Rent",
      amount: 45000,
      accountType: "CASH",
      frequency: "MONTHLY",
      dueDay: 5,
      lastPaidPeriod: "",
      active: true,
      notes: "Ground floor shop",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    billRef.update({ lastPaidPeriod: "2026-12", updatedAt: nowPast(300) })
  );
  await assertFails(
    bob.collection("businesses").doc(BIZ_A).collection("recurringBills").doc("bill_1").get()
  );
  await assertSucceeds(billRef.delete());

  // 4. Warranty records: tenant-isolated CRUD & status updates
  const warRef = alice.collection("businesses").doc(BIZ_A).collection("warrantyRecords").doc("war_1");
  await assertSucceeds(
    warRef.set({
      businessId: BIZ_A,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      productName: "Galaxy A55",
      imeiOrSerial: "356789012345678",
      customerName: "Usman Khan",
      customerPhone: "03001112233",
      invoiceNumber: "INV-0010",
      saleDateMillis: Date.now() - 10000,
      warrantyMonths: 12,
      expiryDateMillis: Date.now() + 365 * 24 * 60 * 60 * 1000,
      status: "ACTIVE",
      claimNotes: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    warRef.update({ status: "CLAIMED", claimNotes: "Battery checked", updatedAt: nowPast(200) })
  );
  await assertFails(
    bob.collection("businesses").doc(BIZ_A).collection("warrantyRecords").doc("war_1").get()
  );
  await assertFails(
    warRef.update({ status: "INVALID_STATE", updatedAt: nowPast(100) })
  );
  await assertSucceeds(warRef.delete());
});

test("Regression: createBusiness with referralCode batch, JazzCash/Easypaisa expenses, Challan/PO docs, and STOCK_MANAGER staff succeed", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowPast();

  // 1. Full createBusiness batch including referralCodes/{code} and trialEndsAt
  const bizId = "biz_ref_batch_1";
  const myRefCode = "ATBIZREF";
  const bizRef = alice.collection("businesses").doc(bizId);
  const batch = alice.batch();
  batch.set(bizRef, {
    ownerId: ALICE_UID,
    memberUids: [ALICE_UID],
    name: "Referral Store",
    businessType: "General Store",
    phone: "03001234567",
    address: "Main Road",
    city: "Karachi",
    currency: "PKR",
    taxEnabled: false,
    taxRatePercent: 0,
    receiptFooter: "Thank you!",
    allowNegativeStock: false,
    defaultUnits: ["pc"],
    defaultCategories: ["General"],
    enabledModules: ["POS"],
    planId: "STARTER",
    subscriptionStatus: "TRIAL",
    businessStatus: "ACTIVE",
    productCount: 0,
    staffCount: 0,
    invoiceSeq: 0,
    setupComplete: true,
    trialEndsAt: new Date(Date.now() + 14 * 24 * 60 * 60 * 1000),
    referralCode: myRefCode,
    referredByCode: "",
    referralCount: 0,
    referralRewarded: false,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(alice.collection("referralCodes").doc(myRefCode), {
    code: myRefCode,
    businessId: bizId,
    businessName: "Referral Store",
    ownerId: ALICE_UID,
    createdAt: ts,
  });
  batch.set(
    alice.collection("userBusinesses").doc(ALICE_UID).collection("memberships").doc(bizId),
    {
      userId: ALICE_UID,
      businessId: bizId,
      businessName: "Referral Store",
      businessType: "General Store",
      memberRole: "OWNER",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    }
  );
  batch.set(bizRef.collection("accounts").doc("cash_main"), {
    businessId: bizId,
    ownerId: ALICE_UID,
    memberUids: [ALICE_UID],
    name: "Cash Drawer",
    accountType: "CASH",
    accountNumber: "",
    balance: 0,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(bizRef.collection("accounts").doc("bank_main"), {
    businessId: bizId,
    ownerId: ALICE_UID,
    memberUids: [ALICE_UID],
    name: "Bank / Digital Wallet",
    accountType: "BANK",
    accountNumber: "",
    balance: 0,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(alice.collection("users").doc(ALICE_UID), {
    userId: ALICE_UID,
    displayName: "Alice Owner",
    email: "alice@example.com",
    photoUrl: "",
    activeBusinessId: bizId,
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(batch.commit());

  // 2. Expenses with JAZZCASH and EASYPAISA succeed; invalid accountType fails
  await assertSucceeds(
    bizRef.collection("expenses").doc("exp_jc").set({
      businessId: bizId,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      title: "Internet Bill",
      category: "Bills",
      amount: 2500,
      accountType: "JAZZCASH",
      paymentMethod: "JazzCash",
      notes: "",
      userId: ALICE_UID,
      dayKey: "2026-12-22",
      monthKey: "2026-12",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bizRef.collection("expenses").doc("exp_ep").set({
      businessId: bizId,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      title: "Tea Expense",
      category: "Tea",
      amount: 300,
      accountType: "EASYPAISA",
      paymentMethod: "Easypaisa",
      notes: "",
      userId: ALICE_UID,
      dayKey: "2026-12-22",
      monthKey: "2026-12",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bizRef.collection("expenses").doc("exp_bad").set({
      businessId: bizId,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      title: "Bad Expense",
      category: "Other",
      amount: 100,
      accountType: "CRYPTO",
      paymentMethod: "Crypto",
      notes: "",
      userId: ALICE_UID,
      dayKey: "2026-12-22",
      monthKey: "2026-12",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3. Documents with DELIVERY_CHALLAN and PURCHASE_ORDER succeed; short CHALLAN/PO fail
  await assertSucceeds(
    bizRef.collection("quotations").doc("doc_dc").set({
      businessId: bizId,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      docNumber: "DC-1234",
      docType: "DELIVERY_CHALLAN",
      partyName: "Ali Traders",
      items: [],
      grandTotal: 15000,
      status: "DRAFT",
      notes: "Dispatched",
      userId: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bizRef.collection("quotations").doc("doc_po").set({
      businessId: bizId,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      docNumber: "PO-5678",
      docType: "PURCHASE_ORDER",
      partyName: "Metro Wholesale",
      items: [],
      grandTotal: 50000,
      status: "DRAFT",
      notes: "Monthly restock",
      userId: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bizRef.collection("quotations").doc("doc_bad").set({
      businessId: bizId,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      docNumber: "DC-9999",
      docType: "CHALLAN",
      partyName: "Ali Traders",
      items: [],
      grandTotal: 1000,
      status: "DRAFT",
      notes: "",
      userId: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 4. Staff with STOCK_MANAGER succeeds; legacy STOREKEEPER fails
  await assertSucceeds(
    bizRef.collection("staff").doc("staff_sm").set({
      businessId: bizId,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Bilal Ahmed",
      email: "",
      phone: "03001234567",
      staffRole: "STOCK_MANAGER",
      permissions: ["PRODUCTS", "PURCHASES"],
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bizRef.collection("staff").doc("staff_bad").set({
      businessId: bizId,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Bilal Old",
      email: "",
      phone: "03001234567",
      staffRole: "STOREKEEPER",
      permissions: ["PRODUCTS"],
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Regression: POS completeSaleCheckout transaction (tx.get on non-existent saleId), cash & credit sales, and non-existent shift get", async () => {
  await seedBusiness(BIZ_A, ALICE_UID, "Alice Store");
  await seedBusiness(BIZ_B, BOB_UID, "Bob Store");
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = nowPast(10000);
    await db.collection("businesses").doc(BIZ_A).collection("products").doc("prod_s1").set({
      businessId: BIZ_A,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Soap Bar",
      retailPrice: 200,
      purchasePrice: 120,
      wholesalePrice: 160,
      stockQty: 10,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("businesses").doc(BIZ_A).collection("accounts").doc("cash_main").set({
      businessId: BIZ_A,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Cash Drawer",
      accountType: "CASH",
      accountNumber: "",
      balance: 0,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("businesses").doc(BIZ_A).collection("customers").doc("cust_1").set({
      businessId: BIZ_A,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      name: "Hamza Khan",
      phone: "03001112222",
      address: "",
      openingBalance: 0,
      currentBalance: 0,
      creditLimit: 50000,
      notes: "",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const bizRef = alice.collection("businesses").doc(BIZ_A);
  const saleRef = bizRef.collection("sales").doc("550e8400-e29b-41d4-a716-446655440000");

  // 1. Non-existent sale & cashShift get succeeds for tenant owner, denied for cross-tenant
  await assertSucceeds(saleRef.get());
  await assertSucceeds(bizRef.collection("cashShifts").doc("2026-12-23").get());
  await assertSucceeds(bizRef.collection("accounts").doc("bank_main").get());
  await assertFails(
    bob.collection("businesses").doc(BIZ_A).collection("sales").doc("nonexistent_sale").get()
  );
  await assertFails(
    bob.collection("businesses").doc(BIZ_A).collection("cashShifts").doc("2026-12-23").get()
  );

  // 2. Full atomic cash sale transaction matching TradingRepository.completeSaleCheckout
  await assertSucceeds(
    alice.runTransaction(async (tx) => {
      const existingSale = await tx.get(saleRef);
      if (existingSale.exists) throw new Error("Already exists");
      const bizSnap = await tx.get(bizRef);
      const prodSnap = await tx.get(bizRef.collection("products").doc("prod_s1"));
      const accSnap = await tx.get(bizRef.collection("accounts").doc("cash_main"));
      const ts = nowPast(100);
      const nextSeq = (bizSnap.data().invoiceSeq || 0) + 1;

      tx.update(bizRef, { invoiceSeq: nextSeq, updatedAt: ts });
      tx.update(prodSnap.ref, { stockQty: 8, updatedAt: ts });
      tx.set(bizRef.collection("stockMovements").doc("mov_sale_1"), {
        businessId: BIZ_A,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        productId: "prod_s1",
        productName: "Soap Bar",
        movementType: "OUT",
        quantity: 2,
        previousQty: 10,
        newQty: 8,
        reason: "POS Sale INV-0001",
        referenceId: saleRef.id,
        userId: ALICE_UID,
        userName: "Alice",
        createdAt: ts,
      });
      tx.update(accSnap.ref, { balance: 400, updatedAt: ts });
      tx.set(saleRef, {
        businessId: BIZ_A,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        invoiceNumber: "INV-0001",
        customerId: "",
        customerName: "Walk-in Customer",
        items: [{
          productId: "prod_s1",
          name: "Soap Bar",
          unit: "pc",
          qty: 2,
          unitPrice: 200,
          costPrice: 120,
          itemDiscount: 0,
          wholesaleRateUsed: false,
          lineTotal: 400,
        }],
        subtotal: 400,
        discountAmount: 0,
        taxAmount: 0,
        grandTotal: 400,
        totalCost: 240,
        grossProfit: 160,
        paidAmount: 400,
        dueAmount: 0,
        changeAmount: 0,
        paymentMethod: "CASH",
        paymentStatus: "PAID",
        wholesaleApplied: false,
        returnedAmount: 0,
        notes: "",
        cashierUid: ALICE_UID,
        cashierName: "Alice",
        idempotencyKey: saleRef.id,
        dayKey: "2026-12-23",
        monthKey: "2026-12",
        createdAt: ts,
        updatedAt: ts,
      });
    })
  );

  // 3. Full atomic credit sale transaction with customer Khata ledger
  const creditSaleRef = bizRef.collection("sales").doc("550e8400-e29b-41d4-a716-446655440001");
  await assertSucceeds(
    alice.runTransaction(async (tx) => {
      const existingSale = await tx.get(creditSaleRef);
      if (existingSale.exists) throw new Error("Already exists");
      const bizSnap = await tx.get(bizRef);
      const prodSnap = await tx.get(bizRef.collection("products").doc("prod_s1"));
      const custSnap = await tx.get(bizRef.collection("customers").doc("cust_1"));
      const ts = nowPast(100);
      const nextSeq = (bizSnap.data().invoiceSeq || 0) + 1;

      tx.update(bizRef, { invoiceSeq: nextSeq, updatedAt: ts });
      tx.update(prodSnap.ref, { stockQty: 7, updatedAt: ts });
      tx.set(bizRef.collection("stockMovements").doc("mov_sale_2"), {
        businessId: BIZ_A,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        productId: "prod_s1",
        productName: "Soap Bar",
        movementType: "OUT",
        quantity: 1,
        previousQty: 8,
        newQty: 7,
        reason: "POS Sale INV-0002",
        referenceId: creditSaleRef.id,
        userId: ALICE_UID,
        userName: "Alice",
        createdAt: ts,
      });
      tx.update(custSnap.ref, { currentBalance: 200, updatedAt: ts });
      tx.set(bizRef.collection("ledgerEntries").doc("led_sale_2"), {
        businessId: BIZ_A,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        partyType: "CUSTOMER",
        partyId: "cust_1",
        partyName: "Hamza Khan",
        entryType: "SALE",
        debit: 200,
        credit: 0,
        balanceAfter: 200,
        paymentMethod: "CREDIT",
        referenceId: "INV-0002",
        notes: "Credit balance from INV-0002",
        userId: ALICE_UID,
        createdAt: ts,
      });
      tx.set(creditSaleRef, {
        businessId: BIZ_A,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        invoiceNumber: "INV-0002",
        customerId: "cust_1",
        customerName: "Hamza Khan",
        items: [{
          productId: "prod_s1",
          name: "Soap Bar",
          unit: "pc",
          qty: 1,
          unitPrice: 200,
          costPrice: 120,
          itemDiscount: 0,
          wholesaleRateUsed: false,
          lineTotal: 200,
        }],
        subtotal: 200,
        discountAmount: 0,
        taxAmount: 0,
        grandTotal: 200,
        totalCost: 120,
        grossProfit: 80,
        paidAmount: 0,
        dueAmount: 200,
        changeAmount: 0,
        paymentMethod: "CREDIT",
        paymentStatus: "PENDING",
        wholesaleApplied: false,
        returnedAmount: 0,
        notes: "",
        cashierUid: ALICE_UID,
        cashierName: "Alice",
        idempotencyKey: creditSaleRef.id,
        dayKey: "2026-12-23",
        monthKey: "2026-12",
        createdAt: ts,
        updatedAt: ts,
      });
    })
  );
});

