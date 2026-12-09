#!/usr/bin/env python3
"""
Download the Android (aarch64) builds of aria2, wget2 and axel from the Termux
package repository, together with every library they depend on, and lay them out
the way the app expects:

    <out>/bin/{aria2c,wget2,axel}
    <out>/lib/*.so*
    <out>/etc/tls/cert.pem

Usage: fetch_engines.py <out-dir> [--index-file PATH]   (--index-file is for testing)
"""
import glob
import gzip
import lzma
import os
import re
import shutil
import subprocess
import sys
import tempfile
import urllib.request

REPO = "https://packages.termux.dev/apt/termux-main"
ARCH = "aarch64"
WANT = ["aria2", "wget2", "axel", "lftp", "curl", "ca-certificates"]
# Engine packages whose versions the in-app updater compares (binary -> package).
ENGINE_PKGS = {"aria2c": "aria2", "wget2": "wget2", "axel": "axel", "lftp": "lftp", "curl": "curl"}
# Needed binaries; the build fails loudly if one is missing.
BINARIES = ["aria2c", "wget2", "axel", "lftp", "curl"]
# Packages that are Termux plumbing, not libraries our binaries load.
SKIP = {
    "termux-tools", "termux-exec", "termux-am", "termux-am-socket", "termux-licenses",
    "apt", "dpkg", "bash", "dash", "coreutils", "busybox", "util-linux", "command-not-found",
}
PREFIX = "data/data/com.termux/files/usr"


def fetch(url: str) -> bytes:
    with urllib.request.urlopen(url, timeout=120) as r:
        return r.read()


def load_index(index_file=None) -> str:
    if index_file:
        return open(index_file, encoding="utf-8", errors="replace").read()
    base = f"{REPO}/dists/stable/main/binary-{ARCH}"
    last = None
    for name in ("Packages.xz", "Packages.gz", "Packages"):
        try:
            data = fetch(f"{base}/{name}")
            if name.endswith(".xz"):
                data = lzma.decompress(data)
            elif name.endswith(".gz"):
                data = gzip.decompress(data)
            return data.decode("utf-8", "replace")
        except Exception as e:  # try the next compression
            last = e
    raise SystemExit(f"Could not download the Termux package index: {last}")


def parse_index(text: str) -> dict:
    pkgs = {}
    for block in text.split("\n\n"):
        fields = {}
        key = None
        for line in block.splitlines():
            if line.startswith((" ", "\t")):
                if key:
                    fields[key] += "\n" + line.strip()
                continue
            if ":" in line:
                key, _, val = line.partition(":")
                fields[key.strip()] = val.strip()
        name = fields.get("Package")
        if name and "Filename" in fields:
            pkgs[name] = fields
    return pkgs


def deps_of(fields: dict, pkgs: dict):
    raw = ", ".join(filter(None, [fields.get("Pre-Depends"), fields.get("Depends")]))
    for part in filter(None, (p.strip() for p in raw.split(","))):
        # "a | b" alternatives: take the first one the repo actually has.
        for alt in part.split("|"):
            name = re.sub(r"\(.*?\)", "", alt).split(":")[0].strip()
            if name in pkgs:
                yield name
                break


def resolve(pkgs: dict) -> list:
    todo, seen = list(WANT), []
    while todo:
        name = todo.pop(0)
        if name in seen or name in SKIP:
            continue
        if name not in pkgs:
            raise SystemExit(f"Package '{name}' not found in the Termux repo for {ARCH}.")
        seen.append(name)
        todo.extend(deps_of(pkgs[name], pkgs))
    return seen


def main():
    args = sys.argv[1:]
    index_file = None
    if "--index-file" in args:
        i = args.index("--index-file")
        index_file = args[i + 1]
        del args[i:i + 2]
    if not args:
        raise SystemExit(__doc__)
    out = os.path.abspath(args[0])

    pkgs = parse_index(load_index(index_file))
    chosen = resolve(pkgs)
    print(f"Resolved {len(chosen)} packages: {', '.join(chosen)}")
    if index_file:
        return

    tmp = tempfile.mkdtemp()
    stage = os.path.join(tmp, "stage")
    os.makedirs(stage)
    for name in chosen:
        url = f"{REPO}/{pkgs[name]['Filename']}"
        deb = os.path.join(tmp, name + ".deb")
        print("  fetching", name)
        with open(deb, "wb") as f:
            f.write(fetch(url))
        subprocess.run(["dpkg-deb", "-x", deb, stage], check=True)

    usr = os.path.join(stage, PREFIX)
    os.makedirs(os.path.join(out, "bin"), exist_ok=True)
    os.makedirs(os.path.join(out, "lib"), exist_ok=True)
    os.makedirs(os.path.join(out, "etc", "tls"), exist_ok=True)

    for b in BINARIES:
        src = os.path.join(usr, "bin", b)
        if not os.path.isfile(src):
            raise SystemExit(f"Expected binary missing from Termux packages: {b}")
        shutil.copy2(src, os.path.join(out, "bin", b), follow_symlinks=True)

    n_libs = 0
    for src in glob.glob(os.path.join(usr, "lib", "*.so*")):
        if os.path.isfile(src):  # follows symlinks, so every name is a real file
            shutil.copy2(src, os.path.join(out, "lib", os.path.basename(src)), follow_symlinks=True)
            n_libs += 1

    # OpenSSL 3 loads "providers" (legacy.so, ...) from lib/ossl-modules at run time. Termux's
    # libcrypto looks for them under /data/data/com.termux/..., which the app cannot read, so
    # aria2 dies at start-up with "OSSL_PROVIDER_load 'legacy' failed" unless they are bundled
    # here and OPENSSL_MODULES points at them (see Engines.env).
    mods = glob.glob(os.path.join(usr, "lib", "ossl-modules", "*.so"))
    if not any(os.path.basename(m) == "legacy.so" for m in mods):
        raise SystemExit("OpenSSL legacy provider (lib/ossl-modules/legacy.so) missing; aria2 would not start.")
    os.makedirs(os.path.join(out, "lib", "ossl-modules"), exist_ok=True)
    for src in mods:
        shutil.copy2(src, os.path.join(out, "lib", "ossl-modules", os.path.basename(src)), follow_symlinks=True)
    print("OpenSSL modules:", ", ".join(sorted(os.path.basename(m) for m in mods)))

    cert = os.path.join(usr, "etc", "tls", "cert.pem")
    if os.path.isfile(cert):
        shutil.copy2(cert, os.path.join(out, "etc", "tls", "cert.pem"), follow_symlinks=True)
    else:
        print("WARNING: no CA bundle (etc/tls/cert.pem) found; HTTPS will fail verification.")

    import json
    versions = {b: pkgs[pk].get("Version", "") for b, pk in ENGINE_PKGS.items() if pk in pkgs}
    with open(os.path.join(out, "versions.json"), "w") as f:
        json.dump(versions, f, indent=1)
    print("Versions:", versions)
    print(f"Installed {len(BINARIES)} binaries and {n_libs} libraries into {out}")
    shutil.rmtree(tmp, ignore_errors=True)


if __name__ == "__main__":
    main()
