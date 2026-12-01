#!/usr/bin/env python3
"""Summarize probe/*.json: engine versions, native libs needing the ELF loader, plugin channels.
  summarize.py <probe-dir> [staged-rev ...]
"""
import collections, glob, json, os, sys

d = sys.argv[1]
staged = set(sys.argv[2:])
apps = []
for f in sorted(glob.glob(os.path.join(d, "*.json"))):
    try:
        apps.append(json.load(open(f)))
    except Exception:
        pass
print(f"{len(apps)} apps probed")
lanes = collections.Counter(a.get("lane") for a in apps)
print("lanes:", dict(lanes))

snap = collections.Counter()
revs_for = {}
for a in apps:
    h = (a.get("snapshot") or {}).get("versionHash", "none")
    snap[h] += 1
    revs_for.setdefault(h, set()).update(a.get("engineRevisions") or [])
print("\nDart snapshot versions (apps, engine revision candidates):")
cum = 0
for h, n in snap.most_common():
    cum += n
    revs = sorted(revs_for[h])
    mark = " STAGED" if staged & set(revs) else ""
    print(f"  {n:4d} ({100*cum//len(apps):3d}% cum)  {h}  {' '.join(r[:10] for r in revs)}{mark}")

elf = collections.Counter()
elf_apps = 0
for a in apps:
    libs = {l["name"] for l in a.get("nativeLibs", []) if l["abi"] == "arm64-v8a" and l["policy"] == "elf"}
    if libs:
        elf_apps += 1
    elf.update(libs)
print(f"\nApps needing ELF libs: {elf_apps}/{len(apps)}")
for n, c in elf.most_common(40):
    print(f"  {c:4d}  {n}")

ch = collections.Counter()
for a in apps:
    ch.update(c for c in a.get("channels", []) if not c.startswith("flutter/"))
print("\nTop non-core channels:")
for n, c in ch.most_common(80):
    print(f"  {c:4d}  {n}")

unsup = collections.Counter(a.get("unsupportedReason") for a in apps if a.get("unsupportedReason"))
print("\nUnsupported reasons:")
for n, c in unsup.most_common(20):
    print(f"  {c:4d}  {n}")
