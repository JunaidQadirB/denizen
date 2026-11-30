#!/usr/bin/env python3
"""Lists the android.* classes, methods and fields an APK references that Denizen's
framework doesn't have, resolved the way ART links: a method or field may live on a
superclass or (for methods) an interface. App classes are followed up to the framework
class they extend, so `MyActivity.getWindow()` counts as a call into Activity.

    lanej/missing-refs.py [-v] <app.apk> [runtime dex dir]
      -v: under each missing class, the members the app uses from it
      runtime dex dir: default ~/Library/Application Support/Denizen/art/lib/java/dex/art

These are static references, an upper bound: AndroidX keeps code for newer Android
versions in classes that never run at our SDK level, and ART links lazily, so only what
actually executes must exist. Use it to see the size of the gap and what to look at
first, then confirm by running the app.
"""
import collections
import os
import struct
import sys
import zipfile


def uleb(b, i):
    result = shift = 0
    while True:
        x = b[i]
        i += 1
        result |= (x & 0x7F) << shift
        shift += 7
        if x < 0x80:
            return result, i


class Dex:
    def __init__(self, b):
        self.b = b
        u = lambda off: struct.unpack_from('<I', b, off)[0]
        (n_str, o_str, n_type, o_type, n_proto, o_proto, n_field, o_field,
         n_meth, o_meth, n_cls, o_cls) = struct.unpack_from('<12I', b, 0x38)
        self.strings = []
        for k in range(n_str):
            off = u(o_str + 4 * k)
            _, off = uleb(b, off)
            end = b.index(0, off)
            self.strings.append(b[off:end].decode('utf-8', 'replace'))
        self.types = [self.strings[u(o_type + 4 * k)] for k in range(n_type)]
        self.protos = []
        for k in range(n_proto):
            _, ret, params = struct.unpack_from('<3I', b, o_proto + 12 * k)
            args = []
            if params:
                n = u(params)
                args = [self.types[struct.unpack_from('<H', b, params + 4 + 2 * j)[0]] for j in range(n)]
            self.protos.append('(' + ''.join(args) + ')' + self.types[ret])
        self.fields = []
        for k in range(n_field):
            c, t, name = struct.unpack_from('<HHI', b, o_field + 8 * k)
            self.fields.append((self.types[c], self.strings[name], self.types[t]))
        self.methods = []
        for k in range(n_meth):
            c, p, name = struct.unpack_from('<HHI', b, o_meth + 8 * k)
            self.methods.append((self.types[c], self.strings[name], self.protos[p]))
        self.classes = {}  # descriptor -> (super, [interfaces], {member keys})
        for k in range(n_cls):
            cls, _, sup, ifaces, _, _, data, _ = struct.unpack_from('<8I', b, o_cls + 32 * k)
            iface_list = []
            if ifaces:
                n = u(ifaces)
                iface_list = [self.types[struct.unpack_from('<H', b, ifaces + 4 + 2 * j)[0]] for j in range(n)]
            members = set()
            if data:
                i = data
                sf, i = uleb(b, i)
                inf, i = uleb(b, i)
                dm, i = uleb(b, i)
                vm, i = uleb(b, i)
                for count, table in ((sf, 'f'), (inf, 'f'), (dm, 'm'), (vm, 'm')):
                    idx = 0  # each list's first index diff is absolute
                    for _ in range(count):
                        d, i = uleb(b, i)
                        idx += d
                        _, i = uleb(b, i)  # access flags
                        if table == 'm':
                            _, i = uleb(b, i)  # code offset
                            _, name, proto = self.methods[idx]
                            members.add(('m', name, proto))
                        else:
                            _, name, typ = self.fields[idx]
                            members.add(('f', name, typ))
            self.classes[self.types[cls]] = (self.types[sup] if sup != 0xFFFFFFFF else None, iface_list, members)


def dexes(path):
    with zipfile.ZipFile(path) as z:
        for name in sorted(z.namelist()):
            if name.startswith('classes') and name.endswith('.dex'):
                yield Dex(z.read(name))


def merge(paths):
    classes = {}
    for p in paths:
        for d in dexes(p):
            classes.update(d.classes)
    return classes


def is_platform(desc):
    return desc.startswith(('Landroid/', 'Ldalvik/', 'Lcom/android/internal/'))


def main():
    args = [a for a in sys.argv[1:] if a != '-v']
    verbose = len(args) != len(sys.argv) - 1
    apk = args[0]
    rt = args[1] if len(args) > 1 else os.path.expanduser(
        '~/Library/Application Support/Denizen/art/lib/java/dex/art')
    platform = merge(os.path.join(rt, j) for j in sorted(os.listdir(rt)) if j.endswith('.jar'))
    app_dexes = list(dexes(apk))
    app = {}
    for d in app_dexes:
        app.update(d.classes)

    def lookup(cls, key, seen=None):
        """Finds `key` on cls or its supertypes (app classes, then platform)."""
        seen = seen or set()
        while cls and cls not in seen:
            seen.add(cls)
            info = app.get(cls) or platform.get(cls)
            if info is None:
                return None  # an unknown class: reported as a missing class
            sup, ifaces, members = info
            if key in members:
                return True
            if key[0] == 'm':
                for itf in ifaces:
                    if lookup(itf, key, seen):
                        return True
            else:
                for itf in ifaces:  # interface constants
                    if lookup(itf, key, seen):
                        return True
            cls = sup
        return False

    def platform_root(cls):
        """The first platform class in cls's superclass chain (cls itself if platform)."""
        while cls and not is_platform(cls):
            info = app.get(cls)
            if not info:
                return None
            cls = info[0]
        return cls

    missing_classes = set()
    missing = collections.defaultdict(set)  # class -> members
    used = collections.defaultdict(set)  # missing class -> the members the app uses
    for d in app_dexes:
        for t in d.types:
            base = t.lstrip('[')
            if is_platform(base) and base not in platform and base not in app:
                missing_classes.add(base)
        for kind, refs in (('m', d.methods), ('f', d.fields)):
            for cls, name, sig in refs:
                if cls.startswith('['):
                    continue
                root = cls if is_platform(cls) else platform_root(cls)
                if not root or not is_platform(root):
                    continue  # app or library code all the way up
                if root not in platform:
                    missing_classes.add(root)
                    used[root].add(f'{name}{sig}' if kind == 'm' else f'{name}:{sig}')
                    continue
                if lookup(cls, (kind, name, sig)) is False:
                    owner = cls if is_platform(cls) else root
                    missing[owner].add(f'{name}{sig}' if kind == 'm' else f'{name}:{sig}')

    def pretty(desc):
        return desc[1:-1].replace('/', '.')

    print(f'{len(missing_classes)} missing classes, '
          f'{sum(len(v) for v in missing.values())} missing members in {len(missing)} existing classes\n')
    by_pkg = collections.Counter(pretty(c).rsplit('.', 1)[0] for c in missing_classes)
    print('missing classes by package: ' + ', '.join(f'{p} {n}' for p, n in by_pkg.most_common()))
    print()
    for c in sorted(missing_classes):
        print(f'  class  {pretty(c)}')
        if verbose:
            for m in sorted(used[c]):
                print(f'      {m}')
    print()
    for c, ms in sorted(missing.items(), key=lambda kv: -len(kv[1])):
        print(f'  {pretty(c)} ({len(ms)})')
        for m in sorted(ms):
            print(f'      {m}')


if __name__ == '__main__':
    main()
