---
name: android-tv-box-cleanup
description: >-
  Debloat and customize Android TV / Google TV / Fire TV boxes with this repo
  (tv.py, disable.sh, launcher dock, SmartTube, Flujo/Zeus browser, Bing wallpaper).
  Use when the user mentions MECOOL LEAP-S1, Fire Stick, cleanyourtv fork, SmartTube
  update, dock apps, setupwraith, HDMI-CEC/Anynet remote volume, or ADB install on a TV box.
---

# Android TV / Fire TV box cleanup

Repo root: `fire-tv-cleanup`. Prefer existing scripts; do not invent parallel tooling.

## Connect

```bash
export TV_HOST=<ip>
# Wireless debugging may show a high port; classic ADB is often still :5555
export TV_PORT=5555   # default in tools/tv.py
tools/venv/bin/python -I tools/tv.py --probe
```

- If `IP:highport` fails auth but `:5555` works, use `5555` with keys in `tools/adbkey/`.
- Official `adb connect` may need the same pubkey under `~/.android/adbkey`.

## Platform paths

| Platform | Stock HOME | After custom launcher |
|----------|------------|------------------------|
| Amazon Fire | Never disable `com.amazon.tv.launcher` — use HomeRedirectService | See `examples/amazon-*` |
| Android / Google TV | `set-home-activity` then disable stock HOME | Soft-disable `tvlauncher` / `launcherx` **last** |

**setupwraith:** disabling it can wipe Wi-Fi saved by RecoveryActivity and drop ADB. Forget+rejoin Wi-Fi first so the network is owned by system, then disable setupwraith.

Device lists: `examples/<device>/debloat.txt` + README. LEAP-S1: `examples/mecool-leap-s1/`.

## Debloat + launcher

```bash
tools/disable.sh examples/mecool-leap-s1/debloat.txt
TV_HOST=$TV_HOST launcher/build-and-install.sh
```

Keep unless user opts out: Assistant (`katniss`), Chromecast (`mediashell`), OEM OTA.

## Dock / apps (LEAP playbook)

Prefer **Play Store** when the app exists there. Sideload only what Play lacks.

**Before every Google TV build:** rewrite `launcher/.../config.xml` `dock_apps`. Never leave
`com.amazon.*` in the dock (Fire YouTube / Venezía / Amazon Settings) — that makes Home look
like Fire TV even when `set-home-activity` was correct. Amazon packages → `hidden_apps` only.

Typical dock (MECOOL-style):

- Flujo / `com.google.android.youtube.tv` / `org.smarttube.stable` / `com.android.vending` /
  Zeus / EZVIZ
- Do **not** put leanback-less Settings in dock — use the top Settings pill

Greeting: **Bienvenido**.

## SmartTube

Videos failing to load → update; YouTube clients go stale fast.

1. Latest stable: https://smarttubeapp.github.io/ or `yuliskov/SmartTube` releases  
2. Downloader code (stable): **28544**  
3. ABI: `getprop ro.product.cpu.abi` — LEAP is often `armeabi-v7a`  
4. Install: `adb install -r SmartTube_stable_*_<abi>.apk` or `TV_HOST=… tools/tv.py` + `b64push` / `pm install -r`  
5. Keep a copy under `backup/leap-s1-smarttube/` when updating a known box

## Remote / CEC / IR (LEAP RemoteG10)

- Stock RemoteG10 is BT HID; TV volume/power need **CEC** or **IR** (Axel / brand codes).
- Many Samsung Crystal/U7000 sets **do not** accept CEC volume for built-in speakers; Anynet+ alone is not enough.
- Persistent `dumpsys hdmi_control` → `BUSY` / `mIsCecAvailable: false` = cable/port/Anynet bus issue; software cannot fix.
- Axel (`com.google.android.tv.axel`) “Use an original remote” = IR learn fallback when `Display status is -1` (cannot program codes onto remote).
- Strong RCU OTA (`com.sdt.strong.leaps1.remotecontrolota`) can update `irlib`/`remote.bin`; rollback usually unavailable without root + old blob.
- Leaving PairActivity / IR wizard / BT discovery open **drains remote batteries**. Close those UIs; re-pair once (official: Vol− + OK ~20s) and stop.

Practical UX if CEC/IR fail: G10 for the box, Samsung remote for TV volume/power — or a G10S King with IR learning.

## Ops hygiene

- Do not leave `am start` pair/IR wizards running unattended.
- Prefer short ADB sessions; note IP changes (DHCP).
- No extensive markdown beyond `examples/<device>/` unless the user asks.
