// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import io.github.alexschmitz222.detective.core.Fanfare

/** Plays the [Fanfare]. */
object CelebrationSound {
    private val samples: ShortArray by lazy { Fanfare.samples().let { sound -> ShortArray(sound.size) { (sound[it] * Short.MAX_VALUE).toInt().toShort() } } }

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
                    AudioFormat.Builder().setSampleRate(Fanfare.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(samples.size * 2).build()
            track.write(samples, 0, samples.size)
            track.play()
            Handler(Looper.getMainLooper()).postDelayed({ track.release() }, samples.size * 1000L / Fanfare.RATE + 500)
        }.onFailure { CrashLog.note("celebration sound", it) }
    }
}
