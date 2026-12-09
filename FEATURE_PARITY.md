# Lotta Android — feature parity tracker

Source of truth: current main branch of https://github.com/joslottared/lottamusic.
A feature is complete only after the Android implementation matches the iOS behavior and has been verified on a real Android device against a Jellyfin server.

## Connection and library
- [x] Jellyfin username/password authentication
- [x] Encrypted session token persistence
- [ ] Restore session, reconnect and logout behavior tested on device
- [ ] Album, artist and playlist browsing
- [ ] Search across artists, albums, tracks and playlists
- [ ] Full-library sync with progress, cancellation and incomplete-library protection
- [ ] Offline metadata browsing and search index
- [ ] Artwork cache and cache invalidation
- [ ] Network monitoring and server address changes

## Playback
- [x] Media3 ExoPlayer / MediaSession service foundation
- [x] Queue passed to native player
- [ ] Now Playing UI and mini-player
- [ ] Play/pause, seek, previous/next and queue editing
- [ ] Shuffle and repeat off/all/one
- [ ] Restore queue and playback position after process death
- [ ] Background playback, notification, lock screen, headset and Android Auto behavior tested
- [ ] Audio focus, interruptions, noisy-route handling and Bluetooth
- [ ] Gapless playback and preload
- [ ] Automix transitions and normalization gain
- [ ] Jellyfin playback-session start/progress/stop reporting
- [ ] Play count reporting and retry after reconnect
- [ ] Streaming quality: Original, MP3 320 and MP3 192
- [ ] Separate mobile-data quality setting

## Offline downloads
- [ ] Download a track
- [ ] Download an album
- [ ] Download a playlist
- [ ] Persist downloads across app restarts
- [ ] Persist artwork and lyrics with downloads
- [ ] Download progress, pause, resume, retry and cancellation
- [ ] Auto-download recently added albums
- [ ] Auto-download favorites / configured sources
- [ ] Sync downloaded albums and playlists against server changes
- [ ] Offline-only mode and storage management
- [ ] Independent download quality setting

## Lyrics and sharing
- [x] Jellyfin lyrics endpoint parser
- [ ] Synchronized LRC lyrics and LRCLIB fallback
- [ ] Word/cue timing and karaoke highlighting
- [ ] Lyrics translation
- [ ] Lyrics selection and multi-line selection (up to six lines)
- [ ] 9:16 lyric cards at 1080×1920
- [ ] Color, Cover, Light and Photo/glass styles
- [ ] Share sheet and save to gallery
- [ ] External display lyrics view

## Playlists and personal library
- [x] Jellyfin playlist API read/create/add/remove methods
- [ ] Playlist screens and tracklists
- [ ] Play and download playlists
- [ ] Add songs and whole albums
- [ ] Remove playlist entries
- [ ] Favorites UI and offline changes
- [ ] Favorite sync and pending mutation reconciliation

## Discovery, metadata and insights
- [ ] Home / recently added
- [ ] Discover and genre browsing
- [ ] Instant Mix and local fallback
- [ ] Genius integration
- [ ] MusicBrainz enrichment
- [ ] Similar artists / similar items
- [ ] Artist biography and top tracks
- [ ] File format / codec / bitrate / sample-rate information
- [ ] Music analysis
- [ ] Listening history and history reconciliation from other clients
- [ ] Wrapped / listening summaries

## Platform, settings and quality
- [ ] Audio quality settings and normalization toggle
- [ ] Auto-sync and artwork-sync settings
- [ ] LRCLIB setting
- [ ] Report plays setting
- [ ] Android shortcuts / deep links matching iOS shortcuts
- [ ] Backup-safe storage and credential logout behavior
- [ ] Accessibility, large fonts, landscape and tablet layouts
- [ ] Unit tests for parsing, API and playback state
- [ ] Instrumented tests for login, browsing, playback and downloads
- [ ] Release APK/AAB signing and installation validation

## Validation rule

Do not check an item as complete merely because an API method or screen exists. Validate success, error states, cancellation, offline behavior, persistence and server compatibility (including the Jellyfin versions used by the iOS app).
