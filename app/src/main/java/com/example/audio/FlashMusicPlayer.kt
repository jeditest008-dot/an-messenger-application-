package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri

object FlashMusicPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var currentSongId: String? = null

    @Synchronized
    fun play(context: Context, song: FlashSong) {
        if (currentSongId == song.id && mediaPlayer != null) return
        stop()

        val appContext = context.applicationContext
        val player = MediaPlayer()
        currentSongId = song.id
        mediaPlayer = player

        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            val rawResId = song.rawResId
            val localUri = song.localUriString
            when {
                rawResId != null -> {
                    val afd = appContext.resources.openRawResourceFd(rawResId)
                    try {
                        player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    } finally {
                        runCatching { afd.close() }
                    }
                }
                !localUri.isNullOrBlank() -> {
                    player.setDataSource(appContext, Uri.parse(localUri))
                }
                else -> {
                    stop()
                    return
                }
            }
            player.isLooping = true
            player.setVolume(0.85f, 0.85f)
            player.setOnPreparedListener { prepared ->
                synchronized(FlashMusicPlayer) {
                    if (mediaPlayer === prepared && currentSongId == song.id) {
                        runCatching { prepared.start() }
                    } else {
                        runCatching { prepared.release() }
                    }
                }
            }
            player.setOnErrorListener { failed, _, _ ->
                synchronized(FlashMusicPlayer) {
                    if (mediaPlayer === failed) {
                        mediaPlayer = null
                        currentSongId = null
                    }
                    runCatching { failed.release() }
                }
                true
            }
            player.prepareAsync()
        } catch (_: Throwable) {
            stop()
        }
    }

    @Synchronized
    fun stop() {
        currentSongId = null
        val player = mediaPlayer
        mediaPlayer = null
        if (player != null) {
            runCatching {
                if (player.isPlaying) {
                    player.stop()
                }
            }
            runCatching { player.release() }
        }
    }
}
