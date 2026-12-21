# FoldStore — Anime Open-Source Mobile App Store

[![Build](https://img.shields.io/github/actions/workflow/status/Student-Abhishekkumar/FoldStore/build-release.yml?branch=main)](https://github.com/Student-Abhishekkumar/FoldStore/actions/workflows/build-release.yml)
[![Discovery](https://img.shields.io/github/actions/workflow/status/Student-Abhishekkumar/FoldStore/daily_discover.yml?branch=main)](https://github.com/Student-Abhishekkumar/FoldStore/actions/workflows/daily_discover.yml)
[![GitHub Pages](https://img.shields.io/github/deployments/Student-Abhishekkumar/FoldStore/github-pages)](https://student-abhishekkumar.github.io/FoldStore/catalog.json)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

A fast, zero-clutter, Play Store-style Android app powered by a **$0/month daily GitHub discovery engine**. Anime cel-shaded UI — Sakura Day (light) & Tokyo Night (dark) — across both the native Kotlin + Jetpack Compose app and the browser preview.

---

## 🚀 Get the APK

Download the latest release from **GitHub Releases**:

[📥 Download `app-release.apk` →](https://github.com/Student-Abhishekkumar/FoldStore/releases/latest)

Or install via terminal:

```bash
adb install app-release.apk
```

### Requirements
- **Android 8.0+** (API 26+) — builds target API 35
- **Install unknown apps** permission enabled in Settings for your browser/ADB

---

## 📱 What It Does

| Feature | Description |
|---------|-------------|
| **Top 10 by Stars** | Curates the top 10 highest-starred unique open-source Android apps per category from GitHub |
| **8 Categories** | Dev, Games, Media, Privacy, Reading, Social, System, Tools |
| **Trust Badges** | S-RANK (verified), A-RANK (trusted), NEW (fresh) — based on license, F-Droid listing, checksum, account age |
| **SHA-256 Verified** | Every APK download is checksum-verified before installation |
| **Auto-English** | Non-English app taglines auto-translated to crisp English (≤ 80 chars) |
| **Update Alerts** | "GET" → "UPDATE" → "OPEN" buttons based on installed vs catalog version |
| **Zero Clutter** | Full details live on GitHub — no walls of text |

---

## 🖼️ Anime Cel-Shaded UI

- **Sakura Day** — light theme with soft pinks
- **Tokyo Night** — dark theme with deep cyans and violets
- Crisp `★` star badges, `S-RANK` / `A-RANK` / `NEW` tier tags
- Hand-drawn cel-shaded cards with diagonal speed-slash accents
- Follows system dark/light theme automatically

---

## 🧠 Discovery Engine (`engine/`)

A Python script (`discover.py`) runs daily via GitHub Actions:

1. **Searches GitHub** for Android repos with **10k+ stars** per category
2. **F-Droid / IzzyOnDroid** lookup for package names, icons, and trust signals
3. **Trust scoring** — transparent 0–100 score per app (license, activity, checksum, maturity)
4. **Auto-translation** — non-English taglines → English (cached)
5. **Catalog output** — `catalog.json` + `meta.json`, deployed to GitHub Pages

```bash
# Run locally
python -m pytest engine/test_engine.py -v
python engine/discover.py --per-category 10 --out preview
python -m http.server 8000 --directory preview   # http://localhost:8000/
```

---

## 🌐 Hosting

Catalog is published to **GitHub Pages** at:

**https://student-abhishekkumar.github.io/FoldStore/catalog.json**

### Enable Pages (one-time)
1. Repo → **Settings → Pages** → Source: **GitHub Actions**
2. **Actions tab** → **Daily GitHub App Discovery** → **Run workflow**

The workflow runs nightly and regenerates the catalog from GitHub.

---

## 📦 Release Build & Updates

### Build (GitHub Actions → GitHub Releases)

| Trigger | What happens |
|---------|-------------|
| Push tag `v*` | Builds release APK → uploads to GitHub Release + auto-generated notes |
| `workflow_dispatch` | Manual release build from the Actions tab |

**Workflow:** `.github/workflows/build-release.yml`

### App Updates

Every time a user opens FoldStore:

1. Fetches fresh `catalog.json` from GitHub Pages
2. Compares installed app version against catalog version via `CatalogLogic.isUpdateAvailable()`
3. Shows **"GET" / "UPDATE" / "OPEN"** buttons per app
4. Tapping UPDATE downloads the APK, verifies SHA-256, and launches the system installer

To release an update to your own app:
1. Bump `versionCode`/`versionName` in `android/app/build.gradle.kts`
2. Tag & push: `git tag v1.1.0 && git push origin v1.1.0`
3. Workflow builds the new APK and publishes to Releases
4. Users see "UPDATE" on next catalog refresh

---

## 🛠️ Development

Open `android/` in **Android Studio**, let Gradle sync, then run on an emulator or device.

```powershell
# Local server for testing catalog changes
python -m http.server 8000 --directory preview
# Emulator: http://10.0.2.2:8000/catalog.json
# USB phone: adb reverse tcp:8000 tcp:8000 → http://localhost:8000/catalog.json
```

Run tests:

```powershell
python -m pytest engine/test_engine.py -v
```

---

## 📄 License

MIT License — see [LICENSE](LICENSE).

Third-party apps listed in the catalog retain their own licenses (shown per-app via trust badges).

---

**Built with Kotlin + Jetpack Compose · Python · GitHub Pages · GitHub Actions** · 🇯🇵 anime aesthetic