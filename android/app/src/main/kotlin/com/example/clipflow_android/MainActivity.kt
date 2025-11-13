package com.example.clipflow_android

import android.content.Intent
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity: FlutterActivity() {
    private val COMPOSER_CHANNEL = "com.clipflow/video_composer"
    private val PLAYER_CHANNEL = "com.clipflow/native_player"

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        // Video Composer Channel
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, COMPOSER_CHANNEL).setMethodCallHandler { call, result ->
            if (call.method == "composeVideos") {
                val inputPaths = call.argument<List<String>>("inputPaths")
                val outputPath = call.argument<String>("outputPath")

                if (inputPaths != null && outputPath != null) {
                    val composer = VideoComposer(applicationContext)
                    val success = composer.composeVideos(inputPaths, outputPath)
                    result.success(success)
                } else {
                    result.error("INVALID_ARGUMENTS", "Missing arguments", null)
                }
            } else {
                result.notImplemented()
            }
        }

        // Native Player Channel
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, PLAYER_CHANNEL).setMethodCallHandler { call, result ->
            if (call.method == "playSegments") {
                val segmentPaths = call.argument<List<String>>("segmentPaths")
                val projectName = call.argument<String>("projectName")

                if (segmentPaths != null) {
                    val intent = Intent(this, PlayerActivity::class.java).apply {
                        putStringArrayListExtra(PlayerActivity.EXTRA_SEGMENT_PATHS, ArrayList(segmentPaths))
                        putExtra(PlayerActivity.EXTRA_PROJECT_NAME, projectName ?: "ClipFlow")
                    }
                    startActivity(intent)
                    result.success(true)
                } else {
                    result.error("INVALID_ARGUMENTS", "Missing segment paths", null)
                }
            } else {
                result.notImplemented()
            }
        }
    }
}