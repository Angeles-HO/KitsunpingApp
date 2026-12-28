# KitsunpingApp

**English** · [Español](README.es.md)

Android app for [Kitsunping](https://github.com/Angeles-HO/kitsunping), a root module that tunes the phone's network. The app is the control panel: you pick what you are about to do and the module does the rest. Free and non-profit.

| Home | Apps | Router | Settings |
|---|---|---|---|
| ![Home](docs/screenshots/en/home.png) | ![Apps](docs/screenshots/en/apps.png) | ![Router](docs/screenshots/en/router.png) | ![Settings](docs/screenshots/en/settings.png) |

## What you can do

- **One-tap modes:** automatic, stable (calls), speed (downloads and video) and gaming (lower ping, slower downloads).
- **A mode per app:** pick an app and the mode applied while it is open.
- **DNS:** measure which resolver answers fastest. Nothing changes unless you choose it.
- **Speed test:** ping, jitter, download and upload.
- **Router (optional):** pair an OpenWrt router that runs the Kitsunping agent and analyse Wi-Fi channels.
- Spanish and English, light and dark themes.

## Requirements

- Android 7.0 or newer.
- Root (Magisk) with the [Kitsunping module](https://github.com/Angeles-HO/kitsunping/releases) installed. The app asks for root access.
- The *Automatic* mode needs a module newer than 7.0.3.

## Install

1. Install the module and reboot.
2. Download the APK from [Releases](https://github.com/Angeles-HO/KitsunpingApp/releases) and open it.
3. Grant root access when asked.

## Updates

From the version after 2.2.0, the app asks GitHub for the latest release, at most twice a day, and offers **Update now** or **Later**. "Update now" downloads the APK and opens the Android installer; Android may ask you to allow installs from this app, and it only accepts an APK signed with the same key. You can turn the check off in *Settings → Application*.

## Network connections and permissions

| When | Contacts |
|---|---|
| Looking for updates (can be turned off) | GitHub |
| You run a speed test | speedtest.net server list, the chosen test server, speed.cloudflare.com |
| You tap *Measure DNS* | your operator's resolver, Cloudflare, Google and Quad9 |
| A router is paired | your router, on the local network |

Permissions: network state and internet, camera (pairing QR only), notifications, and installing packages (updates only).

## Build

Needs JDK 17 and the Android SDK (API 35).

```sh
./gradlew assembleDebug testDebugUnitTest
```

The APK is written to `app/build/outputs/apk/debug/`. A release build needs your own `keystore.properties`.

## Publishing a release

The update check reads the latest GitHub release, so each one needs:

1. A higher `versionName` and `versionCode` in `app/build.gradle`.
2. A tag `vX.Y.Z` matching `versionName`.
3. The signed APK attached to the release, signed with the same key as before.

Drafts and pre-releases are not offered.
