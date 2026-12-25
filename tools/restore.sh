#!/bin/bash
# Puts back everything debloat.sh turned off, and Google's home screen. Uninstalled apps come back from the Play Store.
cd "$(dirname "$0")"; . ./tv.sh
for p in $(awk '$1=="disable"{print $2}' packages.txt) com.google.android.tungsten.setupwraith com.google.android.apps.tv.launcherx; do sh_ pm enable $p | tail -1; done
sh_ settings put global private_dns_mode opportunistic
for k in window_animation_scale transition_animation_scale animator_duration_scale; do sh_ settings put global $k 1; done
echo "Uninstall Suite Launcher and Remote Buttons from the box's settings to go back completely."
