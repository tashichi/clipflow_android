package com.example.clipflow_android

import android.media.MediaMetadataRetriever
import java.io.File

/**
 * iOS版のAVComposition セグメント相当
 * order順にソートされ、composition作成に使用される
 */
data class VideoSegment(
    val filePath: String,
    val order: Int,
    val duration: Long = 0L,  // マイクロ秒
    val orientation: Int = 0   // 回転角度（0, 90, 180, 270）
) : Comparable<VideoSegment> {

    override fun compareTo(other: VideoSegment): Int {
        return this.order.compareTo(other.order)
    }

    companion object {
        /**
         * ファイルパスからVideoSegmentを作成
         * iOS版のAVURLAsset相当の情報を取得
         */
        fun fromFile(filePath: String, order: Int): VideoSegment? {
            val file = File(filePath)
            if (!file.exists()) {
                println("VideoSegment: File not found: $filePath")
                return null
            }

            var duration = 0L
            var orientation = 0

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(filePath)

                // 動画の長さを取得（マイクロ秒）
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.let {
                    duration = it.toLong() * 1000 // ミリ秒 -> マイクロ秒
                }

                // 回転情報を取得（iOS版の向き補正に対応）
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.let {
                    orientation = it.toInt()
                }

                println("VideoSegment: Created segment - order: $order, duration: ${duration}us, orientation: ${orientation}°")

            } catch (e: Exception) {
                println("VideoSegment: Error extracting metadata: ${e.message}")
                return null
            } finally {
                try {
                    retriever.release()
                } catch (e: Exception) {
                    // Ignore
                }
            }

            return VideoSegment(
                filePath = filePath,
                order = order,
                duration = duration,
                orientation = orientation
            )
        }
    }
}
