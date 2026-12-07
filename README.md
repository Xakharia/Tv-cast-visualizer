# AA Visualizer

A real-time music visualizer for Android, built with Kotlin and Jetpack Compose.
It has 27 visual styles and synced lyrics, and it runs on your car's screen
through Android Auto using CarBridge.

## Features

- **27 visualizer styles**, with color schemes, favorites, and app themes
- **Synced lyrics** fetched from [LRCLIB](https://lrclib.net)
- **Multiple audio sources**
  - External player sessions (e.g. Poweramp)
  - Internal audio capture (Android 10+)
  - Microphone
  - Local audio files
- **Media mirroring**: shows title, artist, and artwork from the player that is
  currently playing, using notification access
- **Live wallpaper** and **screensaver (Daydream)** modes
- **Android Auto**: runs on the car display through CarBridge

## Android Auto

AA Visualizer is displayed on the car screen through [CarBridge](LINK-TO-CARBRIDGE-REPO).

1. Install and set up CarBridge (see its README).
2. Install AA Visualizer on the same phone.
3. Open AA Visualizer through CarBridge on the car screen.

## Requirements

- Android 7.0 (API 24) or higher
- Notification access, to mirror other music apps
- Microphone/audio-capture permission, depending on the input source
- CarBridge, for Android Auto

## Build

The repository includes a GitHub Actions workflow that builds a debug APK:

1. Go to **Actions → Build AA Visualizer APK → Run workflow**.
2. When it finishes, download the **AA-Visualizer-debug-APK** artifact.
3. Unzip it and install the APK on your phone.

To build locally, open the project in Android Studio and run `./gradlew assembleDebug`.

## Credits

- Lyrics provided by [LRCLIB](https://lrclib.net)
- Android Auto display through [CarBridge](LINK-TO-CARBRIDGE-REPO)
