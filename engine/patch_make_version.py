"""Denizen patch 2: hash dart.cc as if unpatched.

dart.cc is one of the files hashed into the Dart snapshot version. Our
patch 1 edits it, which would make the VM reject every stock snapshot with
"Wrong full snapshot version". This makes make_version.py undo patch 1's
line before hashing, so the hash matches the stock engine.
"""
import sys

PATCHED = '    buffer.AddString(" android");  // denizen: accept android snapshots'
ORIGINAL = '    buffer.AddString(" macos");'
MARK = '# denizen: hash dart.cc unpatched'

path = sys.argv[1]
src = open(path, encoding='utf-8').read()
if MARK in src:
    sys.exit(0)
old = 'vmhash.update(vmfile.read())'
if old not in src:
    sys.exit('patch 2: anchor not found in ' + path)
new = 'vmhash.update(vmfile.read().replace(%r, %r))  %s' % (PATCHED.encode(), ORIGINAL.encode(), MARK)
open(path, 'w', encoding='utf-8').write(src.replace(old, new))
