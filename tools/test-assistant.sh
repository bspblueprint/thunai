#!/usr/bin/env bash
# On a test phone with the app and its models in place: Thunai as the phone's assistant, called with the real power button, unlocked and locked.
# Run from outside the app, because Android counts an app under test as one that is on the screen and running.
set -euo pipefail
p=com.bspblueprint.aihelper
seen=$(mktemp)
look() { adb shell dumpsys "$@" 2>/dev/null | tr -d '\r' > "$seen" || true; }
front() { look activity activities; grep -m1 ResumedActivity "$seen" || true; }
in_front() { front | grep -F "$1" > /dev/null; }
hears() { look audio; grep -F "pack:$p" "$seen" | grep -F "silenced:false" > /dev/null; }
# of what records now, not of what the phone remembers
quiet() { look audio; ! grep -F "pack:$p" "$seen" | grep -F "silenced:" > /dev/null; }
locked() { look window; look trust; grep -E "deviceLocked=1" "$seen" > /dev/null; }
running() { [ -n "$(adb shell pidof $p | tr -d '\r')" ]; }
gone() { ! running; }
wait_for() {
  local what=$1 s=$2; shift 2
  for _ in $(seq $((s * 2))); do if "$@"; then return 0; fi; sleep 0.5; done
  echo "::error::$what took too long. In front: $(front)"; look audio; grep -F "pack:" "$seen" | tail -5 || true
  adb logcat -d -s AiHelper AndroidRuntime ActivityTaskManager | tail -40 | cut -c1-300
  exit 1
}
# the button itself, pressed on the test phone's keyboard device
adb root > /dev/null; adb wait-for-device; sleep 2
adb shell getevent -lp 2>/dev/null | tr -d '\r' > "$seen" || true
key=$(awk '/^add device/ { d = $4 } /KEY_POWER/ { print d; exit }' "$seen")
echo "the power button is on ${key:-nothing}"
hold_power() { adb shell "sendevent $key 1 116 1; sendevent $key 0 0 0; sleep ${1:-1.2}; sendevent $key 1 116 0; sendevent $key 0 0 0"; }

adb shell pm grant $p android.permission.RECORD_AUDIO
adb shell cmd role add-role-holder --user 0 android.app.role.ASSISTANT $p
echo "the assistant is: $(adb shell settings get secure assistant), its service: '$(adb shell settings get secure voice_interaction_service)'"
# "hold the power button for the assistant", as Settings writes it
adb shell settings put global power_button_long_press 5
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; adb shell input keyevent HOME

adb shell am force-stop $p; sleep 8
if running; then echo "::error::Thunai runs while it only waits as the assistant"; exit 1; fi
echo "waiting as the assistant, no process of Thunai runs"

adb logcat -c; hold_power
wait_for "opening with the power button" 20 in_front $p/.MainActivity
wait_for "the microphone after the power button" 20 hears
echo "the power button opened it, listening"
adb shell input keyevent HOME; adb shell am force-stop $p; sleep 1

# up from a lower corner, with gestures. The test phones' own home screens can lack this
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural > /dev/null 2>&1 || true; sleep 4
read -r w h <<< "$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr 'x' ' ')"
adb shell input swipe 3 $((h - 3)) $((w * 6 / 10)) $((h * 6 / 10)) 350; sleep 5
if in_front $p/; then echo "the corner swipe opened it"; wait_for "the microphone after the swipe" 20 hears; else echo "::warning::the corner swipe didn't open it on this test phone: $(front)"; fi
adb shell input keyevent HOME; adb shell am force-stop $p; sleep 1

adb shell locksettings set-pin 1234 > /dev/null
adb shell input keyevent KEYCODE_SLEEP; wait_for "locking" 20 locked; sleep 2
adb logcat -c; hold_power 1.8
wait_for "opening over the lock screen" 20 in_front $p/.AssistActivity
wait_for "the microphone over the lock screen" 20 hears
locked || { echo "::error::it isn't locked"; exit 1; }
sleep 2; adb shell uiautomator dump /data/local/tmp/ui.xml > /dev/null || true
echo "over the lock screen: $(adb exec-out cat /data/local/tmp/ui.xml | grep -oE 'text="[^"]+"' | tr '\n' ' ')"
adb shell input keyevent KEYCODE_SLEEP
wait_for "silence with the screen off" 15 quiet
echo "with the screen off it no longer listens"
adb shell locksettings clear --old 1234 > /dev/null
adb shell cmd role remove-role-holder --user 0 android.app.role.ASSISTANT $p
adb shell am force-stop $p
echo "Thunai works as the phone's assistant."
