#!/usr/bin/env python3
"""Upload a local storage folder (default backend/data/storage) to the Supabase Storage bucket.

Paths are kept as-is (thumbnails/scenario-1/ab/cd/<sha256>.png ...), which is what the database
references, so scenarios created with local storage work again once the API runs with
APP_STORAGE_TYPE=supabase. Safe to run several times (existing objects are overwritten with the
same bytes). Standard library only.

    cd backend
    SUPABASE_URL=https://<ref>.supabase.co SUPABASE_SERVICE_ROLE_KEY=... \\
        python3 scripts/upload_storage_to_supabase.py [storage_dir]
"""
import json
import mimetypes
import os
import sys
import urllib.error
import urllib.request
from pathlib import Path

CONTENT_TYPES = {
    ".png": "image/png", ".jpg": "image/jpeg", ".webp": "image/webp", ".gif": "image/gif",
    ".svg": "image/svg+xml", ".webm": "audio/webm", ".ogg": "audio/ogg", ".mp4": "audio/mp4",
    ".aac": "audio/aac", ".mp3": "audio/mpeg", ".wav": "audio/wav", ".flac": "audio/flac",
    ".m4a": "audio/x-m4a", ".opus": "audio/opus", ".aiff": "audio/aiff",
}


def request(url, key, method, data=None, headers=None):
    req = urllib.request.Request(url, data=data, method=method)
    req.add_header("apikey", key)
    if key.startswith("eyJ"):  # legacy JWT service_role key
        req.add_header("Authorization", "Bearer " + key)
    for name, value in (headers or {}).items():
        req.add_header(name, value)
    try:
        with urllib.request.urlopen(req, timeout=120) as res:
            return res.status, res.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")


def main():
    base = os.environ.get("SUPABASE_URL", "").rstrip("/")
    key = os.environ.get("SUPABASE_SERVICE_ROLE_KEY", "").strip()
    bucket = os.environ.get("APP_STORAGE_BUCKET", "vignette-media")
    root = Path(sys.argv[1] if len(sys.argv) > 1 else "data/storage").resolve()
    if not base or not key:
        sys.exit("Set SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY (secret / service_role key).")
    if not root.is_dir():
        sys.exit(f"Storage folder not found: {root}")

    api = base + "/storage/v1"
    status, body = request(api + "/bucket", key, "POST",
                           json.dumps({"id": bucket, "name": bucket, "public": False}).encode(),
                           {"Content-Type": "application/json"})
    if status >= 300 and "Duplicate" not in body and "already exists" not in body:
        sys.exit(f"Cannot create/use bucket '{bucket}' (HTTP {status}): {body}")

    uploaded = skipped = failed = 0
    for path in sorted(p for p in root.rglob("*") if p.is_file()):
        rel = path.relative_to(root).as_posix()
        # Only files named by the API: no spaces (macOS "x 2.png" copies), no temp uploads.
        if " " in rel or rel.endswith(".tmp") or path.name.startswith("."):
            skipped += 1
            continue
        ctype = CONTENT_TYPES.get(path.suffix.lower()) or mimetypes.guess_type(path.name)[0] or "application/octet-stream"
        status, body = request(f"{api}/object/{bucket}/{rel}", key, "POST", path.read_bytes(),
                               {"Content-Type": ctype, "x-upsert": "true"})
        if status < 300:
            uploaded += 1
            print(f"ok    {rel}")
        else:
            failed += 1
            print(f"FAIL  {rel} (HTTP {status}): {body[:200]}")

    print(f"\n{uploaded} uploaded, {skipped} skipped, {failed} failed -> bucket '{bucket}'")
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
