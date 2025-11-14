package com.example.clipflow_android

import android.content.Context
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.io.File

/**
 * ExoPlayer を管理し、複数のビデオクリップをシームレスに再生するマネージャー
 */
class ExoPlayerManager(private val context: Context) {

    private var player: ExoPlayer? = null
    private var currentComposedFile: File? = null

    companion object {
        private const val TAG = "ExoPlayerManager"
        private const val TEMP_COMPOSED_FILE = "temp_composed_video.mp4"
    }

    /**
     * ExoPlayer インスタンスを初期化
     */
    fun initialize(): ExoPlayer {
        if (player == null) {
            player = ExoPlayer.Builder(context)
                .build()
                .apply {
                    // リピート再生を有効化（オプション）
                    repeatMode = Player.REPEAT_MODE_OFF
                    // 再生準備完了時に自動で再生開始
                    playWhenReady = true
                }
            Log.d(TAG, "ExoPlayer initialized")
        }
        return player!!
    }

    /**
     * 複数のビデオクリップをシームレスに再生
     *
     * MediaComposer を使って複数のビデオを1つに統合し、
     * 単一のファイルとして再生することで、継ぎ目のない再生を実現
     *
     * @param segments 再生するビデオクリップのリスト
     * @return 統合と再生の準備が成功したかどうか
     */
    fun playSegmentsSeamlessly(segments: List<VideoClip>): Boolean {
        if (segments.isEmpty()) {
            Log.w(TAG, "No segments to play")
            return false
        }

        Log.d(TAG, "Playing ${segments.size} segments seamlessly")

        // 既存の統合ファイルをクリーンアップ
        cleanupComposedFile()

        try {
            // 1. VideoComposer で複数のビデオを1つに統合
            val inputPaths = segments.map { it.filePath }
            val outputPath = File(context.cacheDir, TEMP_COMPOSED_FILE).absolutePath

            Log.d(TAG, "Composing videos into: $outputPath")

            val composer = VideoComposer(context)
            val success = composer.composeVideos(inputPaths, outputPath)

            if (!success) {
                Log.e(TAG, "Failed to compose videos")
                return false
            }

            currentComposedFile = File(outputPath)

            // 2. 統合されたビデオを ExoPlayer で再生
            val player = initialize()

            val mediaItem = MediaItem.fromUri(outputPath)
            player.setMediaItem(mediaItem)
            player.prepare()

            Log.d(TAG, "ExoPlayer prepared with composed video")

            return true

        } catch (e: Exception) {
            Log.e(TAG, "Error in playSegmentsSeamlessly", e)
            return false
        }
    }

    /**
     * PlayerView に ExoPlayer をバインド
     */
    fun bindToPlayerView(playerView: PlayerView) {
        playerView.player = player
        Log.d(TAG, "Player bound to PlayerView")
    }

    /**
     * 再生を開始
     */
    fun play() {
        player?.play()
    }

    /**
     * 再生を一時停止
     */
    fun pause() {
        player?.pause()
    }

    /**
     * 再生中かどうか
     */
    fun isPlaying(): Boolean {
        return player?.isPlaying ?: false
    }

    /**
     * 現在の再生位置（ミリ秒）
     */
    fun getCurrentPosition(): Long {
        return player?.currentPosition ?: 0
    }

    /**
     * 総再生時間（ミリ秒）
     */
    fun getDuration(): Long {
        return player?.duration ?: 0
    }

    /**
     * 指定位置にシーク
     */
    fun seekTo(positionMs: Long) {
        player?.seekTo(positionMs)
    }

    /**
     * リスナーを追加
     */
    fun addListener(listener: Player.Listener) {
        player?.addListener(listener)
    }

    /**
     * リスナーを削除
     */
    fun removeListener(listener: Player.Listener) {
        player?.removeListener(listener)
    }

    /**
     * 統合されたファイルをクリーンアップ
     */
    private fun cleanupComposedFile() {
        currentComposedFile?.let { file ->
            if (file.exists()) {
                file.delete()
                Log.d(TAG, "Cleaned up composed file: ${file.absolutePath}")
            }
        }
        currentComposedFile = null
    }

    /**
     * リソースを解放
     */
    fun release() {
        player?.release()
        player = null
        cleanupComposedFile()
        Log.d(TAG, "ExoPlayerManager released")
    }
}
