# Pelataran Launcher

An iPad-style home screen for Android tablets, written in plain Android Views and Canvas. No AndroidX, no Compose, and an APK of about 120 KB.

*Pelataran* is Indonesian for the open yard in front of a house. This is a fork of [Tessera by biyan113](https://github.com/biyan113/Tessera), which targets the 8.8-inch Lenovo Legion Y700. This fork adapts it to a larger tablet, the Lenovo Idea Tab, and translates the interface to English. It is not affiliated with Apple or Lenovo.

## Screenshots

![Home screen in landscape](docs/screenshots/landscape.jpg)

| Home | Today | App Library | Search |
|---|---|---|---|
| ![Home screen in portrait](docs/screenshots/home.jpg) | ![Today page with widgets](docs/screenshots/today.jpg) | ![App Library](docs/screenshots/library.jpg) | ![Search](docs/screenshots/search.jpg) |

Taken on the Lenovo Idea Tab, with the location removed from the weather widget. App icons and trademarks belong to their respective owners.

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
- A tighter, centred icon grid: 6 × 8 in portrait and 10 × 6 in landscape
- Larger icons, 72 dp instead of 64 dp
- A first page in the style of recent iPadOS versions: weather, app suggestions, calendar, and battery widgets with apps and folders. In landscape the widgets fill the left side.
- An App Suggestions widget with the apps you use most that are not already in the dock
- A fuller dock: apps or folders, then recent apps (three in portrait, six in landscape) and the App Library
- Resizable folders, up to 4 × 4 cells: touch and hold a folder and pick a size, or drag its corner while editing the home screen. Apps in a large folder open with one tap.
- A menu for apps inside an open folder: touch and hold one for its shortcuts, Remove from Folder, App Info, or Remove App. Keep holding and drag to pull the app out of the folder. It used to leave the folder at once.
- Glass panels with a light-catching edge
- Icons that do not fit on a page, or no longer fit after a rotation, move to the next one. They used to disappear from the home screen.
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
- Wallpaper position: touch and hold an empty spot, tap Wallpaper, then drag or pinch the picture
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

Make Pelataran the home app, then restart the ZUI launcher so that the swipe-up gesture finds it:

```bash
adb shell cmd role add-role-holder android.app.role.HOME io.github.itsmefdil.pelataran
adb shell am force-stop com.zui.launcher
```

These permissions are optional. Pelataran works without them, minus the feature listed:

| Feature | Command |
|---|---|
| Recent apps, App Suggestions, and the Frequent group | `adb shell appops set io.github.itsmefdil.pelataran GET_USAGE_STATS allow` |
| Frosted glass, which samples the wallpaper, and moving the wallpaper | `adb shell appops set io.github.itsmefdil.pelataran MANAGE_EXTERNAL_STORAGE allow` |
| Notification badges | `adb shell cmd notification allow_listener io.github.itsmefdil.pelataran/app.homepad.BadgeService` |
| Adding widgets without a prompt | `adb shell appwidget grantbind --package io.github.itsmefdil.pelataran --user 0` |

The weather widget belongs to the ZUI Weather app, which gets its own forecast; without that app, the first page starts with a clock.

The app does not request the internet permission, so it cannot send any of this data over the network itself.

The app installs as `io.github.itsmefdil.pelataran`, next to the original Tessera rather than over it. The code keeps the original `app.homepad` package, which makes upstream changes easier to merge.

The first-run layout is in `seed` in [`Model.kt`](app/src/main/java/app/homepad/Model.kt); apps that are not installed are skipped. To start again from it, run `adb shell pm clear io.github.itsmefdil.pelataran`. This also erases your arrangement and permissions.

## Go back to the ZUI launcher

```bash
adb shell cmd role add-role-holder android.app.role.HOME com.zui.launcher
```

Do not uninstall or disable `com.zui.launcher`: ZUI uses it for gestures and the recent-apps screen.

## Known limits

- The status bar, notification shade, control center, lock screen, and recent-apps screen are still the system's
- The glass effect samples the wallpaper, so it does not blur icons behind it
- Rearranging widgets, dragging folders into the dock, and adding other widgets have not been fully tested on this tablet

## Credits

The original design and code are by [biyan113](https://github.com/biyan113). The upstream repository does not include a license.
