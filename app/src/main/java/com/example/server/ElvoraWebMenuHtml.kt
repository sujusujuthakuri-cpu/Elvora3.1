package com.example.server

import org.json.JSONObject

object ElvoraWebMenuHtml {

  fun renderErrorPage(title: String, message: String): String {
    val safeTitle = escapeHtml(title)
    val safeMsg = escapeHtml(message)
    return """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>ELVORA - $safeTitle</title>
  <style>
    body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;background:#F7F7F8;color:#1F2937;margin:0;padding:24px;display:flex;align-items:center;justify-content:center;min-height:100vh;box-sizing:border-box;}
    .card{background:#fff;border-radius:20px;padding:28px 24px;max-width:420px;width:100%;text-align:center;box-shadow:0 10px 30px rgba(0,0,0,0.08);}
    .brand{display:inline-block;background:#C8102E;color:#fff;font-weight:800;letter-spacing:1.4px;font-size:12px;padding:6px 14px;border-radius:999px;margin-bottom:14px;}
    h1{font-size:20px;margin:0 0 10px;}
    p{font-size:14px;color:#6B7280;line-height:1.5;margin:0;}
  </style>
</head>
<body>
  <div class="card">
    <div class="brand">ELVORA DIGITAL MENU</div>
    <h1>$safeTitle</h1>
    <p>$safeMsg</p>
  </div>
</body>
</html>
""".trimIndent()
  }

  fun renderMenuPage(
    restaurantToken: String,
    tableToken: String,
    restaurantName: String,
    tableNumber: String,
    tableLabel: String
  ): String {
    val safeTitle = escapeHtml("$restaurantName • $tableLabel")
    val safeRtJson = JSONObject.quote(restaurantToken)
    val safeTtJson = JSONObject.quote(tableToken)
    val safeRest = escapeHtml(restaurantName)
    val safeTbl = escapeHtml(if (tableNumber == tableLabel) tableLabel else "$tableNumber • $tableLabel")

    return """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <title>$safeTitle</title>
  <style>
    :root{--primary:#C8102E;--primary-dark:#9E0B23;--charcoal:#1F2937;--muted:#6B7280;--bg:#F6F7F9;--card:#FFFFFF;--border:#E5E7EB;--green:#059669;--amber:#D97706;}
    *{box-sizing:border-box;-webkit-tap-highlight-color:transparent;}
    body{margin:0;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;background:var(--bg);color:var(--charcoal);padding-bottom:96px;}
    .topbar{position:sticky;top:0;z-index:20;background:linear-gradient(135deg,#18181B,#2B1318);color:#fff;padding:14px 16px 12px;box-shadow:0 4px 16px rgba(0,0,0,0.14);}
    .topbar-row{display:flex;align-items:center;justify-content:space-between;gap:10px;}
    .brand-tag{font-size:10px;font-weight:800;letter-spacing:1.6px;color:#FCA5A5;text-transform:uppercase;}
    .rest-name{font-size:18px;font-weight:800;margin:2px 0 0;line-height:1.2;}
    .table-pill{background:var(--primary);color:#fff;font-size:12px;font-weight:700;padding:6px 12px;border-radius:999px;white-space:nowrap;}
    .welcome{font-size:12px;color:#D1D5DB;margin:8px 0 0;line-height:1.4;}
    .contact-bar{display:flex;flex-wrap:wrap;gap:8px;margin-top:8px;}
    .contact-pill{display:inline-flex;align-items:center;gap:5px;background:rgba(255,255,255,0.12);color:#fff;text-decoration:none;font-size:11px;font-weight:700;padding:5px 10px;border-radius:999px;}
    .search-wrap{padding:12px 16px 6px;background:#fff;border-bottom:1px solid var(--border);}
    .search-input{width:100%;padding:11px 14px;border:1.5px solid var(--border);border-radius:12px;font-size:14px;outline:none;background:#F9FAFB;}
    .search-input:focus{border-color:var(--primary);background:#fff;}
    .cats{display:flex;gap:8px;overflow-x:auto;padding:10px 16px;background:#fff;border-bottom:1px solid var(--border);scrollbar-width:none;}
    .cats::-webkit-scrollbar{display:none;}
    .cat-btn{border:1px solid var(--border);background:#fff;color:var(--charcoal);padding:7px 14px;border-radius:999px;font-size:12px;font-weight:600;white-space:nowrap;cursor:pointer;}
    .cat-btn.active{background:var(--primary);border-color:var(--primary);color:#fff;}
    .section-title{font-size:15px;font-weight:800;margin:16px 16px 10px;display:flex;justify-content:space-between;align-items:center;}
    .menu-list{display:flex;flex-direction:column;gap:12px;padding:0 16px;}
    .dish-card{background:var(--card);border-radius:16px;padding:12px;display:flex;gap:12px;box-shadow:0 2px 10px rgba(0,0,0,0.04);border:1px solid #F1F2F4;}
    .dish-card.sold-out{opacity:0.6;}
    .dish-img{width:88px;height:88px;border-radius:12px;object-fit:cover;background:#FEE2E2;flex-shrink:0;}
    .dish-body{flex:1;min-width:0;display:flex;flex-direction:column;justify-content:space-between;}
    .dish-head{display:flex;align-items:center;gap:6px;}
    .veg-dot{width:12px;height:12px;border:1.5px solid var(--green);border-radius:3px;display:inline-flex;align-items:center;justify-content:center;flex-shrink:0;}
    .veg-dot::after{content:'';width:6px;height:6px;border-radius:50%;background:var(--green);}
    .veg-dot.nonveg{border-color:var(--primary);}
    .veg-dot.nonveg::after{background:var(--primary);}
    .dish-name{font-size:15px;font-weight:700;margin:0;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;}
    .dish-desc{font-size:12px;color:var(--muted);margin:4px 0 8px;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;line-height:1.35;}
    .dish-foot{display:flex;align-items:center;justify-content:space-between;gap:8px;}
    .dish-price{font-size:15px;font-weight:800;color:var(--primary);}
    .prep-tag{font-size:11px;color:var(--muted);font-weight:500;}
    .btn{border:none;border-radius:10px;padding:8px 14px;font-size:13px;font-weight:700;cursor:pointer;}
    .btn-primary{background:var(--primary);color:#fff;}
    .btn-primary:disabled{background:#D1D5DB;color:#6B7280;cursor:not-allowed;}
    .btn-outline{background:#fff;border:1.5px solid var(--border);color:var(--charcoal);}
    .cart-bar{position:fixed;left:12px;right:12px;bottom:14px;z-index:30;background:var(--primary);color:#fff;border-radius:16px;padding:13px 16px;display:none;align-items:center;justify-content:space-between;box-shadow:0 10px 26px rgba(200,16,46,0.35);cursor:pointer;}
    .cart-bar.show{display:flex;}
    .modal-backdrop{position:fixed;inset:0;background:rgba(0,0,0,0.52);z-index:50;display:none;align-items:flex-end;justify-content:center;}
    .modal-backdrop.open{display:flex;}
    .sheet{background:#fff;width:100%;max-width:560px;max-height:88vh;border-radius:22px 22px 0 0;overflow-y:auto;padding:18px 18px 26px;animation:up .18s ease-out;}
    @keyframes up{from{transform:translateY(32px);opacity:0;}to{transform:translateY(0);opacity:1;}}
    .sheet-head{display:flex;justify-content:space-between;align-items:flex-start;gap:12px;margin-bottom:12px;}
    .close-btn{border:none;background:#F3F4F6;width:34px;height:34px;border-radius:50%;font-size:18px;font-weight:700;cursor:pointer;flex-shrink:0;}
    .opt-group{margin:14px 0;}
    .opt-title{font-size:13px;font-weight:800;margin-bottom:8px;color:var(--charcoal);}
    .chip-row{display:flex;flex-wrap:wrap;gap:8px;}
    .opt-chip{border:1.5px solid var(--border);border-radius:10px;padding:7px 11px;font-size:12px;font-weight:600;cursor:pointer;background:#fff;}
    .opt-chip.selected{border-color:var(--primary);background:#FEF2F2;color:var(--primary);}
    .field{width:100%;padding:10px 12px;border:1.5px solid var(--border);border-radius:10px;font-size:14px;margin-top:6px;}
    .qty-row{display:flex;align-items:center;gap:12px;}
    .qty-btn{width:34px;height:34px;border-radius:10px;border:1.5px solid var(--border);background:#fff;font-size:18px;font-weight:700;cursor:pointer;}
    .summary-box{background:#F9FAFB;border-radius:12px;padding:12px;margin:12px 0;font-size:13px;}
    .summary-line{display:flex;justify-content:space-between;margin:4px 0;}
    .summary-total{font-size:16px;font-weight:800;color:var(--primary);border-top:1px solid var(--border);padding-top:8px;margin-top:6px;}
    .status-banner{margin:14px 16px 0;background:#ECFDF5;border:1px solid #A7F3D0;border-radius:14px;padding:14px;display:none;}
    .status-banner.show{display:block;}
    .step-row{display:flex;gap:6px;flex-wrap:wrap;margin-top:10px;}
    .step-pill{font-size:11px;font-weight:700;padding:5px 10px;border-radius:999px;background:#E5E7EB;color:#4B5563;}
    .step-pill.done{background:var(--green);color:#fff;}
    .step-pill.curr{background:var(--primary);color:#fff;}
    .toast{position:fixed;top:16px;left:50%;transform:translateX(-50%);background:#111827;color:#fff;padding:10px 16px;border-radius:999px;font-size:13px;font-weight:600;z-index:80;display:none;box-shadow:0 8px 20px rgba(0,0,0,0.2);}
    .toast.show{display:block;}
    .connectivity-banner{margin:10px 16px 0;border-radius:12px;padding:10px 14px;font-size:12px;font-weight:700;display:flex;align-items:center;justify-content:space-between;gap:8px;}
    .connectivity-banner.online{background:#ECFDF5;color:#065F46;border:1px solid #A7F3D0;}
    .connectivity-banner.offline{background:#FEF3C7;color:#92400E;border:1px solid #FDE68A;}
    .offline-notice{background:#FEF2F2;border:1px solid #FCA5A5;border-radius:12px;padding:10px 14px;margin:10px 16px 0;font-size:12px;color:#991B1B;font-weight:700;display:none;}
    .offline-notice.show{display:block;}
  </style>
</head>
<body>
  <div class="toast" id="toast"></div>
  <header class="topbar">
    <div class="topbar-row">
      <div>
        <div class="brand-tag">ELVORA DIGITAL MENU</div>
        <div class="rest-name" id="restName">$safeRest</div>
      </div>
      <div class="table-pill" id="tableBadge">$safeTbl</div>
    </div>
    <p class="welcome" id="welcomeMsg">Loading fresh menu from restaurant...</p>
    <div class="contact-bar" id="contactBar" style="display:none;"></div>
  </header>

  <div class="status-banner" id="trackerCard">
    <div style="display:flex;justify-content:space-between;align-items:center;">
      <strong id="trackOrderNo">Order #--</strong>
      <span id="trackStatusText" style="font-weight:800;color:#059669;font-size:13px;">Order Placed</span>
    </div>
    <div style="font-size:12px;color:#374151;margin-top:4px;" id="trackMeta">Live status updates automatically every 3 seconds.</div>
    <div class="step-row" id="trackSteps"></div>
  </div>

  <div id="connectivityBanner" class="connectivity-banner online">
    <span id="connText">🟢 Online – Menu Updated</span>
    <div style="display:flex;gap:6px;align-items:center;">
      <span id="syncTime" style="font-size:10px;opacity:0.8;">Synced just now</span>
      <button class="btn btn-outline" style="padding:3px 8px;font-size:11px;" onclick="loadMenu(true)">Refresh</button>
    </div>
  </div>
  <div id="offlineNotice" class="offline-notice">
    ⚠️ Offline Mode: You are offline. Cart saved locally. Orders will be submitted automatically when internet reconnects.
  </div>

  <div class="search-wrap">
    <input class="search-input" id="searchInput" type="search" placeholder="Search burgers, momo, coffee, drinks..." oninput="renderMenu()" />
  </div>
  <div class="cats" id="catRow"></div>

  <div class="section-title">
    <span id="menuHeading">All Menu Items</span>
    <span id="itemCount" style="font-size:12px;color:#6B7280;font-weight:600;"></span>
  </div>
  <main class="menu-list" id="menuList">
    <div style="padding:24px;text-align:center;color:#6B7280;">Loading menu items...</div>
  </main>

  <div class="cart-bar" id="cartBar" onclick="openCartModal()">
    <div>
      <div style="font-weight:800;font-size:14px;" id="cartSummaryTop">0 items</div>
      <div style="font-size:11px;opacity:0.9;">Tap to review &amp; place order</div>
    </div>
    <div style="font-weight:800;font-size:15px;" id="cartTotalTop">View Cart →</div>
  </div>

  <!-- Dish Customization Sheet -->
  <div class="modal-backdrop" id="customModal" onclick="if(event.target===this)closeCustomModal()">
    <div class="sheet">
      <div class="sheet-head">
        <div>
          <h3 id="cName" style="margin:0;font-size:18px;">Dish</h3>
          <div id="cDesc" style="font-size:12px;color:#6B7280;margin-top:4px;"></div>
        </div>
        <button class="close-btn" onclick="closeCustomModal()">×</button>
      </div>
      <div id="cOptions"></div>
      <div class="opt-group">
        <div class="opt-title">Special Kitchen Note (optional)</div>
        <input class="field" id="cNote" placeholder="e.g., Less spicy, no onion..." />
      </div>
      <div style="display:flex;justify-content:space-between;align-items:center;margin-top:16px;gap:12px;">
        <div class="qty-row">
          <button class="qty-btn" onclick="changeCustomQty(-1)">−</button>
          <strong id="cQty" style="min-width:20px;text-align:center;">1</strong>
          <button class="qty-btn" onclick="changeCustomQty(1)">+</button>
        </div>
        <button class="btn btn-primary" style="flex:1;padding:13px;" id="cAddBtn" onclick="confirmAddToCart()">Add to Order</button>
      </div>
    </div>
  </div>

  <!-- Cart & Checkout Sheet -->
  <div class="modal-backdrop" id="cartModal" onclick="if(event.target===this)closeCartModal()">
    <div class="sheet">
      <div class="sheet-head">
        <div>
          <h3 style="margin:0;font-size:18px;">Your Table Order</h3>
          <div style="font-size:12px;color:#6B7280;" id="cartTableNote">$safeTbl</div>
        </div>
        <button class="close-btn" onclick="closeCartModal()">×</button>
      </div>
      <div id="cartLines"></div>

      <div class="opt-group">
        <div class="opt-title">Promo Code (optional)</div>
        <div style="display:flex;gap:8px;">
          <input class="field" style="margin-top:0;flex:1;" id="promoInput" placeholder="Try ELVORA10 or WELCOME50" />
          <button class="btn btn-outline" onclick="applyPromo()">Apply</button>
        </div>
        <div id="promoMsg" style="font-size:11px;margin-top:4px;color:#059669;"></div>
      </div>

      <div class="summary-box" id="billBreakdown"></div>

      <div id="checkoutFields">
        <div class="opt-group">
          <div class="opt-title">Guest Details</div>
          <input class="field" id="guestName" placeholder="Your Name (e.g., Aarav)" />
          <input class="field" id="guestPhone" type="tel" placeholder="Phone Number (optional)" />
          <input class="field" id="orderNote" placeholder="Order instructions (optional)" />
        </div>
        <div class="opt-group">
          <div class="opt-title">Payment Option</div>
          <div class="chip-row" id="payMethods"></div>
        </div>
        <button class="btn btn-primary" style="width:100%;padding:14px;font-size:15px;" id="placeOrderBtn" onclick="submitOrder()">
          Place Order Now
        </button>
      </div>
    </div>
  </div>

<script>
const RT = $safeRtJson;
const TT = $safeTtJson;
let savedCart = [];
try { savedCart = JSON.parse(localStorage.getItem('elvora_cart_' + RT)) || []; } catch(_){}
let state = {
  currency: 'Rs.',
  items: [],
  categories: ['All'],
  selectedCategory: 'All',
  settings: { selfOrderingEnabled: true, onlinePaymentEnabled: true, paymentGatewayName: 'Fonepay / eSewa', taxRatePercent: 13, serviceChargePercent: 10, minimumOrderAmount: 0 },
  cart: savedCart,
  promoCode: '',
  discountAmount: 0,
  paymentMethod: 'Pay at Table',
  customItem: null,
  customQty: 1,
  selSize: null,
  selAddons: [],
  selExtras: [],
  selSpice: '',
  selSugar: '',
  selIce: '',
  trackedOrderId: null,
  placing: false
};

function saveCart(){
  try { localStorage.setItem('elvora_cart_' + RT, JSON.stringify(state.cart)); } catch(_){}
}

function updateConnectivityStatus(isOnline){
  const banner = document.getElementById('connectivityBanner');
  const txt = document.getElementById('connText');
  const notice = document.getElementById('offlineNotice');
  if(isOnline){
    banner.className = 'connectivity-banner online';
    txt.textContent = '🟢 Online – Menu Updated';
    notice.classList.remove('show');
  } else {
    banner.className = 'connectivity-banner offline';
    txt.textContent = '⚠️ Offline Mode – Showing Saved Menu';
    notice.classList.add('show');
  }
}

function showToast(msg){
  const t = document.getElementById('toast');
  t.textContent = msg;
  t.classList.add('show');
  setTimeout(()=>t.classList.remove('show'), 2500);
}

function money(v){
  return state.currency + ' ' + Number(v||0).toLocaleString(undefined,{minimumFractionDigits:0, maximumFractionDigits:2});
}

function esc(s){
  return String(s||'').replace(/[&<>"']/g, m => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[m]));
}

async function loadMenu(forceRefresh = false){
  const isOnline = navigator.onLine;
  updateConnectivityStatus(isOnline);

  if(!isOnline || forceRefresh){
    const cached = localStorage.getItem('elvora_menu_cache_' + RT);
    const syncT = localStorage.getItem('elvora_sync_time_' + RT);
    if(cached){
      try{
        const data = JSON.parse(cached);
        applyMenuData(data, true, syncT || 'Saved cache');
        if(!isOnline) {
          showToast('Offline Mode: Loaded saved menu');
          return;
        }
      }catch(_){}
    }
    if(!isOnline){
      document.getElementById('menuList').innerHTML = '<div style="padding:24px;text-align:center;color:#92400E;font-weight:700;">You are offline. Showing cached restaurant menu &amp; cart.</div>';
      return;
    }
  }

  try{
    const res = await fetch('/api/menu?rt=' + encodeURIComponent(RT) + '&tt=' + encodeURIComponent(TT));
    const data = await res.json();
    if(!data.ok){
      const cached = localStorage.getItem('elvora_menu_cache_' + RT);
      if(cached){
        const parsed = JSON.parse(cached);
        applyMenuData(parsed, true, 'Cached (Server error)');
        showToast(data.message || 'Server error. Loaded cached menu.');
        return;
      }
      document.getElementById('menuList').innerHTML = '<div style="padding:24px;text-align:center;color:#C8102E;font-weight:700;">'+esc(data.message||'Menu unavailable')+'</div>';
      return;
    }
    try{
      localStorage.setItem('elvora_menu_cache_' + RT, JSON.stringify(data));
      const nowStr = new Date().toLocaleTimeString();
      localStorage.setItem('elvora_sync_time_' + RT, nowStr);
      document.getElementById('syncTime').textContent = 'Synced ' + nowStr;
    }catch(_){}
    applyMenuData(data, false, '');
    updateConnectivityStatus(true);
  }catch(e){
    const cached = localStorage.getItem('elvora_menu_cache_' + RT);
    if(cached){
      try{
        const parsed = JSON.parse(cached);
        applyMenuData(parsed, true, 'Cached (Connection error)');
        updateConnectivityStatus(false);
        showToast('Connection failed. Loaded cached menu.');
        return;
      }catch(_){}
    }
    updateConnectivityStatus(false);
    document.getElementById('menuList').innerHTML = '<div style="padding:24px;text-align:center;color:#92400E;">No internet connection and no cached menu found. Connect to Wi-Fi/Hotspot and tap Refresh.</div>';
  }
}

function applyMenuData(data, isCached, cacheLabel){
  state.currency = data.currencySymbol || 'Rs.';
  state.items = data.items || [];
  state.settings = data.settings || state.settings;
  document.getElementById('restName').textContent = data.restaurantName || 'ELVORA';
  document.getElementById('tableBadge').textContent = data.tableBadge || '$safeTbl';
  document.getElementById('welcomeMsg').textContent = (isCached ? '⚡ [OFFLINE CACHE] ' : '') + (data.welcomeMessage || '');
  if(isCached && cacheLabel){
    document.getElementById('syncTime').textContent = cacheLabel;
  }
  const cBar = document.getElementById('contactBar');
  let cHtml = '';
  if(data.restaurantAddress || data.googleMapsUrl){
    const label = esc(data.restaurantAddress || data.restaurantCity || 'View on Google Maps');
    const url = esc(data.googleMapsUrl || ('https://www.google.com/maps/search/?api=1&query=' + encodeURIComponent(data.restaurantAddress || data.restaurantName || '')));
    cHtml += '<a class="contact-pill" href="'+url+'" target="_blank" rel="noopener">📍 '+label+' (Google Maps)</a>';
  }
  if(data.restaurantPhone){
    const cleanTel = String(data.restaurantPhone).replace(/[^0-9+]/g,'');
    cHtml += '<a class="contact-pill" href="tel:'+esc(cleanTel)+'">📞 '+esc(data.restaurantPhone)+'</a>';
  }
  if(cHtml){
    cBar.innerHTML = cHtml;
    cBar.style.display = 'flex';
  }
  const cats = ['All'];
  state.items.forEach(i => { if(i.category && !cats.includes(i.category)) cats.push(i.category); });
  state.categories = cats;
  renderCategories();
  renderMenu();
  renderPaymentMethods();
}

function renderCategories(){
  const row = document.getElementById('catRow');
  row.innerHTML = state.categories.map(c =>
    '<button class="cat-btn '+(state.selectedCategory===c?'active':'')+'" onclick="selectCat(\''+esc(c).replace(/'/g,"\\'")+'\')">'+esc(c)+'</button>'
  ).join('');
}

function selectCat(cat){
  state.selectedCategory = cat;
  renderCategories();
  renderMenu();
}

function renderMenu(){
  const q = (document.getElementById('searchInput').value || '').trim().toLowerCase();
  const list = state.items.filter(i => {
    const catOk = state.selectedCategory === 'All' || i.category === state.selectedCategory;
    const qOk = !q || i.name.toLowerCase().includes(q) || (i.description||'').toLowerCase().includes(q) || (i.category||'').toLowerCase().includes(q);
    return catOk && qOk;
  });
  document.getElementById('menuHeading').textContent = state.selectedCategory === 'All' ? 'Full Digital Menu' : state.selectedCategory;
  document.getElementById('itemCount').textContent = list.length + ' items';
  const box = document.getElementById('menuList');
  if(!list.length){
    box.innerHTML = '<div style="padding:28px;text-align:center;color:#6B7280;">No matching dishes found.</div>';
    return;
  }
  box.innerHTML = list.map(item => {
    const canOrder = state.settings.selfOrderingEnabled && item.isAvailable;
    const btnText = !item.isAvailable ? 'Sold Out' : (!state.settings.selfOrderingEnabled ? 'View Only' : '+ Add');
    return '<div class="dish-card '+(item.isAvailable?'':'sold-out')+'">' +
      '<img class="dish-img" src="/api/image?id='+item.id+'&rt='+encodeURIComponent(RT)+'&tt='+encodeURIComponent(TT)+'" alt="'+esc(item.name)+'" loading="lazy" />' +
      '<div class="dish-body">' +
        '<div>' +
          '<div class="dish-head"><span class="veg-dot '+(item.isVeg?'':'nonveg')+'"></span><h4 class="dish-name">'+esc(item.name)+'</h4></div>' +
          '<p class="dish-desc">'+esc(item.description || item.category)+'</p>' +
        '</div>' +
        '<div class="dish-foot">' +
          '<div><div class="dish-price">'+money(item.price)+'</div><div class="prep-tag">~'+item.prepMinutes+' min prep</div></div>' +
          '<button class="btn btn-primary" '+(canOrder?'':'disabled')+' onclick="openCustomModal('+item.id+')">'+btnText+'</button>' +
        '</div>' +
      '</div>' +
    '</div>';
  }).join('');
}

function openCustomModal(itemId){
  const item = state.items.find(x => x.id === itemId);
  if(!item || !item.isAvailable || !state.settings.selfOrderingEnabled) return;
  const hasCustoms = (item.sizes&&item.sizes.length) || (item.addons&&item.addons.length) || (item.extras&&item.extras.length) || item.enableSpiceLevel || item.enableSugarLevel || item.enableIceLevel;
  if(!hasCustoms){
    state.cart.push({
      cartLineId: 'c_' + Date.now() + '_' + Math.random().toString(36).slice(2),
      item: item,
      quantity: 1,
      selectedSize: null,
      selectedAddons: [],
      selectedExtras: [],
      spiceLevel: '',
      sugarLevel: '',
      iceLevel: '',
      specialInstructions: ''
    });
    updateCartBar();
    showToast('Added ' + item.name);
    return;
  }
  state.customItem = item;
  state.customQty = 1;
  state.selSize = (item.sizes && item.sizes.length) ? item.sizes[0] : null;
  state.selAddons = [];
  state.selExtras = [];
  state.selSpice = item.enableSpiceLevel ? 'Medium' : '';
  state.selSugar = item.enableSugarLevel ? 'Normal' : '';
  state.selIce = item.enableIceLevel ? 'Normal' : '';
  document.getElementById('cName').textContent = item.name;
  document.getElementById('cDesc').textContent = item.description || '';
  document.getElementById('cNote').value = '';
  document.getElementById('cQty').textContent = '1';
  renderCustomOptions();
  document.getElementById('customModal').classList.add('open');
}

function closeCustomModal(){
  document.getElementById('customModal').classList.remove('open');
}

function renderCustomOptions(){
  const item = state.customItem;
  if(!item) return;
  let html = '';
  if(item.sizes && item.sizes.length){
    html += '<div class="opt-group"><div class="opt-title">Select Size</div><div class="chip-row">' +
      item.sizes.map((s,idx) => {
        const sel = state.selSize && state.selSize.name === s.name;
        return '<button class="opt-chip '+(sel?'selected':'')+'" onclick="pickSize('+idx+')">'+esc(s.name)+(s.extraPrice>0?' (+'+money(s.extraPrice)+')':'')+'</button>';
      }).join('') + '</div></div>';
  }
  if(item.addons && item.addons.length){
    html += '<div class="opt-group"><div class="opt-title">Add-ons</div><div class="chip-row">' +
      item.addons.map((a,idx) => {
        const sel = state.selAddons.some(x => x.name === a.name);
        return '<button class="opt-chip '+(sel?'selected':'')+'" onclick="toggleAddon('+idx+')">'+esc(a.name)+(a.extraPrice>0?' (+'+money(a.extraPrice)+')':'')+'</button>';
      }).join('') + '</div></div>';
  }
  if(item.extras && item.extras.length){
    html += '<div class="opt-group"><div class="opt-title">Extras</div><div class="chip-row">' +
      item.extras.map((e,idx) => {
        const sel = state.selExtras.some(x => x.name === e.name);
        return '<button class="opt-chip '+(sel?'selected':'')+'" onclick="toggleExtra('+idx+')">'+esc(e.name)+(e.extraPrice>0?' (+'+money(e.extraPrice)+')':'')+'</button>';
      }).join('') + '</div></div>';
  }
  if(item.enableSpiceLevel){
    html += renderLevelGroup('Spice Level', ['Mild','Medium','Spicy','Extra Spicy'], state.selSpice, 'pickSpice');
  }
  if(item.enableSugarLevel){
    html += renderLevelGroup('Sugar Level', ['No Sugar','Less','Normal','Extra'], state.selSugar, 'pickSugar');
  }
  if(item.enableIceLevel){
    html += renderLevelGroup('Ice Level', ['No Ice','Less Ice','Normal'], state.selIce, 'pickIce');
  }
  document.getElementById('cOptions').innerHTML = html;
  const unit = calcCustomUnitPrice();
  document.getElementById('cAddBtn').textContent = 'Add • ' + money(unit * state.customQty);
}

function renderLevelGroup(title, opts, current, fn){
  return '<div class="opt-group"><div class="opt-title">'+title+'</div><div class="chip-row">' +
    opts.map(o => '<button class="opt-chip '+(current===o?'selected':'')+'" onclick="'+fn+'(\''+o+'\')">'+o+'</button>').join('') +
    '</div></div>';
}

function pickSize(idx){ state.selSize = state.customItem.sizes[idx]; renderCustomOptions(); }
function toggleAddon(idx){
  const a = state.customItem.addons[idx];
  const exists = state.selAddons.some(x => x.name === a.name);
  state.selAddons = exists ? state.selAddons.filter(x => x.name !== a.name) : [...state.selAddons, a];
  renderCustomOptions();
}
function toggleExtra(idx){
  const e = state.customItem.extras[idx];
  const exists = state.selExtras.some(x => x.name === e.name);
  state.selExtras = exists ? state.selExtras.filter(x => x.name !== e.name) : [...state.selExtras, e];
  renderCustomOptions();
}
function pickSpice(v){ state.selSpice = v; renderCustomOptions(); }
function pickSugar(v){ state.selSugar = v; renderCustomOptions(); }
function pickIce(v){ state.selIce = v; renderCustomOptions(); }
function changeCustomQty(delta){
  state.customQty = Math.max(1, state.customQty + delta);
  document.getElementById('cQty').textContent = state.customQty;
  renderCustomOptions();
}

function calcCustomUnitPrice(){
  const it = state.customItem;
  if(!it) return 0;
  let extra = state.selSize ? Number(state.selSize.extraPrice||0) : 0;
  state.selAddons.forEach(a => extra += Number(a.extraPrice||0));
  state.selExtras.forEach(e => extra += Number(e.extraPrice||0));
  return Number(it.price||0) + extra;
}

function confirmAddToCart(){
  const item = state.customItem;
  if(!item) return;
  state.cart.push({
    cartLineId: 'c_' + Date.now() + '_' + Math.random().toString(36).slice(2),
    item: item,
    quantity: state.customQty,
    selectedSize: state.selSize,
    selectedAddons: [...state.selAddons],
    selectedExtras: [...state.selExtras],
    spiceLevel: state.selSpice,
    sugarLevel: state.selSugar,
    iceLevel: state.selIce,
    specialInstructions: document.getElementById('cNote').value.trim()
  });
  saveCart();
  closeCustomModal();
  updateCartBar();
  showToast('Added ' + state.customQty + 'x ' + item.name);
}

function lineUnit(line){
  let extra = line.selectedSize ? Number(line.selectedSize.extraPrice||0) : 0;
  (line.selectedAddons||[]).forEach(a => extra += Number(a.extraPrice||0));
  (line.selectedExtras||[]).forEach(e => extra += Number(e.extraPrice||0));
  return Number(line.item.price||0) + extra;
}

function updateCartBar(){
  const bar = document.getElementById('cartBar');
  const count = state.cart.reduce((s,l)=>s+l.quantity, 0);
  const sub = state.cart.reduce((s,l)=>s + lineUnit(l)*l.quantity, 0);
  if(count > 0 && state.settings.selfOrderingEnabled){
    bar.classList.add('show');
    document.getElementById('cartSummaryTop').textContent = count + (count===1?' item':' items') + ' • ' + money(sub);
  } else {
    bar.classList.remove('show');
  }
}

function openCartModal(){
  renderCartModal();
  document.getElementById('cartModal').classList.add('open');
}
function closeCartModal(){
  document.getElementById('cartModal').classList.remove('open');
}

function renderCartModal(){
  const box = document.getElementById('cartLines');
  const fields = document.getElementById('checkoutFields');
  if(!state.cart.length){
    box.innerHTML = '<div style="padding:20px;text-align:center;color:#6B7280;">Your cart is empty. Add dishes from the menu!</div>';
    fields.style.display = 'none';
    document.getElementById('billBreakdown').innerHTML = '';
    return;
  }
  fields.style.display = 'block';
  box.innerHTML = state.cart.map(l => {
    const opts = [];
    if(l.selectedSize) opts.push(l.selectedSize.name);
    l.selectedAddons.forEach(a => opts.push('+'+a.name));
    l.selectedExtras.forEach(e => opts.push(e.name));
    if(l.spiceLevel) opts.push(l.spiceLevel);
    if(l.sugarLevel) opts.push(l.sugarLevel + ' Sugar');
    if(l.iceLevel) opts.push(l.iceLevel + ' Ice');
    const unit = lineUnit(l);
    return '<div style="display:flex;justify-content:space-between;align-items:center;padding:10px 0;border-bottom:1px solid #F1F2F4;gap:10px;">' +
      '<div style="flex:1;min-width:0;">' +
        '<div style="font-weight:700;font-size:14px;">'+esc(l.item.name)+'</div>' +
        (opts.length?'<div style="font-size:11px;color:#6B7280;">'+esc(opts.join(' • '))+'</div>':'') +
        (l.specialInstructions?'<div style="font-size:11px;color:#C8102E;">Note: '+esc(l.specialInstructions)+'</div>':'') +
        '<div style="font-size:12px;font-weight:700;color:#C8102E;margin-top:2px;">'+money(unit * l.quantity)+'</div>' +
      '</div>' +
      '<div class="qty-row">' +
        '<button class="qty-btn" onclick="changeCartQty(\''+l.cartLineId+'\',-1)">−</button>' +
        '<strong>'+l.quantity+'</strong>' +
        '<button class="qty-btn" onclick="changeCartQty(\''+l.cartLineId+'\',1)">+</button>' +
      '</div>' +
    '</div>';
  }).join('');

  const sub = state.cart.reduce((s,l)=>s + lineUnit(l)*l.quantity, 0);
  let disc = 0;
  if(state.promoCode === 'ELVORA10') disc = sub * 0.10;
  else if(state.promoCode === 'WELCOME50') disc = Math.min(50, sub);
  state.discountAmount = disc;
  const taxable = Math.max(0, sub - disc);
  const tax = Math.round(taxable * (Number(state.settings.taxRatePercent||0)/100)*100)/100;
  const svc = Math.round(taxable * (Number(state.settings.serviceChargePercent||0)/100)*100)/100;
  const grand = Math.round((taxable + tax + svc)*100)/100;

  document.getElementById('billBreakdown').innerHTML =
    '<div class="summary-line"><span>Subtotal</span><span>'+money(sub)+'</span></div>' +
    (disc>0 ? '<div class="summary-line" style="color:#059669;"><span>Discount ('+esc(state.promoCode)+')</span><span>−'+money(disc)+'</span></div>' : '') +
    '<div class="summary-line"><span>Tax ('+state.settings.taxRatePercent+'%)</span><span>'+money(tax)+'</span></div>' +
    '<div class="summary-line"><span>Service Charge ('+state.settings.serviceChargePercent+'%)</span><span>'+money(svc)+'</span></div>' +
    '<div class="summary-line summary-total"><span>Total Payable</span><span>'+money(grand)+'</span></div>';
}

function changeCartQty(id, delta){
  state.cart = state.cart.map(l => l.cartLineId===id ? {...l, quantity: l.quantity + delta} : l).filter(l => l.quantity > 0);
  saveCart();
  updateCartBar();
  renderCartModal();
}

function applyPromo(){
  const code = (document.getElementById('promoInput').value || '').trim().toUpperCase();
  const msg = document.getElementById('promoMsg');
  if(!code){ state.promoCode=''; msg.textContent='Promo cleared.'; renderCartModal(); return; }
  if(code === 'ELVORA10' || code === 'WELCOME50'){
    state.promoCode = code;
    msg.style.color = '#059669';
    msg.textContent = code === 'ELVORA10' ? '10% discount applied!' : 'Rs. 50 off applied!';
    renderCartModal();
  } else {
    msg.style.color = '#C8102E';
    msg.textContent = 'Invalid promo code. Try ELVORA10 or WELCOME50.';
  }
}

function renderPaymentMethods(){
  const methods = ['Pay at Table', 'Pay at Counter'];
  if(state.settings.onlinePaymentEnabled) methods.push('Online Payment');
  document.getElementById('payMethods').innerHTML = methods.map(m =>
    '<button class="opt-chip '+(state.paymentMethod===m?'selected':'')+'" onclick="pickPayment(\''+m+'\')">'+m+'</button>'
  ).join('');
}
function pickPayment(m){ state.paymentMethod = m; renderPaymentMethods(); }

async function submitOrder(){
  if(state.placing || !state.cart.length) return;
  const btn = document.getElementById('placeOrderBtn');
  const isOnline = navigator.onLine;

  const payload = {
    restaurantToken: RT,
    tableToken: TT,
    customerName: document.getElementById('guestName').value.trim(),
    customerPhone: document.getElementById('guestPhone').value.trim(),
    specialInstructions: document.getElementById('orderNote').value.trim(),
    paymentMethod: state.paymentMethod,
    promoCode: state.promoCode,
    submissionKey: 'web_' + Date.now() + '_' + Math.random().toString(36).slice(2),
    items: state.cart.map(l => ({
      menuItemId: l.item.id,
      quantity: l.quantity,
      selectedSize: l.selectedSize ? l.selectedSize.name : '',
      selectedAddons: (l.selectedAddons||[]).map(a => a.name),
      selectedExtras: (l.selectedExtras||[]).map(e => e.name),
      spiceLevel: l.spiceLevel || '',
      sugarLevel: l.sugarLevel || '',
      iceLevel: l.iceLevel || '',
      specialInstructions: l.specialInstructions || ''
    }))
  };

  if(!isOnline){
    try{
      let pending = [];
      try { pending = JSON.parse(localStorage.getItem('elvora_pending_orders_' + RT)) || []; } catch(_){}
      pending.push(payload);
      localStorage.setItem('elvora_pending_orders_' + RT, JSON.stringify(pending));
    }catch(_){}
    showToast('⚠️ Offline: Order saved locally as draft. Waiting for internet connection.');
    state.cart = [];
    saveCart();
    updateCartBar();
    closeCartModal();
    document.getElementById('offlineNotice').innerHTML = '⚠️ Offline Mode: Order saved as draft. Will auto-submit when internet reconnects.';
    document.getElementById('offlineNotice').classList.add('show');
    return;
  }

  state.placing = true;
  btn.disabled = true;
  btn.textContent = 'Sending Order to Kitchen...';
  try{
    const res = await fetch('/api/order', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    });
    const data = await res.json();
    if(data.ok){
      state.cart = [];
      saveCart();
      state.promoCode = '';
      state.discountAmount = 0;
      state.trackedOrderId = data.orderId;
      updateCartBar();
      closeCartModal();
      showToast('Order #' + data.orderNumber + ' sent to kitchen!');
      updateTrackerUI(data.orderNumber, data.status || 'Order Placed', data.grandTotal);
      window.scrollTo({ top: 0, behavior: 'smooth' });
    } else {
      showToast(data.message || 'Could not place order.');
    }
  }catch(e){
    showToast('Failed to send order. Saving as offline draft...');
    try{
      let pending = [];
      try { pending = JSON.parse(localStorage.getItem('elvora_pending_orders_' + RT)) || []; } catch(_){}
      pending.push(payload);
      localStorage.setItem('elvora_pending_orders_' + RT, JSON.stringify(pending));
    }catch(_){}
  }finally{
    state.placing = false;
    btn.disabled = false;
    btn.textContent = 'Place Order Now';
  }
}

async function processPendingOrders(){
  if(!navigator.onLine) return;
  try{
    const raw = localStorage.getItem('elvora_pending_orders_' + RT);
    if(!raw) return;
    const pending = JSON.parse(raw);
    if(!Array.isArray(pending) || !pending.length) return;
    
    showToast('🔄 Internet restored! Submitting offline order draft...');
    const payload = pending[0];
    const res = await fetch('/api/order', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    });
    const data = await res.json();
    if(data.ok){
      pending.shift();
      localStorage.setItem('elvora_pending_orders_' + RT, JSON.stringify(pending));
      showToast('✅ Offline order #' + data.orderNumber + ' successfully submitted to kitchen!');
      state.trackedOrderId = data.orderId;
      updateTrackerUI(data.orderNumber, data.status || 'Order Placed', data.grandTotal);
      document.getElementById('offlineNotice').classList.remove('show');
    }
  }catch(_){}
}

window.addEventListener('online', () => {
  updateConnectivityStatus(true);
  showToast('Internet restored! Syncing menu & orders...');
  loadMenu(true);
  processPendingOrders();
});
window.addEventListener('offline', () => {
  updateConnectivityStatus(false);
});

setTimeout(processPendingOrders, 1500);

function updateTrackerUI(orderNo, status, grandTotal){
  const card = document.getElementById('trackerCard');
  card.classList.add('show');
  document.getElementById('trackOrderNo').textContent = 'Order ' + orderNo + (grandTotal ? ' • ' + money(grandTotal) : '');
  document.getElementById('trackStatusText').textContent = status;
  const steps = ['Order Placed','Order Accepted','Preparing','Ready','Served','Completed'];
  const idx = steps.indexOf(status);
  document.getElementById('trackSteps').innerHTML = steps.map((s,i) => {
    const cls = i < idx ? 'done' : (i === idx ? 'curr' : '');
    return '<span class="step-pill '+cls+'">'+s+'</span>';
  }).join('');
}

setInterval(async () => {
  if(!state.trackedOrderId) return;
  try{
    const res = await fetch('/api/order?id=' + encodeURIComponent(state.trackedOrderId));
    const data = await res.json();
    if(data.ok){
      updateTrackerUI(data.orderNumber, data.status, data.grandTotal);
    }
  }catch(_){}
}, 3000);

loadMenu();
</script>
</body>
</html>
""".trimIndent()
  }

  private fun escapeHtml(input: String): String = input
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
    .replace("'", "&#39;")
}
