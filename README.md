<p align="center"><img src="assets/PowerBackdrop_Master.svg" width="360" alt="PowerBackdrop"></p>

<p align="center"><strong>PowerBackdrop Plugin</strong><br>Native Android TV wallpaper provider · 0.1.0 Beta</p>

[![Android build](https://github.com/The-Power-0/PowerBackdrop-Plugin/actions/workflows/build.yml/badge.svg)](https://github.com/The-Power-0/PowerBackdrop-Plugin/actions/workflows/build.yml)

A lightweight, locally managed wallpaper provider for **Arc Launcher 1.3.0+**. PowerBackdrop reads one image from the [Home Assistant integration](https://github.com/The-Power-0/PowerBackdrop) on request, then supplies it to Arc through the Projectivy-compatible wallpaper provider contract.

## PowerLauncher compatibility (development)

The source now supports [PowerLauncher](https://github.com/The-Power-0/PowerLauncher) as well as Arc Launcher. The existing signed 0.1.0-beta APK predates this change; PowerLauncher requires the next signed companion APK. Device tokens and existing Arc Launcher support are preserved.

## Installation

1. Install the PowerBackdrop Home Assistant integration, add your TV, note its device ID and access token, and choose an image.
2. Download the APK from [Releases](https://github.com/The-Power-0/PowerBackdrop-Plugin/releases). Sideload with `adb install -r PowerBackdrop-Plugin-0.1.0-beta.apk`.
3. Open PowerBackdrop and enter the Home Assistant base URL, device ID and token. Select **Save and test connection**. Use HTTPS where possible, and HTTP only on a trusted LAN.
4. In Arc Launcher, select Settings → Wallpaper → Dynamic sources → Wallpaper plugins → PowerBackdrop.

Each TV has its own token and maximum resolution (managed on the HA side). The app never needs a Home Assistant long-lived access token.

## How it works

- Native Kotlin and Android Binder; no Flutter runtime or continuous background worker.
- A single protected read-only content provider serves the validated, cached JPEG only to supported launcher packages (Arc Launcher and PowerLauncher in development builds).
- Each request sends the device-specific access token and an ETag to the selected HA instance. A failed request retains the last image for the same configuration.
- **Stock Arc Launcher may take up to 30 minutes to request a new image.** Instant refresh is an upstream proposal ([#139](https://github.com/meddouribadis/arclauncher/issues/139)), not a shipped Arc feature.

## Build from source

Requires JDK 17, Android SDK 35 and Gradle 8.10.2:

```sh
gradle :app:testDebugUnitTest :app:assembleDebug
```

Official signed beta artifacts are produced by GitHub Actions. Never commit signing material.

## Beta status

Static JPEG/PNG/WebP inputs via HA (served as JPEG). No video or animated wallpaper support yet. Physical-device validation is pending. Android 7.0/API 24 minimum; Fire OS support depends on having the compatible Arc Launcher installed.

Projectivy-compatible API used under Apache-2.0; see [NOTICE](NOTICE). Independent from Arc Launcher and Home Assistant.
