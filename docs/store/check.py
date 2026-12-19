#!/usr/bin/env python3
"""Checks the texts and pictures of the Google Play listing against Play's limits."""
import pathlib
import re
import struct
import sys

HERE = pathlib.Path(__file__).parent
TEXT_LIMITS = {"title": 30, "short description": 80, "full description": 4000}


def size(path):
    return struct.unpack(">II", path.read_bytes()[16:24])


errors = []
listing = (HERE / "listing.md").read_text(encoding="utf-8").split("\n# Play Console answers")[0]
for locale, kind, text in re.findall(r"^## (\S+) (.+?)\n\n(.*?)(?=\n## |\Z)", listing, re.M | re.S):
    length = len(text.strip())
    print(f"{locale} {kind}: {length}/{TEXT_LIMITS[kind]}")
    if length > TEXT_LIMITS[kind]:
        errors.append(f"{locale} {kind} is too long")
for name, expected in {"icon.png": (512, 512), "feature.png": (1024, 500)}.items():
    if size(HERE / name) != expected:
        errors.append(f"{name} must be {expected}")
for locale in ("en-US", "it-IT"):
    shots = sorted((HERE / locale).glob("*.png"))
    print(f"{locale}: {len(shots)} screenshots")
    if not 2 <= len(shots) <= 8:
        errors.append(f"{locale} needs 2 to 8 screenshots")
    for shot in shots:
        low, high = sorted(size(shot))
        if low < 320 or high > 3840 or high > 2 * low:
            errors.append(f"{shot.name} has a size that Play refuses")
sys.exit("\n".join(errors) or None)
