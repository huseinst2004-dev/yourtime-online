# YourTime Online (يورتايم اونلاين)

[![CI](https://github.com/huseinst2004-dev/yourtime-online/actions/workflows/ci.yml/badge.svg)](https://github.com/huseinst2004-dev/yourtime-online/actions/workflows/ci.yml)

A privacy-first Android app that shows how long you use your phone, which apps you use, and how that compares with your own **Active** and **Idle** (rest) schedules.

- **Local only.** The app declares no `INTERNET` permission and has no cloud backup. Your usage never leaves the phone.
- **Usage access.** It reads *when* apps come to the foreground and when the screen turns on or off (Android's Usage Access). It never reads what you do inside apps.
- **You stay in control.** Export your data as CSV/JSON, choose how long to keep history, or delete everything from inside the app.

## Features

- Today's screen time, per-app duration and sessions, and a 24-hour Active/Idle timeline.
- Day / week / month history with per-app trends.
- Custom schedules (overnight windows supported) and optional, silent reminders.
- Arabic and English, right-to-left aware.

| Today | History | Settings and privacy |
|---|---|---|
| ![Today](docs/images/dashboard.png) | ![History](docs/images/history.png) | ![Settings](docs/images/settings.png) |

## Status

Early (v0.1). Tested on a single device (Realme, Android 16). Notifications, export and delete-all have not yet been verified on a device. See [docs/STATUS.md](docs/STATUS.md) and [docs/PLAY_CHECKLIST.md](docs/PLAY_CHECKLIST.md).

## Build

Requires JDK 17+ (Android Studio's JBR works), the Android SDK, and Gradle 9.x:

```
gradle testDebugUnitTest assembleDebug
```

Sideloaded builds may need "Allow restricted settings" in the app's info page before Usage Access can be enabled (Android 13+). Installs from Google Play do not.

## Privacy

See [docs/PRIVACY.md](docs/PRIVACY.md).
