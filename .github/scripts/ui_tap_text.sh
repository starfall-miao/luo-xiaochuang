#!/usr/bin/env bash
# Tap the center of the first uiautomator node whose text/description contains the query.
# Used by the UI Smoke workflow; the emulator runner executes each YAML script line separately,
# so this lives in a script file instead of an inline shell function.
set -euo pipefail

query="${1:?usage: ui_tap_text.sh <text>}"
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
adb shell cat /sdcard/ui.xml > /tmp/ui.xml
coords=$(python3 "$(dirname "$0")/ui_tap_text.py" /tmp/ui.xml "$query")
set -- $coords
adb shell input tap "$1" "$2"
