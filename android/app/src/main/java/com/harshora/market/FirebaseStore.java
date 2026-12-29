package com.harshora.market;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.text.SimpleDateFormat;
import java.util.TimeZone;

final class FirebaseStore {
    static final String UPI_ID = "poonam9650@naviaxis";

    private static final String API_KEY = "AIzaSyAU9UViMtIgKetu7u_MFvYs3Zej_cbcgK4";
    private static final String PROJECT_ID = "harshora-market";
    private static final String AUTH_BASE = "https://identitytoolkit.googleapis.com/v1";
    private static final String TOKEN_BASE = "https://securetoken.googleapis.com/v1";
    private static final String DOCUMENTS =
            "https://firestore.googleapis.com/v1/projects/" + PROJECT_ID
                    + "/databases/(default)/documents";
    private static final String PREFS = "harshora_native_auth";

    private final SharedPreferences preferences;

    FirebaseStore(Context context) {
        preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static final class Product {
        String id;
        String title;
        String category;
        int price;
        String size;
        String medium;
        String status;
        String image;
        long createdAt;
        String documentName;
    }

    static final class StoreOrder {
        String id;
        String type;
        String title;
        String customerName;
        String phone;
        String instagram;
        String address;
        String notes;
        int price;
        String status;
        String paymentStatus;
        String createdAt;
        String documentName;
    }

    static final class AuthSession {
        String idToken;
        String refreshToken;
        String uid;
        String email;
        long expiresAt;
    }

    List<Product> getProducts() throws Exception {
        JSONObject response = request(DOCUMENTS + "/products?pageSize=100", "GET", null, null);
        JSONArray documents = response.optJSONArray("documents");
        List<Product> products = new ArrayList<>();
        if (documents == null) return products;

        for (int i = 0; i < documents.length(); i++) {
            JSONObject document = documents.getJSONObject(i);
            JSONObject fields = document.optJSONObject("fields");
            if (fields == null) continue;

            Product product = new Product();
            product.documentName = document.optString("name", "");
            product.id = product.documentName.substring(product.documentName.lastIndexOf('/') + 1);
            product.title = readString(fields, "title", "");
            product.category = readString(fields, "category", "Sketches");
            product.price = readInt(fields, "price", 0);
            product.size = readString(fields, "size", "");
            product.medium = readString(fields, "medium", "");
            product.status = readString(fields, "status", "Available");
            product.image = readString(fields, "image", "");
            product.createdAt = readLong(fields, "createdAt", 0L);
            if (!product.title.isEmpty() && !product.medium.isEmpty()) products.add(product);
        }
        return products;
    }

    AuthSession signIn(String email, String password) throws Exception {
        JSONObject body = new JSONObject();
        body.put("email", email);
        body.put("password", password);
        body.put("returnSecureToken", true);
        JSONObject result = request(
                AUTH_BASE + "/accounts:signInWithPassword?key=" + Uri.encode(API_KEY),
                "POST",
                body,
                null);

        AuthSession session = new AuthSession();
        session.idToken = result.getString("idToken");
        session.refreshToken = result.getString("refreshToken");
        session.uid = result.getString("localId");
        session.email = result.optString("email", email);
        session.expiresAt = System.currentTimeMillis() + result.optLong("expiresIn", 3600) * 1000;
        saveSession(session);
        return session;
    }

    AuthSession getSession() {
        AuthSession session = new AuthSession();
        session.idToken = preferences.getString("idToken", null);
        session.refreshToken = preferences.getString("refreshToken", null);
        session.uid = preferences.getString("uid", null);
        session.email = preferences.getString("email", null);
        session.expiresAt = preferences.getLong("expiresAt", 0);
        return session.refreshToken == null ? null : session;
    }

    void signOut() {
        preferences.edit().clear().apply();
    }

    boolean isOwner(AuthSession session) throws Exception {
        if (session == null) return false;
        String token = getFreshToken(session);
        JSONObject response = request(
                DOCUMENTS + "/admins/" + Uri.encode(session.uid),
                "GET",
                null,
                token);
        JSONObject enabled = response.optJSONObject("fields");
        return enabled != null
                && enabled.optJSONObject("enabled") != null
                && enabled.getJSONObject("enabled").optBoolean("booleanValue", false);
    }

    List<StoreOrder> getOrders(AuthSession session) throws Exception {
        JSONObject response = request(
                DOCUMENTS + "/orders?pageSize=100&orderBy=createdAt%20desc",
                "GET",
                null,
                getFreshToken(session));
        JSONArray documents = response.optJSONArray("documents");
        List<StoreOrder> orders = new ArrayList<>();
        if (documents == null) return orders;

        for (int i = 0; i < documents.length(); i++) {
            JSONObject document = documents.getJSONObject(i);
            JSONObject fields = document.optJSONObject("fields");
            if (fields == null) continue;
            StoreOrder order = new StoreOrder();
            order.documentName = document.optString("name", "");
            order.id = readString(fields, "orderId", "");
            order.type = readString(fields, "type", "artwork");
            order.title = readString(fields, "itemTitle", "Custom request");
            order.customerName = readString(fields, "customerName", "");
            order.phone = readString(fields, "phone", "");
            order.instagram = readString(fields, "instagram", "");
            order.address = readString(fields, "address", "");
            order.notes = readString(fields, "notes", "");
            order.price = readInt(fields, "price", 0);
            order.status = readString(fields, "status", "Pending");
            order.paymentStatus = readString(fields, "paymentStatus", "unverified");
            order.createdAt = readString(fields, "createdAt", "");
            orders.add(order);
        }
        return orders;
    }

    StoreOrder createOrder(
            String type,
            String title,
            int price,
            String customerName,
            String phone,
            String instagram,
            String address,
            String notes) throws Exception {
        String id = "HM-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase(Locale.ROOT);
        JSONObject fields = new JSONObject();
        putString(fields, "orderId", id);
        putString(fields, "type", type);
        putString(fields, "itemTitle", title);
        fields.put("price", integerValue(price));
        putString(fields, "customerName", customerName);
        putString(fields, "phone", phone);
        putString(fields, "instagram", instagram);
        putString(fields, "address", address);
        putString(fields, "notes", notes);
        putString(fields, "status", "Pending");
        putString(fields, "paymentStatus", price > 0 ? "unverified" : "not_required");
        putString(fields, "upiId", price > 0 ? UPI_ID : "");
        JSONObject createdAt = new JSONObject();
        SimpleDateFormat timestamp = new SimpleDateFormat(
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        timestamp.setTimeZone(TimeZone.getTimeZone("UTC"));
        createdAt.put("timestampValue", timestamp.format(new Date()));
        fields.put("createdAt", createdAt);

        JSONObject body = new JSONObject();
        body.put("fields", fields);
        request(
                DOCUMENTS + "/orders?documentId=" + Uri.encode(id),
                "POST",
                body,
                null);

        StoreOrder order = new StoreOrder();
        order.id = id;
        order.title = title;
        order.price = price;
        order.status = "Pending";
        order.paymentStatus = price > 0 ? "unverified" : "not_required";
        return order;
    }

    StoreOrder getOrder(String id) throws Exception {
        JSONObject f = request(DOCUMENTS + "/orders/" + Uri.encode(id), "GET", null, null)
                .getJSONObject("fields");
        StoreOrder order = new StoreOrder();
        order.id = id;
        order.title = str(f, "itemTitle");
        order.status = str(f, "status");
        JSONObject price = f.optJSONObject("price");
        order.price = price == null ? 0 : price.optInt("integerValue");
        return order;
    }

    private static String str(JSONObject fields, String key) {
        JSONObject value = fields.optJSONObject(key);
        return value == null ? "" : value.optString("stringValue");
    }

    Product saveProduct(Product product, AuthSession session) throws Exception {
        if (product.id == null || product.id.isEmpty()) {
            product.id = "product-" + UUID.randomUUID().toString();
        }
        JSONObject fields = productFields(product);
        String token = getFreshToken(session);

        if (product.documentName == null || product.documentName.isEmpty()) {
            JSONObject body = new JSONObject();
            body.put("fields", fields);
            JSONObject saved = request(
                    DOCUMENTS + "/products?documentId=" + Uri.encode(product.id),
                    "POST",
                    body,
                    token);
            product.documentName = saved.optString("name", "");
        } else {
            List<String> masks = new ArrayList<>();
            for (String key : productFieldNames()) {
                masks.add("updateMask.fieldPaths=" + Uri.encode(key));
            }
            String path = encodeDocumentPath(product.documentName);
            JSONObject body = new JSONObject();
            body.put("fields", fields);
            StringBuilder query = new StringBuilder();
            for (String mask : masks) {
                if (query.length() > 0) query.append('&');
                query.append(mask);
            }
            request(DOCUMENTS + "/" + path + "?" + query, "PATCH", body, token);
        }
        return product;
    }

    void deleteProduct(Product product, AuthSession session) throws Exception {
        request(
                DOCUMENTS + "/" + encodeDocumentPath(product.documentName),
                "DELETE",
                null,
                getFreshToken(session));
    }

    void updateOrder(StoreOrder order, String status, String paymentStatus, AuthSession session)
            throws Exception {
        JSONObject fields = new JSONObject();
        putString(fields, "status", status);
        putString(fields, "paymentStatus", paymentStatus);
        JSONObject body = new JSONObject();
        body.put("fields", fields);
        String path = encodeDocumentPath(order.documentName);
        request(
                DOCUMENTS + "/" + path
                        + "?updateMask.fieldPaths=status&updateMask.fieldPaths=paymentStatus",
                "PATCH",
                body,
                getFreshToken(session));
    }

    private JSONObject productFields(Product product) throws Exception {
        JSONObject fields = new JSONObject();
        putString(fields, "title", product.title);
        fields.put("price", integerValue(product.price));
        putString(fields, "category", product.category);
        putString(fields, "status", product.status == null ? "Available" : product.status);
        putString(fields, "size", product.size);
        putString(fields, "medium", product.medium);
        putString(fields, "image", product.image);
        fields.put("createdAt", integerValue(product.createdAt == 0
                ? System.currentTimeMillis()
                : product.createdAt));
        return fields;
    }

    private String getFreshToken(AuthSession session) throws Exception {
        if (session == null || session.refreshToken == null) throw new Exception("Sign in again.");
        if (session.expiresAt > System.currentTimeMillis() + 60_000) return session.idToken;

        String form = "grant_type=refresh_token&refresh_token="
                + Uri.encode(session.refreshToken);
        JSONObject result = requestForm(
                TOKEN_BASE + "/token?key=" + Uri.encode(API_KEY), form);
        session.idToken = result.getString("id_token");
        session.refreshToken = result.getString("refresh_token");
        session.uid = result.getString("user_id");
        session.expiresAt = System.currentTimeMillis() + result.optLong("expires_in", 3600) * 1000;
        saveSession(session);
        return session.idToken;
    }

    private void saveSession(AuthSession session) {
        preferences.edit()
                .putString("idToken", session.idToken)
                .putString("refreshToken", session.refreshToken)
                .putString("uid", session.uid)
                .putString("email", session.email)
                .putLong("expiresAt", session.expiresAt)
                .apply();
    }

    private JSONObject request(String url, String method, JSONObject body, String token)
            throws Exception {
        return request(url, method, body, token, "application/json");
    }

    private JSONObject request(
            String url,
            String method,
            JSONObject body,
            String token,
            String contentType) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(15_000);
        connection.setReadTimeout(20_000);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Content-Type", contentType);
        if (token != null) connection.setRequestProperty("Authorization", "Bearer " + token);

        if (body != null) {
            connection.setDoOutput(true);
            byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(data);
            }
        }

        int status = connection.getResponseCode();
        InputStream input = status >= 200 && status < 300
                ? connection.getInputStream()
                : connection.getErrorStream();
        String responseText = readText(input);
        connection.disconnect();
        if (status < 200 || status >= 300) {
            String message = responseText;
            try {
                JSONObject error = new JSONObject(responseText);
                message = error.optJSONObject("error") != null
                        ? error.getJSONObject("error").optString("message", responseText)
                        : responseText;
            } catch (Exception ignored) {
                // Preserve the server response if it is not JSON.
            }
            throw new Exception(message + " (HTTP " + status + ")");
        }
        return responseText.isEmpty() ? new JSONObject() : new JSONObject(responseText);
    }

    private JSONObject requestForm(String url, String form) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(15_000);
        connection.setReadTimeout(20_000);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        connection.setDoOutput(true);
        try (OutputStream output = connection.getOutputStream()) {
            output.write(form.getBytes(StandardCharsets.UTF_8));
        }
        int status = connection.getResponseCode();
        InputStream input = status >= 200 && status < 300
                ? connection.getInputStream()
                : connection.getErrorStream();
        String responseText = readText(input);
        connection.disconnect();
        if (status < 200 || status >= 300) {
            String errorMessage = responseText;
            try {
                errorMessage = new JSONObject(responseText).optJSONObject("error")
                        .optString("message", responseText);
            } catch (Exception ignored) {
                // Preserve the server response if it is not JSON.
            }
            throw new Exception(errorMessage + " (HTTP " + status + ")");
        }
        return new JSONObject(responseText);
    }

    private static String readText(InputStream input) throws Exception {
        if (input == null) return "";
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) text.append(line);
        }
        return text.toString();
    }

    private static String encodeDocumentPath(String path) {
        String[] parts = path.split("/");
        StringBuilder encoded = new StringBuilder();
        for (String part : parts) {
            if (encoded.length() > 0) encoded.append('/');
            encoded.append(Uri.encode(part));
        }
        return encoded.toString();
    }

    private static String readString(JSONObject fields, String name, String fallback) {
        JSONObject value = fields.optJSONObject(name);
        if (value == null) return fallback;
        if (value.has("stringValue")) return value.optString("stringValue", fallback);
        if (value.has("timestampValue")) return value.optString("timestampValue", fallback);
        if (value.has("integerValue")) return value.optString("integerValue", fallback);
        return fallback;
    }

    private static int readInt(JSONObject fields, String name, int fallback) {
        JSONObject value = fields.optJSONObject(name);
        if (value == null) return fallback;
        try {
            return (int) value.optLong("integerValue", value.optInt("doubleValue", fallback));
        } catch (Exception exception) {
            return fallback;
        }
    }

    private static long readLong(JSONObject fields, String name, long fallback) {
        JSONObject value = fields.optJSONObject(name);
        if (value == null) return fallback;
        return value.optLong("integerValue", fallback);
    }

    private static JSONObject integerValue(long number) throws Exception {
        JSONObject value = new JSONObject();
        value.put("integerValue", String.valueOf(number));
        return value;
    }

    private static void putString(JSONObject fields, String name, String text) throws Exception {
        JSONObject value = new JSONObject();
        value.put("stringValue", text == null ? "" : text);
        fields.put(name, value);
    }

    private static String[] productFieldNames() {
        return new String[] {"title", "price", "category", "status", "size", "medium", "image"};
    }

    static byte[] imageBytes(String image) {
        if (image == null || image.isEmpty()) return null;
        try {
            if (image.startsWith("data:image/")) {
                int comma = image.indexOf(',');
                return comma < 0 ? null : Base64.decode(image.substring(comma + 1), Base64.DEFAULT);
            }
            if (image.startsWith("https://")) {
                HttpURLConnection connection = (HttpURLConnection) new URL(image).openConnection();
                connection.setConnectTimeout(8_000);
                connection.setReadTimeout(10_000);
                if (connection.getResponseCode() < 200 || connection.getResponseCode() >= 300) {
                    connection.disconnect();
                    return null;
                }
                try (InputStream input = connection.getInputStream();
                     ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        output.write(buffer, 0, count);
                        if (output.size() > 2_000_000) break;
                    }
                    return output.toByteArray();
                } finally {
                    connection.disconnect();
                }
            }
        } catch (Exception ignored) {
            return null;
        }
        return null;
    }
}
