# HARSHORA MARKET Android app

This Android app opens the live HARSHORA MARKET site in a WebView. The site stays current without rebuilding the app. Links to other HTTPS websites open in the phone's browser.

## Download a test APK

The `Build Android APK` workflow builds a debug APK on each relevant push. Open the repository's **Actions** tab, select the latest successful run, and download the `harshora-market-debug-apk` artifact. Extract the APK and install it on an Android phone. Android may ask you to allow installation from the browser or file manager used to open it.

This debug APK is for direct testing; it is not signed for Google Play release. Publishing to Google Play requires a release signing key and a Play developer account.

## Build locally

Install JDK 17, Gradle 8.9, and Android SDK Platform 35, then run:

```sh
gradle -p android assembleDebug
```

The APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`.
