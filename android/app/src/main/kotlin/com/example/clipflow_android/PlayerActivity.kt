package com.example.clipflow_android

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.io.File

class PlayerActivity : AppCompatActivity() {

    private var exoPlayer: ExoPlayer? = null
    private var playerView: PlayerView? = null

    companion object {
        private const val TAG = "PlayerActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // PlayerViewをプログラムで作成
        playerView = PlayerView(this).apply {
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
            setShowNextButton(false)
            setShowPreviousButton(false)
        }
        setContentView(playerView)

        // テスト用のビデオクリップを作成して統合
        testMergeAndPlay()
    }

    private fun testMergeAndPlay() {
        Thread {
            try {
                // テスト用のビデオファイルを検索
                val videoDir = File(filesDir, "videos")
                if (!videoDir.exists()) {
                    runOnUiThread {
                        Toast.makeText(this, "ビデオディレクトリが見つかりません", Toast.LENGTH_LONG).show()
                    }
                    return@Thread
                }

                val videoFiles = videoDir.listFiles { file ->
                    file.extension.lowercase() == "mp4" && !file.name.contains("merged")
                }?.sortedBy { it.lastModified() }

                if (videoFiles.isNullOrEmpty()) {
                    runOnUiThread {
                        Toast.makeText(this, "ビデオファイルが見つかりません", Toast.LENGTH_LONG).show()
                    }
                    return@Thread
                }

                Log.d(TAG, "Found ${videoFiles.size} video files")

                // VideoClipリストを作成
                val segments = videoFiles.map { file ->
                    VideoClip(filePath = file.absolutePath)
                }

                // ビデオを統合
                val composer = VideoComposer(applicationContext)
                val mergedVideoPath = composer.mergeSegmentsIntoSingleVideo(segments)

                if (mergedVideoPath != null) {
                    Log.d(TAG, "Merged video path: $mergedVideoPath")
                    runOnUiThread {
                        playVideo(mergedVideoPath)
                    }
                } else {
                    runOnUiThread {
                        Toast.makeText(this, "ビデオの統合に失敗しました", Toast.LENGTH_LONG).show()
                    }
                }

            } catch (e: Exception) {
                Log.e(TAG, "Error merging videos", e)
                runOnUiThread {
                    Toast.makeText(this, "エラー: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun playVideo(videoPath: String) {
        // ExoPlayerを初期化
        exoPlayer = ExoPlayer.Builder(this).build().also { player ->
            playerView?.player = player

            // ビデオファイルをセット
            val mediaItem = MediaItem.fromUri(videoPath)
            player.setMediaItem(mediaItem)
            player.prepare()

            // ループ再生を有効化
            player.repeatMode = Player.REPEAT_MODE_ALL

            // 自動再生
            player.playWhenReady = true

            Log.d(TAG, "Playing video: $videoPath")
        }
    }

    override fun onStop() {
        super.onStop()
        exoPlayer?.release()
        exoPlayer = null
    }

    override fun onDestroy() {
        super.onDestroy()
        playerView = null
    }
}
