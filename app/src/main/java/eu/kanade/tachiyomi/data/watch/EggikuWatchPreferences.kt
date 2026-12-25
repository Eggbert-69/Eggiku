package eu.kanade.tachiyomi.data.watch

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

// KMK -->

/** Eggiku Watch: which Jellyfin server to use and how to play from it */
class EggikuWatchPreferences(
    private val preferenceStore: PreferenceStore,
) {

    fun startInEggflix() = preferenceStore.getBoolean("eggflix_start", false)

    fun cinemaStyle() = preferenceStore.getString("eggflix_style", "premiere")

    fun cinemaLight(style: String) = preferenceStore.getBoolean("eggflix_light_$style", false)

    fun cinemaGlow(style: String) = preferenceStore.getInt("eggflix_glow_$style", if (style == "crimson") 84 else 72)

    // A local joke switch. No account, transaction or server entitlement.
    fun pretendPlus() = preferenceStore.getBoolean(Preference.privateKey("eggflix_pretend_plus"), false)

    /** Server address that worked last, e.g. https://eggflix.duckdns.org */
    fun serverUrl() = preferenceStore.getString("eggiku_watch_server", "")

    fun serverName() = preferenceStore.getString("eggiku_watch_server_name", "")

    /** Jellyfin access token. Private: never part of backups. The password itself is never stored. */
    fun accessToken() = preferenceStore.getString(Preference.privateKey("eggiku_watch_token"), "")

    fun userId() = preferenceStore.getString(Preference.privateKey("eggiku_watch_user_id"), "")

    fun userName() = preferenceStore.getString("eggiku_watch_user_name", "")

    /** Identifies this phone to the server, so it shows up once in Jellyfin's device list */
    fun deviceId() = preferenceStore.getString(Preference.appStateKey("eggiku_watch_device_id"), "")

    /** Highest bitrate to stream, in bits per second. 0 = original quality (direct play when possible) */
    fun maxBitrate() = preferenceStore.getInt("eggiku_watch_max_bitrate", 0)

    /** Skip intros on their own instead of showing the Skip intro button */
    fun autoSkipIntro() = preferenceStore.getBoolean("eggiku_watch_auto_skip_intro", false)

    /** Start the next episode by itself when one ends */
    fun autoPlayNext() = preferenceStore.getBoolean("eggiku_watch_autoplay_next", true)

    /** Audio language every video starts in when it has it ("jpn", "eng"...); empty = each video's default */
    fun audioLanguage() = preferenceStore.getString("eggiku_watch_audio_language", "")

    /** Subtitles every video starts with: empty = each video's default, "off", or a language */
    fun subtitleChoice() = preferenceStore.getString("eggiku_watch_subtitles", "")

    // KMK -->
    /** Subtitle size in percent of the phone's own caption size */
    fun subtitleSize() = preferenceStore.getInt("eggiku_watch_subtitle_size", 100)

    /** How subtitles are drawn: an EggikuSubtitleLook name; "PHONE" follows the phone's caption settings */
    fun subtitleLook() = preferenceStore.getString("eggiku_watch_subtitle_look", "PHONE")

    /** Episodes to keep downloaded ahead of the one you're on, for shows you watch from downloads. 0 = off */
    fun keepNextDownloaded() = preferenceStore.getInt("eggiku_watch_keep_next", 0)

    /** Delete a downloaded episode once it's been watched to the end */
    fun removeWatchedDownloads() = preferenceStore.getBoolean("eggiku_watch_remove_watched", false)
    // KMK <--

    /** Turn into picture-in-picture when leaving the app during playback */
    fun pictureInPicture() = preferenceStore.getBoolean("eggiku_watch_pip", true)

    /** Downloads wait for Wi-Fi instead of using mobile data */
    fun downloadOnWifiOnly() = preferenceStore.getBoolean("eggiku_watch_wifi_downloads", true)

    /** Sign-in cookie for the server's request page (Seerr). Private: never part of backups. */
    fun requestsCookie() = preferenceStore.getString(Preference.privateKey("eggiku_watch_requests_cookie"), "")

    /** The EggFlix button at the top of the library (it was the Watch tab before EggFlix mode) */
    fun showTab() = preferenceStore.getBoolean("eggiku_watch_tab", true)

    companion object {
        const val EGGFLIX_URL = "https://eggflix.duckdns.org"
        const val JELLYFIN_PLAY_STORE = "https://play.google.com/store/apps/details?id=org.jellyfin.mobile"
    }
}
// KMK <--
