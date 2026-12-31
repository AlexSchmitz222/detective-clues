// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** A party-horn style pop and a rising little fanfare, synthesised here (no sound file, no licence to track). */
object CelebrationSound {
    private const val RATE = 22050

    private val samples: ShortArray by lazy {
        val out = FloatArray((RATE * 1.1f).toInt())
        val random = Random(7)
        // The pop: a short burst of noise that dies away at once.
        for (i in 0 until (RATE * 0.12f).toInt()) out[i] += (random.nextFloat() * 2f - 1f) * exp(-i / (RATE * 0.02f)) * 0.7f
        // The horn: C5 E5 G5 C6, the last note longer than the others.
        for ((pitch, start) in listOf(523.25f to 0.0f, 659.25f to 0.11f, 783.99f to 0.22f, 1046.5f to 0.33f)) {
            val from = (start * RATE).toInt()
            val last = pitch > 1000f
            for (i in 0 until minOf(((if (last) 0.7f else 0.22f) * RATE).toInt(), out.size - from)) {
                val t = i.toFloat() / RATE
                val envelope = minOf(1f, i / (RATE * 0.01f)) * exp(-t * if (last) 3.5f else 9f)
                val tone = sin(2 * PI * pitch * t).toFloat() + 0.35f * sin(4 * PI * pitch * t).toFloat()
                out[from + i] += tone * envelope * 0.3f
            }
        }
        ShortArray(out.size) { (out[it].coerceIn(-1f, 1f) * Short.MAX_VALUE * 0.6f).toInt().toShort() }
    }

    /** Plays the sound once, unless the phone is silent or on vibrate. */
    fun play(context: Context) {
        if (context.getSystemService(AudioManager::class.java).ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        // Without a sound the end of the game is still a good one.
        runCatching {
            val track = AudioTrack.Builder()
                // The media stream, so that the volume keys of the phone change it.
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(samples.size * 2).build()
            track.write(samples, 0, samples.size)
            track.play()
            Handler(Looper.getMainLooper()).postDelayed({ track.release() }, samples.size * 1000L / RATE + 500)
        }.onFailure { CrashLog.note("celebration sound", it) }
    }
}
