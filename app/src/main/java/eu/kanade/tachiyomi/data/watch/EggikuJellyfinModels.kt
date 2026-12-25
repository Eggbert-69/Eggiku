package eu.kanade.tachiyomi.data.watch

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// KMK -->
// Eggiku Watch: the parts of Jellyfin's REST API answers that the Watch tab uses.
// Jellyfin names fields in PascalCase; unknown fields are ignored.

@Serializable
data class JfPublicInfo(
    @SerialName("ServerName") val serverName: String? = null,
    @SerialName("Version") val version: String? = null,
    @SerialName("Id") val id: String? = null,
)

@Serializable
data class JfQuickConnect(
    @SerialName("Secret") val secret: String,
    @SerialName("Code") val code: String = "",
    @SerialName("Authenticated") val authenticated: Boolean = false,
)

@Serializable
data class JfUser(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String = "",
)

@Serializable
data class JfAuthResult(
    @SerialName("AccessToken") val accessToken: String,
    @SerialName("User") val user: JfUser,
)

@Serializable
data class JfUserData(
    @SerialName("PlaybackPositionTicks") val playbackPositionTicks: Long = 0,
    @SerialName("PlayedPercentage") val playedPercentage: Double? = null,
    @SerialName("Played") val played: Boolean = false,
    @SerialName("UnplayedItemCount") val unplayedItemCount: Int? = null,
    @SerialName("IsFavorite") val isFavorite: Boolean = false,
    // KMK -->
    @SerialName("LastPlayedDate") val lastPlayedDate: String? = null,
    // KMK <--
)

// KMK -->
/** Sheets of small pictures the server made for a video's timeline ("trickplay" in Jellyfin) */
@Serializable
data class JfTrickplay(
    @SerialName("Width") val width: Int = 0,
    @SerialName("Height") val height: Int = 0,
    /** Pictures across and down on one sheet */
    @SerialName("TileWidth") val across: Int = 0,
    @SerialName("TileHeight") val down: Int = 0,
    @SerialName("ThumbnailCount") val count: Int = 0,
    /** Milliseconds between two pictures */
    @SerialName("Interval") val interval: Int = 0,
)

/** One item asked only for its timeline pictures: by file, then by picture width */
@Serializable
data class JfTrickplayItem(
    @SerialName("Trickplay") val trickplay: Map<String, Map<String, JfTrickplay>> = emptyMap(),
)

/** The timeline pictures of one video */
data class JfPreviews(val itemId: String, val sourceId: String, val info: JfTrickplay) {

    /** Which sheet a moment is on, and where on it, counted in pictures */
    data class Spot(val sheet: Int, val column: Int, val row: Int)

    fun spot(positionMs: Long): Spot {
        val picture = (positionMs / info.interval).toInt().coerceIn(0, (info.count - 1).coerceAtLeast(0))
        val onSheet = picture % (info.across * info.down)
        return Spot(picture / (info.across * info.down), onSheet % info.across, onSheet / info.across)
    }

    companion object {
        /** The best set for a phone: wide enough to be clear, without loading sheets made for a TV */
        fun pick(itemId: String, sourceId: String, item: JfTrickplayItem): JfPreviews? {
            val (source, widths) = item.trickplay.entries.firstOrNull { it.key.sameId(sourceId) } ?: item.trickplay.entries.firstOrNull() ?: return null
            val usable = widths.values
                .filter { it.width > 0 && it.height > 0 && it.across > 0 && it.down > 0 && it.count > 0 && it.interval > 0 }
                .sortedBy { it.width }
            val info = usable.firstOrNull { it.width >= 240 } ?: usable.lastOrNull() ?: return null
            return JfPreviews(itemId, source, info)
        }

        // Jellyfin writes the same id with and without dashes
        private fun String.sameId(other: String) = replace("-", "").equals(other.replace("-", ""), ignoreCase = true)
    }
}
// KMK <--

@Serializable
data class JfItem(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String = "",
    @SerialName("Type") val type: String = "",
    @SerialName("CollectionType") val collectionType: String? = null,
    @SerialName("SeriesName") val seriesName: String? = null,
    @SerialName("SeriesId") val seriesId: String? = null,
    @SerialName("SeasonId") val seasonId: String? = null,
    @SerialName("SeasonName") val seasonName: String? = null,
    @SerialName("IndexNumber") val indexNumber: Int? = null,
    @SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
    @SerialName("ProductionYear") val productionYear: Int? = null,
    @SerialName("Overview") val overview: String? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("OfficialRating") val officialRating: String? = null,
    @SerialName("CommunityRating") val communityRating: Double? = null,
    @SerialName("Genres") val genres: List<String> = emptyList(),
    @SerialName("Width") val width: Int? = null,
    @SerialName("Height") val height: Int? = null,
    @SerialName("ChildCount") val childCount: Int? = null,
    @SerialName("RecursiveItemCount") val recursiveItemCount: Int? = null,
    @SerialName("UserData") val userData: JfUserData? = null,
    @SerialName("ImageTags") val imageTags: Map<String, String> = emptyMap(),
    @SerialName("BackdropImageTags") val backdropImageTags: List<String> = emptyList(),
    @SerialName("ParentBackdropItemId") val parentBackdropItemId: String? = null,
    @SerialName("ParentBackdropImageTags") val parentBackdropImageTags: List<String> = emptyList(),
    @SerialName("SeriesPrimaryImageTag") val seriesPrimaryImageTag: String? = null,
    @SerialName("ParentThumbItemId") val parentThumbItemId: String? = null,
    @SerialName("Video3DFormat") val video3DFormat: String? = null,
    @SerialName("Path") val path: String? = null,
    // KMK -->
    /** Only filled when one item is looked up on its own (its audio and subtitle choices) */
    @SerialName("MediaSources") val mediaSources: List<JfMediaSource> = emptyList(),
    // KMK <--
) {
    /** 3D movies: Jellyfin spotted a 3D format, or the file lives in a 3D folder or is named like one */
    val is3D: Boolean
        get() = video3DFormat != null ||
            THREE_D.containsMatchIn(path.orEmpty()) ||
            THREE_D.containsMatchIn(name)

    /** How a 3D movie packs its two pictures: "SBS" (side by side), "OU" (top and bottom) or "MVC" */
    val threeDKind: String?
        get() = when {
            video3DFormat?.contains("SideBySide") == true -> "SBS"
            video3DFormat?.contains("TopAndBottom") == true -> "OU"
            video3DFormat == "MVC" -> "MVC"
            !is3D -> null
            OU.containsMatchIn(path.orEmpty() + " " + name) -> "OU"
            else -> "SBS"
        }

    /** "4K", "1080p", "720p" or "SD" for movies and episodes, from the video's size or else its file name */
    val resolution: String?
        get() {
            if (!isPlayable) return null
            // A full side-by-side (or top-and-bottom) 3D file holds two whole pictures in one frame
            val w = (width ?: 0) / (if (video3DFormat == "FullSideBySide") 2 else 1)
            val h = (height ?: 0) / (if (video3DFormat == "FullTopAndBottom") 2 else 1)
            if (w > 0 || h > 0) {
                val size = maxOf(w, h * 16 / 9)
                return when {
                    size >= 3000 -> "4K"
                    size >= 1700 -> "1080p"
                    size >= 1100 -> "720p"
                    else -> "SD"
                }
            }
            val text = path.orEmpty() + " " + name
            return when {
                UHD.containsMatchIn(text) -> "4K"
                FULL_HD.containsMatchIn(text) -> "1080p"
                HD.containsMatchIn(text) -> "720p"
                else -> null
            }
        }

    val isEpisode get() = type == "Episode"
    val isSeries get() = type == "Series"
    val isSeason get() = type == "Season"
    val isFolder get() = type == "CollectionFolder" || type == "UserView" || type == "BoxSet" || type == "Folder"
    val isPlayable get() = type == "Movie" || type == "Episode" || type == "Video" || type == "MusicVideo"

    /** "S02E01" for episodes */
    val episodeTag: String?
        get() {
            val s = parentIndexNumber ?: return null
            val e = indexNumber ?: return null
            return "S%02dE%02d".format(s, e)
        }

    val resumeMs: Long get() = (userData?.playbackPositionTicks ?: 0L) / TICKS_PER_MS
    val runtimeMs: Long get() = (runTimeTicks ?: 0L) / TICKS_PER_MS
    val progress: Float
        get() = when {
            userData?.played == true -> 1f
            runtimeMs > 0 && resumeMs > 0 -> (resumeMs.toFloat() / runtimeMs).coerceIn(0f, 1f)
            else -> 0f
        }

    companion object {
        const val TICKS_PER_MS = 10_000L
        private val THREE_D = Regex("""(?i)(^|[\\/ ._\-\[(])3D([\\/ ._\-\])]|$)""")
        private val OU = Regex("""(?i)(^|[\\/ ._\-\[(])(H?OU|H?TAB|TopAndBottom)([\\/ ._\-\])]|$)""")
        private val UHD = Regex("""(?i)(2160p|\b4K\b|\bUHD\b)""")
        private val FULL_HD = Regex("""(?i)1080[pi]""")
        private val HD = Regex("""(?i)720p""")
    }
}

@Serializable
data class JfItems(
    @SerialName("Items") val items: List<JfItem> = emptyList(),
    @SerialName("TotalRecordCount") val totalRecordCount: Int = 0,
)

/** One row of the server's home screen (Home Screen Sections plugin), e.g. "Marvel Cinematic Universe" */
@Serializable
data class JfHomeSection(
    @SerialName("Section") val section: String,
    @SerialName("DisplayText") val displayText: String? = null,
    @SerialName("AdditionalData") val additionalData: String? = null,
    @SerialName("ViewMode") val viewMode: String? = null,
)

@Serializable
data class JfHomeSections(
    @SerialName("Items") val items: List<JfHomeSection> = emptyList(),
)

@Serializable
data class JfMediaStream(
    @SerialName("Index") val index: Int,
    @SerialName("Type") val type: String = "",
    @SerialName("Codec") val codec: String? = null,
    @SerialName("Language") val language: String? = null,
    @SerialName("DisplayTitle") val displayTitle: String? = null,
    @SerialName("Title") val title: String? = null,
    @SerialName("IsExternal") val isExternal: Boolean = false,
    @SerialName("IsDefault") val isDefault: Boolean = false,
    @SerialName("IsForced") val isForced: Boolean = false,
    // KMK -->
    @SerialName("IsTextSubtitleStream") val isTextSubtitleStream: Boolean = false,
    @SerialName("ChannelLayout") val channelLayout: String? = null,
    // KMK <--
    @SerialName("DeliveryMethod") val deliveryMethod: String? = null,
    @SerialName("DeliveryUrl") val deliveryUrl: String? = null,
    @SerialName("Height") val height: Int? = null,
    @SerialName("Width") val width: Int? = null,
    @SerialName("VideoRange") val videoRange: String? = null,
)

@Serializable
data class JfMediaSource(
    @SerialName("Id") val id: String,
    @SerialName("Container") val container: String? = null,
    @SerialName("SupportsDirectPlay") val supportsDirectPlay: Boolean = false,
    @SerialName("SupportsDirectStream") val supportsDirectStream: Boolean = false,
    @SerialName("SupportsTranscoding") val supportsTranscoding: Boolean = false,
    @SerialName("TranscodingUrl") val transcodingUrl: String? = null,
    @SerialName("MediaStreams") val mediaStreams: List<JfMediaStream> = emptyList(),
    @SerialName("DefaultAudioStreamIndex") val defaultAudioStreamIndex: Int? = null,
    @SerialName("DefaultSubtitleStreamIndex") val defaultSubtitleStreamIndex: Int? = null,
    @SerialName("Bitrate") val bitrate: Long? = null,
)

@Serializable
data class JfPlaybackInfo(
    @SerialName("MediaSources") val mediaSources: List<JfMediaSource> = emptyList(),
    @SerialName("PlaySessionId") val playSessionId: String? = null,
    @SerialName("ErrorCode") val errorCode: String? = null,
)

@Serializable
data class JfSegment(
    @SerialName("Type") val type: String = "",
    @SerialName("StartTicks") val startTicks: Long = 0,
    @SerialName("EndTicks") val endTicks: Long = 0,
) {
    val startMs get() = startTicks / JfItem.TICKS_PER_MS
    val endMs get() = endTicks / JfItem.TICKS_PER_MS
}

@Serializable
data class JfSegments(
    @SerialName("Items") val items: List<JfSegment> = emptyList(),
)
// KMK <--
