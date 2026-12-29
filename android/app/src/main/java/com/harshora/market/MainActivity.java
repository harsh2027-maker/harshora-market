package com.harshora.market;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int INK = Color.rgb(12, 11, 9);
    private static final int PANEL = Color.rgb(28, 24, 18);
    private static final int GOLD = Color.rgb(210, 169, 91);
    private static final int CREAM = Color.rgb(248, 239, 220);
    private static final String INSTAGRAM = "https://instagram.com/icey_4_you";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private FirebaseStore store;
    private final List<FirebaseStore.Product> products = new ArrayList<>();

    private LinearLayout root;
    private LinearLayout content;
    private TextView message;
    private FirebaseStore.AuthSession session;
    private boolean owner;
    private String currentScreen = "";

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(INK);
        getWindow().setNavigationBarColor(INK);
        getWindow().getDecorView().setSystemUiVisibility(0);
        store = new FirebaseStore(this);
        session = store.getSession();
        showHome();
        loadProducts();
        if (state == null) showSplash();
    }

    @Override
    protected void onDestroy() {
        executor.shutdown();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (!"Original art, made personal".equals(currentScreen)) {
            showHome();
            return;
        }
        super.onBackPressed();
    }

    private void beginScreen(String title, String subtitle) {
        currentScreen = title;
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(INK);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(20), dp(14), dp(20), dp(16));
        header.setBackgroundColor(INK);
        if (!"Original art, made personal".equals(title)) {
            Button home = new Button(this);
            home.setText("← Home");
            home.setTextColor(GOLD);
            home.setAllCaps(false);
            home.setBackgroundColor(Color.TRANSPARENT);
            home.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            home.setOnClickListener(v -> showHome());
            header.addView(home);
        }
        TextView brand = text("HARSHORA MARKET", 12, GOLD);
        brand.setLetterSpacing(0.15f);
        header.addView(brand);
        // Owner login is hidden: long-press the store name to open it.
        brand.setOnLongClickListener(v -> {
            showAdminLogin();
            return true;
        });
        TextView heading = text(title, 24, CREAM);
        heading.setTypeface(Typeface.SERIF, Typeface.BOLD);
        header.addView(heading);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView desc = text(subtitle, 13, Color.LTGRAY);
            desc.setPadding(0, dp(4), 0, 0);
            header.addView(desc);
        }
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(8), dp(18), dp(24));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        message = text("", 13, GOLD);
        message.setPadding(dp(20), dp(6), dp(20), dp(6));
        root.addView(message);
        setContentView(root);
    }

    private void showHome() {
        beginScreen("Original art, made personal", "Handmade art • custom commissions • learn and create");
        TextView intro = text(
                "Discover one-of-a-kind artwork, request a custom portrait, or explore creative services. Browse the store and contact the artist directly.",
                16, CREAM);
        intro.setPadding(dp(18), dp(20), dp(18), dp(20));
        intro.setBackgroundColor(PANEL);
        content.addView(intro);

        content.addView(text("Damage policy: Parcel kholte waqt video banaiye. Damage ho to 24 ghante ke andar video ke saath Instagram DM karein. Jaanch ke baad replacement ya refund diya jayega.", 13, GOLD));

        addButton("Browse Art Gallery", this::showStore);
        addButton("My Orders", this::showMyOrders);
        addButton("Request Custom Art", this::showCustomArt);
        addButton("Explore Courses", this::showCourses);
        addButton("Video Editing Service", this::showEditing);
        addButton("Free Gift", this::showGift);
        addButton("Help, FAQ & Contact", this::showHelp);
        addButton("About HARSHORA MARKET", this::showAbout);

        TextView note = text("A native Android experience. Orders are saved securely to the store database. UPI payments require manual confirmation by the owner.", 12, Color.LTGRAY);
        note.setPadding(dp(4), dp(14), dp(4), dp(18));
        content.addView(note);
    }

    private void showMyOrders() {
        beginScreen("My Orders", "Orders placed from this phone.");
        String saved = getSharedPreferences("my_orders", MODE_PRIVATE).getString("ids", "");
        if (saved.isEmpty()) {
            content.addView(text("No orders yet.", 15, CREAM));
            return;
        }
        addButton("Refresh", this::showMyOrders);
        LinearLayout list = content;
        runNetwork("Loading your orders…", () -> {
            List<FirebaseStore.StoreOrder> found = new ArrayList<>();
            for (String id : saved.split(",")) found.add(store.getOrder(id));
            return found;
        }, found -> {
            if (list != content) return;
            for (FirebaseStore.StoreOrder order : found) {
                LinearLayout card = card();
                card.addView(text(order.title + " · " + formatPrice(order.price), 16, CREAM));
                card.addView(text("Order ID: " + order.id, 11, Color.LTGRAY));
                if ("Cancelled".equals(order.status)) {
                    card.addView(text("Order cancelled", 14, Color.LTGRAY));
                } else {
                    String[] keys = {"Pending", "Confirmed", "Shipped", "Delivered"};
                    String[] labels = {"Order placed", "Order confirmed", "Dispatched", "Delivered"};
                    int reached = java.util.Arrays.asList(keys).indexOf(order.status);
                    for (int i = 0; i < keys.length; i++) {
                        card.addView(text((i <= reached ? "● " : "○ ") + labels[i], 14,
                                i <= reached ? GOLD : Color.GRAY));
                    }
                }
                list.addView(card);
            }
        });
    }

    private void showStore() {
        beginScreen("Art Gallery & Store", "Browse original artwork currently in the shared catalog.");
        LinearLayout actions = row();
        addButton(actions, "Refresh", this::loadProducts);
        content.addView(actions);
        if (products.isEmpty()) {
            content.addView(text("Loading artwork… If the catalog stays empty, the owner can add products from Manage Store.", 14, Color.LTGRAY));
            loadProducts();
            return;
        }
        for (FirebaseStore.Product product : products) addProductCard(product);
    }

    private void addProductCard(FirebaseStore.Product product) {
        LinearLayout card = card();
        if (product.image != null && !product.image.isEmpty()) {
            ImageView image = new ImageView(this);
            image.setAdjustViewBounds(true);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundColor(INK);
            card.addView(image, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(190)));
            String imageUrl = product.image;
            executor.execute(() -> {
                byte[] bytes = FirebaseStore.imageBytes(imageUrl);
                if (bytes != null) mainHandler.post(() -> {
                    if (!isFinishing()) image.setImageBitmap(
                            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length));
                });
            });
        }
        TextView title = text(product.title, 19, CREAM);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        title.setPadding(0, dp(3), 0, dp(5));
        card.addView(title);
        card.addView(text(product.category + " • " + product.size, 12, GOLD));
        card.addView(text(product.medium, 13, Color.LTGRAY));
        TextView price = text(formatPrice(product.price), 19, GOLD);
        price.setPadding(0, dp(10), 0, dp(8));
        card.addView(price);
        card.addView(text(product.status, 12, product.status.equalsIgnoreCase("Sold")
                ? Color.rgb(255, 130, 120) : Color.rgb(130, 220, 160)));
        Button buy = button(product.status.equalsIgnoreCase("Sold") ? "Sold Out" : "Order this artwork");
        buy.setEnabled(!product.status.equalsIgnoreCase("Sold"));
        buy.setOnClickListener(v -> showArtworkOrder(product));
        card.addView(buy);
        content.addView(card);
    }

    private void showArtworkOrder(FirebaseStore.Product product) {
        LinearLayout fields = formLayout();
        EditText name = field(fields, "Your name", InputType.TYPE_CLASS_TEXT);
        EditText phone = field(fields, "Phone number", InputType.TYPE_CLASS_PHONE);
        EditText instagram = field(fields, "Instagram ID", InputType.TYPE_CLASS_TEXT);
        EditText address = field(fields, "Delivery address", InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this)
                .setTitle("Order " + product.title)
                .setView(wrapForm(fields))
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save order", (dialog, which) -> submitOrder(
                        "artwork",
                        product.title,
                        product.price,
                        value(name),
                        value(phone),
                        value(instagram),
                        value(address),
                        "Artwork order from Android app"))
                .show();
    }

    private void showCustomArt() {
        beginScreen("Custom Drawings & Commissions", "Tell us what you would like made. Final details are confirmed personally.");
        addPriceCard("A4 Size (8.3 × 11.7 in)", "Single portrait / minimal sketch", 699);
        addPriceCard("A3 Size (11.7 × 16.5 in)", "Detailed couple / charcoal portrait", 999);
        addPriceCard("Canvas Painting (16 × 20 in)", "Acrylic impasto or watercolor", 1999);
        content.addView(text("Final quote may vary with detailing, framing and number of subjects. Payment is not confirmed automatically.", 12, Color.LTGRAY));
        addButton("Request a Custom Piece", () -> showCustomOrder());
    }

    private void addPriceCard(String title, String desc, int price) {
        LinearLayout card = card();
        TextView heading = text(title, 17, CREAM);
        heading.setTypeface(Typeface.SERIF, Typeface.BOLD);
        card.addView(heading);
        card.addView(text(desc, 13, Color.LTGRAY));
        card.addView(text(formatPrice(price), 18, GOLD));
        content.addView(card);
    }

    private void showCustomOrder() {
        LinearLayout fields = formLayout();
        EditText name = field(fields, "Your name", InputType.TYPE_CLASS_TEXT);
        EditText phone = field(fields, "Phone number", InputType.TYPE_CLASS_PHONE);
        EditText instagram = field(fields, "Instagram ID", InputType.TYPE_CLASS_TEXT);
        Spinner style = spinner(fields, new String[] {
                "A4 Graphite Portrait — ₹699",
                "A3 Charcoal Couple Portrait — ₹999",
                "16×20 in Acrylic Canvas Painting — ₹1,999",
                "Sacred Ink & Gold Mandala",
                "A3 Transparent Watercolor",
                "Wildlife Charcoal Sketch"
        });
        EditText address = field(fields, "Delivery address", InputType.TYPE_CLASS_TEXT);
        EditText idea = field(fields, "Describe your idea / budget", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        idea.setMinLines(3);
        new AlertDialog.Builder(this)
                .setTitle("Custom art request")
                .setView(wrapForm(fields))
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save request", (dialog, which) -> {
                    String selected = String.valueOf(style.getSelectedItem());
                    int amount = selected.startsWith("A4") ? 699 : selected.startsWith("A3") ? 999
                            : selected.startsWith("16×20") ? 1999 : 0;
                    submitOrder("custom", selected, amount, value(name), value(phone),
                            value(instagram), value(address), value(idea));
                })
                .show();
    }

    private void showCourses() {
        beginScreen("Courses & Learning", "Learn drawing techniques and explore creative lessons.");
        content.addView(text("Free YouTube courses. Choose a topic and language; videos need an internet connection and open in YouTube.", 15, CREAM));
        String[] channels = {
                "Video editing and design (Hindi/Urdu) · GFXMentor",
                "Premiere Pro (Hindi) · CONTROL Z",
                "Coding and Python (Hindi) · CodeWithHarry",
                "Coding (English) · freeCodeCamp"
        };
        String[] channelUrls = {
                "https://www.youtube.com/gfxmentor",
                "https://www.youtube.com/@controlz98",
                "https://www.youtube.com/@CodeWithHarry",
                "https://www.youtube.com/@freecodecamp"
        };
        for (int i = 0; i < channels.length; i++) {
            final String url = channelUrls[i];
            addButton(channels[i], () -> openUrl(url));
        }
        content.addView(text("Topics", 19, GOLD));
        String[] topics = {
                "Video editing", "Drawing and sketching", "Python programming",
                "Web development", "Spoken English", "Digital marketing",
                "Graphic design", "MS Excel", "Photography", "Stock market basics"
        };
        for (String topic : topics) addButton(topic, () -> chooseCourseLanguage(topic));
        content.addView(text("Courses are provided by their YouTube creators. This app does not collect course payments.", 12, Color.LTGRAY));
    }

    private void chooseCourseLanguage(String topic) {
        new AlertDialog.Builder(this)
                .setTitle(topic)
                .setItems(new String[] {"Hindi", "English"}, (dialog, which) -> {
                    String language = which == 0 ? "Hindi" : "English";
                    String query = Uri.encode(topic + " full course in " + language);
                    openUrl("https://www.youtube.com/results?search_query=" + query);
                })
                .show();
    }

    private void showEditing() {
        beginScreen("Video Editing Service", "Send the project details and the artist will follow up through Instagram.");
        content.addView(text("Share what kind of edit you need, how many clips you have, your deadline and any references. Pricing and availability are confirmed directly.", 15, CREAM));
        addButton("Create editing request", () -> showEditingRequest());
        addButton("Message on Instagram", () -> openUrl(INSTAGRAM));
    }

    private void showEditingRequest() {
        LinearLayout fields = formLayout();
        EditText name = field(fields, "Your name", InputType.TYPE_CLASS_TEXT);
        EditText phone = field(fields, "Phone number", InputType.TYPE_CLASS_PHONE);
        EditText instagram = field(fields, "Instagram ID", InputType.TYPE_CLASS_TEXT);
        EditText kind = field(fields, "Editing type (reel, short, montage...)", InputType.TYPE_CLASS_TEXT);
        EditText clips = field(fields, "Number of videos / clips", InputType.TYPE_CLASS_TEXT);
        EditText details = field(fields, "Details and deadline", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        details.setMinLines(3);
        new AlertDialog.Builder(this)
                .setTitle("Video editing request")
                .setView(wrapForm(fields))
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save request", (dialog, which) -> submitOrder(
                        "custom",
                        value(kind).isEmpty() ? "Video editing request" : value(kind),
                        0,
                        value(name),
                        value(phone),
                        value(instagram),
                        "",
                        "Videos: " + value(clips) + "\n" + value(details)))
                .show();
    }

    private void showGift() {
        beginScreen("Follow & Get a Gift", "Follow the artist on Instagram and send a screenshot by DM.");
        content.addView(text("1. Follow the Instagram account.\n2. Send a follow screenshot in a DM with the word “GIFT”.\n3. The artist will check and share the special gift.", 16, CREAM));
        addButton("Follow on Instagram", () -> openUrl(INSTAGRAM));
    }

    private void showAbout() {
        beginScreen("About HARSHORA MARKET", "Original handmade art and creative services.");
        content.addView(text("HARSHORA MARKET shares original artwork, custom portrait and painting commissions, and creative services. Browse the live catalog, submit a request, or contact the artist directly.", 16, CREAM));
        content.addView(text("Custom art reference prices: A4 ₹699 · A3 ₹999 · Canvas ₹1,999. Final quote and turnaround are confirmed directly with the artist.", 14, GOLD));
        addButton("Visit the live website", () -> openUrl("https://harsh2027-maker.github.io/harshora-market/"));
        addButton("Contact on Instagram", () -> openUrl(INSTAGRAM));
    }

    private void showHelp() {
        beginScreen("Help & Contact", "Quick answers and ways to get in touch.");
        addFaq("How do artwork orders work?", "Submit an order request in the app. The owner will confirm availability, delivery and payment details.");
        addFaq("Is UPI payment automatically verified?", "No. UPI payments are not confirmed automatically. The store owner verifies the payment manually.");
        addFaq("When will my custom artwork be ready?", "Typical turnaround is 4–7 days for sketches and 7–14 days for acrylic canvas pieces. Confirm the timeline with the artist.");
        addFaq("How can I check an order?", "Contact the store owner through Instagram and share your order ID.");
        addButton("Contact on Instagram", () -> openUrl(INSTAGRAM));
        addButton("Open website", () -> openUrl("https://harsh2027-maker.github.io/harshora-market/"));
        addButton("Privacy policy", () -> openUrl("https://harsh2027-maker.github.io/harshora-market/privacy.html"));
        content.addView(text("HARSHORA MARKET\nCustom art • original artwork • creative services", 13, Color.LTGRAY));
    }

    private void addFaq(String question, String answer) {
        LinearLayout card = card();
        TextView q = text(question, 16, GOLD);
        q.setTypeface(null, Typeface.BOLD);
        card.addView(q);
        card.addView(text(answer, 14, CREAM));
        content.addView(card);
    }

    private void showAdminLogin() {
        beginScreen("Owner Sign In", "Only the Firebase owner account enabled in the admins collection can manage the store.");
        FirebaseStore.AuthSession saved = store.getSession();
        if (saved != null) {
            session = saved;
            verifyOwner();
            return;
        }
        EditText email = field(content, "Owner email", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText password = field(content, "Password", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        addButton("Sign in securely", () -> {
            String emailValue = value(email).trim();
            String passwordValue = value(password);
            runNetwork(
                "Signing in…",
                () -> {
                    session = store.signIn(emailValue, passwordValue);
                    boolean enabled = store.isOwner(session);
                    if (!enabled) {
                        store.signOut();
                        session = null;
                        throw new Exception("This account is not enabled as a store owner.");
                    }
                    return true;
                },
                result -> showAdmin());
        });
        content.addView(text("Owner setup: in Firestore create admins/{your Firebase Auth UID} with enabled = true. Never share your owner password.", 12, Color.LTGRAY));
    }

    private void verifyOwner() {
        runNetwork("Checking owner access…", () -> {
            boolean enabled = store.isOwner(session);
            if (!enabled) throw new Exception("This account is not enabled as a store owner.");
            return true;
        }, result -> showAdmin());
    }

    private void showAdmin() {
        owner = true;
        beginScreen("Manage Store", "Signed in as " + (session == null ? "" : session.email));
        LinearLayout actions = row();
        addButton(actions, "Products", this::loadAdminProducts);
        addButton(actions, "Orders", this::loadAdminOrders);
        addButton(actions, "Add product", () -> productEditor(null));
        addButton(actions, "Sign out", () -> {
            store.signOut();
            session = null;
            owner = false;
            showAdminLogin();
        });
        content.addView(actions);
        loadAdminProducts();
    }

    private void loadAdminProducts() {
        if (!owner) return;
        if ("Manage Store".equals(currentScreen) && content.getChildCount() > 1) {
            content.removeViews(1, content.getChildCount() - 1);
        }
        runNetwork("Loading products…", store::getProducts, items -> {
            products.clear();
            products.addAll(items);
            if (content == null) return;
            for (FirebaseStore.Product product : items) {
                LinearLayout card = card();
                card.addView(text(product.title + " · " + formatPrice(product.price), 16, CREAM));
                card.addView(text(product.category + " · " + product.status, 12, Color.LTGRAY));
                LinearLayout controls = row();
                addButton(controls, "Edit", () -> productEditor(product));
                addButton(controls, "Delete", () -> deleteProduct(product));
                card.addView(controls);
                content.addView(card);
            }
            if (items.isEmpty()) content.addView(text("No products in the shared catalog yet.", 14, Color.LTGRAY));
        });
    }

    private void productEditor(FirebaseStore.Product original) {
        LinearLayout fields = formLayout();
        EditText title = field(fields, "Product name", InputType.TYPE_CLASS_TEXT);
        EditText price = field(fields, "Price in rupees", InputType.TYPE_CLASS_NUMBER);
        Spinner category = spinner(fields, new String[] {
                "Sketches", "Paintings", "Portraits", "Mandalas", "Watercolors", "Digital Art"
        });
        EditText size = field(fields, "Size (e.g. A3)", InputType.TYPE_CLASS_TEXT);
        EditText medium = field(fields, "Medium", InputType.TYPE_CLASS_TEXT);
        EditText image = field(fields, "HTTPS image URL or data image", InputType.TYPE_CLASS_TEXT);
        Spinner status = spinner(fields, new String[] {"Available", "Sold"});
        if (original != null) {
            title.setText(original.title);
            price.setText(String.valueOf(original.price));
            int categoryIndex = new ArrayList<>(java.util.Arrays.asList(
                    "Sketches", "Paintings", "Portraits", "Mandalas", "Watercolors", "Digital Art"))
                    .indexOf(original.category);
            if (categoryIndex >= 0) category.setSelection(categoryIndex);
            size.setText(original.size);
            medium.setText(original.medium);
            image.setText(original.image);
            status.setSelection("Sold".equalsIgnoreCase(original.status) ? 1 : 0);
        } else {
            category.setSelection(0);
        }
        new AlertDialog.Builder(this)
                .setTitle(original == null ? "Add product" : "Edit product")
                .setView(wrapForm(fields))
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    FirebaseStore.Product product = original == null ? new FirebaseStore.Product() : original;
                    product.title = value(title).trim();
                    product.price = parsePrice(value(price));
                    product.category = String.valueOf(category.getSelectedItem());
                    product.size = value(size).trim();
                    product.medium = value(medium).trim();
                    product.image = value(image).trim();
                    product.status = String.valueOf(status.getSelectedItem());
                    if (product.title.isEmpty() || product.title.length() > 160
                            || product.category.isEmpty()
                            || product.size.isEmpty() || product.medium.isEmpty()) {
                        toast("Complete the product details and keep the name under 160 characters.");
                        return;
                    }
                    if (product.price < 0 || product.price > 10000000
                            || product.size.length() > 100 || product.medium.length() > 120
                            || product.image.length() > 600000) {
                        toast("Check the price, size, medium and image limits.");
                        return;
                    }
                    runNetwork("Saving product…", () -> store.saveProduct(product, session), saved -> {
                        showAdmin();
                    });
                })
                .show();
    }

    private void deleteProduct(FirebaseStore.Product product) {
        new AlertDialog.Builder(this)
                .setTitle("Delete product?")
                .setMessage(product.title)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> runNetwork(
                        "Deleting product…",
                        () -> {
                            store.deleteProduct(product, session);
                            return store.getProducts();
                        },
                        items -> {
                            products.clear();
                            products.addAll(items);
                            showAdmin();
                        }))
                .show();
    }

    private void loadAdminOrders() {
        if (!owner) return;
        runNetwork("Loading orders…", () -> store.getOrders(session), items -> {
            beginScreen("Customer Orders", "Review requests and manually verify UPI payments.");
            addButton("Back to Manage Store", this::showAdmin);
            if (items.isEmpty()) content.addView(text("No orders found.", 14, Color.LTGRAY));
            for (FirebaseStore.StoreOrder order : items) {
                LinearLayout card = card();
                TextView heading = text(order.title + " · " + formatPrice(order.price), 16, CREAM);
                heading.setTypeface(null, Typeface.BOLD);
                card.addView(heading);
                card.addView(text("ID: " + order.id + "\nType: " + order.type
                        + "\nCustomer: " + order.customerName + "\nPhone: " + order.phone
                + "\nInstagram: " + order.instagram + "\nAddress: " + order.address
                + "\nStatus: " + order.status
                        + "\nPayment: " + order.paymentStatus + "\nNotes: " + order.notes,
                        12, Color.LTGRAY));
                LinearLayout controls = row();
                addButton(controls, "Order status", () -> chooseOrderStatus(order));
                addButton(controls, "Payment status", () -> choosePaymentStatus(order));
                card.addView(controls);
                content.addView(card);
            }
        });
    }

    private void updateOrder(FirebaseStore.StoreOrder order, String status, String payment) {
        runNetwork("Updating order…", () -> {
            store.updateOrder(order, status, payment, session);
            return true;
        }, updated -> loadAdminOrders());
    }

    private void chooseOrderStatus(FirebaseStore.StoreOrder order) {
        String[] statuses = {"Pending", "Confirmed", "Shipped", "Delivered", "Cancelled"};
        new AlertDialog.Builder(this)
                .setTitle("Order status")
                .setItems(statuses, (dialog, which) -> updateOrder(
                        order, statuses[which], order.paymentStatus))
                .show();
    }

    private void choosePaymentStatus(FirebaseStore.StoreOrder order) {
        String[] statuses = {"unverified", "verified", "refunded", "not_required"};
        new AlertDialog.Builder(this)
                .setTitle("Payment status")
                .setItems(statuses, (dialog, which) -> updateOrder(
                        order, order.status, statuses[which]))
                .show();
    }

    private void loadProducts() {
        runNetwork("Loading catalog…", store::getProducts, items -> {
            products.clear();
            products.addAll(items);
            if ("Art Gallery & Store".equals(currentScreen)) showStore();
        });
    }

    private void submitOrder(
            String type, String title, int price, String name, String phone,
            String instagram, String address, String notes) {
        if (name.trim().isEmpty() || phone.trim().isEmpty()) {
            toast("Please enter your name and phone number.");
            return;
        }
        if (title == null || title.trim().isEmpty() || title.length() > 160
                || name.length() > 100 || phone.length() > 30
                || instagram.length() > 100 || address.length() > 1000
                || notes.length() > 2000 || price < 0 || price > 10000000) {
            toast("Some order details are too long or the price is invalid.");
            return;
        }
        runNetwork("Saving your request…", () -> store.createOrder(
                type, title, price, name.trim(), phone.trim(), instagram.trim(),
                address.trim(), notes.trim()), order -> {
            android.content.SharedPreferences prefs = getSharedPreferences("my_orders", MODE_PRIVATE);
            String earlier = prefs.getString("ids", "");
            prefs.edit().putString("ids", earlier.isEmpty() ? order.id : order.id + "," + earlier).apply();
            ImageView qr = null;
            if (price > 0) {
                qr = new ImageView(this);
                qr.setImageResource(R.drawable.upi_qr);
                qr.setAdjustViewBounds(true);
                qr.setMaxHeight(dp(300));
                qr.setContentDescription("UPI payment QR code");
            }
            new AlertDialog.Builder(this)
                    .setTitle("Request saved")
                    .setView(qr)
                    .setMessage("Order ID: " + order.id + "\n"
                            + (price > 0
                            ? "Payment is not confirmed automatically. Pay only after confirming details with the owner. Scan the QR and enter ₹" + price + ", or tap Open UPI."
                            : "The owner will contact you to confirm availability and pricing."))
                    .setNegativeButton("Close", null)
                    .setPositiveButton(price > 0 ? "Open UPI" : "Instagram", (dialog, which) -> {
                        if (price > 0) openUpi(order);
                        else openUrl(INSTAGRAM);
                    })
                    .show();
        });
    }

    private void openUpi(FirebaseStore.StoreOrder order) {
        Uri uri = Uri.parse("upi://pay")
                .buildUpon()
                .appendQueryParameter("pa", FirebaseStore.UPI_ID)
                .appendQueryParameter("pn", "HARSHORA MARKET")
                .appendQueryParameter("am", String.format(Locale.US, "%.2f", (double) order.price))
                .appendQueryParameter("cu", "INR")
                .appendQueryParameter("tn", "Art order " + order.id)
                .build();
        try {
            startActivity(Intent.createChooser(new Intent(Intent.ACTION_VIEW, uri), "Pay with UPI"));
        } catch (ActivityNotFoundException exception) {
            toast("No UPI app found. You can contact the store owner.");
        }
    }

    private interface Work<T> {
        T run() throws Exception;
    }

    private interface Done<T> {
        void accept(T value);
    }

    private <T> void runNetwork(String pending, Work<T> work, Done<T> done) {
        setMessage(pending);
        executor.execute(() -> {
            try {
                T result = work.run();
                mainHandler.post(() -> {
                    if (!isFinishing()) {
                        setMessage("");
                        done.accept(result);
                    }
                });
            } catch (Exception exception) {
                mainHandler.post(() -> {
                    if (!isFinishing()) setMessage("Error: " + exception.getMessage());
                });
            }
        });
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException exception) {
            toast("No app is available to open this link.");
        }
    }

    private void addButton(String label, Runnable action) {
        addButton(content, label, action);
    }

    private void addButton(LinearLayout parent, String label, Runnable action) {
        Button button = button(label);
        button.setOnClickListener(v -> action.run());
        if (parent.getOrientation() == LinearLayout.HORIZONTAL) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            params.setMargins(dp(2), dp(6), dp(2), dp(6));
            button.setLayoutParams(params);
            button.setTextSize(11);
        }
        parent.addView(button);
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(INK);
        button.setAllCaps(false);
        button.setTextSize(14);
        android.graphics.drawable.GradientDrawable gold = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                new int[] {Color.rgb(236, 205, 128), Color.rgb(188, 142, 62)});
        gold.setCornerRadius(dp(14));
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(Color.argb(90, 255, 255, 255)), gold, null));
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setPadding(dp(14), dp(13), dp(14), dp(13));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(7), 0, dp(7));
        button.setLayoutParams(params);
        return button;
    }

    private void showSplash() {
        android.app.Dialog splash = new android.app.Dialog(
                this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        splash.setCancelable(false);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(36), dp(36), dp(36), dp(36));
        box.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {Color.rgb(48, 34, 12), INK, Color.BLACK}));

        TextView name = text("HARSHORA\nMARKET", 40, GOLD);
        name.setTypeface(Typeface.SERIF, Typeface.BOLD);
        name.setGravity(Gravity.CENTER);
        name.setLetterSpacing(0.12f);
        name.setShadowLayer(dp(12), 0, 0, GOLD);
        name.setAlpha(0f);
        name.setScaleX(0.8f);
        name.setScaleY(0.8f);
        box.addView(name);

        TextView tag = text("Haath se bani kala", 14, CREAM);
        tag.setGravity(Gravity.CENTER);
        tag.setPadding(0, dp(10), 0, dp(48));
        box.addView(tag);

        android.widget.ProgressBar bar = new android.widget.ProgressBar(
                this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));
        box.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10)));

        TextView percent = text("Loading… 0%", 12, Color.LTGRAY);
        percent.setGravity(Gravity.CENTER);
        box.addView(percent);

        splash.setContentView(box);
        splash.show();
        name.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(900).start();

        android.animation.ValueAnimator loading = android.animation.ValueAnimator.ofInt(0, 1000);
        loading.setDuration(2500);
        loading.addUpdateListener(animation -> {
            int progress = (Integer) animation.getAnimatedValue();
            bar.setProgress(progress);
            percent.setText("Loading… " + progress / 10 + "%");
        });
        loading.start();
        mainHandler.postDelayed(() -> {
            if (!isFinishing() && !isDestroyed()) splash.dismiss();
        }, 2700);
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(14), dp(15), dp(14));
        android.graphics.drawable.GradientDrawable panel = new android.graphics.drawable.GradientDrawable();
        panel.setColor(PANEL);
        panel.setCornerRadius(dp(16));
        panel.setStroke(dp(1), Color.rgb(96, 76, 40));
        card.setBackground(panel);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(8), 0, dp(8));
        card.setLayoutParams(params);
        return card;
    }

    private LinearLayout formLayout() {
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.setPadding(dp(18), dp(8), dp(18), dp(8));
        return fields;
    }

    private ScrollView wrapForm(LinearLayout fields) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(fields);
        scroll.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(440)));
        return scroll;
    }

    private EditText field(LinearLayout parent, String hint, int inputType) {
        EditText edit = new EditText(this);
        edit.setSingleLine(inputType != (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        edit.setHint(hint);
        edit.setTextColor(CREAM);
        edit.setHintTextColor(Color.LTGRAY);
        edit.setInputType(inputType);
        edit.setTextSize(15);
        edit.setPadding(dp(12), dp(10), dp(12), dp(10));
        edit.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GOLD));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(4), 0, dp(4));
        parent.addView(edit, params);
        return edit;
    }

    private Spinner spinner(LinearLayout parent, String[] choices) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, choices);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        parent.addView(spinner);
        return spinner;
    }

    private TextView text(String value, int size, int color) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setPadding(0, dp(3), 0, dp(3));
        return text;
    }

    private void setMessage(String value) {
        if (message != null) message.setText(value);
    }

    private String value(EditText input) {
        return input.getText().toString();
    }

    private String formatPrice(int amount) {
        return "₹" + String.format(Locale.US, "%,d", amount);
    }

    private int parsePrice(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }
}
