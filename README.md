# Lotta for Android

Native Android companion to [Lotta for iOS](https://github.com/joslottared/lottamusic), built with Kotlin and Jetpack Compose.

Lotta connects directly to a Jellyfin music server. This is a separate native client, with feature parity with the iOS app as the goal.

## Current status

**Early development — 0.1.0**

The foundation includes:
- Native Android app structure using Kotlin and Jetpack Compose.
- Jellyfin username/password authentication.
- Retrieval and display of libraries visible to the authenticated user.
- OkHttp networking and coroutine-based background requests.
- AndroidX Media3 dependencies reserved for playback and media-session implementation.

Not implemented yet: playback, background controls, offline downloads, synchronized lyrics, playlists, artwork cards, translations, Automix, Genius, MusicBrainz enrichment, and listening history.

## Requirements

- Android Studio (recent stable release)
- JDK 17
- Android SDK 35
- Gradle 8.11+ (Android Gradle Plugin 8.9.1)

Open this repository in Android Studio and let Gradle sync. Run the app configuration on an Android device or emulator.

## Connecting to Jellyfin

Enter the base URL of your Jellyfin server (including http:// or https://), username, and password. HTTPS is recommended. Cleartext HTTP is currently enabled for self-hosted servers on trusted local networks; avoid using it over untrusted networks.

## Architecture

- app/src/main/java/com/lotta/android/data/JellyfinClient.kt — Jellyfin authentication and library API.
- app/src/main/java/com/lotta/android/MainActivity.kt — Compose entry point and initial connection flow.
- Playback will use AndroidX Media3 (ExoPlayer + MediaSession).
- Persistent library and download metadata will use Room; background download work will use WorkManager.

## Roadmap

1. Session management, server capabilities, library browsing, search, and favorites.
2. Playback queue, ExoPlayer, MediaSession, lock-screen and headset controls.
3. Offline downloads, artwork caching, and configurable audio quality.
4. Lyrics (.lrc), translation, and synchronized lyric presentation.
5. Playlists, history, Automix, Genius, and MusicBrainz metadata.
6. Shareable 9:16 track cards and photo mode.

## License

To be determined.
