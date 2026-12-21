"""Trust scoring and catalog schema validation for FoldStore."""

from __future__ import annotations

import datetime as dt
import re
from typing import Any

# Commonly accepted OSI-approved open-source SPDX identifiers.
OSI_LICENSES = frozenset(
    {
        "MIT",
        "Apache-2.0",
        "GPL-2.0",
        "GPL-2.0-only",
        "GPL-2.0-or-later",
        "GPL-3.0",
        "GPL-3.0-only",
        "GPL-3.0-or-later",
        "AGPL-3.0",
        "AGPL-3.0-only",
        "AGPL-3.0-or-later",
        "LGPL-2.1",
        "LGPL-3.0",
        "BSD-2-Clause",
        "BSD-3-Clause",
        "MPL-2.0",
        "ISC",
        "Unlicense",
        "Zlib",
        "EPL-2.0",
        "0BSD",
        "CC0-1.0",
    }
)

SHA256_HEX_RE = re.compile(r"\b([a-fA-F0-9]{64})\b")

REQUIRED_APP_FIELDS = (
    "id",
    "name",
    "developer",
    "tagline",
    "category",
    "icon_url",
    "github_url",
    "version",
    "apk_url",
    "apk_size_mb",
    "license",
    "stars",
    "trust_score",
    "trust_tier",
    "checks",
    "updated_at",
)

VALID_TIERS = frozenset({"verified", "trusted", "fresh"})


def parse_iso_datetime(value: str | None) -> dt.datetime | None:
    if not value:
        return None
    try:
        normalized = value.replace("Z", "+00:00")
        parsed = dt.datetime.fromisoformat(normalized)
        if parsed.tzinfo is None:
            parsed = parsed.replace(tzinfo=dt.timezone.utc)
        return parsed.astimezone(dt.timezone.utc)
    except ValueError:
        return None


def is_osi_license(spdx_id: str | None) -> bool:
    if not spdx_id:
        return False
    return spdx_id.strip() in OSI_LICENSES


def extract_sha256(
    asset: dict[str, Any] | None,
    release_body: str | None = None,
    asset_list: list[dict[str, Any]] | None = None,
) -> str | None:
    """Extract a SHA-256 hash when published directly in GitHub metadata or notes."""
    # GitHub API now includes `digest: "sha256:<hex>"` on many release assets.
    if asset:
        digest = asset.get("digest")
        if isinstance(digest, str) and digest.lower().startswith("sha256:"):
            candidate = digest.split(":", 1)[1].strip().lower()
            if len(candidate) == 64 and all(c in "0123456789abcdef" for c in candidate):
                return candidate

    # Look for a SHA-256 hex digest near the APK filename in release body.
    if release_body and asset:
        apk_name = str(asset.get("name", ""))
        for line in release_body.splitlines():
            if apk_name and apk_name in line:
                match = SHA256_HEX_RE.search(line)
                if match:
                    return match.group(1).lower()
        # Fallback: single sha256 line mentioning sha256.
        for line in release_body.splitlines():
            if "sha256" in line.lower() or "sha-256" in line.lower():
                match = SHA256_HEX_RE.search(line)
                if match:
                    return match.group(1).lower()

    return None


def has_checksum_asset(asset_list: list[dict[str, Any]] | None) -> bool:
    for asset in asset_list or []:
        name = str(asset.get("name", "")).lower()
        if any(token in name for token in ("sha256", "checksum", ".sig", ".asc", ".sha256sum")):
            return True
    return False


def compute_trust_score(
    *,
    license_spdx: str | None,
    fdroid_listed: bool,
    account_created_at: str | None,
    has_apk_release: bool,
    is_prerelease: bool,
    has_checksum: bool,
    pushed_at: str | None,
    stars: int,
    archived: bool = False,
    fork: bool = False,
    now: dt.datetime | None = None,
) -> tuple[int, str, dict[str, bool]]:
    """Calculate a transparent 0-100 trust score and tier for a GitHub Android app.

    Returns (score, tier, checks_dict).
    Tiers:
      - verified: score >= 80 (typically requires F-Droid / IzzyOnDroid verification)
      - trusted:  55 <= score < 80
      - fresh:    40 <= score < 55 (eligible for the 'New' tab only)
      - rejected: score < 40 or archived
    """
    ref_now = now or dt.datetime.now(dt.timezone.utc)

    oss_license = is_osi_license(license_spdx)
    pushed_dt = parse_iso_datetime(pushed_at)
    active = bool(pushed_dt and (ref_now - pushed_dt).days <= 180)
    acct_dt = parse_iso_datetime(account_created_at)
    mature_account = bool(acct_dt and (ref_now - acct_dt).days >= 180)
    stable_apk = bool(has_apk_release and not is_prerelease)

    checks = {
        "oss_license": oss_license,
        "active": active,
        "apk_release": has_apk_release,
        "fdroid_listed": fdroid_listed,
        "checksum": has_checksum,
    }

    if archived or not has_apk_release:
        return 0, "rejected", checks

    score = 0
    if oss_license:
        score += 20
    if fdroid_listed:
        score += 25
    if mature_account:
        score += 15
    if stable_apk:
        score += 15
    elif has_apk_release:
        score += 8
    if has_checksum:
        score += 10

    # Activity & community signal (max 15 points).
    activity_pts = 0
    if active:
        activity_pts += 6
    if stars >= 200:
        activity_pts += 9
    elif stars >= 50:
        activity_pts += 6
    elif stars >= 15:
        activity_pts += 4
    elif stars >= 5:
        activity_pts += 2
    score += min(activity_pts, 15)

    # Mild penalty for unverified forks with low traction.
    if fork and stars < 100 and not fdroid_listed:
        score = max(0, score - 15)

    score = max(0, min(100, score))

    if score >= 80:
        tier = "verified"
    elif score >= 55:
        tier = "trusted"
    elif score >= 40:
        tier = "fresh"
    else:
        tier = "rejected"

    return score, tier, checks


def pick_best_apk_asset(assets: list[dict[str, Any]] | None) -> dict[str, Any] | None:
    """Pick the most universally installable APK asset from a release."""
    apk_assets = [
        a
        for a in (assets or [])
        if str(a.get("name", "")).lower().endswith(".apk")
        and str(a.get("browser_download_url", "")).startswith("https://")
    ]
    if not apk_assets:
        return None

    def rank(asset: dict[str, Any]) -> tuple[int, int]:
        name = str(asset.get("name", "")).lower()
        # Avoid debug / test APKs whenever a release APK exists.
        if "debug" in name or "test" in name:
            return (0, 0)
        if "universal" in name or "all" in name:
            return (5, int(asset.get("size", 0)))
        if "arm64-v8a" in name or "arm64" in name or "aarch64" in name:
            return (4, int(asset.get("size", 0)))
        if "armeabi-v7a" in name or "x86" in name:
            return (2, int(asset.get("size", 0)))
        # Plain app-release.apk / Name-v1.0.apk (usually universal or fat APK).
        return (3, int(asset.get("size", 0)))

    apk_assets.sort(key=rank, reverse=True)
    return apk_assets[0]


def validate_catalog(catalog: dict[str, Any]) -> list[str]:
    """Return a list of schema error messages (empty list means valid)."""
    errors: list[str] = []
    if not isinstance(catalog, dict):
        return ["Catalog root must be a JSON object."]

    for key in ("generated_at", "count", "apps"):
        if key not in catalog:
            errors.append(f"Missing top-level field: {key}")

    apps = catalog.get("apps")
    if not isinstance(apps, list):
        errors.append("Field 'apps' must be a list.")
        return errors

    if catalog.get("count") != len(apps):
        errors.append(f"count ({catalog.get('count')}) does not match len(apps) ({len(apps)}).")

    seen_ids: set[str] = set()
    for idx, app in enumerate(apps):
        if not isinstance(app, dict):
            errors.append(f"apps[{idx}] must be an object.")
            continue
        for field in REQUIRED_APP_FIELDS:
            if field not in app:
                errors.append(f"apps[{idx}] missing field: {field}")
        app_id = app.get("id")
        if app_id in seen_ids:
            errors.append(f"Duplicate app id: {app_id}")
        seen_ids.add(str(app_id))

        tier = app.get("trust_tier")
        if tier not in VALID_TIERS:
            errors.append(f"apps[{idx}] invalid trust_tier: {tier}")

        score = app.get("trust_score")
        if not isinstance(score, int) or not (0 <= score <= 100):
            errors.append(f"apps[{idx}] invalid trust_score: {score}")

        tagline = app.get("tagline", "")
        if not isinstance(tagline, str) or len(tagline) > 80:
            errors.append(f"apps[{idx}] tagline exceeds 80 chars ({len(str(tagline))}).")

        for url_field in ("github_url", "apk_url", "icon_url"):
            val = str(app.get(url_field, ""))
            if not val.startswith("https://"):
                errors.append(f"apps[{idx}] {url_field} must use https://")

    return errors
