# Tessera

An iPad-style home screen for Android tablets, written in plain Android Views and Canvas. No AndroidX, no Compose, and an APK of about 120 KB.

This is a fork of [biyan113/Tessera](https://github.com/biyan113/Tessera), which targets the 8.8-inch Lenovo Legion Y700. This fork adapts it to a larger tablet, the Lenovo Idea Tab, and translates the interface to English. It is not affiliated with Apple or Lenovo.

## Screenshots

![Home screen in landscape](docs/screenshots/landscape.jpg)

| Home | Today | App Library | Search |
|---|---|---|---|
| ![Home screen in portrait](docs/screenshots/home.jpg) | ![Today page with widgets](docs/screenshots/today.jpg) | ![App Library](docs/screenshots/library.jpg) | ![Search](docs/screenshots/search.jpg) |

Taken on the Lenovo Idea Tab. App icons and trademarks belong to their respective owners.

## Tested device

| | |
|---|---|
| Tablet | Lenovo Idea Tab (TB336FU) |
| System | Android 16, ZUI 17.5 (ROW) |
| Chipset | MediaTek MT8755 (`mt6835` platform) |
| Memory | 8 GB RAM |
| Display | 2560 × 1600, 90 Hz |
| Display density | 271 dpi (the panel's default is 320) |
| Root | Not needed |

## What this fork changes

- English interface
- A tighter, centred icon grid: 6 × 8 in portrait and 10 × 5 in landscape
- Larger icons, 72 dp instead of 64 dp
- A first page with clock, calendar, and battery widgets above 18 apps and folders; the rest go to the second page
- A fuller dock: six apps, then the three most recent ones and the App Library
- Icons that do not fit on a page move to the next one. They used to disappear from the home screen.
- The spoken notification reader is removed, because it needs a root helper
- Only the launcher is built. The `panel`, `settings`, `shade`, and `daemon` folders are upstream's root-only extras; they are kept in the tree but unused and untested here.

## Features

- Rounded icons with continuous corners; older square icons are cropped to fill the shape
- Floating frosted-glass dock with recent apps
- Notification badges
- Widgets on the home pages and on a Today page, both built-in and from other apps
- App Library that groups apps by category, with a "Frequent" group based on the last 14 days
- Pull-down search
- Folders, long-press menus, and a jiggle mode for rearranging
- Status bar icons that follow the wallpaper's brightness
- Portrait and landscape layouts

## Build

You need JDK 17 or newer and Android SDK 36.

```bash
./gradlew :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

The release build is signed with your local debug key, so an update must be built on the same machine or with the same key.

## Set up

Make Tessera the home app, then restart the ZUI launcher so that the swipe-up gesture finds it:

```bash
adb shell cmd role add-role-holder android.app.role.HOME app.homepad
adb shell am force-stop com.zui.launcher
```

These permissions are optional. Tessera works without them, minus the feature listed:

| Feature | Command |
|---|---|
| Recent apps and the Frequent group | `adb shell appops set app.homepad GET_USAGE_STATS allow` |
| Frosted glass, which samples the wallpaper | `adb shell appops set app.homepad MANAGE_EXTERNAL_STORAGE allow` |
| Notification badges | `adb shell cmd notification allow_listener app.homepad/app.homepad.BadgeService` |
| Adding widgets without a prompt | `adb shell appwidget grantbind --package app.homepad --user 0` |

The app does not request the internet permission, so it cannot send any of this data over the network itself.

The package name is still `app.homepad`, the project's original name.

The first-run layout is in `seed` in [`Model.kt`](app/src/main/java/app/homepad/Model.kt); apps that are not installed are skipped. To start again from it, run `adb shell pm clear app.homepad`. This also erases your arrangement and permissions.

## Go back to the ZUI launcher

```bash
adb shell cmd role add-role-holder android.app.role.HOME com.zui.launcher
```

Do not uninstall or disable `com.zui.launcher`: ZUI uses it for gestures and the recent-apps screen.

## Known limits

- The status bar, notification shade, control center, lock screen, and recent-apps screen are still the system's
- The glass effect samples the wallpaper, so it does not blur icons behind it
- Drag and drop and adding widgets from other apps have not been fully tested on this tablet

## Credits

The original design and code are by [biyan113](https://github.com/biyan113). The upstream repository does not include a license.
