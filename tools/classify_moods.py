#!/usr/bin/env python3
"""Sort downloaded stickers into the app's moods by keywords in their GIPHY titles,
then copy the matched ones into both apps (iOS and Android) with a stickers.json index.

    python3 classify_moods.py <creator>
"""
import json
import pathlib
import re
import shutil
import sys

# Checked in this order: a sticker titled "sad angry" counts as meltdown, not panic.
MOODS = [
    ("meltdown", "crying cry sad forgive sorry rejected melting disappear goodbye please down rain"),
    ("panic", "shock shocked omg panic angry angrycat rage frustrated grumpy fed help storm electric fear scared"),
    ("worried", "nervous confused sweating sweat stressed stress pressure tired embarrassed sick awkward"),
    ("nudge", "hello stare judge suspicious sus huh what whats excuse listen check alarm ringing wake wakeup "
              "morning hurry typing serious provoke quiet thinking think patience"),
    ("chill", "relaxing relaxed chill chilling coffee tea teatime sleepy sleep yawn bed sip bathing waiting "
              "icecream vibing"),
    ("happy", "happy excited yes good awesome celebrate dance dancing laugh congrats win party thumbs done "
              "well yep smile sparkle flexing love loving kiss hug hugs huggies heart hearts blushing awww"),
]
KEYWORDS = [(mood, set(words.split())) for mood, words in MOODS]


def mood_for(title: str):
    core = re.sub(r"\s*(Sticker|GIF)\s+by\s+.*$", "", title, flags=re.I).lower()
    words = set(re.findall(r"[a-z]+", core))
    for mood, keys in KEYWORDS:
        if words & keys:
            return mood
    return None


REPO = pathlib.Path(__file__).resolve().parent.parent
APP_DIRS = [REPO / "ios/Gugu/Stickers", REPO / "android/app/src/main/assets/stickers"]


def main(src: str):
    src_dir = pathlib.Path(src)
    manifest = json.loads((src_dir / "manifest.json").read_text())
    # Hand-picked moods from label_server.py win over the keyword rules; "skip" drops a sticker.
    manual_path = src_dir / "manual_moods.json"
    manual = json.loads(manual_path.read_text()) if manual_path.exists() else {}
    index = {mood: [] for mood, _ in MOODS}
    for it in manifest:
        mood = manual.get(it["file"]) or mood_for(it["title"])
        if mood and mood != "skip":
            index[mood].append(it["file"])
    # Extra picks for moods without keywords (e.g. "bailed"): a sticker can be in two moods.
    in_apps = {f for files in index.values() for f in files}
    for pick_path in sorted(src_dir.glob("pick_*.json")):
        extra_mood = pick_path.stem[len("pick_"):]
        picks = json.loads(pick_path.read_text())
        index[extra_mood] = [it["file"] for it in manifest if picks.get(it["file"]) == "yes" and it["file"] in in_apps]
    for dest_dir in APP_DIRS:  # both apps get the same set
        shutil.rmtree(dest_dir, ignore_errors=True)
        dest_dir.mkdir(parents=True)
        for files in index.values():
            for f in files:
                shutil.copy2(src_dir / f, dest_dir / f)
        (dest_dir / "stickers.json").write_text(json.dumps(index, indent=1))
    unique = {f for v in index.values() for f in v}  # a sticker can sit in two moods
    total = len(unique)
    size = sum((src_dir / f).stat().st_size for f in unique)
    print(f"{total} of {len(manifest)} stickers matched, {size / 1_048_576:.1f} MB, copied into both apps")
    for mood, files in index.items():
        print(f"  {mood:9s}{len(files)}")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("usage: python3 classify_moods.py <downloaded-folder>")
    main(sys.argv[1])
