package com.froglounge

/**
 * Per-install configuration.
 *
 * The iCloud album token is injected at build time from the CI secret
 * ICLOUD_ALBUM_TOKEN (see app/build.gradle.kts), so it never lives in source.
 * Blank (no secret set) disables the photo slideshow.
 *
 * The Spotify Client ID is a public client identifier (safe to ship in an app);
 * auth uses PKCE with no client secret.
 */
object Config {
    val ICLOUD_ALBUM_TOKEN: String get() = BuildConfig.ICLOUD_TOKEN
    val CALENDAR_URL: String get() = BuildConfig.CALENDAR_URL
    val ROKU_IP: String get() = BuildConfig.ROKU_IP

    const val SPOTIFY_CLIENT_ID = "2f2ad5a046f143a99acf7470471e5e39"
    const val SPOTIFY_REDIRECT = "froglounge://callback"
    const val SPOTIFY_SCOPES =
        "user-read-currently-playing user-read-playback-state user-modify-playback-state " +
            "playlist-read-private playlist-read-collaborative user-library-read"
}
