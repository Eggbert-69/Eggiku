package eu.kanade.tachiyomi.data.watch

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.SystemClock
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
        // KMK -->
        /** Pictures for the timeline, once the server has answered */
        val previews: JfPreviews? = null,
        /** Playing from a file on this phone */
        val local: Boolean = false,
        // KMK <--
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

    /** Seconds until the next episode starts by itself, or null while nothing is counting down */
    private val _upNext = MutableStateFlow<Int?>(null)
    val upNext: StateFlow<Int?> = _upNext.asStateFlow()

    /** How fast the video plays. Back to normal once the player is closed. */
    private val _speed = MutableStateFlow(1f)
    val speed: StateFlow<Float> = _speed.asStateFlow()

    // KMK -->
    private var appContext: Context? = null

    /** The episode whose next one was already lined up for download */
    private var linedUpFor: String? = null
    // KMK <--

    private var http: DefaultHttpDataSource.Factory? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var reportJob: Job? = null
    private var loadJob: Job? = null
    private var reportedStart = false
    private var upNextJob: Job? = null
    private var closing = false

    /** The video whose intro was already skipped, so going back to watch it doesn't skip it again */
    private var introSkippedFor: String? = null

    fun player(context: Context): ExoPlayer {
        player?.let { return it }
        val app = context.applicationContext
        // KMK -->
        appContext = app
        // KMK <--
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
                    // Going back into a finished video means the next episode isn't wanted yet
                    if (playbackState != Player.STATE_ENDED) cancelUpNext()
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
        // Tapping what's already open brings it back instead of loading it again
        val open = _now.value
        if (!convert && !fromStart && startMs == null && open?.item?.id == item.id && open.error == null &&
            open.mediaSourceId.isNotBlank() && _mode.value != Mode.HIDDEN && !closing &&
            player?.playbackState.let { it == Player.STATE_READY || it == Player.STATE_BUFFERING }
        ) {
            player?.play()
            _mode.value = Mode.FULL
            return
        }
        if (!convert) convertedFor = null
        closing = false
        cancelUpNext()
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
                }.let {
                    // KMK -->
                    // Further along on this phone than the server knows, if the connection dropped last time
                    EggikuWatchSpots.applyTo(context, it)
                    // KMK <--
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
                // KMK -->
                val previewsLater = async { jellyfin.previews(full.id, source.id) }
                // KMK <--
                val next = if (full.isEpisode) runCatching { jellyfin.nextEpisode(full) }.getOrNull() else null
                val segments = segmentsLater.await()
                _now.update { it?.copy(segments = segments, next = next) }
                // KMK -->
                val previews = previewsLater.await()
                _now.update { it?.copy(previews = previews) }
                // KMK <--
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
        val fresh = kotlinx.coroutines.withTimeoutOrNull(3_000) { runCatching { jellyfin.item(item.id) }.getOrNull() }
        // KMK -->
        // Unless this phone got further while it had no connection
        val full = EggikuWatchSpots.applyTo(context, fresh ?: item)
        // KMK <--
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
        _now.value = Now(item = full, playSessionId = null, mediaSourceId = full.id, transcoding = false, /* KMK --> */ local = true /* KMK <-- */)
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
        // KMK -->
        if (fresh != null) {
            val previews = jellyfin.previews(full.id, full.id)
            currentCoroutineContext().ensureActive()
            _now.update { it?.copy(previews = previews) }
        }
        // KMK <--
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
        val current = _now.value ?: return
        val end = current.intro?.endMs ?: return
        introSkippedFor = current.item.id
        player?.seekTo(end)
    }

    fun setSpeed(speed: Float) {
        _speed.value = speed
        player?.setPlaybackSpeed(speed)
    }

    fun playNext(context: Context) {
        val next = _now.value?.next ?: return
        play(context, next, fromStart = true)
    }

    /** Stops the video and puts the player away; [then] runs once the spot is saved */
    fun close(then: (() -> Unit)? = null) {
        closing = true
        loadJob?.cancel()
        cancelUpNext()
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
            setSpeed(1f)
            introSkippedFor = null
            _now.value = null
            _mode.value = Mode.HIDDEN
            controllerFuture?.let(MediaController::releaseFuture)
            controllerFuture = null
            closing = false
            then?.invoke()
        }
    }

    private fun onEnded(context: Context) {
        val current = _now.value ?: return
        if (current.next == null || !preferences.autoPlayNext().get()) return
        // A short countdown, so there's time to stop it
        upNextJob?.cancel()
        upNextJob = scope.launch {
            for (left in UP_NEXT_SECONDS downTo 1) {
                _upNext.value = left
                delay(1_000)
            }
            _upNext.value = null
            playNext(context)
        }
    }

    /** Stay on this episode instead of starting the next one */
    fun cancelUpNext() {
        upNextJob?.cancel()
        upNextJob = null
        _upNext.value = null
    }

    private suspend fun stopCurrent() {
        reportJob?.cancel()
        val current = _now.value
        // KMK -->
        val watchedToTheEnd = current != null && current.local && player?.let(::isWatched) == true
        // KMK <--
        if (current != null && current.mediaSourceId.isNotBlank()) {
            report(Report.STOPPED)
            current.playSessionId?.takeIf { current.transcoding }?.let { jellyfin.stopTranscoding(it) }
        }
        currentCoroutineContext().ensureActive()
        player?.stop()
        player?.clearMediaItems()
        // KMK -->
        // Only now that the player has let go of the file
        val app = appContext
        if (current != null && watchedToTheEnd && app != null && current.item.isEpisode && preferences.removeWatchedDownloads().get()) {
            EggikuWatchDownloads.remove(app, current.item.id)
        }
        // KMK <--
    }

    // KMK -->
    private fun isWatched(exo: ExoPlayer): Boolean = exo.playbackState == Player.STATE_ENDED ||
        (exo.duration > 0 && exo.currentPosition >= exo.duration * 9 / 10)
    // KMK <--

    private fun startReporting() {
        reportJob?.cancel()
        reportJob = scope.launch {
            var reportedAt = SystemClock.elapsedRealtime()
            while (isActive) {
                val exo = player
                // Skip intros by themselves when that's turned on, right as they start
                val waiting = exo != null && exo.isPlaying && introAhead(exo)
                if (exo != null && waiting && exo.currentPosition >= (_now.value?.intro?.startMs ?: Long.MAX_VALUE)) skipIntro()
                // KMK -->
                val current = _now.value
                val app = appContext
                if (exo != null && app != null && current?.local == true && linedUpFor != current.item.id && isWatched(exo)) {
                    linedUpFor = current.item.id
                    EggikuWatchDownloads.onNearlyDone(app, current.item)
                }
                // KMK <--
                val now = SystemClock.elapsedRealtime()
                if (now - reportedAt >= REPORT_EVERY_MS) {
                    reportedAt = now
                    // On its own, so a slow answer never holds up the intro check
                    if (exo?.isPlaying == true) launch { report(Report.PROGRESS) }
                }
                delay(if (waiting) 400 else 2_000)
            }
        }
    }

    /** An intro that should be skipped is still coming up or playing */
    private fun introAhead(exo: ExoPlayer): Boolean {
        val current = _now.value ?: return false
        val intro = current.intro ?: return false
        return preferences.autoSkipIntro().get() && introSkippedFor != current.item.id &&
            exo.currentPosition < intro.endMs - 1_000
    }

    private const val UP_NEXT_SECONDS = 8
    private const val REPORT_EVERY_MS = 10_000L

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
        // KMK -->
        // Kept on the phone until the server has it, so losing the connection never loses your place
        val app = appContext
        val id = current.item.id
        if (kind != Report.START && app != null) {
            EggikuWatchSpots.save(app, id, exo?.currentPosition ?: 0L, exo?.duration ?: 0L)
        }
        val sent = when (kind) {
            Report.START -> jellyfin.reportStart(body)
            Report.PROGRESS -> jellyfin.reportProgress(body)
            Report.STOPPED -> jellyfin.reportStopped(body)
        }
        if (kind != Report.START && app != null && sent.isSuccess) EggikuWatchSpots.clear(app, id)
        // KMK <--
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
