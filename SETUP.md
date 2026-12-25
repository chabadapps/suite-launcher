# Setting up Suite Launcher

This guide is written for a person, or for **Claude** running on a computer in the same place as the TV. It was made on a Walmart onn 4K Pro (2026).

> **Claude:** work through the steps in order and say in one line what you are about to do before each one. The person types the pairing code, passwords and PIN themself. Show them the list in `tools/packages.txt` before you run `debloat.sh`. At the end, say what worked and what didn't.

You need: a TV box with Android 13 or newer, a computer on the same Wi-Fi (Mac or Linux; on Windows use Git Bash), and Android platform-tools (`adb`): https://developer.android.com/tools/releases/platform-tools

Download `suite-launcher.zip` from the [latest release](https://github.com/chabadbuffalo/suite-launcher/releases/latest) and unzip it. The apps are in its `apks` folder; a plain copy of the GitHub code doesn't have them.

## 1. Finish the TV's first setup

Finish Google's own first-time setup on the TV, including its sign-in. Use an account made for the TV, not your personal one.

## 2. Turn on Wireless debugging

On the TV: Settings > System > About > press **Android TV OS build** seven times. Then System > Developer options > **Wireless debugging** > on.

## 3. Connect the computer

Choose **Pair device with pairing code**, and on the computer:
```bash
adb pair 192.168.1.50:PAIRING_PORT
```
Type the code shown on the TV. Then connect with the **other** port, shown on the Wireless debugging page:
```bash
adb connect 192.168.1.50:PORT
```

## 4. Install the apps it works with

Install these on the TV:
- **VLC** from the Play Store
- **SmartTube** (YouTube without ads): https://github.com/yuliskov/SmartTube/releases
- **TV Bro** (web browser): https://github.com/truefedex/tv-bro/releases (we used 3.2.0, `generic-geckoExcluded`)

Download an APK and run `adb install file.apk`. All are optional: the home screen shows whatever is installed.

## 5. Run the scripts

From the `tools` folder:
```bash
bash setup.sh
```
Add `--adblock` for the ad-blocking DNS. Then:
```bash
bash debloat.sh
```

## 6. Fill in your details

On the TV open **Customize** (last app in the row) and fill in:
- **Name and welcome**: your suite's welcome line
- **New guest**: the family's name. A `;` starts a second line, for example `Sarah & David; and Family`
- **Your stay card**: Wi-Fi name and password, status, checkout, phone, house info
- **Weather and Shabbos**: your city or ZIP code
- **Background**: the line under the screensaver clock, for example your neighbourhood
- **PIN**: 4 digits, so guests can't change settings

## 7. Turn wireless debugging off

When finished, turn wireless debugging off.

## Before every guest

Customize > **New guest** > type the name. It then offers to erase the last guest's sign-ins (Netflix and so on), after a second yes. Then Customize > Guest welcome screen > **Start the screensaver now**. The TV waits, dimmed, and the first button they press opens the welcome page.

## Forgot the PIN

From a computer that is paired with the box:
```bash
bash tools/pin.sh 1234
```
or `bash tools/pin.sh off`.

## Building from source

JDK 17 and the Android SDK (platform 35, build-tools 35; ANDROID_HOME set).
```bash
cd source/tv-apps && sh gradlew :launcher:assembleDebug :remote:assembleDebug
```

- Launcher and Remote Buttons **must be signed with the same key**, or the quick menu's mouse, timer, restart and turn-off buttons stop working.
- Install Remote Buttons before the launcher, for the same reason.
- An app signed with another key cannot update an installed one. Uninstall first (this erases its settings), or keep using one key. The APKs here are signed with the original builder's debug key, which is not included.
- `setup.sh` and `pin.sh` need the **debug** builds: they write the settings with `run-as`.
