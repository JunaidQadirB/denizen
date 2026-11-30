#!/usr/bin/env python3
"""Round 1 (flat) Denizen marks under BRIEF.md: round1.py <out dir>.
Full-bleed 1024 square tiles like Note A Spend's Play icon; ink, paper, one green accent."""
import os
import sys

INK, PAPER, ACCENT = "#0F172A", "#F5F6F7", "#0E9F6E"


def svg(body, ground=INK):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024" width="1024" height="1024">'
            f'<rect width="1024" height="1024" fill="{ground}"/>{body}</svg>')


MARKS = {
    # A lowercase d whose stem is a phone (with its notch in green): the phone becomes the letter.
    "1-d-phone": svg(f"""
      <circle cx="430" cy="610" r="190" fill="none" stroke="{PAPER}" stroke-width="96"/>
      <rect x="572" y="230" width="176" height="590" rx="58" fill="{PAPER}"/>
      <rect x="626" y="262" width="68" height="22" rx="11" fill="{ACCENT}"/>"""),

    # A round app settled exactly into the corner of a Mac-shaped square: at home.
    "2-settled": svg(f"""
      <rect x="232" y="232" width="560" height="560" rx="132" fill="{PAPER}"/>
      <circle cx="680" cy="344" r="112" fill="{ACCENT}"/>"""),

    # A lowercase d whose counter is an arched doorway: the letter is the door you walk through.
    "3-d-door": svg(f"""
      <path d="M 640 210 H 760 V 820 H 640 V 790 C 610 812 560 826 500 826 C 360 826 262 724 262 590
               C 262 456 360 354 500 354 C 560 354 610 368 640 390 Z" fill="{PAPER}"/>
      <path d="M 420 760 V 560 a 80 80 0 0 1 160 0 V 760 Z" fill="{ACCENT}"/>"""),

    # A small tile nested in the corner of a big one, sharing its curve: a phone app at home in a Mac.
    "4-nested": svg(f"""
      <rect x="212" y="212" width="600" height="600" rx="140" fill="none" stroke="{PAPER}" stroke-width="64"/>
      <rect x="452" y="452" width="296" height="296" rx="76" fill="{ACCENT}"/>"""),

    # A capital D made of two pieces that fit: a phone-shaped stem and a bowl. Two worlds, one letter.
    "5-d-fit": svg(f"""
      <rect x="256" y="232" width="176" height="560" rx="52" fill="{ACCENT}"/>
      <path d="M 468 232 H 520 C 690 232 792 352 792 512 C 792 672 690 792 520 792 H 468 Z" fill="{PAPER}"/>"""),

    # A resident's pin: a map-pin-shaped app tile standing on a baseline. Lives here.
    "6-pin": svg(f"""
      <path d="M 512 820 C 512 820 300 620 300 450 C 300 330 395 236 512 236 C 629 236 724 330 724 450
               C 724 620 512 820 512 820 Z" fill="{PAPER}"/>
      <rect x="432" y="370" width="160" height="160" rx="44" fill="{ACCENT}"/>"""),
}

out = sys.argv[1]
os.makedirs(out, exist_ok=True)
for name, s in MARKS.items():
    with open(os.path.join(out, name + ".svg"), "w") as f:
        f.write(s)
