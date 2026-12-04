#!/bin/bash
# The emulator tests (README, "Emulator tests"): installs the debug APK on a running
# emulator and walks through the app the way a person does, keeping a screenshot of every step and
# a video. Run from the repository root with one emulator attached:
#
#   bash scripts/emulator-flows.sh [path/to/app-debug.apk] [out-dir]
#
# Results land in out-dir (default emulator-out): results.tsv, README.md, shots/*.png and *.xml
# (the screen as uiautomator sees it), video/*.mp4 and logcat.txt. Exits 1 when a check failed or
# the app crashed.
#
# The helpers at the top work for every app. The part under "App flows" is this app's own: replace
# it with this app's screens, and add a flow for every fix a person can see.

set -u
APK=${1:-$(ls app/build/outputs/apk/debug/*.apk | head -1)}
OUT=${2:-emulator-out}
# The debug build's package: appId in app/build.gradle.kts plus ".debug".
PKG="$(sed -n 's/^val appId = "\(.*\)"$/\1/p' app/build.gradle.kts).debug"
UI="python3 scripts/emulator_ui.py"

mkdir -p "$OUT/shots" "$OUT/video"
: > "$OUT/results.tsv"
FLOW=start

log() { echo "[$(date +%H:%M:%S)] $*"; }

# result STATUS STEP DETAIL [SCREENSHOT]
result() {
  printf '%s\t%s\t%s\t%s\t%s\n' "$1" "$FLOW" "$2" "$3" "${4:-}" >> "$OUT/results.tsv"
  log "$1 [$FLOW] $2: $3"
}

dump() {
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb pull /sdcard/ui.xml "$OUT/ui.xml" > /dev/null 2>&1
}

# shot NAME: the screen and what uiautomator sees, as shots/NAME.png and shots/NAME.xml.
shot() {
  adb exec-out screencap -p > "$OUT/shots/$1.png"
  dump
  cp "$OUT/ui.xml" "$OUT/shots/$1.xml"
}

# tap LABEL [--contains]: taps the item with this text or description; false when it isn't there.
tap() {
  dump
  local at
  at=$($UI find "$OUT/ui.xml" "$@") || return 1
  adb shell input tap $at
  sleep 1.5
}

# check_tap STEP LABEL [--contains]
check_tap() {
  local step=$1; shift
  if tap "$@"; then
    shot "$FLOW-$step"
    result OK "$step" "tapped $1" "$FLOW-$step.png"
  else
    shot "$FLOW-$step-missing"
    result FAIL "$step" "not on screen: $1" "$FLOW-$step-missing.png"
  fi
}

# check_text STEP TEXT [SECONDS]: the text is on screen, within SECONDS (default 5); says how long it took.
check_text() {
  local start=$SECONDS limit=${3:-5}
  while :; do
    dump
    if $UI find "$OUT/ui.xml" "$2" --contains > /dev/null; then
      shot "$FLOW-$1"
      result OK "$1" "shows $2 after $((SECONDS - start)) s" "$FLOW-$1.png"
      return
    fi
    [ $((SECONDS - start)) -ge "$limit" ] && break
    sleep 0.5
  done
  shot "$FLOW-$1"
  result FAIL "$1" "doesn't show $2 within $limit s" "$FLOW-$1.png"
}

# pref FILE KEY: a string the app keeps in files/datastore/FILE (a Preferences DataStore).
pref() {
  adb exec-out run-as "$PKG" cat "files/datastore/$1" > "$OUT/prefs.pb" 2> /dev/null
  $UI pref "$OUT/prefs.pb" "$2"
}

back() { adb shell input keyevent KEYCODE_BACK; sleep 1.2; }

# start_app: (re)starts the app from scratch, as tapping its icon after it was closed.
start_app() {
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$ACT" > /dev/null
  sleep 3
}

# The app's icon opens the picker; the settings are a screen of their own (the picker's gear,
# the widget's Settings and Android's "app settings" all open it).
open_settings() {
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$PKG/com.wstxda.switchai.activity.MainActivity" > /dev/null
  sleep 3
}

# rotate 0|1: portrait (0) or landscape (1).
rotate() {
  adb shell settings put system accelerometer_rotation 0
  adb shell settings put system user_rotation "$1"
  sleep 3
}

rec_start() {
  adb shell screenrecord --bit-rate 6000000 --time-limit 170 "/sdcard/$1.mp4" &
  REC_PID=$!
  sleep 1
}

rec_stop() {
  adb shell pkill -INT screenrecord
  wait "$REC_PID" 2> /dev/null
  sleep 2
  adb pull "/sdcard/$1.mp4" "$OUT/video/" > /dev/null 2>&1
}

log "Installing $APK ($PKG)"
adb shell settings put global hide_error_dialogs 1
adb shell settings put global anr_show_background 0
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
# A fixed clock in the status bar, so screenshots only differ where the app does.
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter > /dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0930 > /dev/null
adb install -r -g "$APK" || { result FAIL install "adb install failed"; exit 1; }
ACT=$(adb shell cmd package resolve-activity --brief "$PKG" | tail -1 | tr -d '\r')
adb logcat -c

# ================================================================== App flows
# Assistant's own checks. Add a flow for every fix that only showed up on a phone.

# ------------------------------------------------------------------ start
# The app's icon opens the picker.
FLOW=start
start_app
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null
check_text opens "Select assistant" 30
adb shell input keyevent KEYCODE_BACK
sleep 1

# ------------------------------------------------------------------ settings
# The settings open, and so does the list of assistants behind "Default assistant".
FLOW=settings
open_settings
check_text opens "Assistant settings" 30
tap "Assistants"
check_tap open-list "Default assistant"
check_text list-shows "Select assistant" 10
adb shell input keyevent KEYCODE_BACK
sleep 1
adb shell input keyevent KEYCODE_BACK
sleep 1

# ------------------------------------------------------------------ rotation
FLOW=rotation
rotate 1
check_text landscape "Assistant settings" 10
rotate 0
check_text portrait "Assistant settings" 10

# ------------------------------------------------------------------ dark theme
FLOW=dark
adb shell cmd uimode night yes
sleep 3
check_text opens "Assistant settings" 10
adb shell cmd uimode night no
sleep 2

# ------------------------------------------------------------------ largest text
FLOW=large-text
adb shell settings put system font_scale 2.0
open_settings
check_text opens "Assistant settings" 20
adb shell settings put system font_scale 1.0

# ------------------------------------------------------------------ tour
# A screenshot of every screen, light and dark, for a visual review.
FLOW=tour
adb root > /dev/null 2>&1; sleep 3
tour_screens() {
  local mode=$1
  open_settings
  shot "tour-$mode-main"
  adb shell input swipe 540 1800 540 600 300; sleep 1
  shot "tour-$mode-main-scrolled"
  open_settings
  tap "Shortcuts" && shot "tour-$mode-shortcuts" && back
  tap "Appearance" && shot "tour-$mode-appearance" && back
  tap "Assistants" && shot "tour-$mode-assistants-tapped" && back
  # The widget's Settings opens the app on the same screen.
  adb shell am start -W -n "$PKG/com.wstxda.switchai.activity.MainActivity" --ez open_assistants true > /dev/null; sleep 3
  shot "tour-$mode-assistants"
  tap "Default assistant" && shot "tour-$mode-default-dialog" && back
  adb shell input swipe 540 1800 540 600 300; sleep 1
  shot "tour-$mode-assistants-scrolled"
  back
  adb shell am start -W -n "$PKG/com.wstxda.switchai.debug.WidgetPreviewActivity" > /dev/null; sleep 3
  shot "tour-$mode-widget-row"
  adb shell am start -W -n "$PKG/com.wstxda.switchai.debug.RowPreviewActivity" > /dev/null; sleep 3
  shot "tour-$mode-rows"
  back
  adb shell am start -W -n "$PKG/com.wstxda.switchai.activity.AssistantSelectorActivity" > /dev/null; sleep 3
  shot "tour-$mode-picker"
  back
  result OK "$mode" "screenshots taken" "tour-$mode-main.png"
}
tour_screens light
adb shell cmd uimode night yes; sleep 3
tour_screens dark
adb shell cmd uimode night no; sleep 2

# ================================================================== End of the app flows

# ------------------------------------------------------------------ crashes
FLOW=health
adb logcat -d > "$OUT/logcat.txt"
if grep -E "FATAL EXCEPTION|ANR in $PKG" "$OUT/logcat.txt" > "$OUT/crashes.txt"; then
  result FAIL crashes "the app crashed or froze: see crashes.txt"
else
  result OK crashes "no crash or freeze in logcat"
fi
if adb shell pidof "$PKG" > /dev/null; then
  result OK running "the app still runs"
else
  result FAIL running "the app is gone"
fi

$UI report "$OUT/results.tsv" > "$OUT/README.md"
rm -f "$OUT/ui.xml" "$OUT/prefs.pb"
if grep -q "^FAIL" "$OUT/results.tsv"; then
  log "Some checks failed"
  exit 1
fi
log "All checks passed"
