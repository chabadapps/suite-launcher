#!/bin/bash
# Removes and turns off what a guest TV does not need. Undo with restore.sh. Run setup.sh first.
cd "$(dirname "$0")"; . ./tv.sh
has $L || { echo "Run setup.sh first: without another Home app the box would have no home screen."; exit 1; }
grep -v '^#' packages.txt | while read -r act p what; do
  has "$p" || { echo "not on this box   $p"; continue; }
  if [ "$act" = uninstall ]; then adb -s "$TV" uninstall "$p" </dev/null | tail -1; else sh_ pm disable-user --user 0 "$p" | tail -1; fi; echo "  ^ $what"
done
# Google's home screen last, and only if ours really takes over. The setup helper must go with it, or it keeps bringing Google's back.
G=com.google.android.apps.tv.launcherx; W=com.google.android.tungsten.setupwraith
sh_ cmd package set-home-activity $L/.MainActivity
sh_ pm disable-user --user 0 $W; sh_ pm disable-user --user 0 $G
sh_ am start -a android.settings.SETTINGS >/dev/null; sleep 2; sh_ input keyevent KEYCODE_HOME; sleep 4
if sh_ dumpsys activity activities | grep -m1 topResumedActivity | grep -q $L/; then echo "Our home screen is working."
else echo "Our home screen did not open. Putting Google's back."; sh_ pm enable $W; sh_ pm enable $G; exit 1; fi
