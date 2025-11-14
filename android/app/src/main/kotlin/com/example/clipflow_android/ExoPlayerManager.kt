package com.example.clipflow_android

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class ExoPlayerManager(private val context: Context) {

    private var player: ExoPlayer? = null

    /**
     * 複数のビデオセグメントをシームレスに再生
     * MediaComposer で統合された動画、または個別セグメントを受け取る
     */
    fun playSegmentsSeamlessly(videoPath: String, playerView: PlayerView) {
        // 既存のプレイヤーをリリース
        releasePlayer()

        // ExoPlayer を作成
        player = ExoPlayer.Builder(context)
            .build()
            .also { exoPlayer ->
                // PlayerView に紐付け
                playerView.player = exoPlayer

                // MediaItem を作成
                val mediaItem = MediaItem.fromUri(Uri.parse(videoPath))

                // メディアアイテムをセット
                exoPlayer.setMediaItem(mediaItem)

                // ループ再生を有効化（シームレスなループ）
                exoPlayer.repeatMode = Player.REPEAT_MODE_ONE

                // 再生準備
                exoPlayer.prepare()

                // 自動再生開始
                exoPlayer.playWhenReady = true

                println("ExoPlayerManager: Playing video: $videoPath")
            }
    }

    /**
     * 複数のビデオセグメントを個別に再生（ConcatenatingMediaSource の代替）
     * MediaComposer で事前統合することを推奨
     */
    fun playMultipleSegments(segmentPaths: List<String>, playerView: PlayerView) {
        // 既存のプレイヤーをリリース
        releasePlayer()

        if (segmentPaths.isEmpty()) {
            println("ExoPlayerManager: No segments to play")
            return
        }

        // ExoPlayer を作成
        player = ExoPlayer.Builder(context)
            .build()
            .also { exoPlayer ->
                // PlayerView に紐付け
                playerView.player = exoPlayer

                // 各セグメントを MediaItem に変換
                val mediaItems = segmentPaths.map { path ->
                    MediaItem.fromUri(Uri.parse(path))
                }

                // すべてのメディアアイテムをセット
                exoPlayer.setMediaItems(mediaItems)

                // 全セグメントをループ再生
                exoPlayer.repeatMode = Player.REPEAT_MODE_ALL

                // 再生準備
                exoPlayer.prepare()

                // 自動再生開始
                exoPlayer.playWhenReady = true

                println("ExoPlayerManager: Playing ${segmentPaths.size} segments seamlessly")
            }
    }

    /**
     * 再生/一時停止を切り替え
     */
    fun togglePlayPause() {
        player?.let {
            if (it.isPlaying) {
                it.pause()
            } else {
                it.play()
            }
        }
    }

    /**
     * 再生中かどうか
     */
    fun isPlaying(): Boolean {
        return player?.isPlaying ?: false
    }

    /**
     * プレイヤーをリリース
     */
    fun releasePlayer() {
        player?.release()
        player = null
        println("ExoPlayerManager: Player released")
    }
}
