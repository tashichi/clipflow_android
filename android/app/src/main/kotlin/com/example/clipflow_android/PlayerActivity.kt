package com.example.clipflow_android

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView

/**
 * 複数のビデオクリップをシームレスに再生するアクティビティ
 *
 * 使用例:
 * ```
 * val intent = Intent(context, PlayerActivity::class.java).apply {
 *     putStringArrayListExtra(EXTRA_VIDEO_PATHS, arrayListOf("/path/to/video1.mp4", "/path/to/video2.mp4"))
 * }
 * context.startActivity(intent)
 * ```
 */
class PlayerActivity : AppCompatActivity() {

    private lateinit var playerView: PlayerView
    private var playerManager: ExoPlayerManager? = null

    companion object {
        private const val TAG = "PlayerActivity"
        const val EXTRA_VIDEO_PATHS = "extra_video_paths"

        /**
         * PlayerActivity を起動するための Intent を作成
         */
        fun createIntent(context: Context, videoPaths: List<String>): Intent {
            return Intent(context, PlayerActivity::class.java).apply {
                putStringArrayListExtra(EXTRA_VIDEO_PATHS, ArrayList(videoPaths))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)

        Log.d(TAG, "PlayerActivity created")

        // PlayerView を取得
        playerView = findViewById(R.id.player_view)

        // ExoPlayerManager を初期化
        playerManager = ExoPlayerManager(applicationContext)

        // Intent から動画パスのリストを取得
        val videoPaths = intent.getStringArrayListExtra(EXTRA_VIDEO_PATHS)

        if (videoPaths.isNullOrEmpty()) {
            Log.e(TAG, "No video paths provided")
            Toast.makeText(this, "再生する動画がありません", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        Log.d(TAG, "Received ${videoPaths.size} video paths")

        // VideoClip のリストに変換
        val segments = videoPaths.map { VideoClip(it) }

        // ExoPlayerManager を使ってシームレス再生
        val success = playerManager?.playSegmentsSeamlessly(segments) ?: false

        if (success) {
            // PlayerView にバインド
            playerManager?.bindToPlayerView(playerView)

            // 再生イベントリスナーを追加
            playerManager?.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_READY -> {
                            Log.d(TAG, "Playback ready")
                        }
                        Player.STATE_ENDED -> {
                            Log.d(TAG, "Playback ended")
                        }
                        Player.STATE_BUFFERING -> {
                            Log.d(TAG, "Buffering...")
                        }
                        Player.STATE_IDLE -> {
                            Log.d(TAG, "Player idle")
                        }
                    }
                }

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    Log.e(TAG, "Playback error: ${error.message}", error)
                    Toast.makeText(
                        this@PlayerActivity,
                        "再生エラー: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            })

            Log.d(TAG, "Seamless playback started")
        } else {
            Log.e(TAG, "Failed to start seamless playback")
            Toast.makeText(this, "動画の再生準備に失敗しました", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onStart() {
        super.onStart()
        // Android 7.0 (API level 24) 以降では、onStart でプレーヤーを初期化することが推奨
        Log.d(TAG, "onStart")
    }

    override fun onResume() {
        super.onResume()
        // 再生を再開
        playerManager?.play()
        Log.d(TAG, "onResume - playback resumed")
    }

    override fun onPause() {
        super.onPause()
        // 再生を一時停止
        playerManager?.pause()
        Log.d(TAG, "onPause - playback paused")
    }

    override fun onStop() {
        super.onStop()
        Log.d(TAG, "onStop")
    }

    override fun onDestroy() {
        super.onDestroy()
        // リソースを解放
        playerView.player = null
        playerManager?.release()
        playerManager = null
        Log.d(TAG, "onDestroy - resources released")
    }
}
