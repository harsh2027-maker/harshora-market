const firebaseConfig = {
  apiKey: "AIzaSyAU9UViMtIgKetu7u_MFvYs3Zej_cbcgK4",
  authDomain: "harshora-market.firebaseapp.com",
  projectId: "harshora-market",
  storageBucket: "harshora-market.firebasestorage.app",
  messagingSenderId: "758959589153",
  appId: "1:758959589153:web:3769f455de79d756596060",
};

const UPI_ID = "poonam9650@naviaxis";
const AUTH_BASE = "https://identitytoolkit.googleapis.com/v1";
const TOKEN_BASE = "https://securetoken.googleapis.com/v1";
const DB_BASE = `https://firestore.googleapis.com/v1/projects/${firebaseConfig.projectId}/databases/(default)/documents`;
const SESSION_KEY = "harshora_firebase_session";

const footerDetails = document.querySelector("footer .pt-8");
if (footerDetails) {
  const privacyLink = document.createElement("a");
  privacyLink.href = "./privacy.html";
  privacyLink.textContent = "Privacy";
  privacyLink.className = "text-xs text-parchment/70 underline hover:text-goldlight";
  footerDetails.append(privacyLink);
}

let authSession = readSession();
let activeAdmin = false;
let orders = [];

function readSession() {
  try {
    const value = sessionStorage.getItem(SESSION_KEY);
    return value ? JSON.parse(value) : null;
  } catch {
    return null;
  }
}

function storeSession(value) {
  authSession = value;
  sessionStorage.setItem(SESSION_KEY, JSON.stringify(value));
}

function setMessage(element, message, isError = false) {
  element.textContent = message;
  element.classList.toggle("text-red-300", isError);
  element.classList.toggle("text-emerald-300", !isError);
}

async function responseJson(response) {
  const body = await response.json().catch(() => ({}));
  if (!response.ok) {
    const message = body.error?.message || `Request failed (${response.status})`;
    throw new Error(message.replaceAll("_", " ").toLowerCase());
  }
  return body;
}

async function getIdToken() {
  if (!authSession?.refreshToken) return null;
  if (authSession.expiresAt > Date.now() + 60_000) return authSession.idToken;

  const response = await fetch(
    `${TOKEN_BASE}/token?key=${encodeURIComponent(firebaseConfig.apiKey)}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        grant_type: "refresh_token",
        refresh_token: authSession.refreshToken,
      }),
    },
  );
  const result = await responseJson(response);
  storeSession({
    idToken: result.id_token,
    refreshToken: result.refresh_token,
    expiresAt: Date.now() + Number(result.expires_in) * 1000,
    localId: result.user_id,
    email: authSession.email,
  });
  return authSession.idToken;
}

async function firestoreRequest(path, options = {}, requireAuth = false) {
  const headers = { "Content-Type": "application/json", ...options.headers };
  if (requireAuth) {
    const token = await getIdToken();
    if (!token) throw new Error("Please sign in again.");
    headers.Authorization = `Bearer ${token}`;
  }
  const response = await fetch(`${DB_BASE}/${path}`, { ...options, headers });
  return responseJson(response);
}

function firestoreValue(value) {
  if (value === null) return { nullValue: null };
  if (typeof value === "boolean") return { booleanValue: value };
  if (typeof value === "number") {
    return Number.isInteger(value)
      ? { integerValue: String(value) }
      : { doubleValue: value };
  }
  if (Array.isArray(value)) {
    return { arrayValue: { values: value.map(firestoreValue) } };
  }
  if (typeof value === "object") {
    return { mapValue: { fields: firestoreFields(value) } };
  }
  return { stringValue: String(value) };
}

function firestoreFields(value) {
  return Object.fromEntries(
    Object.entries(value)
      .filter(([, item]) => item !== undefined)
      .map(([key, item]) => [
        key,
        key === "createdAt"
          ? { timestampValue: item }
          : firestoreValue(item),
      ]),
  );
}

function fromFirestoreValue(value) {
  if ("stringValue" in value) return value.stringValue;
  if ("integerValue" in value) return Number(value.integerValue);
  if ("doubleValue" in value) return value.doubleValue;
  if ("booleanValue" in value) return value.booleanValue;
  if ("timestampValue" in value) return value.timestampValue;
  if ("nullValue" in value) return null;
  if (value.arrayValue) return (value.arrayValue.values || []).map(fromFirestoreValue);
  if (value.mapValue) return fromFirestoreFields(value.mapValue.fields || {});
  return null;
}

function fromFirestoreFields(fields) {
  return Object.fromEntries(
    Object.entries(fields).map(([key, value]) => [key, fromFirestoreValue(value)]),
  );
}

function makeOrderId() {
  if (crypto.randomUUID) return crypto.randomUUID();
  return `HM-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

async function createOrder(order) {
  const id = makeOrderId();
  const document = {
    ...order,
    notes: order.notes || "",
    orderId: id,
    status: "Pending",
    paymentStatus: order.price > 0 ? "unverified" : "not_required",
    upiId: order.price > 0 ? UPI_ID : "",
    createdAt: new Date().toISOString(),
  };
  await firestoreRequest(
    `orders?documentId=${encodeURIComponent(id)}`,
    {
      method: "POST",
      body: JSON.stringify({ fields: firestoreFields(document) }),
    },
  );
  return document;
}

function upiPaymentUrl(order) {
  const params = new URLSearchParams({
    pa: UPI_ID,
    pn: "HARSHORA MARKET",
    am: Number(order.price).toFixed(2),
    cu: "INR",
    tn: `Art order ${order.orderId}`,
  });
  return `upi://pay?${params}`;
}

function getFormValues(form) {
  return {
    customerName: form.elements.namedItem("name").value.trim(),
    phone: form.elements.namedItem("phone").value.trim(),
    instagram: form.elements.namedItem("ig").value.trim(),
    address: form.elements.namedItem("address").value.trim(),
  };
}

function showOrderConfirmation(order, summary) {
  document.getElementById("order-summary-text").textContent = summary;
  const box = document.getElementById("order-success-box");
  box.classList.remove("hidden");

  let payment = document.getElementById("upi-payment-link");
  if (!payment) {
    payment = document.createElement("a");
    payment.id = "upi-payment-link";
    payment.className =
      "btn-gold w-full py-3 rounded-xl text-xs uppercase tracking-wider flex items-center justify-center";
    payment.textContent = "Pay with UPI app";
    payment.target = "_self";
    box.insertBefore(payment, box.querySelector(".js-ig-link"));
  }

  if (order.price > 0) {
    payment.href = upiPaymentUrl(order);
    payment.hidden = false;
    const note = document.createElement("p");
    note.id = "upi-manual-note";
    note.className = "text-xs text-parchment/80";
    note.textContent =
      "Payment is not confirmed automatically. The store will verify your UPI payment before processing the order.";
    const oldNote = document.getElementById("upi-manual-note");
    if (oldNote) oldNote.remove();
    box.insertBefore(note, box.querySelector(".js-ig-link"));
  } else {
    payment.hidden = true;
    document.getElementById("upi-manual-note")?.remove();
  }
}

function buildAdminUi() {
  const modal = document.createElement("div");
  modal.id = "firebase-admin-modal";
  modal.className =
    "fixed inset-0 z-[120] hidden items-center justify-center bg-black/90 p-4";
  modal.innerHTML = `
    <section class="w-full max-w-3xl max-h-[90vh] overflow-y-auto rounded-3xl border border-gold/40 bg-espresso p-6 text-ivory shadow-2xl">
      <header class="mb-5 flex items-center justify-between">
        <div><p class="text-xs uppercase tracking-widest text-gold">Secure store admin</p><h2 class="font-serif text-2xl">Shared Orders</h2></div>
        <button id="firebase-admin-close" type="button" class="rounded-full border border-white/20 px-3 py-2">Close</button>
      </header>
      <form id="firebase-admin-login" class="space-y-3">
        <p class="text-sm text-parchment">Sign in with the owner account you created in Firebase Authentication.</p>
        <input name="email" type="email" autocomplete="username" required placeholder="Owner email" class="w-full rounded-xl border border-white/15 bg-obsidian px-4 py-3">
        <input name="password" type="password" autocomplete="current-password" required placeholder="Password" class="w-full rounded-xl border border-white/15 bg-obsidian px-4 py-3">
        <button class="btn-gold rounded-xl px-5 py-3" type="submit">Sign in</button>
      </form>
      <p id="firebase-admin-message" role="status" class="mt-4 text-sm"></p>
      <div id="firebase-admin-content" class="mt-5 hidden">
        <div id="firebase-admin-setup" class="mb-4 hidden rounded-xl border border-amber-400/40 bg-amber-950/30 p-4 text-sm text-amber-100"></div>
        <div class="mb-3 flex items-center justify-between gap-3">
          <p id="firebase-admin-account" class="text-xs text-parchment/70"></p>
          <button id="firebase-admin-refresh" class="rounded-lg border border-white/20 px-3 py-2 text-sm" type="button">Refresh orders</button>
        </div>
        <div id="firebase-admin-orders" class="space-y-3"></div>
        <button id="firebase-admin-signout" class="mt-5 rounded-lg border border-white/20 px-3 py-2 text-sm" type="button">Sign out</button>
      </div>
    </section>`;
  document.body.append(modal);
  return modal;
}

const adminModal = buildAdminUi();
const loginForm = adminModal.querySelector("#firebase-admin-login");
const adminMessage = adminModal.querySelector("#firebase-admin-message");
const adminContent = adminModal.querySelector("#firebase-admin-content");

function openAdmin() {
  adminModal.classList.remove("hidden");
  adminModal.classList.add("flex");
  if (authSession?.refreshToken) {
    void verifyAdminSession();
  }
}

function closeAdmin() {
  adminModal.classList.add("hidden");
  adminModal.classList.remove("flex");
}

async function verifyAdminSession() {
  try {
    const token = await getIdToken();
    if (!token) return;
    const uid = authSession.localId;
    const response = await fetch(`${DB_BASE}/admins/${encodeURIComponent(uid)}`, {
      headers: { Authorization: `Bearer ${token}` },
    });

    if (response.status === 404) {
      const missing = await response.json().catch(() => ({}));
      if (!String(missing.error?.message || "").includes(`/admins/${uid}`)) {
        throw new Error(missing.error?.message || "Firestore is not configured yet.");
      }
      activeAdmin = false;
      adminContent.classList.remove("hidden");
      adminModal.querySelector("#firebase-admin-account").textContent =
        `Signed in: ${authSession.email} · UID: ${uid}`;
      const setup = adminModal.querySelector("#firebase-admin-setup");
      setup.classList.remove("hidden");
      setup.textContent =
        `One-time owner setup: in Firestore create document admins/${uid} with field enabled (boolean) = true. Then press Refresh orders. Only create this document for your own owner account.`;
      setMessage(adminMessage, "Owner access is not enabled yet.", true);
      return;
    }

    const result = await responseJson(response);
    const enabled = result.fields?.enabled?.booleanValue === true;
    if (!enabled) throw new Error("This account is not enabled as the store owner.");
    activeAdmin = true;
    loginForm.classList.add("hidden");
    adminContent.classList.remove("hidden");
    adminModal.querySelector("#firebase-admin-setup").classList.add("hidden");
    adminModal.querySelector("#firebase-admin-account").textContent =
      `Signed in as ${authSession.email}`;
    setMessage(adminMessage, "Owner account verified.");
    await loadOrders();
  } catch (error) {
    setMessage(adminMessage, `Admin sign-in failed: ${error.message}`, true);
  }
}

async function signIn(email, password) {
  const response = await fetch(
    `${AUTH_BASE}/accounts:signInWithPassword?key=${encodeURIComponent(firebaseConfig.apiKey)}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ email, password, returnSecureToken: true }),
    },
  );
  const result = await responseJson(response);
  storeSession({
    idToken: result.idToken,
    refreshToken: result.refreshToken,
    expiresAt: Date.now() + Number(result.expiresIn) * 1000,
    localId: result.localId,
    email: result.email,
  });
  await verifyAdminSession();
}

async function loadOrders() {
  if (!activeAdmin) {
    await verifyAdminSession();
    if (!activeAdmin) return;
  }
  const result = await firestoreRequest(
    "orders?pageSize=100&orderBy=createdAt%20desc",
    {},
    true,
  );
  orders = (result.documents || []).map((document) => {
    const values = fromFirestoreFields(document.fields || {});
    return { ...values, documentName: document.name };
  });
  renderOrders();
}

function renderOrders() {
  const container = adminModal.querySelector("#firebase-admin-orders");
  if (!orders.length) {
    container.textContent = "No shared orders yet.";
    return;
  }
  container.replaceChildren(
    ...orders.map((order) => {
      const card = document.createElement("article");
      card.className = "rounded-xl border border-white/15 bg-obsidian p-4";
      const title = document.createElement("h3");
      title.className = "font-medium";
      title.textContent = `${order.itemTitle || "Custom request"} · ₹${Number(order.price || 0).toLocaleString("en-IN")}`;
      const details = document.createElement("p");
      details.className = "mt-1 whitespace-pre-wrap text-xs text-parchment/80";
      details.textContent =
        `${order.customerName || ""} · ${order.phone || ""}\n${order.address || ""}\nOrder ${order.orderId || ""} · ${order.createdAt || ""}`;
      const controls = document.createElement("div");
      controls.className = "mt-3 flex flex-wrap gap-2";
      const status = makeSelect(
        ["Pending", "Confirmed", "Shipped", "Delivered", "Cancelled"],
        order.status || "Pending",
      );
      const payment = makeSelect(
        ["unverified", "verified", "refunded", "not_required"],
        order.paymentStatus || "unverified",
      );
      const save = document.createElement("button");
      save.type = "button";
      save.className = "rounded-lg border border-gold/50 px-3 py-2 text-sm";
      save.textContent = "Save status";
      save.addEventListener("click", async () => {
        save.disabled = true;
        try {
          await updateOrder(order, status.value, payment.value);
          setMessage(adminMessage, "Order status saved.");
          await loadOrders();
        } catch (error) {
          setMessage(adminMessage, `Could not update order: ${error.message}`, true);
        } finally {
          save.disabled = false;
        }
      });
      controls.append("Order: ", status, "Payment: ", payment, save);
      card.append(title, details, controls);
      return card;
    }),
  );
}

function makeSelect(options, selected) {
  const select = document.createElement("select");
  select.className = "rounded-lg border border-white/20 bg-espresso px-2 py-2 text-sm";
  for (const value of options) {
    const option = document.createElement("option");
    option.value = value;
    option.textContent = value;
    option.selected = value === selected;
    select.append(option);
  }
  return select;
}

async function updateOrder(order, status, paymentStatus) {
  const token = await getIdToken();
  if (!token) throw new Error("Please sign in again.");
  const path = order.documentName.split("/").map(encodeURIComponent).join("/");
  const response = await fetch(
    `${DB_BASE}/${path}?updateMask.fieldPaths=status&updateMask.fieldPaths=paymentStatus`,
    {
      method: "PATCH",
      headers: {
        Authorization: `Bearer ${token}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        fields: firestoreFields({ status, paymentStatus }),
      }),
    },
  );
  await responseJson(response);
}

loginForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  const submit = form.querySelector('button[type="submit"]');
  submit.disabled = true;
  setMessage(adminMessage, "Signing in…");
  try {
    await signIn(form.elements.email.value.trim(), form.elements.password.value);
    form.reset();
  } catch (error) {
    setMessage(adminMessage, `Sign-in failed: ${error.message}`, true);
  } finally {
    submit.disabled = false;
  }
});

adminModal.querySelector("#firebase-admin-close").addEventListener("click", closeAdmin);
adminModal.addEventListener("click", (event) => {
  if (event.target === adminModal) closeAdmin();
});
adminModal.querySelector("#firebase-admin-refresh").addEventListener("click", () => {
  void loadOrders().catch((error) =>
    setMessage(adminMessage, `Could not load orders: ${error.message}`, true),
  );
});
adminModal.querySelector("#firebase-admin-signout").addEventListener("click", () => {
  sessionStorage.removeItem(SESSION_KEY);
  authSession = null;
  activeAdmin = false;
  loginForm.classList.remove("hidden");
  adminContent.classList.add("hidden");
  setMessage(adminMessage, "Signed out.");
});

document.addEventListener(
  "click",
  (event) => {
    const trigger = event.target.closest(
      "#open-admin-btn, #open-admin-btn-2, #open-admin-btn-footer",
    );
    if (!trigger) return;
    event.preventDefault();
    event.stopImmediatePropagation();
    openAdmin();
  },
  true,
);

document.getElementById("buy-form").addEventListener(
  "submit",
  async (event) => {
    event.preventDefault();
    event.stopImmediatePropagation();
    const form = event.currentTarget;
    const submit = form.querySelector('button[type="submit"]');
    submit.disabled = true;
    try {
      const price = Number(
        document.getElementById("buy-price").textContent.replace(/[^\d]/g, ""),
      );
      const order = await createOrder({
        type: "artwork",
        itemTitle: document.getElementById("buy-title").textContent.trim(),
        price,
        ...getFormValues(form),
      });
      const summary =
        `HARSHORA MARKET order ${order.orderId}\n` +
        `Artwork: ${order.itemTitle}\nAmount: ₹${price.toLocaleString("en-IN")}\n` +
        `Name: ${order.customerName}\nPhone: ${order.phone}\n` +
        `Instagram: ${order.instagram}\nAddress: ${order.address}\n` +
        `UPI payment is pending manual verification.`;
      showOrderConfirmation(order, summary);
      setMessage(
        adminMessage,
        `Order ${order.orderId} saved; payment remains unverified until the owner checks it.`,
      );
      const paymentLink = document.getElementById("upi-payment-link");
      if (paymentLink && price > 0) {
        paymentLink.focus();
        window.location.hash = "order-success-box";
      }
    } catch (error) {
      window.alert(`Order could not be saved. Please try again or contact the store. ${error.message}`);
    } finally {
      submit.disabled = false;
    }
  },
  true,
);

document.getElementById("custom-form").addEventListener(
  "submit",
  async (event) => {
    event.preventDefault();
    event.stopImmediatePropagation();
    const form = event.currentTarget;
    const submit = form.querySelector('button[type="submit"]');
    submit.disabled = true;
    try {
      const values = getFormValues(form);
      const idea = form.elements.namedItem("idea").value.trim();
      const style = form.elements.namedItem("style").value;
      const order = await createOrder({
        type: "custom",
        itemTitle: style,
        price: 0,
        ...values,
        notes: idea,
      });
      const summary =
        `Custom drawing request ${order.orderId}\n` +
        `Style & size: ${style}\nName: ${values.customerName}\n` +
        `Phone: ${values.phone}\nInstagram: ${values.instagram}\n` +
        `Address: ${values.address}\nIdea/budget: ${idea}`;
      form.reset();
      window.alert(
        `${summary}\n\nRequest saved. The owner will contact you about the price before any payment.`,
      );
    } catch (error) {
      window.alert(`Request could not be saved. Please try again. ${error.message}`);
    } finally {
      submit.disabled = false;
    }
  },
  true,
);
