package com.zeno.assistant.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.zeno.assistant.core.audio.SpectralAnalyzer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** Foreground diagnostic capture only. No service, recording, storage, wake word or cloud access. */
class AudioCapture(private val context: Context, private val listener: Listener) {
    interface Listener {
        fun onStarted()
        fun onSpectrum(spectrum: SpectralAnalyzer.Spectrum)
        fun onStopped()
        fun onError(message: String)
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val running = AtomicBoolean(false)
    private val generation = AtomicInteger(0)
    private val samples = ShortArray(FRAME_SIZE)
    private val analyzer = SpectralAnalyzer(SAMPLE_RATE, FRAME_SIZE)
    @Volatile private var thread: Thread? = null

    val isRunning: Boolean get() = running.get()

    @Synchronized fun start() {
        if (running.get() || thread?.isAlive == true) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            listener.onError("Microphone permission is required.")
            return
        }
        val session = generation.incrementAndGet()
        running.set(true)
        thread = Thread({ capture(session) }, "zeno-mic-diagnostic").apply { priority = Thread.NORM_PRIORITY - 1; start() }
    }

    @Synchronized fun stop() {
        if (!running.getAndSet(false)) return
        thread?.interrupt()
    }

    private fun capture(session: Int) {
        if (!running.get() || generation.get() != session) return
        var record: AudioRecord? = null
        try {
            if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) throw SecurityException("Microphone permission was revoked.")
            val minimum = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (minimum <= 0) throw IllegalStateException("Microphone configuration is unavailable.")
            val buffer = maxOf(minimum, FRAME_SIZE * 4)
            record = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, buffer)
            if (record.state != AudioRecord.STATE_INITIALIZED) throw IllegalStateException("AudioRecord could not initialize.")
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) throw IllegalStateException("Microphone did not start.")
            analyzer.reset()
            mainHandler.post { if (running.get() && generation.get() == session) listener.onStarted() }
            while (running.get() && generation.get() == session) {
                val read = record.read(samples, 0, FRAME_SIZE, AudioRecord.READ_NON_BLOCKING)
                if (read > 0) {
                    val spectrum = analyzer.analyze(samples, read)
                    mainHandler.post { if (running.get() && generation.get() == session) listener.onSpectrum(spectrum) }
                } else if (read < 0) {
                    throw IllegalStateException("Microphone read failed ($read).")
                } else {
                    try { Thread.sleep(4) } catch (_: InterruptedException) { break }
                }
            }
        } catch (error: Exception) {
            if (running.get() && generation.get() == session) mainHandler.post { if (generation.get() == session) listener.onError(error.message ?: "Microphone capture failed.") }
        } finally {
            try { if (record?.recordingState == AudioRecord.RECORDSTATE_RECORDING) record.stop() } catch (_: Exception) { }
            try { record?.release() } catch (_: Exception) { }
            if (generation.get() == session) {
                running.set(false)
                mainHandler.post { if (generation.get() == session) listener.onStopped() }
            }
        }
    }

    companion object {
        const val SAMPLE_RATE = 16_000
        const val FRAME_SIZE = 512
    }
}
