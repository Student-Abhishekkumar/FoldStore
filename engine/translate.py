"""Automatic English tagline translation with disk caching for FoldStore.

Uses zero extra dependencies beyond `requests`:
  1. Reuses embedded English segment if present (e.g., "中文 | English tagline").
  2. Calls Google Translate GTX endpoint (`translate.googleapis.com/translate_a/single`).
  3. Falls back to MyMemory API (`api.mymemory.translated.net/get`).
  4. Guarantees English output with a clean category fallback when offline.
"""

from __future__ import annotations

import json
import re
from pathlib import Path
from typing import Callable

import requests

# Detects CJK, Hiragana/Katakana, Hangul, Cyrillic, Arabic, Devanagari, Thai, etc.
_NON_LATIN_RE = re.compile(
    r"[\u0400-\u04FF\u0590-\u05FF\u0600-\u06FF\u0900-\u097F\u0E00-\u0E7F"
    r"\u3040-\u30FF\u3400-\u4DBF\u4E00-\u9FFF\uAC00-\uD7AF]"
)

# Common non-English Latin words (Spanish/French/German/Portuguese/Italian cues)
_NON_ENGLISH_WORDS_RE = re.compile(
    r"\b(para|una|con|aplicación|aplicativo|desarrollado|herramienta|"
    r"pour|une|avec|application\s+pour|outil|"
    r"für|eine|mit|anwendung|kostenlos|"
    r"uma|com|ferramenta|aplicação|"
    r"per|una|applicazione|strumento)\b",
    flags=re.IGNORECASE,
)

DEFAULT_CACHE_PATH = Path(__file__).resolve().parent / "translation_cache.json"


def needs_translation(text: str | None) -> bool:
    """Return True if text appears to contain non-English content."""
    if not text or not text.strip():
        return False
    if _NON_LATIN_RE.search(text):
        return True
    if _NON_ENGLISH_WORDS_RE.search(text):
        return True
    return False


def has_non_latin(text: str) -> bool:
    return bool(_NON_LATIN_RE.search(text))


def extract_embedded_english(text: str) -> str | None:
    """If a bilingual description uses '|' or '/' separators, keep the clean English part."""
    for sep in ("|", " / "):
        if sep in text:
            parts = [p.strip(" .…") for p in text.split(sep)]
            for part in parts:
                if len(part) >= 12 and not needs_translation(part):
                    return part
    return None


class EnglishTranslator:
    """Translates non-English taglines to English with safe fallback and disk cache."""

    def __init__(
        self,
        cache_path: Path | None = DEFAULT_CACHE_PATH,
        translator_fn: Callable[[str], str] | None = None,
        enabled: bool = True,
    ) -> None:
        self.cache_path = cache_path
        self.enabled = enabled
        self._translator_fn = translator_fn
        self._cache: dict[str, str] = {}
        self._dirty = False
        self._load_cache()

    def _load_cache(self) -> None:
        if self.cache_path and self.cache_path.exists():
            try:
                data = json.loads(self.cache_path.read_text(encoding="utf-8"))
                if isinstance(data, dict):
                    self._cache = {str(k): str(v) for k, v in data.items()}
            except Exception:
                self._cache = {}

    def save_cache(self) -> None:
        if not self._dirty or not self.cache_path:
            return
        try:
            self.cache_path.write_text(
                json.dumps(self._cache, indent=2, ensure_ascii=False),
                encoding="utf-8",
            )
            self._dirty = False
        except Exception:
            pass

    def _default_translate(self, text: str) -> str:
        # 1. Google GTX endpoint (fast, auto-detects source language, no API key).
        try:
            resp = requests.get(
                "https://translate.googleapis.com/translate_a/single",
                params={"client": "gtx", "sl": "auto", "tl": "en", "dt": "t", "q": text},
                timeout=8,
                headers={"User-Agent": "FoldStore-Discovery/2.0"},
            )
            if resp.status_code == 200:
                payload = resp.json()
                translated = "".join(seg[0] for seg in payload[0] if seg and seg[0]).strip()
                if translated and not has_non_latin(translated):
                    return translated
        except Exception:
            pass

        # 2. Fallback: MyMemory free translation endpoint.
        try:
            resp = requests.get(
                "https://api.mymemory.translated.net/get",
                params={"q": text[:400], "langpair": "autodetect|en"},
                timeout=8,
                headers={"User-Agent": "FoldStore-Discovery/2.0"},
            )
            if resp.status_code == 200:
                translated = str(resp.json().get("responseData", {}).get("translatedText", "")).strip()
                if translated and not has_non_latin(translated):
                    return translated
        except Exception:
            pass

        return text

    def to_english(self, text: str, category: str = "Tools") -> str:
        """Translate [text] to English if non-English; return clean English fallback if needed."""
        raw = (text or "").strip()
        if not raw:
            return f"Open-source {category} app for Android."

        if not needs_translation(raw):
            return raw

        embedded = extract_embedded_english(raw)
        if embedded:
            return embedded

        if raw in self._cache:
            return self._cache[raw]

        if not self.enabled:
            if has_non_latin(raw):
                return f"Open-source {category} app for Android."
            return raw

        try:
            fn = self._translator_fn or self._default_translate
            translated = (fn(raw) or "").strip()
            if translated and not has_non_latin(translated):
                self._cache[raw] = translated
                self._dirty = True
                return translated
        except Exception:
            pass

        if has_non_latin(raw):
            return f"Open-source {category} app for Android."
        return raw
