# Firebase setup for HARSHORA MARKET

The Firebase web API key in `firebase-integration.js` identifies the project; it is not an admin credential. Never publish a service-account JSON file, private key, password, or one-time code.

## One-time Firebase Console setup

1. In Firebase Console, open project `harshora-market`. Under **Authentication → Sign-in method**, enable **Email/Password**.
2. Under **Authentication → Settings → Authorized domains**, add `harsh2027-maker.github.io` if it is not already listed.
3. Under **Authentication → Users**, add the store owner's email and a strong password. Do not share the password with the app or put it in this repository.
4. Under **Firestore Database**, create the `(default)` database if it does not exist. Deploy the rules in `firestore.rules` using **Firestore → Rules → Publish**. Keep the database in production mode; do not use open test-mode rules.
5. Open the website's **Manage Store**, sign in with the owner account, and copy the UID shown in the one-time setup message.
6. In **Firestore → Data**, select **Start collection**. Enter `admins` as the collection ID. Use the UID as the document ID. Add field `enabled`, type **boolean**, value `true`, and save.
7. Sign in again. In the website's **Manage Store**, select **Refresh products**; the first website owner login imports its five bundled starter artworks. The Android app's **Manage Store** screen can also add, edit, and delete products; new products appear to every visitor. The Orders view lists customer orders and lets the owner update order/payment status.

The rules let unauthenticated customers create bounded order requests but never read them. Keep owner account access private. If Firebase asks for a paid billing upgrade, stop; do not enable billing to use this setup.

## Checkout behavior

Artwork checkout records an order with payment status `unverified` and opens a UPI payment intent for `poonam9650@naviaxis`. UPI transfers are not confirmed by the app. Check the payment in your UPI/bank app and mark it verified in the store dashboard before fulfilling the order. Custom artwork requests from the website do not collect payment until the owner confirms a quote. In the Android app, the displayed A4/A3/canvas reference prices are used when the customer submits a custom order; the owner still verifies any UPI payment manually.

Customer details (name, phone, Instagram ID, address, and custom-request notes) are stored in Firestore and visible to the authorized owner. Product data is public to the storefront; only the owner can add, edit, or delete it. See `privacy.html`.

## Android app distribution

The native Android app's GitHub Actions workflow creates a debug APK for testing and direct sharing. The signed release workflow requires a private upload key configured as GitHub Actions secrets and `BUILD_RELEASE=true`. A public Play Store release also needs a completed Play Console developer account, a privacy-policy URL, store listing assets, and accurate Data safety/content-rating declarations. Approval is not guaranteed, and Play Protect warnings for sideloaded APKs cannot be guaranteed away.
