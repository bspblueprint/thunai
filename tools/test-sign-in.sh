#!/usr/bin/env bash
# On a test phone with the debug app: the sign-in at Tickertape with the phone's real browser and a stand-in for Tickertape's server. The browser stays in front the whole time,
# as on a real phone, and is there longer than Android lets an app behind it stay online without a notification.
# Run from outside the app, because Android treats an app under test as one that is in use.
# test-sign-in.sh [plain|unheld|ended|closed|offline|cancel ...]
set -euo pipefail
p=com.bspblueprint.aihelper; port=8765; wait=${SIGN_IN_WAIT:-25}
here=$(cd "$(dirname "$0")" && pwd); ui=$(mktemp); log=$(mktemp); secrets=$(mktemp)
SECRETS=$secrets python3 "$here/stand-in-tickertape.py" $port "$wait" >> "$log" 2>&1 & server=$!
trap 'kill $server 2>/dev/null || true' EXIT

dump() { adb shell uiautomator dump /data/local/tmp/ui.xml > /dev/null 2>&1 || true; adb exec-out cat /data/local/tmp/ui.xml > "$ui" 2>/dev/null || true; }
texts() { grep -oE '(text|content-desc)="[^"]+"' "$ui" | sed -E 's/^[a-z-]+=//' | sed -E 's/(code|state)=[^" &]*/\1=.../g' | tr '\n' ' ' | cut -c1-900 || true; }
shows() { dump; grep -F "$1" "$ui" > /dev/null; }
fail() { echo "::error::$1"; dump; echo "on the screen: $(texts)"; echo "the stand-in:"; cat "$log"; adb logcat -d -s AiHelper AndroidRuntime ActivityManager | grep -v chrome | tail -30 | cut -c1-300; [ -z "${PICTURE:-}" ] || $PICTURE fail; exit 1; }
wait_for() { local what=$1 s=$2 began=$SECONDS; shift 2; until "$@"; do [ $((SECONDS - began)) -lt "$s" ] || fail "$what took too long"; sleep 1; done; }
tap() { # by its text
  wait_for "\"$1\"" 40 shows "$1"
  read -r x y <<< "$(python3 - "$ui" "$1" <<'P'
import re, sys
for n in re.findall(r"<node [^>]*>", open(sys.argv[1], encoding="utf-8", errors="ignore").read()):
    if re.search(r'(text|content-desc)="[^"]*' + re.escape(sys.argv[2]), n):
        a = [int(v) for v in re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n).groups()]; print((a[0] + a[2]) // 2, (a[1] + a[3]) // 2); break
P
)"; adb shell input tap "$x" "$y"; }
picture() { [ -z "${PICTURE:-}" ] || $PICTURE "$1"; }
in_front() { adb shell dumpsys activity activities 2>/dev/null | grep -m1 -E "ResumedActivity" | grep -F "$1" > /dev/null; }
has() { [ -n "$(adb shell run-as $p ls no_backup/"$1" 2>/dev/null | tr -d '\r')" ]; }
hasnt() { ! has "$1"; }
said() { grep -F "$1" "$log" > /dev/null; }
pid() { adb shell pidof $p | tr -d '\r' || true; }
state() { local i; i=$(pid); echo "Thunai is ${i:-gone}${i:+, importance $(adb shell cat /proc/"$i"/oom_score_adj | tr -d '\r')}"; }

begin() {
  echo; echo "== $1 =="; echo > "$log"
  adb shell am force-stop $p; adb shell am force-stop com.android.chrome
  adb shell run-as $p rm -f no_backup/tickertape no_backup/tickertape-sign-in
  adb shell am start -W -n $p/.MainActivity > /dev/null
  tap Menu; tap Settings; tap Shares; tap "Connect, with my stocks"
  wait_for "the sign-in page" 60 said "authorize: page shown"
  wait_for "the browser in front" 20 in_front com.android.chrome
}
connected() { # after the browser came back
  wait_for "the key" "${1:-60}" has tickertape
  wait_for "the end of the sign-in" 10 hasnt tickertape-sign-in
  echo "connected; the stand-in says: $(tail -1 "$log")"
}
opens_again() { # from the browser's page
  in_front com.android.chrome || fail "the browser isn't in front any more"
  wait_for "the browser's last page" 20 shows "Tickertape is connected"; picture "$1-browser"
  if grep -F "code=" "$ui" > /dev/null; then fail "the code is still shown"; fi
  tap "Open Thunai"; wait_for "Thunai in front" 20 in_front $p/.MainActivity
  wait_for "the Shares page" 20 shows "Connected, with your stocks"; picture "$1-thunai"
  adb shell dumpsys activity services $p | grep -F TapeService > /dev/null && fail "the notification is still there"
  echo "back in Thunai: connected, with the stocks"
}
held() { adb shell dumpsys activity services $p | grep -F "isForeground=true" > /dev/null; }
recovers() { # the browser found nobody. Thunai, opened by its owner, says how to go on
  has tickertape && fail "connected without the app?"
  picture "$1-browser"
  adb shell am start -W -n $p/.MainActivity > /dev/null; wait_for "what to do now" 30 shows "Not connected yet"; picture "$1-thunai"
  adb shell am start -W -n com.android.chrome/com.google.android.apps.chrome.Main > /dev/null; sleep 2
  # the browser may have loaded it again by itself
  if ! has tickertape; then tap Reload; fi
  connected; opens_again "$1"
}

adb wait-for-device; adb root > /dev/null 2>&1 || true; sleep 2; adb wait-for-device
adb shell pm grant $p android.permission.POST_NOTIFICATIONS 2>/dev/null || true
adb shell run-as $p mkdir -p files no_backup
echo "http://10.0.2.2:$port" | adb shell "run-as $p sh -c 'cat > files/tape-server'"
# the browser's own welcome, and its question about notifications
adb shell pm grant com.android.chrome android.permission.POST_NOTIFICATIONS 2>/dev/null || true
adb shell am set-debug-app --persistent com.android.chrome
adb shell "echo 'chrome --disable-fre --no-first-run --no-default-browser-check' > /data/local/tmp/chrome-command-line"
adb logcat -G 16M; adb logcat -c
echo "Android $(adb shell getprop ro.build.version.release | tr -d '\r'), $(adb shell dumpsys package com.android.chrome | grep -m1 versionName | tr -d ' \r')"

for t in "${@:-plain}"; do
  begin "$t"
  case $t in
    plain) sleep $((wait - 8)); echo "just before the browser comes back: $(state)"; connected; opens_again plain;;
    unheld) # without the notification, Android 15 and later cut the app off from the internet. Then the browser's page sends its reader back, and it finishes there
      sleep 3; adb shell am stopservice -n $p/.TapeService > /dev/null 2>&1 || true; adb shell dumpsys activity services $p | grep -F TapeService > /dev/null && fail "the notification is still there"
      sleep $((wait - 10)); echo "just before the browser comes back: $(state)"
      if [ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -ge 35 ]; then
        wait_for "the page of an app without internet" 60 shows "Go back to Thunai now"; has tickertape && fail "Android didn't cut it off, so this shows nothing"; tap "Open Thunai"; connected; wait_for "the Shares page" 20 shows "Connected, with your stocks"; echo "finished in Thunai"
      else connected; opens_again unheld; fi;;
    ended) # as Android does when memory runs out. Mostly it starts the service again, and the browser finds Thunai waiting
      sleep 3; old=$(pid); adb shell kill -9 "$old"; echo "ended $old"; sleep 8; echo "8 seconds later: $(state)"
      if held; then connected; opens_again ended; else echo "Android didn't start it again"; sleep "$wait"; recovers ended; fi;;
    closed) # and when nothing starts it again
      sleep 3; adb shell am force-stop $p; sleep $((wait + 3)); echo "closed: $(state)"; recovers closed;;
    offline) # no internet at the moment the browser comes back: the key is fetched when it is there again
      sleep $((wait - 8)); adb shell svc wifi disable; adb shell svc data disable
      wait_for "the page without internet" 60 shows "Go back to Thunai now"; picture offline-browser; has tickertape && fail "connected without internet?"
      adb shell svc wifi enable; adb shell svc data enable; connected 90;;
    cancel) adb shell am start -W -n $p/.MainActivity > /dev/null; tap Cancel; wait_for "the first state" 20 shows "Connect, with my stocks"; hasnt tickertape-sign-in || fail "the sign-in is still kept"; echo "cancelled";;
  esac
done
adb shell am force-stop $p; adb shell run-as $p rm -f files/tape-server no_backup/tickertape; adb shell am clear-debug-app
# the logs of all of it, looked through for the very codes and keys. `state` isn't one: it is in the address that the browser is given, which Android itself logs on test phones
[ -s "$secrets" ] || fail "the stand-in kept no list of its codes"
found=$(adb logcat -d | grep -F -f "$secrets" | sed -E 's/^(\S+ +\S+ +\S+ +\S+ +\S+ [^:]+):.*/\1/' | sort | uniq -c || true)
[ -z "$found" ] || { echo "::error::a code or a key is in the phone's log: $found"; exit 1; }
echo; echo "The sign-in at Tickertape works with the browser in front."
