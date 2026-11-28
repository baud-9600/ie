# 家 ie — Home for the Mudita Kompakt

[![build](https://github.com/baud-9600/ie/actions/workflows/build.yml/badge.svg)](https://github.com/baud-9600/ie/actions/workflows/build.yml)

Home switches lights, fans, helpers, automations, scripts and the other Home
Assistant entities that report `on` or `off`, and controls its media players.
It is one window for the Kompakt's e-ink screen, built with Mudita's MMD design
system. Its application id is `de.asdfghasdfgh.ie`.

The app talks to an existing Home Assistant instance. There is no Home
Assistant server, configuration or dashboard in this repository. *Ie* is 家, a
house and the plain word for home. The launcher name is **Home** in English and
**Zuhause** in German; in every other language it stays *Home*.

| | |
|:--:|:--:|
| ![Home](docs/screenshots/home.png) | ![Lights](docs/screenshots/lights.png) |
| *Home: every kind of device in the sample data, and how many of each are on* | *One sample category: each light, what it is doing, and the switch* |
| ![Media](docs/screenshots/media.png) | ![About](docs/screenshots/about.png) |
| *Media: the sample players, their volume and the five controls* | *About: the licence, the libraries and the privacy* |

Taken on a real Mudita Kompakt, with sample data.

## What it does

- The home screen draws one row per kind of entity, in the order a home is
  looked at: lights, switches, media, fans, helpers, scripts, automations,
  sirens, humidifiers, remotes, water heaters. Each row says how many of that
  kind are on or playing.
- Tapping a row opens the entities of that kind. A switch, light or other
  toggle takes the whole row as its press and reads the state back from Home
  Assistant.
- A media player gets quieter, louder, play, pause, stop, and its state,
  volume, mute and current title above the buttons. **Media** in the menu opens
  Home Assistant's own media browser, one level at a time; a leaf plays on the
  chosen player.
- Only the entities ticked under **Select devices** appear. A fresh install
  shows none; **All** ticks everything, **None** clears the list. The choice
  stays on the phone.
- States are read again every five seconds while the screen is on, so a change
  made elsewhere shows up without a press.
- The name and black-and-white avatar of the Home Assistant user sit in a row
  above the bottom edge.
- English and German throughout; the launcher name is *Home* and *Zuhause*.

## The entities it shows

| Domain | What it is | What it does here |
|---|---|---|
| `light` | a light | on or off |
| `switch` | a switch | on or off |
| `fan` | a fan | on or off |
| `input_boolean` | a helper | on or off |
| `automation` | an automation | on or off |
| `script` | a script | on or off |
| `siren` | a siren | on or off |
| `humidifier` | a humidifier | on or off |
| `remote` | a remote | on or off |
| `water_heater` | a water heater | on or off |
| `media_player` | a media player | quieter, louder, play, pause, stop |

Other domains, including sensors, scenes and device trackers, are ignored. A
toggle entity whose state is not `on` or `off` is left out; one that is merely
unavailable is listed and greyed until it comes back. An entity disabled in
Home Assistant is not published by its API, so it cannot appear here.

## Connecting

1. In Home Assistant, open **Profile → Security → Long-lived access tokens**
   and create a token.
2. Open the app and enter the address, for example
   `http://homeassistant.local:8123` or
   `https://my-instance.ui.nabu.casa`. An address without a scheme is taken as
   `http://`.
3. Paste the token. If the name reaches a different server from the phone,
   enter the address that does reach Home Assistant under **Server address**;
   the name above is still the one whose certificate is checked.
4. Press **Connect**. The app calls `/api/` before it keeps anything.

A Home Assistant user of its own is worth making for this app: the token has
exactly that user's rights. It needs access only to the entities that should be
switched or played here.

## Privacy

The app talks to the Home Assistant address that was entered, and to nothing
else. There are no accounts of the app's own, no analytics and no adverts.

The access token is kept encrypted: an AES-GCM key is generated in the Android
Keystore and never leaves it, and the preferences hold only the ciphertext and
its random IV. A copy of the preferences is not a copy of the token. The token
can be revoked and replaced in Home Assistant at any time.

The app asks for **Internet only**. There is no location, camera, microphone,
contacts or file access. `android:allowBackup="false"` keeps the preferences
out of a system backup.

For a Home Assistant reached over plain `http`, the manifest allows cleartext
traffic. An instance reached only over HTTPS can do without it; remove
`android:usesCleartextTraffic="true"` from
`app/src/main/AndroidManifest.xml`. Self-signed HTTPS certificates are not
accepted.

## Build

Requirements: JDK 17, Android SDK platform 36, and MMD `1.0.2` from `~/.m2` or
Maven Central.

```sh
./gradlew assembleDebug
# -> app/build/outputs/apk/debug/app-debug.apk

./gradlew testDebugUnitTest
# -> app/build/reports/tests/testDebugUnitTest/index.html

adb install -r app/build/outputs/apk/debug/app-debug.apk
# -> installs on the connected phone
```

A release build needs a keystore at `signing/signing.keystore` with a matching
`signing/signing.properties`. There is no fallback key in this repository:
without one, `./gradlew assembleRelease` writes an unsigned APK rather than a
wrongly signed one.

The screenshot build is made with `-Pdemo`:

```sh
./gradlew assembleDebug -Pdemo
# -> app-debug.apk as de.asdfghasdfgh.ie.demo, with invented entities
```

It has no Home Assistant and no network, uses the same app icon and installs
beside the real app. It is not published.

## Configuration

| Setting | Default | Effect |
|---|---|---|
| Address | none | Home Assistant base URL; `http` or `https`, a path is kept |
| Server address | empty | this IP or name; URL host and certificate stay |
| Access token | none | long-lived token; stored encrypted, sent as `Bearer` |
| Devices | none ticked | only ticked entities appear; **All** ticks everything |
| Poll interval | 5 s, fixed | states reread while the app is on screen |
| Cleartext traffic | on | allows `http://`; remove it for HTTPS only |

## Status

`0.2.0`, `versionCode 20000`, is the version in this tree and the newest
release. It was tested on a real Mudita Kompakt running Android 12
(MuditaOS K), the platform it targets. It builds for Android 11 and later
(`minSdk 30`); no other device or Android version was tested.

There are unit tests for address handling, the pinned server address, entity
parsing and media volume. There are no instrumentation tests; the screens are
checked by hand on the Kompakt.

Known limits:

- Self-signed HTTPS certificates are refused. A local instance behind a
  self-signed certificate needs a trusted certificate or plain `http`.
- Media browsing is a WebSocket call to `media_source/browse_media`. An
  integration that offers no media leaves the browser empty, and playback
  still depends on the player's Home Assistant integration.
- The token's rights are the user's rights. A dedicated Home Assistant user
  keeps the app away from everything it does not need.

## Getting it

Download <https://github.com/baud-9600/ie/releases/latest/download/ie.apk> and
sideload it. That address always points at the newest release, and every
release publishes a `.sha256` beside the APK and a versioned
`ie-v<tag>.apk`, such as `ie-v0.2.0.apk`. All releases are at
<https://github.com/baud-9600/ie/releases>.

## Licence

GPL-3.0-only. See [LICENSE](LICENSE).

Copyright (C) 2026 Manuel Kuklinski

This program is free software: you can redistribute it and/or modify it under
the terms of the GNU General Public License as published by the Free Software
Foundation, version 3.

This program is distributed in the hope that it will be useful, but WITHOUT
ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS
FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.

You should have received a copy of the GNU General Public License along with
this program. If not, see <https://www.gnu.org/licenses/>.

Mudita's MMD is Apache 2.0; see its
[repository](https://github.com/mudita/MMD).
