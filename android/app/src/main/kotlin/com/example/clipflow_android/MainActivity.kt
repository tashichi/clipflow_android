package com.example.clipflow_android

import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity: FlutterActivity() {
    private val CHANNEL = "com.clipflow/video_composer"
    
    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL).setMethodCallHandler { call, result ->
            when (call.method) {
                "composeVideos" -> {
                    val inputPaths = call.argument<List<String>>("inputPaths")
                    val outputPath = call.argument<String>("outputPath")

                    if (inputPaths != null && outputPath != null) {
                        val composer = VideoComposer(applicationContext)
                        val success = composer.composeVideos(inputPaths, outputPath)
                        result.success(success)
                    } else {
                        result.error("INVALID_ARGUMENTS", "Missing arguments", null)
                    }
                }
                "mergeSegments" -> {
                    val inputPaths = call.argument<List<String>>("inputPaths")

                    if (inputPaths != null) {
                        try {
                            val composer = VideoComposer(applicationContext)
                            val segments = inputPaths.map { VideoClip(it) }
                            val outputPath = composer.mergeSegmentsIntoSingleVideo(segments)
                            result.success(outputPath)
                        } catch (e: Exception) {
                            result.error("MERGE_FAILED", e.message, null)
                        }
                    } else {
                        result.error("INVALID_ARGUMENTS", "Missing inputPaths", null)
                    }
                }
                else -> {
                    result.notImplemented()
                }
            }
        }
    }
}