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

function catalogFromStorefront() {
  return typeof window.harshoraGetCatalog === "function"
    ? window.harshoraGetCatalog()
    : [];
}

function updateStorefrontCatalog() {
  if (typeof window.harshoraReplaceCatalog === "function") {
    window.harshoraReplaceCatalog(products);
  }
}

async function loadProducts() {
  const result = await firestoreRequest("products?pageSize=100");
  products = (result.documents || []).map((document) => ({
    ...fromFirestoreFields(document.fields || {}),
    id: document.name.split("/").pop(),
    documentName: document.name.split("/documents/")[1],
  }));
  products.sort((a, b) => Number(b.createdAt || 0) - Number(a.createdAt || 0));

  if (activeAdmin && products.length === 0) {
    const defaults = catalogFromStorefront();
    if (defaults.length) {
      setMessage(adminMessage, "Setting up the shared catalog…");
      for (const product of defaults) {
        await saveProduct({ ...product, id: String(product.id) });
      }
      return loadProducts();
    }
  }

  renderProducts();
  if (products.length) {
    try {
      updateStorefrontCatalog();
    } catch (error) {
      console.error("Could not render the shared catalog; keeping the previous storefront.", error);
      setMessage(adminMessage, `Products loaded, but storefront could not display them: ${error.message}`, true);
    }
  }
}

function renderProducts() {
  const container = adminModal.querySelector("#firebase-admin-products-list");
  if (!products.length) {
    container.textContent = "No products in the shared catalog yet.";
    return;
  }
  container.replaceChildren(
    ...products.map((product) => {
      const card = document.createElement("article");
      card.className = "flex items-center gap-3 rounded-xl border border-white/15 bg-obsidian p-3";
      if (product.image) {
        const image = document.createElement("img");
        image.src = product.image;
        image.alt = "";
        image.className = "h-14 w-14 rounded-lg object-cover";
        image.referrerPolicy = "no-referrer";
        card.append(image);
      }
      const details = document.createElement("div");
      details.className = "min-w-0 flex-1";
      const title = document.createElement("p");
      title.className = "truncate font-medium";
      title.textContent = product.title || "Untitled product";
      const description = document.createElement("p");
      description.className = "text-xs text-parchment/70";
      description.textContent =
        `${product.category || ""} · ₹${Number(product.price || 0).toLocaleString("en-IN")} · ${product.status || "Available"}`;
      details.append(title, description);
      const edit = document.createElement("button");
      edit.type = "button";
      edit.className = "rounded-lg border border-white/20 px-3 py-2 text-sm";
      edit.textContent = "Edit";
      edit.addEventListener("click", () => beginProductEdit(product));
      const remove = document.createElement("button");
      remove.type = "button";
      remove.className = "rounded-lg border border-red-400/40 px-3 py-2 text-sm text-red-200";
      remove.textContent = "Delete";
      remove.addEventListener("click", async () => {
        if (!window.confirm(`Delete "${product.title}" from the catalog?`)) return;
        remove.disabled = true;
        try {
          await deleteProduct(product);
          await loadProducts();
          setMessage(adminMessage, "Product deleted.");
        } catch (error) {
          setMessage(adminMessage, `Could not delete product: ${error.message}`, true);
          remove.disabled = false;
        }
      });
      card.append(details, edit, remove);
      return card;
    }),
  );
}

function beginProductEdit(product) {
  editingProductId = product.id;
  const form = adminModal.querySelector("#firebase-product-form");
  form.elements.title.value = product.title || "";
  form.elements.price.value = Number(product.price || 0);
  form.elements.category.value = product.category || "Sketches";
  form.elements.status.value = product.status || "Available";
  form.elements.size.value = product.size || "";
  form.elements.medium.value = product.medium || "";
  form.elements.image.value = product.image || "";
  updateProductImagePreview(product.image || "");
  form.elements.imageFile.value = "";
  adminModal.querySelector("#firebase-product-form-title").textContent = `Edit: ${product.title}`;
  adminModal.querySelector("#firebase-product-cancel").classList.remove("hidden");
  form.scrollIntoView({ behavior: "smooth", block: "start" });
}

async function saveProduct(product) {
  const id = String(product.id);
  const fields = {
    title: product.title,
    price: Number(product.price),
    category: product.category,
    status: product.status,
    size: product.size,
    medium: product.medium,
    image: product.image,
    createdAt: Number(product.createdAt || Date.now()),
  };
  const body = JSON.stringify({ fields: firestoreFields(fields) });

  const existing = products.find((item) => item.id === id);
  if (existing) {
    const changedFields = Object.fromEntries(
      Object.entries(fields).filter(
        ([key, value]) => key !== "createdAt" && value !== existing[key],
      ),
    );
    if (Object.keys(changedFields).length === 0) return;
    const updateMask = Object.keys(changedFields)
      .map((key) => `updateMask.fieldPaths=${encodeURIComponent(key)}`)
      .join("&");
    const path = existing.documentName.split("/").map(encodeURIComponent).join("/");
    await firestoreRequest(
      `${path}?${updateMask}`,
      {
        method: "PATCH",
        body: JSON.stringify({ fields: firestoreFields(changedFields) }),
      },
      true,
    );
  } else {
    await firestoreRequest(
      `products?documentId=${encodeURIComponent(id)}`,
      { method: "POST", body },
      true,
    );
  }
}

async function deleteProduct(product) {
  const token = await getIdToken();
  if (!token) throw new Error("Please sign in again.");
  const path = product.documentName.split("/").map(encodeURIComponent).join("/");
  await responseJson(
    await fetch(`${DB_BASE}/${path}`, {
      method: "DELETE",
      headers: { Authorization: `Bearer ${token}` },
    }),
  );
}

let authSession = readSession();
let activeAdmin = false;
let orders = [];
let products = [];
let editingProductId = null;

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
    throw new Error(`${message.replaceAll("_", " ").toLowerCase()} (HTTP ${response.status})`);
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
        key === "createdAt" && typeof item === "string"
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
  rememberOrder(id);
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
    payment = document.createElement("button");
    payment.type = "button";
    payment.id = "upi-payment-link";
    payment.className =
      "btn-gold w-full py-3 rounded-xl text-xs uppercase tracking-wider flex items-center justify-center";
    box.insertBefore(payment, box.querySelector(".js-ig-link"));
  }
  document.getElementById("upi-manual-note")?.remove();
  document.getElementById("upi-qr")?.remove();
  document.getElementById("upi-app-link")?.remove();
  document.getElementById("upi-qr-toggle")?.remove();
  payment.hidden = !(order.price > 0);
  payment.style.display = order.price > 0 ? "" : "none";
  if (!(order.price > 0)) return;

  payment.textContent = "Copy UPI ID";
  payment.onclick = async () => {
    try {
      await navigator.clipboard.writeText(UPI_ID);
      payment.textContent = "UPI ID copied";
    } catch {
      payment.textContent = "Copy not available. Type the UPI ID shown below";
    }
  };
  const note = document.createElement("p");
  note.id = "upi-manual-note";
  note.className = "text-xs text-parchment/80";
  note.style.userSelect = "text";
  note.textContent =
    `Pay ₹${order.price} using the UPI app button, the QR code (enter the amount), or UPI ID ${UPI_ID}. ` +
    "Then send the transaction ID (UTR) on Instagram DM for confirmation. If the app button fails, use the QR code or UPI ID.";
  box.insertBefore(note, box.querySelector(".js-ig-link"));

  const qr = document.createElement("img");
  qr.id = "upi-qr";
  qr.src = "./upi-qr.jpg";
  qr.alt = `UPI payment QR code for ${UPI_ID}`;
  qr.className = "mx-auto w-full max-w-[260px] rounded-xl bg-white p-2";
  qr.style.display = "none";
  box.insertBefore(qr, payment);

  const appLink = document.createElement("a");
  appLink.id = "upi-app-link";
  appLink.href = upiPaymentUrl(order);
  appLink.textContent = `Pay ₹${order.price} with UPI app`;
  appLink.className = "btn-gold w-full py-3 rounded-xl text-xs uppercase tracking-wider flex items-center justify-center";
  box.insertBefore(appLink, qr);

  const qrToggle = document.createElement("button");
  qrToggle.type = "button";
  qrToggle.id = "upi-qr-toggle";
  qrToggle.textContent = "Pay with QR code";
  qrToggle.className = appLink.className;
  qrToggle.onclick = () => { qr.style.display = qr.style.display ? "" : "none"; };
  box.insertBefore(qrToggle, qr);
}

function buildAdminUi() {
  const modal = document.createElement("div");
  modal.id = "firebase-admin-modal";
  modal.className =
    "fixed inset-0 z-[120] hidden items-center justify-center bg-black/90 p-4";
  modal.innerHTML = `
    <section class="w-full max-w-3xl max-h-[90vh] overflow-y-auto rounded-3xl border border-gold/40 bg-espresso p-6 text-ivory shadow-2xl">
      <header class="mb-5 flex items-center justify-between">
        <div><p class="text-xs uppercase tracking-widest text-gold">Secure store admin</p><h2 class="font-serif text-2xl">Manage Store</h2></div>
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
        <div id="firebase-admin-setup" class="mb-4 hidden whitespace-pre-line rounded-xl border border-amber-400/40 bg-amber-950/30 p-4 text-sm text-amber-100"></div>
        <div id="firebase-admin-tabs" class="mb-4 flex gap-2">
          <button type="button" data-admin-tab="products" class="rounded-lg border border-gold/50 px-3 py-2 text-sm">Products</button>
          <button type="button" data-admin-tab="orders" class="rounded-lg border border-white/20 px-3 py-2 text-sm">Orders</button>
        </div>
        <section id="firebase-admin-products">
          <form id="firebase-product-form" class="mb-5 grid gap-3 rounded-xl border border-white/15 bg-obsidian p-4 sm:grid-cols-2">
            <h3 id="firebase-product-form-title" class="font-medium sm:col-span-2">Add product</h3>
            <input name="title" required maxlength="160" placeholder="Product name" class="rounded-lg border border-white/15 bg-espresso px-3 py-2">
            <input name="price" required type="number" min="0" max="10000000" step="1" placeholder="Price (₹)" class="rounded-lg border border-white/15 bg-espresso px-3 py-2">
            <select name="category" required class="rounded-lg border border-white/15 bg-espresso px-3 py-2">
              <option>Sketches</option><option>Paintings</option><option>Portraits</option><option>Mandalas</option><option>Watercolors</option><option>Digital Art</option>
            </select>
            <select name="status" required class="rounded-lg border border-white/15 bg-espresso px-3 py-2">
              <option>Available</option><option>Sold</option>
            </select>
            <input name="size" required maxlength="100" placeholder="Size (e.g. A3)" class="rounded-lg border border-white/15 bg-espresso px-3 py-2">
            <input name="medium" required maxlength="120" placeholder="Medium (e.g. Graphite on paper)" class="rounded-lg border border-white/15 bg-espresso px-3 py-2">
            <label class="flex cursor-pointer items-center justify-center rounded-lg border border-gold/40 px-3 py-3 text-sm text-goldlight hover:bg-gold/10">
              Choose image from this device / PC
              <input name="imageFile" type="file" accept="image/*" class="sr-only">
            </label>
            <input name="image" maxlength="600000" placeholder="Or paste an image URL (https://...)" class="rounded-lg border border-white/15 bg-espresso px-3 py-2">
            <p class="text-xs text-parchment/70 sm:col-span-2">Copy an image, click the image URL box, then press Ctrl+V (or use Choose image). Images are resized and compressed before saving.</p>
            <img id="firebase-product-image-preview" alt="Product image preview" class="hidden max-h-52 w-auto max-w-full rounded-lg border border-white/10 object-contain sm:col-span-2">
            <div class="flex gap-2 sm:col-span-2">
              <button type="submit" class="btn-gold rounded-lg px-4 py-2">Save product</button>
              <button id="firebase-product-cancel" type="button" class="hidden rounded-lg border border-white/20 px-4 py-2">Cancel edit</button>
            </div>
          </form>
          <div class="mb-3 flex items-center justify-between gap-3">
            <h3 class="font-medium">Products</h3>
            <button id="firebase-products-refresh" class="rounded-lg border border-white/20 px-3 py-2 text-sm" type="button">Refresh products</button>
          </div>
          <div id="firebase-admin-products-list" class="space-y-3"></div>
        </section>
        <section id="firebase-admin-orders-section" class="hidden">
        <div class="mb-3 flex items-center justify-between gap-3">
          <p id="firebase-admin-account" class="text-xs text-parchment/70"></p>
          <button id="firebase-admin-refresh" class="rounded-lg border border-white/20 px-3 py-2 text-sm" type="button">Refresh orders</button>
        </div>
        <div id="firebase-admin-orders" class="space-y-3"></div>
        </section>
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

function updateProductImagePreview(image) {
  const preview = adminModal.querySelector("#firebase-product-image-preview");
  if (!image) {
    preview.removeAttribute("src");
    preview.classList.add("hidden");
    return;
  }
  preview.src = image;
  preview.classList.remove("hidden");
}

async function prepareProductImage(file) {
  if (!file.type.startsWith("image/")) {
    throw new Error("Choose an image file.");
  }
  if (file.size > 20 * 1024 * 1024) {
    throw new Error("Choose an image smaller than 20 MB.");
  }

  const objectUrl = URL.createObjectURL(file);
  try {
    const image = new Image();
    image.src = objectUrl;
    await image.decode();

    const canvas = document.createElement("canvas");
    const context = canvas.getContext("2d");
    if (!context) throw new Error("This browser cannot process the image.");

    let scale = Math.min(1, 1600 / Math.max(image.naturalWidth, image.naturalHeight));
    for (let attempt = 0; attempt < 12; attempt++) {
      canvas.width = Math.max(1, Math.round(image.naturalWidth * scale));
      canvas.height = Math.max(1, Math.round(image.naturalHeight * scale));
      context.clearRect(0, 0, canvas.width, canvas.height);
      context.drawImage(image, 0, 0, canvas.width, canvas.height);

      for (const quality of [0.82, 0.7, 0.58, 0.46]) {
        const dataUrl = canvas.toDataURL("image/jpeg", quality);
        if (dataUrl.length <= 500_000) return dataUrl;
      }
      scale *= 0.78;
    }
    throw new Error("This image could not be compressed enough. Try a smaller image.");
  } finally {
    URL.revokeObjectURL(objectUrl);
  }
}

async function useProductImageFile(file) {
  try {
    const dataUrl = await prepareProductImage(file);
    const form = adminModal.querySelector("#firebase-product-form");
    form.elements.image.value = dataUrl;
    updateProductImagePreview(dataUrl);
    setMessage(adminMessage, "Image ready. Save the product to publish it.");
  } catch (error) {
    setMessage(adminMessage, `Could not use image: ${error.message}`, true);
  }
}

adminModal.querySelector("#firebase-product-form").elements.imageFile.addEventListener(
  "change",
  (event) => {
    const [file] = event.currentTarget.files;
    if (file) void useProductImageFile(file);
  },
);
adminModal.querySelector("#firebase-product-form").elements.image.addEventListener(
  "paste",
  (event) => {
    const imageItem = Array.from(event.clipboardData?.items || [])
      .find((item) => item.type.startsWith("image/"));
    const file = imageItem?.getAsFile();
    if (!file) return;
    event.preventDefault();
    void useProductImageFile(file);
  },
);

adminModal.querySelector("#firebase-products-refresh").addEventListener("click", () => {
  void loadProducts().catch((error) =>
    setMessage(adminMessage, `Could not load products: ${error.message}`, true),
  );
});
adminModal.querySelector("#firebase-product-cancel").addEventListener("click", () => {
  editingProductId = null;
  const form = adminModal.querySelector("#firebase-product-form");
  form.reset();
  updateProductImagePreview("");
  adminModal.querySelector("#firebase-product-form-title").textContent = "Add product";
  adminModal.querySelector("#firebase-product-cancel").classList.add("hidden");
});
adminModal.querySelector("#firebase-admin-tabs").addEventListener("click", (event) => {
  const button = event.target.closest("[data-admin-tab]");
  if (!button) return;
  const showProducts = button.dataset.adminTab === "products";
  adminModal.querySelector("#firebase-admin-products").classList.toggle("hidden", !showProducts);
  adminModal.querySelector("#firebase-admin-orders-section").classList.toggle("hidden", showProducts);
});
adminModal.querySelector("#firebase-product-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  const submit = form.querySelector('button[type="submit"]');
  const image = form.elements.image.value.trim();
  if (!image) {
    setMessage(adminMessage, "Choose an image from your device, paste one, or enter an image URL.", true);
    return;
  }
  const isImageData = /^data:image\/(?:jpeg|png|webp);base64,[A-Za-z0-9+/]+={0,2}$/.test(image);
  let isHttpsImage = false;
  try {
    const url = new URL(image);
    isHttpsImage = url.protocol === "https:" && !/["'<>]/.test(image);
  } catch {
    isHttpsImage = false;
  }
  if (!isHttpsImage && !isImageData) {
    setMessage(adminMessage, "Use an HTTPS image link or an existing artwork image.", true);
    return;
  }
  if (isImageData && image.length > 600_000) {
    setMessage(adminMessage, "That image is too large for Firestore. Use a smaller image or HTTPS image link.", true);
    return;
  }
  const textValues = [
    form.elements.title.value,
    form.elements.size.value,
    form.elements.medium.value,
  ];
  if (textValues.some((value) => /[<>"]/.test(value))) {
    setMessage(adminMessage, "Product name, size, and medium cannot contain <, >, or double quotes.", true);
    return;
  }
  submit.disabled = true;
  try {
    const existing = products.find((item) => item.id === editingProductId);
    const product = {
      id: editingProductId || `product-${makeOrderId()}`,
      title: form.elements.title.value.trim(),
      price: Number(form.elements.price.value),
      category: form.elements.category.value,
      status: form.elements.status.value,
      size: form.elements.size.value.trim(),
      medium: form.elements.medium.value.trim(),
      image,
      createdAt: existing?.createdAt || Date.now(),
    };
    await saveProduct(product);
    editingProductId = null;
    form.reset();
    updateProductImagePreview("");
    adminModal.querySelector("#firebase-product-form-title").textContent = "Add product";
    adminModal.querySelector("#firebase-product-cancel").classList.add("hidden");
    await loadProducts();
    setMessage(adminMessage, "Product saved and shared with the storefront.");
  } catch (error) {
    setMessage(adminMessage, `Could not save product: ${error.message}`, true);
  } finally {
    submit.disabled = false;
  }
});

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
        `ONE-TIME OWNER SETUP\n1. Firebase Console → Firestore Database → Data → Start collection.\n2. Collection ID: admins\n3. Document ID: ${uid}\n4. Add field: enabled · type Boolean · value true\n5. Save, sign in again, then press Refresh products.\nOnly make this document for your own owner account.`;
      loginForm.classList.remove("hidden");
      adminContent.classList.remove("hidden");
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
    await loadProducts();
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
    return { ...values, documentName: document.name.split("/documents/")[1] };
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

void loadProducts().catch((error) => {
  console.warn("Shared product catalog is unavailable; keeping the bundled catalog.", error);
});

// My Orders: order IDs stay in this browser; details and status come from the database.
function myOrderIds() {
  try { return JSON.parse(localStorage.getItem("harshora_my_orders")) || []; } catch { return []; }
}

function rememberOrder(id) {
  try { localStorage.setItem("harshora_my_orders", JSON.stringify([id, ...myOrderIds()].slice(0, 30))); } catch {}
}

function el(tag, text, style) {
  const node = document.createElement(tag);
  if (text) node.textContent = text;
  if (style) node.style.cssText = style;
  return node;
}

const STEPS = [
  ["Pending", "Order placed (store confirmation pending)"],
  ["Confirmed", "Order confirmed, preparing for delivery"],
  ["Shipped", "Dispatched"],
  ["Delivered", "Delivered"],
];

function orderCard(order) {
  const card = el("article", "", "border:1px solid #6b5836;border-radius:14px;padding:14px;margin-top:12px");
  card.append(
    el("strong", `${order.itemTitle} (₹${Number(order.price || 0).toLocaleString("en-IN")})`),
    el("div", `Order ID: ${order.orderId}`, "font-size:12px;opacity:.7;word-break:break-all"),
    el("div", `${new Date(order.createdAt).toLocaleDateString("en-IN")}, ${order.address || ""}`, "font-size:12px;opacity:.7"),
  );
  if (order.status === "Cancelled") {
    card.append(el("p", "Order cancelled", "color:#ff9b9b;margin:10px 0 0"));
    return card;
  }
  const reached = STEPS.findIndex(([key]) => key === order.status);
  STEPS.forEach(([, label], index) => {
    const done = index <= reached;
    card.append(el("div", `${done ? "●" : "○"} ${label}`, `margin-top:8px;color:${done ? "#6fe3a1" : "#9b9185"}`));
  });
  return card;
}

const myModal = el("div", "", "position:fixed;inset:0;z-index:130;display:none;overflow:auto;background:#17110d;color:#f4ead8;padding:20px");
const myBox = el("div", "", "max-width:480px;margin:auto");
const myList = el("div");
const myClose = el("button", "Close", "float:right;border:1px solid #6b5836;border-radius:10px;padding:8px 14px");
myClose.type = "button";
myClose.onclick = () => { myModal.style.display = "none"; };
myBox.append(myClose, el("h2", "My Orders", "font-size:24px"), myList);
myModal.append(myBox);

async function openMyOrders() {
  myModal.style.display = "block";
  const ids = myOrderIds();
  myList.replaceChildren(el("p", ids.length ? "Loading your orders…" : "No orders yet. Orders placed on this device will appear here."));
  if (!ids.length) return;
  const results = await Promise.allSettled(ids.map((id) => firestoreRequest(`orders/${encodeURIComponent(id)}`)));
  const cards = results.filter((r) => r.status === "fulfilled").map((r) => orderCard(fromFirestoreFields(r.value.fields || {})));
  if (cards.length < ids.length) cards.push(el("p", "Some orders could not be loaded. Close and open again."));
  myList.replaceChildren(...cards);
}

const myButton = el("button", "My Orders", "position:fixed;left:16px;bottom:16px;z-index:110;background:#d4a94f;color:#1c130b;font-weight:600;border-radius:999px;padding:12px 18px");
myButton.type = "button";
myButton.onclick = openMyOrders;
document.body.append(myButton, myModal);

// Damage policy: shown near the end of the page and in the order success box.
const DAMAGE_POLICY = "Parcel kholte waqt video banaiye. Damage ho to 24 ghante ke andar video ke saath Instagram DM karein. Jaanch ke baad replacement ya refund diya jayega.";
const policySection = el("section", "", "margin:24px auto 90px;max-width:640px;padding:16px;border:1px solid #6b5836;border-radius:14px;text-align:center;color:#f4ead8");
policySection.append(el("h2", "Damage Parcel Policy", "font-size:22px;margin-bottom:8px"), el("p", DAMAGE_POLICY));
(document.querySelector("footer") || myButton).before(policySection);
document.getElementById("order-success-box")?.append(el("p", DAMAGE_POLICY, "font-size:12px;margin-top:12px;opacity:.8"));
