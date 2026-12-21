# FoldStore — Anime Open-Source Mobile App Store

A fast, zero-clutter, Play Store-style Android app powered by a **\$0/month daily GitHub discovery engine**.

## What It Does

1. **Top 10 Unique Apps Per Category (by GitHub Stars)** — `engine/discover.py` scrapes across every mobile category (`Productivity`, `Media`, `Privacy`, `Tools`, `Reading`, `Finance`, `Social`, `Dev`, `Games`, `System`) + an **`All`** view, deduplicates strictly by `owner/repo`, selects the **top 10 highest-starred unique apps per category**, and sorts everything by GitHub stars.
2. **Auto-English Taglines** — `engine/translate.py` automatically detects and translates non-English app descriptions into crisp English (≤ 80 chars, cached in `translation_cache.json`).
3. **Anime Cel-Shaded UI/UX** — Vibrant **Sakura Day** (light) & **Tokyo Night** (dark) theme across both the native **Kotlin + Jetpack Compose** Android app and the zero-dependency browser preview (`preview/index.html`). Crisp `★` star badges, `S-RANK` / `A-RANK` / `NEW` tier tags, and zero walls of text — full details open directly on GitHub.

## Test Locally Before Going Live on GitHub

### 1. Run Unit Tests & Generate Catalog
```powershell
python -m pytest engine/test_engine.py -v
python engine/discover.py --per-category 10 --out preview
```
*(Optional)* Set `$env:GITHUB_TOKEN="<fine-grained-token>"` for 5,000 req/hr quota so every category fills all 10 top apps in one pass.

### 2. Preview in Browser Immediately
```powershell
python -m http.server 8000 --directory preview
```
Open **http://localhost:8000/** to browse the Anime UI storefront live.

### 3. Run the Android App
Open `android/` in **Android Studio** → let Gradle sync → Run on the Emulator (`http://10.0.2.2:8000/catalog.json`) or a USB phone (`adb reverse tcp:8000 tcp:8000`).

## Go Live on GitHub Pages
1. Push this repo to GitHub.
2. Enable **Settings → Pages → Source: GitHub Actions**.
3. Run **Actions → Daily GitHub App Discovery → Run workflow**.
4. Update `releaseCatalogUrl` in `android/app/build.gradle.kts` to:
   `https://<your-username>.github.io/<your-repo>/catalog.json`
