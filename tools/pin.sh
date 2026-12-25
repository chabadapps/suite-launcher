#!/bin/bash
# Override the Customize PIN on the TV box from this Mac. No old PIN needed.
#   bash pin.sh 1234   sets a new PIN      bash pin.sh off   removes it
# The box must have wireless debugging on and be paired with this Mac.
set -euo pipefail
L=com.labkowski.launcher; P="${1:-}"
[[ "$P" == off || "$P" =~ ^[0-9]{4}$ ]] || { echo "Use: bash pin.sh 1234   or   bash pin.sh off"; exit 1; }
S=""; for a in $(adb devices | awk '$2=="device"{print $1}') $(adb mdns services 2>/dev/null | awk '/_adb-tls-connect/{print $3}'); do
  case "$a" in *:*) adb connect "$a" >/dev/null 2>&1 || true;; esac
  if adb -s "$a" shell pm path $L 2>/dev/null | grep -q package; then S="$a"; break; fi; done
[ -n "$S" ] || { echo "Can't find the TV box. Turn on wireless debugging in its Settings, then try again."; exit 1; }
T=$(mktemp); trap 'rm -f "$T"' EXIT
adb -s "$S" shell "am force-stop $L; run-as $L cat shared_prefs/cfg.xml" </dev/null | python3 -c '
import sys,re,hashlib,secrets
p=sys.argv[1]; s=sys.stdin.read()
if "</map>" not in s: sys.exit("Could not read the settings; nothing was changed.")
s=re.sub(r"\s*<string name=\"pin(Hash|Salt|Bad|Wait)\">.*?</string>","",s,flags=re.S)
if p!="off":
    salt=secrets.token_hex(16); b=(salt+p).encode()
    for _ in range(5000): b=hashlib.sha256(b).digest()
    s=s.replace("</map>","    <string name=\"pinSalt\">%s</string>\n    <string name=\"pinHash\">%s</string>\n</map>"%(salt,b.hex()))
sys.stdout.write(s)' "$P" > "$T"
grep -q '</map>' "$T"
adb -s "$S" shell "run-as $L sh -c 'cat > shared_prefs/new.xml && mv shared_prefs/new.xml shared_prefs/cfg.xml'" < "$T"
adb -s "$S" shell input keyevent HOME </dev/null
[ "$P" == off ] && echo "PIN removed." || echo "PIN changed."
