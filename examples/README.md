# Examples

One folder per TV model, each with a `debloat.txt` listing the packages that are safe to disable
on that firmware, grouped and commented. These are starting points: comment out anything you use.

| Folder | TV | OS | Notes |
|---|---|---|---|
| `xiaomi-mi-tv-4a/` | Xiaomi Mi TV 4A (MiTV-MOOQ1) | Android TV 10 | PatchWall, Mi analytics, SmartShare, MiLink |
| `amazon-fire-tv-stick-4k-2ndgen-AFTKM/` | Amazon Fire TV Stick 4K 2nd gen (AFTKM, karat) | Fire OS 8 / Android 11 | Ad ID, sponsored screensaver, shopping, miniTV, telemetry |

TCL lists (`examples/tcl-*`) are synced from [Gathin23/cleanyourtv](https://github.com/Gathin23/cleanyourtv)
with `tools/sync-examples.sh` (remote `cleanyourtv`). They are starting points for this fork’s
launcher/tools — review before applying.

To add your TV, see [CONTRIBUTING.md](../CONTRIBUTING.md). The quickest way to get a list is to
run the prompt in [PROMPT.md](../PROMPT.md) and copy the packages your assistant disabled.
