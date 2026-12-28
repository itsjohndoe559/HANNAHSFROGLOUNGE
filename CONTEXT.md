# Hannah's Frog Lounge — Project Context & Handoff 🐸

> Read this first if you're a fresh session picking this up. It captures the architecture,
> decisions, design spec, and roadmap. **Personal details (names/dates/notes) are NOT written
> here** — they live in the app config (`MainActivity.kt`) and must be kept out of any public
> doc. Keep this file updated as the build progresses.

## What this is
A **custom Android TV launcher** — a personalized home screen the repo owner is building as a
gift. It runs on a small streaming device plugged into a TV and takes over the home screen.

- **Owner:** GitHub `itsjohndoe559`. Prefers Claude to take initiative/propose, fast iteration.
- **Design reference (web mockup):** a clickable mock of the exact look is a Claude artifact —
  ask the owner for the link; match that layout.

## Hardware (bought)
- **onn. Full HD Streaming Stick — Google TV variant** (~$40). Runs the app at 1080p; modest
  power, so keep animations reasonable.
- MUST be the **Google TV** variant (onn. also makes a Roku one, which can't run this).
- Plugs into an HDMI port on the recipient's **Roku TV**; the Roku TV just becomes the screen.
  Set the Roku TV to power on to that HDMI input.

## Build & delivery pipeline (NO computer needed)
- Push to `main` → **GitHub Actions** (`.github/workflows/build.yml`) builds the APK in the
  cloud and publishes it to the **`latest`** GitHub Release.
- Install on the box via the free **Downloader** app using the `latest` release asset URL
  (`.../releases/download/latest/HannahsFrogLounge.apk`).
- Make it Home: its HOME intent-filter, or the **Button Mapper** app (no ADB needed).
- Repo is PUBLIC during the build (owner makes it private when done). **NEVER commit secrets**
  (Spotify secret, iCloud password, etc.) and **no third-party personal data in committed docs.**
- CI gotcha already fixed: `android-actions/setup-android@v3` with `packages: ''` (default tries
  to install the retired `tools` package and fails).

## Tech stack / versions (CI is the build bench; no Android SDK locally)
- Kotlin, AGP 8.5.2, Gradle wrapper 8.7, compileSdk/targetSdk 34, minSdk 23, JDK 17 in CI.
- Plain Android Views (not Compose) for build predictability. Package `com.froglounge`.
- Commit author uses a **noreply** email (keep the owner's private email out of history).

## Current state — DONE
- **Phase 1:** launcher skeleton; takes over Home (HOME + LEANBACK intent-filters); clock, date,
  greeting; grid of installed apps with **real system icons**, launches on select.
- **Phase 2:** full dashboard (jungle theme) + ambient overlay:
  - Left: clock/weather (sun/moon by time), greeting, Spotify placeholder card.
  - Right: calendar (month grid, today highlighted) + today agenda, date tracker (couple names,
    **days-together** counter, birthday countdowns), photos placeholder, app grid (real icons).
  - Footer: Settings, Back To Roku, rotating **daily note** signed "-DOMINIC", HOME/HDMI pills.
  - **AmbientView** (`AmbientView.kt`): fireflies + a hopping frog drawn ON TOP — first creatures
    pass. **Build-verified only** (can't render native Android here; real look confirmed on device).

## HARD CONSTRAINTS (the owner was emphatic)
- **DO NOT change the dashboard layout.** All ambient life (creatures, weather, chameleon walking
  over tiles) lives on the transparent **overlay** layer only — it must never move a tile/card.
- UI text is **Title Case**. Sign byline is **"-DOMINIC"** (hyphen). **No em dashes** anywhere.

## Personal config (in code, NOT here)
Names, the "together since" date, both birthdays (month/day), the today-agenda sample, and the
30-note daily rotation are set in `MainActivity.kt`. Edit them there. Before the repo is made
public long-term, consider moving these to a private/local config.

## Hannah's ACTUAL pets (named ambient stars — the Easter eggs)
Draw each to match; they roam the overlay:
- **Barnacle** — Pac-Man frog, **orange/yellow/black**, sits, blinks, **burrows down & pops up**.
- **Kermit** — White's tree frog, the **green** one.
- **Gorf** — White's tree frog, the **gray / almost-purple** one.
- **George** — Red-Eyed tree frog, **green** with red eyes.
- **Leachianus gecko** — **no name**, just hangs around.

## General jungle life (unnamed, around the pets)
Gorilla (lurking), **chameleon** (walks across the tiles, color-shifts), **birds** crossing the
sky, **fireflies** at night, drifting leaves/butterflies, **rain + lightning** on local storms.
Plus **ambient SOUND** (rain, cricket chirps, birdsong, thunder) that **auto-ducks** when Spotify
or an app is playing. Royalty-free loops (no key).

## Settings screen (planned)
- **Scene:** Auto (time of day + local weather) / Morning / Day / Dusk / Night / Drizzle / Storm.
- **Volume sliders:** Rain & Weather sounds, Animal & Nature sounds, master ambient, + on/off.

## Integrations roadmap (Phase 3+)
- **Spotify** (Phase 3): App Remote SDK (hidden background playback) + Web API for browse/playlists/
  songs. Account has **Premium**. Needs a **Spotify Developer Client ID** (owner creates at
  developer.spotify.com) + redirect URI + package/SHA1 registered. Music plays from the box's
  Spotify app; our UI is the face. Caveat: App Remote is officially a phone SDK — works on TV but
  not formally certified.
- **Calendar** (Phase 3): iCloud calendar via **CalDAV** using a one-time Apple **app-specific
  password**. Read-only agenda.
- **Photos** (Phase 3): **iCloud Shared Album** — make a Shared Album in Apple Photos, turn on
  **"Public Website"**, use that link; app pulls from Apple's shared-stream web feed (unofficial
  but long-stable). Cycle ~10–50 photos, **5 seconds each**. (Chosen over Google Photos: recipient
  only uses Apple Photos.)
- **Weather** (Phase 3): **Open-Meteo**, local lat/long, **no key**. Drives scenes + "rain when it
  rains locally", plus occasional mood storms/drizzle even when clear.
- **Roku input switching + "Back To Roku"** (Phase 4): Roku **ECP** over LAN (`keypress/InputHDMI1`
  etc.). Requires the Roku TV's **Settings > System > Advanced > Control by mobile apps = Enabled**.
- **Full creature roster + ambient sound + Settings sliders** (Phase 4).

## Accounts to sign into on the box (one-time, QR/code login)
Google (box setup), Spotify (Premium), and each streaming app (Netflix, Disney+, etc.).
Apps run on the **box**, not the Roku.

## Keys to get
1. **Spotify Developer Client ID** (main one).
2. **iCloud app-specific password** (calendar).
3. **iCloud Shared Album public link** (photos).
(Weather needs none.)

## Repo layout
```
app/src/main/java/com/froglounge/
  MainActivity.kt   — dashboard wiring + personal config (dates/notes live here)
  AppAdapter.kt     — app grid (real icons, launch intents)
  AmbientView.kt    — transparent overlay: fireflies + hopping frog (grows into full roster)
app/src/main/res/   — layouts, drawables, colors/strings/themes
app/src/main/AndroidManifest.xml — HOME + LEANBACK launcher, QUERY_ALL_PACKAGES
.github/workflows/build.yml — cloud build → publishes APK to the `latest` release
```

## Commit attribution (end every commit with)
```
Co-Authored-By: Claude Opus 4.8 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01DdrWaEbB7Hw2YSAcGAuVNh
```

## Immediate next steps
1. Install the current APK on the onn. box (Downloader + the `latest` URL) and set it as Home.
2. Verify the dashboard + ambient look right on the real TV (first true visual check).
3. Phase 3: weather (Open-Meteo), iCloud calendar, iCloud Shared Album photos, Spotify.
4. Phase 4: full pet roster + jungle life + ambient sound + Settings (scenes + volume sliders),
   Roku input switching.
