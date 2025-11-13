package com.example.clipflow_android

import android.content.Context
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.io.File

/**
 * ExoPlayer を使った動画再生マネージャー
 * ギャップレス再生をサポート
 */
class ExoPlayerManager(private val context: Context) {

    private var exoPlayer: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private var currentClips: List<VideoClip> = emptyList()

    companion object {
        private const val TAG = "ExoPlayerManager"
    }

    /**
     * プレイヤーを初期化
     */
    fun initialize(playerView: PlayerView) {
        this.playerView = playerView

        exoPlayer = ExoPlayer.Builder(context)
            .build()
            .apply {
                // ギャップレス再生の設定
                repeatMode = Player.REPEAT_MODE_ALL
                playWhenReady = true

                // PlayerView に接続
                this@ExoPlayerManager.playerView?.player = this

                Log.d(TAG, "ExoPlayer initialized")
            }
    }

    /**
     * クリップをロードしてギャップレス再生を開始
     */
    fun loadAndPlayClips(clips: List<VideoClip>) {
        if (clips.isEmpty()) {
            Log.w(TAG, "No clips to play")
            return
        }

        currentClips = clips

        exoPlayer?.let { player ->
            // 既存のメディアアイテムをクリア
            player.clearMediaItems()

            // すべてのクリップをプレイリストに追加
            clips.forEach { clip ->
                val file = File(clip.filePath)
                if (file.exists()) {
                    val mediaItem = MediaItem.fromUri(file.toURI().toString())
                    player.addMediaItem(mediaItem)
                    Log.d(TAG, "Added clip to playlist: ${clip.filePath}")
                } else {
                    Log.w(TAG, "Clip file not found: ${clip.filePath}")
                }
            }

            // 再生を準備して開始
            player.prepare()
            player.play()

            Log.d(TAG, "Started gapless playback with ${clips.size} clips")
        } ?: Log.e(TAG, "ExoPlayer not initialized")
    }

    /**
     * 単一クリップを再生
     */
    fun playSingleClip(clip: VideoClip) {
        loadAndPlayClips(listOf(clip))
    }

    /**
     * 再生を開始
     */
    fun play() {
        exoPlayer?.play()
        Log.d(TAG, "Playback started")
    }

    /**
     * 再生を一時停止
     */
    fun pause() {
        exoPlayer?.pause()
        Log.d(TAG, "Playback paused")
    }

    /**
     * 停止
     */
    fun stop() {
        exoPlayer?.stop()
        Log.d(TAG, "Playback stopped")
    }

    /**
     * 次のクリップへ
     */
    fun seekToNext() {
        exoPlayer?.seekToNextMediaItem()
        Log.d(TAG, "Seeking to next clip")
    }

    /**
     * 前のクリップへ
     */
    fun seekToPrevious() {
        exoPlayer?.seekToPreviousMediaItem()
        Log.d(TAG, "Seeking to previous clip")
    }

    /**
     * 特定のクリップへシーク
     */
    fun seekToClip(index: Int) {
        if (index in currentClips.indices) {
            exoPlayer?.seekTo(index, 0)
            Log.d(TAG, "Seeking to clip at index: $index")
        } else {
            Log.w(TAG, "Invalid clip index: $index")
        }
    }

    /**
     * 現在の再生状態を取得
     */
    fun isPlaying(): Boolean = exoPlayer?.isPlaying ?: false

    /**
     * 現在の再生位置を取得（ミリ秒）
     */
    fun getCurrentPosition(): Long = exoPlayer?.currentPosition ?: 0L

    /**
     * 現在のクリップインデックスを取得
     */
    fun getCurrentClipIndex(): Int = exoPlayer?.currentMediaItemIndex ?: 0

    /**
     * リスナーを追加
     */
    fun addListener(listener: Player.Listener) {
        exoPlayer?.addListener(listener)
    }

    /**
     * リスナーを削除
     */
    fun removeListener(listener: Player.Listener) {
        exoPlayer?.removeListener(listener)
    }

    /**
     * リソースを解放
     */
    fun release() {
        exoPlayer?.release()
        exoPlayer = null
        playerView?.player = null
        playerView = null
        Log.d(TAG, "ExoPlayer released")
    }
}
