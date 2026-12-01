#!/usr/bin/env python3
"""Find F-Droid apps that are Flutter apps without downloading them.

Reads index-v1.json, takes each package's newest APK that has arm64-v8a code, then fetches
only the zip's end-of-central-directory and central directory over HTTP Range requests and
checks for lib/arm64-v8a/libflutter.so.

  find_flutter.py <index-v1.json> <out.tsv>
Output rows: size  pkg  apk  minSdk  nativeLibs(comma)  name
"""
import json, struct, sys, urllib.request
from concurrent.futures import ThreadPoolExecutor

REPO = "https://f-droid.org/repo/"
UA = {"User-Agent": "denizen-compat-scan"}


def get(url, rng):
    req = urllib.request.Request(url, headers={**UA, "Range": rng})
    with urllib.request.urlopen(req, timeout=30) as r:
        return r.read()


def zip_names(url, size):
    tail = get(url, "bytes=-65558")
    i = tail.rfind(b"PK\x05\x06")
    if i < 0:
        return None
    cd_size, cd_off = struct.unpack("<II", tail[i + 12:i + 20])
    cd = get(url, f"bytes={cd_off}-{cd_off + cd_size - 1}")
    names, p = [], 0
    while p + 46 <= len(cd) and cd[p:p + 4] == b"PK\x01\x02":
        n, e, c = struct.unpack("<HHH", cd[p + 28:p + 34])
        names.append(cd[p + 46:p + 46 + n].decode("utf-8", "replace"))
        p += 46 + n + e + c
    return names


def check(row):
    size, pkg, apk, minsdk, name = row
    try:
        names = zip_names(REPO + apk, size)
    except Exception as ex:
        return ("ERR", row, str(ex))
    if not names:
        return ("ERR", row, "no central directory")
    libs = sorted(n.split("/")[-1] for n in names if n.startswith("lib/arm64-v8a/"))
    if "libflutter.so" in libs:
        return ("FLUTTER", row, ",".join(libs))
    return ("OTHER", row, "")


def main():
    idx = json.load(open(sys.argv[1]))
    names = {a["packageName"]: (a.get("name") or a.get("localized", {}).get("en-US", {}).get("name") or "")
             for a in idx["apps"]}
    rows = []
    for pkg, vers in idx["packages"].items():
        cand = [v for v in vers if "arm64-v8a" in (v.get("nativecode") or [])]
        if not cand:
            continue
        v = max(cand, key=lambda v: v.get("versionCode", 0))
        rows.append((v["size"], pkg, v["apkName"], v.get("minSdkVersion", "?"), names.get(pkg, "")))
    print(f"{len(rows)} packages with arm64 native code", file=sys.stderr)
    out = open(sys.argv[2], "w")
    found = errs = 0
    with ThreadPoolExecutor(16) as ex:
        for k, (kind, row, info) in enumerate(ex.map(check, rows), 1):
            if kind == "FLUTTER":
                found += 1
                out.write("\t".join(map(str, row[:4])) + f"\t{info}\t{row[4]}\n")
                out.flush()
            elif kind == "ERR":
                errs += 1
            if k % 200 == 0:
                print(f"{k}/{len(rows)} checked, {found} flutter, {errs} errors", file=sys.stderr)
    print(f"done: {found} flutter, {errs} errors", file=sys.stderr)


main()
