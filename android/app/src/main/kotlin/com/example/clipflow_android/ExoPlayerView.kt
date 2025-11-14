package com.example.clipflow_android

import android.content.Context
import android.view.View
import androidx.media3.ui.PlayerView
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.platform.PlatformView

class ExoPlayerView(
    context: Context,
    id: Int,
    creationParams: Map<String?, Any?>?,
    messenger: BinaryMessenger
) : PlatformView, MethodChannel.MethodCallHandler {

    private val playerView: PlayerView = PlayerView(context)
    private val exoPlayerManager: ExoPlayerManager = ExoPlayerManager(context)
    private val methodChannel: MethodChannel

    init {
        // MethodChannel を作成
        methodChannel = MethodChannel(messenger, "com.clipflow/exoplayer_$id")
        methodChannel.setMethodCallHandler(this)

        // 初期パラメータから動画パスを取得して再生
        creationParams?.let { params ->
            val videoPath = params["videoPath"] as? String
            val segmentPaths = params["segmentPaths"] as? List<String>

            when {
                videoPath != null -> {
                    // 単一の統合動画を再生
                    exoPlayerManager.playSegmentsSeamlessly(videoPath, playerView)
                }
                !segmentPaths.isNullOrEmpty() -> {
                    // 複数セグメントを再生
                    exoPlayerManager.playMultipleSegments(segmentPaths, playerView)
                }
            }
        }
    }

    override fun getView(): View {
        return playerView
    }

    override fun dispose() {
        exoPlayerManager.releasePlayer()
        methodChannel.setMethodCallHandler(null)
    }

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "play" -> {
                val videoPath = call.argument<String>("videoPath")
                if (videoPath != null) {
                    exoPlayerManager.playSegmentsSeamlessly(videoPath, playerView)
                    result.success(true)
                } else {
                    result.error("INVALID_ARGUMENT", "videoPath is required", null)
                }
            }
            "playSegments" -> {
                val segmentPaths = call.argument<List<String>>("segmentPaths")
                if (!segmentPaths.isNullOrEmpty()) {
                    exoPlayerManager.playMultipleSegments(segmentPaths, playerView)
                    result.success(true)
                } else {
                    result.error("INVALID_ARGUMENT", "segmentPaths is required", null)
                }
            }
            "togglePlayPause" -> {
                exoPlayerManager.togglePlayPause()
                result.success(exoPlayerManager.isPlaying())
            }
            "isPlaying" -> {
                result.success(exoPlayerManager.isPlaying())
            }
            else -> {
                result.notImplemented()
            }
        }
    }
}
