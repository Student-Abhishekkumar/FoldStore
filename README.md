# FoldStore — Open-Source Android App Store

[![Build](https://img.shields.io/github/actions/workflow/status/Student-Abhishekkumar/FoldStore/build-release.yml)](https://github.com/Student-Abhishekkumar/FoldStore/actions/workflows/build-release.yml)
[![Discovery](https://img.shields.io/github/actions/workflow/status/Student-Abhishekkumar/FoldStore/daily_discover.yml)](https://github.com/Student-Abhishekkumar/FoldStore/actions/workflows/daily_discover.yml)
[![Catalog](https://img.shields.io/badge/catalog-82%20apps%20·%2010k%2B%20stars-crimson)](https://github.com/Student-Abhishekkumar/FoldStore/blob/main/catalog.json)
[![GitHub Pages](https://img.shields.io/github/deployments/Student-Abhishekkumar/FoldStore/github-pages)](https://student-abhishekkumar.github.io/FoldStore/)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

> **A curated, zero-operations app store for the best open-source Android apps — every single one backed by 10,000+ GitHub stars.**

FoldStore is a native Kotlin + Jetpack Compose app in a premium **crimson red & gold** Material 3 Material You-inspired skin — phone-first, calm, and built for one-thumb browsing. Behind it sits a fully serverless engine on GitHub Actions that rediscovers the catalog every hour, scores its trustworthiness, and publishes it as a static JSON file. No servers. No databases. **$0/month.**

**[📥 Download the latest APK](https://github.com/Student-Abhishekkumar/FoldStore/releases/latest)** · **[🧭 Browse the live preview](https://student-abhishekkumar.github.io/FoldStore/)** · **[📄 Raw catalog](https://student-abhishekkumar.github.io/FoldStore/catalog.json)**

---

## 📥 Get the APK

Download the latest release from **GitHub Releases** (latest: **v1.6.0**):

[📥 Download `app-release.apk` →](https://github.com/Student-Abhishekkumar/FoldStore/releases/latest)

Or install over ADB:

```bash
adb install app-release.apk
```

**Requirements**
- Android 8.0+ (API 26+), targets API 35
- On Android 8+, allow **Install unknown apps** for FoldStore when prompted

---

## ✨ What Is FoldStore?

| | |
|---|---|
| **Strict 10k+ star floor** | Every app in the catalog has **at least 10,000 GitHub stars** — across every category, with no niche exceptions. |
| **Curated, not crowded** | Top apps per category, deduplicated, sorted by stars — not an endless sludge of SKETCHY APKs. |
| **Trust, computed** | A transparent 0–100 trust score from license, F-Droid/IzzyOnDroid listing, release activity, checksum availability, and account maturity. |
| **Checksum-verified installs** | Every APK download is verified against its SHA-256 **before** Android's installer ever sees it. |
| **Native installer, no detour** | Installs go straight into Android's `PackageInstaller` session — no browser hand-off. |
| **Installed-aware** | FoldStore remembers each installed app's real package name, so **Installed**, **OPEN**, and **UPDATE** just work. |
| **Update center** | A dedicated **Updates** tab with a live count badge lists every installed app whose catalog version is newer — plus an *"N app updates available"* banner with one-tap **Review**. |
| **Self-updating** | In-app banner checks GitHub Releases and updates FoldStore itself, directly from the app. |
| **Fresh hourly** | GitHub Actions rediscovers the catalog every hour and publishes it to GitHub Pages + raw GitHub. |

---

## 🎨 The Experience

FoldStore is **mobile-first Material 3** — designed for a phone held in one hand, not a desktop table.

- **Royal Ivory** (light) — warm ivory surfaces with deep crimson and antique gold
- **Midnight Velvet** (dark) — espresso-black surfaces lit by luminous red and gold
- **Trust colours** — verified = gold, trusted = crimson, fresh = bronze
- **Bottom navigation** with five tabs and a short, human title:
  - **Discover** — *Top apps*
  - **Trusted** — *Trusted picks*
  - **New** — *New arrivals*
  - **Updates** — *Updates available* (with a live count badge when newer APKs exist)
  - **Installed** — *Installed apps*
- **Update alerts everywhere** — an *"N app updates available"* banner with **Review** appears above the grid, each card's button becomes **UPDATE**, and the detail sheet shows *Update available: vX → vY*. When everything is current, the Updates tab says **All up to date**.
- **Search + category chips** for instant filtering
- **App detail sheet** — tagline, stars, license, trust checks, GitHub link, and a clear primary action: **GET → UPDATE → OPEN**
- **Self-update banner** — *"FoldStore vX.Y.Z available"* → **UPDATE**

---

## 🏛️ Architecture & Approach

### The philosophy

> **Keep the catalog stupidly simple, and push all the intelligence to the edges.**

FoldStore separates *what exists* from *what to do about it*:

1. **The catalog is data, not a service.** It is a plain, versioned JSON file anyone can fetch, cache, or mirror. There is no backend to run, no database to migrate, no API key to rotate.
2. **Discovery is a scheduled script.** GitHub Actions runs the Python engine hourly. Its only job is to *observe* GitHub and write a better catalog.
3. **The Android client is the runtime.** Version comparison, trust display, installed-state detection, update decisions, and checksum verification all happen on the device.
4. **Security is non-negotiable.** No checksum → no download → no install. Every APK is SHA-256 verified and blocked if the hash is missing or mismatched.

### The system at a glance

```mermaid
flowchart LR
    subgraph SRC["🌐 Public sources"]
        GH["GitHub Search API<br/>+ Releases"]
        SEED["engine/seeds.json"]
        DI["F-Droid + IzzyOnDroid<br/>indexes"]
    end

    subgraph ENGINE["🐍 Discovery engine · every hour"]
        D1["Collect candidates"]
        D2["Cross-check indexes<br/>package names + icons"]
        D3["Score trust<br/>0–100"]
        D4["Pick APK asset<br/>extract SHA-256"]
        D5["Translate taglines<br/>→ English"]
        D6["Validate schema"]
    end

    subgraph CI["⚙️ GitHub Actions"]
        W1["Run pytest"]
        W2["discover.py"]
        W3["Commit catalog.json<br/>to main"]
        W4["Deploy Pages<br/>site/"]
    end

    subgraph CLIENT["📱 Android client · Kotlin + Compose"]
        C1["CatalogRepository"]
        C2["CatalogLogic<br/>filter · versions"]
        C3["StoreViewModel<br/>StateFlow"]
        C4["StoreScreen<br/>Material 3 UI"]
        C5["ApkInstaller"]
        C6["InstallResultReceiver"]
    end

    GH --> D1
    SEED --> D1
    DI --> D2
    D1 --> D2 --> D3 --> D4 --> D5 --> D6
    D6 --> W2
    W1 --> W2 --> W3 --> W4
    W3 --> C1
    W4 --> C1
    C1 --> C2 --> C3 --> C4
    C4 -- "GET / UPDATE" --> C5
    C5 --> C6
```

### 1 · The discovery engine — `engine/`

A small, testable Python pipeline (with no hidden state) turns GitHub into a curated catalog.

```
seeds + GitHub Search ──▶ candidates ──▶ inspect repos ──▶ choose best APK
                                              │                  │
                                              ▼                  ▼
                                        trust score        SHA-256 digest
                                              │                  │
                                              └──────┬───────────┘
                                                     ▼
                                          catalog.json + meta.json
```

**How apps are found**

- **High-signal queries per category**, e.g. `topic:android (privacy OR vpn OR password) archived:false fork:false stars:>=10000`
- **Global sweeps** in Tools: `topic:android`, `android in:name`, `android in:description`, `topic:f-droid`, `topic:fdroid`, `topic:mobile-app`, `topic:android-app`
- **Curated seeds** (`engine/seeds.json`) so well-known apps are always considered
- Libraries and SDKs are filtered out — only installable Android apps make the cut

**Strict quality bar**

Every category shares the same floor: `DEFAULT_MIN_STARS = 10_000`. There are **no per-category exceptions** — if an app has fewer than 10k stars, it does not ship.

**How trust is earned**

Trust is a transparent 0–100 score; tiers are derived, never hand-waved:

| Signal | Points |
|---|---:|
| OSI-approved license | +20 |
| Listed on F-Droid / IzzyOnDroid | +25 |
| Mature GitHub account (180+ days) | +15 |
| Stable (non-prerelease) APK release | +15 |
| Activity + community (recent push, stars) | up to +15 |
| Published checksum | +10 |
| Low-traction fork penalty | −15 |

| Tier | Score | Meaning |
|---|---:|---|
| **verified** | 80–100 | Strong signal, typically index-verified |
| **trusted** | 55–79 | Solid, active, checksum-backed |
| **fresh** | 40–54 | Eligible for the *New* tab only |
| **rejected** | < 40 or archived | Never shipped |

**Why SHA-256 matters**

The engine extracts the checksum from GitHub's asset digest, release notes, or a `.sha256` asset. The Android client treats a missing checksum as a hard stop: **no checksum → blocked for safety**. The same rule applies to app installs *and* to FoldStore's self-update.

### 2 · The delivery layer — GitHub Actions, with zero servers

| Workflow | Trigger | What it does |
|---|---|---|
| `daily_discover.yml` | Hourly (`0 * * * *`) or manual | Runs tests → `discover.py --per-category 100 --out site` → commits `catalog.json` to `main` → deploys `site/` to Pages |
| `build-release.yml` | Tag `v*` or manual | Builds the signed release APK with a persistent keystore and publishes it + `FoldStore.sha256` to GitHub Releases |

**Auto-growing catalog**

Each category starts at up to 100 apps. If *any* category fills its current cap, the next hourly run grows the limit by 100 (100 → 200 → 300 → …) up to a safety cap of 500 per category. Discovery grows only when the supply genuinely demands it.

**Where the client reads from**

- **Primary + fallback URLs** are baked into `BuildConfig`; the repository tries the override/hosted URL first
- **`raw.githubusercontent.com/.../main/catalog.json`** serves the live catalog
- **GitHub Pages** serves the browser preview and the same `catalog.json`
- **Last-known-good cache** in app storage keeps FoldStore usable offline

### 3 · The Android client — Kotlin + Compose + MVVM

```
CatalogRepository ──▶ CatalogLogic ──▶ StoreViewModel ──▶ StoreScreen
   (network/cache)     (pure logic)     (StateFlow)        (Compose UI)
                                                    │
                                                    ├─▶ AppDetailSheet
                                                    └─▶ ApkInstaller ──▶ InstallResultReceiver
```

| Layer | File(s) | Responsibility |
|---|---|---|
| **Data** | `CatalogModels.kt` | Immutable `StoreApp`, `StoreAppUi`, `StoreTab`, `AppInstallState`, `SelfUpdateInfo` |
| **Data** | `CatalogRepository.kt` | Fetch primary → fallback → cache; resolve installed state; check GitHub Releases for self-update |
| **Logic** | `CatalogLogic.kt` | Pure functions: JSON parsing, version normalization/comparison, filtering (including the Updates tab), update counting, star formatting |
| **UI state** | `StoreViewModel.kt` | Single `StoreUiState` driven by `StateFlow`; actions for tab/category/search/install/open |
| **UI** | `ui/screens/` | `StoreScreen` (bottom nav, list, banners) and `AppDetailSheet` |
| **Theme** | `ui/theme/` | Material 3 colour scheme (Royal Ivory / Midnight Velvet), typography, trust-tier colours |
| **Install** | `ApkInstaller.kt` + `InstallResultReceiver.kt` | Download, verify, and hand off to Android's `PackageInstaller` |

**State flows in one direction.** Every user action updates `StoreUiState`; Compose re-renders from it. There is no hidden mutable UI state — logic stays testable in plain JVM unit tests.

### 4 · The install pipeline — native, verified, no browser

```
Tap GET / UPDATE
      │
      ▼
[1] Permission gate — canRequestPackageInstalls()
      │  no → open "Install unknown apps" settings for FoldStore
      ▼
[2] Stream APK to cache/apks/ while hashing (SHA-256), reporting progress
      │
      ├─ checksum missing?  → delete file, block
      ├─ hash mismatch?     → delete file, block
      ▼
[3] Read archive package name via PackageManager.getPackageArchiveInfo()
      │  persist id → packageName in SharedPreferences "foldstore_installed"
      ▼
[4] Create PackageInstaller session (MODE_FULL_INSTALL)
      │  stream APK into session, fsync
      ▼
[5] commit(PendingIntent → InstallResultReceiver)
      │
      ▼
[6] Receiver handles STATUS_PENDING_USER_ACTION
      │  → launches Android's system confirmation screen directly
      ▼
   STATUS_SUCCESS → "App installed"
```

**Why `PackageInstaller` instead of `ACTION_VIEW`?**
A plain `ACTION_VIEW` on an `apk` URI is *implicit* — some devices resolve it to a browser or download manager, which then hands off to the installer. Using a `PackageInstaller` session plus an explicit result receiver keeps the entire hand-off inside Android's native installer UI. No browser detour, no mystery downloads.

### 5 · The Installed tab — resolving the real package name

Android identifies installed apps by *package name*, while FoldStore's catalog is keyed by GitHub repo (`owner/repo`). The bridge is a three-step resolution chain:

```
catalog.package_name
       │  (F-Droid / IzzyOnDroid metadata — available when known)
       ▼
SharedPreferences "foldstore_installed"  (recorded at download time)
       │
       ▼
inspect cached APK with getPackageArchiveInfo()  (backfill for older installs)
```

Once resolved, FoldStore checks the device's `PackageManager` for that package:

- package **not present** → **GET**
- package present, installed version older → **UPDATE** (downloads the new APK)
- package present and current → **OPEN** (launches the app's real launch intent)

Apps installed before the tracking existed are backfilled from their cached APK, and the Installed tab reflects the live device state.

### 6 · Update availability for catalog apps

The engine refreshes every app's latest GitHub release hourly, so a catalog entry's `version` can move ahead of what is installed on the phone. Every catalog load (including `onResume` after installing or updating an app) runs the same comparison:

```
CatalogRepository.decorateWithInstallState()
  resolvedPackageName + PackageManager installed versionName
        │
        ▼
CatalogLogic.isUpdateAvailable(installedVersion, catalog.version)
        │
        ├── false → AppInstallState.INSTALLED         → OPEN
        └── true  → AppInstallState.UPDATE_AVAILABLE  → UPDATE
                                │
                                ├─ Updates tab lists it (live badge count)
                                ├─ catalog-wide banner: "N app updates available"
                                ├─ card / detail button becomes UPDATE ("Update APK")
                                └─ detail sheet: "Update available: vX → vY"
```

Tapping **UPDATE** runs the exact same checksum-verified install pipeline (download → SHA-256 verify → `PackageInstaller` session → native confirmation). When the user returns to FoldStore, the package manager reports the new version and the app flips to **OPEN**, disappearing from the Updates tab. `CatalogLogic.updateAvailableCount()` keeps the badge, banner, and empty-state logic pure and unit-tested.

### 7 · In-app self-update

On launch/resume (and force-checked on pull-to-refresh, throttled to once every 30 minutes), FoldStore queries GitHub Releases:

```
GET /repos/Student-Abhishekkumar/FoldStore/releases/latest
      │
      ▼
Compare tag vs BuildConfig.VERSION_NAME
      │  newer → banner: "FoldStore vX.Y.Z available"
      ▼
Resolve SHA-256: asset.digest  →  FoldStore.sha256 asset
      ▼
Reuse the exact same ApkInstaller pipeline (verify → session → native UI)
```

The release workflow signs every build with a **persistent keystore** (secret `FOLDSTORE_KEYSTORE_BASE64`, or the committed CI fallback), so updates install *over* the existing app instead of failing with a signature mismatch. CI injects an increasing `versionCode` (`github.run_number`) and the tag-derived `versionName` on every release.

---

## 🗂️ Repository Map

```
foldstore/
├── engine/                     # 🐍 Python discovery engine
│   ├── discover.py             #   orchestration, GitHub search, catalog assembly
│   ├── trust.py                #   trust scoring + schema validation
│   ├── icons.py                #   categories, names, icon resolution
│   ├── translate.py            #   English tagline translation (cached)
│   ├── seeds.json              #   curated high-star seed repos
│   └── test_engine.py          #   15 pytest checks (incl. strict 10k floor)
├── android/                    # 📱 Kotlin + Jetpack Compose app
│   └── app/src/main/java/com/foldstore/
│       ├── MainActivity.kt
│       ├── data/               #   models, repository, logic, installer, receiver
│       └── ui/                 #   ViewModel, screens, Material 3 theme
├── catalog.json                # 📄 Live catalog (committed hourly)
├── preview/index.html          # 🧭 Static browser preview
├── site/                       # 🌐 GitHub Pages output (catalog + preview)
└── .github/workflows/          # ⚙️ Hourly discovery + release builds
```

---

## 🧠 Discovery Rules, in Plain English

1. **Search widely, keep only apps.** GitHub queries by category, plus global sweeps and curated seeds. Descriptions that mark a project as a library/SDK/framework are excluded.
2. **Require 10,000+ stars, always.** Every category uses the same floor. No exceptions for niche categories.
3. **Cross-check open indexes.** F-Droid and IzzyOnDroid supply package names, listings, and trust signals.
4. **Score trust transparently.** A 0–100 score from license, listing, account age, release stability, activity, and checksum — mapped to `verified` / `trusted` / `fresh`.
5. **Ship only installable, checksum-backed releases.** The engine picks the best universal APK asset and extracts or requires a SHA-256.
6. **Write clean English.** Non-English taglines are translated and capped at ≤ 80 characters.
7. **Deduplicate by repo.** One app, one entry; sorted by stars within each category.
8. **Validate before publishing.** Every generated catalog is schema-checked in tests and at build time.

---

## 🛠️ Local Development

### Engine

```powershell
python -m pytest engine/test_engine.py -v
python engine/discover.py --per-category 100 --previous-catalog catalog.json --out preview
python -m http.server 8000 --directory preview   # http://localhost:8000/
```

Set `GITHUB_TOKEN` to avoid GitHub API rate limits during a full local discovery run.

### Android

Open `android/` in **Android Studio**, let Gradle sync, and run on a device or emulator.

```powershell
cd android
./gradlew :app:compileDebugKotlin :app:testDebugUnitTest
```

Debug builds use the hosted catalog by default, so they work on a real phone with no local server. To test against a local server instead:

```powershell
# Emulator (10.0.2.2 = host machine)
./gradlew assembleDebug -Pfoldstore.catalogUrl=http://10.0.2.2:8000/catalog.json
# USB phone (run `adb reverse tcp:8000 tcp:8000` first)
./gradlew assembleDebug -Pfoldstore.catalogUrl=http://127.0.0.1:8000/catalog.json
# Phone on the same Wi-Fi
./gradlew assembleDebug -Pfoldstore.catalogUrl=http://192.168.1.50:8000/catalog.json
```

Cleartext HTTP is permitted only in debug builds; release builds are HTTPS-only.

### Cutting a release

```bash
git tag v1.5.0
git push origin v1.5.0
```

The build workflow compiles the release APK, computes `FoldStore.sha256`, and publishes both to GitHub Releases. Users on older versions see the in-app update banner on their next refresh.

---

## 📄 License

MIT License — see [LICENSE](LICENSE).

Third-party apps listed in the catalog retain their own licenses (shown per app via trust metadata).

---

**Built with Kotlin + Jetpack Compose · Python · GitHub Actions · GitHub Pages** — curated open source, crimson & gold.
