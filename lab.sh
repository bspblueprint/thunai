p=com.bspblueprint.aihelper
adb install -r phone/app.apk; adb install -r phone/test.apk
adb push models /data/local/tmp/ | tail -1; adb shell chmod -R a+rX /data/local/tmp/models
adb shell run-as $p sh -c "'mkdir -p files && cp -r /data/local/tmp/models files/models'"; adb shell rm -rf /data/local/tmp/models
adb shell am instrument -w -e class $p.ModelsInPlaceTest $p.test/androidx.test.runner.AndroidJUnitRunner | grep OK
adb logcat -G 4M
for i in $(seq 9); do for keep in false true; do
  adb shell am force-stop $p
  printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>\n<boolean name="keepReady" value="%s" />\n<int name="threads" value="4" />\n</map>\n' $keep > a.xml
  adb push a.xml /data/local/tmp/a.xml > /dev/null; adb shell chmod 644 /data/local/tmp/a.xml; adb shell run-as $p mkdir -p shared_prefs
  b=$(adb shell run-as $p ls shared_prefs | tr '\r\n' '  ')
  adb shell run-as $p cp /data/local/tmp/a.xml shared_prefs/aihelper.xml
  adb logcat -c
  adb shell am start -W -n $p/.MainActivity > /dev/null
  pid=$(adb shell pidof $p | tr -d '\r'); left=$(adb logcat -d -s AiHelper | grep "models loaded" | grep -vc "( *$pid)" || true)
  timeout 60 bash -c "until adb logcat -d -s AiHelper --pid=$pid | grep -q 'models loaded'; do sleep 1; done"
  sleep 3
  svc=$(adb shell dumpsys activity services $p | grep -c "isForeground=true")
  adb shell am start -W -a android.settings.SETTINGS > /dev/null
  adb shell am start -W -n com.android.chrome/com.google.android.apps.chrome.Main > /dev/null 2>&1; adb shell am start -W -a android.intent.action.DIAL > /dev/null
  sleep 6
  adj=$(adb shell cat /proc/$pid/oom_score_adj | tr -d '\r')
  now=$(adb shell run-as $p grep -o "'keepReady\" value=\"[a-z]*'" shared_prefs/aihelper.xml | tr -d '\r')
  echo "ROUND $i old lines left: $left keep=$keep files before: $b| service foreground: $svc adj=$adj prefs now: $now"
  if [ $keep = true ] && [ "$adj" -gt 250 ]; then echo "BAD"; adb shell run-as $p cat shared_prefs/aihelper.xml; adb logcat -d -v time | grep -iE "$p|AiHelper|ReadyService|foreground" | grep -v "chatty" | cut -c1-260 | head -120; fi
  adb shell am kill $p; sleep 2
  adb shell am start -W -n $p/.MainActivity > /dev/null; sleep 12
done; done
