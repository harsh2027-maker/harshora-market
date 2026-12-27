# HARSHORA MARKET Android app

This Android app opens the live HARSHORA MARKET site in a WebView. The site stays current without rebuilding the app. Links to other HTTPS websites open in the phone's browser.

Artwork checkout opens a UPI app for `poonam9650@naviaxis`. Payment is not automatically verified; the store owner must confirm receipt before processing an order.

## Test build

The `Build Android APK` workflow builds a debug APK on each relevant push. Open the repository's **Actions** tab, select the latest successful run, and download the `harshora-market-debug-apk` artifact. Extract the APK and install it on an Android phone. Android may ask you to allow installation from the browser or file manager used to open it.

The debug APK is for testing only. Do not share it as the public release or upload it to Google Play.

## Prepare a signed Play release

The workflow builds a signed Android App Bundle (AAB) and APK only after you configure your private upload key. Google Play approval is not guaranteed; the current app reuses the website in a WebView, so Play may decide it does not provide enough app-specific value.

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
