"""Generates a constants-only copy of an AOSP contract class (ContactsContract, Telephony).

    gen_contract.py <aosp source.java> <out.java> <header note> [--drop Name.Member ...]

Keeps the nesting of classes and interfaces (all but private ones, since the public classes
inherit columns from package-private interfaces), their extends/implements, and every static
final field (every field, in interfaces) with its initializer; private fields only when they are
plain constants. Methods, constructors, annotations and comments are dropped; the methods in
contract_methods.py are added to their classes. Members named with --drop (dotted from the outer
class) are left out. gen_contracts.sh runs it for each contract.
"""
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from contract_methods import METHODS  # noqa: E402


def _reindent(block):
    """The block's lines with relative indentation kept as leading markers for the caller."""
    raw = block.strip("\n").split("\n")
    base = min((len(l) - len(l.lstrip()) for l in raw if l.strip()), default=0)
    return [(" " * (len(l) - len(l.lstrip()) - base)) + l.strip() if l.strip() else "" for l in raw]

src_path, out_path, note = sys.argv[1], sys.argv[2], sys.argv[3]
drops = set(sys.argv[sys.argv.index("--drop") + 1:]) if "--drop" in sys.argv else set()
src = open(src_path).read()

license_end = src.index("*/") + 2
license = src[:license_end]
license = license.replace("The Android Open Source Project\n",
                          "The Android Open Source Project\n * Modified for Denizen: " + note + "\n", 1)


def strip_comments(s):
    out, i, n = [], 0, len(s)
    while i < n:
        if s.startswith("/*", i):
            j = s.index("*/", i + 2)
            i = j + 2
        elif s.startswith("//", i):
            j = s.find("\n", i)
            i = n if j < 0 else j
        elif s[i] == '"':
            j = i + 1
            while s[j] != '"':
                j += 2 if s[j] == "\\" else 1
            out.append(s[i:j + 1])
            i = j + 1
        elif s[i] == "'":
            j = i + 1
            while s[j] != "'":
                j += 2 if s[j] == "\\" else 1
            out.append(s[i:j + 1])
            i = j + 1
        else:
            out.append(s[i])
            i += 1
    return "".join(out)


def strip_annotations(s):
    out, i, n = [], 0, len(s)
    while i < n:
        m = re.compile(r"@(?!interface)[A-Za-z_][\w.]*").match(s, i) if s[i] == "@" else None
        if m:
            j = m.end()
            k = j
            while k < n and s[k] in " \t\n":
                k += 1
            if k < n and s[k] == "(":
                depth = 0
                while k < n:
                    if s[k] == "(":
                        depth += 1
                    elif s[k] == ")":
                        depth -= 1
                        if depth == 0:
                            k += 1
                            break
                    elif s[k] == '"':
                        k += 1
                        while s[k] != '"':
                            k += 2 if s[k] == "\\" else 1
                    k += 1
                j = k
            i = j
        else:
            out.append(s[i])
            i += 1
    return "".join(out)


body = strip_annotations(strip_comments(src[license_end:]))
pkg = re.search(r"package\s+([\w.]+);", body).group(1)


def skip_balanced(s, i, open_ch, close_ch):
    depth = 0
    while i < len(s):
        c = s[i]
        if c == '"':
            i += 1
            while s[i] != '"':
                i += 2 if s[i] == "\\" else 1
        elif c == "'":
            i += 1
            while s[i] != "'":
                i += 2 if s[i] == "\\" else 1
        elif c == open_ch:
            depth += 1
        elif c == close_ch:
            depth -= 1
            if depth == 0:
                return i + 1
        i += 1
    raise SystemExit("unbalanced")


DECL = re.compile(r"((?:public|protected|private|static|final|abstract|sealed|non-sealed|\s)*)"
                  r"\b(class|interface|enum|@interface)\s+(\w+)([^{]*)\{")


def parse_body(s, i, end, is_interface, path, depth):
    """Members of a class body from s[i:end]; returns the emitted lines."""
    lines = []
    ind = "    " * depth
    while i < end:
        while i < end and s[i] in " \t\n;":
            i += 1
        if i >= end:
            break
        # Statement up to the first ';' or '{' at paren depth 0.
        j, paren = i, 0
        while j < end:
            c = s[j]
            if c == '"':
                j += 1
                while s[j] != '"':
                    j += 2 if s[j] == "\\" else 1
            elif c == "'":
                j += 1
                while s[j] != "'":
                    j += 2 if s[j] == "\\" else 1
            elif c == "(":
                paren += 1
            elif c == ")":
                paren -= 1
            elif paren == 0 and c in ";{":
                break
            j += 1
        head = s[i:j]
        if j < end and s[j] == "{":
            m = DECL.match(s, i)
            if m and m.end() - 1 == j:
                mods, kind, name, rest = m.group(1), m.group(2), m.group(3), m.group(4)
                close = skip_balanced(s, j, "{", "}")
                public = "private" not in mods  # package-private column interfaces are inherited too
                if public and kind in ("class", "interface") and ".".join(path[1:] + [name]) not in drops:
                    inner_iface = kind == "interface"
                    mods_clean = " ".join(w for w in mods.split() if w in ("public", "protected", "static", "final", "abstract"))
                    if is_interface:
                        mods_clean = " ".join(w for w in mods_clean.split() if w != "public" and w != "static")
                        mods_clean = ("public static " + mods_clean).strip() if not inner_iface else "public " + mods_clean
                    rest = re.sub(r"\s+", " ", rest).strip()
                    rest = re.sub(r"<[^>]*>", "", rest)
                    lines.append("")
                    decl = re.sub(r"\s+", " ", f"{mods_clean} {kind} {name} {rest} {{").strip()
                    lines.append(ind + decl)
                    lines.extend(parse_body(s, j + 1, close - 1, inner_iface, path + [name], depth + 1))
                    added = METHODS.get(".".join(path + [name]))
                    if added:
                        # Re-indent the added methods to this class's depth.
                        lines.extend(("    " * (depth + 1)) + l if l else "" for l in _reindent(added))
                    if kind == "class":
                        lines.append(f"{ind}    private {name}() {{}}")
                    lines.append(f"{ind}}}")
                i = close
                continue
            # A method, constructor or initializer block: skip it.
            i = skip_balanced(s, j, "{", "}")
            continue
        stmt = re.sub(r"\s+", " ", head).strip()
        i = j + 1
        if "(" in stmt.split("=")[0]:
            continue  # an abstract or interface method
        # Every constant, whatever its visibility: public ones are built from private ones.
        is_field = is_interface or (re.search(r"\bstatic\b", stmt) and re.search(r"\bfinal\b", stmt))
        if not is_field or "=" not in stmt:
            continue
        lhs = stmt.split("=")[0].split()
        name = lhs[-1]
        if "private" in lhs and lhs[-2] not in ("String", "int", "long", "Uri", "boolean"):
            continue  # private helpers (column lists, patterns): only plain constants feed public ones
        if ".".join(path[1:] + [name]) in drops:
            continue
        if is_interface:
            stmt = re.sub(r"^(public\s+|static\s+|final\s+)*", "", stmt)
            lines.append(f"{ind}{stmt};")
        else:
            lines.append(f"{ind}{stmt};")
    return lines


m = DECL.search(body)
close = skip_balanced(body, m.end() - 1, "{", "}")
outer_name = m.group(3)
rest = re.sub(r"\s+", " ", m.group(4)).strip()
lines = [f"public final class {outer_name} {rest} {{"]
lines.extend(parse_body(body, m.end(), close - 1, False, [outer_name], 1))
lines.append(f"    private {outer_name}() {{}}")
lines.append("}")

out = license + "\n\npackage " + pkg + ";\n\n"
out += "import android.content.Intent;\nimport android.net.Uri;\nimport java.util.regex.Pattern;\n\n"
out += "/** Constants of Android's " + outer_name + " (generated from the AOSP source; see the header). */\n"
out += "\n".join(lines).replace(" {\n\n", " {\n") + "\n"
open(out_path, "w").write(out)
