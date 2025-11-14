package com.example.clipflow_android

import java.io.File

/**
 * ビデオセグメントを表すデータクラス
 * iOS版のAVCompositionのトラックセグメントに相当
 */
data class VideoSegment(
    val filePath: String,
    val startTimeUs: Long = 0L,  // マイクロ秒
    val endTimeUs: Long = -1L,   // -1の場合は動画の最後まで
    val insertAtTimeUs: Long = 0L  // コンポジション内の挿入位置（マイクロ秒）
) {
    fun isValid(): Boolean {
        return File(filePath).exists() && startTimeUs >= 0
    }

    /**
     * セグメントの長さをマイクロ秒で取得
     */
    fun getDurationUs(): Long {
        return if (endTimeUs > 0) {
            endTimeUs - startTimeUs
        } else {
            -1L  // 不明
        }
    }
}

/**
 * プレーヤーの状態
 */
enum class PlayerState {
    IDLE,           // アイドル状態
    LOADING,        // ローディング中
    READY,          // 再生準備完了
    PLAYING,        // 再生中
    PAUSED,         // 一時停止
    BUFFERING,      // バッファリング中
    ERROR           // エラー
}

/**
 * 再生情報
 */
data class PlaybackInfo(
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val currentSegmentIndex: Int = 0,
    val totalSegments: Int = 0,
    val isPlaying: Boolean = false,
    val bufferedPercentage: Int = 0
) {
    /**
     * 再生進捗（0.0〜1.0）
     */
    fun getProgress(): Float {
        return if (durationMs > 0) {
            (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    /**
     * フォーマットされた時間文字列（MM:SS）
     */
    fun getFormattedPosition(): String {
        return formatTime(currentPositionMs)
    }

    fun getFormattedDuration(): String {
        return formatTime(durationMs)
    }

    private fun formatTime(timeMs: Long): String {
        val totalSeconds = timeMs / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format("%02d:%02d", minutes, seconds)
    }
}

/**
 * コンポジション情報
 */
data class CompositionInfo(
    val segments: List<VideoSegment> = emptyList(),
    val totalDurationUs: Long = 0L,
    val outputPath: String = ""
) {
    fun isValid(): Boolean {
        return segments.isNotEmpty() && segments.all { it.isValid() }
    }

    fun getTotalDurationMs(): Long {
        return totalDurationUs / 1000
    }
}

/**
 * エラー情報
 */
data class PlayerError(
    val code: ErrorCode,
    val message: String,
    val cause: Throwable? = null
)

enum class ErrorCode {
    COMPOSITION_FAILED,     // コンポジション作成失敗
    PLAYER_INITIALIZATION,  // プレーヤー初期化失敗
    PLAYBACK_ERROR,         // 再生エラー
    FILE_NOT_FOUND,         // ファイルが見つからない
    INVALID_SEGMENT,        // 無効なセグメント
    UNKNOWN                 // 不明なエラー
}
