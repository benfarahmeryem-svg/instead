# Instead

An Android app that closes short videos, limits social media and suggests something better to do.

- **Shorts and Reels:** closes YouTube Shorts and Instagram Reels, and short-video pages in Chrome.
- **5-minute lock:** after 5 minutes in social apps, a screen covers the app. Three thinking tasks buy 5 more minutes, and they get harder with each unlock that day.
- **Daily limits:** per app, for YouTube, Instagram, TikTok, Facebook, Snapchat, X, Reddit, Threads and Pinterest. Loosening a setting waits until the next day.
- **Activities:** reading, crochet, cooking, cleaning and more, with a focus timer and a weekly chart that knits itself.

The app has no internet permission. Settings and minutes used stay on the phone.

## Install

Needs Android 8 or newer.

1. Download `Instead.apk` from Releases and open it on the phone.
2. In the app, go to **Blocks and limits** and tap **Turn on blocking**, then enable Instead in Accessibility settings.
3. If Android says the setting is restricted: **Open App info**, three dots, **Allow restricted settings**, then repeat step 2.

## Known limits

- Tested on an Android 15 emulator. Reels blocking was tested with a stand-in app, and Shorts in the current YouTube app has not been tested in use.
- YouTube and Instagram can rename their screens in an update. The names are in `YT_IDS` and `IG_IDS` in `BlockService.java`.
- Facebook Reels and Snapchat Spotlight are not detected separately; the lock and daily limits still cover those apps.
- In browsers, only Chrome is checked, and time there is not counted.

## Build

Needs bash, Node.js, and a JDK 17, Android platform 35 and build-tools 35 unpacked in `~/android-tools` as `jdk`, `plat` and `bt` (or set `ANDROID_TOOLS`). The scripts are written for Git Bash on Windows.

```bash
bash android/build.sh
```

This runs the logic tests and writes `Instead.apk`. The first build creates a signing key in `android/signing`. It is not in this repository: back it up, because updates only install over the old version if they are signed with the same key.

## Layout

- `index.html`: the focus page, which also works on its own in a browser
- `android/make-page.mjs`: turns that page into the app's version
- `android/src`: the blocker
- `android/test`: logic tests, and stand-in apps for an emulator
