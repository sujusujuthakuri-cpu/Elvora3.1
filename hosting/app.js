import { initializeApp } from "https://www.gstatic.com/firebasejs/11.0.2/firebase-app.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  getDocs,
  setDoc,
  onSnapshot,
  serverTimestamp,
} from "https://www.gstatic.com/firebasejs/11.0.2/firebase-firestore.js";

// Matches app/google-services.json & app/src/main/res/values/firebase_applet_config.xml
const FIREBASE_CONFIG = {
  apiKey: "AIzaSyC_Ac_Z3B8ExJU3IK5BMMFhCQ3NASFMv3c",
  authDomain: "gen-lang-client-0088160025.firebaseapp.com",
  projectId: "gen-lang-client-0088160025",
};
const NAMED_DATABASE_ID = "ai-studio-android-elvora-56f425dc-7ed9-4e28-a5a8-663a8c0e72df";

const firebaseApp = initializeApp(FIREBASE_CONFIG);
const db = getFirestore(firebaseApp, NAMED_DATABASE_ID);

const BUNDLED_ART = {
  "res:img_dish_momo": "./assets/dish_momo.svg",
  "res:img_dish_biryani": "./assets/dish_biryani.svg",
  "res:img_dish_thali": "./assets/dish_thali.svg",
  "res:img_dish_beverage": "./assets/dish_beverage.svg",
  "res:img_hero_cafe_cover": "./assets/cafe_cover.svg",
};

const STATUS_MESSAGES = {
  Pending: "Waiting for the restaurant counter to confirm your order.",
  Accepted: "Confirmed! Your order has been sent to the kitchen.",
  Preparing: "Your dishes are being freshly prepared right now.",
  Ready: "Your order is ready! Please expect service shortly.",
  Completed: "Order completed. Thank you for dining with us!",
  Rejected: "Unfortunately, this order could not be accepted.",
  Cancelled: "This order was cancelled.",
};

const state = {
  restaurantToken: "",
  qrToken: "DIRECT_MENU",
  tableParam: "",
  restaurant: null,
  qrConfig: null,
  items: [],
  activeFilter: "ALL",
  activeCategory: "ALL",
  searchQuery: "",
  cart: [],
  modalItem: null,
  modalQty: 1,
  modalSize: null,
  modalAddons: new Set(),
  modalExtras: new Set(),
  modalSpice: "Medium",
  modalSugar: "Normal",
  modalIce: "Normal",
  activeOrderId: null,
  orderUnsubscribe: null,
};

const el = (id) => document.getElementById(id);

function formatMoney(amount) {
  const sym = state.restaurant?.currencySymbol || "Rs.";
  const num = Number(amount || 0);
  const rounded = Math.round(num * 100) / 100;
  return `${sym} ${Number.isInteger(rounded) ? rounded : rounded.toFixed(2)}`;
}

function resolveDishImage(item) {
  const raw = (item.webImageUrl || "").trim();
  if (!raw) return inferCategoryArt(item.category);
  if (BUNDLED_ART[raw]) return BUNDLED_ART[raw];
  if (raw.startsWith("https://") || raw.startsWith("data:image/")) return raw;
  return inferCategoryArt(item.category);
}

function inferCategoryArt(category = "") {
  const c = category.toLowerCase();
  if (c.includes("coffee") || c.includes("tea") || c.includes("beverage") || c.includes("drink")) {
    return "./assets/dish_beverage.svg";
  }
  if (c.includes("biryani") || c.includes("rice")) return "./assets/dish_biryani.svg";
  if (c.includes("thali") || c.includes("meal") || c.includes("combo")) return "./assets/dish_thali.svg";
  return "./assets/dish_momo.svg";
}

function parseOptionConfig(raw) {
  if (!raw || typeof raw !== "string") return [];
  return raw
    .split(",")
    .map((entry) => entry.trim())
    .filter(Boolean)
    .map((entry) => {
      const [label, deltaStr] = entry.split(":");
      const delta = Number(deltaStr || 0);
      return {
        label: (label || "").trim(),
        priceDelta: Number.isFinite(delta) ? delta : 0,
      };
    })
    .filter((o) => o.label.length > 0);
}

function parseParams() {
  const url = new URL(window.location.href);
  const params = url.searchParams;
  const r = (params.get("r") || "").trim();
  const q = (params.get("q") || "DIRECT_MENU").trim() || "DIRECT_MENU";
  const t = (params.get("t") || "").trim();
  const order = (params.get("order") || "").trim();
  return { r, q, t, order };
}

function showError(title, message, allowRetry = false) {
  el("loading-view").classList.add("hidden");
  el("portal-view").classList.add("hidden");
  el("menu-view").classList.add("hidden");
  el("floating-cart-bar").classList.add("hidden");
  el("error-view").classList.remove("hidden");
  el("error-title").textContent = title;
  el("error-message").textContent = message;
  el("retry-load-btn").classList.toggle("hidden", !allowRetry);
}

function showPortal() {
  el("loading-view").classList.add("hidden");
  el("error-view").classList.add("hidden");
  el("menu-view").classList.add("hidden");
  el("floating-cart-bar").classList.add("hidden");
  el("portal-view").classList.remove("hidden");
}

async function init() {
  const { r, q, t, order } = parseParams();
  state.restaurantToken = r;
  state.qrToken = q;
  state.tableParam = t;

  if (!r) {
    showPortal();
    return;
  }

  try {
    const restSnap = await getDoc(doc(db, "restaurants", r));
    if (!restSnap.exists()) {
      showError(
        "Restaurant Menu Not Found",
        "This cafe has not published its digital menu yet, or the QR code is outdated."
      );
      return;
    }
    const restData = restSnap.data();
    if (!restData.active) {
      showError(
        "Digital Menu Currently Paused",
        "This restaurant has temporarily paused QR ordering. Please ask your server for assistance."
      );
      return;
    }
    state.restaurant = restData;

    if (q && q !== "DIRECT_MENU") {
      const qrSnap = await getDoc(doc(db, "restaurants", r, "qr_codes", q));
      if (!qrSnap.exists()) {
        showError(
          "Invalid QR Code",
          "This QR code could not be verified. Please scan the updated QR stand on your table."
        );
        return;
      }
      const qrData = qrSnap.data();
      if (!qrData.active) {
        showError(
          "QR Code Deactivated",
          "This QR code has been deactivated by the restaurant. Please ask staff for the active QR menu."
        );
        return;
      }
      state.qrConfig = qrData;
    }

    const menuSnap = await getDocs(collection(db, "restaurants", r, "menu_items"));
    const items = [];
    menuSnap.forEach((docSnap) => {
      items.push({ id: docSnap.id, ...docSnap.data() });
    });
    items.sort((a, b) => (a.sortOrder ?? 999) - (b.sortOrder ?? 999) || a.name.localeCompare(b.name));
    state.items = items;

    renderRestaurantHeader();
    renderCategoryTabs();
    renderMenu();
    populateTableSelect();

    el("loading-view").classList.add("hidden");
    el("portal-view").classList.add("hidden");
    el("error-view").classList.add("hidden");
    el("menu-view").classList.remove("hidden");

    const savedOrder = order || localStorage.getItem(`elvora_last_order_${r}`);
    if (savedOrder && savedOrder.length >= 20) {
      state.activeOrderId = savedOrder;
      el("track-last-order-btn").classList.remove("hidden");
      if (order) {
        openOrderTracker(savedOrder);
      }
    }
  } catch (err) {
    console.error("Menu load error:", err);
    showError(
      "Could Not Load Menu",
      "Please check your internet connection and tap Try Again.",
      true
    );
  }
}

function renderRestaurantHeader() {
  const r = state.restaurant;
  document.title = `${r.restaurantName} - Digital Menu`;
  el("restaurant-name").textContent = r.restaurantName || "ELVORA Cafe";

  const metaParts = [r.restaurantType, r.address || r.city].filter(Boolean);
  el("restaurant-meta").textContent = metaParts.join(" • ") || "Freshly Crafted Kitchen & Cafe";

  const pill = el("table-status-pill");
  if (state.qrConfig?.qrType === "TABLE" && (state.qrConfig.tableName || state.tableParam)) {
    pill.textContent = state.qrConfig.tableName || `Table ${state.tableParam}`;
  } else if (state.tableParam) {
    pill.textContent = `Table ${state.tableParam}`;
  } else {
    pill.textContent = "Restaurant Menu";
  }

  const callLink = el("call-link");
  if (r.phone) {
    callLink.href = `tel:${r.phone.replace(/\s+/g, "")}`;
    callLink.classList.remove("hidden");
  }

  const mapLink = el("map-link");
  if (r.googleMapsUrl && r.googleMapsUrl.startsWith("https://")) {
    mapLink.href = r.googleMapsUrl;
    mapLink.classList.remove("hidden");
  }
}

function renderCategoryTabs() {
  const categories = ["ALL", ...new Set(state.items.map((i) => i.category).filter(Boolean))];
  const tabsEl = el("category-tabs");
  tabsEl.innerHTML = "";
  categories.forEach((cat) => {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = `cat-tab ${state.activeCategory === cat ? "active" : ""}`;
    btn.textContent = cat === "ALL" ? "All Categories" : cat;
    btn.addEventListener("click", () => {
      state.activeCategory = cat;
      renderCategoryTabs();
      renderMenu();
    });
    tabsEl.appendChild(btn);
  });
}

function filteredItems() {
  const q = state.searchQuery.trim().toLowerCase();
  return state.items.filter((item) => {
    if (state.activeCategory !== "ALL" && item.category !== state.activeCategory) return false;
    if (state.activeFilter === "POPULAR" && !item.featured) return false;
    if (
      state.activeFilter === "OFFERS" &&
      !item.combo &&
      !item.offerBadge &&
      !(item.originalPrice && item.originalPrice > item.price)
    ) {
      return false;
    }
    if (state.activeFilter === "VEG" && !item.veg) return false;
    if (state.activeFilter === "AVAILABLE" && !item.available) return false;
    if (q) {
      const hay = `${item.name} ${item.category} ${item.description || ""} ${item.offerBadge || ""}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  });
}

function renderMenu() {
  const featured = state.items.filter((i) => i.featured && i.available);
  const showFeatured =
    featured.length > 0 &&
    state.activeFilter === "ALL" &&
    state.activeCategory === "ALL" &&
    !state.searchQuery.trim();

  const featuredSec = el("featured-section");
  const featuredScroller = el("featured-scroller");
  featuredSec.classList.toggle("hidden", !showFeatured);
  if (showFeatured) {
    featuredScroller.innerHTML = "";
    featured.forEach((item) => {
      const card = document.createElement("article");
      card.className = "featured-card";
      card.innerHTML = `
        <img src="${resolveDishImage(item)}" alt="${escapeHtml(item.name)}" loading="lazy" />
        <div class="featured-card-body">
          <div>
            <div class="dish-badges">
              <span class="veg-dot ${item.veg ? "" : "nonveg"}"></span>
              ${item.offerBadge ? `<span class="pill-mini pill-offer">${escapeHtml(item.offerBadge)}</span>` : ""}
            </div>
            <h3 class="dish-name">${escapeHtml(item.name)}</h3>
          </div>
          <div class="dish-price-row">
            <span class="price-now">${formatMoney(item.price)}</span>
            ${item.originalPrice && item.originalPrice > item.price ? `<span class="price-old">${formatMoney(item.originalPrice)}</span>` : ""}
          </div>
          <button class="add-btn" type="button">+ Add</button>
        </div>
      `;
      card.querySelector(".add-btn").addEventListener("click", () => openDishModal(item));
      featuredScroller.appendChild(card);
    });
  }

  const visible = filteredItems();
  const container = el("menu-sections-container");
  const emptyState = el("empty-filter-state");
  container.innerHTML = "";

  if (visible.length === 0) {
    emptyState.classList.remove("hidden");
    return;
  }
  emptyState.classList.add("hidden");

  const grouped = new Map();
  visible.forEach((item) => {
    const cat = item.category || "Specials";
    if (!grouped.has(cat)) grouped.set(cat, []);
    grouped.get(cat).push(item);
  });

  grouped.forEach((catItems, category) => {
    const block = document.createElement("div");
    block.className = "category-block";
    block.innerHTML = `
      <h2 class="category-heading">
        <span>${escapeHtml(category)}</span>
        <span class="category-count">${catItems.length} item${catItems.length === 1 ? "" : "s"}</span>
      </h2>
      <div class="dish-grid"></div>
    `;
    const grid = block.querySelector(".dish-grid");
    catItems.forEach((item) => {
      const card = document.createElement("article");
      card.className = `dish-card ${item.available ? "" : "unavailable"}`;
      const hasDiscount = item.originalPrice && item.originalPrice > item.price;
      card.innerHTML = `
        <div class="dish-info">
          <div class="dish-badges">
            <span class="veg-dot ${item.veg ? "" : "nonveg"}"></span>
            ${item.offerBadge ? `<span class="pill-mini pill-offer">${escapeHtml(item.offerBadge)}</span>` : ""}
            ${item.combo ? `<span class="pill-mini pill-offer">Combo</span>` : ""}
            ${item.featured ? `<span class="pill-mini pill-popular">Popular</span>` : ""}
            ${!item.available ? `<span class="pill-mini pill-soldout">Sold Out</span>` : ""}
          </div>
          <h3 class="dish-name">${escapeHtml(item.name)}</h3>
          ${item.description ? `<p class="dish-desc">${escapeHtml(item.description)}</p>` : ""}
          <div class="dish-price-row">
            <span class="price-now">${formatMoney(item.price)}</span>
            ${hasDiscount ? `<span class="price-old">${formatMoney(item.originalPrice)}</span>` : ""}
            <span class="prep-time">${item.expectedPrepMinutes || 12} min</span>
          </div>
        </div>
        <div class="dish-media">
          <img src="${resolveDishImage(item)}" alt="${escapeHtml(item.name)}" loading="lazy" />
          <button class="add-btn" type="button" ${item.available ? "" : "disabled"}>
            ${item.available ? "+ Add" : "Unavailable"}
          </button>
        </div>
      `;
      const btn = card.querySelector(".add-btn");
      if (item.available) {
        btn.addEventListener("click", () => openDishModal(item));
      }
      grid.appendChild(card);
    });
    container.appendChild(block);
  });
}

function openDishModal(item) {
  state.modalItem = item;
  state.modalQty = 1;
  const sizes = parseOptionConfig(item.sizesConfig);
  state.modalSize = sizes[0] || null;
  state.modalAddons = new Set();
  state.modalExtras = new Set();
  state.modalSpice = "Medium";
  state.modalSugar = "Normal";
  state.modalIce = "Normal";

  el("modal-item-img").src = resolveDishImage(item);
  el("modal-item-name").textContent = item.name;
  el("modal-item-desc").textContent = item.description || "Prepared fresh to order.";
  el("modal-veg-indicator").className = `veg-dot ${item.veg ? "" : "nonveg"}`;
  el("modal-item-notes").value = "";
  el("modal-qty-val").textContent = "1";

  const offerEl = el("modal-item-offer");
  if (item.offerBadge) {
    offerEl.textContent = item.offerBadge;
    offerEl.classList.remove("hidden");
  } else {
    offerEl.classList.add("hidden");
  }

  renderModalOptions(item);
  updateModalPrice();
  el("item-modal").classList.remove("hidden");
}

function renderModalOptions(item) {
  const container = el("modal-options-container");
  container.innerHTML = "";

  const sizes = parseOptionConfig(item.sizesConfig);
  if (sizes.length > 0) {
    const group = createOptionGroup("Portion / Size");
    const pills = group.querySelector(".option-pills");
    sizes.forEach((sz) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = `opt-pill ${state.modalSize?.label === sz.label ? "selected" : ""}`;
      btn.textContent = sz.priceDelta > 0 ? `${sz.label} (+${formatMoney(sz.priceDelta)})` : sz.label;
      btn.addEventListener("click", () => {
        state.modalSize = sz;
        renderModalOptions(item);
        updateModalPrice();
      });
      pills.appendChild(btn);
    });
    container.appendChild(group);
  }

  const addons = parseOptionConfig(item.addonsConfig);
  if (addons.length > 0) {
    const group = createOptionGroup("Add-ons (Optional)");
    const pills = group.querySelector(".option-pills");
    addons.forEach((ad) => {
      const key = ad.label;
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = `opt-pill ${state.modalAddons.has(key) ? "selected" : ""}`;
      btn.textContent = ad.priceDelta > 0 ? `${ad.label} (+${formatMoney(ad.priceDelta)})` : ad.label;
      btn.addEventListener("click", () => {
        if (state.modalAddons.has(key)) state.modalAddons.delete(key);
        else state.modalAddons.add(key);
        renderModalOptions(item);
        updateModalPrice();
      });
      pills.appendChild(btn);
    });
    container.appendChild(group);
  }

  const extras = parseOptionConfig(item.extrasConfig);
  if (extras.length > 0) {
    const group = createOptionGroup("Extras");
    const pills = group.querySelector(".option-pills");
    extras.forEach((ex) => {
      const key = ex.label;
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = `opt-pill ${state.modalExtras.has(key) ? "selected" : ""}`;
      btn.textContent = ex.priceDelta > 0 ? `${ex.label} (+${formatMoney(ex.priceDelta)})` : ex.label;
      btn.addEventListener("click", () => {
        if (state.modalExtras.has(key)) state.modalExtras.delete(key);
        else state.modalExtras.add(key);
        renderModalOptions(item);
        updateModalPrice();
      });
      pills.appendChild(btn);
    });
    container.appendChild(group);
  }

  if (item.enableSpiceLevel) {
    appendChoiceGroup(container, "Spice Level", ["Mild", "Medium", "Spicy", "Extra Hot"], state.modalSpice, (v) => {
      state.modalSpice = v;
      renderModalOptions(item);
    });
  }
  if (item.enableSugarLevel) {
    appendChoiceGroup(container, "Sugar Level", ["No Sugar", "Less Sugar", "Normal", "Extra Sweet"], state.modalSugar, (v) => {
      state.modalSugar = v;
      renderModalOptions(item);
    });
  }
  if (item.enableIceLevel) {
    appendChoiceGroup(container, "Ice Level", ["No Ice", "Less Ice", "Normal", "Extra Ice"], state.modalIce, (v) => {
      state.modalIce = v;
      renderModalOptions(item);
    });
  }
}

function appendChoiceGroup(container, title, choices, current, onSelect) {
  const group = createOptionGroup(title);
  const pills = group.querySelector(".option-pills");
  choices.forEach((c) => {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = `opt-pill ${current === c ? "selected" : ""}`;
    btn.textContent = c;
    btn.addEventListener("click", () => onSelect(c));
    pills.appendChild(btn);
  });
  container.appendChild(group);
}

function createOptionGroup(title) {
  const div = document.createElement("div");
  div.className = "option-group";
  div.innerHTML = `<div class="option-group-title">${escapeHtml(title)}</div><div class="option-pills"></div>`;
  return div;
}

function computeModalUnitPrice() {
  const item = state.modalItem;
  if (!item) return 0;
  let total = Number(item.price || 0);
  if (state.modalSize) total += state.modalSize.priceDelta;
  parseOptionConfig(item.addonsConfig).forEach((a) => {
    if (state.modalAddons.has(a.label)) total += a.priceDelta;
  });
  parseOptionConfig(item.extrasConfig).forEach((e) => {
    if (state.modalExtras.has(e.label)) total += e.priceDelta;
  });
  return total;
}

function updateModalPrice() {
  const unit = computeModalUnitPrice();
  const lineEl = el("modal-price-line");
  const item = state.modalItem;
  const hasDiscount = item.originalPrice && item.originalPrice > item.price;
  lineEl.innerHTML = `
    <span class="price-now">${formatMoney(unit)}</span>
    ${hasDiscount ? `<span class="price-old">${formatMoney(item.originalPrice)}</span>` : ""}
  `;
  el("modal-add-btn").textContent = `Add ${formatMoney(unit * state.modalQty)}`;
}

function addModalItemToCart() {
  const item = state.modalItem;
  if (!item) return;
  const mods = [];
  if (state.modalSize) mods.push(state.modalSize.label);
  if (state.modalAddons.size > 0) mods.push([...state.modalAddons].join(", "));
  if (state.modalExtras.size > 0) mods.push([...state.modalExtras].join(", "));
  if (item.enableSpiceLevel) mods.push(`Spice: ${state.modalSpice}`);
  if (item.enableSugarLevel) mods.push(`Sugar: ${state.modalSugar}`);
  if (item.enableIceLevel) mods.push(`Ice: ${state.modalIce}`);
  const note = el("modal-item-notes").value.trim();
  if (note) mods.push(`Note: ${note}`);

  const unitPrice = computeModalUnitPrice();
  const signature = `${item.id}::${mods.join("|")}`;
  const existing = state.cart.find((c) => c.signature === signature);
  if (existing) {
    existing.qty += state.modalQty;
  } else {
    state.cart.push({
      signature,
      itemId: item.id,
      name: item.name,
      unitPrice,
      qty: state.modalQty,
      customization: mods.join(" • "),
    });
  }
  el("item-modal").classList.add("hidden");
  updateCartBar();
}

function updateCartBar() {
  const totalCount = state.cart.reduce((s, c) => s + c.qty, 0);
  const { grandTotal } = computeTotals();
  el("floating-cart-bar").classList.toggle("hidden", totalCount === 0);
  el("cart-count-badge").textContent = String(totalCount);
  el("cart-total-preview").textContent = formatMoney(grandTotal);
  const selectedTable = el("checkout-table-select")?.value;
  el("cart-table-hint").textContent = selectedTable
    ? `${selectedTable} • Tap to review & place order`
    : "Tap to review & place order";
}

function computeTotals() {
  const subtotal = state.cart.reduce((sum, item) => sum + item.unitPrice * item.qty, 0);
  const taxRate = Number(state.restaurant?.taxRatePercent || 0);
  const tax = Math.round(subtotal * (taxRate / 100) * 100) / 100;
  const grandTotal = Math.round((subtotal + tax) * 100) / 100;
  return { subtotal, taxRate, tax, grandTotal };
}

function populateTableSelect() {
  const select = el("checkout-table-select");
  const lockedNote = el("checkout-table-locked-note");
  select.innerHTML = "";

  const isTableQr = state.qrConfig?.qrType === "TABLE" && (state.qrConfig.tableNumber || state.tableParam);
  if (isTableQr) {
    const tblNum = state.qrConfig.tableNumber || state.tableParam;
    const tblName = state.qrConfig.tableName || `Table ${tblNum}`;
    const opt = document.createElement("option");
    opt.value = tblNum;
    opt.textContent = tblName;
    select.appendChild(opt);
    select.disabled = true;
    lockedNote.classList.remove("hidden");
    return;
  }

  select.disabled = false;
  lockedNote.classList.add("hidden");
  const tables = Array.isArray(state.restaurant?.tableOptions) && state.restaurant.tableOptions.length > 0
    ? state.restaurant.tableOptions
    : ["T1", "T2", "T3", "T4", "T5"];

  tables.forEach((t) => {
    const opt = document.createElement("option");
    opt.value = t;
    opt.textContent = t.toLowerCase().startsWith("table") ? t : `Table ${t}`;
    if (state.tableParam && state.tableParam.toLowerCase() === t.toLowerCase()) {
      opt.selected = true;
    }
    select.appendChild(opt);
  });

  const takeawayOpt = document.createElement("option");
  takeawayOpt.value = "TAKEAWAY";
  takeawayOpt.textContent = "Takeaway / Counter Pickup";
  select.appendChild(takeawayOpt);
}

function renderCartSheet() {
  const list = el("cart-items-list");
  list.innerHTML = "";
  if (state.cart.length === 0) {
    list.innerHTML = `<p class="empty-sub">Your cart is empty.</p>`;
  } else {
    state.cart.forEach((entry, idx) => {
      const row = document.createElement("div");
      row.className = "cart-row";
      row.innerHTML = `
        <div>
          <div class="cart-row-title">${escapeHtml(entry.name)}</div>
          ${entry.customization ? `<div class="cart-row-meta">${escapeHtml(entry.customization)}</div>` : ""}
          <div class="cart-row-meta">${formatMoney(entry.unitPrice)} each</div>
        </div>
        <div class="cart-row-right">
          <strong>${formatMoney(entry.unitPrice * entry.qty)}</strong>
          <div class="qty-stepper">
            <button data-act="dec" type="button">-</button>
            <span>${entry.qty}</span>
            <button data-act="inc" type="button">+</button>
          </div>
        </div>
      `;
      row.querySelector('[data-act="dec"]').addEventListener("click", () => {
        entry.qty -= 1;
        if (entry.qty <= 0) state.cart.splice(idx, 1);
        renderCartSheet();
        updateCartBar();
        if (state.cart.length === 0) el("cart-modal").classList.add("hidden");
      });
      row.querySelector('[data-act="inc"]').addEventListener("click", () => {
        entry.qty += 1;
        renderCartSheet();
        updateCartBar();
      });
      list.appendChild(row);
    });
  }

  const { subtotal, taxRate, tax, grandTotal } = computeTotals();
  el("summary-subtotal").textContent = formatMoney(subtotal);
  el("summary-tax-label").textContent = `Tax (${taxRate}%)`;
  el("summary-tax").textContent = formatMoney(tax);
  el("summary-grand").textContent = formatMoney(grandTotal);
  el("submit-order-btn").disabled = state.cart.length === 0 || grandTotal <= 0;
}

function generateHighEntropyOrderId() {
  const bytes = new Uint8Array(10);
  crypto.getRandomValues(bytes);
  const hex = Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join("");
  return `ord_${Date.now()}_${hex}`;
}

function generateOrderRefNumber() {
  const tail = String(Date.now()).slice(-4);
  const rand = Math.floor(10 + Math.random() * 89);
  return `ELV-QR-${tail}${rand}`;
}

async function submitCustomerOrder() {
  if (state.cart.length === 0) return;
  const btn = el("submit-order-btn");
  const errBox = el("checkout-error-msg");
  errBox.classList.add("hidden");
  btn.disabled = true;
  btn.textContent = "Sending Order...";

  try {
    const selectedTable = el("checkout-table-select").value || "TAKEAWAY";
    const isTakeaway = selectedTable === "TAKEAWAY";
    const tableName = isTakeaway
      ? "Takeaway / Pickup"
      : selectedTable.toLowerCase().startsWith("table")
      ? selectedTable
      : `Table ${selectedTable}`;

    const customerName = el("checkout-customer-name").value.trim() || "QR Guest";
    const customerPhone = el("checkout-customer-phone").value.trim();
    const specialInstructions = el("checkout-special-notes").value.trim();
    const paymentMethod = el("checkout-payment-method").value || "Pay at Counter";

    const itemsLines = state.cart.map((c) => {
      const cust = c.customization ? ` (${c.customization})` : "";
      return `${c.qty}x ${c.name}${cust} - ${formatMoney(c.unitPrice * c.qty)}`;
    });
    const itemsSummary = state.cart.map((c) => `${c.qty}x ${c.name}`).join(", ").slice(0, 980);
    const { subtotal, tax, grandTotal } = computeTotals();

    const orderId = generateHighEntropyOrderId();
    const orderNumber = generateOrderRefNumber();
    const payload = {
      orderNumber,
      restaurantToken: state.restaurantToken,
      ownerUid: state.restaurant.ownerUid,
      localRestaurantId: Number(state.restaurant.localRestaurantId || 1),
      qrId: state.qrToken || "DIRECT_MENU",
      tableNumber: isTakeaway ? "TAKEAWAY" : selectedTable,
      tableName,
      orderType: isTakeaway ? "Takeaway" : "Dine-in",
      itemsSummary,
      itemsLines: itemsLines.slice(0, 50),
      subtotal,
      discount: 0,
      tax,
      grandTotal,
      status: "Pending",
      paymentMethod,
      source: "QR_WEB",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    };
    if (Array.isArray(state.restaurant.memberUids) && state.restaurant.memberUids.length > 0) {
      payload.memberUids = state.restaurant.memberUids.slice(0, 50);
    }
    if (customerName) payload.customerName = customerName.slice(0, 80);
    if (customerPhone) payload.customerPhone = customerPhone.slice(0, 30);
    if (specialInstructions) payload.specialInstructions = specialInstructions.slice(0, 300);

    await setDoc(doc(db, "customer_orders", orderId), payload);

    state.activeOrderId = orderId;
    localStorage.setItem(`elvora_last_order_${state.restaurantToken}`, orderId);
    el("track-last-order-btn").classList.remove("hidden");

    state.cart = [];
    updateCartBar();
    el("cart-modal").classList.add("hidden");
    openOrderTracker(orderId);
  } catch (err) {
    console.error("Order submission error:", err);
    errBox.textContent = "Unable to place order right now. Please check if the QR code is active or try again.";
    errBox.classList.remove("hidden");
  } finally {
    btn.disabled = false;
    btn.textContent = "Place Order Now";
  }
}

function openOrderTracker(orderId) {
  if (state.orderUnsubscribe) {
    state.orderUnsubscribe();
    state.orderUnsubscribe = null;
  }
  el("tracker-modal").classList.remove("hidden");
  state.orderUnsubscribe = onSnapshot(doc(db, "customer_orders", orderId), (snap) => {
    if (!snap.exists()) return;
    const data = snap.data();
    el("tracker-order-number").textContent = data.orderNumber || orderId;
    el("tracker-table-label").textContent = `${data.orderType || "Dine-in"} • ${data.tableName || "Counter"}`;

    const status = data.status || "Pending";
    const pill = el("tracker-status-pill");
    pill.textContent = status;
    pill.className = `live-status-pill ${status.toLowerCase()}`;

    el("tracker-status-desc").textContent =
      status === "Rejected" && data.rejectionReason
        ? `Reason: ${data.rejectionReason}`
        : STATUS_MESSAGES[status] || "Live order status active.";

    const etaEl = el("tracker-prep-eta");
    if (data.prepMinutes && status !== "Completed" && status !== "Rejected") {
      etaEl.textContent = `Estimated preparation time: ~${data.prepMinutes} mins`;
      etaEl.classList.remove("hidden");
    } else {
      etaEl.classList.add("hidden");
    }

    const orderSequence = ["Pending", "Accepted", "Preparing", "Ready", "Completed"];
    const currentIndex = orderSequence.indexOf(status);
    el("tracker-timeline").querySelectorAll("li").forEach((li) => {
      const idx = orderSequence.indexOf(li.dataset.step);
      li.classList.remove("done", "current");
      if (currentIndex >= 0) {
        if (idx < currentIndex) li.classList.add("done");
        else if (idx === currentIndex) li.classList.add("current");
      }
    });

    const listEl = el("tracker-items-list");
    listEl.innerHTML = "";
    (data.itemsLines || [data.itemsSummary || "Order items"]).forEach((line) => {
      const li = document.createElement("li");
      li.textContent = line;
      listEl.appendChild(li);
    });
    el("tracker-grand-total").textContent = formatMoney(data.grandTotal || 0);
  });
}

function escapeHtml(str) {
  return String(str || "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

// Wire UI events
el("portal-token-form").addEventListener("submit", (e) => {
  e.preventDefault();
  const raw = (el("portal-token-input").value || "").trim().toLowerCase().replace(/[^a-z0-9_-]+/g, "-");
  if (raw.length < 2) return;
  const nextUrl = new URL(window.location.href);
  nextUrl.searchParams.set("r", raw);
  nextUrl.searchParams.set("q", "DIRECT_MENU");
  window.location.assign(nextUrl.toString());
});
el("retry-load-btn").addEventListener("click", init);
el("search-input").addEventListener("input", (e) => {
  state.searchQuery = e.target.value;
  el("clear-search-btn").classList.toggle("hidden", !state.searchQuery);
  renderMenu();
});
el("clear-search-btn").addEventListener("click", () => {
  state.searchQuery = "";
  el("search-input").value = "";
  el("clear-search-btn").classList.add("hidden");
  renderMenu();
});
el("filter-chips").addEventListener("click", (e) => {
  const btn = e.target.closest(".chip");
  if (!btn) return;
  state.activeFilter = btn.dataset.filter;
  el("filter-chips").querySelectorAll(".chip").forEach((c) => c.classList.toggle("active", c === btn));
  renderMenu();
});
el("reset-filters-btn").addEventListener("click", () => {
  state.activeFilter = "ALL";
  state.activeCategory = "ALL";
  state.searchQuery = "";
  el("search-input").value = "";
  el("clear-search-btn").classList.add("hidden");
  el("filter-chips").querySelectorAll(".chip").forEach((c) => c.classList.toggle("active", c.dataset.filter === "ALL"));
  renderCategoryTabs();
  renderMenu();
});

el("close-item-modal").addEventListener("click", () => el("item-modal").classList.add("hidden"));
el("modal-qty-dec").addEventListener("click", () => {
  if (state.modalQty > 1) {
    state.modalQty -= 1;
    el("modal-qty-val").textContent = String(state.modalQty);
    updateModalPrice();
  }
});
el("modal-qty-inc").addEventListener("click", () => {
  state.modalQty += 1;
  el("modal-qty-val").textContent = String(state.modalQty);
  updateModalPrice();
});
el("modal-add-btn").addEventListener("click", addModalItemToCart);

el("open-cart-btn").addEventListener("click", () => {
  renderCartSheet();
  el("cart-modal").classList.remove("hidden");
});
el("close-cart-modal").addEventListener("click", () => el("cart-modal").classList.add("hidden"));
el("submit-order-btn").addEventListener("click", submitCustomerOrder);

el("track-last-order-btn").addEventListener("click", () => {
  if (state.activeOrderId) openOrderTracker(state.activeOrderId);
});
el("close-tracker-modal").addEventListener("click", () => el("tracker-modal").classList.add("hidden"));
el("order-more-btn").addEventListener("click", () => el("tracker-modal").classList.add("hidden"));

init();
