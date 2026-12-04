---
name: configure-alex-tv
description: >-
  Configures Alex's CleanYourTV fork homes (Bing wallpaper, Cinemeta trending slide, dock themes).
  Use when cleaning or re-theming a family Android TV / Google TV box, mentioning Habitación, TCL G09,
  LEAP-S1, leaps1, Flujo, SmartTube, Kick, Zeus, trending shelf, or this fork's launcher extras.
---

# Configure Alex TV (CleanYourTV fork)

## First read

1. Repo root **`FORK.md`** (what differs from upstream).
2. Upstream **`PROMPT.md`** + **`AGENTS.md`** — non-negotiable: disable not uninstall, backup first, Home
   guard, never disable protected `com.android.*` / Play Services, setupwraith Wi-Fi check.

This skill does **not** relax those rules.

## Connect

```bash
export TV_HOST=<tv-ip>          # plaintext 5555 after tcpip, or pair Wireless debugging
# Wireless TLS port only: set TV_ADB_BINARY to Google's adb and TV_HOST=ip:port (tools/native-adb.md)
tools/venv/bin/python -I tools/tv.py --probe
```

Prefer `tools/tv.py` over stock `adb` on macOS (Local Network). Sandbox: use `required_permissions: ["all"]`.

## Backup

Before any disable:

```bash
mkdir -p backup/<device>-$(date +%Y%m%d-%H%M%S)
# packages, packages -d, getprop, settings list global/secure, HOME resolve
```

Never commit `backup/`, `shots/` with PII, `tools/adbkey/`, or `work/*/apks/`.

## Install this fork's launcher

```bash
INPUT_KEY_SERVICE=1 TV_HOST=$TV_HOST launcher/build-and-install.sh
```

Confirms Home → `com.gathin.tvhome/.MainActivity`. Stock launcher may be disabled by the script after Home
is set. Screenshot with `tools/tv.py --screenshot shots/after.png`.

## Themes (dock + Bing)

Known family themes (no IPs in git):

| Device | Theme folder | Dock (top row) |
|---|---|---|
| TCL Habitación (G09) | `examples/tcl-g09-habitacion/` | Flujo → YT → SmartTube → Juegos(HDMI2) → Zeus → Kick |
| Strong LEAP-S1 box | `examples/strong-leap-s1/` | Flujo → YT → SmartTube → Kick → Zeus → Spotify |

```bash
TV_HOST=$TV_HOST tools/theme.sh examples/<folder>
# or while iterating: tools/theme.sh work/<name>  (work/ is gitignored)
```

Theme keys this fork expects:

- `bing_wallpaper`: true, `wallpaper_rotation_minutes`: 60, `wallpaper_dim`, `dock_opacity`: 30
- `icon_only_buttons` / `icon_only_inputs`, `wifi_status_color`
- LEAP box: `show_inputs_pill`: false (no HDMI inputs)

## Trending slide

Built into the launcher (right overlay). Public Cinemeta top catalogs + Metahub **landscape** backdrops
(no API key). Auto-advances ~14s; hides when the app grid scrolls down; focus = white border all sides;
OK opens detail → Abrir Flujo + clipboard title. ≥20 interleaved movies/series when catalogs allow.

Do not add a refresh button on the slide. Catalog refresh is quiet, once per day (cache TTL).

## Sideload apps (when missing)

| App | Package | Source used |
|---|---|---|
| Flujo TV | `com.android.mgandroid` | Official TV APK e.g. `https://app.flujotv.org/apk/flujo_tv_v*.apk` |
| SmartTube | `org.smarttube.stable` | GitHub `yuliskov/SmartTube` **armeabi-v7a** on 32-bit boxes (LEAP-S1) |
| Kick / Zeus | `com.kick.mobile` / `com.goodtoolapps.zeus` | Play Store on the TV (`market://details?id=…` + Instalar) |

Match CPU ABI (`getprop ro.product.cpu.abi`) before picking SmartTube APK.

## Debloat

- Habitación: TCL list / prior session; leave Live TV / inputs needed for HDMI “Juegos”.
- LEAP-S1: `examples/strong-leap-s1/debloat.txt` — ads Privacy Sandbox, Play Games, producttest, stock
  `com.google.android.tvlauncher`.
- **setupwraith**: if `dumpsys wifi` shows `cname=…setupwraith`, do **not** disable until Wi-Fi is forgotten
  and re-joined (or ADB dies). LEAP-S1 left setupwraith enabled on purpose.

```bash
TV_HOST=$TV_HOST tools/disable.sh examples/strong-leap-s1/debloat.txt
```

## Checklist before saying “done”

1. `--probe` model / Android / build noted (no serials/IPs in commits).
2. Backup folder exists locally.
3. Launcher is Home; screenshot of dock + trending.
4. Theme applied; Bing or wallpaper visible.
5. Family apps kept or installed as agreed (YT, Flujo, SmartTube, Kick, Zeus, Spotify…).
6. Ads packages disabled when requested; restore path known.
7. ADB close-down only when the person asks to finish the session (`PROMPT.md`).

## Do not

- Commit APKs, ADB keys, Wi-Fi names, or real IPs.
- `pm uninstall` / root / lower `minSdk` / add analytics.
- Disable setupwraith while it owns Wi-Fi.
- Open upstream PRs that force `INTERNET` or trending on every TV.
