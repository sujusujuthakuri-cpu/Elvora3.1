import { initializeApp } from "https://www.gstatic.com/firebasejs/11.0.2/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signInWithRedirect,
  getRedirectResult,
  signInWithEmailAndPassword,
  createUserWithEmailAndPassword,
  sendEmailVerification,
  signOut,
  onAuthStateChanged,
} from "https://www.gstatic.com/firebasejs/11.0.2/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  query,
  where,
  onSnapshot,
  serverTimestamp,
  arrayUnion,
  arrayRemove,
} from "https://www.gstatic.com/firebasejs/11.0.2/firebase-firestore.js";

// Matches app/google-services.json & app/src/main/res/values/firebase_applet_config.xml
const FIREBASE_CONFIG = {
  apiKey: "AIzaSyC_Ac_Z3B8ExJU3IK5BMMFhCQ3NASFMv3c",
  authDomain: "gen-lang-client-0088160025.firebaseapp.com",
  projectId: "gen-lang-client-0088160025",
};
const NAMED_DATABASE_ID = "ai-studio-android-elvora-56f425dc-7ed9-4e28-a5a8-663a8c0e72df";
const DEFAULT_PUBLIC_BASE_URL = "https://gen-lang-client-0088160025.web.app";
const ROLES_FINANCE = new Set(["Owner", "Manager", "Cashier"]);
const ROLES_MANAGER = new Set(["Owner", "Manager"]);

const firebaseApp = initializeApp(FIREBASE_CONFIG);
const auth = getAuth(firebaseApp);
const db = getFirestore(firebaseApp, NAMED_DATABASE_ID);

const el = (id) => document.getElementById(id);

const appState = {
  user: null,
  requestedToken: new URLSearchParams(window.location.search).get("r")?.trim() || "",
  workspaces: [],
  activeToken: "",
  activeRest: null,
  role: "Waiter",
  activeTab: "dashboard",
  ordersSubtab: "qr",
  unsubscribers: [],
  qrOrders: [],
  posOrders: [],
  tables: [],
  menuItems: [],
  inventory: [],
  customers: [],
  transactions: [],
  staff: [],
  authorizedMembers: [],
  previousQrPendingIds: new Set(),
  clockTimer: null,
  modalSubmitHandler: null,
};

// ---------------- URL & Security Validation (mirrors QrUrlValidator.kt) ----------------

function isForbiddenHost(rawHost = "") {
  const host = rawHost.trim().toLowerCase().replace(/^\[|\]$/g, "");
  if (!host) return true;
  if (host === "localhost" || host === "::1" || host === "0.0.0.0") return true;
  if (host.endsWith(".local") || host.endsWith(".internal") || host.endsWith(".localhost")) return true;
  if (
    host.startsWith("ais-dev-") ||
    host.startsWith("ais-pre-") ||
    host === "aistudio.google.com" ||
    host.endsWith(".aistudio.google.com")
  ) {
    return true;
  }
  if (/^\d{1,3}(\.\d{1,3}){3}$/.test(host)) return true;
  return false;
}

function validatePublicHttpsUrl(rawUrl = "") {
  const trimmed = rawUrl.trim().replace(/\/+$/, "");
  if (!trimmed) return { ok: false, error: "Public HTTPS URL is required." };
  let parsed;
  try {
    parsed = new URL(trimmed);
  } catch {
    return { ok: false, error: "Invalid URL format." };
  }
  if (parsed.protocol !== "https:") {
    return { ok: false, error: "Only https:// URLs are allowed across mobile & desktop devices." };
  }
  if (!parsed.hostname || !parsed.hostname.includes(".") || isForbiddenHost(parsed.hostname)) {
    return {
      ok: false,
      error: `Host '${parsed.hostname}' is blocked. Private IPs, localhost, and dev preview links do not work on phones.`,
    };
  }
  if (parsed.port && parsed.port !== "443") {
    return { ok: false, error: "Custom ports are not allowed; use standard HTTPS port 443." };
  }
  return { ok: true, url: `${parsed.protocol}//${parsed.hostname}` };
}

function getShareablePortalUrl() {
  const configured = appState.activeRest?.publicBaseUrl || "";
  const cfgCheck = validatePublicHttpsUrl(configured);
  let base = DEFAULT_PUBLIC_BASE_URL;
  if (cfgCheck.ok) {
    base = cfgCheck.url;
  } else {
    const winCheck = validatePublicHttpsUrl(window.location.origin);
    if (winCheck.ok) base = winCheck.url;
  }
  const token = appState.activeToken?.trim();
  return token ? `${base}/manage.html?r=${encodeURIComponent(token)}` : `${base}/manage.html`;
}

function getShareableCustomerMenuUrl() {
  const base = getShareablePortalUrl().replace(/\/manage\.html.*$/, "");
  const token = appState.activeToken?.trim();
  return token ? `${base}/?r=${encodeURIComponent(token)}&q=DIRECT_MENU` : `${base}/`;
}

// ---------------- UI Helpers ----------------

function toast(message, type = "") {
  const container = el("toast-container");
  const node = document.createElement("div");
  node.className = `toast ${type}`;
  node.textContent = message;
  container.appendChild(node);
  setTimeout(() => node.remove(), 3600);
}

function escapeHtml(str) {
  return String(str ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

function formatMoney(amount) {
  const sym = appState.activeRest?.currencySymbol || "Rs.";
  const num = Number(amount || 0);
  const rounded = Math.round(num * 100) / 100;
  return `${sym} ${Number.isInteger(rounded) ? rounded.toLocaleString() : rounded.toFixed(2)}`;
}

function sanitizeSlug(raw, prefix = "elvora") {
  const s = String(raw || "")
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9_-]+/g, "-")
    .replace(/^[-_]+|[-_]+$/g, "")
    .slice(0, 48);
  return s.length >= 2 ? s : `${prefix}-${Math.floor(100 + Math.random() * 900)}`;
}

function makeDocId(prefix) {
  const bytes = new Uint8Array(6);
  crypto.getRandomValues(bytes);
  const hex = Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join("");
  return `${prefix}_${Date.now()}_${hex}`;
}

function playKdsChime() {
  if (!el("kds-sound-toggle")?.checked) return;
  try {
    const AudioCtx = window.AudioContext || window.webkitAudioContext;
    if (!AudioCtx) return;
    const ctx = new AudioCtx();
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = "sine";
    osc.frequency.setValueAtTime(660, ctx.currentTime);
    osc.frequency.exponentialRampToValueAtTime(880, ctx.currentTime + 0.14);
    gain.gain.setValueAtTime(0.08, ctx.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.35);
    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start();
    osc.stop(ctx.currentTime + 0.35);
  } catch {
    // Ignore audio context autoplay restrictions
  }
}

function showGateScreen(screenId) {
  ["auth-loading", "auth-screen", "access-gate-screen", "workspace-shell"].forEach((id) => {
    el(id).classList.toggle("hidden", id !== screenId);
  });
}

function detachAllListeners() {
  appState.unsubscribers.forEach((unsub) => {
    try {
      unsub();
    } catch {
      // Ignore cleanup errors
    }
  });
  appState.unsubscribers = [];
}

function startClock() {
  if (appState.clockTimer) clearInterval(appState.clockTimer);
  const update = () => {
    const now = new Date();
    el("topbar-clock").textContent = now.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
  };
  update();
  appState.clockTimer = setInterval(update, 20000);
}

// ---------------- Auth & Workspace Discovery ----------------

if (appState.requestedToken) {
  el("auth-requested-token").textContent = appState.requestedToken;
  el("auth-workspace-hint").classList.remove("hidden");
}

getRedirectResult(auth).catch((err) => {
  if (err?.code) console.warn("Redirect sign-in notice:", err.code);
});

onAuthStateChanged(auth, async (user) => {
  detachAllListeners();
  appState.user = user;
  if (!user) {
    showGateScreen("auth-screen");
    return;
  }
  await discoverWorkspaces(user);
});

async function handleGoogleSignIn() {
  el("auth-error-msg").classList.add("hidden");
  const provider = new GoogleAuthProvider();
  provider.setCustomParameters({ prompt: "select_account" });
  try {
    await signInWithPopup(auth, provider);
  } catch (err) {
    if (err?.code === "auth/popup-blocked" || err?.code === "auth/operation-not-supported-in-this-environment") {
      await signInWithRedirect(auth, provider);
    } else if (err?.code !== "auth/popup-closed-by-user") {
      el("auth-error-msg").textContent = err?.message || "Google Sign-In failed.";
      el("auth-error-msg").classList.remove("hidden");
    }
  }
}

el("google-signin-btn").addEventListener("click", handleGoogleSignIn);

el("email-auth-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  el("auth-error-msg").classList.add("hidden");
  const email = el("auth-email").value.trim();
  const pwd = el("auth-password").value;
  try {
    await signInWithEmailAndPassword(auth, email, pwd);
  } catch (err) {
    el("auth-error-msg").textContent = err?.message || "Email sign-in failed.";
    el("auth-error-msg").classList.remove("hidden");
  }
});

el("email-signup-btn").addEventListener("click", async () => {
  el("auth-error-msg").classList.add("hidden");
  const email = el("auth-email").value.trim();
  const pwd = el("auth-password").value;
  if (!email || pwd.length < 6) {
    el("auth-error-msg").textContent = "Enter a valid email and password (at least 6 characters).";
    el("auth-error-msg").classList.remove("hidden");
    return;
  }
  try {
    const cred = await createUserWithEmailAndPassword(auth, email, pwd);
    await sendEmailVerification(cred.user);
    toast("Account created! Please verify your email if joining an existing cafe.", "success");
  } catch (err) {
    el("auth-error-msg").textContent = err?.message || "Registration failed.";
    el("auth-error-msg").classList.remove("hidden");
  }
});

async function safeSignOut() {
  detachAllListeners();
  await signOut(auth);
}

el("signout-btn-rail").addEventListener("click", safeSignOut);
el("signout-btn-mobile").addEventListener("click", safeSignOut);
el("gate-signout-btn").addEventListener("click", safeSignOut);

async function claimPendingInvites(user) {
  if (!user?.email || !user.emailVerified) return;
  const emailLower = user.email.trim().toLowerCase();
  try {
    const invSnap = await getDocs(query(collection(db, "staff_invites"), where("email", "==", emailLower)));
    for (const invDoc of invSnap.docs) {
      const inv = invDoc.data();
      if (inv.status === "Revoked" || !inv.restaurantToken) continue;
      const restRef = doc(db, "restaurants", inv.restaurantToken);
      const restSnap = await getDoc(restRef);
      if (!restSnap.exists()) continue;
      const rData = restSnap.data();
      const existingRoles = { ...(rData.memberRoles || {}) };
      if (!existingRoles[user.uid] || existingRoles[user.uid] !== inv.role) {
        const nextRoles = { ...existingRoles, [user.uid]: inv.role };
        await updateDoc(restRef, {
          memberUids: arrayUnion(user.uid),
          memberRoles: nextRoles,
          updatedAt: serverTimestamp(),
        }).catch(() => {});
      }
      await updateDoc(doc(db, "restaurants", inv.restaurantToken, "authorized_emails", emailLower), {
        claimedUid: user.uid,
        updatedAt: serverTimestamp(),
      }).catch(() => {});
      if (inv.status !== "Active" || inv.claimedUid !== user.uid) {
        await updateDoc(invDoc.ref, {
          status: "Active",
          claimedUid: user.uid,
          updatedAt: serverTimestamp(),
        }).catch(() => {});
      }
    }
  } catch (err) {
    console.warn("Invite claim check:", err?.message || err);
  }
}

async function discoverWorkspaces(user) {
  showGateScreen("auth-loading");
  await claimPendingInvites(user);

  const foundMap = new Map();
  try {
    const [ownerSnap, memberSnap] = await Promise.all([
      getDocs(query(collection(db, "restaurants"), where("ownerUid", "==", user.uid))),
      getDocs(query(collection(db, "restaurants"), where("memberUids", "array-contains", user.uid))),
    ]);
    ownerSnap.forEach((d) => foundMap.set(d.id, { token: d.id, ...d.data() }));
    memberSnap.forEach((d) => foundMap.set(d.id, { token: d.id, ...d.data() }));
  } catch (err) {
    console.error("Workspace discovery error:", err);
  }

  const list = Array.from(foundMap.values());
  appState.workspaces = list;

  if (list.length === 0) {
    showNoAccessGate(user);
    return;
  }

  const preferred =
    list.find((w) => w.token === appState.requestedToken) ||
    list.find((w) => w.token === localStorage.getItem("elvora_last_workspace")) ||
    list[0];

  populateWorkspaceSelectors(list, preferred.token);
  openWorkspace(preferred.token);
}

function showNoAccessGate(user) {
  showGateScreen("access-gate-screen");
  el("gate-user-email").textContent = user.email || user.uid;
  const pill = el("gate-verify-pill");
  const needVerify = !user.emailVerified;
  pill.textContent = needVerify ? "Email Not Verified" : "Verified Account";
  pill.className = `mini-pill ${needVerify ? "warn" : "ok"}`;

  el("gate-verify-actions").classList.toggle("hidden", !needVerify);
  if (needVerify) {
    el("access-gate-title").textContent = "Verify Your Email to Access Team Invites";
    el("access-gate-desc").textContent =
      "Your owner or manager may have invited this email. Verify your inbox link first so ELVORA can unlock your cafe workspace securely.";
  } else if (appState.requestedToken) {
    el("access-gate-title").textContent = "Authorization Pending for This Cafe";
    el("access-gate-desc").textContent =
      `Account ${user.email} is not yet authorized for workspace '${appState.requestedToken}'. Ask the cafe Owner or Manager to add your email in Staff & Access.`;
  } else {
    el("access-gate-title").textContent = "No Cafe Workspace Linked Yet";
    el("access-gate-desc").textContent =
      "Ask your cafe Owner to authorize your email, or open the ELVORA Android app and tap Sync Now — or create a new cloud cafe workspace below.";
  }
}

el("resend-verify-btn").addEventListener("click", async () => {
  if (!appState.user) return;
  try {
    await sendEmailVerification(appState.user);
    toast("Verification email sent. Check your inbox.", "success");
  } catch (err) {
    toast(err?.message || "Could not send verification email.", "error");
  }
});

el("recheck-verify-btn").addEventListener("click", async () => {
  if (!appState.user) return;
  await appState.user.reload();
  await discoverWorkspaces(auth.currentUser);
});

el("retry-discover-btn").addEventListener("click", () => {
  if (auth.currentUser) discoverWorkspaces(auth.currentUser);
});

el("create-web-cafe-toggle-btn").addEventListener("click", () => {
  el("create-cafe-form").classList.toggle("hidden");
});

el("create-cafe-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const user = auth.currentUser;
  if (!user) return;
  const name = el("new-cafe-name").value.trim();
  const city = el("new-cafe-city").value.trim() || "Kathmandu";
  const [currency, currencySymbol] = el("new-cafe-currency").value.split("|");
  if (!name) return;

  const token = sanitizeSlug(name, "elvora");
  const baseCheck = validatePublicHttpsUrl(window.location.origin);
  const publicBaseUrl = baseCheck.ok ? baseCheck.url : DEFAULT_PUBLIC_BASE_URL;

  try {
    await setDoc(doc(db, "restaurants", token), {
      restaurantToken: token,
      ownerUid: user.uid,
      localRestaurantId: 1,
      restaurantName: name.slice(0, 120),
      restaurantType: "Cafe & Restaurant",
      city: city.slice(0, 80),
      address: city.slice(0, 200),
      phone: "",
      currency: currency || "NPR",
      currencySymbol: currencySymbol || "Rs.",
      taxRatePercent: 13,
      publicBaseUrl,
      tableOptions: ["T1", "T2", "T3", "T4"],
      memberUids: [user.uid],
      memberRoles: { [user.uid]: "Owner" },
      active: true,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    toast("Cloud workspace created!", "success");
    await discoverWorkspaces(user);
  } catch (err) {
    toast(err?.message || "Could not create cafe workspace.", "error");
  }
});

function populateWorkspaceSelectors(list, activeToken) {
  ["workspace-select-desktop", "workspace-select-mobile"].forEach((id) => {
    const sel = el(id);
    sel.innerHTML = "";
    list.forEach((w) => {
      const opt = document.createElement("option");
      opt.value = w.token;
      opt.textContent = w.restaurantName || w.token;
      opt.selected = w.token === activeToken;
      sel.appendChild(opt);
    });
  });
}

el("workspace-select-desktop").addEventListener("change", (e) => openWorkspace(e.target.value));
el("workspace-select-mobile").addEventListener("change", (e) => {
  el("mobile-drawer").classList.add("hidden");
  openWorkspace(e.target.value);
});

// ---------------- Active Workspace Real-Time Listeners ----------------

function resolveUserRole(restData, uid) {
  if (!restData || !uid) return "Waiter";
  if (restData.ownerUid === uid) return "Owner";
  const mapped = restData.memberRoles?.[uid];
  return mapped || "Waiter";
}

function openWorkspace(token) {
  const rest = appState.workspaces.find((w) => w.token === token);
  if (!rest) return;

  detachAllListeners();
  appState.activeToken = token;
  appState.activeRest = rest;
  appState.role = resolveUserRole(rest, appState.user.uid);
  appState.previousQrPendingIds = new Set();
  localStorage.setItem("elvora_last_workspace", token);
  populateWorkspaceSelectors(appState.workspaces, token);

  el("user-email-rail").textContent = appState.user.email || appState.user.uid;
  el("user-email-mobile").textContent = appState.user.email || appState.user.uid;

  showGateScreen("workspace-shell");
  startClock();
  applyRestaurantToUi();
  applyRolePermissionsToNav();
  switchTab(appState.activeTab);
  subscribeWorkspaceStreams(token, rest);
}

function applyRestaurantToUi() {
  const r = appState.activeRest || {};
  el("topbar-cafe-name").textContent = r.restaurantName || "ELVORA Cafe";
  el("role-badge-desktop").textContent = appState.role;
  el("topbar-role-pill").textContent = appState.role;
  el("dash-greeting").textContent = `${r.restaurantName || "Cafe"} — Operations`;

  el("set-name").value = r.restaurantName || "";
  el("set-type").value = r.restaurantType || "";
  el("set-city").value = r.city || "";
  el("set-phone").value = r.phone || "";
  el("set-address").value = r.address || "";
  el("set-tax").value = r.taxRatePercent ?? 13;
  el("set-public-url").value = r.publicBaseUrl || DEFAULT_PUBLIC_BASE_URL;
  el("set-maps-url").value = r.googleMapsUrl || "";
  const curOpt = `${r.currency || "NPR"}|${r.currencySymbol || "Rs."}`;
  const setCur = el("set-currency");
  if ([...setCur.options].some((o) => o.value === curOpt)) setCur.value = curOpt;
}

function applyRolePermissionsToNav() {
  const role = appState.role;
  const isManager = ROLES_MANAGER.has(role);
  const canFinance = ROLES_FINANCE.has(role);

  document.querySelectorAll(".nav-btn").forEach((btn) => {
    const allowed = btn.dataset.role;
    btn.classList.toggle("hidden", Boolean(allowed && !allowed.split(",").includes(role)));
  });

  document.querySelectorAll(".manager-only").forEach((node) => {
    node.classList.toggle("hidden", !isManager);
  });

  if (appState.activeTab === "menu" && !isManager) appState.activeTab = "dashboard";
  if ((appState.activeTab === "staff" || appState.activeTab === "settings") && !isManager) appState.activeTab = "dashboard";
  if ((appState.activeTab === "customers" || appState.activeTab === "finance") && !canFinance) appState.activeTab = "dashboard";

  // Rebuild mobile drawer items
  const drawerNav = el("drawer-nav-list");
  drawerNav.innerHTML = "";
  document.querySelectorAll("#rail-nav .nav-btn:not(.hidden)").forEach((railBtn) => {
    const clone = document.createElement("button");
    clone.type = "button";
    clone.className = `nav-btn ${railBtn.dataset.tab === appState.activeTab ? "active" : ""}`;
    clone.textContent = railBtn.textContent.replace(/\d+$/, "").trim();
    clone.addEventListener("click", () => {
      el("mobile-drawer").classList.add("hidden");
      switchTab(railBtn.dataset.tab);
    });
    drawerNav.appendChild(clone);
  });
}

function buildRoleScopedQuery(colRef, uidField, emailField) {
  const user = appState.user;
  const isOwner = appState.activeRest?.ownerUid === uidOrOwner();
  function uidOrOwner() {
    return user.uid;
  }
  if (isOwner) {
    return query(colRef, where("ownerUid", "==", user.uid));
  }
  const memberUids = appState.activeRest?.memberUids || [];
  if (memberUids.includes(user.uid)) {
    return query(colRef, where(uidField, "array-contains", user.uid));
  }
  if (user.email && user.emailVerified) {
    return query(colRef, where(emailField, "array-contains", user.email.toLowerCase()));
  }
  return query(colRef, where(uidField, "array-contains", user.uid));
}

function subscribeWorkspaceStreams(token, rest) {
  const user = appState.user;
  const isOwner = rest.ownerUid === user.uid;
  const isManager = ROLES_MANAGER.has(appState.role);
  const canFinance = ROLES_FINANCE.has(appState.role);

  // 1. Live restaurant metadata & role updates
  appState.unsubscribers.push(
    onSnapshot(doc(db, "restaurants", token), (snap) => {
      if (!snap.exists()) return;
      appState.activeRest = { token: snap.id, ...snap.data() };
      const newRole = resolveUserRole(appState.activeRest, user.uid);
      if (newRole !== appState.role) {
        appState.role = newRole;
        applyRolePermissionsToNav();
      }
      applyRestaurantToUi();
      renderDashboard();
    })
  );

  // 2. Menu items (readable for all members)
  appState.unsubscribers.push(
    onSnapshot(collection(db, "restaurants", token, "menu_items"), (snap) => {
      appState.menuItems = snap.docs
        .map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => (a.sortOrder ?? 999) - (b.sortOrder ?? 999));
      renderMenuTab();
    })
  );

  // 3. Dining tables
  appState.unsubscribers.push(
    onSnapshot(buildRoleScopedQuery(collection(db, "restaurants", token, "tables"), "memberUids", "memberEmails"), (snap) => {
      appState.tables = snap.docs
        .map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => String(a.tableNumber).localeCompare(String(b.tableNumber), undefined, { numeric: true }));
      renderTablesTab();
      renderDashboard();
    })
  );

  // 4. POS Orders
  appState.unsubscribers.push(
    onSnapshot(buildRoleScopedQuery(collection(db, "restaurants", token, "pos_orders"), "memberUids", "memberEmails"), (snap) => {
      appState.posOrders = snap.docs
        .map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => (b.timestampMillis || 0) - (a.timestampMillis || 0));
      renderOrdersTab();
      renderKdsTab();
      renderDashboard();
    })
  );

  // 5. Live QR Orders (customer_orders)
  const qrQuery = isOwner
    ? query(collection(db, "customer_orders"), where("ownerUid", "==", user.uid))
    : query(collection(db, "customer_orders"), where("memberUids", "array-contains", user.uid));
  appState.unsubscribers.push(
    onSnapshot(
      qrQuery,
      (snap) => {
        const list = snap.docs
          .map((d) => ({ id: d.id, ...d.data() }))
          .filter((o) => o.restaurantToken === token)
          .sort((a, b) => (b.createdAt?.seconds || 0) - (a.createdAt?.seconds || 0));

        const pendingNow = list.filter((o) => o.status === "Pending");
        if (appState.previousQrPendingIds.size > 0) {
          const hasNew = pendingNow.some((o) => !appState.previousQrPendingIds.has(o.id));
          if (hasNew) playKdsChime();
        }
        appState.previousQrPendingIds = new Set(pendingNow.map((o) => o.id));
        appState.qrOrders = list;

        const badge = el("qr-badge-rail");
        badge.textContent = String(pendingNow.length);
        badge.classList.toggle("hidden", pendingNow.length === 0);

        renderOrdersTab();
        renderKdsTab();
        renderDashboard();
      },
      (err) => console.warn("QR orders stream:", err?.message || err)
    )
  );

  // 6. Inventory
  appState.unsubscribers.push(
    onSnapshot(buildRoleScopedQuery(collection(db, "restaurants", token, "inventory"), "memberUids", "memberEmails"), (snap) => {
      appState.inventory = snap.docs
        .map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => a.currentStock - a.minStock - (b.currentStock - b.minStock));
      const lowCount = appState.inventory.filter((i) => i.currentStock <= i.minStock).length;
      const badge = el("lowstock-badge-rail");
      badge.textContent = String(lowCount);
      badge.classList.toggle("hidden", lowCount === 0);
      renderInventoryTab();
      renderDashboard();
    })
  );

  // 7. Customers & Transactions (Owner, Manager, Cashier ONLY)
  if (canFinance) {
    appState.unsubscribers.push(
      onSnapshot(buildRoleScopedQuery(collection(db, "restaurants", token, "customers"), "financeUids", "financeEmails"), (snap) => {
        appState.customers = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        renderCustomersTab();
      })
    );
    appState.unsubscribers.push(
      onSnapshot(buildRoleScopedQuery(collection(db, "restaurants", token, "transactions"), "financeUids", "financeEmails"), (snap) => {
        appState.transactions = snap.docs
          .map((d) => ({ id: d.id, ...d.data() }))
          .sort((a, b) => (b.dateMillis || 0) - (a.dateMillis || 0));
        renderFinanceTab();
        renderDashboard();
      })
    );
  } else {
    appState.customers = [];
    appState.transactions = [];
  }

  // 8. Staff PII & Authorized Members (Owner & Manager ONLY)
  if (isManager) {
    appState.unsubscribers.push(
      onSnapshot(buildRoleScopedQuery(collection(db, "restaurants", token, "staff"), "privilegedUids", "privilegedEmails"), (snap) => {
        appState.staff = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        renderStaffTab();
      })
    );
    const authQ = isOwner
      ? query(collection(db, "restaurants", token, "authorized_emails"), where("ownerUid", "==", user.uid))
      : query(collection(db, "restaurants", token, "authorized_emails"), where("managerUids", "array-contains", user.uid));
    appState.unsubscribers.push(
      onSnapshot(authQ, (snap) => {
        appState.authorizedMembers = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        renderStaffTab();
      })
    );
  } else {
    appState.staff = [];
    appState.authorizedMembers = [];
  }
}

// ---------------- Access Vector Helpers for Writes ----------------

function getWorkspaceAccessVectors() {
  const rest = appState.activeRest || {};
  const ownerUid = rest.ownerUid || appState.user.uid;
  const rolesMap = rest.memberRoles || {};
  const memberUidSet = new Set([ownerUid, ...(rest.memberUids || []), appState.user.uid]);

  const financeUids = new Set([ownerUid]);
  const privilegedUids = new Set([ownerUid]);
  Object.entries(rolesMap).forEach(([uid, role]) => {
    if (role === "Manager") {
      privilegedUids.add(uid);
      financeUids.add(uid);
    } else if (role === "Cashier") {
      financeUids.add(uid);
    }
  });

  const memberEmails = new Set();
  const financeEmails = new Set();
  const privilegedEmails = new Set();
  appState.authorizedMembers
    .filter((m) => m.status === "Active" && m.email)
    .forEach((m) => {
      const em = m.email.toLowerCase();
      memberEmails.add(em);
      if (m.role === "Manager") {
        privilegedEmails.add(em);
        financeEmails.add(em);
      } else if (m.role === "Cashier") {
        financeEmails.add(em);
      }
      if (m.claimedUid) {
        memberUidSet.add(m.claimedUid);
        if (m.role === "Manager") privilegedUids.add(m.claimedUid);
        if (m.role === "Manager" || m.role === "Cashier") financeUids.add(m.claimedUid);
      }
    });

  return {
    ownerUid,
    memberUids: [...memberUidSet].slice(0, 50),
    memberEmails: [...memberEmails].slice(0, 50),
    financeUids: [...financeUids].slice(0, 50),
    financeEmails: [...financeEmails].slice(0, 50),
    privilegedUids: [...privilegedUids].slice(0, 50),
    privilegedEmails: [...privilegedEmails].slice(0, 50),
    managerUids: [...privilegedUids].filter((u) => u !== ownerUid).slice(0, 50),
  };
}

// ---------------- Tab Rendering ----------------

function switchTab(tabName) {
  appState.activeTab = tabName;
  document.querySelectorAll(".tab-panel").forEach((p) => {
    p.classList.toggle("hidden", p.id !== `tab-${tabName}`);
  });
  document.querySelectorAll(".nav-btn, .mnav-btn[data-tab]").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.tab === tabName);
  });
}

document.querySelectorAll("#rail-nav .nav-btn, .mnav-btn[data-tab]").forEach((btn) => {
  btn.addEventListener("click", () => switchTab(btn.dataset.tab));
});

document.querySelectorAll("[data-jump]").forEach((btn) => {
  btn.addEventListener("click", () => switchTab(btn.dataset.jump));
});

el("mobile-menu-toggle").addEventListener("click", () => el("mobile-drawer").classList.remove("hidden"));
el("mnav-more-btn").addEventListener("click", () => el("mobile-drawer").classList.remove("hidden"));
el("close-mobile-drawer").addEventListener("click", () => el("mobile-drawer").classList.add("hidden"));

function renderDashboard() {
  const activePos = appState.posOrders.filter((o) => !["Completed", "Cancelled"].includes(o.status));
  const pendingQr = appState.qrOrders.filter((o) => o.status === "Pending");
  const occupiedTables = appState.tables.filter((t) => t.status === "Occupied").length;
  const lowStock = appState.inventory.filter((i) => i.currentStock <= i.minStock);

  const revenueToday = appState.posOrders
    .filter((o) => o.status === "Completed")
    .reduce((s, o) => s + Number(o.totalAmount || 0), 0) +
    appState.qrOrders
      .filter((o) => o.status === "Completed")
      .reduce((s, o) => s + Number(o.grandTotal || 0), 0);

  const kpis = [
    { label: "Live QR Pending", value: String(pendingQr.length), sub: `${appState.qrOrders.length} total QR orders` },
    { label: "Active POS / KDS", value: String(activePos.length), sub: `${appState.posOrders.length} total POS tickets` },
    { label: "Occupied Tables", value: `${occupiedTables} / ${appState.tables.length}`, sub: "Floor occupancy" },
    { label: "Low-Stock Alerts", value: String(lowStock.length), sub: `${appState.inventory.length} tracked items` },
  ];
  if (ROLES_FINANCE.has(appState.role)) {
    kpis.unshift({ label: "Completed Sales", value: formatMoney(revenueToday), sub: "POS + QR completed" });
  }

  el("dash-kpis").innerHTML = kpis
    .map(
      (k) => `
      <div class="kpi-card">
        <div class="kpi-label">${escapeHtml(k.label)}</div>
        <div class="kpi-value">${escapeHtml(k.value)}</div>
        <div class="kpi-sub">${escapeHtml(k.sub)}</div>
      </div>`
    )
    .join("");

  const qrPreview = el("dash-qr-preview");
  const recentQr = appState.qrOrders.slice(0, 4);
  qrPreview.innerHTML = recentQr.length
    ? recentQr
        .map(
          (o) => `
      <div class="ledger-row">
        <div>
          <strong>${escapeHtml(o.orderNumber)} • ${escapeHtml(o.tableName || "Counter")}</strong>
          <div class="entity-meta">${escapeHtml(o.itemsSummary)}</div>
        </div>
        <span class="mini-pill ${o.status === "Pending" ? "warn" : "ok"}">${escapeHtml(o.status)}</span>
      </div>`
        )
        .join("")
    : `<p class="muted-text">No live QR customer orders yet.</p>`;

  const alertPreview = el("dash-alerts-preview");
  alertPreview.innerHTML = lowStock.length
    ? lowStock
        .slice(0, 5)
        .map(
          (i) => `
      <div class="ledger-row">
        <div>
          <strong>${escapeHtml(i.itemName)}</strong>
          <div class="entity-meta">Supplier: ${escapeHtml(i.supplierName || "N/A")}</div>
        </div>
        <span class="mini-pill danger">${i.currentStock} ${escapeHtml(i.unit)} (Min ${i.minStock})</span>
      </div>`
        )
        .join("")
    : `<p class="muted-text">All inventory levels are healthy.</p>`;
}

// ---------------- Orders & QR Live ----------------

el("subtab-qr-btn").addEventListener("click", () => {
  appState.ordersSubtab = "qr";
  el("subtab-qr-btn").classList.add("active");
  el("subtab-pos-btn").classList.remove("active");
  el("qr-orders-list").classList.remove("hidden");
  el("pos-orders-list").classList.add("hidden");
});

el("subtab-pos-btn").addEventListener("click", () => {
  appState.ordersSubtab = "pos";
  el("subtab-pos-btn").classList.add("active");
  el("subtab-qr-btn").classList.remove("active");
  el("pos-orders-list").classList.remove("hidden");
  el("qr-orders-list").classList.add("hidden");
});

function renderOrdersTab() {
  const qrContainer = el("qr-orders-list");
  qrContainer.innerHTML = appState.qrOrders.length
    ? ""
    : `<div class="panel-card"><p class="muted-text">No QR web orders received yet for this cafe.</p></div>`;

  appState.qrOrders.forEach((order) => {
    const isTerminal = ["Completed", "Rejected", "Cancelled"].includes(order.status);
    const card = document.createElement("article");
    card.className = `entity-card ${order.status === "Pending" ? "alert-border" : ""}`;
    card.innerHTML = `
      <div class="entity-top">
        <div>
          <h3 class="entity-title">${escapeHtml(order.orderNumber)}</h3>
          <div class="entity-meta">${escapeHtml(order.tableName)} • ${escapeHtml(order.orderType)} • ${escapeHtml(order.customerName || "Guest")}</div>
        </div>
        <span class="mini-pill ${order.status === "Pending" ? "warn" : order.status === "Rejected" ? "danger" : "ok"}">${escapeHtml(order.status)}</span>
      </div>
      <div class="entity-meta">${escapeHtml(order.itemsSummary)}</div>
      ${order.specialInstructions ? `<div class="entity-meta"><strong>Note:</strong> ${escapeHtml(order.specialInstructions)}</div>` : ""}
      <div class="entity-top">
        <strong>${formatMoney(order.grandTotal)}</strong>
        <span class="entity-meta">${escapeHtml(order.paymentMethod)}</span>
      </div>
      ${!isTerminal ? `<div class="btn-row" data-qr-actions></div>` : ""}
    `;
    if (!isTerminal) {
      const actions = card.querySelector("[data-qr-actions]");
      if (order.status === "Pending") {
        actions.appendChild(actionBtn("Accept (15m)", "btn-primary compact", () => updateQrOrder(order.id, "Accepted", 15)));
        actions.appendChild(actionBtn("Reject", "btn-danger-outline", () => updateQrOrder(order.id, "Rejected", null, "Kitchen busy / item unavailable")));
      } else if (order.status === "Accepted") {
        actions.appendChild(actionBtn("Start Preparing", "btn-primary compact", () => updateQrOrder(order.id, "Preparing")));
      } else if (order.status === "Preparing") {
        actions.appendChild(actionBtn("Mark Ready", "btn-primary compact", () => updateQrOrder(order.id, "Ready")));
      } else if (order.status === "Ready") {
        actions.appendChild(actionBtn("Complete", "btn-primary compact", () => updateQrOrder(order.id, "Completed")));
      }
    }
    qrContainer.appendChild(card);
  });

  const posContainer = el("pos-orders-list");
  posContainer.innerHTML = appState.posOrders.length
    ? ""
    : `<div class="panel-card"><p class="muted-text">No POS orders yet. Tap "+ New POS Order" to create one across all devices.</p></div>`;

  appState.posOrders.forEach((order) => {
    const isTerminal = ["Completed", "Cancelled"].includes(order.status);
    const card = document.createElement("article");
    card.className = "entity-card";
    card.innerHTML = `
      <div class="entity-top">
        <div>
          <h3 class="entity-title">${escapeHtml(order.orderNumber)}</h3>
          <div class="entity-meta">${escapeHtml(order.tableName)} • ${escapeHtml(order.orderType)} • ${escapeHtml(order.sourceDevice || "POS")}</div>
        </div>
        <span class="mini-pill ${order.status === "KOT" ? "warn" : order.status === "Cancelled" ? "danger" : "ok"}">${escapeHtml(order.status)}</span>
      </div>
      <div class="entity-meta">${escapeHtml(order.itemsSummary)}</div>
      <div class="entity-top">
        <strong>${formatMoney(order.totalAmount)}</strong>
        <span class="entity-meta">${escapeHtml(order.paymentMethod)}</span>
      </div>
      ${!isTerminal ? `<div class="btn-row" data-pos-actions></div>` : ""}
    `;
    if (!isTerminal) {
      const actions = card.querySelector("[data-pos-actions]");
      if (order.status === "Active" || order.status === "KOT") {
        actions.appendChild(actionBtn("Mark Ready", "btn-primary compact", () => updatePosOrderStatus(order.id, "Ready")));
      } else if (order.status === "Ready") {
        actions.appendChild(actionBtn("Complete Order", "btn-primary compact", () => updatePosOrderStatus(order.id, "Completed")));
      }
      actions.appendChild(actionBtn("Cancel", "btn-danger-outline", () => updatePosOrderStatus(order.id, "Cancelled")));
    }
    posContainer.appendChild(card);
  });
}

function renderKdsTab() {
  const kdsGrid = el("kds-tickets-grid");
  const activeQr = appState.qrOrders
    .filter((o) => ["Pending", "Accepted", "Preparing", "Ready"].includes(o.status))
    .map((o) => ({ kind: "QR", ...o }));
  const activePos = appState.posOrders
    .filter((o) => ["Active", "KOT", "Ready"].includes(o.status))
    .map((o) => ({ kind: "POS", ...o }));

  const combined = [...activeQr, ...activePos];
  kdsGrid.innerHTML = combined.length
    ? ""
    : `<div class="panel-card"><p class="muted-text">Kitchen queue is clear!</p></div>`;

  combined.forEach((ticket) => {
    const card = document.createElement("article");
    card.className = `entity-card ${ticket.status === "Pending" || ticket.status === "KOT" ? "alert-border" : ""}`;
    card.innerHTML = `
      <div class="entity-top">
        <div>
          <span class="mini-pill">${ticket.kind} TICKET</span>
          <h3 class="entity-title" style="margin-top:6px;">${escapeHtml(ticket.orderNumber)} • ${escapeHtml(ticket.tableName)}</h3>
        </div>
        <span class="mini-pill warn">${escapeHtml(ticket.status)}</span>
      </div>
      <div class="entity-meta">${escapeHtml(ticket.itemsSummary)}</div>
      <div class="btn-row" data-kds-actions></div>
    `;
    const actions = card.querySelector("[data-kds-actions]");
    if (ticket.kind === "QR") {
      if (ticket.status === "Pending") {
        actions.appendChild(actionBtn("Accept & Fire", "btn-primary compact", () => updateQrOrder(ticket.id, "Preparing", 15)));
      } else if (ticket.status === "Accepted") {
        actions.appendChild(actionBtn("Preparing", "btn-primary compact", () => updateQrOrder(ticket.id, "Preparing")));
      } else if (ticket.status === "Preparing") {
        actions.appendChild(actionBtn("Mark Ready", "btn-primary compact", () => updateQrOrder(ticket.id, "Ready")));
      } else if (ticket.status === "Ready") {
        actions.appendChild(actionBtn("Mark Served", "btn-secondary", () => updateQrOrder(ticket.id, "Completed")));
      }
    } else {
      if (ticket.status === "KOT" || ticket.status === "Active") {
        actions.appendChild(actionBtn("Mark Ready", "btn-primary compact", () => updatePosOrderStatus(ticket.id, "Ready")));
      } else if (ticket.status === "Ready") {
        actions.appendChild(actionBtn("Complete", "btn-secondary", () => updatePosOrderStatus(ticket.id, "Completed")));
      }
    }
    kdsGrid.appendChild(card);
  });
}

async function updateQrOrder(orderId, status, prepMinutes = null, rejectionReason = null) {
  const payload = { status, updatedAt: serverTimestamp() };
  if (prepMinutes) payload.prepMinutes = prepMinutes;
  if (rejectionReason) payload.rejectionReason = rejectionReason;
  try {
    await updateDoc(doc(db, "customer_orders", orderId), payload);
    toast(`QR order marked ${status}`, "success");
  } catch (err) {
    toast(err?.message || "Failed to update QR order.", "error");
  }
}

async function updatePosOrderStatus(orderId, status) {
  try {
    await updateDoc(doc(db, "restaurants", appState.activeToken, "pos_orders", orderId), {
      status,
      sourceDevice: "WEB_PORTAL",
      updatedAt: serverTimestamp(),
    });
    toast(`Order updated to ${status}`, "success");
  } catch (err) {
    toast(err?.message || "Failed to update order.", "error");
  }
}

function openNewPosOrderModal() {
  const availableItems = appState.menuItems.filter((m) => m.available);
  const tableOpts = appState.tables.length
    ? appState.tables.map((t) => `<option value="${escapeHtml(t.tableNumber || t.tableName)}">${escapeHtml(t.tableName)} (${escapeHtml(t.status)})</option>`).join("")
    : `<option value="T1">Table 1</option><option value="Takeaway">Takeaway</option>`;

  const itemRows = availableItems
    .map(
      (m) => `
      <label class="ledger-row" style="cursor:pointer;">
        <div>
          <strong>${escapeHtml(m.name)}</strong>
          <div class="entity-meta">${escapeHtml(m.category)} • ${formatMoney(m.price)}</div>
        </div>
        <input type="number" min="0" max="50" value="0" data-menu-id="${escapeHtml(m.id)}" style="width:74px;min-height:38px;text-align:center;" />
      </label>`
    )
    .join("");

  openFormModal(
    "New Multi-Device POS Order",
    `
    <div class="two-col">
      <div class="field-group">
        <label for="f-pos-type">Order Type</label>
        <select id="f-pos-type">
          <option value="Dine-in">Dine-in</option>
          <option value="Takeaway">Takeaway</option>
          <option value="Counter">Counter</option>
          <option value="Delivery">Delivery</option>
        </select>
      </div>
      <div class="field-group">
        <label for="f-pos-table">Table / Station</label>
        <select id="f-pos-table">${tableOpts}<option value="Counter">Counter</option></select>
      </div>
    </div>
    <div class="two-col">
      <div class="field-group">
        <label for="f-pos-cust">Customer Name</label>
        <input id="f-pos-cust" type="text" placeholder="Walk-in Guest" maxlength="80" />
      </div>
      <div class="field-group">
        <label for="f-pos-pay">Payment Method</label>
        <select id="f-pos-pay">
          <option value="Cash">Cash</option>
          <option value="Card">Card</option>
          <option value="Esewa">Esewa / QR</option>
          <option value="Fonepay">Fonepay</option>
          <option value="Pay at Counter">Pay at Counter</option>
        </select>
      </div>
    </div>
    <div class="field-group">
      <label>Select Menu Quantities</label>
      <div class="ledger-list" style="max-height:220px;overflow-y:auto;">${itemRows || `<p class="muted-text">Add menu items first or enter summary below.</p>`}</div>
    </div>
    <div class="field-group">
      <label for="f-pos-custom-summary">Additional / Custom Items Summary (Optional)</label>
      <input id="f-pos-custom-summary" type="text" placeholder="e.g. 1x Custom Espresso" />
    </div>
  `,
    async () => {
      const selectedLines = [];
      let subtotal = 0;
      document.querySelectorAll("[data-menu-id]").forEach((inp) => {
        const qty = parseInt(inp.value || "0", 10);
        if (qty > 0) {
          const item = appState.menuItems.find((m) => m.id === inp.dataset.menuId);
          if (item) {
            selectedLines.push(`${qty}x ${item.name}`);
            subtotal += Number(item.price || 0) * qty;
          }
        }
      });
      const customNote = el("f-pos-custom-summary").value.trim();
      if (customNote) {
        selectedLines.push(customNote);
        if (subtotal === 0) subtotal = 100;
      }
      if (selectedLines.length === 0) {
        toast("Please choose at least one item.", "error");
        return false;
      }

      const taxRate = Number(appState.activeRest?.taxRatePercent || 0);
      const tax = Math.round(subtotal * (taxRate / 100) * 100) / 100;
      const total = Math.round((subtotal + tax) * 100) / 100;
      const vec = getWorkspaceAccessVectors();
      const orderNum = `ELV-${String(Date.now()).slice(-5)}`;
      const orderId = makeDocId("pos");

      await setDoc(doc(db, "restaurants", appState.activeToken, "pos_orders", orderId), {
        ownerUid: vec.ownerUid,
        restaurantToken: appState.activeToken,
        memberUids: vec.memberUids,
        memberEmails: vec.memberEmails,
        localOrderId: 0,
        localRestaurantId: Number(appState.activeRest?.localRestaurantId || 1),
        orderNumber: orderNum,
        orderType: el("f-pos-type").value,
        tableName: el("f-pos-table").value,
        customerName: el("f-pos-cust").value.trim() || "Walk-in",
        itemsSummary: selectedLines.join(", ").slice(0, 1400),
        totalAmount: total,
        discount: 0,
        tax,
        status: "KOT",
        paymentMethod: el("f-pos-pay").value,
        timestampMillis: Date.now(),
        startTimeMillis: Date.now(),
        prepDurationMinutes: 12,
        delayed: false,
        sourceDevice: "WEB_PORTAL",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      toast(`Order ${orderNum} sent to Kitchen & all devices!`, "success");
      return true;
    }
  );
}

el("create-pos-order-btn").addEventListener("click", openNewPosOrderModal);
el("dash-new-order-btn").addEventListener("click", openNewPosOrderModal);

// ---------------- Tables ----------------

function renderTablesTab() {
  const grid = el("tables-grid");
  const isManager = ROLES_MANAGER.has(appState.role);
  const canToggleStatus = ["Owner", "Manager", "Cashier", "Waiter"].includes(appState.role);

  grid.innerHTML = appState.tables.length
    ? ""
    : `<div class="panel-card"><p class="muted-text">No dining tables synced yet.</p></div>`;

  appState.tables.forEach((tbl) => {
    const statusClass = tbl.status === "Occupied" ? "danger" : tbl.status === "Reserved" ? "warn" : "ok";
    const card = document.createElement("article");
    card.className = "entity-card";
    card.innerHTML = `
      <div class="entity-top">
        <div>
          <h3 class="entity-title">${escapeHtml(tbl.tableName)}</h3>
          <div class="entity-meta">${escapeHtml(tbl.area)} • Seats ${tbl.capacity}</div>
        </div>
        <span class="mini-pill ${statusClass}">${escapeHtml(tbl.status)}</span>
      </div>
      <div class="btn-row" data-table-actions></div>
    `;
    const actions = card.querySelector("[data-table-actions]");
    if (canToggleStatus) {
      const next = tbl.status === "Available" ? "Occupied" : tbl.status === "Occupied" ? "Reserved" : "Available";
      actions.appendChild(
        actionBtn(`Set ${next}`, "btn-secondary flex-1", async () => {
          try {
            await updateDoc(doc(db, "restaurants", appState.activeToken, "tables", tbl.id), {
              status: next,
              updatedAt: serverTimestamp(),
            });
          } catch (err) {
            toast(err?.message || "Could not update table status.", "error");
          }
        })
      );
    }
    if (isManager) {
      actions.appendChild(
        actionBtn("Delete", "btn-danger-outline", async () => {
          await deleteDoc(doc(db, "restaurants", appState.activeToken, "tables", tbl.id));
          toast("Table deleted", "success");
        })
      );
    }
    grid.appendChild(card);
  });
}

el("add-table-btn").addEventListener("click", () => {
  openFormModal(
    "Add Dining Table",
    `
    <div class="two-col">
      <div class="field-group"><label for="f-tbl-num">Table Number *</label><input id="f-tbl-num" type="text" placeholder="T6" required /></div>
      <div class="field-group"><label for="f-tbl-name">Display Name *</label><input id="f-tbl-name" type="text" placeholder="Table 6" required /></div>
    </div>
    <div class="two-col">
      <div class="field-group"><label for="f-tbl-cap">Seats</label><input id="f-tbl-cap" type="number" min="1" max="30" value="4" /></div>
      <div class="field-group"><label for="f-tbl-area">Area</label><input id="f-tbl-area" type="text" value="Main Hall" /></div>
    </div>
  `,
    async () => {
      const vec = getWorkspaceAccessVectors();
      const num = el("f-tbl-num").value.trim();
      const name = el("f-tbl-name").value.trim() || `Table ${num}`;
      const id = makeDocId("tbl");
      await setDoc(doc(db, "restaurants", appState.activeToken, "tables", id), {
        ownerUid: vec.ownerUid,
        restaurantToken: appState.activeToken,
        memberUids: vec.memberUids,
        memberEmails: vec.memberEmails,
        localTableId: 0,
        tableNumber: num,
        tableName: name,
        capacity: Math.max(1, parseInt(el("f-tbl-cap").value || "4", 10)),
        area: el("f-tbl-area").value.trim() || "Main Hall",
        status: "Available",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      toast(`${name} added across all devices.`, "success");
      return true;
    }
  );
});

// ---------------- Menu Catalog ----------------

el("menu-search-input").addEventListener("input", renderMenuTab);

function renderMenuTab() {
  const q = (el("menu-search-input").value || "").trim().toLowerCase();
  const grid = el("menu-list-grid");
  const filtered = appState.menuItems.filter(
    (m) => !q || m.name?.toLowerCase().includes(q) || m.category?.toLowerCase().includes(q)
  );
  grid.innerHTML = filtered.length
    ? ""
    : `<div class="panel-card"><p class="muted-text">No menu items found.</p></div>`;

  filtered.forEach((item) => {
    const card = document.createElement("article");
    card.className = "entity-card";
    card.innerHTML = `
      <div class="entity-top">
        <div>
          <h3 class="entity-title">${escapeHtml(item.name)}</h3>
          <div class="entity-meta">${escapeHtml(item.category)} • ${item.veg ? "Veg" : "Non-Veg"} • ${item.expectedPrepMinutes || 12}m</div>
        </div>
        <strong>${formatMoney(item.price)}</strong>
      </div>
      ${item.description ? `<div class="entity-meta">${escapeHtml(item.description)}</div>` : ""}
      <div class="btn-row" data-menu-actions></div>
    `;
    const actions = card.querySelector("[data-menu-actions]");
    actions.appendChild(
      actionBtn(item.available ? "Available" : "Sold Out", item.available ? "btn-secondary" : "btn-danger-outline", async () => {
        await updateDoc(doc(db, "restaurants", appState.activeToken, "menu_items", item.id), {
          available: !item.available,
          updatedAt: serverTimestamp(),
        });
      })
    );
    actions.appendChild(actionBtn("Edit", "btn-secondary", () => openMenuFormModal(item)));
    actions.appendChild(
      actionBtn("Delete", "btn-danger-outline", async () => {
        await deleteDoc(doc(db, "restaurants", appState.activeToken, "menu_items", item.id));
        toast("Menu item removed", "success");
      })
    );
    grid.appendChild(card);
  });
}

function openMenuFormModal(existingItem = null) {
  openFormModal(
    existingItem ? "Edit Menu Dish" : "Add Menu Dish",
    `
    <div class="field-group"><label for="f-m-name">Dish Name *</label><input id="f-m-name" type="text" value="${escapeHtml(existingItem?.name || "")}" required /></div>
    <div class="two-col">
      <div class="field-group"><label for="f-m-cat">Category *</label><input id="f-m-cat" type="text" value="${escapeHtml(existingItem?.category || "Coffee")}" required /></div>
      <div class="field-group"><label for="f-m-price">Price *</label><input id="f-m-price" type="number" step="0.5" min="0" value="${existingItem?.price ?? 180}" required /></div>
    </div>
    <div class="two-col">
      <div class="field-group"><label for="f-m-prep">Prep Minutes</label><input id="f-m-prep" type="number" min="1" max="240" value="${existingItem?.expectedPrepMinutes ?? 12}" /></div>
      <div class="field-group"><label for="f-m-veg">Dietary Type</label>
        <select id="f-m-veg">
          <option value="true" ${existingItem?.veg !== false ? "selected" : ""}>Vegetarian</option>
          <option value="false" ${existingItem?.veg === false ? "selected" : ""}>Non-Vegetarian</option>
        </select>
      </div>
    </div>
    <div class="field-group"><label for="f-m-desc">Description</label><textarea id="f-m-desc" rows="2">${escapeHtml(existingItem?.description || "")}</textarea></div>
  `,
    async () => {
      const vec = getWorkspaceAccessVectors();
      const payload = {
        name: el("f-m-name").value.trim(),
        category: el("f-m-cat").value.trim() || "Specials",
        price: Number(el("f-m-price").value || 0),
        expectedPrepMinutes: Math.max(1, parseInt(el("f-m-prep").value || "12", 10)),
        veg: el("f-m-veg").value === "true",
        description: el("f-m-desc").value.trim(),
        updatedAt: serverTimestamp(),
      };
      if (existingItem) {
        await updateDoc(doc(db, "restaurants", appState.activeToken, "menu_items", existingItem.id), payload);
        toast("Menu item updated (Customer QR Menu synced).", "success");
      } else {
        const id = makeDocId("item");
        await setDoc(doc(db, "restaurants", appState.activeToken, "menu_items", id), {
          ownerUid: vec.ownerUid,
          restaurantToken: appState.activeToken,
          localItemId: 0,
          available: true,
          featured: false,
          combo: false,
          sortOrder: appState.menuItems.length + 1,
          createdAt: serverTimestamp(),
          ...payload,
        });
        toast("New dish published to Menu & QR Menu!", "success");
      }
      return true;
    }
  );
}

el("add-menu-btn").addEventListener("click", () => openMenuFormModal(null));

// ---------------- Inventory ----------------

el("inventory-search-input").addEventListener("input", renderInventoryTab);

function renderInventoryTab() {
  const q = (el("inventory-search-input").value || "").trim().toLowerCase();
  const grid = el("inventory-grid");
  const canAdjust = ["Owner", "Manager", "Chef"].includes(appState.role);
  const isManager = ROLES_MANAGER.has(appState.role);

  const items = appState.inventory.filter(
    (i) => !q || i.itemName?.toLowerCase().includes(q) || i.supplierName?.toLowerCase().includes(q)
  );
  grid.innerHTML = items.length ? "" : `<div class="panel-card"><p class="muted-text">No inventory records yet.</p></div>`;

  items.forEach((item) => {
    const isLow = item.currentStock <= item.minStock;
    const card = document.createElement("article");
    card.className = `entity-card ${isLow ? "alert-border" : ""}`;
    card.innerHTML = `
      <div class="entity-top">
        <div>
          <h3 class="entity-title">${escapeHtml(item.itemName)}</h3>
          <div class="entity-meta">${escapeHtml(item.category)} • Min ${item.minStock} ${escapeHtml(item.unit)}</div>
        </div>
        <span class="mini-pill ${isLow ? "danger" : "ok"}">${item.currentStock} ${escapeHtml(item.unit)}</span>
      </div>
      <div class="entity-meta">Supplier: ${escapeHtml(item.supplierName || "N/A")} • Unit Cost: ${formatMoney(item.unitPrice)}</div>
      <div class="btn-row" data-inv-actions></div>
    `;
    const actions = card.querySelector("[data-inv-actions]");
    if (canAdjust) {
      const stepper = document.createElement("div");
      stepper.className = "stepper-inline";
      stepper.appendChild(
        actionBtn("-", "", async () => {
          const next = Math.max(0, Number(item.currentStock) - 1);
          await updateDoc(doc(db, "restaurants", appState.activeToken, "inventory", item.id), {
            currentStock: next,
            updatedAt: serverTimestamp(),
          });
        })
      );
      stepper.appendChild(
        actionBtn("+", "", async () => {
          const next = Number(item.currentStock) + 1;
          await updateDoc(doc(db, "restaurants", appState.activeToken, "inventory", item.id), {
            currentStock: next,
            updatedAt: serverTimestamp(),
          });
        })
      );
      actions.appendChild(stepper);
    }
    if (isManager) {
      actions.appendChild(
        actionBtn("Delete", "btn-danger-outline", async () => {
          await deleteDoc(doc(db, "restaurants", appState.activeToken, "inventory", item.id));
          toast("Inventory item removed", "success");
        })
      );
    }
    grid.appendChild(card);
  });
}

el("add-inventory-btn").addEventListener("click", () => {
  openFormModal(
    "Add Inventory Item",
    `
    <div class="field-group"><label for="f-inv-name">Item Name *</label><input id="f-inv-name" type="text" required /></div>
    <div class="two-col">
      <div class="field-group"><label for="f-inv-cat">Category</label><input id="f-inv-cat" type="text" value="Ingredients" /></div>
      <div class="field-group"><label for="f-inv-unit">Unit</label><input id="f-inv-unit" type="text" value="Kg" /></div>
    </div>
    <div class="two-col">
      <div class="field-group"><label for="f-inv-stock">Current Stock</label><input id="f-inv-stock" type="number" min="0" value="10" /></div>
      <div class="field-group"><label for="f-inv-min">Min Threshold</label><input id="f-inv-min" type="number" min="0" value="3" /></div>
    </div>
    <div class="two-col">
      <div class="field-group"><label for="f-inv-price">Unit Cost</label><input id="f-inv-price" type="number" min="0" step="0.5" value="250" /></div>
      <div class="field-group"><label for="f-inv-sup">Supplier</label><input id="f-inv-sup" type="text" value="Local Vendor" /></div>
    </div>
  `,
    async () => {
      const vec = getWorkspaceAccessVectors();
      await setDoc(doc(db, "restaurants", appState.activeToken, "inventory", makeDocId("inv")), {
        ownerUid: vec.ownerUid,
        restaurantToken: appState.activeToken,
        memberUids: vec.memberUids,
        memberEmails: vec.memberEmails,
        localInventoryId: 0,
        itemName: el("f-inv-name").value.trim(),
        category: el("f-inv-cat").value.trim() || "General",
        currentStock: Math.max(0, parseInt(el("f-inv-stock").value || "0", 10)),
        minStock: Math.max(0, parseInt(el("f-inv-min").value || "0", 10)),
        unit: el("f-inv-unit").value.trim() || "Units",
        unitPrice: Math.max(0, Number(el("f-inv-price").value || 0)),
        supplierName: el("f-inv-sup").value.trim() || "Supplier",
        expiryDate: "2027-12-31",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      toast("Stock item saved across devices.", "success");
      return true;
    }
  );
});

// ---------------- Customers & Finance ----------------

el("customer-search-input").addEventListener("input", renderCustomersTab);

function renderCustomersTab() {
  const q = (el("customer-search-input").value || "").trim().toLowerCase();
  const grid = el("customers-grid");
  const list = appState.customers.filter(
    (c) => !q || c.name?.toLowerCase().includes(q) || c.phone?.toLowerCase().includes(q)
  );
  grid.innerHTML = list.length ? "" : `<div class="panel-card"><p class="muted-text">No customers synced yet.</p></div>`;
  list.forEach((c) => {
    const card = document.createElement("article");
    card.className = "entity-card";
    card.innerHTML = `
      <div class="entity-top">
        <div>
          <h3 class="entity-title">${escapeHtml(c.name)}</h3>
          <div class="entity-meta">${escapeHtml(c.phone || "No phone")} • ${escapeHtml(c.email || "")}</div>
        </div>
        <span class="mini-pill ok">${c.visitsCount || 1} visits</span>
      </div>
      <div class="entity-top">
        <span class="entity-meta">${escapeHtml(c.address || "")}</span>
        <strong>${formatMoney(c.totalSpending)}</strong>
      </div>
    `;
    grid.appendChild(card);
  });
}

el("add-customer-btn").addEventListener("click", () => {
  openFormModal(
    "Add Customer",
    `
    <div class="field-group"><label for="f-c-name">Full Name *</label><input id="f-c-name" type="text" required /></div>
    <div class="two-col">
      <div class="field-group"><label for="f-c-phone">Phone</label><input id="f-c-phone" type="tel" /></div>
      <div class="field-group"><label for="f-c-email">Email</label><input id="f-c-email" type="email" /></div>
    </div>
    <div class="field-group"><label for="f-c-addr">Address</label><input id="f-c-addr" type="text" /></div>
  `,
    async () => {
      const vec = getWorkspaceAccessVectors();
      await setDoc(doc(db, "restaurants", appState.activeToken, "customers", makeDocId("cust")), {
        ownerUid: vec.ownerUid,
        restaurantToken: appState.activeToken,
        financeUids: vec.financeUids,
        financeEmails: vec.financeEmails,
        localCustomerId: 0,
        name: el("f-c-name").value.trim(),
        phone: el("f-c-phone").value.trim(),
        email: el("f-c-email").value.trim(),
        address: el("f-c-addr").value.trim(),
        totalSpending: 0,
        visitsCount: 1,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      toast("Customer saved.", "success");
      return true;
    }
  );
});

function renderFinanceTab() {
  const income = appState.transactions
    .filter((t) => t.type === "Income" || t.type === "Sale")
    .reduce((s, t) => s + Number(t.amount || 0), 0);
  const expense = appState.transactions
    .filter((t) => t.type === "Expense" || t.type === "Purchase")
    .reduce((s, t) => s + Number(t.amount || 0), 0);

  el("finance-summary-grid").innerHTML = `
    <div class="kpi-card"><div class="kpi-label">Total Income / Sales</div><div class="kpi-value">${formatMoney(income)}</div></div>
    <div class="kpi-card"><div class="kpi-label">Expenses &amp; Purchases</div><div class="kpi-value">${formatMoney(expense)}</div></div>
    <div class="kpi-card"><div class="kpi-label">Net Cashflow</div><div class="kpi-value">${formatMoney(income - expense)}</div></div>
  `;

  const list = el("transactions-list");
  list.innerHTML = appState.transactions.length
    ? appState.transactions
        .map((t) => {
          const isIn = t.type === "Income" || t.type === "Sale";
          return `
        <div class="ledger-row">
          <div>
            <strong>${escapeHtml(t.title)}</strong>
            <div class="entity-meta">${escapeHtml(t.type)} • ${escapeHtml(t.paymentMethod)} • ${new Date(t.dateMillis || Date.now()).toLocaleDateString()}</div>
          </div>
          <strong style="color:${isIn ? "var(--green)" : "var(--danger)"};">${isIn ? "+" : "-"}${formatMoney(t.amount)}</strong>
        </div>`;
        })
        .join("")
    : `<div class="panel-card"><p class="muted-text">No financial transactions synced yet.</p></div>`;
}

el("add-tx-btn").addEventListener("click", () => {
  openFormModal(
    "Record Financial Entry",
    `
    <div class="two-col">
      <div class="field-group"><label for="f-tx-type">Type</label>
        <select id="f-tx-type">
          <option value="Income">Income</option>
          <option value="Sale">Sale</option>
          <option value="Expense">Expense</option>
          <option value="Purchase">Purchase</option>
        </select>
      </div>
      <div class="field-group"><label for="f-tx-method">Payment Method</label>
        <select id="f-tx-method">
          <option value="Cash">Cash</option>
          <option value="Card">Card</option>
          <option value="Esewa">Esewa / QR</option>
          <option value="Bank Transfer">Bank Transfer</option>
        </select>
      </div>
    </div>
    <div class="field-group"><label for="f-tx-title">Description *</label><input id="f-tx-title" type="text" required /></div>
    <div class="field-group"><label for="f-tx-amt">Amount *</label><input id="f-tx-amt" type="number" min="0" step="0.5" required /></div>
  `,
    async () => {
      const vec = getWorkspaceAccessVectors();
      await setDoc(doc(db, "restaurants", appState.activeToken, "transactions", makeDocId("tx")), {
        ownerUid: vec.ownerUid,
        restaurantToken: appState.activeToken,
        financeUids: vec.financeUids,
        financeEmails: vec.financeEmails,
        localTxId: 0,
        type: el("f-tx-type").value,
        title: el("f-tx-title").value.trim(),
        amount: Math.max(0, Number(el("f-tx-amt").value || 0)),
        paymentMethod: el("f-tx-method").value,
        dateMillis: Date.now(),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      toast("Transaction recorded.", "success");
      return true;
    }
  );
});

// ---------------- Staff & Multi-Device Access Control ----------------

function renderStaffTab() {
  const membersList = el("authorized-members-list");
  membersList.innerHTML = appState.authorizedMembers.length
    ? ""
    : `<p class="muted-text">Only the Owner has access right now. Tap "+ Authorize Email" to allow staff phones &amp; laptops.</p>`;

  appState.authorizedMembers.forEach((m) => {
    const row = document.createElement("div");
    row.className = "ledger-row";
    row.innerHTML = `
      <div>
        <strong>${escapeHtml(m.name)} (${escapeHtml(m.role)})</strong>
        <div class="entity-meta">${escapeHtml(m.email)} • ${m.claimedUid ? "Device Linked" : "Awaiting First Sign-In"}</div>
      </div>
      <div class="btn-row">
        <span class="mini-pill ${m.status === "Active" ? "ok" : "danger"}">${escapeHtml(m.status)}</span>
      </div>
    `;
    const btnRow = row.querySelector(".btn-row");
    btnRow.appendChild(
      actionBtn(m.status === "Active" ? "Revoke" : "Re-Enable", "btn-danger-outline", async () => {
        const nextStatus = m.status === "Active" ? "Revoked" : "Active";
        await updateDoc(doc(db, "restaurants", appState.activeToken, "authorized_emails", m.id), {
          status: nextStatus,
          updatedAt: serverTimestamp(),
        });
        const invId = `${appState.activeToken}__${m.email.replace(/[^a-z0-9]/g, "_")}`.slice(0, 120);
        await updateDoc(doc(db, "staff_invites", invId), {
          status: nextStatus === "Revoked" ? "Revoked" : (m.claimedUid ? "Active" : "Pending"),
          updatedAt: serverTimestamp(),
        }).catch(() => {});

        if (nextStatus === "Revoked" && m.claimedUid && m.claimedUid !== appState.activeRest?.ownerUid) {
          const nextRoles = { ...(appState.activeRest?.memberRoles || {}) };
          delete nextRoles[m.claimedUid];
          await updateDoc(doc(db, "restaurants", appState.activeToken), {
            memberUids: arrayRemove(m.claimedUid),
            memberRoles: nextRoles,
            updatedAt: serverTimestamp(),
          }).catch(() => {});
        }
        toast(`Access ${nextStatus.toLowerCase()} for ${m.email}`, "success");
      })
    );
    membersList.appendChild(row);
  });

  const staffGrid = el("staff-roster-grid");
  staffGrid.innerHTML = appState.staff.length
    ? ""
    : `<p class="muted-text">No staff roster entries synced yet.</p>`;

  appState.staff.forEach((s) => {
    const card = document.createElement("article");
    card.className = "entity-card";
    card.innerHTML = `
      <div class="entity-top">
        <div>
          <h3 class="entity-title">${escapeHtml(s.name)}</h3>
          <div class="entity-meta">${escapeHtml(s.role)} • ${escapeHtml(s.phone || s.email || "")}</div>
        </div>
        <span class="mini-pill ${s.attendance === "Present" ? "ok" : "warn"}">${escapeHtml(s.attendance)}</span>
      </div>
      <div class="entity-top">
        <span>Salary: <strong>${formatMoney(s.salary)}</strong></span>
        <span class="entity-meta">${escapeHtml(s.status)}</span>
      </div>
    `;
    staffGrid.appendChild(card);
  });
}

el("invite-member-btn").addEventListener("click", () => {
  openFormModal(
    "Authorize Team Member Device",
    `
    <div class="field-group"><label for="f-inv-email">Google / Work Email *</label><input id="f-inv-email" type="email" placeholder="manager@cafe.com" required /></div>
    <div class="two-col">
      <div class="field-group"><label for="f-inv-person">Full Name *</label><input id="f-inv-person" type="text" placeholder="Sita Sharma" required /></div>
      <div class="field-group"><label for="f-inv-role">Permission Role</label>
        <select id="f-inv-role">
          <option value="Manager">Manager (Full Ops + Staff)</option>
          <option value="Cashier">Cashier (POS, Orders, Finance)</option>
          <option value="Chef">Chef (Kitchen KDS &amp; Stock)</option>
          <option value="Waiter">Waiter (Tables &amp; Orders)</option>
        </select>
      </div>
    </div>
  `,
    async () => {
      const email = el("f-inv-email").value.trim().toLowerCase();
      if (!/^[a-z0-9._+\-]+@[a-z0-9.\-]+\.[a-z]{2,}$/.test(email)) {
        toast("Please enter a valid email address.", "error");
        return false;
      }
      const name = el("f-inv-person").value.trim() || "Staff Member";
      const role = el("f-inv-role").value;
      const vec = getWorkspaceAccessVectors();
      const invId = `${appState.activeToken}__${email.replace(/[^a-z0-9]/g, "_")}`.slice(0, 120);

      await setDoc(doc(db, "restaurants", appState.activeToken, "authorized_emails", email), {
        ownerUid: vec.ownerUid,
        restaurantToken: appState.activeToken,
        email,
        name,
        role,
        status: "Active",
        managerUids: vec.managerUids,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      await setDoc(doc(db, "staff_invites", invId), {
        restaurantToken: appState.activeToken,
        restaurantName: appState.activeRest?.restaurantName || "ELVORA Cafe",
        ownerUid: vec.ownerUid,
        email,
        name,
        role,
        status: "Pending",
        managerUids: vec.managerUids,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      toast(`Authorized ${email} as ${role}. Share the portal link so they can sign in!`, "success");
      return true;
    }
  );
});

el("add-staff-btn").addEventListener("click", () => {
  openFormModal(
    "Add Staff Profile",
    `
    <div class="field-group"><label for="f-stf-name">Name *</label><input id="f-stf-name" type="text" required /></div>
    <div class="two-col">
      <div class="field-group"><label for="f-stf-role">Role</label>
        <select id="f-stf-role">
          <option value="Manager">Manager</option>
          <option value="Cashier">Cashier</option>
          <option value="Chef">Chef</option>
          <option value="Waiter">Waiter</option>
        </select>
      </div>
      <div class="field-group"><label for="f-stf-salary">Monthly Salary</label><input id="f-stf-salary" type="number" min="0" value="25000" /></div>
    </div>
    <div class="two-col">
      <div class="field-group"><label for="f-stf-phone">Phone</label><input id="f-stf-phone" type="tel" /></div>
      <div class="field-group"><label for="f-stf-email">Email</label><input id="f-stf-email" type="email" /></div>
    </div>
  `,
    async () => {
      const vec = getWorkspaceAccessVectors();
      await setDoc(doc(db, "restaurants", appState.activeToken, "staff", makeDocId("stf")), {
        ownerUid: vec.ownerUid,
        restaurantToken: appState.activeToken,
        privilegedUids: vec.privilegedUids,
        privilegedEmails: vec.privilegedEmails,
        localStaffId: 0,
        name: el("f-stf-name").value.trim(),
        role: el("f-stf-role").value,
        phone: el("f-stf-phone").value.trim(),
        email: el("f-stf-email").value.trim(),
        status: "Active",
        salary: Math.max(0, Number(el("f-stf-salary").value || 0)),
        attendance: "Present",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      toast("Staff profile synced.", "success");
      return true;
    }
  );
});

// ---------------- Settings Save ----------------

el("settings-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  const baseCheck = validatePublicHttpsUrl(el("set-public-url").value);
  if (!baseCheck.ok) {
    toast(baseCheck.error, "error");
    return;
  }
  const [currency, currencySymbol] = el("set-currency").value.split("|");
  try {
    await updateDoc(doc(db, "restaurants", appState.activeToken), {
      restaurantName: el("set-name").value.trim().slice(0, 120),
      restaurantType: el("set-type").value.trim().slice(0, 50),
      city: el("set-city").value.trim().slice(0, 80),
      phone: el("set-phone").value.trim().slice(0, 30),
      address: el("set-address").value.trim().slice(0, 200),
      currency: currency || "NPR",
      currencySymbol: currencySymbol || "Rs.",
      taxRatePercent: Math.min(50, Math.max(0, Number(el("set-tax").value || 0))),
      publicBaseUrl: baseCheck.url,
      googleMapsUrl: el("set-maps-url").value.trim().slice(0, 500),
      updatedAt: serverTimestamp(),
    });
    toast("Settings saved & synced across all devices!", "success");
  } catch (err) {
    toast(err?.message || "Failed to update settings.", "error");
  }
});

// ---------------- Share Link & QR Modal ----------------

async function openShareModal() {
  const url = getShareablePortalUrl();
  const cafeName = appState.activeRest?.restaurantName || "ELVORA Cafe";
  const shareText = `Open ${cafeName} on the ELVORA Multi-Device Platform: ${url}`;

  el("share-url-input").value = url;
  el("whatsapp-share-link").href = `https://wa.me/?text=${encodeURIComponent(shareText)}`;
  el("sms-share-link").href = `sms:?body=${encodeURIComponent(shareText)}`;
  el("native-share-btn").classList.toggle("hidden", typeof navigator.share !== "function");
  el("share-modal").classList.remove("hidden");

  const canvas = el("share-qr-canvas");
  try {
    const mod = await import("https://cdn.jsdelivr.net/npm/qrcode@1.5.4/+esm");
    const QRCode = mod.default || mod;
    await QRCode.toCanvas(canvas, url, { width: 188, margin: 1, color: { dark: "#2D1911", light: "#FFFFFF" } });
  } catch {
    const ctx = canvas.getContext("2d");
    if (ctx) {
      ctx.fillStyle = "#ffffff";
      ctx.fillRect(0, 0, canvas.width, canvas.height);
      ctx.fillStyle = "#2d1911";
      ctx.font = "12px sans-serif";
      ctx.textAlign = "center";
      ctx.fillText("Copy HTTPS Link Above", canvas.width / 2, canvas.height / 2);
    }
  }
}

["share-btn-rail", "share-btn-top", "dash-share-btn"].forEach((id) => {
  el(id).addEventListener("click", openShareModal);
});

el("copy-share-url-btn").addEventListener("click", async () => {
  const url = el("share-url-input").value;
  try {
    await navigator.clipboard.writeText(url);
    toast("Public HTTPS link copied!", "success");
  } catch {
    el("share-url-input").select();
    toast("Link selected — copy manually.", "");
  }
});

el("native-share-btn").addEventListener("click", async () => {
  const url = el("share-url-input").value;
  const cafeName = appState.activeRest?.restaurantName || "ELVORA Cafe";
  if (typeof navigator.share === "function") {
    try {
      await navigator.share({ title: `${cafeName} — ELVORA`, text: `Access ${cafeName} on ELVORA`, url });
    } catch {
      // User dismissed share sheet
    }
  }
});

el("messenger-copy-btn").addEventListener("click", async () => {
  const url = el("share-url-input").value;
  const cafeName = appState.activeRest?.restaurantName || "ELVORA Cafe";
  try {
    await navigator.clipboard.writeText(url);
    toast("Link copied! Opening Messenger / Email share...", "success");
  } catch {
    // Continue to mailto fallback
  }
  window.open(`mailto:?subject=${encodeURIComponent(`${cafeName} — ELVORA Access`)}&body=${encodeURIComponent(url)}`, "_blank", "noopener");
});

function openCustomerMenuPreview() {
  window.open(getShareableCustomerMenuUrl(), "_blank", "noopener");
}
el("open-qr-menu-btn").addEventListener("click", openCustomerMenuPreview);
el("drawer-open-customer-menu").addEventListener("click", openCustomerMenuPreview);

// ---------------- Dynamic Modal Helpers ----------------

function openFormModal(title, fieldsHtml, onSubmit) {
  el("form-modal-title").textContent = title;
  el("dynamic-modal-fields").innerHTML = fieldsHtml;
  appState.modalSubmitHandler = onSubmit;
  el("form-modal").classList.remove("hidden");
}

el("dynamic-modal-form").addEventListener("submit", async (e) => {
  e.preventDefault();
  if (!appState.modalSubmitHandler) return;
  const btn = el("dynamic-modal-submit");
  btn.disabled = true;
  try {
    const close = await appState.modalSubmitHandler();
    if (close !== false) el("form-modal").classList.add("hidden");
  } catch (err) {
    toast(err?.message || "Operation failed.", "error");
  } finally {
    btn.disabled = false;
  }
});

document.querySelectorAll("[data-close-modal]").forEach((btn) => {
  btn.addEventListener("click", () => el(btn.dataset.closeModal).classList.add("hidden"));
});

function actionBtn(label, cls, handler) {
  const b = document.createElement("button");
  b.type = "button";
  b.className = cls || "btn-secondary";
  b.textContent = label;
  b.addEventListener("click", handler);
  return b;
}
