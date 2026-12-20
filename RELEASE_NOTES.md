First public beta of the native PowerBackdrop wallpaper provider.

- Arc Launcher 1.3.0+ wallpaper provider discovery.
- Home Assistant connection setup and local authenticated JPEG downloads.
- Conditional requests and last-successful wallpaper caching.
- Native Android, no continuous background processing.

**Beta limitations:** static image wallpapers only. Stock Arc Launcher refreshes its provider on a 30-minute interval; instant refresh is proposed upstream in [Arc Launcher issue #139](https://github.com/meddouribadis/arclauncher/issues/139). Physical Fire TV compatibility still needs testing. Android 7.0+.

Install the companion integration at https://github.com/The-Power-0/PowerBackdrop.
