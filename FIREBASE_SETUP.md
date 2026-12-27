# Firebase setup for HARSHORA MARKET

The Firebase web API key in `firebase-integration.js` identifies the project; it is not an admin credential. Never publish a service-account JSON file, private key, password, or one-time code.

## One-time Firebase Console setup

1. In Firebase Console, open project `harshora-market`. Under **Authentication → Sign-in method**, enable **Email/Password**.
2. Under **Authentication → Settings → Authorized domains**, add `harsh2027-maker.github.io` if it is not already listed.
3. Under **Authentication → Users**, add the store owner's email and a strong password. Do not share the password with the app or put it in this repository.
4. Under **Firestore Database**, create the `(default)` database if it does not exist. Deploy the rules in `firestore.rules` using **Firestore → Rules → Publish**. Keep the database in production mode; do not use open test-mode rules.
5. Open the website's **Manage Store**, sign in with the owner account, and copy the UID shown in the one-time setup message.
6. In **Firestore → Data**, create collection `admins`; add a document whose document ID is exactly that UID. Add field `enabled`, type **boolean**, value `true`.
7. Return to **Manage Store** and select **Refresh orders**. Only this authenticated owner document can list orders or mark a UPI payment verified.

The rules let unauthenticated customers create bounded order requests but never read them. Keep owner account access private. If Firebase asks for a paid billing upgrade, stop; do not enable billing to use this setup.

## Checkout behavior

Artwork checkout records an order with payment status `unverified` and opens a UPI payment intent for `poonam9650@naviaxis`. UPI transfers are not confirmed by the app. Check the payment in your UPI/bank app and mark it verified in the store dashboard before fulfilling the order. Custom artwork requests do not collect payment until the owner confirms a quote.

Customer details (name, phone, Instagram ID, address, and custom-request notes) are stored in Firestore and visible to the authorized owner. See `privacy.html`.

## Android app distribution

The included GitHub Actions workflow creates a debug APK for testing. A public Play Store release needs a release-signed Android App Bundle, a securely managed signing key, a completed Play Console developer account, a privacy-policy URL, and an accurate Data safety declaration. Do not upload the debug APK as a Play Store release.
