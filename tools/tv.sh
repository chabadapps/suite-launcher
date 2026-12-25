# Shared by the other scripts. Finds the TV box: TV=<serial or ip:port> if you give one, else the only device connected.
set -euo pipefail
command -v adb >/dev/null || { echo "adb is missing. Install Android platform-tools first."; exit 1; }
if [ -z "${TV:-}" ]; then
  n=$(adb devices | awk '$2=="device"' | wc -l | tr -d ' ')
  [ "$n" = 1 ] || { echo "Found $n connected devices. Connect one TV box, or run:  TV=<ip:port> bash $0"; exit 1; }
  TV=$(adb devices | awk '$2=="device"{print $1}')
fi
L=com.labkowski.launcher; R=com.labkowski.remote
sh_() { adb -s "$TV" shell "$@" </dev/null; }
has() { sh_ pm path "$1" 2>/dev/null | grep -q '^package:'; }
