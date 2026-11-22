# MECOOL LEAP-S1 (Skyworth / Android TV 14)

- Brand MECOOL, manufacturer SkyworthDigital, device `LAS`, SDK 34, often `armeabi-v7a`
- Stock HOME: `com.google.android.tvlauncher` (also watch `setupwraith` RecoveryActivity)
- Soft debloat in `debloat.txt` (ads / QA / recommendations / junk browsers). Keeps Assistant,
  Chromecast and OEM OTA. Stock launcher line is included for after our Home is installed.

```bash
export TV_HOST=<ip>
# Wireless debugging UI may show IP:highport; classic ADB is often still :5555
export TV_PORT=5555
tools/venv/bin/python -I tools/tv.py --probe
tools/disable.sh examples/mecool-leap-s1/debloat.txt
TV_HOST=$TV_HOST launcher/build-and-install.sh
```

## Dock / apps

Play Store when possible; sideload the rest.

| Role | Notes |
|------|--------|
| Flujo | Sideload / Play if available |
| YouTube | Play |
| SmartTube | Sideload — see below |
| Play Store | System |
| Zeus | Browser via Play (not “Settings”) |
| EZVIZ | Play |

Do not put leanback-less Settings in the dock; use the launcher Settings pill. Greeting: **Bienvenido**.

## SmartTube

```bash
# ABI check
tools/venv/bin/python -I tools/tv.py 'getprop ro.product.cpu.abi'

# Latest stable: https://smarttubeapp.github.io/  (Downloader code 28544)
# Or GitHub yuliskov/SmartTube releases — pick armeabi-v7a / arm64-v8a
adb connect "$TV_HOST:5555"
adb install -r SmartTube_stable_*_armeabi-v7a.apk
```

Keep APKs in `backup/leap-s1-smarttube/` for this device. Bump when playback breaks (client drift).

## RemoteG10 / Samsung TV

- Pairing (Strong FAQ): reboot box rear power, then **Vol− + OK ~20 s** near the box.
- TV volume/power: CEC (Anynet+) and/or IR via Settings → remotes → configure buttons (Axel).
- Samsung Crystal/U7000 often **won’t** take CEC volume for built-in speakers; IR or the Samsung remote is required.
- If `dumpsys hdmi_control` shows endless `BUSY`, try another HDMI port/cable; don’t leave IR/pair UIs open (battery drain).
- RCU OTA may update IR libs; old firmware rollback is usually not available without root.

## Undo

```bash
tools/restore.sh examples/mecool-leap-s1/debloat.txt com.google.android.tvlauncher
```

If Home lands on setupwraith after disabling `tvlauncher`, forget+rejoin Wi-Fi first, then
`pm disable-user --user 0 com.google.android.tungsten.setupwraith` and
`cmd package set-home-activity --user 0 com.gathin.tvhome/.MainActivity`.
