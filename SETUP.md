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

## Tips for Claude (or another AI)

Learned while setting up our own box. Read the steps above first.

**How to work**

- **Ask first:** which box and remote they have, which apps guests should see, and whether guests sign in to their own Netflix. Then edit `tools/packages.txt` to match, because it removes Disney+ and Hulu and turns off the regular YouTube.
- **Run it on a computer in the same building as the TV.** The box is reached over the home Wi-Fi, so an AI on a web server can't do it.
- **Go one step at a time and ask what is on the screen.** You can't see the TV, and the person can.
- **On another model, don't assume the package names are the same.** The script skips what is not there, but other ads or a different maker's home screen may stay. List the box's apps and show the person before adding any to the list.
- **Keep a note of what you changed**, with a copy of your `packages.txt`, so the same setup can be put on the next box.

**Things that get in the way**

- **The pairing port and the connect port are different, and they change.** If connecting fails, read the numbers from the TV again before trying anything else.
- **If more than one device is connected, name the box:** `TV=<ip:port> bash setup.sh`. The scripts stop rather than guess.
- **If the buttons do nothing, open Accessibility on the TV and check that Remote Buttons is on.** The mouse, sleep timer, restart and turn-off need it too.
- **With another remote, set the buttons again** with "Change a button". Their numbers belong to the onn remote.
- **If the box says there is no internet after `--adblock`, set Private DNS back to Automatic.** Some networks block that service.
- **Don't turn off Google Play services to save memory.** Many apps and casting stop working.

**Guests and Shabbos**

- **For the city, use "City, State" or a US ZIP code, and look at the place it found.** Many towns share a name, and the wrong one gives wrong candle lighting times. Compare them with a calendar you trust, and set the number of minutes to your custom.
- **When a guest leaves, look through the erase list yourself.** SmartTube, the web browser and VLC are not ticked at first, because they hold your own setup. If a guest signed in there, tick them too.
- **Use a separate guest Wi-Fi if the router has one.** The name and password are shown on the TV for anyone in the room.
- **It is not a filter.** It chooses what is on the home screen, but not what plays inside an app. If the family wants a filter, set that up on the router or in each app.

**Finish**

- **Test with a made-up family:** welcome page, scan the Wi-Fi code with a phone, every remote button, then turn the box off and on.
- **Set the PIN last, and let the person choose it.** Then turn wireless debugging off.
- **If you build your own copy, keep the signing key.** Without it you can't update the box and would have to uninstall and set up again.
