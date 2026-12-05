package com.example.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.RawRes
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

data class FlashSong(
    val id: String,
    val title: String,
    val artist: String,
    val genre: String,
    val durationLabel: String,
    val bpm: Int,
    @RawRes val rawResId: Int? = null,
    val localUriString: String? = null,
)

object FlashMusicCatalog {
    val songs: List<FlashSong> = listOf(
        FlashSong(
            id = "neon_pulse",
            title = "Neon Pulse",
            artist = "DJ Nova",
            genre = "Synthwave",
            durationLabel = "0:12",
            bpm = 118,
            rawResId = R.raw.neon_pulse,
        ),
        FlashSong(
            id = "golden_hour",
            title = "Golden Hour",
            artist = "Lumi",
            genre = "Chill Lo-Fi",
            durationLabel = "0:14",
            bpm = 88,
            rawResId = R.raw.golden_hour,
        ),
        FlashSong(
            id = "midnight_drive",
            title = "Midnight Drive",
            artist = "Kairo",
            genre = "Pop Beat",
            durationLabel = "0:12",
            bpm = 112,
            rawResId = R.raw.midnight_drive,
        ),
        FlashSong(
            id = "electric_sky",
            title = "Electric Sky",
            artist = "AriaVibe",
            genre = "Dance",
            durationLabel = "0:12",
            bpm = 126,
            rawResId = R.raw.electric_sky,
        ),
        FlashSong(
            id = "velvet_rain",
            title = "Velvet Rain",
            artist = "Melo",
            genre = "R&B Chill",
            durationLabel = "0:14",
            bpm = 92,
            rawResId = R.raw.velvet_rain,
        ),
        FlashSong(
            id = "sunset_breeze",
            title = "Sunset Breeze",
            artist = "Solara",
            genre = "Tropical",
            durationLabel = "0:13",
            bpm = 104,
            rawResId = R.raw.sunset_breeze,
        ),
        FlashSong(
            id = "starlight_echo",
            title = "Starlight Echo",
            artist = "Vesper",
            genre = "Ambient",
            durationLabel = "0:14",
            bpm = 82,
            rawResId = R.raw.starlight_echo,
        ),
        FlashSong(
            id = "flash_hype",
            title = "Flash Hype",
            artist = "24K Beats",
            genre = "Trap Bounce",
            durationLabel = "0:11",
            bpm = 134,
            rawResId = R.raw.flash_hype,
        ),
    )

    private val _customSongs = MutableStateFlow<List<FlashSong>>(emptyList())
    val customSongs: StateFlow<List<FlashSong>> = _customSongs.asStateFlow()

    val genres: List<String> = listOf("All") + songs.map { it.genre }.distinct()

    fun findById(id: String?): FlashSong? {
        if (id.isNullOrBlank()) return null
        return _customSongs.value.firstOrNull { it.id == id }
            ?: songs.firstOrNull { it.id == id }
    }

    fun registerDeviceSong(context: Context, uri: Uri): FlashSong {
        val resolver = context.contentResolver
        var fileName: String? = null
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) fileName = cursor.getString(idx)
                }
            }
        }

        var metaTitle: String? = null
        var metaArtist: String? = null
        var durationMs: Long = 0L
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: Throwable) {
        } finally {
            runCatching { retriever.release() }
        }

        val cleanTitle = metaTitle?.trim()?.takeIf { it.isNotBlank() }
            ?: fileName?.substringBeforeLast('.')?.trim()?.takeIf { it.isNotBlank() }
            ?: "Device Track"
        val cleanArtist = metaArtist?.trim()?.takeIf { it.isNotBlank() } ?: "My Device"
        val durationSec = (durationMs / 1000L).coerceAtLeast(0L)
        val durationLabel = if (durationSec > 0L) {
            "%d:%02d".format(durationSec / 60L, durationSec % 60L)
        } else {
            "Audio"
        }

        val uriStr = uri.toString()
        val id = "device_${abs(uriStr.hashCode())}"
        val song = FlashSong(
            id = id,
            title = cleanTitle.take(60),
            artist = cleanArtist.take(50),
            genre = "My Device",
            durationLabel = durationLabel,
            bpm = 110,
            rawResId = null,
            localUriString = uriStr,
        )
        val current = _customSongs.value.filterNot { it.id == id }
        _customSongs.value = listOf(song) + current
        return song
    }
}
