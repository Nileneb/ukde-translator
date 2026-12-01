"""Writes device-models/manifest.json (path, size, sha256) for the in-app downloader.

Upload every file of device-models/ under BASE_URL keeping relative paths, then ship the manifest URL in the app.
"""
import hashlib
import json
import sys
from pathlib import Path

root = Path(__file__).resolve().parent.parent / "device-models"
files = []
for p in sorted(root.rglob("*")):
    if p.is_file() and p != root / "manifest.json":
        h = hashlib.sha256()
        with p.open("rb") as f:
            for chunk in iter(lambda: f.read(1 << 20), b""):
                h.update(chunk)
        files.append({"path": str(p.relative_to(root)), "size": p.stat().st_size, "sha256": h.hexdigest()})
version = sys.argv[1] if len(sys.argv) > 1 else "1"
(root / "manifest.json").write_text(json.dumps({"version": version, "files": files}, indent=1))
print(f"{len(files)} files, {sum(f['size'] for f in files) / 1e6:.0f} MB")
