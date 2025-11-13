package com.example.clipflow_android

import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView

/**
 * 動画再生画面
 * ギャップレス再生をサポート
 */
class PlayerActivityNative : AppCompatActivity() {

    private lateinit var exoPlayerManager: ExoPlayerManager
    private lateinit var prefsManager: SharedPreferencesManager

    private lateinit var playerView: PlayerView
    private lateinit var playPauseButton: Button
    private lateinit var previousButton: Button
    private lateinit var nextButton: Button
    private lateinit var backButton: Button
    private lateinit var statusText: TextView

    private var clips: List<VideoClip> = emptyList()

    companion object {
        private const val TAG = "PlayerActivityNative"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player_native)

        // マネージャーを初期化
        exoPlayerManager = ExoPlayerManager(this)
        prefsManager = SharedPreferencesManager(this)

        // ビューを初期化
        initViews()

        // クリップをロード
        loadClips()

        // プレイヤーを初期化
        initPlayer()
    }

    private fun initViews() {
        playerView = findViewById(R.id.playerView)
        playPauseButton = findViewById(R.id.playPauseButton)
        previousButton = findViewById(R.id.previousButton)
        nextButton = findViewById(R.id.nextButton)
        backButton = findViewById(R.id.backButton)
        statusText = findViewById(R.id.statusText)

        playPauseButton.setOnClickListener {
            togglePlayPause()
        }

        previousButton.setOnClickListener {
            exoPlayerManager.seekToPrevious()
        }

        nextButton.setOnClickListener {
            exoPlayerManager.seekToNext()
        }

        backButton.setOnClickListener {
            finish()
        }
    }

    private fun loadClips() {
        val project = prefsManager.currentProject
        if (project != null) {
            clips = project.clips
            Log.d(TAG, "Loaded ${clips.size} clips")
            statusText.text = "Clips: ${clips.size}"
        } else {
            Log.w(TAG, "No current project found")
            statusText.text = "No clips"
            Toast.makeText(this, "No clips to play", Toast.LENGTH_SHORT).show()
        }
    }

    private fun initPlayer() {
        // PlayerView を設定
        exoPlayerManager.initialize(playerView)

        // リスナーを追加
        exoPlayerManager.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updatePlayPauseButton(isPlaying)
            }

            override fun onMediaItemTransition(
                mediaItem: androidx.media3.common.MediaItem?,
                reason: Int
            ) {
                val currentIndex = exoPlayerManager.getCurrentClipIndex()
                Log.d(TAG, "Playing clip ${currentIndex + 1} of ${clips.size}")
                statusText.text = "Clip ${currentIndex + 1}/${clips.size}"
            }
        })

        // クリップをロードして再生開始
        if (clips.isNotEmpty()) {
            exoPlayerManager.loadAndPlayClips(clips)
            Log.d(TAG, "Started gapless playback with ${clips.size} clips")
        } else {
            statusText.text = "No clips to play"
        }
    }

    private fun togglePlayPause() {
        if (exoPlayerManager.isPlaying()) {
            exoPlayerManager.pause()
        } else {
            exoPlayerManager.play()
        }
    }

    private fun updatePlayPauseButton(isPlaying: Boolean) {
        playPauseButton.text = if (isPlaying) "PAUSE" else "PLAY"
    }

    override fun onStop() {
        super.onStop()
        exoPlayerManager.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        exoPlayerManager.release()
    }
}
