#!/bin/bash
# On the test phone, with its models in place: what the app says after it was ended while it was loading them. Killed twice, as Android does
# when memory runs out, it stops trying and says why. Stopped by its owner, it goes on as if nothing had been.
p=com.bspblueprint.aihelper
begin() {
  adb logcat -c
  adb shell am start -W -n $p/.MainActivity > /dev/null
}
# until the load is under way, but not over
loading() {
  timeout 60 bash -c "until adb shell run-as $p cat shared_prefs/aihelper.xml 2>/dev/null | grep -q 'name=\"loadBegan\" value=\"[1-9]'; do sleep 0.1; done" || { echo "no load began"; exit 1; }
}
ended() { adb logcat -d -s AiHelper | grep -o "ended while it was loading a model: [A-Za-z]*" | tail -1; }
count() { adb shell run-as $p cat shared_prefs/aihelper.xml | grep -o 'name="loadsEnded" value="[0-9]*"' | grep -o '[0-9]*' ; }

adb shell am force-stop $p; adb shell run-as $p rm -f shared_prefs/aihelper.xml
for i in 1 2 3; do begin; loading; adb shell am force-stop $p; sleep 1; done
begin; timeout 180 bash -c 'until adb logcat -d -s AiHelper | grep -q "models loaded (0)"; do sleep 1; done' || { echo "stopped by its owner, it didn't load again"; exit 1; }
echo "stopped three times by its owner: $(ended), then loaded; counted: $(count)"
[ "$(ended)" = "ended while it was loading a model: Fine" ] || exit 1

adb shell am force-stop $p; adb shell run-as $p rm -f shared_prefs/aihelper.xml
for i in 1 2; do begin; loading; adb shell run-as $p kill -9 "$(adb shell pidof $p | tr -d '\r')"; sleep 2; done
begin; sleep 8
echo "killed twice: $(ended); $(adb logcat -d -s AiHelper | grep -o 'not loaded again: .*' | tail -1)"
adb logcat -d -s AiHelper | grep -q "not loaded again: Android closed Thunai twice" || exit 1
adb shell am force-stop $p
