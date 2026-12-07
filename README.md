# MXM Vis

A real-time music visualizer for Android, built with Kotlin and Jetpack Compose.
It includes 29 visual styles, fast stereo VU/LED meters, and bold synced lyrics.

## Features

- **29 visualizer styles**, with a 3-column static thumbnail grid, favorites, icon color palettes, and app themes
- **Synced lyrics** fetched from [LRCLIB](https://lrclib.net) with selectable fonts and animations
- **Multiple audio sources**
  - External player sessions (e.g. Poweramp, Spotify, YouTube Music)
  - Internal audio capture (Android 10+)
  - Microphone
  - Local audio files
- **Media mirroring**: shows title, artist, and artwork from the active player using notification access

## Requirements

- Android 7.0 (API 24) or higher
- Notification access, to mirror active music apps
- Microphone/audio-capture permission, depending on the input source

## Build

The repository includes a GitHub Actions workflow that builds a debug APK:

1. Go to **Actions → Build MXM Vis APK → Run workflow**.
2. When it finishes, download the **MXM-Vis-debug-APK** artifact.
3. Unzip it and install the APK on your phone.

To build locally, open the project in Android Studio or run `gradle assembleDebug`.

## Credits

- Lyrics provided by [LRCLIB](https://lrclib.net)
