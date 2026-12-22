<p align="center"><img src="assets/PowerBackdrop_Master.svg" width="360" alt="PowerBackdrop"></p>

<p align="center"><strong>PowerBackdrop Plugin</strong><br>Native Android TV wallpaper provider · 0.6.2 Beta</p>

[![Android build](https://github.com/The-Power-0/PowerBackdrop-Plugin/actions/workflows/build.yml/badge.svg)](https://github.com/The-Power-0/PowerBackdrop-Plugin/actions/workflows/build.yml)

A lightweight, locally managed wallpaper provider for **PowerLauncher 0.8.0 Beta and Arc Launcher 1.3.0+**. PowerBackdrop downloads the current optimized image or video from the [Home Assistant integration](https://github.com/The-Power-0/PowerBackdrop) on request, then supplies it to the launcher through the Projectivy-compatible wallpaper provider contract.

## PowerLauncher compatibility

Version 0.6.2-beta supports [PowerLauncher](https://github.com/The-Power-0/PowerLauncher) as well as Arc Launcher. Upgrade using the signed 0.6.2-beta APK. Device tokens and existing Arc Launcher support are preserved.

## Installation

1. Install the PowerBackdrop Home Assistant integration, add your TV, note its device ID and access token, and choose a wallpaper.
2. Download the APK from [Releases](https://github.com/The-Power-0/PowerBackdrop-Plugin/releases). Sideload with `adb install -r PowerBackdrop-Plugin-0.6.2-beta.apk`.
3. Open PowerBackdrop and enter the Home Assistant base URL, device ID and token. Select **Save and test connection**. Use HTTPS where possible, and HTTP only on a trusted LAN.
4. In PowerLauncher or Arc Launcher, select Settings → Wallpaper → Dynamic sources → Wallpaper plugins → PowerBackdrop.

Each TV has its own token and maximum resolution (managed on the HA side). The app never needs a Home Assistant long-lived access token.

## How it works

- Native Kotlin and Android Binder; no Flutter runtime or continuous background worker.
- A single protected read-only content provider serves the validated, cached JPEG, MP4 and poster only to supported launcher packages (Arc Launcher and PowerLauncher).
- Each request sends the device-specific access token and an ETag to the selected HA instance. A failed request retains the last wallpaper for the same configuration.
- **Stock Arc Launcher may take up to 30 minutes to request a new image.** Instant refresh is an upstream proposal ([#139](https://github.com/meddouribadis/arclauncher/issues/139)), not a shipped Arc feature.

## Video wallpapers

Pair this release with PowerBackdrop 0.6.3 Beta and PowerLauncher 0.9.7 Beta. HA optimizes the original video once per quality profile and codec. With PowerLauncher 0.9.7 or newer the plugin advertises hardware HEVC capability, using Amazon’s documented model limits for Fire TV Stick 4K Plus (AFTMA08C15) and Lite (AFTSS) even if Android under-reports frame rates, along with detection source and model and negotiates bounded assignment-scoped fallback; all combinations are available in Settings. Older launchers retain AVC or the static poster. The native plugin downloads only the currently assigned rendition, verifies its SHA-256, keeps the last working copy until the new one is ready and exposes local protected content URIs to the launcher. The plugin does not decode video or continuously poll. It forwards bounded, device-authenticated playback snapshots from the launcher on request. Cached video and poster remain usable offline. Files are capped at 80 MiB; temporary replacements require extra free space. The optional video quality setting in the plugin saves the per-device profile in HA. Older launchers remain compatible with the JPEG poster endpoint. Existing tokens and settings are preserved.

## Build from source

Requires JDK 17, Android SDK 35 and Gradle 8.10.2:

```sh
gradle :app:testDebugUnitTest :app:assembleDebug
```

Official signed beta artifacts are produced by GitHub Actions. Never commit signing material.

## Beta status

Static JPEG/PNG/WebP inputs via HA (served as JPEG), and finite video/GIF inputs (served as server-optimized MP4). Live streams are not supported. The original plugin connected to Home Assistant on three Fire TVs; Video playback still requires physical-device validation. Android 7.0/API 24 minimum; Fire OS support depends on having the compatible launcher installed.

Projectivy-compatible API used under Apache-2.0; see [NOTICE](NOTICE). Independent from Arc Launcher and Home Assistant.



## Storage and automatic cleanup

With Home Assistant integration 0.6.4 Beta or newer, the plugin reports current wallpaper-cache size/file count and internal filesystem available/total space after refreshes. Reports are device-token authenticated, rate-limited on unchanged cache, and best-effort; no periodic service, background polling or additional permission is required. Older integrations ignore the optional report.

On a successfully validated modern wallpaper replacement (or unchanged response), only the current image or video and matching poster remain; obsolete files and the old legacy JPEG are removed. A successful switch to legacy static mode clears modern media. Pending encodes and failed downloads keep the previous usable cache. Only known plugin-owned wallpaper filenames are eligible. A cleared server assignment may retain the last cached wallpaper; it is replaced and pruned at the next successful switch.
