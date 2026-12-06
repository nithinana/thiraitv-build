# Thirai TV (Fire TV / Android TV)

A WebView wrapper around **https://thirai.uk/androidtv/** with TV remote support.

- Black loading screen with the Thirai logo (min 1.8s), fades into the site
- D-pad / OK navigation handled by the WebView; page receives the arrow-key events
- Media keys (play/pause/FF/rewind) control the page's `<video>` (±10s)
- Back: closes fullscreen video → calls the site's `window.thiraiBack()` (or `window.onTvBack()`)
  (return `true` if handled) → browser history → press Back twice to exit
- Pressing OK on a focused text field (e.g. Search) opens the on-screen keyboard
- Offline page with a focused "Try again" button
- Leanback launcher + TV banner, works on Fire TV (Fire OS 5+) and Android TV
- Screen stays awake; video pauses when you leave the app

## Build with GitHub Actions (no Android Studio needed)

1. Push this repo to `github.com/nithinana/thiraitv-build` (branch `main`).
2. Actions → **Build Android TV APK** runs automatically. Download `ThiraiTV.apk`
   from the run's artifacts.
3. For a permanent download link, tag a release: `git tag v1.0.0 && git push --tags`
   – the APK is attached to the GitHub Release.

> The workflow downloads artwork from `nithinana/frontendthirai`. If that repo is private,
> copy the three PNGs into `branding/` as `icon.png`, `banner-icon.png`, `logo-white.png`
> and commit them – the script uses them instead.

## Install on Fire TV

**Downloader app:** Settings → My Fire TV → Developer options → *Install unknown apps* → enable
Downloader, then open Downloader and enter the Release URL of `ThiraiTV.apk`.

**ADB:** Developer options → ADB debugging on, then
```
adb connect <FIRE_TV_IP>:5555
adb install -r ThiraiTV.apk
```

## Signing (optional)

Without secrets the APK uses a throwaway debug key, so a later build may need an uninstall
first. To keep one stable key:
```
keytool -genkeypair -v -keystore thirai.jks -alias thirai -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 thirai.jks      # paste into secret KEYSTORE_BASE64
```
Add repo secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Local build

```
bash scripts/prepare-assets.sh
gradle assembleRelease      # or open in Android Studio
```

Change the URL in `MainActivity.kt` (`START_URL`).
