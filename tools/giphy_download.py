#!/usr/bin/env python3
"""Download every sticker a GIPHY creator has published, via the official GIPHY API.

Key is read from $GIPHY_API_KEY or ~/.config/giphy/key (never pass it on the command line).

    python3 giphy_download.py <creator> --list      # count + estimated size, downloads nothing
    python3 giphy_download.py <creator>             # download into ./<creator>/
"""
import argparse
import json
import os
import pathlib
import sys
import time
import urllib.parse
import urllib.request

API = "https://api.giphy.com/v1/stickers/search"


def load_key() -> str:
    key = os.environ.get("GIPHY_API_KEY", "").strip()
    if not key:
        f = pathlib.Path.home() / ".config/giphy/key"
        if f.exists():
            key = f.read_text().strip()
    if not key:
        sys.exit("No API key: set GIPHY_API_KEY or put it in ~/.config/giphy/key")
    return key


def fetch_all(username: str, key: str) -> list[dict]:
    """Page through search results for @username, keeping only that creator's items."""
    seen, items, offset = set(), [], 0
    while True:
        qs = urllib.parse.urlencode({"api_key": key, "q": f"@{username}", "limit": 50, "offset": offset})
        with urllib.request.urlopen(f"{API}?{qs}", timeout=30) as r:
            data = json.load(r)
        page = data.get("data", [])
        for it in page:
            if it.get("username", "").lower() == username.lower() and it["id"] not in seen:
                seen.add(it["id"])
                items.append(it)
        total = data.get("pagination", {}).get("total_count", 0)
        offset += len(page)
        if not page or offset >= total or offset >= 4999:  # API caps offset at 4999
            return items
        time.sleep(0.3)  # be gentle with the beta-key rate limit


def best_file(it: dict) -> tuple[str, str, int]:
    """Prefer the original animated WebP (small, keeps transparency); fall back to GIF."""
    orig = it["images"]["original"]
    if orig.get("webp"):
        return orig["webp"], "webp", int(orig.get("webp_size") or 0)
    return orig["url"], "gif", int(orig.get("size") or 0)


def safe_name(it: dict) -> str:
    slug = "".join(c if c.isalnum() or c in "-_" else "-" for c in (it.get("slug") or it["id"]))
    return slug[:80]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("username")
    ap.add_argument("--list", action="store_true", help="only show what would be downloaded")
    ap.add_argument("--out", default=None)
    args = ap.parse_args()

    key = load_key()
    items = fetch_all(args.username, key)
    total_bytes = sum(best_file(it)[2] for it in items)
    print(f"@{args.username}: {len(items)} stickers, about {total_bytes / 1_048_576:.1f} MB")
    if args.list:
        for it in items[:10]:
            print("  ", it.get("title") or it["id"])
        if len(items) > 10:
            print(f"   … and {len(items) - 10} more")
        return

    out = pathlib.Path(args.out or pathlib.Path(__file__).parent / args.username)
    out.mkdir(parents=True, exist_ok=True)
    manifest = []
    for i, it in enumerate(items, 1):
        url, ext, _ = best_file(it)
        dest = out / f"{safe_name(it)}.{ext}"
        if not dest.exists():
            req = urllib.request.Request(url, headers={"User-Agent": "sticker-downloader"})
            with urllib.request.urlopen(req, timeout=60) as r:
                dest.write_bytes(r.read())
            time.sleep(0.1)
        manifest.append({"file": dest.name, "id": it["id"], "title": it.get("title", ""),
                         "giphy_url": it.get("url", "")})
        print(f"[{i}/{len(items)}] {dest.name}")
    (out / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2))
    print(f"Done → {out}")


if __name__ == "__main__":
    main()
