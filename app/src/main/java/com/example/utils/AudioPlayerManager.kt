package com.example.utils

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong

/**
 * 🎵 AudioPlayerManager
 * مشغل صوتيات احترافي غير محجوب (Async) لإدارة تشغيل الرسائل الصوتية الحقيقية مع متابعة التقدم لحظياً
 */
object AudioPlayerManager {

    private const val TAG = "AudioPlayerManager"

    private var mediaPlayer: MediaPlayer? = null
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var prepareJob: Job? = null
    private var progressJob: Job? = null
    private val playbackSessionCounter = AtomicLong(0L)
    @Volatile
    private var isPrepared = false

    private val _currentPlayingId = MutableStateFlow<String?>(null)
    val currentPlayingId: StateFlow<String?> = _currentPlayingId.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playbackProgress = MutableStateFlow(0f)
    val playbackProgress: StateFlow<Float> = _playbackProgress.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private var appCacheDir: File? = null

    var onAudioFinished: ((completedMessageId: String) -> Unit)? = null

    private sealed interface PreparedSource {
        data class FilePath(val path: String) : PreparedSource
        data class RemoteUrl(val url: String) : PreparedSource
        data class ContentUri(val uri: Uri) : PreparedSource
    }

    fun play(messageId: String, audioSource: String, context: Context) {
        val appCtx = context.applicationContext
        appCacheDir = appCtx.cacheDir

        if (_currentPlayingId.value == messageId && _isPlaying.value) {
            pause()
            return
        }

        stop()

        if (audioSource.isBlank()) {
            com.example.utils.SafeLog.error(TAG, "Cannot play audio: source is blank")
            return
        }

        val sessionId = playbackSessionCounter.incrementAndGet()
        _currentPlayingId.value = messageId
        _isPlaying.value = false
        _playbackProgress.value = 0f

        prepareJob = scope.launch {
            try {
                val preparedSource = withContext(Dispatchers.IO) {
                    resolvePreparedSource(audioSource, sessionId, appCtx.cacheDir)
                }

                if (!isActive || playbackSessionCounter.get() != sessionId) return@launch

                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    when (preparedSource) {
                        is PreparedSource.FilePath -> setDataSource(preparedSource.path)
                        is PreparedSource.RemoteUrl -> setDataSource(preparedSource.url)
                        is PreparedSource.ContentUri -> setDataSource(appCtx, preparedSource.uri)
                    }
                    setOnPreparedListener { mp ->
                        if (playbackSessionCounter.get() != sessionId) {
                            runCatching { mp.release() }
                            return@setOnPreparedListener
                        }
                        isPrepared = true
                        applySpeedToPlayer(mp, _playbackSpeed.value)
                        mp.start()
                        _isPlaying.value = true
                        startProgressTicker()
                    }
                    setOnCompletionListener {
                        if (playbackSessionCounter.get() != sessionId) return@setOnCompletionListener
                        val finishedId = _currentPlayingId.value
                        stop()
                        if (finishedId != null) {
                            onAudioFinished?.invoke(finishedId)
                        }
                    }
                    setOnErrorListener { _, what, extra ->
                        if (playbackSessionCounter.get() != sessionId) return@setOnErrorListener true
                        com.example.utils.SafeLog.error(TAG, "MediaPlayer error: what=$what, extra=$extra")
                        stop()
                        true
                    }
                }

                mediaPlayer = player
                player.prepareAsync()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (playbackSessionCounter.get() == sessionId) {
                    com.example.utils.SafeLog.error(TAG, "Failed to start audio playback: ${e.message}", e)
                    stop()
                }
            }
        }
    }

    private fun resolvePreparedSource(audioSource: String, sessionId: Long, cacheDir: File): PreparedSource {
        return if (audioSource.startsWith("data:audio") || isLikelyBase64(audioSource)) {
            val base64Data = if (audioSource.contains(",")) {
                audioSource.substringAfter(",")
            } else {
                audioSource
            }
            val decodedBytes = Base64.decode(base64Data, Base64.DEFAULT)
            val tempFile = File(cacheDir, "temp_voice_play_${sessionId}.m4a")
            FileOutputStream(tempFile).use { it.write(decodedBytes) }
            PreparedSource.FilePath(tempFile.absolutePath)
        } else if (audioSource.startsWith("http://", ignoreCase = true) || audioSource.startsWith("https://", ignoreCase = true)) {
            val safeUrl = if (audioSource.startsWith("http://", ignoreCase = true)) {
                "https://" + audioSource.substring(7)
            } else {
                audioSource
            }
            PreparedSource.RemoteUrl(safeUrl)
        } else if (audioSource.startsWith("content://") || audioSource.startsWith("file://")) {
            PreparedSource.ContentUri(Uri.parse(audioSource))
        } else {
            val localFile = File(audioSource)
            if (localFile.exists()) {
                PreparedSource.FilePath(localFile.absolutePath)
            } else {
                val decodedBytes = Base64.decode(audioSource, Base64.DEFAULT)
                val tempFile = File(cacheDir, "temp_voice_play_${sessionId}.m4a")
                FileOutputStream(tempFile).use { it.write(decodedBytes) }
                PreparedSource.FilePath(tempFile.absolutePath)
            }
        }
    }

    private fun isLikelyBase64(str: String): Boolean {
        return str.length > 50 && !str.contains("/") && !str.contains(" ")
    }

    fun pause() {
        try {
            if (isPrepared && mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
                _isPlaying.value = false
            }
        } catch (e: Exception) {
            com.example.utils.SafeLog.error(TAG, "Error pausing audio: ${e.message}")
        }
        progressJob?.cancel()
    }

    fun resume() {
        try {
            if (isPrepared && mediaPlayer != null && !_isPlaying.value) {
                mediaPlayer?.start()
                _isPlaying.value = true
                startProgressTicker()
            }
        } catch (e: Exception) {
            com.example.utils.SafeLog.error(TAG, "Error resuming audio: ${e.message}")
        }
    }

    fun cyclePlaybackSpeed(): Float {
        val next = when (_playbackSpeed.value) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        _playbackSpeed.value = next
        if (isPrepared) {
            mediaPlayer?.let { applySpeedToPlayer(it, next) }
        }
        return next
    }

    private fun applySpeedToPlayer(player: MediaPlayer, speed: Float) {
        try {
            val params = player.playbackParams
            params.speed = speed
            player.playbackParams = params
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn(TAG, "Unable to set playback speed: ${e.message}")
        }
    }

    fun stop() {
        playbackSessionCounter.incrementAndGet()
        prepareJob?.cancel()
        prepareJob = null
        progressJob?.cancel()
        progressJob = null
        val wasPrepared = isPrepared
        isPrepared = false

        val playerToRelease = mediaPlayer
        mediaPlayer = null
        _currentPlayingId.value = null
        _isPlaying.value = false
        _playbackProgress.value = 0f

        try {
            if (wasPrepared) {
                runCatching { playerToRelease?.stop() }
            }
            playerToRelease?.release()
        } catch (e: Exception) {
            com.example.utils.SafeLog.error(TAG, "Error releasing MediaPlayer: ${e.message}")
        } finally {
            val cacheDir = appCacheDir
            if (cacheDir != null) {
                scope.launch(Dispatchers.IO) {
                    try {
                        cacheDir.listFiles()?.forEach { file ->
                            if (file.name.startsWith("temp_voice_") && file.exists()) {
                                file.delete()
                            }
                        }
                    } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("AudioPlayerManager", ignoredErr) }
                }
            }
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (_isPlaying.value && mediaPlayer != null && isPrepared) {
                try {
                    val current = mediaPlayer?.currentPosition ?: 0
                    val total = mediaPlayer?.duration ?: 1
                    if (total > 0) {
                        _playbackProgress.value = (current.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    }
                } catch (e: Exception) {
                    break
                }
                delay(100)
            }
        }
    }

    fun release() {
        stop()
    }
}
