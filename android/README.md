# HARSHORA MARKET Android app

This is a native Android app with native screens for the artwork catalog, custom commissions, video-editing requests, YouTube courses, help, and owner store management. Catalog products and customer orders use the HARSHORA MARKET Firebase project. YouTube, Instagram, and the website open in their respective apps or the phone's browser.

Artwork checkout records an order and can open a UPI app for `poonam9650@naviaxis`. Payment is not automatically verified; the store owner must confirm receipt before processing an order. The app does not collect course payments.

## Test build

The `Build Android APK` workflow builds a debug APK on each relevant push. Open the repository's **Actions** tab, select the latest successful run, and download the `harshora-market-debug-apk` artifact. Extract the APK and install it on an Android phone. Android may ask you to allow installation from the browser or file manager used to open it.

The debug APK is for testing and direct sharing only. It is not a Play Store release. Android may show a Play Protect or unknown-app warning for APKs installed outside Google Play; the app cannot control or guarantee those warnings.

## Prepare a signed Play release

The workflow builds a signed Android App Bundle (AAB) and APK only after you configure your private upload key. Google Play approval is not guaranteed; complete Play Console enrollment, app listing, privacy/data-safety declarations, testing, and review before treating it as published.

1. On a private computer, create a permanent upload key with `keytool -genkeypair -v -keystore harshora-upload.jks -keyalg RSA -keysize 4096 -validity 10000 -alias harshora-upload`. Keep the `.jks` file and passwords private and make a secure backup. Never commit or send them in chat.
2. In the GitHub repository, open **Settings → Secrets and variables → Actions**. Add secrets named `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEY_ALIAS`, `ANDROID_KEYSTORE_PASSWORD`, and `ANDROID_KEY_PASSWORD`. `ANDROID_KEYSTORE_BASE64` is the base64 encoding of the keystore file.
3. In the same page, open **Variables** and add `BUILD_RELEASE` with value `true`.
4. Approve the `Build Android APK` Actions run if GitHub pauses it. A successful run contains `harshora-market-signed-release` with the signed `.aab` for Play Console and an APK for testing/sharing.
5. In Play Console, complete the developer enrollment, create the app, provide the live privacy-policy URL, fill out Data safety and content-rating forms, add store screenshots and graphics, and upload the AAB to the required testing track. Review Play feedback before requesting production.

The upload key signs updates. Losing it or changing it without using Play App Signing's key-reset process can prevent future updates. Never give the `.jks` file or its passwords to testers.

## Build locally

Install JDK 17, Gradle 8.11.1, and Android SDK Platform 36, then run:

```sh
gradle -p android assembleDebug
```

The APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`.
