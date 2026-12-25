# Everything it does

## Home screen (Suite Launcher)
- Guest's name in large gold letters, a welcome line and "Good evening. We hope you enjoy your stay."
- Clock, date, weather, the week's parsha, candle lighting and the end of Shabbos or Yom Tov for your city.
- Moving Apple TV aerial videos as the background, or nature photos, cities, Israel, plain colours or your own pictures. The last picture is kept on the box, so the screen is never empty at start-up.
- One row of large app cards. Exactly six fit, and small arrows show when there are more.
- Hold OK on an app: move it (it wiggles, like on Apple TV), rename, change its picture, hide, uninstall.
- Always goes back to the first app when Home is pressed or after a minute of quiet.
- **Games** row: Snake, 2048, Blocks, Brick Breaker, Four in a Row and Memory. They work offline and have no ads.

## Quick menu
Wi-Fi, mouse, volume, sleep timer, screensaver, Bluetooth earphones, Your stay, settings, customize, restart and turn off, on frosted glass. Opens from the icon at the top right, by holding Home, or with the remote's Guide / Live button.

## For the guest
- **Welcome page**: Wi-Fi code to scan, name and password, status, checkout, phone, house info, how to use the remote, and how to pair earphones.
- **Waiting screensaver**: start it before they arrive. After a minute it fades to very dim black and white and everything keeps moving, which protects OLED screens. If the power goes out it starts again by itself.
- **Screensaver card**: guest's name, Wi-Fi code and checkout, in gold.
- **New guest**: change the name and erase the last guest's sign-ins in one go.
- **PIN** on settings, app changes and Wi-Fi. Only a salted hash is stored. Five wrong tries mean a minute's wait.

## Remote Buttons
Any button can do something else when pressed, held or pressed twice: open an app or web page, quick menu, stay card, mouse, sleep, volume and more. Set up as:

| Button | Press | Hold |
|---|---|---|
| YouTube | SmartTube | |
| Person | Your stay | |
| Guide / Live | Quick menu | Mouse on or off |
| Home | Home | Quick menu |

- **Mouse**: the arrows move a pointer in any app and speed up when held. OK clicks, holding OK is a long press, and pushing against the top or bottom edge scrolls. It turns itself off after three quiet minutes.
- Button numbers belong to the onn remote. On another remote use **Change a button** and press the one you want.
- Can keep wireless debugging on after a restart, which Android normally turns off. Leave this off once you are finished.

## Good to know
- Accessibility > **Remote Buttons** must stay on. Without it the buttons, mouse, timer, restart and turn-off do nothing.
- "Turn off" puts the box to sleep. A full shutdown could leave guests unable to start it.
- Netflix's button always opens Netflix.

## Where things are
`Cfg.kt` every setting and its starting value; `MainActivity.kt` home screen; `QuickActivity.kt` quick menu; `WelcomeActivity.kt` welcome page; `Guest.kt` stay card, PIN, weather and Shabbos times; `NatureDream.kt` screensaver; `Games.kt` games; `ButtonService.kt` and `Mouse.kt` buttons and pointer.

## Outside services
Apple (aerial videos), Wikimedia Commons and Bing (photos), Open-Meteo (weather), Hebcal (Shabbos times). Only the city's location is sent, to the last two. Nothing else leaves the box from these apps.
