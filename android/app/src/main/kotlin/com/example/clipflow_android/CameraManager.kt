package com.example.clipflow_android

import android.content.Context
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.common.util.concurrent.ListenableFuture
import java.io.File
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * CameraX を使ったカメラ録画マネージャー
 * 1秒正確録画、音声付き録画をサポート
 */
class CameraManager(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var previewView: PreviewView? = null
    private var isRecording = false
    private var recordingStartTime: Long = 0L

    private val executor: Executor = ContextCompat.getMainExecutor(context)

    companion object {
        private const val TAG = "CameraManager"
        const val RECORDING_DURATION_MS = 1000L // 1秒
    }

    /**
     * カメラを初期化
     */
    suspend fun initialize(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView
    ): Boolean = suspendCoroutine { continuation ->
        this.previewView = previewView

        val cameraProviderFuture: ListenableFuture<ProcessCameraProvider> =
            ProcessCameraProvider.getInstance(context)

        cameraProviderFuture.addListener({
            try {
                cameraProvider = cameraProviderFuture.get()

                // プレビューを設定
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

                // Recorder を設定
                val qualitySelector = QualitySelector.from(
                    Quality.FHD,
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)
                )

                val recorder = Recorder.Builder()
                    .setQualitySelector(qualitySelector)
                    .build()

                videoCapture = VideoCapture.withOutput(recorder)

                // カメラセレクター（背面カメラ）
                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                // すべてをバインド
                cameraProvider?.unbindAll()
                cameraProvider?.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    videoCapture
                )

                Log.d(TAG, "Camera initialized successfully")
                continuation.resume(true)

            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize camera", e)
                continuation.resume(false)
            }
        }, executor)
    }

    /**
     * 録画を開始（1秒間録画）
     * @param outputFile 出力ファイル
     * @param onComplete 録画完了時のコールバック (成功: true, 失敗: false)
     */
    fun startRecording(outputFile: File, onComplete: (Boolean) -> Unit) {
        if (isRecording) {
            Log.w(TAG, "Already recording")
            onComplete(false)
            return
        }

        val videoCapture = videoCapture
        if (videoCapture == null) {
            Log.e(TAG, "VideoCapture not initialized")
            onComplete(false)
            return
        }

        // 出力ディレクトリを作成
        outputFile.parentFile?.mkdirs()

        // 録画オプション
        val outputOptions = FileOutputOptions.Builder(outputFile).build()

        // 録画を開始
        recording = videoCapture.output
            .prepareRecording(context, outputOptions)
            .withAudioEnabled() // 音声を有効化
            .start(executor) { event ->
                when (event) {
                    is VideoRecordEvent.Start -> {
                        isRecording = true
                        recordingStartTime = System.currentTimeMillis()
                        Log.d(TAG, "Recording started: ${outputFile.absolutePath}")

                        // 1秒後に自動停止
                        scheduleAutoStop(RECORDING_DURATION_MS) {
                            stopRecording(onComplete)
                        }
                    }

                    is VideoRecordEvent.Finalize -> {
                        isRecording = false
                        val duration = System.currentTimeMillis() - recordingStartTime

                        if (event.hasError()) {
                            Log.e(TAG, "Recording error: ${event.error}")
                            outputFile.delete()
                            onComplete(false)
                        } else {
                            Log.d(TAG, "Recording completed successfully")
                            Log.d(TAG, "Duration: ${duration}ms, File: ${outputFile.absolutePath}")
                            Log.d(TAG, "File size: ${outputFile.length()} bytes")

                            // ファイルが正常に作成されたか確認
                            if (outputFile.exists() && outputFile.length() > 0) {
                                onComplete(true)
                            } else {
                                Log.e(TAG, "Output file is empty or does not exist")
                                onComplete(false)
                            }
                        }
                    }

                    is VideoRecordEvent.Status -> {
                        // 録画中のステータス（オプション）
                        val recordedDuration = System.currentTimeMillis() - recordingStartTime
                        Log.d(TAG, "Recording status: ${recordedDuration}ms")
                    }
                }
            }
    }

    /**
     * 録画を停止
     */
    private fun stopRecording(onComplete: (Boolean) -> Unit) {
        if (!isRecording) {
            Log.w(TAG, "Not recording")
            onComplete(false)
            return
        }

        recording?.stop()
        recording = null
        Log.d(TAG, "Stopping recording...")
    }

    /**
     * 指定時間後に自動停止をスケジュール
     */
    private fun scheduleAutoStop(delayMs: Long, onStop: () -> Unit) {
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            onStop()
        }, delayMs)
    }

    /**
     * 録画中かどうか
     */
    fun isCurrentlyRecording(): Boolean = isRecording

    /**
     * カメラを切り替え（フロント/バック）
     */
    suspend fun switchCamera(lifecycleOwner: LifecycleOwner): Boolean {
        // TODO: カメラ切り替えの実装（必要に応じて）
        return false
    }

    /**
     * リソースを解放
     */
    fun release() {
        recording?.stop()
        recording = null
        cameraProvider?.unbindAll()
        cameraProvider = null
        previewView = null
        Log.d(TAG, "Camera released")
    }
}
