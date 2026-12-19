package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.example.R

/** Short in-app cues and the supplied Arabic voice prompts. */
enum class AppSoundCue(val resourceId: Int) {
    WELCOME(R.raw.sfx_welcome),
    ORDER_PLACED(R.raw.sfx_order_placed),
    ORDER_CANCELLED(R.raw.sfx_cancel_order),
    DRIVER_ARRIVED(R.raw.sfx_driver_arrived),
    NEW_RIDE_REQUEST(R.raw.sfx_new_ride),
    RIDE_ASSIGNED(R.raw.sfx_ride_assigned)
}

object AppSoundPlayer {
    private var activePlayer: MediaPlayer? = null

    @Synchronized
    fun play(context: Context, cue: AppSoundCue, onCompleted: () -> Unit = {}) {
        activePlayer?.runCatching { stop() }
        activePlayer?.release()
        activePlayer = null

        val player = runCatching {
            MediaPlayer.create(context.applicationContext, cue.resourceId)
        }.getOrNull() ?: run {
            onCompleted()
            return
        }
        activePlayer = player
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        player.setOnCompletionListener { finished ->
            releaseIfActive(finished)
            onCompleted()
        }
        player.setOnErrorListener { failed, _, _ ->
            releaseIfActive(failed)
            onCompleted()
            true
        }
        runCatching { player.start() }.onFailure { releaseIfActive(player) }
    }

    @Synchronized
    private fun releaseIfActive(player: MediaPlayer) {
        if (activePlayer === player) activePlayer = null
        runCatching { player.release() }
    }

    @Synchronized
    fun release() {
        activePlayer?.runCatching { stop() }
        activePlayer?.release()
        activePlayer = null
    }
}
