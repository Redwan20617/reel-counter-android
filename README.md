# Reel counter (Android)

Counts Facebook, YouTube and Instagram reel links. The app is the web page in
`app/src/main/assets/index.html`, shown in an Android WebView. It works offline.

## Get the APK
Every push to `main` builds the app on GitHub Actions and attaches
`reel-counter.apk` to the **latest** release. On your phone, open the release
page, download the APK, and allow "install unknown apps" when asked.

Note: this is a debug-signed build. Each build gets a new signature, so to
install a newer build you must uninstall the old one first, which deletes your saved counts.
