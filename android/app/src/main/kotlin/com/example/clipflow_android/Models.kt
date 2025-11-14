package com.example.clipflow_android

import android.net.Uri
import java.util.Date
import java.util.UUID

/**
 * VideoSegment - 動画セグメントを表現するモデル
 * iOS AVComposition の AVAsset と CMTimeRange に相当
 */
data class VideoSegment(
    val id: String = UUID.randomUUID().toString(),
    val filePath: String,
    val startTime: Long = 0L,           // マイクロ秒
    val duration: Long = 0L,             // マイクロ秒
    val timeRange: TimeRange? = null,    // セグメントから使用する範囲
    val transform: VideoTransform = VideoTransform.IDENTITY,
    val createdAt: Date = Date()
) {
    /**
     * セグメントの実効デュレーションを取得
     * timeRangeが指定されている場合はそれを、なければdurationを返す
     */
    fun getEffectiveDuration(): Long {
        return timeRange?.duration ?: duration
    }

    /**
     * セグメントの開始オフセットを取得
     */
    fun getStartOffset(): Long {
        return timeRange?.start ?: 0L
    }

    /**
     * ファイルが存在するか確認
     */
    fun fileExists(): Boolean {
        return try {
            java.io.File(filePath).exists()
        } catch (e: Exception) {
            false
        }
    }
}

/**
 * TimeRange - 時間範囲を表現
 * iOS CMTimeRange に相当
 */
data class TimeRange(
    val start: Long,      // マイクロ秒
    val duration: Long    // マイクロ秒
) {
    val end: Long
        get() = start + duration

    companion object {
        fun fromStartEnd(start: Long, end: Long): TimeRange {
            return TimeRange(start, end - start)
        }
    }
}

/**
 * VideoTransform - 動画の変換情報
 * iOS CGAffineTransform に相当
 */
data class VideoTransform(
    val rotation: Int = 0,           // 回転角度 (0, 90, 180, 270)
    val scaleX: Float = 1.0f,        // X軸スケール
    val scaleY: Float = 1.0f,        // Y軸スケール
    val translateX: Float = 0.0f,    // X軸移動
    val translateY: Float = 0.0f     // Y軸移動
) {
    companion object {
        val IDENTITY = VideoTransform()

        fun rotation90(): VideoTransform {
            return VideoTransform(rotation = 90)
        }

        fun rotation180(): VideoTransform {
            return VideoTransform(rotation = 180)
        }

        fun rotation270(): VideoTransform {
            return VideoTransform(rotation = 270)
        }
    }

    /**
     * 縦横を判定
     */
    fun isPortrait(): Boolean {
        return rotation == 90 || rotation == 270
    }
}

/**
 * Project - プロジェクト全体を表現
 * iOS の Project モデルに相当し、複数のVideoSegmentを管理
 */
data class Project(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val segments: MutableList<VideoSegment> = mutableListOf(),
    val createdAt: Date = Date(),
    val updatedAt: Date = Date()
) {
    /**
     * プロジェクトの総デュレーションを計算
     */
    fun getTotalDuration(): Long {
        return segments.sumOf { it.getEffectiveDuration() }
    }

    /**
     * セグメントを追加
     */
    fun addSegment(segment: VideoSegment) {
        segments.add(segment)
    }

    /**
     * セグメントを削除
     */
    fun removeSegment(segmentId: String): Boolean {
        return segments.removeIf { it.id == segmentId }
    }

    /**
     * セグメントを取得
     */
    fun getSegment(segmentId: String): VideoSegment? {
        return segments.find { it.id == segmentId }
    }

    /**
     * セグメントを並べ替え
     */
    fun reorderSegments(newOrder: List<String>) {
        val orderedSegments = newOrder.mapNotNull { id ->
            segments.find { it.id == id }
        }.toMutableList()

        if (orderedSegments.size == segments.size) {
            segments.clear()
            segments.addAll(orderedSegments)
        }
    }

    /**
     * すべてのセグメントファイルが存在するか確認
     */
    fun validateSegments(): Boolean {
        return segments.all { it.fileExists() }
    }
}

/**
 * CompositionConfiguration - 合成時の設定
 * iOS AVVideoComposition に相当
 */
data class CompositionConfiguration(
    val outputWidth: Int = 1080,
    val outputHeight: Int = 1920,
    val frameRate: Int = 30,
    val videoBitRate: Int = 10_000_000,    // 10Mbps
    val audioBitRate: Int = 128_000,        // 128kbps
    val audioSampleRate: Int = 44100,
    val audioChannels: Int = 2,
    val enableAudio: Boolean = true,
    val autoOrientationCorrection: Boolean = true  // 自動向き補正
) {
    companion object {
        /**
         * デフォルト設定 - 縦画面フルHD
         */
        fun defaultPortrait(): CompositionConfiguration {
            return CompositionConfiguration(
                outputWidth = 1080,
                outputHeight = 1920
            )
        }

        /**
         * 横画面フルHD設定
         */
        fun defaultLandscape(): CompositionConfiguration {
            return CompositionConfiguration(
                outputWidth = 1920,
                outputHeight = 1080
            )
        }

        /**
         * 高品質設定
         */
        fun highQuality(): CompositionConfiguration {
            return CompositionConfiguration(
                outputWidth = 1080,
                outputHeight = 1920,
                videoBitRate = 20_000_000,  // 20Mbps
                audioBitRate = 256_000       // 256kbps
            )
        }
    }
}

/**
 * CompositionResult - 合成結果
 */
sealed class CompositionResult {
    data class Success(
        val outputPath: String,
        val duration: Long,  // マイクロ秒
        val fileSize: Long   // バイト
    ) : CompositionResult()

    data class Failure(
        val error: CompositionError,
        val message: String
    ) : CompositionResult()

    data class Progress(
        val percentage: Int,
        val currentSegment: Int,
        val totalSegments: Int
    ) : CompositionResult()
}

/**
 * CompositionError - 合成エラーの種類
 */
enum class CompositionError {
    INVALID_SEGMENTS,           // セグメントが無効
    FILE_NOT_FOUND,             // ファイルが見つからない
    UNSUPPORTED_FORMAT,         // サポートされていないフォーマット
    INSUFFICIENT_STORAGE,       // ストレージ不足
    ENCODING_ERROR,             // エンコードエラー
    MUXING_ERROR,               // マルチプレクスエラー
    UNKNOWN_ERROR               // 不明なエラー
}

/**
 * TrackInfo - トラック情報
 * MediaExtractorから取得した情報を保持
 */
data class TrackInfo(
    val trackIndex: Int,
    val mimeType: String,
    val duration: Long,          // マイクロ秒
    val bitRate: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val rotation: Int = 0,
    val sampleRate: Int = 0,
    val channelCount: Int = 0
) {
    fun isVideo(): Boolean = mimeType.startsWith("video/")
    fun isAudio(): Boolean = mimeType.startsWith("audio/")
}
