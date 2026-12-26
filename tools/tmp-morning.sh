#!/usr/bin/env bash
# Temporary: the morning brief from outside, with the app ended, asleep, restarted and updated.
p=com.bspblueprint.aihelper
sh() { adb shell "$@" | tr -d '\r'; }
clock() { sh date +%H:%M:%S; }
root() { adb root > /dev/null; sleep 3; adb wait-for-device; }
prefs() { # minutes ahead, came
  local at; at=$(sh "date +%s"); local h m; h=$(sh date +%H); m=$(sh date +%M); at=$(( (10#$h * 60 + 10#$m + $1 + 1440) % 1440 ))
  printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>\n<boolean name="brief" value="true" />\n<int name="briefAt" value="%s" />\n<long name="briefCame" value="%s" />\n</map>\n' $at $2 > prefs.xml
  adb push prefs.xml /data/local/tmp/prefs.xml > /dev/null; sh chmod 644 /data/local/tmp/prefs.xml; sh run-as $p mkdir -p shared_prefs; sh run-as $p cp /data/local/tmp/prefs.xml shared_prefs/aihelper.xml
  printf 'planned for %02d:%02d, now %s\n' $((at/60)) $((at%60)) "$(clock)"
}
ended() { sh input keyevent HOME; sleep 6; sh am kill $p; sleep 2; echo "process after the kill: '$(sh pidof $p)'"; }
there() { sh dumpsys notification --noredact | grep -A45 "NotificationRecord.*pkg=$p " | grep -qE "channel=morning|id=4 "; }
wait_for() { for i in $(seq 1 $1); do if there; then echo "THERE at $(clock)"; return 0; fi; sleep 1; done; echo "NOT THERE at $(clock)"; return 1; }
plans() { sh dumpsys alarm | grep -A8 -E "Alarm\{.*$p" | grep -E "Alarm\{|when|whenElapsed|window|tag" | head -${1:-12}; }
gone() { sh cmd notification --help 2>/dev/null | head -0; sh service call notification 1 > /dev/null 2>&1; }
event() { sh "content insert --uri 'content://com.android.calendar/events?caller_is_syncadapter=true&account_name=me@example.com&account_type=com.google' --bind calendar_id:i:$1 --bind title:s:'$2' --bind dtstart:l:$3 --bind dtend:l:$(( $3 + 3600000 )) --bind eventTimezone:s:Asia/Kolkata"; }
bad=0
echo "Android $(sh getprop ro.build.version.release), API $(sh getprop ro.build.version.sdk)"
root; sh setprop persist.sys.timezone Asia/Kolkata; sleep 1; sh "cmd alarm set-timezone Asia/Kolkata" 2>/dev/null | head -1; echo "zone: $(sh date +%Z), $(clock)"
for x in READ_CALENDAR POST_NOTIFICATIONS; do sh pm grant $p android.permission.$x 2>&1 | head -1; done
sh "content delete --uri content://com.android.calendar/calendars"
sh "content insert --uri 'content://com.android.calendar/calendars?caller_is_syncadapter=true&account_name=me@example.com&account_type=com.google' --bind account_name:s:me@example.com --bind account_type:s:com.google --bind name:s:me --bind calendar_displayName:s:me --bind calendar_color:i:123 --bind calendar_access_level:i:700 --bind ownerAccount:s:me@example.com --bind visible:i:1 --bind sync_events:i:1"
cal=$(sh "content query --uri content://com.android.calendar/calendars --projection _id" | grep -oE "_id=[0-9]+" | tail -1 | cut -d= -f2)
event $cal "Quokka fair" $(( ($(sh date +%s) + 3600) * 1000 ))
sh am force-stop $p

echo "== 1. The app is ended, the phone in use"
sh am force-stop $p; prefs 2 1; adb logcat -c; sh am start -W -n $p/.MainActivity > /dev/null; ended; plans; adb logcat -c
wait_for 780 || bad=1
echo "opened the voice or the models for it: $(adb logcat -d -s AiHelper | grep -cE 'voices on this phone|models loaded')"
sh dumpsys notification --noredact | grep -A60 "NotificationRecord.*pkg=$p " | grep -E "android.title|android.text|android.bigText|vis=|publicVersion|flags=" | head -12
echo "in the log: $(adb logcat -d | grep -c 'Quokka')"
sh cmd statusbar expand-notifications; sleep 3; adb exec-out screencap -p > shade.png; sh cmd statusbar collapse; sleep 1

echo "== 2. A locked phone that hides private notifications"
sh settings put secure lock_screen_show_notifications 1; sh settings put secure lock_screen_allow_private_notifications 0; sh locksettings set-pin 1234; sh input keyevent SLEEP; sleep 3; sh input keyevent WAKEUP; sleep 4; adb exec-out screencap -p > locked.png
sh uiautomator dump /sdcard/w.xml > /dev/null; sh cat /sdcard/w.xml | grep -oE 'text="[^"]+"' | sort -u | head -30
sh cat /sdcard/w.xml | grep -q Quokka && { echo "::error::the event shows on the locked phone"; bad=1; }
sh locksettings clear --old 1234; sh settings put secure lock_screen_allow_private_notifications 1; sh input keyevent WAKEUP; sh wm dismiss-keyguard; sleep 2

echo "== 3. Asleep (doze), the app ended"
sh am force-stop $p; prefs 3 1; sh am start -W -n $p/.MainActivity > /dev/null; ended; there && echo "an old one is still there"
sh dumpsys battery unplug; sh input keyevent SLEEP; sleep 2; sh dumpsys deviceidle force-idle | tail -1
wait_for ${DOZE:-900}; asleep=$?; echo "state: $(sh dumpsys deviceidle get deep)"
sh dumpsys deviceidle unforce > /dev/null; sh dumpsys battery reset; sh input keyevent WAKEUP; [ $asleep = 0 ] || { echo "picked up at $(clock)"; wait_for 60 || bad=1; }

echo "== 4. Restarted after its time"
sh am force-stop $p; prefs 2 1; sh am start -W -n $p/.MainActivity > /dev/null; ended
adb reboot; sleep 5; sleep 130; timeout 300 adb wait-for-device; timeout 300 bash -c 'until [ "$(adb shell getprop sys.boot_completed | tr -d "\r")" = 1 ]; do sleep 2; done'; echo "up at $(clock)"
wait_for 120 || bad=1; plans

echo "== 5. Updated"
adb install -r phone/app.apk | tail -1; sleep 8; echo "process: '$(sh pidof $p)'"; plans; [ -n "$(plans)" ] || { echo "::error::nothing planned after the update"; bad=1; }
sh am force-stop $p; echo "after a forced stop: $(plans | wc -l) lines"
exit $bad
