"""Hourly GitHub discovery engine for FoldStore.

Selects the top N (default 100) unique, highest-starred open-source mobile apps
per category from GitHub, cross-checks F-Droid / IzzyOnDroid indexes, resolves
crisp icons, auto-translates non-English taglines to English (capped <= 80 chars),
and emits static `catalog.json` + `meta.json`.

When `--previous-catalog` is given, the per-category limit auto-grows by
`--auto-grow-step` as soon as any category fills the previous limit (capped by
`--max-per-category`).

Usage:
    python engine/discover.py --per-category 100 --previous-catalog catalog.json --out preview
    python engine/discover.py --dry-run --per-category 3
"""

from __future__ import annotations

import argparse
import datetime as dt
import json
import os
import re
import sys
import time
from collections import defaultdict
from pathlib import Path
from typing import Any

import requests

if __package__ in (None, ""):
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    from icons import (
        classify_category,
        pretty_app_name,
        resolve_icon_url,
        sanitize_tagline,
    )
    from translate import EnglishTranslator
    from trust import (
        compute_trust_score,
        extract_sha256,
        has_checksum_asset,
        pick_best_apk_asset,
        validate_catalog,
    )
else:
    from .icons import (
        classify_category,
        pretty_app_name,
        resolve_icon_url,
        sanitize_tagline,
    )
    from .translate import EnglishTranslator
    from .trust import (
        compute_trust_score,
        extract_sha256,
        has_checksum_asset,
        pick_best_apk_asset,
        validate_catalog,
    )

GITHUB_API = "https://api.github.com"
FDROID_INDEX_URL = "https://f-droid.org/repo/index-v1.json"
IZZY_INDEX_URL = "https://apt.izzysoft.de/fdroid/repo/index-v1.json"
DEFAULT_SEEDS_PATH = Path(__file__).resolve().parent / "seeds.json"

# Repositories whose description marks them as a library/SDK rather than an
# installable Android app. They sometimes ship a sample APK release, so they
# would otherwise slip into the catalog (e.g. image-loading or media-player
# libraries). Keep the pattern narrow so app descriptions that merely mention
# a "material design library" are not excluded.
_NON_APP_DESC_RE = re.compile(
    r"\bloading library\b"
    r"|\blibrary (designed )?for\b"
    r"|\b(is|are) (an? )?(open[- ]source )?(library|sdk|framework|plugin|binding|bindings)\b"
    r"|\bfor flutter\b",
    re.IGNORECASE,
)


def looks_like_library(description: str | None) -> bool:
    """Return True when a repo description clearly describes a library/SDK, not an app."""
    return bool(_NON_APP_DESC_RE.search(description or ""))

ALL_CATEGORIES = (
    "Productivity",
    "Media",
    "Music",
    "Art",
    "Privacy",
    "Tools",
    "Reading",
    "Finance",
    "Social",
    "Dev",
    "Games",
    "System",
)

# Star floor per category: every category requires 10k+ GitHub stars, with no
# niche exceptions (all apps must clear the same quality bar).
DEFAULT_MIN_STARS = 10000
CATEGORY_MIN_STARS: dict[str, int] = {
    category: DEFAULT_MIN_STARS for category in ALL_CATEGORIES
}

# High-signal GitHub search queries per category sorted by stars descending.
# `{stars}` is replaced with the category's star floor. GitHub search allows at
# most 5 boolean operators per query, so each list has <=5 OR terms.
CATEGORY_QUERIES: tuple[tuple[str, str, int], ...] = (
    ("Productivity", "topic:android (notes OR todo OR calendar OR planner) archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    ("Media", "topic:android (music OR video OR player OR podcast OR gallery) archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    ("Music", "topic:android (music OR audio OR podcast OR mp3 OR equalizer) archived:false fork:false stars:>={stars}", CATEGORY_MIN_STARS["Music"]),
    ("Art", "topic:android (drawing OR painting OR sketch OR illustration OR pixel-art) archived:false fork:false stars:>={stars}", CATEGORY_MIN_STARS["Art"]),
    ("Privacy", "topic:android (privacy OR vpn OR password OR authenticator OR encrypted) archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    ("Reading", "topic:android (reader OR ebook OR manga OR rss OR epub) archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    ("Finance", "topic:android (expense OR budget OR finance OR wallet) archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    ("Social", "topic:android (chat OR messenger OR matrix OR mastodon OR email) archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    ("Dev", "topic:android (terminal OR git OR ssh OR markdown OR code) archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    ("Games", "topic:android (emulator OR game OR retro OR chess) archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    ("System", "topic:android (launcher OR keyboard OR backup OR shizuku OR file-manager) archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    ("Tools", "topic:android topic:open-source archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    # Broader sweeps catch real apps whose descriptions mention Android without
    # carrying the `android` topic. The trust/APK checks and star floor still apply.
    ("Tools", "android in:description archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    ("Tools", "android in:name archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    ("Tools", "topic:android-app archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    ("Tools", "topic:f-droid archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    ("Tools", "topic:fdroid archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
    ("Tools", "topic:mobile-app archived:false fork:false stars:>={stars}", DEFAULT_MIN_STARS),
)


class GitHubClient:
    """Thin GitHub REST API client with safe rate-limit handling."""

    def __init__(self, token: str | None = None, timeout: int = 15) -> None:
        self.timeout = timeout
        self.session = requests.Session()
        # GitHub search API is rate-limited per minute (30/min authenticated,
        # 10/min unauthenticated). Pace search calls so multi-page scans stay safe.
        self._search_min_interval = 2.1 if token else 6.5
        self._last_search_ts = 0.0
        headers = {
            "Accept": "application/vnd.github+json",
            "X-GitHub-Api-Version": "2022-11-28",
            "User-Agent": "FoldStore-Discovery/2.0",
        }
        if token:
            headers["Authorization"] = f"Bearer {token}"
        self.session.headers.update(headers)
        self.authenticated = bool(token)
        self.requests_made = 0
        self.search_requests = 0
        self.core_rate_limited = False
        self.search_rate_limited = False

    def get_json(self, url: str, params: dict[str, Any] | None = None) -> tuple[int, Any]:
        is_search = "/search/" in url
        if is_search and self.search_rate_limited:
            return 429, None
        if not is_search and self.core_rate_limited:
            return 429, None
        if is_search and not self.authenticated and self.search_requests >= 50:
            if not self.search_rate_limited:
                self.search_rate_limited = True
                print(
                    "[discover] GitHub unauthenticated search limit (50) reached; "
                    "set GITHUB_TOKEN env var for 5,000 req/hr quota for full coverage.",
                    file=sys.stderr,
                )
            return 429, None

        if is_search:
            wait = self._search_min_interval - (time.monotonic() - self._last_search_ts)
            if wait > 0:
                time.sleep(wait)
            self._last_search_ts = time.monotonic()
        self.requests_made += 1
        if is_search:
            self.search_requests += 1
        resp = self.session.get(url, params=params, timeout=self.timeout)
        remaining = resp.headers.get("X-RateLimit-Remaining")
        if resp.status_code in (403, 429) and remaining == "0":
            reset_ts = int(resp.headers.get("X-RateLimit-Reset", "0"))
            wait_s = max(0, reset_ts - int(time.time()))
            bucket = "search" if is_search else "core"
            print(
                f"[rate-limit] GitHub {bucket} limit hit (resets in {wait_s}s). "
                "Set GITHUB_TOKEN env var for 5,000 core / 30 search req limits.",
                file=sys.stderr,
            )
            if is_search:
                self.search_rate_limited = True
            else:
                self.core_rate_limited = True
            return resp.status_code, None
        if resp.status_code == 200:
            return 200, resp.json()
        return resp.status_code, None

    @property
    def rate_limited(self) -> bool:
        return self.core_rate_limited

    def head_ok(self, url: str) -> bool:
        resp = self.session.head(url, timeout=6, allow_redirects=True)
        if resp.status_code == 200:
            ctype = resp.headers.get("Content-Type", "").lower()
            return "image" in ctype or "octet-stream" in ctype or url.lower().endswith(".png")
        return False


def _normalize_repo_url(url: str | None) -> str:
    if not url:
        return ""
    cleaned = url.strip().lower().rstrip("/")
    if cleaned.endswith(".git"):
        cleaned = cleaned[:-4]
    return cleaned


def load_fdroid_lookup(skip: bool = False) -> dict[str, dict[str, str]]:
    """Map normalized github URL -> {package_name, icon_url, source, apk_url, ...}.

    Also captures each app's newest F-Droid package (APK file name, SHA-256,
    size, version) from the index ``packages`` table, so repos that ship no
    GitHub release APK can still enter the catalog via their F-Droid APK
    (the 10k+ star floor and all other filters still apply).
    """
    if skip:
        return {}
    lookup: dict[str, dict[str, str]] = {}
    sources = (
        ("f-droid", FDROID_INDEX_URL, "https://f-droid.org/repo/icons/", "https://f-droid.org/repo/"),
        ("izzyondroid", IZZY_INDEX_URL, "https://apt.izzysoft.de/fdroid/repo/icons/", "https://apt.izzysoft.de/fdroid/repo/"),
    )
    for source_name, index_url, icon_base, apk_base in sources:
        try:
            resp = requests.get(index_url, timeout=30, headers={"User-Agent": "FoldStore-Discovery/2.0"})
            if resp.status_code != 200:
                print(f"[fdroid] Skipping {source_name} (HTTP {resp.status_code})", file=sys.stderr)
                continue
            data = resp.json()
            packages = data.get("packages") or {}
            for app in data.get("apps", []):
                src = _normalize_repo_url(app.get("sourceCode"))
                if "github.com/" not in src:
                    continue
                icon_file = app.get("icon")
                icon_url = f"{icon_base}{icon_file}" if icon_file else ""
                if src not in lookup:
                    entry: dict[str, str] = {
                        "package_name": str(app.get("packageName", "")),
                        "icon_url": icon_url,
                        "source": source_name,
                    }
                    pkg_entries = packages.get(str(app.get("packageName", ""))) or []
                    if pkg_entries:
                        latest_pkg = max(
                            pkg_entries, key=lambda p: int(p.get("versionCode") or 0)
                        )
                        apk_name = str(latest_pkg.get("apkName") or "")
                        if apk_name:
                            entry["apk_url"] = apk_base + apk_name
                            entry["version"] = str(latest_pkg.get("versionName") or "")
                            if str(latest_pkg.get("hashType") or "").lower() == "sha256":
                                entry["apk_sha256"] = str(latest_pkg.get("hash") or "")
                            try:
                                entry["apk_size_mb"] = str(
                                    round(int(latest_pkg.get("size") or 0) / (1024 * 1024), 1)
                                )
                            except (TypeError, ValueError):
                                pass
                    lookup[src] = entry
            print(f"[fdroid] Loaded {source_name} index ({len(lookup)} GitHub mappings)")
        except Exception as exc:
            print(f"[fdroid] Failed loading {source_name}: {exc}", file=sys.stderr)
    return lookup


def discover_candidate_repos(
    client: GitHubClient,
    per_category: int,
    seed_file: Path | None = None,
) -> list[dict[str, Any]]:
    """Collect unique top-starred candidate repositories across every mobile category."""
    candidates: dict[str, dict[str, Any]] = {}

    def add_repo(repo: dict[str, Any]) -> None:
        full_name = str(repo.get("full_name", "")).strip()
        if not full_name:
            return
        key = full_name.lower()
        existing = candidates.get(key)
        if not existing or int(repo.get("stargazers_count", 0)) > int(existing.get("stargazers_count", 0)):
            candidates[key] = repo

    # 1. Category-specific searches sorted by GitHub stars descending.
    # Search deeper (up to GitHub's 1000-result cap) as per_category grows.
    wanted = min(1000, max(50, per_category * 2))
    search_per_page = min(100, wanted)
    search_pages = max(1, (wanted + search_per_page - 1) // search_per_page)
    for _cat, query_template, min_stars in CATEGORY_QUERIES:
        if client.rate_limited:
            break
        query = query_template.format(stars=min_stars)
        for page in range(1, search_pages + 1):
            status, data = client.get_json(
                f"{GITHUB_API}/search/repositories",
                params={
                    "q": query,
                    "sort": "stars",
                    "order": "desc",
                    "per_page": search_per_page,
                    "page": page,
                },
            )
            if status != 200 or not isinstance(data, dict):
                break
            items = data.get("items", [])
            for item in items:
                add_repo(item)
            if len(items) < search_per_page:
                break

    # 1b. Broad global search: all Android repos with 10k+ stars, any category.
    if not client.rate_limited:
        for page in range(1, 4):
            status, data = client.get_json(
                f"{GITHUB_API}/search/repositories",
                params={
                    "q": "topic:android archived:false fork:false stars:>=10000",
                    "sort": "stars",
                    "order": "desc",
                    "per_page": 100,
                    "page": page,
                },
            )
            if status != 200 or not isinstance(data, dict):
                break
            items = data.get("items", [])
            for item in items:
                add_repo(item)
            if len(items) < 100:
                break

    # 1c. Broad text search: repos that mention Android in name/description
    # but carry no android topic (still strictly 10k+ stars).
    if not client.rate_limited:
        for page in range(1, 3):
            status, data = client.get_json(
                f"{GITHUB_API}/search/repositories",
                params={
                    "q": "android in:name,description archived:false fork:false stars:>=10000",
                    "sort": "stars",
                    "order": "desc",
                    "per_page": 100,
                    "page": page,
                },
            )
            if status != 200 or not isinstance(data, dict):
                break
            items = data.get("items", [])
            for item in items:
                add_repo(item)
            if len(items) < 100:
                break

    # 1d. Generic top-starred search (>=10k, no Android keywords): catches
    # downloadable apps whose repo metadata never mentions Android.
    # The APK-asset + library filters downstream keep this safe.
    if not client.rate_limited:
        for page in range(1, 6):
            status, data = client.get_json(
                f"{GITHUB_API}/search/repositories",
                params={
                    "q": "archived:false fork:false stars:>=10000",
                    "sort": "stars",
                    "order": "desc",
                    "per_page": 100,
                    "page": page,
                },
            )
            if status != 200 or not isinstance(data, dict):
                break
            items = data.get("items", [])
            for item in items:
                add_repo(item)
            if len(items) < 100:
                break

    # 2. Rising repos created in the last year (10k floor still applies), so
    # new hits that crossed the star threshold recently also surface quickly.
    now = dt.datetime.now(dt.timezone.utc)
    since_365d = (now - dt.timedelta(days=365)).strftime("%Y-%m-%d")
    if not client.rate_limited:
        status, data = client.get_json(
            f"{GITHUB_API}/search/repositories",
            params={
                "q": f"topic:android-app archived:false fork:false created:>{since_365d} stars:>=10000",
                "sort": "stars",
                "order": "desc",
                "per_page": 50,
            },
        )
        if status == 200 and isinstance(data, dict):
            for item in data.get("items", []):
                add_repo(item)

    # 3. Trusted known mobile seeds (ensures famous apps are always considered).
    if seed_file and seed_file.exists():
        try:
            seed_list = json.loads(seed_file.read_text(encoding="utf-8"))
        except Exception:
            seed_list = []
        for full_name in seed_list:
            if client.rate_limited:
                break
            if full_name.lower() in candidates:
                continue
            status, repo = client.get_json(f"{GITHUB_API}/repos/{full_name}")
            if status == 200 and isinstance(repo, dict):
                add_repo(repo)

    # Always inspect highest-starred unique repos first!
    ordered = list(candidates.values())
    ordered.sort(key=lambda r: int(r.get("stargazers_count", 0)), reverse=True)
    return ordered


def resolve_per_category(
    previous_catalog: dict[str, Any] | None,
    requested: int,
    grow_step: int = 100,
    max_per_category: int = 500,
) -> int:
    """Compute the effective per-category limit, auto-growing when the cap is full.

    Starts from max(requested, previous catalog's per_category). If any category in
    the previous catalog already reached that limit (i.e. the limit was touched),
    increases it by [grow_step], capped at [max_per_category] (0 = no cap).
    """
    requested = max(1, int(requested))
    limit = requested
    if isinstance(previous_catalog, dict):
        try:
            prev_limit = int(previous_catalog.get("per_category") or 0)
        except (TypeError, ValueError):
            prev_limit = 0
        limit = max(limit, prev_limit)
        counts: dict[str, int] = defaultdict(int)
        for app in previous_catalog.get("apps") or []:
            if isinstance(app, dict):
                counts[str(app.get("category") or "Tools")] += 1
        if grow_step > 0 and counts and max(counts.values()) >= limit:
            limit += int(grow_step)
    if max_per_category and limit > max_per_category:
        limit = max_per_category
    return max(1, limit)


def select_top_unique_per_category(
    apps: list[dict[str, Any]],
    per_category: int = 10,
) -> list[dict[str, Any]]:
    """Keep up to [per_category] unique highest-starred apps per category, sorted by stars desc."""
    seen_ids: set[str] = set()
    by_cat: dict[str, list[dict[str, Any]]] = defaultdict(list)

    # Sort all valid apps by GitHub stars descending first.
    ranked = sorted(
        apps,
        key=lambda a: (int(a.get("stars", 0)), int(a.get("trust_score", 0))),
        reverse=True,
    )

    for app in ranked:
        app_id = str(app.get("id", "")).lower()
        if not app_id or app_id in seen_ids:
            continue
        cat = str(app.get("category") or "Tools")
        if len(by_cat[cat]) >= per_category:
            continue
        seen_ids.add(app_id)
        by_cat[cat].append(app)

    selected: list[dict[str, Any]] = []
    for cat_apps in by_cat.values():
        selected.extend(cat_apps)

    # Final global sort for the "All" tab: GitHub stars descending.
    selected.sort(
        key=lambda a: (int(a.get("stars", 0)), int(a.get("trust_score", 0))),
        reverse=True,
    )
    return selected


def _find_release_with_apk(
    client: GitHubClient,
    full_name: str,
    latest_release: dict[str, Any] | None,
) -> tuple[dict[str, Any] | None, dict[str, Any] | None, list[dict[str, Any]]]:
    """Return the newest release that actually ships an installable APK.

    The latest release is checked first. Some projects publish a
    source-only (or metadata-only) latest release while their previous
    releases still ship APKs — without this fallback those apps silently
    drop out of the catalog for one hourly run (e.g. Ente). Only called
    when the latest release has no usable APK asset, so the extra API
    call is rare.
    """
    if isinstance(latest_release, dict):
        assets = latest_release.get("assets") or []
        picked = pick_best_apk_asset(assets)
        if picked:
            return latest_release, picked, assets

    status, releases = client.get_json(
        f"{GITHUB_API}/repos/{full_name}/releases", params={"per_page": 10}
    )
    if status == 200 and isinstance(releases, list):
        for rel in releases:
            if not isinstance(rel, dict) or rel.get("draft"):
                continue
            if isinstance(latest_release, dict) and rel.get("id") == latest_release.get("id"):
                continue
            rel_assets = rel.get("assets") or []
            picked = pick_best_apk_asset(rel_assets)
            if picked:
                return rel, picked, rel_assets

    fallback_assets = (latest_release.get("assets") or []) if isinstance(latest_release, dict) else []
    return latest_release, None, fallback_assets


def process_repository(
    client: GitHubClient,
    repo: dict[str, Any],
    fdroid_lookup: dict[str, dict[str, str]],
    owner_age_cache: dict[str, str | None],
    translator: EnglishTranslator,
    now: dt.datetime,
) -> dict[str, Any] | None:
    """Inspect a candidate repo's latest release, trust score, icon URL, and English tagline."""
    full_name = str(repo.get("full_name", "")).strip()
    if not full_name or "/" not in full_name or repo.get("archived"):
        return None

    raw_description = str(repo.get("description") or "")
    if looks_like_library(raw_description):
        return None

    stars = int(repo.get("stargazers_count", 0))
    category = classify_category(repo.get("description"), repo.get("topics") or [], repo.get("name"))
    # Strict 10k+ star floor for every category (no niche exceptions).
    if stars < CATEGORY_MIN_STARS.get(category, DEFAULT_MIN_STARS):
        return None

    owner_info = repo.get("owner") or {}
    owner_login = str(owner_info.get("login", full_name.split("/")[0]))
    avatar_url = str(owner_info.get("avatar_url", ""))
    github_url = str(repo.get("html_url", f"https://github.com/{full_name}"))
    default_branch = str(repo.get("default_branch", "main"))

    status, release = client.get_json(f"{GITHUB_API}/repos/{full_name}/releases/latest")
    if status not in (200, 404) or (status == 200 and not isinstance(release, dict)):
        return None

    # Newest release that actually ships an APK (latest may be source-only).
    # Peek at the latest release first so F-Droid-listed repos with no
    # GitHub APK don't waste a releases-list API call.
    assets = (release.get("assets") or []) if isinstance(release, dict) else []
    apk_asset = pick_best_apk_asset(assets)
    if not apk_asset:
        fdroid_pre = fdroid_lookup.get(_normalize_repo_url(github_url))
        if fdroid_pre and fdroid_pre.get("apk_url"):
            release = {
                "tag_name": fdroid_pre.get("version") or "latest",
                "published_at": "",
                "body": "",
                "prerelease": False,
            }
            try:
                fdroid_size = int(round(float(fdroid_pre.get("apk_size_mb") or 0) * 1024 * 1024))
            except (TypeError, ValueError):
                fdroid_size = 0
            apk_asset = {"browser_download_url": fdroid_pre["apk_url"], "size": fdroid_size}
            assets = []
        else:
            release, apk_asset, assets = _find_release_with_apk(
                client, full_name, release if status == 200 else None
            )
    if not release or not apk_asset:
        return None

    if owner_login not in owner_age_cache:
        u_status, user_data = client.get_json(f"{GITHUB_API}/users/{owner_login}")
        owner_age_cache[owner_login] = (
            user_data.get("created_at") if (u_status == 200 and isinstance(user_data, dict)) else None
        )
    account_created_at = owner_age_cache[owner_login]

    license_obj = repo.get("license") or {}
    license_spdx = license_obj.get("spdx_id")
    if license_spdx == "NOASSERTION":
        license_spdx = None

    fdroid_entry = fdroid_lookup.get(_normalize_repo_url(github_url))
    fdroid_listed = fdroid_entry is not None
    release_body = str(release.get("body") or "")
    sha256 = extract_sha256(apk_asset, release_body=release_body, asset_list=assets) or str(
        (fdroid_entry or {}).get("apk_sha256") or ""
    )
    checksum_present = bool(sha256) or has_checksum_asset(assets)

    score, tier, checks = compute_trust_score(
        license_spdx=license_spdx,
        fdroid_listed=fdroid_listed,
        account_created_at=account_created_at,
        has_apk_release=True,
        is_prerelease=bool(release.get("prerelease", False)),
        has_checksum=checksum_present,
        pushed_at=repo.get("pushed_at"),
        stars=stars,
        archived=bool(repo.get("archived", False)),
        fork=bool(repo.get("fork", False)),
        now=now,
    )
    if tier == "rejected":
        return None

    raw_desc = str(repo.get("description") or "")
    # Clean first, translate to English if non-English, then enforce 80-char cap.
    cleaned_desc = sanitize_tagline(raw_desc, max_len=240)
    english_desc = translator.to_english(cleaned_desc, category=category)
    tagline = sanitize_tagline(english_desc, max_len=80) or f"Open-source {category} app for Android."

    icon_url = resolve_icon_url(
        owner_repo=full_name,
        default_branch=default_branch,
        avatar_url=avatar_url,
        head_check=client.head_ok,
        fdroid_icon_url=(fdroid_entry or {}).get("icon_url") or None,
    )

    apk_size_bytes = int(apk_asset.get("size", 0))
    apk_size_mb = round(apk_size_bytes / (1024 * 1024), 1) if apk_size_bytes > 0 else 0.0

    return {
        "id": full_name,
        "name": pretty_app_name(str(repo.get("name", full_name.split("/")[1]))),
        "developer": owner_login,
        "tagline": tagline,
        "keywords": extract_keywords(raw_desc, list(repo.get("topics") or [])),
        "category": category,
        "icon_url": icon_url,
        "github_url": github_url,
        "version": str(release.get("tag_name") or "latest"),
        "apk_url": str(apk_asset["browser_download_url"]),
        "apk_size_mb": apk_size_mb,
        "apk_sha256": sha256,
        "license": license_spdx or "Custom",
        "stars": stars,
        "trust_score": score,
        "trust_tier": tier,
        "checks": checks,
        "package_name": (fdroid_entry or {}).get("package_name") or None,
        "created_at": str(repo.get("created_at") or ""),
        "updated_at": str(release.get("published_at") or repo.get("pushed_at") or now.isoformat()),
    }


_KEYWORD_STOPWORDS = frozenset(
    {
        "the", "and", "for", "with", "your", "you", "app", "apps", "android",
        "open", "source", "free", "this", "that", "from", "into", "tool",
        "application", "mobile", "phone", "device", "using", "based",
    }
)


def extract_keywords(description: str, topics: list[str] | None, limit: int = 8) -> list[str]:
    """Top salient keywords for search: repo topics first, then frequent
    long words from the description (tiny on-device NLP, no ML model)."""
    seen: list[str] = []
    for topic in topics or []:
        t = str(topic).strip().lower()
        if t and t not in seen:
            seen.append(t)
    counts: dict[str, int] = defaultdict(int)
    for word in re.findall(r"[a-z][a-z0-9-]{3,}", (description or "").lower()):
        if word not in _KEYWORD_STOPWORDS:
            counts[word] += 1
    for word, _count in sorted(counts.items(), key=lambda kv: (-kv[1], kv[0])):
        if word not in seen:
            seen.append(word)
        if len(seen) >= limit:
            break
    return seen[:limit]


def annotate_trends(
    apps: list[dict[str, Any]],
    previous_catalog: dict[str, Any] | None,
    now: dt.datetime,
) -> None:
    """Annotate each app in-place with star velocity + novelty vs the previous run.

    ``stars_per_day`` = star gain since the previous catalog per elapsed day
    (0 when no usable previous snapshot). ``is_new`` = absent from the
    previous catalog. These power the app's Trending sort and New tab.
    """
    prev_by_id: dict[str, dict[str, Any]] = {}
    prev_generated: dt.datetime | None = None
    if isinstance(previous_catalog, dict):
        for prev in previous_catalog.get("apps") or []:
            if isinstance(prev, dict) and prev.get("id"):
                prev_by_id[str(prev["id"]).lower()] = prev
        gen_raw = str(previous_catalog.get("generated_at") or "")
        try:
            prev_generated = dt.datetime.strptime(gen_raw, "%Y-%m-%dT%H:%M:%SZ").replace(
                tzinfo=dt.timezone.utc
            )
        except ValueError:
            prev_generated = None

    elapsed_days = 0.0
    if prev_generated is not None:
        elapsed_days = (now - prev_generated).total_seconds() / 86400.0

    for app in apps:
        app_id = str(app.get("id", "")).lower()
        prev = prev_by_id.get(app_id)
        app["is_new"] = bool(previous_catalog) and prev is None
        velocity = 0.0
        if prev is not None and elapsed_days >= 0.25:
            try:
                gain = int(app.get("stars", 0)) - int(prev.get("stars", 0))
            except (TypeError, ValueError):
                gain = 0
            velocity = max(0.0, gain / elapsed_days)
        app["stars_per_day"] = round(velocity, 1)


def build_catalog(
    *,
    per_category: int = 10,
    max_inspect: int | None = None,
    token: str | None = None,
    skip_fdroid: bool = False,
    enable_translate: bool = True,
    seed_file: Path | None = DEFAULT_SEEDS_PATH,
    previous_catalog: dict[str, Any] | None = None,
) -> dict[str, Any]:
    """Discover top unique starred Android apps per category and return validated catalog."""
    now = dt.datetime.now(dt.timezone.utc)
    client = GitHubClient(token=token)
    fdroid_lookup = load_fdroid_lookup(skip=skip_fdroid)
    translator = EnglishTranslator(enabled=enable_translate)

    candidates = discover_candidate_repos(client, per_category=per_category, seed_file=seed_file)
    inspect_limit = max_inspect or (len(candidates) if client.authenticated else 300)
    print(
        f"[discover] Found {len(candidates)} unique candidates; inspecting top {min(inspect_limit, len(candidates))} "
        f"(auth={client.authenticated}, per_category={per_category})..."
    )

    cat_counts: dict[str, int] = defaultdict(int)
    discovered: list[dict[str, Any]] = []
    owner_age_cache: dict[str, str | None] = {}

    for repo in candidates[:inspect_limit]:
        if client.rate_limited:
            break
        # Skip inspection once every known category already has enough top-starred apps.
        if all(cat_counts[c] >= per_category for c in ALL_CATEGORIES):
            break
        est_cat = classify_category(repo.get("description"), repo.get("topics") or [], repo.get("name"))
        if cat_counts[est_cat] >= per_category:
            continue

        entry = process_repository(client, repo, fdroid_lookup, owner_age_cache, translator, now)
        if entry:
            discovered.append(entry)
            cat_counts[entry["category"]] += 1
            print(
                f"  + [{entry['category']}] {entry['id']} "
                f"(stars:{entry['stars']}, {entry['trust_tier']} {entry['trust_score']}, {entry['version']})"
            )

    translator.save_cache()

    # Never write a partial catalog if GitHub throttled us mid-run; the workflow
    # keeps the last good catalog.json when this raises.
    if client.core_rate_limited or client.search_rate_limited:
        raise RuntimeError(
            "GitHub API rate limit reached mid-run; aborting so the previous catalog stays intact."
        )

    selected = select_top_unique_per_category(discovered, per_category=per_category)
    annotate_trends(selected, previous_catalog, now)
    categories_present = sorted({a["category"] for a in selected})

    catalog = {
        "generated_at": now.strftime("%Y-%m-%dT%H:%M:%SZ"),
        "per_category": per_category,
        "categories": ["All"] + categories_present,
        "count": len(selected),
        "apps": selected,
    }
    errors = validate_catalog(catalog)
    if errors:
        raise ValueError(f"Generated catalog failed validation: {errors}")

    print(
        f"[discover] Done: {len(selected)} unique apps across {len(categories_present)} categories, "
        f"{client.requests_made} GitHub API requests."
    )
    return catalog


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="FoldStore hourly GitHub top-N-per-category discovery engine")
    parser.add_argument(
        "--per-category",
        type=int,
        default=100,
        help="Top unique starred apps to select per category (default: 100)",
    )
    parser.add_argument(
        "--previous-catalog",
        type=str,
        default=None,
        help="Existing catalog.json used to detect a filled per-category cap and auto-grow.",
    )
    parser.add_argument(
        "--auto-grow-step",
        type=int,
        default=100,
        help="How many apps to add to per-category when the previous limit was filled (default: 100).",
    )
    parser.add_argument(
        "--max-per-category",
        type=int,
        default=500,
        help="Safety cap for auto-grow per category (default: 500, 0 = uncapped).",
    )
    parser.add_argument(
        "--max-inspect",
        type=int,
        default=None,
        help="Optional cap on candidate repos to inspect",
    )
    parser.add_argument("--out", type=str, default="preview", help="Output directory for catalog.json")
    parser.add_argument("--dry-run", action="store_true", help="Print JSON without writing files")
    parser.add_argument("--skip-fdroid", action="store_true", help="Skip F-Droid / IzzyOnDroid index fetch")
    parser.add_argument("--no-translate", action="store_true", help="Disable automatic English translation")
    parser.add_argument(
        "--seed-file",
        type=str,
        default=str(DEFAULT_SEEDS_PATH),
        help="Path to seeds.json (pass empty string to disable)",
    )
    args = parser.parse_args(argv)

    token = os.getenv("GITHUB_TOKEN") or None
    seed_path = Path(args.seed_file) if args.seed_file else None

    previous_catalog = None
    if args.previous_catalog:
        prev_path = Path(args.previous_catalog)
        if prev_path.exists():
            try:
                previous_catalog = json.loads(prev_path.read_text(encoding="utf-8"))
            except Exception as exc:
                print(f"[discover] Could not parse previous catalog {prev_path}: {exc}", file=sys.stderr)
        else:
            print(f"[discover] No previous catalog at {prev_path}; using --per-category as-is.")
    requested_per_category = max(1, args.per_category)
    effective_per_category = resolve_per_category(
        previous_catalog,
        requested_per_category,
        grow_step=args.auto_grow_step,
        max_per_category=args.max_per_category,
    )
    if effective_per_category != requested_per_category:
        print(
            f"[discover] Auto-grow: per-category limit {requested_per_category} "
            f"-> {effective_per_category} (previous limit was filled)."
        )
    catalog = build_catalog(
        per_category=effective_per_category,
        max_inspect=args.max_inspect,
        token=token,
        skip_fdroid=args.skip_fdroid,
        enable_translate=not args.no_translate,
        seed_file=seed_path,
        previous_catalog=previous_catalog,
    )

    if args.dry_run:
        print(json.dumps(catalog, indent=2, ensure_ascii=False))
        return 0

    out_dir = Path(args.out)
    out_dir.mkdir(parents=True, exist_ok=True)
    catalog_path = out_dir / "catalog.json"
    meta_path = out_dir / "meta.json"

    if catalog["count"] == 0 and catalog_path.exists():
        print(
            "[discover] Warning: 0 apps returned (likely rate-limited); keeping existing catalog.json.",
            file=sys.stderr,
        )
        return 1

    catalog_path.write_text(json.dumps(catalog, indent=2, ensure_ascii=False), encoding="utf-8")

    tiers = {"verified": 0, "trusted": 0, "fresh": 0}
    cat_counts: dict[str, int] = defaultdict(int)
    for app in catalog["apps"]:
        tiers[app["trust_tier"]] = tiers.get(app["trust_tier"], 0) + 1
        cat_counts[app["category"]] += 1

    meta = {
        "generated_at": catalog["generated_at"],
        "per_category": catalog["per_category"],
        "count": catalog["count"],
        "tiers": tiers,
        "categories": dict(sorted(cat_counts.items())),
    }
    meta_path.write_text(json.dumps(meta, indent=2, ensure_ascii=False), encoding="utf-8")
    print(f"[discover] Wrote {catalog_path} and {meta_path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
