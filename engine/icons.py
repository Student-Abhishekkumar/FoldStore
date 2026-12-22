"""Icon resolution, tagline sanitization, and category classification for FoldStore."""

from __future__ import annotations

import re
from typing import Any

# Strict max length to prevent walls of text on store cards & sheets.
MAX_TAGLINE_LEN = 80

# Standard OSI-approved open-source SPDX IDs recognized by the trust engine.
COMMON_ICON_PATHS = (
    "fastlane/metadata/android/en-US/images/icon.png",
    "fastlane/metadata/android/en/images/icon.png",
    "metadata/en-US/images/icon.png",
    "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png",
    "app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png",
    "app/src/main/res/mipmap-xxhdpi/ic_launcher.png",
    "assets/icon.png",
    "assets/logo.png",
    "icon.png",
)

FASTLANE_SCREENSHOT_DIR = "fastlane/metadata/android/en-US/images/phoneScreenshots"

CATEGORY_KEYWORDS: tuple[tuple[str, tuple[str, ...]], ...] = (
    ("Privacy", ("vpn", "wireguard", "tor", "proxy", "firewall", "privacy", "encrypted", "encryption", "password", "totp", "2fa", "authenticator", "adblock", "dns")),
    ("Music", ("music", "podcast", "mp3", "equalizer", "lyrics", "song", "songs", "album", "playlist", "radio", "instrument", "metronome", "tuner", "audiobook", "audiobooks", "music-player")),
    # Games and System come before Art so a keyboard app that mentions "drawing"
    # or a roguelike with "pixel-art" topics is not filed under Art.
    ("Games", ("game", "emulator", "retro", "chess", "puzzle", "sudoku", "arcade", "rpg", "roguelike", "nes", "gba", "psp")),
    ("System", ("launcher", "keyboard", "ime", "widget", "wallpaper", "theme", "battery", "backup", "file manager", "explorer", "root", "shizuku", "lsposed", "magisk", "monitor", "cleaner")),
    ("Art", ("drawing", "draw", "paint", "painting", "sketch", "sketching", "illustration", "illustrations", "artist", "pixel-art", "pixel art", "animation", "collage", "doodle", "canvas", "calligraphy", "vector", "image manipulation", "photo editor", "image editor", "image toolbox", "digital art", "3d modeling")),
    ("Media", ("video", "player", "streaming", "youtube", "spotify", "camera", "gallery", "photo", "editor", "iptv", "anime", "movie", "movies", "subtitle", "subtitles")),
    ("Reading", ("reader", "ebook", "epub", "pdf", "manga", "comic", "rss", "news", "feed", "article", "novel", "book", "dictionary", "wiki")),
    ("Finance", ("expense", "budget", "finance", "money", "wallet", "crypto", "bitcoin", "ledger", "invoice", "bank", "currency")),
    ("Social", ("chat", "messenger", "matrix", "mastodon", "lemmy", "reddit", "forum", "social", "email", "mail", "irc", "xmpp", "sms")),
    ("Dev", ("terminal", "shell", "ssh", "git", "code", "compiler", "debug", "logcat", "adb", "http", "api", "json", "regex", "termux", "markdown")),
    ("Productivity", ("note", "notes", "todo", "to-do", "task", "planner", "calendar", "habit", "timer", "pomodoro", "clock", "alarm", "calculator", "scanner", "ocr", "checklist", "journal", "diary")),
)

_MD_IMAGE_RE = re.compile(r"!\[[^\]]*\]\([^)]+\)")
_MD_LINK_RE = re.compile(r"\[([^\]]+)\]\([^)]+\)")
_URL_RE = re.compile(r"https?://\S+")
_HTML_TAG_RE = re.compile(r"<[^>]+>")
_EMOJI_RE = re.compile(
    "["
    "\U0001F300-\U0001FAFF"
    "\U00002600-\U000027BF"
    "\U0001F1E6-\U0001F1FF"
    "\U0000200D"
    "\U0000FE0F"
    "]+",
    flags=re.UNICODE,
)
_MULTI_SPACE_RE = re.compile(r"\s+")
_LEADING_DECOR_RE = re.compile(r"^[\s\-•·|:,;!?*~`#>]+")


def sanitize_tagline(raw: str | None, max_len: int = MAX_TAGLINE_LEN) -> str:
    """Strip markdown, URLs, HTML, and emojis, then cap to a clean one-line tagline."""
    if not raw:
        return ""
    text = _MD_IMAGE_RE.sub("", raw)
    text = _MD_LINK_RE.sub(r"\1", text)
    text = _URL_RE.sub("", text)
    text = _HTML_TAG_RE.sub("", text)
    text = _EMOJI_RE.sub("", text)
    text = text.replace("`", "").replace("**", "").replace("__", "")
    text = _MULTI_SPACE_RE.sub(" ", text)
    text = _LEADING_DECOR_RE.sub("", text).strip()

    if len(text) <= max_len:
        return text

    # Cut cleanly on word boundary where possible.
    truncated = text[: max_len - 1]
    if " " in truncated:
        word_cut = truncated.rsplit(" ", 1)[0]
        if len(word_cut) >= int(max_len * 0.55):
            truncated = word_cut
    return truncated.rstrip(" ,;:-") + "…"


def pretty_app_name(repo_name: str) -> str:
    """Convert repo slug like 'my-cool_app' into a crisp store title."""
    cleaned = re.sub(r"[-_]+", " ", repo_name).strip()
    if not cleaned:
        return repo_name
    # Preserve camelCase or uppercase acronyms if already styled.
    if any(ch.isupper() for ch in cleaned):
        return cleaned
    return " ".join(part.capitalize() for part in cleaned.split())


def classify_category(
    description: str | None,
    topics: list[str] | None = None,
    name: str | None = None,
) -> str:
    """Assign a single clean 1-word category for the Play Store card chip."""
    haystack = " ".join(
        [
            (name or "").lower(),
            (description or "").lower(),
            " ".join(t.lower() for t in (topics or [])),
        ]
    )
    for category, keywords in CATEGORY_KEYWORDS:
        for kw in keywords:
            if re.search(rf"\b{re.escape(kw)}\b", haystack):
                return category
    return "Tools"


def build_raw_url(owner_repo: str, branch: str, path: str) -> str:
    return f"https://raw.githubusercontent.com/{owner_repo}/{branch}/{path.lstrip('/')}"


def resolve_icon_url(
    owner_repo: str,
    default_branch: str,
    avatar_url: str,
    head_check: Any | None = None,
    fdroid_icon_url: str | None = None,
) -> str:
    """Resolve the best app icon URL with safe fallback to the owner avatar.

    Priority:
      1. Verified F-Droid / IzzyOnDroid icon (if supplied)
      2. First existing common repo icon path (Fastlane first)
      3. GitHub owner avatar URL
    """
    if fdroid_icon_url:
        return fdroid_icon_url

    if head_check is not None:
        branch = default_branch or "main"
        for rel_path in COMMON_ICON_PATHS:
            candidate = build_raw_url(owner_repo, branch, rel_path)
            try:
                if head_check(candidate):
                    return candidate
            except Exception:
                continue

    return avatar_url
