"""Regression checks for the small offline distribution. No emulator required."""
import collections
from pathlib import Path
import re
import xml.etree.ElementTree as xml

manifest = xml.parse("AndroidManifest.xml")
android = "{http://schemas.android.com/apk/res/android}"
assert not any(tag.tag.startswith("uses-permission") for tag in manifest.iter())
app = manifest.find("application")
assert app.get(android + "allowBackup") == "false"
assert app.get(android + "usesCleartextTraffic") == "false"
assert manifest.find("uses-sdk").get(android + "minSdkVersion") == "22"
assert len(app.findall("service")) == 1
assert app.find("service").get(android + "permission") == "android.permission.BIND_INPUT_METHOD"
assert not app.findall("provider") and not app.findall("receiver")
assert {a.get(android + "name") for a in app.findall("activity")
        if a.get(android + "exported") == "true"} == {".Home"}
for file in Path("src").rglob("*.java"):
    source = file.read_text(encoding="utf-8")
    for token in ("java.net.", "android.net.", "android.telephony.", "ACTION_CALL", "ACTION_DIAL",
                  "ACTION_SEND", "sendKeyEvent", "sendDownUpKeyEvents", "performEditorAction",
                  "android.util.Log", "getClipboard", "ClipboardManager", "WebView", "Runtime.exec"):
        assert token not in source, (file, token)
entries = collections.defaultdict(set)
assert {p.name for p in Path("assets").iterdir()} == {"joyo.txt", "words.txt"}
for file in Path("assets").glob("*.txt"):
    for line in file.read_text(encoding="utf-8").splitlines():
        if line.startswith("#"):
            continue
        reading, *words = line.split(" ")
        assert re.fullmatch("[ぁ-ゖー]+", reading) and words and all(words), line
        assert all(re.fullmatch(r"[ぁ-ゖァ-ヺー々一-鿿𠮟]+", w) for w in words), line
        entries[reading].update(words)
assert len({word for values in entries.values() for word in values if len(word) == 1 and ord(word) > 0x4000}) >= 2136
print("Offline checks passed.", len(entries), "readings,", sum(map(len, entries.values())), "entries")
