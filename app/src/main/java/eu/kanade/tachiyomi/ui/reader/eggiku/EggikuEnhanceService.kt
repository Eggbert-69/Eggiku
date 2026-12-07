package eu.kanade.tachiyomi.ui.reader.eggiku

import android.app.Service
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import java.io.File

// KMK -->
/**
 * Runs the AI upscaler in its own process (":eggiku_enhance"). If the GPU driver or the model ever
 * crashes, only this process dies; Eggiku keeps running and the page simply isn't enhanced.
 *
 * Each request names an input image file and an output file; the reply's arg2 is 0 when the
 * enhanced JPEG was written, or a negative error code.
 */
class EggikuEnhanceService : Service() {

    private val thread = HandlerThread("eggiku-enhance").apply { start() }
    private var engine = 0L
    private var engineGpu = false

    private val handler = object : Handler(thread.looper) {
        override fun handleMessage(msg: Message) {
            if (msg.what != MSG_ENHANCE) return
            val replyTo = msg.replyTo ?: return
            val code = try {
                enhance(msg.data)
            } catch (e: OutOfMemoryError) {
                ERROR_MEMORY
            } catch (e: Exception) {
                ERROR_OTHER
            }
            try {
                replyTo.send(Message.obtain(null, MSG_DONE, msg.arg1, code))
            } catch (_: RemoteException) {
                // The reader went away
            }
        }
    }

    private val messenger = Messenger(handler)

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    override fun onDestroy() {
        handler.post {
            if (engine != 0L) EggikuEnhanceNative.destroy(engine)
            engine = 0L
            thread.quitSafely()
        }
        super.onDestroy()
    }

    private fun enhance(data: Bundle): Int {
        if (!EggikuEnhanceNative.loaded) return ERROR_NO_LIBRARY
        val input = File(data.getString(KEY_INPUT) ?: return ERROR_OTHER)
        val output = File(data.getString(KEY_OUTPUT) ?: return ERROR_OTHER)
        val gpu = data.getBoolean(KEY_GPU, true)
        val quality = data.getInt(KEY_QUALITY, 95)

        if (engine == 0L || engineGpu != gpu) {
            if (engine != 0L) EggikuEnhanceNative.destroy(engine)
            engine = EggikuEnhanceNative.create(
                data.getString(KEY_PARAM) ?: return ERROR_OTHER,
                data.getString(KEY_MODEL) ?: return ERROR_OTHER,
                gpu,
                Runtime.getRuntime().availableProcessors().coerceIn(1, 4),
            )
            engineGpu = gpu
            if (engine == 0L) return ERROR_MODEL
        }

        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val decoded = BitmapFactory.decodeFile(input.absolutePath, options) ?: return ERROR_DECODE
        val source = if (decoded.config == Bitmap.Config.ARGB_8888) {
            decoded
        } else {
            decoded.copy(Bitmap.Config.ARGB_8888, false).also { decoded.recycle() }
        }
        var result: Bitmap? = null
        try {
            result = Bitmap.createBitmap(source.width * 2, source.height * 2, Bitmap.Config.ARGB_8888)
            val code = EggikuEnhanceNative.process(engine, source, result, 1f)
            if (code != 0) return code
            val tmp = File(output.parentFile, output.name + ".tmp")
            tmp.outputStream().buffered().use { result.compress(Bitmap.CompressFormat.JPEG, quality, it) }
            return if (tmp.renameTo(output)) 0 else ERROR_OTHER
        } finally {
            source.recycle()
            result?.recycle()
        }
    }

    companion object {
        const val MSG_ENHANCE = 1
        const val MSG_DONE = 2

        const val KEY_INPUT = "input"
        const val KEY_OUTPUT = "output"
        const val KEY_PARAM = "param"
        const val KEY_MODEL = "model"
        const val KEY_GPU = "gpu"
        const val KEY_QUALITY = "quality"

        const val ERROR_OTHER = -100
        const val ERROR_MEMORY = -101
        const val ERROR_DECODE = -102
        const val ERROR_MODEL = -103
        const val ERROR_NO_LIBRARY = -104

        /** The enhance process died while working (a crash in the GPU driver or model) */
        const val ERROR_CRASHED = -200
        const val ERROR_TIMEOUT = -201
    }
}
// KMK <--
