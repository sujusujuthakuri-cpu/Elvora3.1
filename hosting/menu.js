import { initializeApp } from "https://www.gstatic.com/firebasejs/11.0.2/firebase-app.js";
import {
  getFirestore,
  doc,
  getDoc,
  collection,
  getDocs,
  setDoc,
  addQuerySnapshot,
  query,
  where,
  onSnapshot,
  serverTimestamp
} from "https://www.gstatic.com/firebasejs/11.0.2/firebase-firestore.js";

const FIREBASE_CONFIG = {
  apiKey: "AIzaSyC_Ac_Z3B8ExJU3IK5BMMFhCQ3NASFMv3c",
  authDomain: "gen-lang-client-0088160025.firebaseapp.com",
  projectId: "gen-lang-client-0088160025",
};
const NAMED_DATABASE_ID = "ai-studio-android-elvora-56f425dc-7ed9-4e28-a5a8-663a8c0e72df";

const firebaseApp = initializeApp(FIREBASE_CONFIG);
const db = getFirestore(firebaseApp, NAMED_DATABASE_ID);

const el = (id) => document.getElementById(id);

const menuState = {
  restaurantToken: "",
  qrId: "DIRECT_MENU",
  tableNumber: "",
  tableName: "",
  tableLocked: false,
  currencySymbol: "Rs.",
  taxRatePercent: 13.0,
  menuItems: [],
  categories: [],
  activeCategory: "all",
  searchQuery: "",
  vegOnly: false,
  offersOnly: false,
  cart: new Map(), // key -> { item, qty, size, addons, extras, price, lineTotal }
  activeCustomizingItem: null,
  activeOrderDocId: "",
  isLocalWifiMode: false,
  localWifiBase: "",
};

// Parse Query Parameters: /menu?table=T1&r=elvora-ktm-01&q=qr_token
const urlParams = new URLSearchParams(window.location.search);
const paramTable = urlParams.get("table") || urlParams.get("t") || "";
const paramRest = urlParams.get("r") || "";
const paramQr = urlParams.get("q") || "";

function initApp() {
  window.addEventListener("online", handleOnlineStatus);
  window.addEventListener("offline", handleOnlineStatus);
  handleOnlineStatus();

  if (window.location.protocol === "http:" && window.location.hostname !== "localhost" && window.location.hostname !== "127.0.0.1") {
    menuState.isLocalWifiMode = true;
    menuState.localWifiBase = `${window.location.protocol}//${window.location.host}`;
  }

  loadMenuData();
}

function handleOnlineStatus() {
  const isOffline = !navigator.onLine;
  el("offline-banner")?.classList.toggle("hidden", !isOffline);
  if (isOffline) {
    toast("You are offline. Showing cached menu.", "");
  }
}

function toast(msg, type = "") {
  const container = el("toast-container");
  if (!container) return;
  const node = document.createElement("div");
  node.className = `toast ${type}`;
  node.textContent = msg;
  container.appendChild(node);
  setTimeout(() => node.remove(), 3600);
}

function escapeHtml(s) {
  return String(s ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

function formatMoney(amount) {
  const num = Number(amount || 0);
  const rounded = Math.round(num * 100) / 100;
  return `${menuState.currencySymbol} ${Number.isInteger(rounded) ? rounded.toLocaleString() : rounded.toFixed(2)}`;
}

async function loadMenuData() {
  try {
    if (menuState.isLocalWifiMode) {
      const res = await fetch(`${menuState.localWifiBase}/api/menu?r=${encodeURIComponent(paramRest)}&q=${encodeURIComponent(paramQr)}&table=${encodeURIComponent(paramTable)}`);
      if (!res.ok) throw new Error("Local Wi-Fi server returned error.");
      const data = await res.json();
      processMenuPayload(data);
      return;
    }

    // Firebase Firestore mode
    // 1. Find restaurant by token or first active restaurant
    let restSnap = null;
    let restToken = paramRest;
    if (restToken) {
      const rRef = doc(db, "restaurants", restToken);
      restSnap = await getDoc(rRef);
    }
    if (!restSnap || !restSnap.exists()) {
      // Fallback query for first active restaurant
      const qSnap = await getDocs(query(collection(db, "restaurants"), where("active", "==", true)));
      restSnap = qSnap.docs[0];
      if (restSnap) restToken = restSnap.id;
    }

    if (!restSnap || !restSnap.exists()) {
      showErrorScreen("Restaurant Not Found", "No active restaurant workspace is connected to this ELVORA deployment.");
      return;
    }

    const restData = restSnap.data();
    menuState.restaurantToken = restToken;

    if (restData.menuPublished === false) {
      showErrorScreen("Menu Currently Paused", `${restData.restaurantName || "This restaurant"} has temporarily paused digital QR menu ordering.`);
      return;
    }

    menuState.currencySymbol = restData.currencySymbol || "Rs.";
    menuState.taxRatePercent = Number(restData.taxRatePercent ?? 13);

    // 2. Validate QR if provided
    let matchedQr = null;
    if (paramQr) {
      const qrSnap = await getDoc(doc(db, "restaurants", restToken, "qr_codes", paramQr));
      if (qrSnap.exists()) {
        matchedQr = qrSnap.data();
        if (matchedQr.active === false) {
          showErrorScreen("QR Code Inactive", "This table or menu QR code has been deactivated by the manager.");
          return;
        }
        menuState.qrId = paramQr;
      }
    }

    // 3. Determine table locking
    const lockedTable = (matchedQr && matchedQr.qrType === "TABLE") ? (matchedQr.tableNumber || matchedQr.tableName) : paramTable;
    if (lockedTable) {
      menuState.tableNumber = lockedTable;
      menuState.tableName = matchedQr?.tableName || lockedTable;
      menuState.tableLocked = true;
    }

    // Log anonymized QR scan analytics once per session
    if (menuState.qrId && menuState.qrId !== "DIRECT_MENU") {
      const scanId = `scan_${Date.now()}_${Math.random().toString(16).slice(2, 8)}`;
      setDoc(doc(db, "restaurants", restToken, "qr_scans", scanId), {
        ownerUid: restData.ownerUid || "",
        restaurantToken: restToken,
        memberUids: restData.memberUids || [],
        qrId: menuState.qrId,
        tableNumber: menuState.tableNumber,
        source: "QR_WEB",
        scannedAt: serverTimestamp(),
      }).catch(() => {});
    }

    // 4. Fetch menu items
    const itemsSnap = await getDocs(collection(db, "restaurants", restToken, "menu_items"));
    const items = itemsSnap.docs.map((d) => ({ id: d.id, ...d.data() }));

    processMenuPayload({
      restaurant: restData,
      qrContext: {
        qrId: menuState.qrId,
        tableNumber: menuState.tableNumber,
        tableName: menuState.tableName,
        tableLocked: menuState.tableLocked,
      },
      menuItems: items,
    });
  } catch (err) {
    console.warn("Cloud menu load failed, falling back to local cache:", err);
    showErrorScreen("Connection Error", "Unable to load the menu from cloud. Check your network connection.");
  }
}

function processMenuPayload(data) {
  const rest = data.restaurant || {};
  menuState.currencySymbol = rest.currencySymbol || "Rs.";
  menuState.taxRatePercent = Number(rest.taxRatePercent ?? 13);

  el("rest-name").textContent = rest.restaurantName || "ELVORA Cafe";
  el("rest-tagline").textContent = rest.tagline || rest.restaurantType || "Fine Dining & Artisan Roastery";
  if (rest.logoUrl && rest.logoUrl.startsWith("data:image/")) {
    el("rest-logo").src = rest.logoUrl;
  }
  el("rest-city-pill").textContent = rest.city || "Kathmandu";
  if (rest.googleMapsUrl) {
    const mapsBtn = el("rest-maps-link");
    mapsBtn.href = rest.googleMapsUrl;
    mapsBtn.classList.remove("hidden");
  }

  const qrCtx = data.qrContext || {};
  if (qrCtx.tableLocked || qrCtx.tableNumber) {
    menuState.tableNumber = qrCtx.tableNumber;
    menuState.tableName = qrCtx.tableName || qrCtx.tableNumber;
    menuState.tableLocked = true;
    const chip = el("table-locked-chip");
    chip.textContent = `🔒 Table: ${menuState.tableName}`;
    chip.classList.remove("hidden");
  }

  menuState.menuItems = data.menuItems || [];
  buildCategoryPills();
  renderCatalog();

  el("menu-loading").classList.add("hidden");
  el("menu-shell").classList.remove("hidden");
}

function showErrorScreen(title, desc) {
  el("menu-loading").classList.add("hidden");
  el("error-title").textContent = title;
  el("error-desc").textContent = desc;
  el("menu-error-screen").classList.remove("hidden");
}

function buildCategoryPills() {
  const cats = new Set(["all"]);
  menuState.menuItems.forEach((it) => {
    if (it.category) cats.add(it.category.trim());
  });
  menuState.categories = Array.from(cats);

  const container = el("category-pills");
  container.innerHTML = "";
  menuState.categories.forEach((cat) => {
    const btn = document.createElement("button");
    btn.className = `cat-pill ${cat === menuState.activeCategory ? "active" : ""}`;
    btn.textContent = cat === "all" ? "All Items" : cat;
    btn.type = "button";
    btn.addEventListener("click", () => {
      menuState.activeCategory = cat;
      document.querySelectorAll(".cat-pill").forEach((b) => b.classList.remove("active"));
      btn.classList.add("active");
      renderCatalog();
    });
    container.appendChild(btn);
  });
}

function parsePricePairs(raw) {
  if (!raw || typeof raw !== "string") return {};
  const map = {};
  raw.split(",").forEach((seg) => {
    const clean = seg.trim();
    if (!clean) return;
    const colon = clean.lastIndexOf(":");
    if (colon <= 0) {
      map[clean.toLowerCase()] = 0;
    } else {
      const k = clean.substring(0, colon).trim().toLowerCase();
      const v = Number(clean.substring(colon + 1).trim()) || 0;
      map[k] = Math.max(0, v);
    }
  });
  return map;
}

function renderCatalog() {
  const grid = el("menu-catalog-grid");
  const queryText = menuState.searchQuery.trim().toLowerCase();

  const filtered = menuState.menuItems.filter((item) => {
    if (menuState.activeCategory !== "all" && item.category?.trim() !== menuState.activeCategory) return false;
    if (menuState.vegOnly && !item.veg) return false;
    if (menuState.offersOnly && !item.offerBadge && (!item.originalPrice || item.originalPrice <= item.price)) return false;
    if (queryText) {
      const nameMatch = item.name?.toLowerCase().includes(queryText);
      const descMatch = item.description?.toLowerCase().includes(queryText);
      const catMatch = item.category?.toLowerCase().includes(queryText);
      if (!nameMatch && !descMatch && !catMatch) return false;
    }
    return true;
  });

  if (filtered.length === 0) {
    grid.innerHTML = `<div class="panel-card" style="text-align:center; padding:32px;"><p class="muted-text">No dishes match your filter criteria.</p></div>`;
    return;
  }

function resolveDishImage(item) {
  const src = (item.webImageUrl || item.imageUrl || "").trim();
  if (!src || src.startsWith("res:") || src.startsWith("res/")) {
    const s = src.toLowerCase();
    const cat = (item.category || "").toLowerCase();
    const name = (item.name || "").toLowerCase();
    if (s.includes("biryani") || cat.includes("pizza") || cat.includes("main") || name.includes("biryani") || name.includes("pizza") || name.includes("curry") || name.includes("rice")) {
      return "./assets/dish_biryani.svg";
    }
    if (s.includes("thali") || cat.includes("breakfast") || name.includes("thali") || name.includes("platter") || name.includes("bhat")) {
      return "./assets/dish_thali.svg";
    }
    if (s.includes("beverage") || cat.includes("coffee") || cat.includes("tea") || cat.includes("drink") || cat.includes("beverage") || name.includes("latte") || name.includes("chai") || name.includes("lassi") || name.includes("shake")) {
      return "./assets/dish_beverage.svg";
    }
    return "./assets/dish_momo.svg";
  }
  return src;
}

  grid.innerHTML = filtered
    .map((item) => {
      const hasOffer = item.offerBadge || (item.originalPrice && item.originalPrice > item.price);
      const imgSrc = resolveDishImage(item);
      const isAvailable = item.available !== false;
      const hasOptions = (item.sizesConfig && item.sizesConfig.trim()) ||
                         (item.addonsConfig && item.addonsConfig.trim()) ||
                         (item.extrasConfig && item.extrasConfig.trim()) ||
                         item.enableSpiceLevel || item.enableSugarLevel || item.enableIceLevel;

      return `
      <article class="dish-card ${isAvailable ? "" : "sold-out"}">
        <img src="${escapeHtml(imgSrc)}" alt="${escapeHtml(item.name)}" class="dish-img" loading="lazy" />
        <div class="dish-info">
          <div>
            <div class="dish-head">
              <h3 class="dish-name">${escapeHtml(item.name)}</h3>
              <span class="${item.veg ? "badge-veg" : "badge-nonveg"}">${item.veg ? "Veg" : "Non-Veg"}</span>
            </div>
            <p class="dish-desc">${escapeHtml(item.description || "")}</p>
          </div>
          <div class="dish-footer">
            <div class="price-box">
              <span class="current-price">${formatMoney(item.price)}</span>
              ${hasOffer ? `<span class="orig-price">${formatMoney(item.originalPrice)}</span><span class="offer-tag">${escapeHtml(item.offerBadge || "Offer")}</span>` : ""}
            </div>
            <button class="btn-add" data-id="${item.id}" ${isAvailable ? "" : "disabled"} type="button">
              ${isAvailable ? (hasOptions ? "Customize +" : "+ Add") : "Sold Out"}
            </button>
          </div>
        </div>
      </article>`;
    })
    .join("");

  grid.querySelectorAll(".btn-add").forEach((btn) => {
    if (btn.disabled) return;
    const itemId = btn.dataset.id;
    btn.addEventListener("click", () => handleAddItemClick(itemId));
  });
}

el("menu-search-input").addEventListener("input", (e) => {
  menuState.searchQuery = e.target.value;
  renderCatalog();
});
el("filter-veg-only").addEventListener("change", (e) => {
  menuState.vegOnly = e.target.checked;
  renderCatalog();
});
el("filter-offers-only").addEventListener("change", (e) => {
  menuState.offersOnly = e.target.checked;
  renderCatalog();
});

function handleAddItemClick(itemId) {
  const item = menuState.menuItems.find((i) => i.id === itemId);
  if (!item) return;

  const hasOptions = (item.sizesConfig && item.sizesConfig.trim()) ||
                     (item.addonsConfig && item.addonsConfig.trim()) ||
                     (item.extrasConfig && item.extrasConfig.trim()) ||
                     item.enableSpiceLevel || item.enableSugarLevel || item.enableIceLevel;

  if (hasOptions) {
    openCustomizeModal(item);
  } else {
    addToCart(item, 1, "", [], [], "", "", "");
    toast(`Added ${item.name} to cart`, "success");
  }
}

function openCustomizeModal(item) {
  menuState.activeCustomizingItem = item;
  el("cust-modal-title").textContent = `Customize ${item.name}`;

  const sizes = parsePricePairs(item.sizesConfig);
  const addons = parsePricePairs(item.addonsConfig);
  const extras = parsePricePairs(item.extrasConfig);

  let html = `<p class="muted-text">${escapeHtml(item.description || "")}</p>`;

  if (Object.keys(sizes).length > 0) {
    html += `<div class="field-group"><label>Portion / Size</label><div class="options-grid">`;
    let first = true;
    for (const [sName, sDelta] of Object.entries(sizes)) {
      html += `<label class="radio-pill"><input type="radio" name="cust-size" value="${escapeHtml(sName)}" data-delta="${sDelta}" ${first ? "checked" : ""} /> <span>${escapeHtml(sName)}${sDelta > 0 ? ` (+${formatMoney(sDelta)})` : ""}</span></label>`;
      first = false;
    }
    html += `</div></div>`;
  }

  if (Object.keys(addons).length > 0) {
    html += `<div class="field-group"><label>Add-ons</label>`;
    for (const [aName, aDelta] of Object.entries(addons)) {
      html += `<label class="checkbox-pill"><input type="checkbox" name="cust-addon" value="${escapeHtml(aName)}" data-delta="${aDelta}" /> <span>${escapeHtml(aName)} (+${formatMoney(aDelta)})</span></label>`;
    }
    html += `</div>`;
  }

  if (Object.keys(extras).length > 0) {
    html += `<div class="field-group"><label>Extras &amp; Dips</label>`;
    for (const [eName, eDelta] of Object.entries(extras)) {
      html += `<label class="checkbox-pill"><input type="checkbox" name="cust-extra" value="${escapeHtml(eName)}" data-delta="${eDelta}" /> <span>${escapeHtml(eName)} (+${formatMoney(eDelta)})</span></label>`;
    }
    html += `</div>`;
  }

  if (item.enableSpiceLevel) {
    html += `<div class="field-group"><label for="cust-spice">Spice Level</label><select id="cust-spice"><option value="Regular Spice">Regular Spice</option><option value="Mild">Mild</option><option value="Extra Spicy">Extra Spicy</option><option value="No Chili">No Chili</option></select></div>`;
  }
  if (item.enableSugarLevel) {
    html += `<div class="field-group"><label for="cust-sugar">Sugar Level</label><select id="cust-sugar"><option value="Regular Sugar">Regular Sugar</option><option value="Less Sugar">Less Sugar (50%)</option><option value="Zero Sugar">Zero Sugar</option></select></div>`;
  }
  if (item.enableIceLevel) {
    html += `<div class="field-group"><label for="cust-ice">Ice Level</label><select id="cust-ice"><option value="Regular Ice">Regular Ice</option><option value="Less Ice">Less Ice</option><option value="No Ice">No Ice</option></select></div>`;
  }

  el("cust-modal-body").innerHTML = html;
  el("customize-modal").classList.remove("hidden");
}

el("close-cust-btn").addEventListener("click", () => el("customize-modal").classList.add("hidden"));

el("add-customized-item-btn").addEventListener("click", () => {
  const item = menuState.activeCustomizingItem;
  if (!item) return;

  const modalBody = el("cust-modal-body");
  const sizeInput = modalBody.querySelector("input[name='cust-size']:checked");
  const sizeName = sizeInput ? sizeInput.value : "";
  const sizeDelta = sizeInput ? Number(sizeInput.dataset.delta || 0) : 0;

  const addonInputs = modalBody.querySelectorAll("input[name='cust-addon']:checked");
  const addonNames = [];
  let addonDelta = 0;
  addonInputs.forEach((inp) => {
    addonNames.push(inp.value);
    addonDelta += Number(inp.dataset.delta || 0);
  });

  const extraInputs = modalBody.querySelectorAll("input[name='cust-extra']:checked");
  const extraNames = [];
  let extraDelta = 0;
  extraInputs.forEach((inp) => {
    extraNames.push(inp.value);
    extraDelta += Number(inp.dataset.delta || 0);
  });

  const spice = modalBody.querySelector("#cust-spice")?.value || "";
  const sugar = modalBody.querySelector("#cust-sugar")?.value || "";
  const ice = modalBody.querySelector("#cust-ice")?.value || "";

  const unitPrice = item.price + sizeDelta + addonDelta + extraDelta;
  addToCart(item, 1, sizeName, addonNames, extraNames, spice, sugar, ice, unitPrice);

  el("customize-modal").classList.add("hidden");
  toast(`Added customized ${item.name} to cart`, "success");
});

function addToCart(item, qty, size, addons, extras, spice, sugar, ice, overrideUnitPrice = null) {
  const unitPrice = overrideUnitPrice !== null ? overrideUnitPrice : item.price;
  const optionsKey = `${size}__${addons.sort().join("+")}__${extras.sort().join("+")}__${spice}__${sugar}__${ice}`;
  const cartKey = `${item.id}__${optionsKey}`;

  if (menuState.cart.has(cartKey)) {
    const existing = menuState.cart.get(cartKey);
    existing.qty += qty;
  } else {
    menuState.cart.set(cartKey, {
      cartKey,
      item,
      qty,
      size,
      addons,
      extras,
      spice,
      sugar,
      ice,
      unitPrice,
    });
  }
  updateFloatingCartBar();
}

function updateFloatingCartBar() {
  let totalCount = 0;
  let subtotal = 0;
  menuState.cart.forEach((val) => {
    totalCount += val.qty;
    subtotal += val.unitPrice * val.qty;
  });

  const bar = el("floating-cart-bar");
  if (totalCount > 0) {
    el("fc-count").textContent = `${totalCount} item${totalCount === 1 ? "" : "s"}`;
    el("fc-total").textContent = formatMoney(subtotal);
    bar.classList.remove("hidden");
  } else {
    bar.classList.add("hidden");
  }
}

el("open-cart-drawer-btn").addEventListener("click", () => {
  renderCartDrawer();
  el("cart-drawer").classList.remove("hidden");
});

el("close-cart-btn").addEventListener("click", () => el("cart-drawer").classList.add("hidden"));

function renderCartDrawer() {
  const list = el("cart-items-list");
  if (menuState.cart.size === 0) {
    list.innerHTML = `<p class="muted-text" style="text-align:center;">Your cart is empty.</p>`;
  } else {
    list.innerHTML = Array.from(menuState.cart.values())
      .map((entry) => {
        const subParts = [];
        if (entry.size) subParts.push(entry.size);
        if (entry.addons.length) subParts.push(entry.addons.join(", "));
        if (entry.extras.length) subParts.push(entry.extras.join(", "));
        if (entry.spice) subParts.push(entry.spice);
        if (entry.sugar) subParts.push(entry.sugar);
        if (entry.ice) subParts.push(entry.ice);
        const subStr = subParts.join(" • ");

        return `
        <div class="cart-item-row">
          <div class="ci-details">
            <h4 class="ci-name">${escapeHtml(entry.item.name)}</h4>
            ${subStr ? `<div class="ci-sub">${escapeHtml(subStr)}</div>` : ""}
            <div class="ci-sub"><strong>${formatMoney(entry.unitPrice)} each</strong></div>
          </div>
          <div class="ci-controls">
            <div class="qty-stepper">
              <button class="qty-btn" data-key="${entry.cartKey}" data-action="minus" type="button">-</button>
              <span>${entry.qty}</span>
              <button class="qty-btn" data-key="${entry.cartKey}" data-action="plus" type="button">+</button>
            </div>
          </div>
        </div>`;
      })
      .join("");

    list.querySelectorAll(".qty-btn").forEach((b) => {
      b.addEventListener("click", () => {
        const key = b.dataset.key;
        const action = b.dataset.action;
        const entry = menuState.cart.get(key);
        if (!entry) return;
        if (action === "plus") {
          entry.qty++;
        } else {
          entry.qty--;
          if (entry.qty <= 0) menuState.cart.delete(key);
        }
        updateFloatingCartBar();
        renderCartDrawer();
        if (menuState.cart.size === 0) el("cart-drawer").classList.add("hidden");
      });
    });
  }

  // Pre-fill table number if locked
  const tableInput = el("order-table-input");
  tableInput.value = menuState.tableName || menuState.tableNumber || "";
  if (menuState.tableLocked) {
    tableInput.disabled = true;
    el("table-lock-hint").textContent = "🔒 Locked to Table from QR scan.";
  } else {
    tableInput.disabled = false;
    el("table-lock-hint").textContent = "Enter your table number or name.";
  }

  let subtotal = 0;
  menuState.cart.forEach((v) => { subtotal += v.unitPrice * v.qty; });
  const tax = subtotal * (menuState.taxRatePercent / 100);
  const grand = subtotal + tax;

  el("tax-percent-label").textContent = menuState.taxRatePercent;
  el("bill-subtotal").textContent = formatMoney(subtotal);
  el("bill-tax").textContent = formatMoney(tax);
  el("bill-grandtotal").textContent = formatMoney(grand);
}

el("submit-order-btn").addEventListener("click", async () => {
  if (menuState.cart.size === 0) {
    toast("Your cart is empty.", "error");
    return;
  }

  const tableName = menuState.tableName || menuState.tableNumber || el("order-table-input").value.trim();
  const customerName = el("customer-name-input").value.trim();
  const customerPhone = el("customer-phone-input").value.trim();
  const specialInstructions = el("special-notes-input").value.trim();
  const paymentMethod = el("payment-method-select").value;

  if (!tableName) {
    toast("Please enter your table number.", "error");
    return;
  }
  if (!customerName) {
    toast("Please enter your name.", "error");
    return;
  }

  let subtotal = 0;
  const itemsLines = [];
  const itemsDetails = [];
  const itemsSummaryParts = [];

  menuState.cart.forEach((entry) => {
    const lineTot = entry.unitPrice * entry.qty;
    subtotal += lineTot;
    itemsSummaryParts.push(`${entry.qty}x ${entry.item.name}`);

    const parts = [];
    if (entry.size) parts.push(entry.size);
    if (entry.addons.length) parts.push(entry.addons.join("+"));
    if (entry.extras.length) parts.push(entry.extras.join("+"));
    const optStr = parts.length ? ` (${parts.join(", ")})` : "";
    itemsLines.push(`${entry.qty}x ${entry.item.name}${optStr} - ${formatMoney(lineTot)}`);

    itemsDetails.push({
      localItemId: entry.item.localItemId || 0,
      name: entry.item.name,
      qty: entry.qty,
      unitPrice: entry.unitPrice,
      lineTotal: lineTot,
      size: entry.size,
      addons: entry.addons,
      extras: entry.extras,
      spice: entry.spice,
      sugar: entry.sugar,
      ice: entry.ice,
    });
  });

  const tax = subtotal * (menuState.taxRatePercent / 100);
  const grandTotal = subtotal + tax;
  const orderNumber = `ELV-QR-${(1000..9999).random ? (1000 + Math.floor(Math.random() * 9000)) : 1001}`;
  const idempotencyKey = `idem_${Date.now()}_${Math.random().toString(16).slice(2, 10)}`;

  const btn = el("submit-order-btn");
  btn.disabled = true;
  btn.textContent = "Submitting to Kitchen...";

  try {
    if (menuState.isLocalWifiMode) {
      const res = await fetch(`${menuState.localWifiBase}/api/orders`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          restaurantToken: menuState.restaurantToken,
          qrId: menuState.qrId,
          idempotencyKey,
          tableNumber: menuState.tableNumber || tableName,
          tableName,
          orderType: "Dine-in",
          customerName,
          customerPhone,
          specialInstructions,
          paymentMethod,
          items: itemsDetails,
          subtotal,
          grandTotal,
        }),
      });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || "Order submission failed.");
      menuState.activeOrderDocId = data.orderId;
    } else {
      // Firebase Firestore cloud submit
      const rName = menuState.restaurantToken || paramRest || "elvora-ktm-01";
      const cloudOrder = await submitCustomerOrderViaFirestore(
        rName,
        1L,
        menuState.qrId,
        idempotencyKey,
        orderNumber,
        menuState.tableNumber || tableName,
        tableName,
        "Dine-in",
        customerName,
        customerPhone,
        specialInstructions,
        itemsSummaryParts.join(", "),
        itemsLines,
        itemsDetails,
        subtotal,
        0,
        tax,
        grandTotal,
        paymentMethod
      );
      menuState.activeOrderDocId = cloudOrder.id;
    }

    el("cart-drawer").classList.add("hidden");
    menuState.cart.clear();
    updateFloatingCartBar();

    el("success-order-num.textContent") = orderNumber;
    el("success-table-text").textContent = `Table: ${tableName} • Sent to Kitchen`;
    el("order-success-modal").classList.remove("hidden");
    startOrderLivePoll(menuState.activeOrderDocId);
    toast("Order submitted successfully!", "success");
  } catch (err) {
    toast(err.message || "Failed to submit order.", "error");
  } finally {
    btn.disabled = false;
    btn.textContent = "Submit Order to Kitchen";
  }
}

async function submitCustomerOrderViaFirestore(
  restToken, localRestId, qrId, idempotencyKey, orderNumber, tableNum, tableName, orderType,
  custName, custPhone, notes, summary, itemsLines, itemsDetails, subtotal, discount, tax, grandTotal, paymentMethod
) {
  const firestoreDb = db;
  const restSnap = await getDoc(doc(firestoreDb, "restaurants", restToken));
  if (!restSnap.exists()) throw new Error("Restaurant not found in cloud.");
  const restData = restSnap.data();
  const ownerUid = restData.ownerUid;
  const memberUids = restData.memberUids || [ownerUid];

  const deterministicId = `ord_${Date.now()}_${Math.random().toString(16).slice(2, 14)}`;
  const orderRef = doc(firestoreDb, "customer_orders", deterministicId);

  const payload = {
    orderNumber,
    restaurantToken: restToken,
    ownerUid,
    memberUids,
    localRestaurantId: localRestId,
    qrId: qrId || "DIRECT_MENU",
    idempotencyKey,
    tableNumber: tableNum,
    tableName,
    orderType,
    customerName: custName,
    customerPhone: custPhone,
    specialInstructions: notes,
    itemsSummary: summary,
    itemsLines,
    itemsDetails,
    subtotal,
    discount,
    tax,
    grandTotal,
    status: "Pending",
    paymentMethod,
    source: "QR_WEB",
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  await setDoc(orderRef, payload);
  return { id: deterministicId, ...payload };
}

function startOrderLivePoll(docId) {
  if (!docId) return;
  if (menuState.isLocalWifiMode) {
    const timer = setInterval(async () => {
      try {
        const res = await fetch(`${menuState.localWifiBase}/api/orders?id=${encodeURIComponent(docId)}`);
        if (!res.ok) return;
        const data = await res.json();
        updateTimelineUI(data.status);
        if (data.status === "Completed" || data.status === "Rejected") clearInterval(timer);
      } catch {}
    }, 6000);
    return;
  }

  onSnapshot(doc(db, "customer_orders", docId), (snap) => {
    if (!snap.exists()) return;
    const data = snap.data();
    updateTimelineUI(data.status);
  });
}

function updateTimelineUI(status) {
  const pendingStep = el("ts-pending");
  const prepStep = el("ts-preparing");
  const readyStep = el("ts-ready");

  pendingStep.className = "timeline-step active";
  if (status === "Accepted" || status === "Preparing" || status === "Ready" || status === "Completed") {
    prepStep.className = "timeline-step active";
  }
  if (status === "Ready" || status === "Completed") {
    readyStep.className = "timeline-step active";
  }
  if (status === "Rejected") {
    pendingStep.innerHTML = `<span class="dot" style="background:var(--red);"></span><div><strong>Order Rejected</strong><span>The kitchen was unable to fulfill this order.</span></div>`;
  }
}

el("close-success-modal-btn").addEventListener("click", () => {
  el("order-success-modal").classList.add("hidden");
});

initApp();
