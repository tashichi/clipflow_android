package com.example.clipflow_android.activities

import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.io.File

/**
 * PlayerActivity - 動画再生画面
 *
 * 機能:
 * - ExoPlayerを使用したセグメント再生
 * - ギャップレス再生
 * - プレイ/ポーズコントロール
 * - 録画画面に戻る
 */
class PlayerActivity : AppCompatActivity() {

    private lateinit var playerView: PlayerView
    private lateinit var statusText: TextView
    private lateinit var segmentInfoText: TextView
    private lateinit var playPauseButton: Button
    private lateinit var backButton: Button

    private var projectId: String = ""
    private var projectName: String = ""
    private var segmentPaths = mutableListOf<String>()

    private var exoPlayer: ExoPlayer? = null
    private var currentSegmentIndex = 0

    companion object {
        private const val TAG = "PlayerActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ダークテーマ設定
        setTheme(android.R.style.Theme_Material_NoActionBar)

        // プロジェクト情報を取得
        projectId = intent.getStringExtra("project_id") ?: ""
        projectName = intent.getStringExtra("project_name") ?: ""

        if (projectId.isEmpty()) {
            Toast.makeText(this, "プロジェクトIDが無効です", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        loadSegments()

        if (segmentPaths.isEmpty()) {
            Toast.makeText(this, "再生するセグメントがありません", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setupUI()
        initializePlayer()
    }

    override fun onDestroy() {
        super.onDestroy()
        releasePlayer()
    }

    override fun onPause() {
        super.onPause()
        exoPlayer?.pause()
    }

    private fun setupUI() {
        // PlayerView
        playerView = PlayerView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            useController = true
            controllerShowTimeoutMs = 5000
        }

        // ステータステキスト
        statusText = TextView(this).apply {
            text = "プロジェクト: $projectName"
            textSize = 18f
            setTextColor(android.graphics.Color.WHITE)
            setPadding(32, 32, 32, 16)
        }

        // セグメント情報
        segmentInfoText = TextView(this).apply {
            text = "セグメント: ${segmentPaths.size}個"
            textSize = 16f
            setTextColor(android.graphics.Color.WHITE)
            setPadding(32, 0, 32, 16)
        }

        // プレイ/ポーズボタン
        playPauseButton = Button(this).apply {
            text = "一時停止"
            textSize = 16f
            setOnClickListener { togglePlayPause() }
        }

        // 戻るボタン
        backButton = Button(this).apply {
            text = "録画画面に戻る"
            textSize = 16f
            setOnClickListener { finish() }
        }

        // コントロールレイアウト
        val controlLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(32, 16, 32, 32)
            addView(playPauseButton, LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                setMargins(0, 0, 16, 0)
            })
            addView(backButton, LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                setMargins(16, 0, 0, 0)
            })
        }

        // 情報レイアウト
        val infoLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            addView(statusText)
            addView(segmentInfoText)
        }

        // メインレイアウト
        val mainLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.BLACK)
            addView(infoLayout)
            addView(playerView, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ))
            addView(controlLayout)
        }

        setContentView(mainLayout)
    }

    private fun loadSegments() {
        val sharedPref = getSharedPreferences("clipflow_prefs", MODE_PRIVATE)
        val segmentCount = sharedPref.getInt("project_${projectId}_segment_count", 0)

        segmentPaths.clear()
        for (i in 0 until segmentCount) {
            val path = sharedPref.getString("project_${projectId}_segment_$i", "") ?: ""
            if (path.isNotEmpty() && File(path).exists()) {
                segmentPaths.add(path)
            }
        }

        Log.d(TAG, "読み込まれたセグメント: ${segmentPaths.size}個")
    }

    private fun initializePlayer() {
        // ExoPlayerインスタンスを作成
        exoPlayer = ExoPlayer.Builder(this).build().apply {
            // PlayerViewにプレイヤーを設定
            playerView.player = this

            // セグメントをMediaItemとして追加
            segmentPaths.forEach { path ->
                val mediaItem = MediaItem.fromUri("file://$path")
                addMediaItem(mediaItem)
                Log.d(TAG, "MediaItem追加: $path")
            }

            // リスナーを設定
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_READY -> {
                            Log.d(TAG, "プレイヤー準備完了")
                        }
                        Player.STATE_ENDED -> {
                            Log.d(TAG, "再生終了")
                            playPauseButton.text = "再生"
                        }
                        Player.STATE_BUFFERING -> {
                            Log.d(TAG, "バッファリング中...")
                        }
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    playPauseButton.text = if (isPlaying) "一時停止" else "再生"
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    currentSegmentIndex = currentMediaItemIndex
                    segmentInfoText.text = "再生中: ${currentSegmentIndex + 1}/${segmentPaths.size}"
                    Log.d(TAG, "セグメント遷移: $currentSegmentIndex")
                }
            })

            // 再生準備と開始
            prepare()
            playWhenReady = true
        }

        Toast.makeText(
            this,
            "ギャップレス再生: ${segmentPaths.size}セグメント",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun togglePlayPause() {
        exoPlayer?.let { player ->
            if (player.isPlaying) {
                player.pause()
            } else {
                player.play()
            }
        }
    }

    private fun releasePlayer() {
        exoPlayer?.let { player ->
            player.stop()
            player.release()
        }
        exoPlayer = null
    }
}
