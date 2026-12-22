# FoldStore — Anime Open-Source Mobile App Store

[![Build](https://img.shields.io/github/actions/workflow/status/Student-Abhishekkumar/FoldStore/build-release.yml)](https://github.com/Student-Abhishekkumar/FoldStore/actions/workflows/build-release.yml)
[![Discovery](https://img.shields.io/github/actions/workflow/status/Student-Abhishekkumar/FoldStore/daily_discover.yml)](https://github.com/Student-Abhishekkumar/FoldStore/actions/workflows/daily_discover.yml)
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
| **Top by Stars** | Curates up to 100 (auto-growing to 500) highest-starred unique open-source Android apps per category from GitHub |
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

A Python script (`discover.py`) runs hourly via GitHub Actions (03:00 UTC was the old daily schedule; now `0 * * * *`):

1. **Searches GitHub** for Android repos with **10k+ stars** per category
2. **F-Droid / IzzyOnDroid** lookup for package names, icons, and trust signals
3. **Trust scoring** — transparent 0–100 score per app (license, activity, checksum, maturity)
4. **Auto-translation** — non-English taglines → English (cached)
5. **Catalog output** — `catalog.json` + `meta.json`, deployed to GitHub Pages

```bash
# Run locally
python -m pytest engine/test_engine.py -v
python engine/discover.py --per-category 100 --previous-catalog catalog.json --out preview
python -m http.server 8000 --directory preview   # http://localhost:8000/
```

---

## 🌐 Hosting

Catalog is published to **GitHub Pages** at:

https://student-abhishekkumar.github.io/FoldStore/catalog.json

### Enable Pages (one-time)
1. Repo → **Settings** → **Pages** → Source: GitHub Actions
2. Actions tab → Daily GitHub App Discovery → Run workflow

The workflow runs hourly, regenerates the catalog from GitHub, commits it to `catalog.json` on
`main` (which the app fetches via raw.githubusercontent.com), and deploys the web preview to Pages.
If any category fills the current per-category limit, the next run auto-grows by 100 apps per
category (100 → 200 → … up to the 500-per-category safety cap).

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

### In-app self-update (FoldStore itself)

On launch/resume (throttled to once every 30 min, or immediately on manual refresh) FoldStore
queries GitHub Releases (`/releases/latest`). If the release tag is newer than the installed
`versionName`, a banner appears at the top: **"FoldStore vX.Y.Z available"**. Tapping
**UPDATE** downloads `app-release.apk`, verifies its SHA-256 (GitHub asset digest, falling back
to `FoldStore.sha256`), and opens Android's installer — no browser/GitHub download needed.

**Persistent signing key (required so updates install over the existing app):** CI builds must
use the same keystore every time. The workflow uses `FOLDSTORE_KEYSTORE_BASE64` when that secret
exists; otherwise it falls back to the CI keystore committed at
`android/ci/foldstore-release.keystore.b64`. That fallback needs no GitHub setup, but because
this repository is public the key is public too — anyone could sign a fake APK with the same
package name (they still cannot publish to this repo's Releases). To move to a private key
later, set the secrets below; the signing certificate will change once, so uninstall/reinstall
once at that point.

Private-key setup (optional, recommended for real distribution):

```powershell
keytool -genkeypair -v -keystore foldstore-release.keystore -storepass <password> `
  -alias foldstore -keypass <password> -keyalg RSA -keysize 2048 -validity 9125 `
  -dname "CN=FoldStore,O=FoldStore,C=US"
[Convert]::ToBase64String([IO.File]::ReadAllBytes("foldstore-release.keystore")) |
  Set-Content foldstore-release.keystore.b64
```

Add these GitHub **Settings → Secrets and variables → Actions** secrets:
`FOLDSTORE_KEYSTORE_BASE64` (contents of the `.b64` file), `FOLDSTORE_KEYSTORE_PASSWORD`,
`FOLDSTORE_KEY_ALIAS` (`foldstore`), `FOLDSTORE_KEY_PASSWORD`. Keep the keystore file private.

CI injects `FOLDSTORE_VERSION_CODE=github.run_number` and
`FOLDSTORE_VERSION_NAME=<tag without v>` (tag builds) or `1.0.<run_number>` (manual dispatch) so
every release is strictly newer. The first build after switching to a persistent key needs one
manual uninstall/reinstall (older APKs were signed with throwaway keys); every later release
updates in place from inside the app.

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
```

Debug builds use the hosted catalog by default, so they work on a real phone with no local
server. To test against a local server instead, pass a catalog URL override (the hosted catalog
stays as fallback):

```powershell
# Emulator (10.0.2.2 is the emulator's alias for the host PC)
./gradlew assembleDebug -Pfoldstore.catalogUrl=http://10.0.2.2:8000/catalog.json
# USB phone: run `adb reverse tcp:8000 tcp:8000` first
./gradlew assembleDebug -Pfoldstore.catalogUrl=http://127.0.0.1:8000/catalog.json
# Phone on the same Wi-Fi (use your PC's LAN IP; allow port 8000 through the firewall)
./gradlew assembleDebug -Pfoldstore.catalogUrl=http://192.168.1.50:8000/catalog.json
```

You can also put `foldstore.catalogUrl=...` in `android/local.properties` (git-ignored). Cleartext
HTTP is only permitted in debug builds; release builds are HTTPS-only.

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