package com.rudyscoggins.intervaltimer.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.rudyscoggins.intervaltimer.R
import com.rudyscoggins.intervaltimer.engine.AudioCue
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

class AudioCuePlayer(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val soundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(audioAttributes)
        .build()

    private val focusRequest: AudioFocusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(audioAttributes)
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener { }
            .build()

    private val abandonFocusRunnable = Runnable {
        audioManager.abandonAudioFocusRequest(focusRequest)
    }

    private val loadedIds = mutableSetOf<Int>()

    private val halfwayId: Int
    private val halfwayBroId: Int
    private val nextExerciseId: Int
    private val nextExerciseBroId: Int
    private val beepId: Int
    private val tickId: Int
    private val dingId: Int

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedIds.add(sampleId)
            }
        }

        halfwayId = soundPool.load(context, R.raw.halfway, 1)
        halfwayBroId = soundPool.load(context, R.raw.halfway_bro, 1)
        nextExerciseId = soundPool.load(context, R.raw.next_exercise, 1)
        nextExerciseBroId = soundPool.load(context, R.raw.next_exercise_bro, 1)

        val tonesDir = File(context.cacheDir, "tones").apply { mkdirs() }
        beepId = soundPool.load(
            ensureToneWav(File(tonesDir, "beep.wav"), frequencyHz = 880.0, durationMs = 500, peakGain = 0.5).absolutePath,
            1
        )
        tickId = soundPool.load(
            ensureToneWav(File(tonesDir, "tick.wav"), frequencyHz = 440.0, durationMs = 100, peakGain = 0.25).absolutePath,
            1
        )
        dingId = soundPool.load(
            ensureToneWav(File(tonesDir, "ding.wav"), frequencyHz = 1320.0, durationMs = 800, peakGain = 0.35).absolutePath,
            1
        )
    }

    fun play(cue: AudioCue, broMode: Boolean) {
        val sampleId: Int
        val duckMs: Long
        var vibrate = false

        when (cue) {
            AudioCue.BEEP -> {
                sampleId = beepId
                duckMs = 600L
                vibrate = true
            }
            AudioCue.TICK -> {
                sampleId = tickId
                duckMs = 0L
            }
            AudioCue.HALFWAY -> {
                if (broMode) {
                    val isBro = Random.nextFloat() < 0.3f
                    sampleId = if (isBro) halfwayBroId else halfwayId
                    duckMs = 1800L
                } else {
                    sampleId = dingId
                    duckMs = 900L
                }
            }
            AudioCue.NEXT_EXERCISE -> {
                if (broMode) {
                    val isBro = Random.nextFloat() < 0.3f
                    sampleId = if (isBro) nextExerciseBroId else nextExerciseId
                    duckMs = 2000L
                } else {
                    sampleId = dingId
                    duckMs = 900L
                }
                vibrate = true
            }
        }

        if (duckMs > 0L) {
            requestDuckingFocus(duckMs)
        }
        soundPool.play(sampleId, 1.0f, 1.0f, 1, 0, 1.0f)

        if (vibrate) {
            triggerTransitionVibration()
        }
    }

    fun release() {
        mainHandler.removeCallbacks(abandonFocusRunnable)
        audioManager.abandonAudioFocusRequest(focusRequest)
        soundPool.release()
    }

    private fun requestDuckingFocus(durationMs: Long) {
        mainHandler.removeCallbacks(abandonFocusRunnable)
        audioManager.requestAudioFocus(focusRequest)
        mainHandler.postDelayed(abandonFocusRunnable, durationMs)
    }

    private fun triggerTransitionVibration() {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() == true) {
            vibrator.vibrate(VibrationEffect.createOneShot(120L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun ensureToneWav(
        target: File,
        frequencyHz: Double,
        durationMs: Int,
        peakGain: Double
    ): File {
        if (target.exists() && target.length() > 44L) return target

        val sampleRate = 44100
        val numSamples = (sampleRate * durationMs) / 1000
        val attackSamples = (sampleRate * 0.01).toInt().coerceAtLeast(1)
        val pcmBytes = ByteBuffer.allocate(numSamples * 2).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val env = if (i < attackSamples) {
                i.toDouble() / attackSamples
            } else {
                val decayProgress = (i - attackSamples).toDouble() / (numSamples - attackSamples).coerceAtLeast(1)
                0.01.pow(decayProgress)
            }
            val sample = sin(2.0 * PI * frequencyHz * t) * peakGain * env
            val intSample = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcmBytes.putShort(intSample.toShort())
        }

        val data = pcmBytes.array()
        val wavStream = ByteArrayOutputStream(44 + data.size)
        fun writeAscii(s: String) = wavStream.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) = wavStream.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array())
        fun writeShortLE(v: Short) = wavStream.write(ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(v).array())

        writeAscii("RIFF")
        writeIntLE(36 + data.size)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeIntLE(16) // PCM chunk size
        writeShortLE(1) // AudioFormat PCM
        writeShortLE(1) // Mono
        writeIntLE(sampleRate)
        writeIntLE(sampleRate * 2) // ByteRate
        writeShortLE(2) // BlockAlign
        writeShortLE(16) // BitsPerSample
        writeAscii("data")
        writeIntLE(data.size)
        wavStream.write(data)

        FileOutputStream(target).use { out ->
            out.write(wavStream.toByteArray())
        }
        return target
    }
}
