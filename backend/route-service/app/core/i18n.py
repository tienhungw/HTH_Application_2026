"""Thông báo đa ngôn ngữ đọc từ i18n/messages_{vi,en}.json; mặc định tiếng Việt."""
import json
from contextvars import ContextVar
from functools import lru_cache
from pathlib import Path

I18N_DIR = Path(__file__).resolve().parents[2] / "i18n"
SUPPORTED = ("vi", "en")
DEFAULT_LANG = "vi"

_current_lang: ContextVar[str] = ContextVar("lang", default=DEFAULT_LANG)


@lru_cache
def _messages(lang: str) -> dict[str, str]:
    return json.loads((I18N_DIR / f"messages_{lang}.json").read_text(encoding="utf-8"))


def parse_accept_language(header: str | None) -> str:
    """Lấy ngôn ngữ đầu tiên được hỗ trợ trong Accept-Language ('en-US,en;q=0.9' -> 'en')."""
    if not header:
        return DEFAULT_LANG
    for part in header.split(","):
        tag = part.split(";")[0].strip().lower()
        primary = tag.split("-")[0]
        if primary in SUPPORTED:
            return primary
    return DEFAULT_LANG


def set_lang(lang: str) -> None:
    _current_lang.set(lang if lang in SUPPORTED else DEFAULT_LANG)


def current_lang() -> str:
    return _current_lang.get()


def t(key: str, lang: str | None = None, **params) -> str:
    lang = lang or current_lang()
    text = _messages(lang).get(key) or _messages(DEFAULT_LANG).get(key) or key
    return text.format(**params) if params else text
