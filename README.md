# Hannah's Frog Lounge 🐸

A custom Android TV launcher — a home screen built for Hannah. Runs on a Google TV box
(e.g. onn. 4K) plugged into the TV.

## How it builds (no computer needed)
Every push to `main` triggers **GitHub Actions**, which builds the APK in the cloud and
publishes it to the **`latest`** release. Install it on the box with the free **Downloader**
app using this URL:

```
https://github.com/itsjohndoe559/hannahsfroglounge/releases/download/latest/HannahsFrogLounge.apk
```

Then make it the home screen (its Home intent-filter, or the Button Mapper app).

## Phase 1 (current)
- Registers as the Home / Leanback launcher (takes over the screen).
- Live clock, date, and time-of-day greeting.
- Grid of installed apps with their **real icons**, launched on select.

## Roadmap
- Full Frog Lounge layout (photos, days-together counter, calendar, Spotify).
- Ambient world overlay: Barnacle (Pac-Man frog), Kermit & Gorf (White's tree frogs),
  George (red-eyed tree frog), the Leachianus gecko, plus birds, fireflies, gorilla,
  chameleon, and Visalia-weather rain/storms — with ambient sound.
- Settings: scene (Auto/manual) + volume sliders for rain and animals.
- Spotify (App Remote + Web API), iCloud calendar (CalDAV), Open-Meteo weather,
  Google Photos slideshow, and Roku input switching (ECP).
