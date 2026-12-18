const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const BIZ_ID = "biz_freshmart_01";
const BRANCH_ID = "branch_main_01";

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

test("Unauthenticated user cannot read or write any tenant data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("businesses").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID).set({
      userId: ALICE_UID,
      name: "Rogue Store",
      businessType: "GROCERY",
      currencySymbol: "₹",
      defaultTaxPercent: 5,
      planName: "STARTER",
      planStatus: "TRIAL",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create UserProfile, Business, Branch, and Product; rejects ghost fields & future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Owner",
      email: "alice@retailflow.app",
      subscriptionTier: "GROWTH",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID).set({
      userId: ALICE_UID,
      name: "FreshMart Supermarket",
      businessType: "SUPERMARKET",
      gstin: "27AABCU9603R1ZM",
      currencySymbol: "₹",
      defaultTaxPercent: 18,
      address: "MG Road, Bengaluru",
      phone: "+91-9876543210",
      planName: "GROWTH",
      planStatus: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject ghost field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("businesses").doc("biz_ghost").set({
      userId: ALICE_UID,
      name: "Ghost Store",
      businessType: "GROCERY",
      currencySymbol: "₹",
      defaultTaxPercent: 5,
      planName: "STARTER",
      planStatus: "TRIAL",
      isVerifiedAdmin: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("businesses").doc("biz_future").set({
      userId: ALICE_UID,
      name: "Future Store",
      businessType: "GROCERY",
      currencySymbol: "₹",
      defaultTaxPercent: 5,
      planName: "STARTER",
      planStatus: "TRIAL",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Branch create
  await assertSucceeds(
    aliceDb
      .collection("users").doc(ALICE_UID)
      .collection("businesses").doc(BIZ_ID)
      .collection("branches").doc(BRANCH_ID)
      .set({
        userId: ALICE_UID,
        businessId: BIZ_ID,
        name: "Indiranagar Flagship",
        branchType: "SUPERMARKET",
        city: "Bengaluru",
        counterCount: 4,
        active: true,
        createdAt: past,
        updatedAt: past,
      })
  );

  // Product create & partial update
  const prodRef = aliceDb
    .collection("users").doc(ALICE_UID)
    .collection("businesses").doc(BIZ_ID)
    .collection("products").doc("prod_milk_01");

  await assertSucceeds(
    prodRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      branchId: BRANCH_ID,
      name: "Organic Whole Milk 1L",
      sku: "SKU-MLK-1L",
      barcode: "8901234567890",
      skcCode: "SKC-DAI-567890",
      category: "Dairy",
      unit: "pcs",
      variantLabel: "1L Tetra",
      costPrice: 52.0,
      sellingPrice: 68.0,
      gstPercent: 5.0,
      stockQty: 120.0,
      reorderLevel: 25.0,
      damagedQty: 0.0,
      batchNumber: "B2026-12A",
      expiryEpochMs: 1800000000000,
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    prodRef.update({
      stockQty: 118.0,
      skcCode: "SKC-DAI-567891",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    prodRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's business or subcollections", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID).set({
      userId: ALICE_UID,
      name: "Alice Retail",
      businessType: "GROCERY",
      currencySymbol: "₹",
      defaultTaxPercent: 5,
      planName: "STARTER",
      planStatus: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("businesses").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID).update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Invoices enforce terminal state locking and allow HELD -> PAID and PAID -> RETURNED", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const invRef = aliceDb
    .collection("users").doc(ALICE_UID)
    .collection("businesses").doc(BIZ_ID)
    .collection("invoices").doc("inv_001");

  await assertSucceeds(
    invRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      branchId: BRANCH_ID,
      counterName: "Counter 1",
      invoiceNumber: "INV-2026-0001",
      customerId: "",
      customerName: "Walk-in Customer",
      status: "HELD",
      paymentMethod: "UPI",
      cashAmount: 0.0,
      upiAmount: 136.0,
      cardAmount: 0.0,
      subtotal: 129.52,
      discountAmount: 0.0,
      gstAmount: 6.48,
      totalAmount: 136.0,
      couponCode: "",
      loyaltyPointsEarned: 13,
      loyaltyPointsRedeemed: 0,
      notes: "Hold while customer grabs bread",
      itemSummary: "2x Organic Whole Milk 1L",
      items: [{ productId: "prod_milk_01", name: "Organic Whole Milk 1L", qty: 2, unitPrice: 68.0 }],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Resume HELD -> PAID
  await assertSucceeds(
    invRef.update({
      status: "PAID",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // PAID -> RETURNED allowed
  await assertSucceeds(
    invRef.update({
      status: "RETURNED",
      notes: "Customer returned unopened pack",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // RETURNED is terminal: further update must fail
  await assertFails(
    invRef.update({
      status: "PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("StockMovements, LedgerEntries, and AuditLogs are append-only (no client update/delete)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const base = aliceDb.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID);

  const movRef = base.collection("stockMovements").doc("mov_1");
  await assertSucceeds(
    movRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      productId: "prod_milk_01",
      productName: "Organic Whole Milk 1L",
      fromBranchId: BRANCH_ID,
      toBranchId: "",
      movementType: "SALE",
      deltaQty: -2.0,
      balanceAfter: 118.0,
      referenceId: "inv_001",
      note: "POS Counter 1 checkout",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(movRef.update({ deltaQty: 0.0, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(movRef.delete());

  const auditRef = base.collection("auditLogs").doc("aud_1");
  await assertSucceeds(
    auditRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      actorEmail: "alice@retailflow.app",
      actorRole: "OWNER",
      action: "POS_CHECKOUT",
      module: "POS",
      details: "Completed INV-2026-0001",
      severity: "INFO",
      createdAt: past,
    })
  );
  await assertFails(auditRef.update({ action: "TAMPERED" }));
  await assertFails(auditRef.delete());
});

test("Expansion subcollections enforce schema, idempotency immutability, and reject secret fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const base = aliceDb.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID);

  // IndustryRecord create & update
  const recRef = base.collection("industryRecords").doc("kot_01");
  await assertSucceeds(
    recRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      branchId: BRANCH_ID,
      moduleType: "RESTAURANT_KOT",
      title: "Table 4 - Masala Dosa x2",
      code: "KOT-101",
      status: "PREPARING",
      primaryRef: "Table 4",
      secondaryRef: "Chef Arjun",
      amount: 240.0,
      quantity: 2.0,
      notes: "Extra chutney",
      customData: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(recRef.update({ status: "READY", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("businesses").doc(BIZ_ID).collection("industryRecords").get());

  // IntegrationConnector rejects unknown secret key fields
  await assertFails(
    base.collection("integrations").doc("int_bad").set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      providerName: "Razorpay",
      category: "PAYMENT",
      endpointUrl: "https://api.razorpay.com",
      accountHint: "rzp_live_hint",
      apiSecret: "SECRET_SHOULD_FAIL",
      enabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    base.collection("integrations").doc("int_good").set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      providerName: "Razorpay UPI",
      category: "PAYMENT",
      endpointUrl: "https://api.razorpay.com/v1",
      accountHint: "Merchant #8821",
      enabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // IdempotencyLock is create-once immutable
  const lockRef = base.collection("idempotencyLocks").doc("idem_key_001");
  await assertSucceeds(
    lockRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      invoiceId: "inv_001",
      amount: 136.0,
      createdAt: past,
    })
  );
  await assertFails(lockRef.update({ amount: 0.0 }));
  await assertFails(lockRef.delete());

  // AutomationRule, ScheduledReport, WorkforceLog
  await assertSucceeds(
    base.collection("automations").doc("rule_1").set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      name: "Low Stock Alert",
      triggerType: "LOW_STOCK",
      thresholdValue: 10.0,
      actionType: "AUDIT_ALERT",
      targetLabel: "Inventory Manager",
      active: true,
      runCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    base.collection("scheduledReports").doc("rep_1").set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      name: "Weekly P&L",
      reportType: "FINANCIAL_PL",
      exportFormat: "PDF",
      frequency: "WEEKLY",
      recipientEmail: "owner@retailflow.app",
      lastRunEpochMs: 0,
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  const wfRef = base.collection("workforceLogs").doc("wf_1");
  await assertSucceeds(
    wfRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      employeeId: "emp_1",
      employeeName: "Rohan",
      logType: "LEAVE_REQUEST",
      status: "PENDING",
      hoursOrDays: 2.0,
      note: "Family travel",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(wfRef.update({ status: "APPROVED", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(wfRef.delete());

  await assertSucceeds(
    base.collection("integrations").doc("int_skc_1").set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      providerName: "SKC Stock Control",
      category: "SKC_SYNC",
      endpointUrl: "skc://catalog-sync",
      accountHint: "Auto-SKC Enabled",
      enabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    base.collection("integrations").doc("int_excel_1").set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      providerName: "Excel XLSX Storage",
      category: "EXCEL_STORAGE",
      endpointUrl: "saf://document-storage",
      accountHint: "Multi-sheet .xlsx",
      enabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // LoyaltyTransaction append-only enforcement
  const loyRef = base.collection("loyaltyTransactions").doc("loy_1");
  await assertSucceeds(
    loyRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      customerId: "cust_1",
      customerName: "Ananya Sharma",
      invoiceId: "inv_001",
      invoiceNumber: "INV-2026-0001",
      txType: "EARN",
      pointsDelta: 12,
      balanceAfter: 252,
      note: "Invoice bill earn",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(loyRef.update({ pointsDelta: 999, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(loyRef.delete());

  // MessageHistory allow create & delivery status update, disallow delete
  const msgRef = base.collection("messageHistory").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      businessId: BIZ_ID,
      customerId: "cust_1",
      customerName: "Ananya Sharma",
      customerPhone: "+919845022319",
      invoiceId: "inv_001",
      invoiceNumber: "INV-2026-0001",
      channel: "WHATSAPP",
      templateKind: "INVOICE",
      status: "FAILED",
      messageBody: "Dear Ananya, thank you for shopping at RETAIL GO!",
      providerMessageId: "",
      errorMessage: "Relay not configured",
      retryCount: 0,
      consentVerified: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    msgRef.update({
      status: "SENT",
      providerMessageId: "wamid.12345",
      errorMessage: "",
      retryCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(msgRef.delete());
});

test("Public storefronts allow signed-in browse but restrict writes to ownerUid; onlineOrders allow dual-party customer/seller workflow", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  const storeRef = aliceDb.collection("storefronts").doc(BIZ_ID);
  await assertSucceeds(
    storeRef.set({
      ownerUid: ALICE_UID,
      businessId: BIZ_ID,
      storeName: "RETAIL GO Mart",
      storeCode: "RG-RETA-SH01",
      businessType: "SUPERMARKET",
      address: "MG Road",
      phone: "+91-9876543210",
      currencySymbol: "₹",
      upiId: "sivacreation6-3@oksbi",
      upiPayeeName: "Siva Sakthi",
      onlineStoreEnabled: true,
      deliveryFee: 0.0,
      minOrderAmount: 0.0,
      productCount: 1,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    storeRef.collection("onlineProducts").doc("prod_1").set({
      ownerUid: ALICE_UID,
      storeId: BIZ_ID,
      businessId: BIZ_ID,
      productId: "prod_1",
      name: "Basmati Rice 5kg",
      sku: "SKU-RICE-5K",
      barcode: "8901234567891",
      skcCode: "SKC-GRO-567891",
      category: "Grocery",
      unit: "bag",
      variantLabel: "5kg",
      sellingPrice: 520.0,
      gstPercent: 5.0,
      availableQty: 25.0,
      sizeAttr: "",
      colorAttr: "",
      weightBased: false,
      rxRequired: false,
      warrantyMonths: 0,
      publishedOnline: true,
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Customer Bob can browse storefront & online products
  await assertSucceeds(bobDb.collection("storefronts").doc(BIZ_ID).get());
  await assertSucceeds(bobDb.collection("storefronts").doc(BIZ_ID).collection("onlineProducts").get());

  // Customer Bob CANNOT tamper with Alice's storefront or product price
  await assertFails(
    bobDb.collection("storefronts").doc(BIZ_ID).collection("onlineProducts").doc("prod_1").update({
      sellingPrice: 1.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Customer Bob places online order
  const orderRef = bobDb.collection("onlineOrders").doc("ord_001");
  await assertSucceeds(
    orderRef.set({
      customerUid: BOB_UID,
      customerEmail: "bob@example.com",
      ownerUid: ALICE_UID,
      storeId: BIZ_ID,
      businessId: BIZ_ID,
      storeName: "RETAIL GO Mart",
      storePhone: "+91-9876543210",
      upiId: "sivacreation6-3@oksbi",
      upiPayeeName: "Siva Sakthi",
      orderNumber: "ORD-1001",
      customerName: "Bob Buyer",
      customerPhone: "+919000000001",
      deliveryAddress: "12 Park Avenue, Bengaluru",
      paymentMethod: "UPI",
      paymentStatus: "PAID_UPI",
      upiTransactionRef: "UTR445566",
      fulfillmentStatus: "PENDING",
      items: [{ productId: "prod_1", name: "Basmati Rice 5kg", sku: "SKU-RICE-5K", qty: 2, unitPrice: 520.0, gstPercent: 5.0, lineTotal: 1092.0 }],
      itemSummary: "2x Basmati Rice 5kg",
      subtotal: 1040.0,
      gstAmount: 52.0,
      deliveryFee: 0.0,
      totalAmount: 1092.0,
      notes: "Ring doorbell",
      syncedToSellerLedger: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Seller Alice can query her incoming orders & update fulfillment status
  await assertSucceeds(
    aliceDb.collection("onlineOrders").where("ownerUid", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("onlineOrders").doc("ord_001").update({
      fulfillmentStatus: "PACKED",
      syncedToSellerLedger: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Once PACKED, customer Bob cannot cancel or alter totalAmount
  await assertFails(
    orderRef.update({
      fulfillmentStatus: "CANCELLED",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});



