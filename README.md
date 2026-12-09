# Lotta for Android

Android-native companion to [Lotta for iOS](https://github.com/joslottared/lottamusic), implemented in Kotlin and Jetpack Compose. The target is feature parity with the iOS app, while using Android-native playback, background work, storage and system controls.

## Development status

**Early development — 0.2.x. Not feature-complete and not yet a release build.**

Implemented in the current foundation:
- Jellyfin username/password authentication.
- Encrypted local persistence of the Jellyfin session using Android Keystore-backed preferences.
- Retrieval and display of Jellyfin libraries and music albums.
- Album track browsing and basic track search.
- Favorite-track retrieval and Jellyfin favorite mutations in the API layer.
- Jellyfin playlist read/create/add/remove API methods.
- Jellyfin synchronized lyrics API parsing.
- Jellyfin audio stream URL generation with configurable bitrate and HLS mode.
- AndroidX Media3 ExoPlayer + MediaSession service foundation for background playback and system media controls.
- GitHub Actions debug-APK build workflow and JVM model tests.

The app is still missing important user-facing features and needs device/server integration testing. The list below is a parity target, not a claim that those features are already implemented.

## iOS parity checklist

| iOS capability | Android status |
| --- | --- |
| Jellyfin login and session | Foundation implemented |
| Album / artist library and offline metadata cache | Partial |
| Search | Basic track search |
| Favorites | API foundation; UI partial |
| Background playback and lock-screen controls | MediaSession foundation; device validation pending |
| Queue, shuffle, repeat, gapless playback and Automix | Not implemented |
| Offline downloads, album/playlist downloads and auto-downloads | Not implemented |
| Artwork and lyrics disk caches | Not implemented |
| Synchronized .lrc lyrics and word timing | API model foundation; UI not implemented |
| Playlist browsing, playback and editing | API foundation; UI not implemented |
| Streaming/download quality selection | URL bitrate foundation; settings not implemented |
| Play history and Jellyfin play reporting | Not implemented |
| Genius, MusicBrainz, Discover and music analysis | Not implemented |
| Lyrics translation | Not implemented |
| 9:16 lyric cards, sharing, photo mode and external display | Not implemented |
| Wrapped/listening summaries and Android shortcuts | Not implemented |

## Build

- Android Studio (current stable)
- JDK 17
- Android SDK Platform 35
- Gradle 8.11.1+
- Android Gradle Plugin 8.9.1

Open the repository in Android Studio and sync Gradle. GitHub Actions runs gradle :app:assembleDebug on pushes and pull requests to main.

## Jellyfin connection

Enter the server URL, username and password. The URL can be a bare LAN address such as 192.168.1.10:8096 or an https URL. HTTPS is strongly recommended outside a trusted local network. Session tokens are stored in encrypted preferences backed by Android Keystore.

## Architecture

- data/JellyfinClient.kt: Jellyfin REST API, authentication, session persistence, catalog, playlists, favorites, lyrics and stream URLs.
- data/JellyfinModels.kt: normalized Jellyfin item, session and lyric models.
- playback/MediaPlaybackService.kt: ExoPlayer and MediaSession service.
- MainActivity.kt: Compose navigation and initial library experience.

Planned architecture additions include Room for durable catalog/download metadata, WorkManager for resilient downloads and auto-downloads, a dedicated playback controller/repository, and test coverage for Jellyfin API behavior.

## Original project

The iOS source of truth is [joslottared/lottamusic](https://github.com/joslottared/lottamusic). Before marking a feature complete, compare the Android behavior against the corresponding iOS implementation and test it on a real Android device with a Jellyfin server.
