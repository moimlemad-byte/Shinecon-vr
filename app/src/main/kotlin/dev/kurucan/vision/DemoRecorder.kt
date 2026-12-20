package dev.kurucan.vision

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.util.Log
import android.view.Surface

/**
 * Demo video: independent of the two eye views sent to the headset, writes a flat image without lens distortion
 * straight to MP4 using the phone's hardware encoder. Frames go from the GPU to the encoder without touching the CPU.
 * Used only on the GL thread. The file is written to the phone's Movies/Vision folder (visible in the gallery);
 * the app touches no other file and sends nothing anywhere.
 */
class DemoRecorder private constructor(
    private val context: android.content.Context,
    private val uri: android.net.Uri,
    private val fd: android.os.ParcelFileDescriptor,
    val name: String,
    private val codec: MediaCodec,
    private val input: Surface,
    private val muxer: MediaMuxer,
    private val surface: EGLSurface,
) {
    private var track = -1
    @Volatile private var muxing = false
    @Volatile private var stopping = false
    private var frames = 0
    /** Frames output by the encoder; if it falls too far behind, no new frame is submitted (rendering never waits). */
    @Volatile private var encoded = 0
    private var behindSince = 0L
    private val drainer = Thread(::drain, "demo-encoder").apply { start() }

    /** [draw] renders [WIDTH]x[HEIGHT] into the encoder surface; the window surface is restored afterwards. */
    fun frame(timeNs: Long, draw: () -> Unit): Boolean {
        // If the reader thread has stopped, the encoder would fill up and block rendering: don't write at all.
        if (!drainer.isAlive) return false
        if (frames - encoded > MAX_IN_FLIGHT) {
            val now = android.os.SystemClock.uptimeMillis()
            if (behindSince == 0L) behindSince = now
            // If the encoder hasn't progressed for 2 seconds it is stuck: give up recording.
            return now - behindSince < 2000
        }
        behindSince = 0L
        val display = EGL14.eglGetCurrentDisplay()
        val context = EGL14.eglGetCurrentContext()
        val drawSurface = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW)
        val readSurface = EGL14.eglGetCurrentSurface(EGL14.EGL_READ)
        if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return false
        try {
            draw()
            EGLExt.eglPresentationTimeANDROID(display, surface, timeNs)
            EGL14.eglSwapBuffers(display, surface)
            frames++
        } finally {
            EGL14.eglMakeCurrent(display, drawSurface, readSurface, context)
        }
        return true
    }

    /** Drains the encoder and closes the file; the file is only playable after this. */
    fun stop() {
        stopping = true
        runCatching { codec.signalEndOfInputStream() }
        drainer.join(3000)
        runCatching { codec.stop() }
        codec.release()
        if (muxing) runCatching { muxer.stop() }.onFailure { Log.w("Vision", "could not finalize demo", it) }
        runCatching { muxer.release() }
        runCatching { fd.close() }
        EGL14.eglDestroySurface(EGL14.eglGetCurrentDisplay(), surface)
        input.release()
        val resolver = context.contentResolver
        if (muxing) {
            // Writing finished: the file now shows up in the gallery.
            runCatching { resolver.update(uri, android.content.ContentValues().apply { put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) }
        } else runCatching { resolver.delete(uri, null, null) } // don't leave an empty entry behind
        Log.i("Vision", "demo: finished $frames frames -> $name")
    }

    private fun drain() {
        val info = MediaCodec.BufferInfo()
        var errors = 0
        try {
            while (true) {
                // On some phones a pending dequeue is occasionally cancelled; retry.
                val index = try {
                    codec.dequeueOutputBuffer(info, 20_000)
                } catch (e: IllegalStateException) {
                    if (stopping || ++errors > 200) throw e
                    Thread.sleep(5)
                    continue
                }
                when {
                    index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        track = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxing = true
                    }
                    index >= 0 -> {
                        val data = codec.getOutputBuffer(index)
                        if (data != null && muxing && info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                            data.position(info.offset)
                            data.limit(info.offset + info.size)
                            muxer.writeSampleData(track, data, info)
                            encoded++
                        }
                        codec.releaseOutputBuffer(index, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("Vision", "demo encoder", e)
        }
    }

    companion object {
        const val WIDTH = 1920
        const val HEIGHT = 1080
        const val FPS = 30
        private const val MAX_IN_FLIGHT = 3

        /** Called on the GL thread with a current GL context. Returns null on failure. */
        fun start(context: android.content.Context): DemoRecorder? {
            var codec: MediaCodec? = null
            var input: Surface? = null
            var uri: android.net.Uri? = null
            var fd: android.os.ParcelFileDescriptor? = null
            val resolver = context.contentResolver
            return try {
                val name = "vision-demo-" + java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date()) + ".mp4"
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, "Movies/Vision")
                    put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
                }
                uri = resolver.insert(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: error("could not create file")
                fd = resolver.openFileDescriptor(uri, "rw") ?: error("could not open file")
                val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, WIDTH, HEIGHT).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, 24_000_000)
                    setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                    // Emit frames immediately without buffering, so the "don't submit when behind" limit above isn't hit.
                    setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
                    if (android.os.Build.VERSION.SDK_INT >= 30) setInteger(MediaFormat.KEY_LATENCY, 1)
                }
                codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                input = codec.createInputSurface()
                codec.start()
                val display = EGL14.eglGetCurrentDisplay()
                val config = currentConfig(display) ?: error("EGL config not found")
                val surface = EGL14.eglCreateWindowSurface(display, config, input, intArrayOf(EGL14.EGL_NONE), 0)
                if (surface == null || surface == EGL14.EGL_NO_SURFACE) error("could not create encoder surface: ${EGL14.eglGetError()}")
                val muxer = MediaMuxer(fd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                Log.i("Vision", "demo: started Movies/Vision/$name")
                DemoRecorder(context.applicationContext, uri, fd, name, codec, input, muxer, surface)
            } catch (e: Exception) {
                Log.e("Vision", "could not start demo recording", e)
                runCatching { fd?.close() }
                uri?.let { u -> runCatching { resolver.delete(u, null, null) } }
                input?.release()
                runCatching { codec?.stop() }
                codec?.release()
                null
            }
        }

        /** EGL config of the current GL context; the encoder surface is created with the same config. */
        private fun currentConfig(display: android.opengl.EGLDisplay): EGLConfig? {
            val id = IntArray(1)
            EGL14.eglQueryContext(display, EGL14.eglGetCurrentContext(), EGL14.EGL_CONFIG_ID, id, 0)
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            EGL14.eglChooseConfig(display, intArrayOf(EGL14.EGL_CONFIG_ID, id[0], EGL14.EGL_NONE), 0, configs, 0, 1, count, 0)
            return if (count[0] > 0) configs[0] else null
        }
    }
}
