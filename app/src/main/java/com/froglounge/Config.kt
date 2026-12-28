package com.froglounge

/**
 * Per-install configuration.
 *
 * The iCloud album token is the part of Hannah's Shared Album "Public Website"
 * link after the '#'. It is injected at build time from the CI secret
 * ICLOUD_ALBUM_TOKEN (see app/build.gradle.kts), so it never lives in source.
 * Blank (no secret set) simply disables the photo slideshow.
 */
object Config {
    val ICLOUD_ALBUM_TOKEN: String get() = BuildConfig.ICLOUD_TOKEN
}
