#!/usr/bin/env python3
"""
Add the newest yt-dlp and gallery-dl to the engine folder, so they ship in the APK and in the
signed weekly engine bundle:

    <usr>/share/masterdm/yt-dlp           official yt-dlp release (checked against SHA2-256SUMS)
    <usr>/share/masterdm/gallery-dl.pyz   gallery-dl + requests, packed as one Python zip app

and record their versions in <usr>/versions.json (shown in the app's Settings).

Usage: fetch_media_tools.py <usr-dir>
"""
import hashlib
import json
import os
import shutil
import subprocess
import sys
import tempfile
import urllib.request
import zipapp
import zipfile

YTDLP = "https://github.com/yt-dlp/yt-dlp/releases/latest/download/"
WHEELS = ["gallery-dl", "requests", "urllib3", "idna", "certifi", "charset-normalizer"]


def fetch(url: str, tries: int = 5) -> bytes:
    """Download with retries: one network hiccup on the build server must not fail the build."""
    import time
    for n in range(1, tries + 1):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "masterdm-build"})
            with urllib.request.urlopen(req, timeout=120) as r:
                return r.read()
        except OSError as e:
            if n == tries:
                raise
            print(f"download failed ({e}), retry {n}/{tries - 1} in {10 * n}s", file=sys.stderr)
            time.sleep(10 * n)


def main():
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    usr = os.path.abspath(sys.argv[1])
    share = os.path.join(usr, "share", "masterdm")
    os.makedirs(share, exist_ok=True)

    # yt-dlp: the official zip app, verified against the release's own checksum list.
    data = fetch(YTDLP + "yt-dlp")
    sums = fetch(YTDLP + "SHA2-256SUMS").decode()
    want = next((l.split()[0] for l in sums.splitlines() if l.strip().endswith(" yt-dlp")), None)
    got = hashlib.sha256(data).hexdigest()
    if want != got:
        raise SystemExit(f"yt-dlp checksum mismatch: expected {want}, got {got}")
    with open(os.path.join(share, "yt-dlp"), "wb") as f:
        f.write(data)
    with zipfile.ZipFile(os.path.join(share, "yt-dlp")) as z:
        ver_src = z.read("yt_dlp/version.py").decode()
    ytdlp_ver = next(l.split("'")[1] for l in ver_src.splitlines() if l.startswith("__version__"))
    print("yt-dlp", ytdlp_ver, got)

    # gallery-dl: pure-Python wheels (any platform) unpacked into one zip app.
    tmp = tempfile.mkdtemp()
    wheels, site = os.path.join(tmp, "wheels"), os.path.join(tmp, "site")
    subprocess.run([sys.executable, "-m", "pip", "download", "--quiet", "--no-deps", "--only-binary=:all:",
                    "--python-version", "3.12", "--implementation", "py", "--abi", "none", "--platform", "any",
                    "-d", wheels] + WHEELS, check=True)
    os.makedirs(site)
    gdl_ver = "?"
    for w in sorted(os.listdir(wheels)):
        if w.startswith("gallery_dl-"):
            gdl_ver = w.split("-")[1]
        with zipfile.ZipFile(os.path.join(wheels, w)) as z:
            z.extractall(site)
    for name in os.listdir(site):
        if name.endswith(".dist-info") or name == "bin":
            shutil.rmtree(os.path.join(site, name), ignore_errors=True)
    with open(os.path.join(site, "__main__.py"), "w") as f:
        f.write('import runpy\nrunpy.run_module("gallery_dl", run_name="__main__")\n')
    zipapp.create_archive(site, os.path.join(share, "gallery-dl.pyz"))
    shutil.rmtree(tmp, ignore_errors=True)
    print("gallery-dl", gdl_ver)

    vp = os.path.join(usr, "versions.json")
    v = json.load(open(vp)) if os.path.isfile(vp) else {}
    v["yt-dlp"] = ytdlp_ver
    v["gallery-dl"] = gdl_ver
    json.dump(v, open(vp, "w"), indent=1)


if __name__ == "__main__":
    main()
