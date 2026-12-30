# Suite Launcher

Turns a TV box into a hotel-style TV for your guest suite: the guests' name on the home screen, a welcome page with a Wi-Fi code, Shabbos times and a remote that is easy to use.

**[Download](https://github.com/chabadbuffalo/suite-launcher/releases/latest)** · **[See more pictures](https://www.chabadbuffalo.com/apps/suite-launcher/)** · **[Setup guide](SETUP.md)**

![Home screen](docs/home.jpg)

## Who it's for

Chabad institutions, or anyone, with a guest suite and a TV. Made on a Walmart onn 4K Pro (2026); meant for TV boxes with Android 13 or newer.

## What it does

- **Home screen** with the guests' name, clock, weather, the week's parsha and Shabbos times for your city.
- **Welcome page:** a code to scan for the Wi-Fi, checkout, house info and how the remote works.
- **Quick menu:** Wi-Fi, mouse, volume, sleep timer, Bluetooth, restart and turn off.
- **Remote buttons** that do what you choose, and a **mouse** moved with the arrows.
- **Screensaver** that waits for your guests with their name and the Wi-Fi code, and is gentle on OLED screens.
- **New guest:** change the name and erase the last guest's sign-ins in one go. A **PIN** protects your settings.
- **Six games**, with no ads and no internet needed.
- **Debloat script** that removes the box's ads and extra apps.

The full list is in [docs/FEATURES.md](docs/FEATURES.md). What is removed from the box, and why, is in [docs/DEBLOAT.md](docs/DEBLOAT.md).

## Pictures

| | |
|---|---|
| ![Welcome page](docs/welcome.jpg) | ![Quick menu](docs/quick.jpg) |
| Welcome page | Quick menu |

*These pictures are drawn to match the app, with a sample guest and sample Wi-Fi.*

## Install

1. Download `suite-launcher.zip` from the [latest release](https://github.com/chabadbuffalo/suite-launcher/releases/latest).
2. Connect a computer to the box. [SETUP.md](SETUP.md) shows how.
3. Run `tools/setup.sh`, then `tools/debloat.sh`.
4. On the TV, open **Customize** and fill in your own details.

Or tell Claude on your computer: "Set up Suite Launcher on my TV box using SETUP.md."

**Using Claude or another AI?** Give it the folder and ask it to read [SETUP.md](SETUP.md) first. At the end are tips for the AI, from what we learned while making this app.

## What is here

| Folder | What is in it |
|---|---|
| `source/tv-apps` | the code of both apps, Suite Launcher and Remote Buttons |
| `tools` | setup, debloat, restore and PIN scripts |
| `docs` | the full feature list and what was removed |

## Privacy

No account and no tracking. Names, Wi-Fi details and the PIN stay on the box. Pictures come from Apple, Wikimedia Commons and Bing. Weather comes from Open-Meteo and Shabbos times from Hebcal; those two get your city's location and nothing else.

## Help

Email [apps@chabadbuffalo.com](mailto:apps@chabadbuffalo.com). Please don't send passwords or guests' details.

## License

GPL v2 or later. See [LICENSE](LICENSE). You may use it, change it and pass it on; versions you pass on must stay open too.

Uses AndroidX, Coil, OkHttp, Media3 and ZXing (Apache 2.0) and the Outfit font (OFL). Apple's aerial videos are streamed from Apple and are not included. Not connected with onn, Google, YouTube or Apple.

Made by [ChabadBuffalo.com](https://www.chabadbuffalo.com/).
