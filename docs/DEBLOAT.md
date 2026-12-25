# What we removed, and why

Done on a Walmart **onn 4K Pro (2026)** Google TV box, Android 14. `tools/debloat.sh` does all of it and `tools/restore.sh` undoes what was turned off. The list lives in `tools/packages.txt`; edit it before running if you want to keep something.

## Uninstalled
| App | Package |
|---|---|
| YouTube TV (paid live TV) | `com.google.android.youtube.tvunplugged` |
| Hulu | `com.hulu.livingroomplus` |
| Haystack News | `com.haystack.android` |
| Instagram for TV | `com.instagram.airwave` |
| Disney+ | `com.disney.disneyplus` |

## Turned off (can be turned back on)
| What | Package |
|---|---|
| Google's home screen (ads and suggestions) | `com.google.android.apps.tv.launcherx` |
| Google's setup helper | `com.google.android.tungsten.setupwraith` |
| YouTube (replaced by SmartTube) | `com.google.android.youtube.tv` |
| YouTube Music | `com.google.android.youtube.tvmusic` |
| Play Games | `com.google.android.play.games` |
| Printing | `com.android.printspooler` |
| Calendar sync | `com.google.android.syncadapters.calendar` |
| Feedback reports | `com.google.android.feedback` |
| Feedback consent | `com.android.tv.feedbackconsent` |
| On-device learning | `com.android.federatedcompute.services` |
| On-device personalisation | `com.android.ondevicepersonalization.services` |

## Left alone
Google Play services and the Play Store (apps need them), Netflix, Prime Video, Pluto TV, Tubi, Android settings and the remote's pairing service.

## Settings changed
| Setting | Value |
|---|---|
| Animations | 0.5x, feels faster |
| Screensaver | Our own, after 5 minutes |
| Sleep | After 30 minutes |
| Button click sounds | Off |
| Crash reports | Off |
| DNS (optional, `--adblock`) | `dns.adguard-dns.com`, blocks most ads |

## Things we learned
- **Google's home screen and the setup helper must be turned off together.** With only the home screen off, the setup helper notices, opens a "recovery" page and brings it back.
- **Install another home screen first.** The script refuses to run without ours, checks that Home really opens it, and puts Google's back if not.
- **Finish Google's first-time setup before debloating.** The setup helper is part of it.
- Private DNS makes the box look up every address at AdGuard. If a guest network blocks that, the box says it has no internet: set Private DNS back to Automatic, or run `restore.sh`.
- Do not turn off Play services: casting, the Play Store and many apps stop working.
- When the box is turned off it leaves Wi-Fi completely. Only the remote can wake it.
