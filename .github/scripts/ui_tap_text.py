#!/usr/bin/env python3
"""Print the center (x y) of the first uiautomator node whose text/description contains the query."""
import re
import sys

if len(sys.argv) < 3:
    raise SystemExit("usage: ui_tap_text.py <ui-dump.xml> <text>")

xml = open(sys.argv[1], encoding="utf-8", errors="ignore").read()
query = sys.argv[2]
for node in re.finditer(r"<node\b[^>]*>", xml):
    raw = node.group(0)
    text = re.search(r'\btext="([^"]*)"', raw)
    desc = re.search(r'content-desc="([^"]*)"', raw)
    haystack = (text.group(1) if text else "") + " " + (desc.group(1) if desc else "")
    if query not in haystack:
        continue
    bounds = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', raw)
    if not bounds:
        continue
    x1, y1, x2, y2 = map(int, bounds.groups())
    if x2 <= x1 or y2 <= y1:
        continue
    print((x1 + x2) // 2, (y1 + y2) // 2)
    raise SystemExit(0)

raise SystemExit(f"unable to find node containing {query!r}")
