# Reel counter (Android)

Counts Facebook, YouTube and Instagram reel links. The app is the web page in
`app/src/main/assets/index.html`, shown in an Android WebView. It works offline.

## Automatic counting
The app has an Accessibility service that counts a reel each time you swipe to a new
one in Facebook (and Facebook Lite), Instagram or YouTube Shorts. It reads only scroll
positions and which app is open, not screen content, and the counts stay on the phone.
Counts are estimates. While Facebook, Instagram or YouTube is open, a draggable orange
bubble shows that app's count for today, updating live.

Turn it on: open the app, tap **Turn on**, choose **Reel counter** and switch it on.
On Android 13 and later, a sideloaded app's switch is greyed out at first: open
Settings > Apps > Reel counter, tap the ⋮ menu, choose **Allow restricted settings**,
then try again.

## Get the APK
Every push to `main` builds the app on GitHub Actions and attaches
`reel-counter.apk` to the **latest** release. On your phone, open the release
page, download the APK, and allow "install unknown apps" when asked.

Note: this is a debug-signed build. Each build gets a new signature, so to
install a newer build you must uninstall the old one first, which deletes your saved counts.
