package eu.kanade.tachiyomi.data.watch

import android.content.Context
import androidx.core.content.edit
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant

// KMK -->

/**
 * Where you are in videos the server hasn't heard about yet, because there was no connection. Kept on the phone so
 * a download picks up where you left it, and sent along the next time the server can be reached.
 */
object EggikuWatchSpots {

    data class Spot(val positionMs: Long, val durationMs: Long, val at: Long) {
        /** Jellyfin counts the last tenth as watched */
        val finished: Boolean get() = durationMs > 0 && positionMs >= durationMs * 9 / 10

        fun encode() = "$positionMs|$durationMs|$at"

        companion object {
            fun decode(text: String?): Spot? {
                val (position, duration, at) = text?.split('|')?.map { it.toLongOrNull() ?: return null }?.takeIf { it.size == 3 } ?: return null
                return Spot(position, duration, at)
            }
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences("eggiku_watch_spots", Context.MODE_PRIVATE)

    fun save(context: Context, id: String, positionMs: Long, durationMs: Long) {
        // Nothing loaded yet, or cleared already: not a spot
        if (positionMs <= 0 || durationMs <= 0) return
        prefs(context).edit { putString(id, Spot(positionMs, durationMs, System.currentTimeMillis()).encode()) }
    }

    fun get(context: Context, id: String): Spot? = Spot.decode(prefs(context).getString(id, null))

    fun clear(context: Context, id: String) = prefs(context).edit { remove(id) }

    /** [item] with your spot from this phone, if the server didn't get it */
    fun applyTo(context: Context, item: JfItem): JfItem {
        val spot = get(context, item.id) ?: return item
        return merge(item, spot)
    }

    /** The newer of the two wins: you may have carried on somewhere else since */
    fun merge(item: JfItem, spot: Spot): JfItem {
        if (serverIsNewer(item, spot)) return item
        val data = item.userData ?: JfUserData()
        return item.copy(
            userData = data.copy(
                playbackPositionTicks = if (spot.finished) 0 else spot.positionMs * JfItem.TICKS_PER_MS,
                played = data.played || spot.finished,
            ),
        )
    }

    fun serverIsNewer(item: JfItem, spot: Spot): Boolean {
        val played = item.userData?.lastPlayedDate?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: return false
        return played > spot.at
    }

    /** Tells the server about everything watched without it */
    suspend fun send(context: Context) {
        val jellyfin = Injekt.get<EggikuJellyfin>()
        if (!jellyfin.isSignedIn) return
        prefs(context).all.keys.toList().forEach { id ->
            // The one that's playing right now reports itself
            if (EggikuWatchPlayer.now.value?.item?.id == id) return@forEach
            val spot = get(context, id) ?: return@forEach clear(context, id)
            val item = runCatching { jellyfin.item(id) }.getOrElse { error ->
                // Gone from the server: nothing left to tell it. Anything else means it can't be reached yet.
                if ((error as? EggikuJellyfin.JellyfinException)?.code == 404) clear(context, id)
                return@forEach
            }
            val sent = serverIsNewer(item, spot) || jellyfin.reportStopped(
                buildJsonObject {
                    put("ItemId", id)
                    put("MediaSourceId", id)
                    put("PositionTicks", spot.positionMs * JfItem.TICKS_PER_MS)
                },
            ).isSuccess
            if (sent && get(context, id) == spot) clear(context, id)
        }
    }
}
// KMK <--
