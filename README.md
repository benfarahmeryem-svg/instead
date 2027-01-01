# Instead

An Android app that closes short videos, limits social media and suggests something better to do.

- **Shorts and Reels:** closes YouTube Shorts and Instagram Reels, and short-video pages in Chrome.
- **5-minute lock:** after 5 minutes in social apps, a screen covers the app. Three thinking tasks buy 5 more minutes, and they get harder with each unlock that day.
- **Daily limits:** per app, for YouTube, Instagram, TikTok, Facebook, Snapchat, X, Reddit, Threads and Pinterest. Loosening a setting waits until the next day.
- **Activities:** reading, crochet, cooking, cleaning and more, with a focus timer and a weekly chart that knits itself.

The app has no internet permission. Settings and minutes used stay on the phone.

## Two versions

| | Instead Lite | Instead |
|---|---|---|
| 5-minute lock with thinking tasks | Yes, YouTube included | Yes, YouTube optional |
| Daily limits | Yes | Yes |
| Closes only Shorts and Reels | No | Yes |
| Permissions | Usage access, Display over other apps | Accessibility |

Some phones refuse to install apps from outside the Play Store that use Accessibility. Lite doesn't contain it. Both share one app ID and key, so either installs over the other and keeps your data.

## Install

Needs Android 8 or newer.

**Lite:** open `Instead-Lite.apk` on the phone. In the app, go to **Blocks and limits**, allow both permissions, then open the battery settings and choose not to optimize Instead.

**Full version:**

1. Open `Instead.apk` on the phone.
2. In the app, go to **Blocks and limits** and tap **Turn on blocking**, then enable Instead in Accessibility settings.
3. If Android says the setting is restricted: **Open App info**, three dots, **Allow restricted settings**, then repeat step 2.

## Known limits

- Tested on an Android 15 emulator. Reels blocking was tested with a stand-in app, and Shorts in the current YouTube app has not been tested in use.
- YouTube and Instagram can rename their screens in an update. The names are in `YT_IDS` and `IG_IDS` in `android/full/src/app/instead/focus/BlockService.java`.
- Facebook Reels and Snapchat Spotlight are not detected separately; the lock and daily limits still cover those apps.
- In browsers, only Chrome is checked, and time there is not counted.

## Build

Needs bash, Node.js, and a JDK 17, Android platform 35 and build-tools 35 unpacked in `~/android-tools` as `jdk`, `plat` and `bt` (or set `ANDROID_TOOLS`). The scripts are written for Git Bash on Windows.

```bash
bash android/build.sh
```

This runs the logic tests and writes `Instead.apk` and `Instead-Lite.apk`. The first build creates a signing key in `android/signing`. It is not in this repository: back it up, because updates only install over the old version if they are signed with the same key.

## Layout

- `index.html`: the focus page, which also works on its own in a browser
- `android/make-page.mjs`: turns that page into the app's version
- `android/src`: shared by both versions: limits, lock, tasks and the main screen
- `android/full`, `android/lite`: how each version sees which app is open
- `android/test`: logic tests, and stand-in apps for an emulator
