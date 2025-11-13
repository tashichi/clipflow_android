package com.example.clipflow_android

import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class PlayerActivity : AppCompatActivity() {

    private var player: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private var playPauseButton: ImageButton? = null

    companion object {
        const val EXTRA_SEGMENT_PATHS = "segment_paths"
        const val EXTRA_PROJECT_NAME = "project_name"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // レイアウトを動的に作成
        setupLayout()

        // セグメントパスを取得
        val segmentPaths = intent.getStringArrayListExtra(EXTRA_SEGMENT_PATHS) ?: emptyList()
        val projectName = intent.getStringExtra(EXTRA_PROJECT_NAME) ?: "ClipFlow"

        // タイトルを設定
        title = projectName

        // プレイヤーを初期化
        initializePlayer(segmentPaths)
    }

    private fun setupLayout() {
        // PlayerViewを作成
        playerView = PlayerView(this).apply {
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
            useController = true
        }

        setContentView(playerView)
    }

    private fun initializePlayer(segmentPaths: List<String>) {
        // ExoPlayerインスタンスを作成
        player = ExoPlayer.Builder(this).build().also { exoPlayer ->
            playerView?.player = exoPlayer

            // MediaItemsを作成（各セグメントのdurationMsを1000msに設定）
            val mediaItems = segmentPaths.mapIndexed { index, path ->
                MediaItem.Builder()
                    .setUri(path)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle("Segment ${index + 1}")
                            // durationMsを1000msに設定
                            .setExtras(Bundle().apply {
                                putLong("durationMs", 1000)
                            })
                            .build()
                    )
                    .build()
            }

            // MediaItemsを設定
            exoPlayer.setMediaItems(mediaItems)

            // ループ再生を有効化
            exoPlayer.repeatMode = Player.REPEAT_MODE_ALL

            // プレイヤーを準備
            exoPlayer.prepare()

            // 自動再生開始
            exoPlayer.playWhenReady = true

            // プレイヤーイベントリスナー
            exoPlayer.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_READY -> {
                            println("PlayerActivity: Ready to play")
                        }
                        Player.STATE_ENDED -> {
                            println("PlayerActivity: Playback ended")
                        }
                        Player.STATE_BUFFERING -> {
                            println("PlayerActivity: Buffering")
                        }
                    }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    val index = exoPlayer.currentMediaItemIndex
                    println("PlayerActivity: Transitioned to segment $index")
                }
            })
        }
    }

    override fun onStop() {
        super.onStop()
        playerView?.player = null
        player?.release()
        player = null
    }

    override fun onDestroy() {
        super.onDestroy()
        playerView?.player = null
        player?.release()
        player = null
    }
}
