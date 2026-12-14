package eu.kanade.tachiyomi.data.watch

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import eu.kanade.tachiyomi.ui.main.MainActivity

// KMK -->

/**
 * Eggiku Watch: gives the video a media notification and lock-screen controls, and keeps it playing
 * while the app is in the background. Uses the same player as the screens, so nothing restarts.
 */
@OptIn(UnstableApi::class)
class EggikuWatchService : MediaSessionService() {

    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = EggikuWatchPlayer.player(this)
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaSession.Builder(this, player)
            .setId("eggiku_watch")
            .setSessionActivity(open)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Swiping the app away stops the video unless it's playing
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            EggikuWatchPlayer.close()
            stopSelf()
        }
    }

    override fun onDestroy() {
        // The player belongs to EggikuWatchPlayer and outlives the session
        session?.release()
        session = null
        super.onDestroy()
    }
}
// KMK <--
