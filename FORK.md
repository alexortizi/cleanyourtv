# alexortizi / CleanYourTV fork

Fork of [Gathin23/cleanyourtv](https://github.com/Gathin23/cleanyourtv) with home-screen extras used on
family TVs (TCL Habitación and Strong LEAP-S1). Upstream safety rules in `PROMPT.md` still apply.

## What this fork adds

| Feature | Where |
|---|---|
| Bing hourly wallpaper + refresh pill | `BingWallpaper.java`, theme `bing_wallpaper` |
| Trending slide (Cinemeta / Metahub, no API key) | `Trending*.java`, right-side card in `trending_shelf.xml` |
| `INTERNET` for wallpaper + catalogs | `AndroidManifest.xml` (upstream launcher stays offline by default) |
| Dock themes for Habitación / LEAP-S1 | `examples/tcl-g09-habitacion/`, `examples/strong-leap-s1/` |
| Agent skill for setup | `skills/configure-alex-tv/SKILL.md` |

## Agent entry point

Read **`skills/configure-alex-tv/SKILL.md`** before cleaning or re-theming a TV with this fork. Then follow
`PROMPT.md` and `AGENTS.md` for safety (disable-only, backups, Home guard, setupwraith / Wi-Fi).

## Syncing with upstream

```bash
git remote add upstream git@github.com:Gathin23/cleanyourtv.git   # once
git fetch upstream
git merge upstream/main   # or rebase; resolve conflicts in launcher carefully
```

Do not open PRs to upstream that add `INTERNET`, trending, or Bing unless the maintainer agrees — those
belong in this fork (see upstream `SHOWCASE.md` / `AGENTS.md`).
