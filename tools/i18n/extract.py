"""Collects the Uzbek text fragments the launcher shows, for translation.

Run from the repository root: python3 tools/i18n/extract.py
Writes tools/i18n/source.json: a sorted list of fragments exactly as they appear in the page and code.
Translations are matched against these fragments at run time (prototypes/launcher/i18n.js).
"""
import html, json, re, sys
from html.parser import HTMLParser
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
JAVA = ROOT / "android/app/src/main/java/uz/bydauto/launcher"
# Java classes whose text reaches the screen. The ADB report stays in Uzbek: it is read by the developer.
JAVA_FILES = ["VehicleHealth.java", "VehicleDetail.java", "MediaBridge.java", "OverlayReadout.java",
              "BydVehicleStatus.java", "DriveOverlayService.java", "DiagnosticField.java", "HealthHistory.java",
              "EnergyJournal.java", "TripStore.java", "BydClimate.java", "BydVehicleControl.java"]
ATTRS = ("aria-label", "title", "placeholder", "alt", "data-label", "data-on", "data-off")
# Lower-case single words the code joins into sentences; the identifier filter cannot tell them from keys.
EXTRA = ["lyuk", "oyna", "haydovchi", "yo‘lovchi", "gabarit", "yaqin", "uzoq", "qoldi", "past", "ochiq", "yopiq",
         "soat", "daqiqa", "kun", "bugun", "kecha", "old chap", "old o‘ng", "orqa chap", "orqa o‘ng",
         "chap burilish", "o‘ng burilish", "old tuman", "orqa tuman", "oyoq yoritgichi", "km/soat",
         "Mashina yonganda ochilsin", "Yoqilgan", "O‘chirilgan", "Til",
         "Bosh qurilma yonganda launcher o‘zi ochiladi. Buning uchun «Ilovalar ustidan ko‘rsatish» ruxsati kerak.",
         "Oxirgi yonish:", "hali qayd etilmagan", "launcher ochildi", "ochilmadi:", "sozlamada o‘chirilgan"]
WORD = re.compile(r"[A-Za-zʻʼ‘’'`]{3,}")
CODE = re.compile(r"^[a-z0-9_.#\-\[\]=\"':,>~ ()*/+%!?&|;{}<@$\\^]+$")  # selectors, keys, units in lower case
KEEP_LOWER = re.compile(r"[‘’ʻʼ]|\s")  # lower-case text with a space or an Uzbek apostrophe is still prose


def prose(text):
    text = text.strip()
    if len(text) < 2 or not WORD.search(text):
        return False
    if CODE.match(text) and not KEEP_LOWER.search(text):
        return False
    if re.match(r"^(https?:|[a-z]+://|assets/|data:|[\w.-]+\.(js|css|png|webp|glb|json|html))", text):
        return False
    if re.match(r"^[\w.$]+(\.[\w$]+)+$", text) or re.match(r"^[A-Z0-9_]{3,}$", text):
        return False  # class names and constants
    return True


class Page(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.found, self.skip = [], 0

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag in ("script", "style") or attrs.get("translate") == "no" or self.skip:
            if tag not in ("br", "img", "input", "meta", "link", "hr", "source"):
                self.skip += 1
            return
        for name in ATTRS:
            if attrs.get(name):
                self.found.append(attrs[name])

    def handle_endtag(self, tag):
        if self.skip:
            self.skip -= 1

    def handle_data(self, data):
        if not self.skip and data.strip():
            self.found.append(re.sub(r"\s+", " ", data.strip()))


def literals(source, java):
    out = []
    pattern = r'"((?:[^"\\\n]|\\.)*)"' if java else r'"((?:[^"\\\n]|\\.)*)"|\'((?:[^\'\\\n]|\\.)*)\'|`((?:[^`\\]|\\.)*)`'
    for match in re.finditer(pattern, source):
        raw = next(group for group in match.groups() if group is not None)
        for piece in re.split(r"\$\{[^}]*\}", raw):
            piece = piece.replace('\\"', '"').replace("\\'", "'").replace("\\n", "\n").replace("\\/", "/")
            piece = re.sub(r"\\u([0-9a-fA-F]{4})", lambda m: chr(int(m.group(1), 16)), piece)
            for line in piece.split("\n"):
                out.append(line)
    return out


def identifier(text, code):
    """True for a code literal that is a key or a name, not something shown on the screen."""
    if re.search(r"\s", text):
        return False
    if re.search(r"[a-z0-9][A-Z]|^[$#.]|[_()=\[\]{}<>]|^(get|set|is|has)[A-Z]", text):
        return True
    if re.fullmatch(r"[a-z0-9-]+", text):
        token = re.escape(text)
        return bool(re.search(r"[.\[]" + token + r"\b|\b" + token + r"\s*:|\(\"" + token + r"\"|data-" + token
                              + r"|===? \"" + token + r"\"|case \"" + token + r"\"", code))
    return False


def main():
    found = set()
    page = Page()
    page.feed((ROOT / "prototypes/launcher/index.html").read_text(encoding="utf-8"))
    found.update(page.found)
    script = (ROOT / "prototypes/launcher/launcher.js").read_text(encoding="utf-8")
    java = "\n".join((JAVA / name).read_text(encoding="utf-8") for name in JAVA_FILES if (JAVA / name).exists())
    code = script + java
    found.update(text for text in literals(script, False) if not identifier(text.strip(), code))
    found.update(text for text in literals(java, True) if not identifier(text.strip(), code))
    strings = (ROOT / "android/app/src/main/res/values/strings.xml").read_text(encoding="utf-8")
    for value in re.findall(r"<string[^>]*>(.*?)</string>", strings, re.S):
        found.add(html.unescape(value).replace("\\'", "'").replace("\\n", " "))
    found.update(EXTRA)
    kept = sorted({text.strip(" \u00a0") for text in found if prose(text)}, key=lambda t: (t.lower(), t))
    (ROOT / "tools/i18n/source.json").write_text(json.dumps(kept, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(len(kept), "fragments")


if __name__ == "__main__":
    sys.exit(main())
