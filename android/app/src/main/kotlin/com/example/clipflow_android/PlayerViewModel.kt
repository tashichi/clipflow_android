package com.example.clipflow_android

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class PlayerViewModel : ViewModel() {

    // ExoPlayerインスタンス
    private var exoPlayer: ExoPlayer? = null

    // 状態管理
    private val _playerState = MutableStateFlow<PlayerState>(PlayerState.IDLE)
    val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    private val _playbackInfo = MutableStateFlow(PlaybackInfo())
    val playbackInfo: StateFlow<PlaybackInfo> = _playbackInfo.asStateFlow()

    private val _compositionInfo = MutableStateFlow(CompositionInfo())
    val compositionInfo: StateFlow<CompositionInfo> = _compositionInfo.asStateFlow()

    private val _error = MutableStateFlow<PlayerError?>(null)
    val error: StateFlow<PlayerError?> = _error.asStateFlow()

    // プログレス監視Job
    private var progressUpdateJob: Job? = null

    /**
     * ExoPlayerを初期化
     */
    fun initializePlayer(context: Context) {
        if (exoPlayer != null) {
            return
        }

        try {
            exoPlayer = ExoPlayer.Builder(context).build().apply {
                // プレーヤーイベントリスナーを追加
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        updatePlayerState(playbackState)
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        updatePlaybackInfo()
                        if (isPlaying) {
                            startProgressUpdates()
                        } else {
                            stopProgressUpdates()
                        }
                    }

                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        _error.value = PlayerError(
                            code = ErrorCode.PLAYBACK_ERROR,
                            message = error.message ?: "Unknown playback error",
                            cause = error
                        )
                        _playerState.value = PlayerState.ERROR
                    }
                })

                // 再生が終了したら最初に戻る
                repeatMode = Player.REPEAT_MODE_OFF
            }

            _playerState.value = PlayerState.IDLE
        } catch (e: Exception) {
            _error.value = PlayerError(
                code = ErrorCode.PLAYER_INITIALIZATION,
                message = "Failed to initialize player: ${e.message}",
                cause = e
            )
            _playerState.value = PlayerState.ERROR
        }
    }

    /**
     * コンポジションを作成して再生準備
     */
    fun createComposition(context: Context, segments: List<VideoSegment>) {
        viewModelScope.launch {
            try {
                _playerState.value = PlayerState.LOADING

                // セグメントの検証
                if (segments.isEmpty()) {
                    throw IllegalArgumentException("Segments list is empty")
                }

                val invalidSegments = segments.filter { !it.isValid() }
                if (invalidSegments.isNotEmpty()) {
                    throw IllegalArgumentException("Invalid segments found: ${invalidSegments.size}")
                }

                // VideoComposerを使用してコンポジションを作成
                val outputDir = File(context.cacheDir, "compositions")
                outputDir.mkdirs()
                val outputPath = File(outputDir, "composition_${System.currentTimeMillis()}.mp4").absolutePath

                val composer = VideoComposer(context)
                val inputPaths = segments.map { it.filePath }

                val success = composer.composeVideos(inputPaths, outputPath)

                if (!success) {
                    throw Exception("Failed to compose videos")
                }

                // コンポジション情報を更新
                val totalDurationUs = calculateTotalDuration(segments)
                _compositionInfo.value = CompositionInfo(
                    segments = segments,
                    totalDurationUs = totalDurationUs,
                    outputPath = outputPath
                )

                // ExoPlayerに読み込み
                loadVideoInPlayer(outputPath)

                _playerState.value = PlayerState.READY

            } catch (e: Exception) {
                _error.value = PlayerError(
                    code = ErrorCode.COMPOSITION_FAILED,
                    message = "Failed to create composition: ${e.message}",
                    cause = e
                )
                _playerState.value = PlayerState.ERROR
            }
        }
    }

    /**
     * 動画をプレーヤーに読み込む
     */
    private fun loadVideoInPlayer(filePath: String) {
        val player = exoPlayer ?: throw IllegalStateException("Player not initialized")

        val mediaItem = MediaItem.fromUri(Uri.fromFile(File(filePath)))
        player.setMediaItem(mediaItem)
        player.prepare()

        updatePlaybackInfo()
    }

    /**
     * 再生/一時停止をトグル
     */
    fun togglePlayPause() {
        val player = exoPlayer ?: return

        if (player.isPlaying) {
            pause()
        } else {
            play()
        }
    }

    /**
     * 再生開始
     */
    fun play() {
        val player = exoPlayer ?: return
        player.play()
        _playerState.value = PlayerState.PLAYING
    }

    /**
     * 一時停止
     */
    fun pause() {
        val player = exoPlayer ?: return
        player.pause()
        _playerState.value = PlayerState.PAUSED
    }

    /**
     * シーク（ミリ秒単位）
     */
    fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        player.seekTo(positionMs)
        updatePlaybackInfo()
    }

    /**
     * 相対シーク（秒単位）
     */
    fun seekRelative(deltaSeconds: Int) {
        val player = exoPlayer ?: return
        val currentPos = player.currentPosition
        val newPos = (currentPos + deltaSeconds * 1000).coerceIn(0, player.duration)
        seekTo(newPos)
    }

    /**
     * 次のセグメントへ
     */
    fun nextSegment() {
        val currentSegment = _playbackInfo.value.currentSegmentIndex
        val totalSegments = _compositionInfo.value.segments.size

        if (currentSegment < totalSegments - 1) {
            // 次のセグメントの開始位置を計算
            val segments = _compositionInfo.value.segments
            val nextSegmentStartUs = segments.take(currentSegment + 1).sumOf { it.getDurationUs() }
            seekTo(nextSegmentStartUs / 1000)
        }
    }

    /**
     * 前のセグメントへ
     */
    fun previousSegment() {
        val currentSegment = _playbackInfo.value.currentSegmentIndex

        if (currentSegment > 0) {
            // 前のセグメントの開始位置を計算
            val segments = _compositionInfo.value.segments
            val prevSegmentStartUs = segments.take(currentSegment - 1).sumOf { it.getDurationUs() }
            seekTo(prevSegmentStartUs / 1000)
        } else {
            // 最初のセグメントなら先頭に戻る
            seekTo(0)
        }
    }

    /**
     * プレーヤー状態の更新
     */
    private fun updatePlayerState(playbackState: Int) {
        _playerState.value = when (playbackState) {
            Player.STATE_IDLE -> PlayerState.IDLE
            Player.STATE_BUFFERING -> PlayerState.BUFFERING
            Player.STATE_READY -> if (exoPlayer?.isPlaying == true) PlayerState.PLAYING else PlayerState.READY
            Player.STATE_ENDED -> PlayerState.PAUSED
            else -> PlayerState.IDLE
        }
    }

    /**
     * 再生情報の更新
     */
    private fun updatePlaybackInfo() {
        val player = exoPlayer ?: return

        val currentPositionMs = player.currentPosition
        val durationMs = if (player.duration > 0) player.duration else 0L
        val bufferedPercentage = player.bufferedPercentage
        val currentSegmentIndex = getCurrentSegmentIndex(currentPositionMs)

        _playbackInfo.value = PlaybackInfo(
            currentPositionMs = currentPositionMs,
            durationMs = durationMs,
            currentSegmentIndex = currentSegmentIndex,
            totalSegments = _compositionInfo.value.segments.size,
            isPlaying = player.isPlaying,
            bufferedPercentage = bufferedPercentage
        )
    }

    /**
     * 現在のセグメントインデックスを計算
     */
    private fun getCurrentSegmentIndex(currentPositionMs: Long): Int {
        val segments = _compositionInfo.value.segments
        if (segments.isEmpty()) return 0

        var accumulatedTimeUs = 0L
        val currentPositionUs = currentPositionMs * 1000

        for ((index, segment) in segments.withIndex()) {
            val segmentDuration = segment.getDurationUs()
            if (segmentDuration < 0) continue

            accumulatedTimeUs += segmentDuration
            if (currentPositionUs < accumulatedTimeUs) {
                return index
            }
        }

        return segments.size - 1
    }

    /**
     * 総再生時間を計算（マイクロ秒）
     */
    private fun calculateTotalDuration(segments: List<VideoSegment>): Long {
        return segments.sumOf { it.getDurationUs() }
    }

    /**
     * プログレス更新を開始
     */
    private fun startProgressUpdates() {
        stopProgressUpdates()
        progressUpdateJob = viewModelScope.launch {
            while (isActive) {
                updatePlaybackInfo()
                delay(100) // 100msごとに更新
            }
        }
    }

    /**
     * プログレス更新を停止
     */
    private fun stopProgressUpdates() {
        progressUpdateJob?.cancel()
        progressUpdateJob = null
    }

    /**
     * ExoPlayerインスタンスを取得（UI用）
     */
    fun getExoPlayer(): ExoPlayer? = exoPlayer

    /**
     * リソースのクリーンアップ
     */
    override fun onCleared() {
        super.onCleared()
        stopProgressUpdates()
        exoPlayer?.release()
        exoPlayer = null

        // コンポジションファイルの削除
        _compositionInfo.value.outputPath.let { path ->
            if (path.isNotEmpty()) {
                File(path).delete()
            }
        }
    }

    /**
     * エラーをクリア
     */
    fun clearError() {
        _error.value = null
    }
}
