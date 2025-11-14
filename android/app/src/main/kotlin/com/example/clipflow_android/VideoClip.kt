package com.example.clipflow_android

/**
 * ビデオクリップの情報を保持するデータクラス
 */
data class VideoClip(
    val filePath: String,
    val startTimeMs: Long = 0,
    val endTimeMs: Long = -1  // -1 = 最後まで
)
