#!/bin/bash
# Installs the apps in ../apks and sets up the box. Safe to run again.
#   bash setup.sh               everything except the ad-blocking DNS
#   bash setup.sh --adblock     also sends the box's DNS lookups to AdGuard's public DNS, which blocks most ads
cd "$(dirname "$0")"; . ./tv.sh
[ -f ../apks/launcher.apk ] || { echo "The apps are missing. Download suite-launcher.zip from https://github.com/chabadbuffalo/suite-launcher/releases/latest"; exit 1; }
# Remote Buttons first: it defines the permission that the launcher asks for, and Android only grants it in this order.
for a in ../apks/remote.apk ../apks/launcher.apk $(ls ../apks/*.apk | grep -vE '/(remote|launcher)\.apk$' || true); do echo "Installing $(basename "$a")"; adb -s "$TV" install -r "$a" </dev/null | tail -1; done
sh_ pm grant $R android.permission.WRITE_SECURE_SETTINGS
sh_ pm grant $L android.permission.BLUETOOTH_CONNECT

echo "Remote control buttons"
if sh_ "run-as $R ls shared_prefs/maps.xml" >/dev/null 2>&1; then echo "  already set, left alone"; else
  adb -s "$TV" shell "run-as $R sh -c 'mkdir -p shared_prefs && cat > shared_prefs/maps.xml'" < button-map.xml; fi
sh_ am force-stop $R
# Added to the accessibility services that are already on, never in place of them.
now=$(sh_ settings get secure enabled_accessibility_services | tr -d '\r'); [ "$now" = null ] && now=""
case ":$now:" in *":$R/"*) ;; *) sh_ settings put secure enabled_accessibility_services "${now:+$now:}$R/$R.ButtonService";; esac
sh_ settings put secure accessibility_enabled 1

echo "Speed, screensaver and sounds"
for k in window_animation_scale transition_animation_scale animator_duration_scale; do sh_ settings put global $k 0.5; done
sh_ settings put secure screensaver_components $L/.NatureDream
sh_ settings put secure screensaver_default_component $L/.NatureDream
sh_ settings put secure screensaver_enabled 1
sh_ settings put system screen_off_timeout 300000     # screensaver after 5 minutes
sh_ settings put secure sleep_timeout 1800000         # sleep after 30 minutes
sh_ settings put system sound_effects_enabled 0       # no click sounds
sh_ settings put global send_action_app_error 0       # no crash reports to Google
if [ "${1:-}" = --adblock ]; then sh_ settings put global private_dns_specifier dns.adguard-dns.com; sh_ settings put global private_dns_mode hostname; echo "Ad-blocking DNS is on"; fi
sh_ cmd package set-home-activity $L/.MainActivity
echo; echo "Done. Next: bash debloat.sh"
