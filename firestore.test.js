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
const OTHER_UID = "other_cafe_999";
const RESTAURANT_ID = "rest_elvora_demo_1";
const OTHER_RESTAURANT_ID = "rest_other_cafe_2";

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

function validRestaurantPayload(ownerUid = OWNER_UID, token = RESTAURANT_ID) {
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

function validCustomerOrderPayload(qrId = "qr_table_t1_abcd", status = "Pending") {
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
