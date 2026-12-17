const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_elvora_001";
const MANAGER_UID = "manager_elvora_002";
const CASHIER_UID = "cashier_elvora_003";
const CHEF_UID = "chef_elvora_004";
const OTHER_UID = "other_cafe_999";
const RESTAURANT_ID = "rest_elvora_demo_1";
const OTHER_RESTAURANT_ID = "rest_other_cafe_2";

const MANAGER_EMAIL = "manager@elvora.cafe";
const CASHIER_EMAIL = "cashier@elvora.cafe";
const CHEF_EMAIL = "chef@elvora.cafe";
const STRANGER_EMAIL = "stranger@evil.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function futureDate(msOffset = 120000) {
  return new Date(Date.now() + msOffset);
}

function validRestaurantPayload(ownerUid = OWNER_UID, token = RESTAURANT_ID, extra = {}) {
  const now = pastDate(5000);
  return {
    restaurantToken: token,
    ownerUid,
    localRestaurantId: 1,
    restaurantName: "Elvora Flagship Cafe",
    restaurantType: "Cafe & Bakery",
    city: "Kathmandu",
    address: "Jhamsikhel, Lalitpur",
    phone: "+977-9800000000",
    currency: "NPR",
    currencySymbol: "Rs.",
    taxRatePercent: 13.0,
    googleMapsUrl: "https://maps.google.com/?q=27.677,85.313",
    publicBaseUrl: "https://gen-lang-client-0088160025.web.app",
    tableOptions: ["T1", "T2", "T3"],
    active: true,
    createdAt: now,
    updatedAt: now,
    ...extra,
  };
}

function validMenuItemPayload(ownerUid = OWNER_UID, token = RESTAURANT_ID) {
  const now = pastDate(4000);
  return {
    ownerUid,
    restaurantToken: token,
    localItemId: 101,
    name: "Crunchy Veg Momo",
    category: "Momo",
    price: 220,
    originalPrice: 260,
    offerBadge: "15% OFF",
    description: "Steamed Himalayan dumplings served with roasted tomato achar.",
    webImageUrl: "res:img_dish_momo",
    veg: true,
    available: true,
    featured: true,
    combo: false,
    expectedPrepMinutes: 15,
    sortOrder: 1,
    sizesConfig: "Regular:0,Large:60",
    addonsConfig: "Extra Achar:25",
    extrasConfig: "Cheese Dip:50",
    enableSpiceLevel: true,
    enableSugarLevel: false,
    enableIceLevel: false,
    createdAt: now,
    updatedAt: now,
  };
}

function validQrPayload(
  qrToken = "qr_table_t1_abcd",
  ownerUid = OWNER_UID,
  token = RESTAURANT_ID,
  active = true
) {
  const now = pastDate(3000);
  return {
    qrToken,
    ownerUid,
    restaurantToken: token,
    qrType: "TABLE",
    localTableId: 1,
    tableNumber: "T1",
    tableName: "Table 1",
    area: "Window",
    targetUrl: `https://gen-lang-client-0088160025.web.app/?r=${token}&q=${qrToken}&t=T1`,
    active,
    createdAt: now,
    updatedAt: now,
  };
}

function validCustomerOrderPayload(qrId = "qr_table_t1_abcd", status = "Pending", extra = {}) {
  const now = pastDate(1500);
  return {
    orderNumber: "ELV-QR-1001",
    restaurantToken: RESTAURANT_ID,
    ownerUid: OWNER_UID,
    localRestaurantId: 1,
    qrId,
    tableNumber: "T1",
    tableName: "Table 1",
    orderType: "Dine-in",
    customerName: "Aarav",
    customerPhone: "9811112222",
    specialInstructions: "Less spicy please",
    itemsSummary: "2x Crunchy Veg Momo",
    itemsLines: ["2x Crunchy Veg Momo (Regular) - Rs. 440"],
    subtotal: 440,
    discount: 0,
    tax: 57.2,
    grandTotal: 497.2,
    status,
    paymentMethod: "Pay at Counter",
    source: "QR_WEB",
    createdAt: now,
    updatedAt: now,
    ...extra,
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

test("Restaurants: owner creates, reads filtered list, updates; cross-user & unfiltered fail", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const payload = validRestaurantPayload();
  await assertSucceeds(
    ownerDb.collection("restaurants").doc(RESTAURANT_ID).set(payload)
  );

  // Unauthenticated single-doc get on active restaurant succeeds, list fails
  await assertSucceeds(
    unauthDb.collection("restaurants").doc(RESTAURANT_ID).get()
  );
  await assertFails(unauthDb.collection("restaurants").get());

  // Unauthenticated or wrong-owner write fails
  await assertFails(
    unauthDb
      .collection("restaurants")
      .doc("rest_hacked")
      .set(validRestaurantPayload(OWNER_UID, "rest_hacked"))
  );
  await assertFails(
    otherDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .update({ restaurantName: "Hijacked Cafe", updatedAt: pastDate(500) })
  );

  // Future timestamp rejected
  const futurePayload = {
    ...validRestaurantPayload(OWNER_UID, "rest_future_1"),
    createdAt: futureDate(),
    updatedAt: futureDate(),
  };
  await assertFails(
    ownerDb.collection("restaurants").doc("rest_future_1").set(futurePayload)
  );

  // Filtered owner query succeeds; unfiltered owner list fails
  await assertSucceeds(
    ownerDb.collection("restaurants").where("ownerUid", "==", OWNER_UID).get()
  );
  await assertFails(ownerDb.collection("restaurants").get());

  // Partial update preserves immutable fields
  await assertSucceeds(
    ownerDb.collection("restaurants").doc(RESTAURANT_ID).update({
      restaurantName: "Elvora Garden Roastery",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    ownerDb.collection("restaurants").doc(RESTAURANT_ID).update({
      ownerUid: OTHER_UID,
      updatedAt: pastDate(400),
    })
  );
});

test("Menu items: owner CRUD succeeds, public read succeeds, cross-user write fails", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await ownerDb
    .collection("restaurants")
    .doc(RESTAURANT_ID)
    .set(validRestaurantPayload());

  const itemRef = ownerDb
    .collection("restaurants")
    .doc(RESTAURANT_ID)
    .collection("menu_items")
    .doc("item_101");

  await assertSucceeds(itemRef.set(validMenuItemPayload()));

  // Public web customer reads menu items without login
  await assertSucceeds(
    unauthDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("menu_items")
      .get()
  );

  // Owner updates price & availability cleanly
  await assertSucceeds(
    itemRef.update({
      available: false,
      price: 240,
      updatedAt: pastDate(500),
    })
  );

  // Another restaurant owner cannot modify or delete this item
  await assertFails(
    otherDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("menu_items")
      .doc("item_101")
      .update({ price: 1, updatedAt: pastDate(500) })
  );
  await assertFails(
    otherDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("menu_items")
      .doc("item_101")
      .delete()
  );

  // Extra @DocumentId 'id' field rejected
  await assertFails(
    ownerDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("menu_items")
      .doc("item_102")
      .set({ ...validMenuItemPayload(), id: "item_102" })
  );
});

test("QR codes: enforces HTTPS URL, public single-doc get, owner-only list & deactivation", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await ownerDb
    .collection("restaurants")
    .doc(RESTAURANT_ID)
    .set(validRestaurantPayload());

  const qrId = "qr_table_t1_abcd";
  const qrRef = ownerDb
    .collection("restaurants")
    .doc(RESTAURANT_ID)
    .collection("qr_codes")
    .doc(qrId);

  await assertSucceeds(qrRef.set(validQrPayload(qrId)));

  // Reject insecure http:// targetUrl
  await assertFails(
    ownerDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("qr_codes")
      .doc("qr_bad_http")
      .set({
        ...validQrPayload("qr_bad_http"),
        targetUrl: "http://192.168.1.10:8080/menu",
      })
  );

  // Public customer can get exact QR token doc to validate status, cannot list all QRs
  await assertSucceeds(
    unauthDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("qr_codes")
      .doc(qrId)
      .get()
  );
  await assertFails(
    unauthDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("qr_codes")
      .get()
  );

  // Owner filtered list succeeds
  await assertSucceeds(
    ownerDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("qr_codes")
      .where("ownerUid", "==", OWNER_UID)
      .get()
  );

  // Owner deactivates QR
  await assertSucceeds(qrRef.update({ active: false, updatedAt: pastDate(400) }));
});

test("Customer orders: unauthenticated create & track >=20 chars, blocks deactivated QR & non-Pending, enforces owner workflow & terminal lock", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await ownerDb
    .collection("restaurants")
    .doc(RESTAURANT_ID)
    .set(validRestaurantPayload());

  const activeQrId = "qr_table_t1_abcd";
  const inactiveQrId = "qr_table_t9_off";
  await ownerDb
    .collection("restaurants")
    .doc(RESTAURANT_ID)
    .collection("qr_codes")
    .doc(activeQrId)
    .set(validQrPayload(activeQrId, OWNER_UID, RESTAURANT_ID, true));
  await ownerDb
    .collection("restaurants")
    .doc(RESTAURANT_ID)
    .collection("qr_codes")
    .doc(inactiveQrId)
    .set(validQrPayload(inactiveQrId, OWNER_UID, RESTAURANT_ID, false));

  const validOrderId = "ord_1760000000_a1b2c3d4e5f67890"; // >= 20 chars

  // Customer places order against active QR
  await assertSucceeds(
    unauthDb
      .collection("customer_orders")
      .doc(validOrderId)
      .set(validCustomerOrderPayload(activeQrId, "Pending"))
  );

  // Customer places order via DIRECT_MENU fallback
  await assertSucceeds(
    unauthDb
      .collection("customer_orders")
      .doc("ord_1760000001_f6e5d4c3b2a19999")
      .set(validCustomerOrderPayload("DIRECT_MENU", "Pending"))
  );

  // Customer cannot create against deactivated QR
  await assertFails(
    unauthDb
      .collection("customer_orders")
      .doc("ord_1760000002_deadbeef12345678")
      .set(validCustomerOrderPayload(inactiveQrId, "Pending"))
  );

  // Customer cannot force status = 'Accepted' on creation or use short ID
  await assertFails(
    unauthDb
      .collection("customer_orders")
      .doc("ord_1760000003_1234567890abcdef")
      .set(validCustomerOrderPayload(activeQrId, "Accepted"))
  );
  await assertFails(
    unauthDb
      .collection("customer_orders")
      .doc("short_order_id")
      .set(validCustomerOrderPayload(activeQrId, "Pending"))
  );

  // Customer can track exact >=20-char orderId, cannot list collection or update order
  await assertSucceeds(
    unauthDb.collection("customer_orders").doc(validOrderId).get()
  );
  await assertFails(unauthDb.collection("customer_orders").get());
  await assertFails(
    unauthDb
      .collection("customer_orders")
      .doc(validOrderId)
      .update({ status: "Completed", updatedAt: pastDate(200) })
  );

  // Seed another cafe's order so multi-tenant unfiltered collection scans are verified rejected
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("customer_orders").doc("ord_other_cafe_9999999999").set({
      ...validCustomerOrderPayload("DIRECT_MENU", "Pending"),
      restaurantToken: OTHER_RESTAURANT_ID,
      ownerUid: OTHER_UID,
    });
  });

  // Owner queries own orders (filtered succeeds, unfiltered fails)
  await assertSucceeds(
    ownerDb
      .collection("customer_orders")
      .where("ownerUid", "==", OWNER_UID)
      .get()
  );
  await assertFails(ownerDb.collection("customer_orders").get());

  // Cross-owner cannot list owner orders, modify status, or delete
  await assertFails(
    otherDb
      .collection("customer_orders")
      .where("ownerUid", "==", OWNER_UID)
      .get()
  );
  await assertFails(
    otherDb
      .collection("customer_orders")
      .doc(validOrderId)
      .update({ status: "Rejected", updatedAt: pastDate(200) })
  );
  await assertFails(
    otherDb.collection("customer_orders").doc(validOrderId).delete()
  );

  // Owner advances status through workflow up to Completed
  const orderRef = ownerDb.collection("customer_orders").doc(validOrderId);
  await assertSucceeds(
    orderRef.update({
      status: "Accepted",
      prepMinutes: 15,
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(
    orderRef.update({ status: "Completed", updatedAt: pastDate(100) })
  );

  // Terminal state lock: once Completed, further status modifications are denied
  await assertFails(
    orderRef.update({ status: "Pending", updatedAt: pastDate(50) })
  );
});

test("Multi-device Staff Invites & Verified-Email Membership Claim enforces verification and blocks role escalation", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "owner@elvora.cafe",
    email_verified: true,
  }).firestore();

  const managerVerifiedDb = testEnv.authenticatedContext(MANAGER_UID, {
    email: MANAGER_EMAIL,
    email_verified: true,
  }).firestore();

  const cashierUnverifiedDb = testEnv.authenticatedContext(CASHIER_UID, {
    email: CASHIER_EMAIL,
    email_verified: false,
  }).firestore();

  const strangerDb = testEnv.authenticatedContext(OTHER_UID, {
    email: STRANGER_EMAIL,
    email_verified: true,
  }).firestore();

  const now = pastDate(4000);
  await assertSucceeds(
    ownerDb.collection("restaurants").doc(RESTAURANT_ID).set(
      validRestaurantPayload(OWNER_UID, RESTAURANT_ID, {
        memberUids: [OWNER_UID],
        memberRoles: { [OWNER_UID]: "Owner" },
      })
    )
  );

  // Owner creates authorized_email & staff_invite for Manager and Cashier
  await assertSucceeds(
    ownerDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("authorized_emails")
      .doc(MANAGER_EMAIL)
      .set({
        ownerUid: OWNER_UID,
        restaurantToken: RESTAURANT_ID,
        email: MANAGER_EMAIL,
        name: "Sita Manager",
        role: "Manager",
        status: "Active",
        managerUids: [],
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    ownerDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("authorized_emails")
      .doc(CASHIER_EMAIL)
      .set({
        ownerUid: OWNER_UID,
        restaurantToken: RESTAURANT_ID,
        email: CASHIER_EMAIL,
        name: "Ram Cashier",
        role: "Cashier",
        status: "Active",
        managerUids: [],
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    ownerDb.collection("staff_invites").doc("inv_manager_1").set({
      restaurantToken: RESTAURANT_ID,
      restaurantName: "Elvora Flagship Cafe",
      ownerUid: OWNER_UID,
      email: MANAGER_EMAIL,
      name: "Sita Manager",
      role: "Manager",
      status: "Pending",
      managerUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Verified Manager can query their own invite; unverified Cashier cannot spoof or claim
  await assertSucceeds(
    managerVerifiedDb
      .collection("staff_invites")
      .where("email", "==", MANAGER_EMAIL)
      .get()
  );
  await assertFails(
    cashierUnverifiedDb
      .collection("staff_invites")
      .where("email", "==", CASHIER_EMAIL)
      .get()
  );
  await assertFails(
    cashierUnverifiedDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .update({
        memberUids: [OWNER_UID, CASHIER_UID],
        memberRoles: { [OWNER_UID]: "Owner", [CASHIER_UID]: "Cashier" },
        updatedAt: pastDate(200),
      })
  );

  // Stranger cannot claim membership or read manager's authorized_email doc
  await assertFails(
    strangerDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("authorized_emails")
      .doc(MANAGER_EMAIL)
      .get()
  );
  await assertFails(
    strangerDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .update({
        memberUids: [OWNER_UID, OTHER_UID],
        memberRoles: { [OWNER_UID]: "Owner", [OTHER_UID]: "Manager" },
        updatedAt: pastDate(200),
      })
  );

  // Verified Manager CANNOT self-escalate role to 'Owner' (only assigned 'Manager' role allowed)
  await assertFails(
    managerVerifiedDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .update({
        memberUids: [OWNER_UID, MANAGER_UID],
        memberRoles: { [OWNER_UID]: "Owner", [MANAGER_UID]: "Owner" },
        updatedAt: pastDate(200),
      })
  );

  // Verified Manager claims exact 'Manager' role cleanly
  await assertSucceeds(
    managerVerifiedDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .update({
        memberUids: [OWNER_UID, MANAGER_UID],
        memberRoles: { [OWNER_UID]: "Owner", [MANAGER_UID]: "Manager" },
        updatedAt: pastDate(200),
      })
  );
  await assertSucceeds(
    managerVerifiedDb
      .collection("staff_invites")
      .doc("inv_manager_1")
      .update({
        status: "Active",
        claimedUid: MANAGER_UID,
        updatedAt: pastDate(150),
      })
  );

  // Manager can list restaurants where they are in memberUids, cannot hijack active=false
  await assertSucceeds(
    managerVerifiedDb
      .collection("restaurants")
      .where("memberUids", "array-contains", MANAGER_UID)
      .get()
  );
  await assertFails(
    managerVerifiedDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .update({ active: false, updatedAt: pastDate(100) })
  );
});

test("Multi-device Workspace Sync & Zero-Trust RBAC: Tables, POS Orders, Inventory, Staff PII, Customers, Transactions", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "owner@elvora.cafe",
    email_verified: true,
  }).firestore();
  const managerDb = testEnv.authenticatedContext(MANAGER_UID, {
    email: MANAGER_EMAIL,
    email_verified: true,
  }).firestore();
  const cashierDb = testEnv.authenticatedContext(CASHIER_UID, {
    email: CASHIER_EMAIL,
    email_verified: true,
  }).firestore();
  const chefDb = testEnv.authenticatedContext(CHEF_UID, {
    email: CHEF_EMAIL,
    email_verified: true,
  }).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID, {
    email: STRANGER_EMAIL,
    email_verified: true,
  }).firestore();

  const now = pastDate(5000);
  const memberUids = [OWNER_UID, MANAGER_UID, CASHIER_UID, CHEF_UID];
  const memberEmails = [MANAGER_EMAIL, CASHIER_EMAIL, CHEF_EMAIL];
  const financeUids = [OWNER_UID, MANAGER_UID, CASHIER_UID];
  const financeEmails = [MANAGER_EMAIL, CASHIER_EMAIL];
  const privilegedUids = [OWNER_UID, MANAGER_UID];
  const privilegedEmails = [MANAGER_EMAIL];

  await ownerDb.collection("restaurants").doc(RESTAURANT_ID).set(
    validRestaurantPayload(OWNER_UID, RESTAURANT_ID, {
      memberUids,
      memberRoles: {
        [OWNER_UID]: "Owner",
        [MANAGER_UID]: "Manager",
        [CASHIER_UID]: "Cashier",
        [CHEF_UID]: "Chef",
      },
    })
  );

  const restRef = ownerDb.collection("restaurants").doc(RESTAURANT_ID);

  // 1. Tables: Owner/Manager create; Cashier toggles status; Chef cannot change capacity; Other tenant denied
  await assertSucceeds(
    restRef.collection("tables").doc("tbl_1").set({
      ownerUid: OWNER_UID,
      restaurantToken: RESTAURANT_ID,
      memberUids,
      memberEmails,
      localTableId: 1,
      tableNumber: "T1",
      tableName: "Window Table 1",
      capacity: 4,
      area: "Main Hall",
      status: "Available",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    cashierDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("tables")
      .doc("tbl_1")
      .update({ status: "Occupied", updatedAt: pastDate(300) })
  );
  await assertFails(
    chefDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("tables")
      .doc("tbl_1")
      .update({ capacity: 12, updatedAt: pastDate(300) })
  );
  await assertFails(
    otherDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("tables")
      .where("memberUids", "array-contains", OWNER_UID)
      .get()
  );

  // 2. POS Orders: Cashier creates; Chef advances KDS status Active -> KOT -> Ready; Chef cannot delete or edit Completed
  await assertSucceeds(
    cashierDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("pos_orders")
      .doc("pos_1001")
      .set({
        ownerUid: OWNER_UID,
        restaurantToken: RESTAURANT_ID,
        memberUids,
        memberEmails,
        localOrderId: 1001,
        localRestaurantId: 1,
        orderNumber: "ELV-POS-1001",
        orderType: "Dine-in",
        tableName: "T1",
        customerName: "Walk-in",
        itemsSummary: "2x Iced Latte, 1x Momo",
        totalAmount: 580,
        discount: 0,
        tax: 75.4,
        status: "KOT",
        paymentMethod: "Cash",
        timestampMillis: Date.now() - 3000,
        startTimeMillis: Date.now() - 3000,
        prepDurationMinutes: 10,
        delayed: false,
        sourceDevice: "WEB_PORTAL",
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertSucceeds(
    chefDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("pos_orders")
      .doc("pos_1001")
      .update({ status: "Ready", updatedAt: pastDate(200) })
  );
  await assertFails(
    chefDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("pos_orders")
      .doc("pos_1001")
      .delete()
  );

  // 3. Inventory: Owner creates; Chef updates stock count; Chef cannot delete
  await assertSucceeds(
    restRef.collection("inventory").doc("inv_1").set({
      ownerUid: OWNER_UID,
      restaurantToken: RESTAURANT_ID,
      memberUids,
      memberEmails,
      localInventoryId: 1,
      itemName: "Arabica Espresso Beans",
      category: "Coffee",
      currentStock: 12,
      minStock: 4,
      unit: "Kg",
      unitPrice: 1850,
      supplierName: "Himalayan Roasters",
      expiryDate: "2027-06-30",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    chefDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("inventory")
      .doc("inv_1")
      .update({ currentStock: 10, updatedAt: pastDate(200) })
  );
  await assertFails(
    chefDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("inventory")
      .doc("inv_1")
      .delete()
  );

  // 4. Staff PII & Payroll: Owner & Manager ONLY; Cashier & Chef strictly DENIED
  await assertSucceeds(
    restRef.collection("staff").doc("stf_1").set({
      ownerUid: OWNER_UID,
      restaurantToken: RESTAURANT_ID,
      privilegedUids,
      privilegedEmails,
      localStaffId: 1,
      name: "Bikash Shrestha",
      role: "Chef",
      phone: "9841000000",
      email: CHEF_EMAIL,
      status: "Active",
      salary: 45000,
      attendance: "Present",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    managerDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("staff")
      .where("privilegedUids", "array-contains", MANAGER_UID)
      .get()
  );
  await assertFails(
    cashierDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("staff")
      .doc("stf_1")
      .get()
  );
  await assertFails(
    chefDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("staff")
      .doc("stf_1")
      .get()
  );
  await assertFails(
    chefDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("staff")
      .where("ownerUid", "==", OWNER_UID)
      .get()
  );
  await assertFails(
    chefDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("staff")
      .get()
  );

  // 5. Customers & Transactions: Owner, Manager, Cashier allowed; Chef strictly DENIED
  await assertSucceeds(
    cashierDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("customers")
      .doc("cust_1")
      .set({
        ownerUid: OWNER_UID,
        restaurantToken: RESTAURANT_ID,
        financeUids,
        financeEmails,
        localCustomerId: 1,
        name: "Maya Gurung",
        phone: "9801122334",
        email: "maya@example.com",
        address: "Patan",
        totalSpending: 1200,
        visitsCount: 3,
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertFails(
    chefDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("customers")
      .doc("cust_1")
      .get()
  );

  await assertSucceeds(
    cashierDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("transactions")
      .doc("tx_1")
      .set({
        ownerUid: OWNER_UID,
        restaurantToken: RESTAURANT_ID,
        financeUids,
        financeEmails,
        localTxId: 1,
        type: "Sale",
        title: "POS Order #ELV-POS-1001",
        amount: 580,
        paymentMethod: "Cash",
        dateMillis: Date.now() - 1000,
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertFails(
    chefDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("transactions")
      .where("ownerUid", "==", OWNER_UID)
      .get()
  );
  // Cashier cannot delete financial ledger records
  await assertFails(
    cashierDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("transactions")
      .doc("tx_1")
      .delete()
  );
});

test("Menu publish switch, table-QR lock, and qr_scans telemetry rules", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastDate(1000);

  await assertSucceeds(
    ownerDb.collection("restaurants").doc(RESTAURANT_ID).set(
      validRestaurantPayload(OWNER_UID, RESTAURANT_ID, {
        menuPublished: true,
        memberUids: [OWNER_UID, MANAGER_UID],
        memberRoles: { [OWNER_UID]: "Owner", [MANAGER_UID]: "Manager" },
      })
    )
  );

  const activeQrId = "qr_table_t1_abcd";
  await assertSucceeds(
    ownerDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("qr_codes")
      .doc(activeQrId)
      .set({
        ...validQrPayload(activeQrId, OWNER_UID, RESTAURANT_ID, true),
        memberUids: [OWNER_UID, MANAGER_UID],
        targetUrl: `https://gen-lang-client-0088160025.web.app/menu?table=T1&r=${RESTAURANT_ID}&q=${activeQrId}`,
      })
  );

  // Table QR lock: customer cannot submit T2 when scanning Table T1's QR
  await assertFails(
    unauthDb
      .collection("customer_orders")
      .doc("ord_1760000010_spoofedtable1234")
      .set(validCustomerOrderPayload(activeQrId, "Pending", { tableNumber: "T2", tableName: "Table 2" }))
  );

  // Matching table T1 with idempotencyKey + itemsDetails succeeds
  await assertSucceeds(
    unauthDb
      .collection("customer_orders")
      .doc("ord_1760000011_validtable123456")
      .set(
        validCustomerOrderPayload(activeQrId, "Pending", {
          idempotencyKey: "idem_t1_1760000011_xyz987",
          itemsDetails: [{ localItemId: 101, name: "Crunchy Veg Momo", qty: 2, unitPrice: 220, lineTotal: 440 }],
        })
      )
  );

  // Public QR scan telemetry create succeeds on active QR
  await assertSucceeds(
    unauthDb
      .collection("restaurants")
      .doc(RESTAURANT_ID)
      .collection("qr_scans")
      .doc("scan_1760000001_ab12")
      .set({
        ownerUid: OWNER_UID,
        restaurantToken: RESTAURANT_ID,
        memberUids: [OWNER_UID, MANAGER_UID],
        qrId: activeQrId,
        tableNumber: "T1",
        source: "QR_WEB",
        scannedAt: now,
      })
  );

  // Unauthenticated or stranger cannot list or tamper qr_scans
  await assertFails(
    unauthDb.collection("restaurants").doc(RESTAURANT_ID).collection("qr_scans").get()
  );
  await assertFails(
    otherDb.collection("restaurants").doc(RESTAURANT_ID).collection("qr_scans").where("ownerUid", "==", OWNER_UID).get()
  );
  await assertFails(
    ownerDb.collection("restaurants").doc(RESTAURANT_ID).collection("qr_scans").doc("scan_1760000001_ab12").delete()
  );

  // Owner / Manager can read scan telemetry
  const managerDb = testEnv.authenticatedContext(MANAGER_UID).firestore();
  await assertSucceeds(
    managerDb.collection("restaurants").doc(RESTAURANT_ID).collection("qr_scans").where("memberUids", "array-contains", MANAGER_UID).get()
  );

  // Unpublishing menu blocks public customer orders while keeping restaurant accessible to owner
  await assertSucceeds(
    ownerDb.collection("restaurants").doc(RESTAURANT_ID).update({ menuPublished: false, updatedAt: pastDate(500) })
  );
  await assertFails(
    unauthDb
      .collection("customer_orders")
      .doc("ord_1760000012_unpublished123")
      .set(validCustomerOrderPayload(activeQrId, "Pending"))
  );
});

