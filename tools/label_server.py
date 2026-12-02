#!/usr/bin/env python3
"""Tiny local page for sorting stickers into moods by hand.

    python3 label_server.py <creator>              # sort into moods
    python3 label_server.py <creator> --pick bailed  # choose extras for "鸽了"
    # then open http://127.0.0.1:8765

Sort mode shows the stickers the keyword rules couldn't place (add --all to review every one)
and saves to <folder>/manual_moods.json. Pick mode walks through every sticker in the apps
(saddest moods first) and saves yes/no to <folder>/pick_<mood>.json; a sticker can then be in
two moods at once. classify_moods.py applies both. Listens on localhost only.
"""
import argparse
import json
import pathlib
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

sys.path.insert(0, str(pathlib.Path(__file__).parent))
from classify_moods import mood_for  # noqa: E402

MOODS = ["happy", "chill", "nudge", "worried", "panic", "meltdown", "skip"]
PICK_NAMES = {"bailed": "鸽了"}
SAD_FIRST = ["meltdown", "worried", "panic", "chill", "nudge", "happy"]
PAGE = (pathlib.Path(__file__).parent / "label_page.html").read_bytes()


def make_handler(folder: pathlib.Path, show_all: bool, pick):
    manifest = json.loads((folder / "manifest.json").read_text())
    manual_path = folder / "manual_moods.json"
    manual = json.loads(manual_path.read_text()) if manual_path.exists() else {}
    items = [
        {"file": it["file"], "title": it.get("title", ""),
         "auto": manual.get(it["file"]) or mood_for(it.get("title", ""))}
        for it in manifest
    ]
    if pick:
        labels_path = folder / f"pick_{pick}.json"
        allowed = {"yes", "no"}
        items = [it for it in items if it["auto"] not in (None, "skip")]  # only stickers already in the apps
        items.sort(key=lambda it: SAD_FIRST.index(it["auto"]))
        choices = [{"key": "yes", "name": f"放进「{PICK_NAMES.get(pick, pick)}」", "hint": "也会出现在这个状态", "color": pick},
                   {"key": "no", "name": "不放", "hint": "只留在原来的分类", "color": "skip"}]
    else:
        labels_path = manual_path
        allowed = set(MOODS)
        if not show_all:  # keep anything already hand-labelled, so it can be revisited
            items = [it for it in items if mood_for(it["title"]) is None or it["file"] in manual]
        choices = None
    labels = json.loads(labels_path.read_text()) if labels_path.exists() else {}
    files = {it["file"] for it in items}

    class Handler(BaseHTTPRequestHandler):
        def log_message(self, *args):
            pass

        def send(self, code, body, ctype):
            self.send_response(code)
            self.send_header("Content-Type", ctype)
            self.send_header("Cache-Control", "no-store" if ctype.startswith("application/json") else "max-age=3600")
            self.end_headers()
            self.wfile.write(body)

        def do_GET(self):
            if self.path in ("/", "/index.html"):
                return self.send(200, PAGE, "text/html; charset=utf-8")
            if self.path == "/api/items":
                body = json.dumps({"items": items, "labels": labels, "choices": choices}, ensure_ascii=False).encode()
                return self.send(200, body, "application/json; charset=utf-8")
            if self.path.startswith("/img/"):
                name = self.path[len("/img/"):]
                if name in files:  # only serve files from the manifest, nothing else on disk
                    return self.send(200, (folder / name).read_bytes(), "image/webp")
            self.send(404, b"not found", "text/plain")

        def do_POST(self):
            if self.path != "/api/label":
                return self.send(404, b"not found", "text/plain")
            data = json.loads(self.rfile.read(int(self.headers.get("Content-Length", 0))))
            name, mood = data.get("file"), data.get("mood")
            if name not in files or (mood is not None and mood not in allowed):
                return self.send(400, b"bad request", "text/plain")
            if mood is None:
                labels.pop(name, None)
            else:
                labels[name] = mood
            labels_path.write_text(json.dumps(labels, indent=1, ensure_ascii=False))
            self.send(200, b'{"ok":true}', "application/json")

    return Handler


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("folder", help="folder made by giphy_download.py (has manifest.json)")
    ap.add_argument("--all", action="store_true", help="review every sticker, not just unclassified ones")
    ap.add_argument("--pick", choices=sorted(PICK_NAMES), help="choose extra stickers for this mood")
    ap.add_argument("--port", type=int, default=8765)
    args = ap.parse_args()
    folder = pathlib.Path(args.folder).resolve()
    server = ThreadingHTTPServer(("127.0.0.1", args.port), make_handler(folder, args.all, args.pick))
    print(f"Open http://127.0.0.1:{args.port}", flush=True)
    server.serve_forever()


if __name__ == "__main__":
    main()
