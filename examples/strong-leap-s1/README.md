# Strong LEAP-S1

Google TV box (`ro.product.model=LEAP-S1`, SkyworthDigital, 32-bit). Same family as LEAP-S3 notes for
setupwraith / Wi-Fi ordering.

```bash
TV_HOST=<tv ip> INPUT_KEY_SERVICE=1 launcher/build-and-install.sh
TV_HOST=<tv ip> tools/theme.sh examples/strong-leap-s1
TV_HOST=<tv ip> tools/disable.sh examples/strong-leap-s1/debloat.txt
```

Dock: Flujo → YouTube → SmartTube → Kick → Zeus → Spotify. No Inputs pill.

SmartTube: install the **armeabi-v7a** APK from GitHub releases. Flujo: official TV APK. Kick / Zeus: Play Store on the box.

Agent instructions: [`skills/configure-alex-tv/SKILL.md`](../../skills/configure-alex-tv/SKILL.md).
