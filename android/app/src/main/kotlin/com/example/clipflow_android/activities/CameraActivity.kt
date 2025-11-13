package com.example.clipflow_android.activities

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.common.util.concurrent.ListenableFuture
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * CameraActivity - カメラ録画画面
 *
 * 機能:
 * - カメラプレビュー表示
 * - セグメント録画（開始/停止）
 * - 録画したセグメントの保存
 * - プレイヤー画面への遷移
 */
class CameraActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var recordButton: Button
    private lateinit var playButton: Button
    private lateinit var statusText: TextView
    private lateinit var segmentCountText: TextView

    private var projectId: String = ""
    private var projectName: String = ""
    private var segmentCount: Int = 0

    private lateinit var cameraProviderFuture: ListenableFuture<ProcessCameraProvider>
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var isRecording = false

    private lateinit var cameraExecutor: ExecutorService

    companion object {
        private const val TAG = "CameraActivity"
        private const val REQUEST_CODE_PERMISSIONS = 10
        private val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )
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

        loadSegmentCount()
        setupUI()

        cameraExecutor = Executors.newSingleThreadExecutor()

        // パーミッションチェック
        if (allPermissionsGranted()) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(
                this, REQUIRED_PERMISSIONS, REQUEST_CODE_PERMISSIONS
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }

    private fun setupUI() {
        // プレビュービュー
        previewView = PreviewView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // ステータステキスト
        statusText = TextView(this).apply {
            text = "プロジェクト: $projectName"
            textSize = 18f
            setTextColor(android.graphics.Color.WHITE)
            setPadding(32, 32, 32, 16)
        }

        // セグメントカウント
        segmentCountText = TextView(this).apply {
            text = "セグメント: ${segmentCount}個"
            textSize = 16f
            setTextColor(android.graphics.Color.WHITE)
            setPadding(32, 0, 32, 16)
        }

        // 録画ボタン
        recordButton = Button(this).apply {
            text = "録画開始"
            textSize = 18f
            setOnClickListener { toggleRecording() }
        }

        // 再生ボタン
        playButton = Button(this).apply {
            text = "再生"
            textSize = 18f
            isEnabled = segmentCount > 0
            setOnClickListener { openPlayer() }
        }

        // コントロールレイアウト
        val controlLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(32, 16, 32, 32)
            addView(recordButton, LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                setMargins(0, 0, 16, 0)
            })
            addView(playButton, LinearLayout.LayoutParams(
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
            addView(segmentCountText)
        }

        // メインレイアウト
        val mainLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.BLACK)
            addView(infoLayout)
            addView(previewView, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ))
            addView(controlLayout)
        }

        setContentView(mainLayout)
    }

    private fun loadSegmentCount() {
        val sharedPref = getSharedPreferences("clipflow_prefs", MODE_PRIVATE)
        segmentCount = sharedPref.getInt("project_${projectId}_segment_count", 0)
    }

    private fun startCamera() {
        cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            bindCamera(cameraProvider)
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindCamera(cameraProvider: ProcessCameraProvider) {
        // プレビュー設定
        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(previewView.surfaceProvider)
        }

        // VideoCapture設定
        val recorder = Recorder.Builder()
            .setQualitySelector(QualitySelector.from(Quality.HD))
            .build()
        videoCapture = VideoCapture.withOutput(recorder)

        // カメラ選択（背面カメラ）
        val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

        try {
            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(
                this,
                cameraSelector,
                preview,
                videoCapture
            )
        } catch (e: Exception) {
            Log.e(TAG, "カメラバインドに失敗しました", e)
            Toast.makeText(this, "カメラの起動に失敗しました", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleRecording() {
        if (isRecording) {
            stopRecording()
        } else {
            startRecording()
        }
    }

    private fun startRecording() {
        val videoCapture = videoCapture ?: return

        // 出力ファイルを準備
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.getDefault())
            .format(Date())
        val segmentFileName = "segment_${timestamp}.mp4"
        val outputFile = File(getProjectDir(), segmentFileName)

        val outputOptions = FileOutputOptions.Builder(outputFile).build()

        // 録画開始
        recording = videoCapture.output
            .prepareRecording(this, outputOptions)
            .withAudioEnabled()
            .start(ContextCompat.getMainExecutor(this)) { recordEvent ->
                when (recordEvent) {
                    is VideoRecordEvent.Start -> {
                        isRecording = true
                        recordButton.text = "録画停止"
                        recordButton.setBackgroundColor(android.graphics.Color.RED)
                        statusText.text = "録画中..."
                    }
                    is VideoRecordEvent.Finalize -> {
                        if (!recordEvent.hasError()) {
                            saveSegment(segmentFileName, outputFile)
                            Toast.makeText(this, "セグメント保存完了", Toast.LENGTH_SHORT).show()
                        } else {
                            Log.e(TAG, "録画エラー: ${recordEvent.error}")
                            Toast.makeText(this, "録画に失敗しました", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
    }

    private fun stopRecording() {
        recording?.stop()
        recording = null
        isRecording = false
        recordButton.text = "録画開始"
        recordButton.setBackgroundColor(0xFF6200EE.toInt())
        statusText.text = "プロジェクト: $projectName"
    }

    private fun saveSegment(fileName: String, file: File) {
        segmentCount++

        // SharedPreferencesに保存
        val sharedPref = getSharedPreferences("clipflow_prefs", MODE_PRIVATE)
        val segments = mutableListOf<String>()

        // 既存のセグメントを読み込み
        for (i in 0 until segmentCount - 1) {
            val seg = sharedPref.getString("project_${projectId}_segment_$i", "") ?: ""
            if (seg.isNotEmpty()) {
                segments.add(seg)
            }
        }

        // 新しいセグメントを追加
        segments.add(file.absolutePath)

        // 保存
        sharedPref.edit().apply {
            putInt("project_${projectId}_segment_count", segmentCount)
            segments.forEachIndexed { index, path ->
                putString("project_${projectId}_segment_$index", path)
            }
            apply()
        }

        // UI更新
        segmentCountText.text = "セグメント: ${segmentCount}個"
        playButton.isEnabled = true
    }

    private fun openPlayer() {
        val intent = Intent(this, PlayerActivity::class.java).apply {
            putExtra("project_id", projectId)
            putExtra("project_name", projectName)
        }
        startActivity(intent)
    }

    private fun getProjectDir(): File {
        val projectDir = File(filesDir, "projects/$projectId")
        if (!projectDir.exists()) {
            projectDir.mkdirs()
        }
        return projectDir
    }

    private fun allPermissionsGranted() = REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(baseContext, it) == PackageManager.PERMISSION_GRANTED
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CODE_PERMISSIONS) {
            if (allPermissionsGranted()) {
                startCamera()
            } else {
                Toast.makeText(this, "カメラとマイクの権限が必要です", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadSegmentCount()
        segmentCountText.text = "セグメント: ${segmentCount}個"
        playButton.isEnabled = segmentCount > 0
    }
}
