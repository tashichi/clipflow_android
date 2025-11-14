package com.example.clipflow_android

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.util.Log
import java.io.File
import java.nio.ByteBuffer

/**
 * VideoComposer - iOS版AVCompositionと同等の実装
 *
 * iOS版のAVMutableCompositionとAVMutableCompositionTrackの機能を
 * Android MediaMuxer/MediaExtractorで実装
 */
class VideoComposer(private val context: Context) {

    companion object {
        private const val TAG = "VideoComposer"
        private const val BUFFER_SIZE = 1024 * 1024 // 1MB buffer
        private const val MICROSECONDS_PER_SECOND = 1_000_000L
    }

    /**
     * CompositionTrack - iOS版AVMutableCompositionTrackに相当
     * ビデオまたはオーディオトラックの情報を保持
     */
    private data class CompositionTrack(
        val trackIndex: Int,
        val format: MediaFormat,
        val muxerTrackIndex: Int,
        val isVideo: Boolean,
        val isAudio: Boolean
    )

    /**
     * SegmentInfo - 各セグメントの情報
     */
    private data class SegmentInfo(
        val path: String,
        val durationUs: Long,
        val videoTrack: Int,
        val audioTrack: Int,
        val rotation: Int
    )

    /**
     * createComposition - iOS版ProjectManager.createComposition()と同等
     *
     * 複数のビデオセグメントをシームレスに統合し、単一の出力ファイルを作成
     * - ビデオ・オーディオトラックを同期
     * - 向き補正を適用
     * - フレーム精度でのタイムスタンプ調整
     *
     * @param inputPaths 入力ビデオファイルのパスリスト
     * @param outputPath 出力ファイルのパス
     * @return 成功時true、失敗時false
     */
    fun createComposition(inputPaths: List<String>, outputPath: String): Boolean {
        Log.i(TAG, "createComposition: Starting composition with ${inputPaths.size} segments")

        var muxer: MediaMuxer? = null
        val segments = mutableListOf<SegmentInfo>()

        try {
            // ステップ1: 全セグメントの情報を収集・検証
            if (!validateAndCollectSegments(inputPaths, segments)) {
                Log.e(TAG, "createComposition: Segment validation failed")
                return false
            }

            // ステップ2: 最初のセグメントから基準フォーマットを取得
            val referenceFormat = getReferenceTracks(segments[0])
            if (referenceFormat == null) {
                Log.e(TAG, "createComposition: Failed to get reference format")
                return false
            }

            // ステップ3: Muxerを初期化
            muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            // ステップ4: トラックを追加
            val videoTrackIndex = if (referenceFormat.videoFormat != null) {
                muxer.addTrack(referenceFormat.videoFormat)
            } else -1

            val audioTrackIndex = if (referenceFormat.audioFormat != null) {
                muxer.addTrack(referenceFormat.audioFormat)
            } else -1

            // ステップ5: 向き補正を設定（iOS版のpreferredTransformに相当）
            val orientationHint = determineOrientationHint(segments)
            muxer.setOrientationHint(orientationHint)
            Log.i(TAG, "createComposition: Orientation hint set to $orientationHint")

            muxer.start()
            Log.i(TAG, "createComposition: Muxer started")

            // ステップ6: 各セグメントを統合（iOS版のinsertTimeRangeに相当）
            var compositionTimeUs = 0L
            for ((index, segment) in segments.withIndex()) {
                Log.i(TAG, "createComposition: Processing segment ${index + 1}/${segments.size}")
                Log.i(TAG, "  Path: ${segment.path}")
                Log.i(TAG, "  Duration: ${segment.durationUs}us (${segment.durationUs / MICROSECONDS_PER_SECOND}s)")
                Log.i(TAG, "  Composition time: ${compositionTimeUs}us")

                val segmentDuration = insertSegment(
                    segment,
                    muxer,
                    videoTrackIndex,
                    audioTrackIndex,
                    compositionTimeUs
                )

                compositionTimeUs += segmentDuration
                Log.i(TAG, "  Segment inserted, new composition time: ${compositionTimeUs}us")
            }

            // ステップ7: 完了処理
            muxer.stop()
            muxer.release()

            val outputFile = File(outputPath)
            Log.i(TAG, "createComposition: Success")
            Log.i(TAG, "  Output: $outputPath")
            Log.i(TAG, "  Size: ${outputFile.length()} bytes")
            Log.i(TAG, "  Total duration: ${compositionTimeUs}us (${compositionTimeUs / MICROSECONDS_PER_SECOND}s)")

            return true

        } catch (e: Exception) {
            Log.e(TAG, "createComposition: Error - ${e.message}", e)

            try {
                muxer?.release()
            } catch (ignored: Exception) {
                // Ignore release errors
            }

            // クリーンアップ: 失敗時は出力ファイルを削除
            try {
                File(outputPath).delete()
            } catch (ignored: Exception) {
                // Ignore delete errors
            }

            return false
        }
    }

    /**
     * 全セグメントの検証と情報収集
     */
    private fun validateAndCollectSegments(
        inputPaths: List<String>,
        segments: MutableList<SegmentInfo>
    ): Boolean {
        if (inputPaths.isEmpty()) {
            Log.e(TAG, "validateAndCollectSegments: No input files")
            return false
        }

        for ((index, path) in inputPaths.withIndex()) {
            val file = File(path)
            if (!file.exists()) {
                Log.e(TAG, "validateAndCollectSegments: File not found - $path")
                return false
            }

            Log.i(TAG, "validateAndCollectSegments: Segment ${index + 1}: $path (${file.length()} bytes)")

            val segmentInfo = extractSegmentInfo(path)
            if (segmentInfo == null) {
                Log.e(TAG, "validateAndCollectSegments: Failed to extract info from $path")
                return false
            }

            segments.add(segmentInfo)
        }

        return true
    }

    /**
     * セグメント情報を抽出
     */
    private fun extractSegmentInfo(path: String): SegmentInfo? {
        var extractor: MediaExtractor? = null
        var retriever: MediaMetadataRetriever? = null

        try {
            extractor = MediaExtractor()
            extractor.setDataSource(path)

            retriever = MediaMetadataRetriever()
            retriever.setDataSource(path)

            var videoTrack = -1
            var audioTrack = -1
            var durationUs = 0L

            // トラック情報を取得
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue

                when {
                    mime.startsWith("video/") && videoTrack == -1 -> {
                        videoTrack = i
                        // ビデオトラックから正確な時間を取得
                        if (format.containsKey(MediaFormat.KEY_DURATION)) {
                            durationUs = format.getLong(MediaFormat.KEY_DURATION)
                        }
                    }
                    mime.startsWith("audio/") && audioTrack == -1 -> {
                        audioTrack = i
                    }
                }
            }

            // メタデータから時間を取得（バックアップ）
            if (durationUs == 0L) {
                val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                durationUs = (durationStr?.toLongOrNull() ?: 0L) * 1000 // ms to us
            }

            // 回転情報を取得
            val rotationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            val rotation = rotationStr?.toIntOrNull() ?: 0

            return SegmentInfo(path, durationUs, videoTrack, audioTrack, rotation)

        } catch (e: Exception) {
            Log.e(TAG, "extractSegmentInfo: Error - ${e.message}", e)
            return null
        } finally {
            extractor?.release()
            retriever?.release()
        }
    }

    /**
     * 基準トラックフォーマットを取得
     */
    private data class ReferenceFormat(
        val videoFormat: MediaFormat?,
        val audioFormat: MediaFormat?
    )

    private fun getReferenceTracks(segment: SegmentInfo): ReferenceFormat? {
        var extractor: MediaExtractor? = null

        try {
            extractor = MediaExtractor()
            extractor.setDataSource(segment.path)

            var videoFormat: MediaFormat? = null
            var audioFormat: MediaFormat? = null

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue

                when {
                    mime.startsWith("video/") && videoFormat == null -> {
                        videoFormat = format
                        Log.i(TAG, "getReferenceTracks: Video format - $mime")
                        Log.i(TAG, "  Resolution: ${format.getInteger(MediaFormat.KEY_WIDTH)}x${format.getInteger(MediaFormat.KEY_HEIGHT)}")
                    }
                    mime.startsWith("audio/") && audioFormat == null -> {
                        audioFormat = format
                        Log.i(TAG, "getReferenceTracks: Audio format - $mime")
                    }
                }
            }

            if (videoFormat == null) {
                Log.e(TAG, "getReferenceTracks: No video track found")
                return null
            }

            return ReferenceFormat(videoFormat, audioFormat)

        } catch (e: Exception) {
            Log.e(TAG, "getReferenceTracks: Error - ${e.message}", e)
            return null
        } finally {
            extractor?.release()
        }
    }

    /**
     * 向きヒントを決定（iOS版のpreferredTransformに相当）
     */
    private fun determineOrientationHint(segments: List<SegmentInfo>): Int {
        // 最初のセグメントの向きを基準とする
        val rotation = segments.firstOrNull()?.rotation ?: 0

        // すべてのセグメントが同じ向きかチェック
        val allSameRotation = segments.all { it.rotation == rotation }
        if (!allSameRotation) {
            Log.w(TAG, "determineOrientationHint: Segments have different rotations, using first segment's rotation")
        }

        return rotation
    }

    /**
     * セグメントを統合に挿入（iOS版のinsertTimeRangeに相当）
     */
    private fun insertSegment(
        segment: SegmentInfo,
        muxer: MediaMuxer,
        videoTrackIndex: Int,
        audioTrackIndex: Int,
        compositionTimeUs: Long
    ): Long {
        var extractor: MediaExtractor? = null

        try {
            extractor = MediaExtractor()
            extractor.setDataSource(segment.path)

            var maxDurationUs = 0L

            // ビデオトラックを処理
            if (segment.videoTrack != -1 && videoTrackIndex != -1) {
                val videoDuration = insertTrack(
                    extractor,
                    segment.videoTrack,
                    muxer,
                    videoTrackIndex,
                    compositionTimeUs,
                    isVideo = true
                )
                maxDurationUs = maxOf(maxDurationUs, videoDuration)
            }

            // オーディオトラックを処理
            if (segment.audioTrack != -1 && audioTrackIndex != -1) {
                val audioDuration = insertTrack(
                    extractor,
                    segment.audioTrack,
                    muxer,
                    audioTrackIndex,
                    compositionTimeUs,
                    isVideo = false
                )
                maxDurationUs = maxOf(maxDurationUs, audioDuration)
            }

            return maxDurationUs

        } finally {
            extractor?.release()
        }
    }

    /**
     * トラックデータを挿入（フレーム精度でのタイムスタンプ調整）
     */
    private fun insertTrack(
        extractor: MediaExtractor,
        trackIndex: Int,
        muxer: MediaMuxer,
        muxerTrackIndex: Int,
        baseTimeUs: Long,
        isVideo: Boolean
    ): Long {
        extractor.selectTrack(trackIndex)
        extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

        val bufferInfo = MediaCodec.BufferInfo()
        val buffer = ByteBuffer.allocate(BUFFER_SIZE)

        var sampleCount = 0
        var maxTimeUs = 0L
        var minTimeUs = Long.MAX_VALUE
        var firstSampleTimeUs = -1L

        val trackType = if (isVideo) "Video" else "Audio"

        while (true) {
            buffer.clear()
            val sampleSize = extractor.readSampleData(buffer, 0)

            if (sampleSize < 0) {
                // トラックの終端
                break
            }

            val sampleTimeUs = extractor.sampleTime
            if (sampleTimeUs < 0) {
                extractor.advance()
                continue
            }

            // 最初のサンプルのタイムスタンプを記録
            if (firstSampleTimeUs == -1L) {
                firstSampleTimeUs = sampleTimeUs
            }

            // タイムスタンプを正規化して調整
            // iOS版のCMTimeRangeの処理に相当
            val normalizedTimeUs = sampleTimeUs - firstSampleTimeUs
            val adjustedTimeUs = normalizedTimeUs + baseTimeUs

            bufferInfo.offset = 0
            bufferInfo.size = sampleSize
            bufferInfo.presentationTimeUs = adjustedTimeUs
            bufferInfo.flags = extractor.sampleFlags

            // 統計情報を更新
            maxTimeUs = maxOf(maxTimeUs, normalizedTimeUs)
            minTimeUs = minOf(minTimeUs, normalizedTimeUs)

            // サンプルを書き込み
            try {
                muxer.writeSampleData(muxerTrackIndex, buffer, bufferInfo)
                sampleCount++
            } catch (e: Exception) {
                Log.e(TAG, "insertTrack: Failed to write sample at ${adjustedTimeUs}us - ${e.message}")
                throw e
            }

            if (!extractor.advance()) {
                break
            }
        }

        extractor.unselectTrack(trackIndex)

        Log.i(TAG, "insertTrack: $trackType track inserted")
        Log.i(TAG, "  Samples: $sampleCount")
        Log.i(TAG, "  Duration: ${maxTimeUs}us (${maxTimeUs / MICROSECONDS_PER_SECOND}s)")
        Log.i(TAG, "  Time range: ${minTimeUs}us - ${maxTimeUs}us")

        return maxTimeUs
    }

    /**
     * レガシーメソッド - 後方互換性のため残す
     * 新規コードではcreateComposition()を使用すること
     */
    @Deprecated("Use createComposition() instead", ReplaceWith("createComposition(inputPaths, outputPath)"))
    fun composeVideos(inputPaths: List<String>, outputPath: String): Boolean {
        return createComposition(inputPaths, outputPath)
    }
}
