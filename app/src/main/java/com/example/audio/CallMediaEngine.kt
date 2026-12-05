package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.util.Base64
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

object CallMediaEngine {
    private const val SAMPLE_RATE = 8000
    private const val CHUNK_SAMPLES = 7200 // 900 ms per voice chunk
    private const val FRAME_SAMPLES = 320  // 40 ms VU metering window

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var ringtoneJob: Job? = null
    private var incomingRingtone: Ringtone? = null
    private var captureJob: Job? = null
    private var playbackTrack: AudioTrack? = null
    private var lastPlayedRemoteSeq: Long = -1L
    private var activeCallId: String? = null

    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    fun setSpeakerphone(context: Context, enabled: Boolean) {
        runCatching {
            val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = enabled
        }
    }

    fun startRingingTone(context: Context, isIncoming: Boolean) {
        stopRingingTone()
        val appContext = context.applicationContext
        if (isIncoming) {
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                val ringtone = RingtoneManager.getRingtone(appContext, uri)
                incomingRingtone = ringtone
                ringtone?.play()
            }
        } else {
            ringtoneJob = scope.launch {
                var toneGen: ToneGenerator? = null
                try {
                    toneGen = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 55)
                    while (isActive) {
                        toneGen.startTone(ToneGenerator.TONE_SUP_RINGTONE, 1200)
                        delay(2800L)
                    }
                } catch (_: Throwable) {
                } finally {
                    runCatching { toneGen?.stopTone() }
                    runCatching { toneGen?.release() }
                }
            }
        }
    }

    fun stopRingingTone() {
        ringtoneJob?.cancel()
        ringtoneJob = null
        val ring = incomingRingtone
        incomingRingtone = null
        if (ring != null) {
            runCatching { ring.stop() }
        }
    }

    @SuppressLint("MissingPermission")
    fun startMicCapture(
        context: Context,
        callId: String,
        onAudioChunk: (String) -> Unit,
    ) {
        val appContext = context.applicationContext
        val hasPerm = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) {
            stopMicCapture()
            return
        }
        if (captureJob?.isActive == true && activeCallId == callId) return
        stopMicCapture()
        activeCallId = callId

        captureJob = scope.launch {
            var recorder: AudioRecord? = null
            try {
                val minBuf = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    return@launch
                }
                recorder.startRecording()

                val frameBuf = ShortArray(FRAME_SAMPLES)
                val ulawChunk = ByteArray(CHUNK_SAMPLES)
                var chunkOffset = 0

                while (isActive) {
                    val read = recorder.read(frameBuf, 0, frameBuf.size)
                    if (read <= 0) {
                        delay(20L)
                        continue
                    }

                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val s = frameBuf[i]
                        sumSq += s.toDouble() * s.toDouble()
                        ulawChunk[chunkOffset++] = linearToUlaw(s)
                        if (chunkOffset >= CHUNK_SAMPLES) {
                            val encoded = Base64.encodeToString(ulawChunk, Base64.NO_WRAP)
                            onAudioChunk(encoded)
                            chunkOffset = 0
                        }
                    }
                    val rms = sqrt(sumSq / read.coerceAtLeast(1))
                    _micLevel.value = (rms / 7500.0).toFloat().coerceIn(0f, 1f)
                }
            } catch (_: Throwable) {
                // Gracefully degrade when microphone hardware is unavailable
            } finally {
                _micLevel.value = 0f
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
            }
        }
    }

    fun stopMicCapture() {
        captureJob?.cancel()
        captureJob = null
        _micLevel.value = 0f
    }

    @Synchronized
    fun playRemoteAudioChunk(callId: String, seq: Long, base64: String?) {
        if (seq <= 0L || base64.isNullOrBlank()) return
        if (activeCallId == callId && seq <= lastPlayedRemoteSeq) return
        if (activeCallId != callId) {
            lastPlayedRemoteSeq = -1L
            activeCallId = callId
        }
        lastPlayedRemoteSeq = seq

        scope.launch {
            runCatching {
                val ulawBytes = Base64.decode(base64, Base64.DEFAULT)
                if (ulawBytes.isEmpty()) return@runCatching
                val pcm = ShortArray(ulawBytes.size) { i -> ulawToLinear(ulawBytes[i]) }
                val track = ensurePlaybackTrack() ?: return@runCatching
                track.write(pcm, 0, pcm.size)
            }
        }
    }

    @Synchronized
    private fun ensurePlaybackTrack(): AudioTrack? {
        playbackTrack?.let { if (it.state == AudioTrack.STATE_INITIALIZED) return it }
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 3)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        return if (track.state == AudioTrack.STATE_INITIALIZED) {
            track.play()
            playbackTrack = track
            track
        } else {
            runCatching { track.release() }
            null
        }
    }

    @Synchronized
    fun stopAll(context: Context? = null) {
        stopRingingTone()
        stopMicCapture()
        lastPlayedRemoteSeq = -1L
        activeCallId = null
        val track = playbackTrack
        playbackTrack = null
        if (track != null) {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
        if (context != null) {
            runCatching {
                val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                if (am != null) {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = false
                    am.mode = AudioManager.MODE_NORMAL
                }
            }
        }
    }

    private fun linearToUlaw(sample: Short): Byte {
        var pcm = sample.toInt()
        val sign = if (pcm < 0) {
            pcm = -pcm
            0x80
        } else {
            0x00
        }
        if (pcm > 32635) pcm = 32635
        pcm += 0x84
        var exponent = 7
        var expMask = 0x4000
        while (exponent > 0 && (pcm and expMask) == 0) {
            exponent--
            expMask = expMask shr 1
        }
        val mantissa = (pcm shr (exponent + 3)) and 0x0F
        return (sign or (exponent shl 4) or mantissa).inv().toByte()
    }

    private fun ulawToLinear(ulawByte: Byte): Short {
        val ulaw = ulawByte.toInt().inv() and 0xFF
        val sign = ulaw and 0x80
        val exponent = (ulaw shr 4) and 0x07
        val mantissa = ulaw and 0x0F
        var sample = ((mantissa shl 3) + 0x84) shl exponent
        sample -= 0x84
        val signed = if (sign != 0) -sample else sample
        return signed.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
}
