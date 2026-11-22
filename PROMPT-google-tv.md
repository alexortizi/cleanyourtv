# Prompt — Google TV / Android TV only (MECOOL-style launcher)

Paste into a coding agent with shell on the same LAN as the TV. Clone/reuse
`https://github.com/alexortizi/fire-tv-cleanup` (`tools/`, `launcher/`). Follow
`.cursor/skills/android-tv-box-cleanup/SKILL.md` and `examples/mecool-leap-s1/`.

**This device is Google TV / Android TV — NOT Amazon Fire TV.** Do not use the Fire
path even if Amazon stubs appear in package lists.

---

My TV is Google TV / Android TV. Model: `<MODEL>`. IP / ADB: `<IP>` (try `:5555` if a
wireless-debug high port fails). Work on the real device.

## Hard rules (do not violate)

1. **Never** enable `HomeRedirectService` / Fire accessibility home redirect.
2. **Never** treat this as Fire OS. Ignore Amazon LAUNCHER stubs for home takeover.
3. After installing `com.gathin.tvhome`:
   - `cmd package set-home-activity --user 0 com.gathin.tvhome/.MainActivity`
   - Then `pm disable-user --user 0` the **stock Google HOME** only
     (`com.google.android.tvlauncher` or `com.google.android.apps.tv.launcherx` —
     confirm with `cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME`).
4. Use `TV_HOST=<ip> launcher/build-and-install.sh` (Android path). If needed:
   `STOCK_LAUNCHER=com.google.android.tvlauncher` (or the resolved package).
5. Greeting strings must stay **Bienvenido** (all dayparts).
6. Bing daily wallpaper + refresh control as already in this fork.
7. Prefer Play Store installs; sideload only what Play lacks (SmartTube, Flujo, …).

## Dock (same idea as MECOOL LEAP)

Edit `launcher/app/src/main/res/values/config.xml` `dock_apps` to this order (skip
missing packages; install via Play when possible):

1. Flujo (or the Flujo package present on device)
2. `com.google.android.youtube.tv`
3. `org.smarttube.stable` (sideload latest stable — Downloader **28544** / smarttubeapp.github.io; match ABI)
4. Play Store
5. Zeus browser (`com.goodtoolapps.zeus` or current Zeus package from Play)
6. EZVIZ if installed

Do **not** put `com.android.tv.settings` in the dock if it has no leanback activity.
Keep Amazon packages only in `hidden_apps` so they never show as tiles — do not use
them as home.

Regenerate dock icons with `tools/make_dock_icons.py` before build if needed.

## Debloat

- Soft disable only (no uninstall system pkgs).
- Keep: Assistant (`katniss`), Chromecast (`mediashell`), OTA, Play Services.
- Reuse/adapt `examples/mecool-leap-s1/debloat.txt` or create `examples/<model>/`.
- **setupwraith:** only after our Home survives reboot; forget+rejoin Wi-Fi first if
  RecoveryActivity owns the network (see README).

## Verify

- Home opens `com.gathin.tvhome` (not Amazon Home, not stock Google rows).
- Dock matches the list above; greeting shows Bienvenido; Bing wallpaper loads.
- Tell me restore commands when done.

Ask only for preferences that block progress (IP accept prompt, keep/drop Assistant/Cast/OTA).
