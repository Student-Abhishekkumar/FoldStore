"""Unit tests for the FoldStore daily discovery engine."""

from __future__ import annotations

import datetime as dt
import sys
from pathlib import Path

ENGINE_DIR = Path(__file__).resolve().parent
if str(ENGINE_DIR) not in sys.path:
    sys.path.insert(0, str(ENGINE_DIR))

from discover import looks_like_library, resolve_per_category, select_top_unique_per_category
from icons import classify_category, pretty_app_name, resolve_icon_url, sanitize_tagline
from translate import EnglishTranslator, needs_translation
from trust import (
    compute_trust_score,
    extract_sha256,
    pick_best_apk_asset,
    validate_catalog,
)


def test_sanitize_tagline_strips_markdown_urls_and_emojis():
    raw = "![badge](https://img.shields.io/badge/x-y) **Fast** [notes](https://example.com) 🚀✨ https://t.co/abc"
    cleaned = sanitize_tagline(raw)
    assert "http" not in cleaned
    assert "![" not in cleaned
    assert "**" not in cleaned
    assert cleaned == "Fast notes"


def test_sanitize_tagline_respects_max_length():
    raw = "A wonderfully clean minimalist open-source Android companion application designed for everyday power users"
    cleaned = sanitize_tagline(raw, max_len=80)
    assert len(cleaned) <= 80
    assert cleaned.endswith("…")


def test_pretty_app_name_formats_slugs():
    assert pretty_app_name("neo-store") == "Neo Store"
    assert pretty_app_name("my_cool_app") == "My Cool App"
    assert pretty_app_name("KeePassDX") == "KeePassDX"


def test_classify_category_matches_keywords():
    assert classify_category("Encrypted TOTP 2FA authenticator", []) == "Privacy"
    assert classify_category("Simple podcast player", ["audio"]) == "Music"
    assert classify_category("Minimal markdown notes", []) == "Dev"
    assert classify_category("Handy gadget", []) == "Tools"
    assert classify_category("DeepSeek Harness mobile client", []) == "Tools"
    assert classify_category("A to-do list, time tracker and daily planner", []) == "Productivity"
    assert classify_category("Open-source music streaming player", []) == "Music"
    assert classify_category("Podcast manager for Android", []) == "Music"
    assert classify_category("Digital painting and sketching app for stylus", []) == "Art"
    assert classify_category("Powerful image manipulation and photo editor", []) == "Art"
    assert classify_category("Material video player with subtitles", []) == "Media"
    # Non-art apps must not be pulled into Art by loose keyword matches.
    assert classify_category("A Text Editor inside a keyboard, drawing inspiration from 8pen", ["keyboard", "ime"]) == "System"
    assert classify_category("Traditional roguelike game with pixel-art graphics", ["game", "pixel-art"]) == "Games"
    # Audio tools/downloaders stay out of Music; subtitles apps stay out of Music.
    assert classify_category("Video/Audio Downloader for Android", []) == "Media"
    assert classify_category("Live translated subtitles from computer or microphone audio", []) == "Media"


def test_looks_like_library_rejects_sdks_but_keeps_apps():
    assert looks_like_library("Image loading library designed for Compose Multiplatform and Android View.") is True
    assert looks_like_library("Cross-platform video player & audio player for Flutter & Dart.") is True
    assert looks_like_library("A sane music player built with media3 and material design library that is fast.") is False
    assert looks_like_library("A native Android digital painting app powered by the Krita core engine") is False


def test_needs_translation_detects_non_english():
    assert needs_translation("开源安卓应用行为监测工具") is True
    assert needs_translation("Aplicación para notas rápidas") is True
    assert needs_translation("Fast offline markdown notes for Android.") is False


def test_english_translator_translates_and_caches(tmp_path: Path):
    calls: list[str] = []

    def fake_fn(text: str) -> str:
        calls.append(text)
        return "Open-source Android privacy monitor."

    cache_file = tmp_path / "cache.json"
    tr = EnglishTranslator(cache_path=cache_file, translator_fn=fake_fn, enabled=True)
    out1 = tr.to_english("开源安卓隐私监控", category="Privacy")
    out2 = tr.to_english("开源安卓隐私监控", category="Privacy")
    assert out1 == "Open-source Android privacy monitor."
    assert out2 == out1
    assert len(calls) == 1  # cached on second call


def test_english_translator_fallback_guarantees_english():
    def broken_fn(_: str) -> str:
        raise RuntimeError("offline")

    tr = EnglishTranslator(cache_path=None, translator_fn=broken_fn, enabled=True)
    assert tr.to_english("日本語アプリの説明", category="Media") == "Open-source Media app for Android."


def test_star_floor_is_strict_10k_for_every_category():
    from discover import ALL_CATEGORIES, CATEGORY_MIN_STARS, CATEGORY_QUERIES, DEFAULT_MIN_STARS

    assert DEFAULT_MIN_STARS >= 10000
    for category in ALL_CATEGORIES:
        assert CATEGORY_MIN_STARS.get(category, DEFAULT_MIN_STARS) >= 10000
    for _category, _query, min_stars in CATEGORY_QUERIES:
        assert min_stars >= 10000


def test_select_top_unique_per_category_sorts_by_stars():
    apps = [
        {"id": f"org/media-{i}", "category": "Media", "stars": i * 10, "trust_score": 70}
        for i in range(1, 15)
    ]
    # Duplicate ID with higher stars must never appear twice.
    apps.append({"id": "org/media-14", "category": "Media", "stars": 999, "trust_score": 70})
    apps.append({"id": "org/priv-1", "category": "Privacy", "stars": 500, "trust_score": 75})

    selected = select_top_unique_per_category(apps, per_category=10)
    media = [a for a in selected if a["category"] == "Media"]
    priv = [a for a in selected if a["category"] == "Privacy"]

    assert len(media) == 10
    assert len(priv) == 1
    # Globally sorted by GitHub stars descending.
    stars_list = [a["stars"] for a in selected]
    assert stars_list == sorted(stars_list, reverse=True)
    # Unique IDs strictly enforced.
    assert len({a["id"].lower() for a in selected}) == len(selected)


def test_resolve_per_category_auto_grows_when_limit_is_filled():
    def make_catalog(per_category, counts):
        apps = []
        for cat, n in counts.items():
            apps += [{"id": f"org/{cat}-{i}", "category": cat} for i in range(n)]
        return {"per_category": per_category, "apps": apps}

    # Not touched: stays at requested limit.
    assert resolve_per_category(make_catalog(100, {"Tools": 42, "Media": 7}), 100) == 100
    # Any category hits the previous limit: grow by one step.
    assert resolve_per_category(make_catalog(100, {"Tools": 100, "Media": 7}), 100) == 200
    # Keeps grown limit even when requested is lower, and grows again when filled.
    assert resolve_per_category(make_catalog(200, {"Tools": 150}), 100) == 200
    assert resolve_per_category(make_catalog(200, {"Tools": 200}), 100) == 300
    # Never exceeds the safety cap.
    assert resolve_per_category(make_catalog(500, {"Tools": 500}), 100, max_per_category=500) == 500
    # No previous catalog -> requested value.
    assert resolve_per_category(None, 100) == 100


def test_resolve_icon_url_priority():
    assert (
        resolve_icon_url(
            "org/app",
            "main",
            "https://avatars.githubusercontent.com/u/1",
            fdroid_icon_url="https://f-droid.org/repo/icons/org.app.png",
        )
        == "https://f-droid.org/repo/icons/org.app.png"
    )

    assert (
        resolve_icon_url(
            "org/app",
            "main",
            "https://avatars.githubusercontent.com/u/1",
            head_check=lambda url: url.endswith("assets/icon.png"),
        )
        == "https://raw.githubusercontent.com/org/app/main/assets/icon.png"
    )


def test_trust_score_verified_and_trusted_and_fresh():
    now = dt.datetime(2026, 12, 20, tzinfo=dt.timezone.utc)
    v_score, v_tier, checks = compute_trust_score(
        license_spdx="GPL-3.0",
        fdroid_listed=True,
        account_created_at="2020-01-01T00:00:00Z",
        has_apk_release=True,
        is_prerelease=False,
        has_checksum=True,
        pushed_at="2026-12-10T00:00:00Z",
        stars=500,
        now=now,
    )
    assert v_score == 100
    assert v_tier == "verified"
    assert checks["fdroid_listed"] is True

    t_score, t_tier, _ = compute_trust_score(
        license_spdx="MIT",
        fdroid_listed=False,
        account_created_at="2020-01-01T00:00:00Z",
        has_apk_release=True,
        is_prerelease=False,
        has_checksum=True,
        pushed_at="2026-12-18T00:00:00Z",
        stars=400,
        now=now,
    )
    assert t_score == 75
    assert t_tier == "trusted"

    f_score, f_tier, _ = compute_trust_score(
        license_spdx="MIT",
        fdroid_listed=False,
        account_created_at="2026-11-15T00:00:00Z",
        has_apk_release=True,
        is_prerelease=False,
        has_checksum=False,
        pushed_at="2026-12-18T00:00:00Z",
        stars=12,
        now=now,
    )
    assert 40 <= f_score < 55
    assert f_tier == "fresh"


def test_pick_best_apk_and_extract_sha256():
    assets = [
        {"name": "app-debug.apk", "size": 500, "browser_download_url": "https://github.com/a/b/d.apk"},
        {"name": "app-universal-release.apk", "size": 600, "browser_download_url": "https://github.com/a/b/uni.apk"},
    ]
    best = pick_best_apk_asset(assets)
    assert best is not None and best["name"] == "app-universal-release.apk"

    hex_hash = "a" * 64
    assert extract_sha256({"name": "app.apk", "digest": f"sha256:{hex_hash}"}) == hex_hash


def test_validate_catalog_accepts_good_and_catches_bad():
    good = {
        "generated_at": "2026-12-20T03:00:00Z",
        "count": 1,
        "apps": [
            {
                "id": "org/app",
                "name": "App",
                "developer": "org",
                "tagline": "Fast open-source tool.",
                "category": "Tools",
                "icon_url": "https://avatars.githubusercontent.com/u/1",
                "github_url": "https://github.com/org/app",
                "version": "v1.0.0",
                "apk_url": "https://github.com/org/app/releases/download/v1.0.0/app.apk",
                "apk_size_mb": 10.5,
                "license": "MIT",
                "stars": 120,
                "trust_score": 85,
                "trust_tier": "verified",
                "checks": {"oss_license": True, "active": True, "apk_release": True, "fdroid_listed": True},
                "updated_at": "2026-12-19T00:00:00Z",
            }
        ],
    }
    assert validate_catalog(good) == []
    assert validate_catalog(dict(good, count=2)) != []


def test_process_repository_falls_back_to_older_release_with_apk():
    """Latest release source-only must not drop the app (Ente-style regression)."""
    from discover import process_repository

    older = {
        "id": 1,
        "tag_name": "v1.0",
        "published_at": "2026-11-01T00:00:00Z",
        "body": "",
        "prerelease": False,
        "assets": [
            {
                "name": "app-release.apk",
                "size": 10_000_000,
                "browser_download_url": "https://github.com/org/photoapp/releases/download/v1.0/app-release.apk",
            }
        ],
    }
    latest = {
        "id": 2,
        "tag_name": "v2.0",
        "published_at": "2026-12-20T00:00:00Z",
        "body": "",
        "prerelease": False,
        "assets": [{"name": "source.zip", "size": 1000, "browser_download_url": "https://example.com/source.zip"}],
    }

    class FakeClient:
        rate_limited = False

        def get_json(self, url, params=None):
            if url.endswith("/releases/latest"):
                return 200, latest
            if url.endswith("/releases"):
                return 200, [latest, older]
            if url.endswith("/users/orgtest"):
                return 200, {"created_at": "2020-01-01T00:00:00Z"}
            return 404, {}

        def head_ok(self, url):
            return True

    repo = {
        "full_name": "org/photoapp",
        "name": "photoapp",
        "description": "Encrypted photo backup app for Android",
        "topics": ["android", "photos"],
        "stargazers_count": 20000,
        "owner": {"login": "orgtest", "avatar_url": "https://example.com/avatar.png"},
        "html_url": "https://github.com/org/photoapp",
        "default_branch": "main",
        "license": {"spdx_id": "AGPL-3.0"},
        "archived": False,
        "fork": False,
        "pushed_at": "2026-12-20T00:00:00Z",
        "created_at": "2021-01-01T00:00:00Z",
    }
    entry = process_repository(
        FakeClient(), repo, {}, {}, EnglishTranslator(enabled=False), dt.datetime.now(dt.timezone.utc)
    )
    assert entry is not None
    assert entry["version"] == "v1.0"
    assert entry["apk_url"].endswith("/v1.0/app-release.apk")
    assert entry["stars"] >= 10000


def test_process_repository_falls_back_to_fdroid_apk():
    """Repos with no GitHub release APK can enter via their F-Droid APK (10k floor unchanged)."""
    from discover import process_repository

    class FakeClient:
        rate_limited = False

        def get_json(self, url, params=None):
            if url.endswith("/releases/latest"):
                return 200, {
                    "id": 9,
                    "tag_name": "v9",
                    "published_at": "2026-12-20T00:00:00Z",
                    "body": "",
                    "prerelease": False,
                    "assets": [],
                }
            if url.endswith("/users/orgtest"):
                return 200, {"created_at": "2020-01-01T00:00:00Z"}
            return 404, {}

        def head_ok(self, url):
            return True

    repo = {
        "full_name": "org/notesapp",
        "name": "notesapp",
        "description": "Open-source notes app with sync for Android",
        "topics": ["android", "notes"],
        "stargazers_count": 50000,
        "owner": {"login": "orgtest", "avatar_url": "https://example.com/avatar.png"},
        "html_url": "https://github.com/org/notesapp",
        "default_branch": "main",
        "license": {"spdx_id": "AGPL-3.0"},
        "archived": False,
        "fork": False,
        "pushed_at": "2026-12-20T00:00:00Z",
        "created_at": "2021-01-01T00:00:00Z",
    }
    fdroid_lookup = {
        "https://github.com/org/notesapp": {
            "package_name": "org.notesapp",
            "icon_url": "",
            "source": "f-droid",
            "apk_url": "https://f-droid.org/repo/org.notesapp_123.apk",
            "apk_sha256": "a" * 64,
            "apk_size_mb": "42.5",
            "version": "3.7.14",
        }
    }
    entry = process_repository(
        FakeClient(), repo, fdroid_lookup, {}, EnglishTranslator(enabled=False), dt.datetime.now(dt.timezone.utc)
    )
    assert entry is not None
    assert entry["apk_url"] == "https://f-droid.org/repo/org.notesapp_123.apk"
    assert entry["apk_sha256"] == "a" * 64
    assert entry["version"] == "3.7.14"
    assert entry["package_name"] == "org.notesapp"
    assert entry["stars"] >= 10000


def test_extract_keywords_topics_first_then_frequent_words():
    from discover import extract_keywords

    out = extract_keywords(
        "Fast encrypted photo backup for your photos and videos photos",
        ["photography", "backup"],
    )
    assert out[0] == "photography"
    assert "backup" in out
    assert "photos" in out
    assert "android" not in out  # stopword
    assert len(out) <= 8


def test_annotate_trends_velocity_and_new():
    import datetime as dt

    from discover import annotate_trends

    now = dt.datetime(2026, 12, 27, tzinfo=dt.timezone.utc)
    previous = {
        "generated_at": "2026-12-25T00:00:00Z",
        "apps": [{"id": "org/a", "stars": 10000}],
    }
    apps = [
        {"id": "org/a", "stars": 10400},
        {"id": "org/b", "stars": 12000},
    ]
    annotate_trends(apps, previous, now)
    assert apps[0]["stars_per_day"] == 200.0  # +400 over 2 days
    assert apps[0]["is_new"] is False
    assert apps[1]["stars_per_day"] == 0.0
    assert apps[1]["is_new"] is True
