"""Builds the launcher's dictionaries from tools/i18n/<lang>.json.

Run from the repository root: python3 tools/i18n/build.py
Writes prototypes/launcher/i18n/<lang>.js and reports fragments of source.json a language lacks.
"""
import json, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HERE = ROOT / "tools/i18n"
OUT = ROOT / "prototypes/launcher/i18n"
LANGUAGES = ["ru", "en", "tr", "kk", "ky"]


def main():
    source = json.loads((HERE / "source.json").read_text(encoding="utf-8"))
    OUT.mkdir(exist_ok=True)
    failed = False
    for code in LANGUAGES:
        path = HERE / f"{code}.json"
        if not path.exists():
            print(code, "missing file")
            failed = True
            continue
        words = json.loads(path.read_text(encoding="utf-8"))
        extra = HERE / f"{code}.extra.json"
        if extra.exists():
            words.update(json.loads(extra.read_text(encoding="utf-8")))
        missing = [text for text in source if text not in words]
        # Same on both sides means "leave as it is": no need to ship it.
        kept = {key: value for key, value in sorted(words.items()) if value and value != key}
        body = json.dumps(kept, ensure_ascii=False, indent=0, separators=(",", ":"))
        (OUT / f"{code}.js").write_text(
            "window.BYD_I18N = window.BYD_I18N || {};\nwindow.BYD_I18N." + code + " = " + body + ";\n", encoding="utf-8")
        print(code, len(kept), "entries,", len(missing), "missing")
        for text in missing[:20]:
            print("   ", repr(text))
        failed = failed or bool(missing)
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
