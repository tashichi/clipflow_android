package com.example.clipflow_android

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.video.VideoCapture
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

data class CameraState(
    val isRecording: Boolean = false,
    val isTorchOn: Boolean = false,
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val recordingTimeSeconds: Int = 0,
    val hasPermissions: Boolean = false,
    val errorMessage: String? = null
)

class CameraViewModel : ViewModel() {

    companion object {
        private const val TAG = "CameraViewModel"
        private const val RECORDING_DURATION_MS = 1000L // 1秒録画

        val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )
    }

    private val _state = MutableStateFlow(CameraState())
    val state: StateFlow<CameraState> = _state.asStateFlow()

    private var camera: Camera? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private lateinit var cameraExecutor: ExecutorService

    init {
        cameraExecutor = Executors.newSingleThreadExecutor()
    }

    /**
     * カメラの権限をチェック
     */
    fun checkPermissions(context: Context) {
        val hasPermissions = REQUIRED_PERMISSIONS.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        _state.value = _state.value.copy(hasPermissions = hasPermissions)
    }

    /**
     * カメラを初期化
     */
    fun initializeCamera(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: androidx.camera.view.PreviewView
    ) {
        viewModelScope.launch {
            try {
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                cameraProvider = cameraProviderFuture.get()

                bindCamera(context, lifecycleOwner, previewView)
            } catch (e: Exception) {
                Log.e(TAG, "Camera initialization failed", e)
                _state.value = _state.value.copy(
                    errorMessage = "カメラの初期化に失敗しました: ${e.message}"
                )
            }
        }
    }

    /**
     * カメラをバインド
     */
    private fun bindCamera(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: androidx.camera.view.PreviewView
    ) {
        try {
            // 既存のバインドを解除
            cameraProvider?.unbindAll()

            // カメラセレクター
            val cameraSelector = CameraSelector.Builder()
                .requireLensFacing(_state.value.lensFacing)
                .build()

            // プレビュー
            val preview = Preview.Builder()
                .build()
                .also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

            // ビデオキャプチャ
            val recorder = Recorder.Builder()
                .setQualitySelector(
                    QualitySelector.from(
                        Quality.HD,
                        FallbackStrategy.higherQualityOrLowerThan(Quality.SD)
                    )
                )
                .build()

            videoCapture = VideoCapture.withOutput(recorder)

            // カメラをバインド
            camera = cameraProvider?.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                videoCapture
            )

            // トーチ状態を復元
            if (_state.value.isTorchOn) {
                camera?.cameraControl?.enableTorch(true)
            }

            Log.d(TAG, "Camera bound successfully")

        } catch (e: Exception) {
            Log.e(TAG, "Camera binding failed", e)
            _state.value = _state.value.copy(
                errorMessage = "カメラのバインドに失敗しました: ${e.message}"
            )
        }
    }

    /**
     * 録画を開始（1秒間）
     */
    fun startRecording(context: Context, outputDirectory: File) {
        if (_state.value.isRecording) {
            Log.w(TAG, "Already recording")
            return
        }

        val videoCapture = this.videoCapture ?: run {
            Log.e(TAG, "VideoCapture is null")
            _state.value = _state.value.copy(errorMessage = "カメラが初期化されていません")
            return
        }

        viewModelScope.launch {
            try {
                // 出力ファイルを作成
                val name = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss-SSS", Locale.US)
                    .format(System.currentTimeMillis())
                val videoFile = File(outputDirectory, "VID_$name.mp4")

                val outputOptions = FileOutputOptions.Builder(videoFile).build()

                // 録画開始
                recording = videoCapture.output
                    .prepareRecording(context, outputOptions)
                    .withAudioEnabled()
                    .start(cameraExecutor) { videoRecordEvent ->
                        when (videoRecordEvent) {
                            is VideoRecordEvent.Start -> {
                                Log.d(TAG, "Recording started")
                            }
                            is VideoRecordEvent.Finalize -> {
                                if (!videoRecordEvent.hasError()) {
                                    Log.d(TAG, "Recording saved: ${videoFile.absolutePath}")
                                } else {
                                    val error = videoRecordEvent.error
                                    Log.e(TAG, "Recording error: $error")
                                    _state.value = _state.value.copy(
                                        errorMessage = "録画エラー: $error"
                                    )
                                }
                                _state.value = _state.value.copy(
                                    isRecording = false,
                                    recordingTimeSeconds = 0
                                )
                            }
                        }
                    }

                _state.value = _state.value.copy(isRecording = true, recordingTimeSeconds = 0)

                // 1秒間のタイマー
                var elapsedMs = 0L
                while (elapsedMs < RECORDING_DURATION_MS) {
                    delay(100)
                    elapsedMs += 100
                    _state.value = _state.value.copy(
                        recordingTimeSeconds = (elapsedMs / 1000).toInt()
                    )
                }

                // 録画停止
                stopRecording()

            } catch (e: Exception) {
                Log.e(TAG, "Failed to start recording", e)
                _state.value = _state.value.copy(
                    isRecording = false,
                    errorMessage = "録画開始に失敗しました: ${e.message}"
                )
            }
        }
    }

    /**
     * 録画を停止
     */
    private fun stopRecording() {
        recording?.stop()
        recording = null
    }

    /**
     * トーチ（ライト）を切り替え
     */
    fun toggleTorch() {
        val camera = this.camera ?: run {
            Log.e(TAG, "Camera is null")
            return
        }

        val newTorchState = !_state.value.isTorchOn

        try {
            camera.cameraControl.enableTorch(newTorchState)
            _state.value = _state.value.copy(isTorchOn = newTorchState)
            Log.d(TAG, "Torch ${if (newTorchState) "ON" else "OFF"}")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to toggle torch", e)
            _state.value = _state.value.copy(
                errorMessage = "ライトの切り替えに失敗しました: ${e.message}"
            )
        }
    }

    /**
     * カメラを切り替え（フロント/バック）
     */
    fun switchCamera(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: androidx.camera.view.PreviewView
    ) {
        val newLensFacing = if (_state.value.lensFacing == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }

        // トーチをオフにする（フロントカメラにはトーチがない場合が多い）
        if (newLensFacing == CameraSelector.LENS_FACING_FRONT && _state.value.isTorchOn) {
            _state.value = _state.value.copy(isTorchOn = false)
        }

        _state.value = _state.value.copy(lensFacing = newLensFacing)

        // カメラを再バインド
        bindCamera(context, lifecycleOwner, previewView)

        Log.d(TAG, "Camera switched to ${if (newLensFacing == CameraSelector.LENS_FACING_BACK) "BACK" else "FRONT"}")
    }

    /**
     * クリーンアップ
     */
    override fun onCleared() {
        super.onCleared()
        stopRecording()
        cameraExecutor.shutdown()
        cameraProvider?.unbindAll()
    }
}
