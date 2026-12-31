# Aura Music

<p align="center">
  <img src="app/src/main/res/drawable-nodpi/aura_logo.png" alt="Aura Music logo" width="120" />
</p>

<p align="center">
  <strong>A local and online Android music player with synchronized lyrics and ColorOS / HeyTap lock-screen lyric integration.</strong>
  <br />
  Built with Kotlin, Jetpack Compose, LibVLC, and AndroidX Media3.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-1.3.0-informational?style=flat-square" alt="Version 1.3.0" />
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-success?style=flat-square" alt="Android 8.0 and newer" />
  <img src="https://img.shields.io/badge/Kotlin-2.0.21-blueviolet?style=flat-square" alt="Kotlin 2.0.21" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square" alt="Jetpack Compose" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-lightgrey?style=flat-square" alt="GPL-3.0 license" /></a>
</p>

---

## Overview

Aura Music plays your local library and supported online tracks in one Android app. Choose an Aura Music, Apple Music, Spotify or YouTube Music layout, customize the player and navigation bar, and follow synchronized lyrics while you listen. The layouts change how the app looks; they do not provide access to a streaming subscription.

<p>
  <strong>Downloads:</strong> <a href="https://github.com/dev-aman-hear/AuraMusic/releases/latest">Latest published GitHub Release</a> (<code>v1.2.0</code> — version <code>1.3.0 (23)</code> is on branch <code>aura-revamped-optimised</code> and has not been published as a GitHub Release yet). See <a href="#choose-an-apk">Choose an APK</a> for ARM64 vs Universal and safe in-place upgrade instructions.
</p>

## What's new in 1.3.0 (on branch, release pending)

- **Playback & system integration:** Aura retries interrupted direct streams, remembers a window of up to 100 queue entries, pauses when headphones disconnect, and handles external audio files opened via `VIEW` intents. Includes a resizable `4×1` / `4×2` home-screen playback widget, dynamic launcher shortcuts, updated MediaSession and notification/lock-screen controls, customizable Bluetooth media buttons, cold-start playback improvements, and a persistent sleep timer. Gradual fade-out applies to local VLC playback only; online tracks pause directly.
- **Library, downloads & cache:** Device tracks and offline collections are indexed in the background, with improved download and cache management controls in Settings. Smart Match can prefer matching local files before streaming.
- **Audio:** A–B repeat, per-device equalizer settings, AutoEQ and ReplayGain are available in the player and audio settings.
- **Lyrics:** Expanded Lyrics 2.0 sync offset persistence, imported custom lyrics, and timed duet support alongside local `.lrc` and online LRCLIB lookups.
- **Themes & accessibility:** Refined base palette contrast (WCAG AA) across presets and dark/light modes, Material color roles, dialogs/menus, semantic status colors, reduced-motion handling, touch targets, and empty states. Note: full Spotify-skin light mode is partial, and the audio output sheet stays dark so white controls remain legible.
- **Backup & Restore:** Open **Settings → Backup & Restore** to export selected sections as plain `.json` or optional AES-GCM encrypted `.aurabackup` archives (PBKDF2), or import/export `.m3u8` playlists matched against local device audio. Passphrases are never persisted and are cleared when launching the file picker—if the screen reloads mid-save, the save aborts instead of writing an unencrypted file. Choose **Merge** to keep existing items and add missing ones, or **Replace** to overwrite selected sections (preflight validation runs before modifying settings, and file writes sync atomically before stale cleanup). Backups do **not** include music/audio files, and local tag overrides are device-specific (bound to MediaStore IDs and exact file metadata).
- **Release hardening:** Updated `party-server` `ws` dependency to `8.23.4` in the repository lockfile (redeploy the hosted Render server separately to apply), tightened release signing checks, and hardened backup/restore locking and validation.
- **Not yet included:** Android Auto browse tree and automotive metadata are not implemented.

**Library Explorer:** Open Library → Library Explorer to browse folders, albums, genres, years and composers or review possible duplicates. Edit changes track details and artwork inside Aura only. Reset restores the original view. Scans reuse unchanged MediaStore rows where supported. When a file moves, Aura can reconnect a saved reference if its size, duration, original tags and format uniquely match a visible track. Hidden and ambiguous matches are skipped. File-specific edits do not transfer to replacement files. Smart Playlists support genre filters.

**Audio Pro:** In Audio → Equalizer, enable Audio Pro to layer five parametric filters and bass/treble shelves over the existing EQ. Left/right levels, width and low-frequency crossfeed apply to stereo only. The linked peak limiter is on by default when Audio Pro is enabled. These global settings can be exported and imported as a small JSON preset; they do not replace per-device EQ or AutoEQ profiles.

Audio Pro requires compatible Media3 or VLC PCM playback. Lossless EQ bypass also bypasses Audio Pro. Embedded players and native VLC output do not run this processing. Signal path shows the app’s output format where available; device capabilities do not guarantee the hardware is playing at that format.

## What's new in 1.2.0

- **Audio output:** Choose a phone speaker, wired output or Bluetooth device, or select Automatic to follow Android. The checkmark shows your preference; the highlight shows the detected route. Device policies and playback engines can limit switching.
- **Equalizer:** Preview changes while dragging in Orbit, Circular or Sliders mode. Orbit presets store the puck position, pole angles and headroom. Hold Compare to hear the flat curve without overwriting the saved settings.
- **Player design:** Adjust glass surfaces for the output popup, menus and live lyric strip. The live strip is off by default.
- **Playback and lyrics:** Local and online playback share a VLC player and media session. The app remembers the streaming engine and supports timed duet lyrics.

> **Compatibility note:** Native lock-screen lyric behavior depends on firmware, SystemUI implementation, package identity, privileges, and ROM whitelists. The integration can send lyric metadata through Android media-session metadata, but cannot guarantee that a device will display it. Test on the exact target ROM before relying on this feature.

## Highlights

### Local music playback
- Scans audio exposed through Android MediaStore, subject to storage permissions.
- Uses LibVLC for local-file playback and codec support provided by the bundled LibVLC build.
- Supports browsing tracks and playing compatible audio files opened from file managers.

### Online music playback
- Includes online search and playback code for supported YouTube Music / InnerTube-related paths and JioSaavn-based sources.
- Uses AndroidX Media3 ExoPlayer for online streams resolved by the app.
- Availability and playback quality depend on upstream services, network conditions, and resolver compatibility. Online catalog access is not guaranteed to be permanent.

### Synchronized lyrics
- Reads timestamped local `.lrc` files located beside matching audio files.
- Requests online lyrics through LRCLIB when local or cached lyrics are unavailable.
- Converts timed lyric lines into a consistent internal lyric model.
- Includes lyric payload generation and tests for timestamp sorting, metadata fields, invalid timestamps, and empty lyric results.

### ColorOS / realme UI / OPlus lyrics bridge
How the ColorOS lyric integration works:

1. The playback service obtains local or online lyric lines.
2. `ColorOSLyricPayload` formats valid lines as timestamped LRC, sorted by playback time.
3. The generated JSON includes track title, artist, album, song identifier, lyric type, provider/source identifiers, a track key, and a flag indicating that lyrics are present.
4. The playback service publishes the lyric JSON as part of media-session metadata and refreshes metadata after lyrics or artwork load.
5. The manifest declares the `io.github.andrealtb.lockscreenlyrics.OPLUS_MEDIA_HISTORY` metadata key used by compatible lock-screen lyric integrations.

Line-timed LRC is not sent as `rawLyric`; that field is reserved for word-timed lyric data in the companion bridge protocol.

**What this does not mean:** an Android manifest metadata entry or a media-session payload alone does not grant privileged access to SystemUI. Some OEM implementations may require a specific package signature, allowlist entry, privileged permission, companion bridge/module, or exact vendor payload format. The behavior can differ by ColorOS/realme UI version.

### Playback and notifications
- Playback is managed by a foreground service with a media notification.
- Media controls include play/pause, next, previous, and seek actions.
- The service manages local and online playback paths and updates track metadata.
- A wake lock is used while playback is active; normal background execution is still subject to Android and OEM battery-management policies.

### Party Mode (online songs only)

Party Mode lets a host share playback state with guests. It supports YouTube Music/InnerTube and JioSaavn tracks; each device resolves and plays the song independently.

- **Local Wi-Fi:** The host runs an embedded WebSocket relay on port `8765`. Guests can discover nearby parties using Android NSD/mDNS or enter the host's local IPv4 address and party code manually. Devices must be on the same reachable Wi-Fi network or hotspot.
- **Internet:** Uses an HTTPS REST API and WSS WebSocket backend. The default build endpoint is configured in Gradle; override it with `-PpartyApiBaseUrl=https://your-host.example` when building.
- **Playback controls:** Host playback metadata and play/pause/next/previous/seek commands are relayed to guests. Guests can submit song requests for host approval.
- **No audio relay:** Party Mode sends playback metadata and control messages only. It does not transmit audio bytes, local files, stream URLs, cookies, or provider credentials. Every device needs its own network access and compatible access to the song source.
- **Background behavior:** Keep Aura Music running on the host during a local party. Android and OEM battery/network policies may affect long-running connections.

**Security note:** Internet mode must use HTTPS/WSS. Local Wi-Fi mode uses a plain `ws://` connection and a party code; it is not end-to-end encrypted. Use local mode only on trusted networks.

See [PARTY_MODE.md](PARTY_MODE.md) for the protocol, backend contract, configuration, and acceptance-test checklist.

### Interface and personalization
- Jetpack Compose and Material 3 interface with Aura Music, Apple Music, Spotify, and YouTube Music layout presets.
- Dark and light modes with refined base palette contrast, semantic status colors, reduced-motion handling, and improved touch targets and empty states (Spotify-skin light mode is partial; the output sheet remains dark).
- Album-art display, artwork-aware player presentation, resizable home-screen widget, dynamic shortcuts, and customizable navigation studio and glass surfaces.
- Library, search, playback, queue, and settings flows.

### Library, backup, and persistence
- Local preferences, playlists, listening history, lyrics offsets, imported lyrics, and optional local tag overrides are stored on-device.
- Selective on-device **Backup & Restore** (`Settings → Backup & Restore`) supports plain `.json` and optional AES-GCM encrypted `.aurabackup` archives with Merge/Replace modes, plus `.m3u8` playlist import/export. Backups do **not** copy music/audio files, and local tag overrides remain bound to the original device's MediaStore metadata.
- Online services and lyric providers may receive search metadata needed to resolve a track or find lyrics.
- Aura Music does not automatically sync user libraries or settings across devices.

## Build and install

The `auraRelease` variant is **1.3.0** (version code **23**), package `com.aman.auramusic`. It supports Android 8.0 (API 26) and newer and targets API 36. The debug package adds `.debug`, so it can coexist with the release app.

### Requirements

- JDK 17 or a compatible newer JDK, Android SDK Platform 36 and platform-tools.
- Android NDK `28.2.13676358` and CMake `3.22.1` for the native PCM bridge.
- Network access for the first dependency download. Use the included Gradle wrapper.

### Build from the repository root

On Windows:

```powershell
.\gradlew.bat :app:testAuraDebugUnitTest
.\gradlew.bat :app:assembleAuraDebug
.\gradlew.bat :app:connectedAuraDebugAndroidTest
.\gradlew.bat :app:assembleAuraRelease -PrequireReleaseSigning=true --max-workers=1
```

On macOS or Linux, replace `.\gradlew.bat` with `./gradlew`. The connected test task requires an authorized Android device with a built-in speaker. It checks the actual speaker and uses sample accessory labels and types to test icon selection, not physical audio transfers.

The release command requires local signing configuration. Keep `signing.properties`, keystores and passwords out of Git. An in-place update requires the same package name and signing certificate as the installed app.

### Choose an APK

| Build | Output under `app/build/outputs/apk/` |
|---|---|
| ARM64 release | `aura/release/app-aura-arm64-v8a-release.apk` |
| Universal release | `aura/release/app-aura-universal-release.apk` |
| ARM64 debug | `aura/debug/app-aura-arm64-v8a-debug.apk` |

Use the ARM64 release on compatible phones. The universal APK includes other architectures, but the custom PCM bridge is currently built only for `arm64-v8a`.

To update an ARM64 phone in place without losing local data (do **not** uninstall first; must use the same signing certificate):

```bash
adb devices -l
adb install -r app/build/outputs/apk/aura/release/app-aura-arm64-v8a-release.apk
```

Consider creating a backup in **Settings → Backup & Restore** before upgrading.

## Testing the lock-screen lyric path

For a focused test on the target ColorOS / realme UI device:

1. Build and install the intended package variant.
2. Confirm ordinary playback and the media notification work before testing lyrics.
3. Use a local audio file with a matching, correctly timestamped `.lrc` file.
4. Start playback and inspect logcat for playback-service or lyric-integration messages if the lock screen stays unchanged.
5. Repeat with a track whose lyrics are resolved online.
6. Test after screen off/on and after a track change, noting whether SystemUI displays lyrics, receives only metadata, or ignores the payload.
7. Record the device model, exact ROM/build number, Android version, package variant, and whether root or any companion module is involved.

A successful payload-generation test confirms formatting logic only; it does not prove that a specific device's SystemUI will render the lyrics.

## Troubleshooting

| Symptom | Checks |
|---|---|
| No lock-screen lyrics | Verify timestamped lyrics are available, media-session metadata updates, the selected package variant, and firmware/bridge requirements. |
| Local lyrics not found | Check that the file is named exactly like the audio file with a `.lrc` extension and is in the same directory. |
| Online lyrics unavailable | Check connectivity, title/artist metadata, LRCLIB availability, and whether a matching timed lyric result exists. |
| Android refuses installation | Check for an existing package with the same application ID, signature mismatch, version downgrade, or OEM package protections. |
| Playback stops in background | Check notification permission, foreground-service behavior, battery optimization, and OEM background restrictions. |
| Build fails | Sync Gradle, confirm SDK 36 and a compatible JDK are installed, and review the first actionable Gradle/Kotlin error. |

## Project structure

Important source locations:

```text
app/src/main/java/com/aman/auramusic/
├── coloros/                 # ColorOS/OPlus lyric payload generation
├── data/
│   ├── model/               # Song, lyric-line, playlist, and settings models
│   └── repository/          # Local library, lyrics, and preference access
├── online/
│   ├── lyrics/              # Online lyric models, networking, and parsing
│   ├── model/               # Online song and playlist models
│   ├── network/             # Online service integrations
│   └── player/              # Online playback orchestration
├── playback/                # Playback service, VLC player, notifications, and queue
├── ui/                      # Compose screens and reusable UI
└── viewmodel/               # UI state and playback/library logic
```

## Dependencies and licenses

The project uses libraries including Kotlin, Jetpack Compose / Material 3, AndroidX Media3, LibVLC, Hilt, Coil, OkHttp, Retrofit, DataStore, and AndroidX Palette. See `app/build.gradle.kts` and `gradle/libs.versions.toml` for the exact configured dependencies.

Aura Music is distributed under the GNU General Public License v3.0. See [LICENSE](LICENSE) for the full license text. See [NOTICE](NOTICE) for source credits. Third-party libraries remain subject to their respective licenses.

## Privacy and network behavior

Local playback and local `.lrc` reading operate on files available to the app. Online search, streaming, artwork lookup, and online lyric lookup require network access and may send track names, artist names, or service-specific identifiers to the relevant endpoints. Review the source and provider policies for the exact behavior of each integration.

## Contributing

Bug reports and improvements are welcome. When reporting an issue, include:

- Device and Android / OEM ROM version.
- App version, branch and build variant (for example, `auraRelease`).
- Relevant steps to reproduce and expected versus actual behavior.
- Sanitized logs or a small sample LRC file when relevant.

Please remove personal information, access tokens, signing credentials, and private URLs from logs before sharing them.

---

<p align="center">
  <sub>Aura Music · Version 1.3.0</sub>
</p>
