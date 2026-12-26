package eu.kanade.tachiyomi.data.watch

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->

/**
 * Eggiku Watch: the one video player for the whole app. It lives outside any screen, so the video
 * keeps going when you shrink it to the mini player, move between tabs, or leave for picture-in-picture.
 */
@OptIn(UnstableApi::class)
object EggikuWatchPlayer {

    enum class Mode { HIDDEN, FULL, MINI }

    data class Now(
        val item: JfItem,
        val playSessionId: String?,
        val mediaSourceId: String,
        val transcoding: Boolean,
        val segments: List<JfSegment> = emptyList(),
        val next: JfItem? = null,
        val error: String? = null,
    ) {
        val intro: JfSegment? get() = segments.firstOrNull { it.type == "Intro" }
        val outro: JfSegment? get() = segments.firstOrNull { it.type == "Outro" }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val jellyfin: EggikuJellyfin by lazy { Injekt.get() }
    private val preferences: EggikuWatchPreferences by lazy { Injekt.get() }

    private val _mode = MutableStateFlow(Mode.HIDDEN)
    val mode: StateFlow<Mode> = _mode.asStateFlow()

    private val _now = MutableStateFlow<Now?>(null)
    val now: StateFlow<Now?> = _now.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    /** Set by the activity while it's shrunk to a picture-in-picture window */
    val inPictureInPicture = MutableStateFlow(false)

    var player: ExoPlayer? = null
        private set

    private var http: DefaultHttpDataSource.Factory? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var reportJob: Job? = null
    private var loadJob: Job? = null
    private var reportedStart = false

    fun player(context: Context): ExoPlayer {
        player?.let { return it }
        val app = context.applicationContext
        val factory = DefaultHttpDataSource.Factory().also { http = it }
            .setUserAgent("Eggiku")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)
        val created = ExoPlayer.Builder(app)
            .setMediaSourceFactory(DefaultMediaSourceFactory(app).setDataSourceFactory(factory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
        created.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    scope.launch { report(Report.PROGRESS) }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_READY -> if (!reportedStart) {
                            reportedStart = true
                            scope.launch { report(Report.START) }
                        }
                        Player.STATE_ENDED -> onEnded(app)
                        else -> Unit
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    logcat(LogPriority.ERROR, error) { "Eggiku Watch playback error" }
                    // The phone couldn't read the original file: have Eggflix repackage it and try once more
                    val current = _now.value
                    if (current != null && !current.transcoding && convertedFor != current.item.id) {
                        convertedFor = current.item.id
                        val at = created.currentPosition.takeIf { it > 0 }
                        play(app, current.item, startMs = at, convert = true)
                        return
                    }
                    _now.update { it?.copy(error = error.errorCodeName) }
                }
            },
        )
        player = created
        return created
    }

    /** The video that needed repackaging by Eggflix because the phone couldn't read the original file */
    private var convertedFor: String? = null

    /** Starts [item] (a movie or an episode). Resumes where you left off unless [fromStart]. */
    fun play(context: Context, item: JfItem, fromStart: Boolean = false, startMs: Long? = null, convert: Boolean = false) {
        if (!convert) convertedFor = null
        loadJob?.cancel()
        loadJob = scope.launch {
            _loading.value = true
            try {
                stopCurrent()
                val exo = player(context)
                // Give immediate feedback while the file check and server requests run.
                _now.value = Now(item, null, "", false)
                _mode.value = Mode.FULL
                http?.setDefaultRequestProperties(mapOf("Authorization" to jellyfin.authHeader()))
                val local = if (convert) null else EggikuWatchDownloads.localFile(context, item.id)
                if (local != null) {
                    playLocal(context, exo, item, local, fromStart, startMs)
                    return@launch
                }
                // Ask for the stream right away; only look the item up again if the card lacked the details
                // KMK -->
                // The remembered audio/subtitles, for when the PC converts the video (the phone picks its own otherwise)
                val known = item.mediaSources.firstOrNull()?.mediaStreams.orEmpty()
                val audioIndex = EggikuWatchStreams.pickAudio(known, preferences.audioLanguage().get())?.index
                val subtitleIndex = if (known.isEmpty()) {
                    null
                } else {
                    // Text subtitles only: asking for a picture-based one would make the PC burn it in
                    EggikuWatchStreams.pickSubtitle(known, preferences.subtitleChoice().get())
                        .let { stream ->
                            when {
                                stream == null -> -1
                                stream.isTextSubtitleStream -> stream.index
                                else -> null
                            }
                        }
                }
                // KMK <--
                val infoLater = async {
                    runCatching {
                        jellyfin.playbackInfo(
                            item.id,
                            preferences.maxBitrate().get(),
                            // KMK -->
                            audioStreamIndex = audioIndex,
                            subtitleStreamIndex = subtitleIndex,
                            // KMK <--
                            direct = !convert,
                        )
                    }
                }
                val full = if (item.userData != null && item.runTimeTicks != null) {
                    item
                } else {
                    runCatching { jellyfin.item(item.id) }.getOrDefault(item)
                }
                val info = infoLater.await().getOrThrow()
                val source = info.mediaSources.firstOrNull() ?: error(info.errorCode ?: "No playable file")
                val transcoding = (convert || !source.supportsDirectPlay) && source.transcodingUrl != null
                val url = if (transcoding) {
                    jellyfin.baseUrl + source.transcodingUrl
                } else {
                    jellyfin.directStreamUrl(full.id, source, info.playSessionId)
                }
                val subtitles = source.mediaStreams
                    .filter { it.type == "Subtitle" && it.deliveryMethod == "External" && it.deliveryUrl != null }
                    .mapNotNull { stream ->
                        val mime = when (stream.codec?.lowercase()) {
                            "srt", "subrip" -> MimeTypes.APPLICATION_SUBRIP
                            "ass", "ssa" -> MimeTypes.TEXT_SSA
                            "vtt", "webvtt" -> MimeTypes.TEXT_VTT
                            else -> null
                        } ?: return@mapNotNull null
                        MediaItem.SubtitleConfiguration.Builder(Uri.parse(jellyfin.baseUrl + stream.deliveryUrl))
                            .setMimeType(mime)
                            .setLanguage(stream.language)
                            .setLabel(stream.displayTitle ?: stream.title)
                            .setSelectionFlags(
                                (if (stream.isDefault) C.SELECTION_FLAG_DEFAULT else 0) or
                                    (if (stream.isForced) C.SELECTION_FLAG_FORCED else 0),
                            )
                            .build()
                    }
                val subtitle = when {
                    full.isEpisode -> listOfNotNull(full.seriesName, full.episodeTag).joinToString(" · ")
                    else -> full.productionYear?.toString()
                }
                val mediaItem = MediaItem.Builder()
                    .setMediaId(full.id)
                    .setUri(url)
                    .apply { if (transcoding) setMimeType(MimeTypes.APPLICATION_M3U8) }
                    .setSubtitleConfigurations(subtitles)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(full.name)
                            .setArtist(subtitle)
                            .setArtworkUri(jellyfin.wideUrl(full, 640)?.let(Uri::parse))
                            .build(),
                    )
                    .build()
                _now.value = Now(
                    item = full,
                    playSessionId = info.playSessionId,
                    mediaSourceId = source.id,
                    transcoding = transcoding,
                )
                reportedStart = false
                val start = when {
                    startMs != null -> startMs
                    fromStart -> 0L
                    // Within the last few minutes counts as watched; start over instead
                    full.runtimeMs > 0 && full.resumeMs > full.runtimeMs - 120_000 -> 0L
                    else -> full.resumeMs
                }
                // KMK -->
                applyStreamChoice(exo)
                // KMK <--
                exo.setMediaItem(mediaItem, start)
                exo.prepare()
                exo.playWhenReady = true
                connectSession(context)
                startReporting()
                // Optional metadata can arrive much later than the first frame.
                _loading.value = false
                // Intro spots and the next episode load after the video starts
                val segmentsLater = async { runCatching { jellyfin.segments(full.id) }.getOrDefault(emptyList()) }
                val next = if (full.isEpisode) runCatching { jellyfin.nextEpisode(full) }.getOrNull() else null
                val segments = segmentsLater.await()
                _now.update { it?.copy(segments = segments, next = next) }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                logcat(LogPriority.ERROR, e) { "Eggiku Watch couldn't start ${item.name}" }
                _now.value = Now(item, null, "", false, error = e.message ?: e.javaClass.simpleName)
            } finally {
                // A cancelled load must not clear its successor's indicator.
                if (isActive) _loading.value = false
            }
        }
    }

    private suspend fun playLocal(context: Context, exo: ExoPlayer, item: JfItem, file: java.io.File, fromStart: Boolean, startMs: Long?) {
        // Fresher watch spot from the server when there's a connection; the saved one otherwise
        val full = kotlinx.coroutines.withTimeoutOrNull(3_000) { runCatching { jellyfin.item(item.id) }.getOrNull() } ?: item
        currentCoroutineContext().ensureActive()
        val subtitle = when {
            full.isEpisode -> listOfNotNull(full.seriesName, full.episodeTag).joinToString(" · ")
            else -> full.productionYear?.toString()
        }
        val mediaItem = MediaItem.Builder()
            .setMediaId(full.id)
            .setUri(Uri.fromFile(file))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(full.name)
                    .setArtist(subtitle)
                    .build(),
            )
            .build()
        // The server still hears about progress when it can be reached
        _now.value = Now(item = full, playSessionId = null, mediaSourceId = full.id, transcoding = false)
        reportedStart = false
        val start = when {
            startMs != null -> startMs
            fromStart -> 0L
            full.runtimeMs > 0 && full.resumeMs > full.runtimeMs - 120_000 -> 0L
            else -> full.resumeMs
        }
        // KMK -->
        applyStreamChoice(exo)
        // KMK <--
        exo.setMediaItem(mediaItem, start)
        exo.prepare()
        exo.playWhenReady = true
        connectSession(context)
        startReporting()
        _loading.value = false
        val next = if (full.isEpisode) {
            kotlinx.coroutines.withTimeoutOrNull(3_000) { runCatching { jellyfin.nextEpisode(full) }.getOrNull() }
        } else {
            null
        }
        currentCoroutineContext().ensureActive()
        _now.update { it?.copy(next = next) }
    }

    // KMK -->
    /** Every video starts in the remembered audio language and subtitles (see EggikuWatchStreams) */
    private fun applyStreamChoice(exo: ExoPlayer) {
        val audio = preferences.audioLanguage().get()
        val subtitles = preferences.subtitleChoice().get()
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            // Picks made in the last video's track menu don't apply to this one
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setPreferredAudioLanguage(audio.ifEmpty { null })
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitles == EggikuWatchStreams.SUBTITLES_OFF)
            .setPreferredTextLanguage(subtitles.takeIf { it.isNotEmpty() && it != EggikuWatchStreams.SUBTITLES_OFF })
            .build()
    }
    // KMK <--

    /** Starts again at the same spot, e.g. after changing quality or tapping Try again */
    fun reload(context: Context) {
        val current = _now.value ?: return
        val position = player?.currentPosition ?: 0L
        // A video that only played once repackaged stays repackaged
        val convert = convertedFor == current.item.id
        play(context, current.item, startMs = position, convert = convert)
        if (convert) convertedFor = current.item.id
    }

    fun expand() {
        if (_now.value != null) _mode.value = Mode.FULL
    }

    fun minimize() {
        if (_now.value != null) _mode.value = Mode.MINI
    }

    fun togglePlay() {
        val exo = player ?: return
        if (exo.playbackState == Player.STATE_ENDED) {
            exo.seekTo(0)
            exo.play()
        } else {
            exo.playWhenReady = !exo.playWhenReady
        }
    }

    fun skipIntro() {
        val end = _now.value?.intro?.endMs ?: return
        player?.seekTo(end)
    }

    fun playNext(context: Context) {
        val next = _now.value?.next ?: return
        play(context, next, fromStart = true)
    }

    /** Stops the video and puts the player away; [then] runs once the spot is saved */
    fun close(then: (() -> Unit)? = null) {
        loadJob?.cancel()
        _loading.value = false
        // A new play request cancels this close before it can clear the new media.
        loadJob = scope.launch {
            // Pause right away so nothing keeps playing while the spot is sent to the server
            player?.pause()
            // Don't let a slow connection keep the app alive forever
            withTimeoutOrNull(4_000) { stopCurrent() }
            ensureActive()
            if (player?.mediaItemCount != 0) {
                player?.stop()
                player?.clearMediaItems()
            }
            _now.value = null
            _mode.value = Mode.HIDDEN
            controllerFuture?.let(MediaController::releaseFuture)
            controllerFuture = null
            then?.invoke()
        }
    }

    private fun onEnded(context: Context) {
        val current = _now.value ?: return
        // KMK -->
        noteIfFinished(current)
        // KMK <--
        if (current.next != null && preferences.autoPlayNext().get()) {
            play(context, current.next, fromStart = true)
        }
    }

    private suspend fun stopCurrent() {
        reportJob?.cancel()
        val current = _now.value
        if (current != null && current.mediaSourceId.isNotBlank()) {
            // KMK -->
            noteIfFinished(current)
            // KMK <--
            report(Report.STOPPED)
            current.playSessionId?.takeIf { current.transcoding }?.let { jellyfin.stopTranscoding(it) }
        }
        currentCoroutineContext().ensureActive()
        player?.stop()
        player?.clearMediaItems()
    }

    // KMK -->
    /** The server may be out of reach while a downloaded video plays, so finishing one is remembered here too */
    private fun noteIfFinished(current: Now) {
        // Only downloaded videos play without a session from the server
        if (current.playSessionId != null || current.mediaSourceId != current.item.id) return
        val exo = player ?: return
        if (exo.currentMediaItem?.mediaId != current.item.id) return
        val length = exo.duration.takeIf { it > 0 } ?: current.item.runtimeMs
        if (EggikuWatchSmartPlan.isFinished(exo.currentPosition, length)) {
            EggikuWatchSmartDownloads.noteFinished(current.item.id)
        }
    }
    // KMK <--

    private fun startReporting() {
        reportJob?.cancel()
        reportJob = scope.launch {
            while (isActive) {
                delay(10_000)
                val exo = player ?: continue
                if (exo.isPlaying) report(Report.PROGRESS)
                // Skip intros by themselves when that's turned on
                if (preferences.autoSkipIntro().get()) {
                    val intro = _now.value?.intro
                    if (intro != null && exo.currentPosition in intro.startMs until intro.endMs - 1_000) skipIntro()
                }
            }
        }
    }

    private enum class Report { START, PROGRESS, STOPPED }

    private suspend fun report(kind: Report) {
        val current = _now.value ?: return
        if (current.mediaSourceId.isBlank()) return
        val exo = player
        val body: JsonObject = buildJsonObject {
            put("ItemId", current.item.id)
            put("MediaSourceId", current.mediaSourceId)
            current.playSessionId?.let { put("PlaySessionId", it) }
            put("PositionTicks", (exo?.currentPosition ?: 0L) * JfItem.TICKS_PER_MS)
            put("IsPaused", exo?.isPlaying != true)
            put("CanSeek", true)
            put("PlayMethod", if (current.transcoding) "Transcode" else "DirectPlay")
        }
        when (kind) {
            Report.START -> jellyfin.reportStart(body)
            Report.PROGRESS -> jellyfin.reportProgress(body)
            Report.STOPPED -> jellyfin.reportStopped(body)
        }
    }

    /** Connects to [EggikuWatchService] so the video gets a media notification and keeps playing with the screen off */
    private fun connectSession(context: Context) {
        if (controllerFuture != null) return
        val app = context.applicationContext
        val token = SessionToken(app, ComponentName(app, EggikuWatchService::class.java))
        controllerFuture = MediaController.Builder(app, token).buildAsync()
    }
}
// KMK <--
