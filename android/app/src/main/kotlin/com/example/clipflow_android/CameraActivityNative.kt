package com.example.clipflow_android

import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.view.PreviewView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.io.File

/**
 * カメラ録画画面
 * 1秒間の動画クリップを録画
 */
class CameraActivityNative : AppCompatActivity() {

    private lateinit var cameraManager: CameraManager
    private lateinit var prefsManager: SharedPreferencesManager

    private lateinit var previewView: PreviewView
    private lateinit var recordButton: Button
    private lateinit var statusText: TextView
    private lateinit var backButton: Button

    private var isRecording = false

    companion object {
        private const val TAG = "CameraActivityNative"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_camera_native)

        // マネージャーを初期化
        cameraManager = CameraManager(this)
        prefsManager = SharedPreferencesManager(this)

        // ビューを初期化
        initViews()

        // カメラを初期化
        initCamera()
    }

    private fun initViews() {
        previewView = findViewById(R.id.previewView)
        recordButton = findViewById(R.id.recordButton)
        statusText = findViewById(R.id.statusText)
        backButton = findViewById(R.id.backButton)

        recordButton.setOnClickListener {
            if (!isRecording) {
                startRecording()
            }
        }

        backButton.setOnClickListener {
            finish()
        }

        updateUI()
    }

    private fun initCamera() {
        lifecycleScope.launch {
            val success = cameraManager.initialize(this@CameraActivityNative, previewView)
            if (success) {
                Log.d(TAG, "Camera initialized successfully")
                statusText.text = "Ready to record"
            } else {
                Log.e(TAG, "Failed to initialize camera")
                statusText.text = "Camera initialization failed"
                Toast.makeText(
                    this@CameraActivityNative,
                    "Failed to initialize camera",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun startRecording() {
        isRecording = true
        updateUI()

        val outputFile = createOutputFile()

        statusText.text = "Recording..."
        Log.d(TAG, "Starting recording to: ${outputFile.absolutePath}")

        cameraManager.startRecording(outputFile) { success ->
            runOnUiThread {
                isRecording = false
                updateUI()

                if (success) {
                    Log.d(TAG, "Recording completed successfully")
                    statusText.text = "Recording completed!"

                    // クリップを保存
                    saveClip(outputFile)

                    Toast.makeText(this, "Clip recorded!", Toast.LENGTH_SHORT).show()

                    // 少し待ってから自動で戻る
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        finish()
                    }, 500)

                } else {
                    Log.e(TAG, "Recording failed")
                    statusText.text = "Recording failed"
                    Toast.makeText(this, "Recording failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun createOutputFile(): File {
        val clipsDir = File(filesDir, "clips")
        if (!clipsDir.exists()) {
            clipsDir.mkdirs()
        }

        val timestamp = System.currentTimeMillis()
        return File(clipsDir, "clip_$timestamp.mp4")
    }

    private fun saveClip(file: File) {
        val clip = VideoClip(
            id = VideoClip.generateId(),
            filePath = file.absolutePath,
            timestamp = System.currentTimeMillis(),
            duration = CameraManager.RECORDING_DURATION_MS,
            fileSize = file.length()
        )

        prefsManager.addClipToCurrentProject(clip)
        Log.d(TAG, "Clip saved to project: ${clip.id}, size: ${clip.fileSize} bytes")
    }

    private fun updateUI() {
        recordButton.isEnabled = !isRecording
        recordButton.text = if (isRecording) "Recording..." else "RECORD"
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraManager.release()
    }
}
