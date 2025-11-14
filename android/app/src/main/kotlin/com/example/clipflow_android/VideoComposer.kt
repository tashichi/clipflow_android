package com.example.clipflow_android

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File

class VideoComposer(private val context: Context) {

    /**
     * iOS版 createComposition() の完全移植
     *
     * 処理フロー:
     * 1. AVMutableComposition作成 → MediaMuxer作成
     * 2. videoTrack、audioTrack追加 → addTrack()
     * 3. セグメントをorder順にソート → VideoSegment.sorted()
     * 4. 各セグメントに対して:
     *    - ファイルURLを構築 → File(path)
     *    - AVURLAsset作成 → MediaExtractor
     *    - トラック取得 → getTrackFormat()
     *    - 時間範囲を追加 → copyTrackWithTimeRange()
     *    - 向き情報取得 → VideoSegment.orientation
     * 5. currentTimeを累積 → baseTimeUs
     * 6. 動画の向き補正実装 → setOrientationHint()
     */
    fun createComposition(segments: List<VideoSegment>, outputPath: String): Boolean {
        var muxer: MediaMuxer? = null

        try {
            println("VideoComposer: === createComposition START ===")
            println("VideoComposer: Segments count: ${segments.size}")

            // 3. セグメントをorder順にソート（iOS版と同じ）
            val sortedSegments = segments.sorted()

            sortedSegments.forEachIndexed { index, segment ->
                println("VideoComposer: Segment[$index] - order:${segment.order}, path:${segment.filePath}, duration:${segment.duration}us, orientation:${segment.orientation}°")
            }

            if (sortedSegments.isEmpty()) {
                println("VideoComposer: No segments to compose")
                return false
            }

            // 1. AVMutableComposition作成（Android版: MediaMuxer）
            // 最初のセグメントからフォーマット情報を取得
            val firstSegment = sortedSegments[0]
            val firstExtractor = MediaExtractor()
            firstExtractor.setDataSource(firstSegment.filePath)

            var videoFormat: MediaFormat? = null
            var audioFormat: MediaFormat? = null
            var hasAudio = false

            // AVAssetTrack取得（iOS版）→ MediaExtractor.getTrackFormat()
            for (i in 0 until firstExtractor.trackCount) {
                val format = firstExtractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue

                when {
                    mime.startsWith("video/") && videoFormat == null -> {
                        videoFormat = format
                        println("VideoComposer: Found video track: $mime")
                    }
                    mime.startsWith("audio/") && audioFormat == null -> {
                        audioFormat = format
                        hasAudio = true
                        println("VideoComposer: Found audio track: $mime")
                    }
                }
            }
            firstExtractor.release()

            if (videoFormat == null) {
                println("VideoComposer: No video track found in first segment")
                return false
            }

            // 2. videoTrack、audioTrack追加（iOS版 addMutableTrack）
            muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxerVideoTrack = muxer.addTrack(videoFormat)
            val muxerAudioTrack = if (hasAudio) muxer.addTrack(audioFormat!!) else -1

            println("VideoComposer: Video track index: $muxerVideoTrack")
            if (hasAudio) {
                println("VideoComposer: Audio track index: $muxerAudioTrack")
            }

            // 6. 動画の向き補正実装（iOS版 preferredTransform）
            // 最初のセグメントの向きを使用
            val orientationHint = firstSegment.orientation
            if (orientationHint != 0) {
                muxer.setOrientationHint(orientationHint)
                println("VideoComposer: Set orientation hint: ${orientationHint}°")
            }

            muxer.start()
            println("VideoComposer: Muxer started")

            // 5. currentTimeを累積（iOS版 currentTime）
            var currentTimeUs = 0L

            // 4. 各セグメントに対して処理
            for ((index, segment) in sortedSegments.withIndex()) {
                println("VideoComposer: ========================================")
                println("VideoComposer: Processing segment ${index + 1}/${sortedSegments.size}")
                println("VideoComposer: - Order: ${segment.order}")
                println("VideoComposer: - File: ${segment.filePath}")
                println("VideoComposer: - BaseTime: ${currentTimeUs}us")

                // ファイルURLを構築（iOS版 URL(fileURLWithPath:)）
                val file = File(segment.filePath)
                if (!file.exists()) {
                    println("VideoComposer: ERROR - File not found: ${segment.filePath}")
                    continue
                }

                // AVURLAsset作成（iOS版）→ MediaExtractor
                val extractor = MediaExtractor()
                extractor.setDataSource(segment.filePath)

                var segmentDuration = 0L

                // トラック取得と時間範囲を追加（iOS版 insertTimeRange）
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: continue

                    if (mime.startsWith("video/")) {
                        val duration = copyTrackWithTimeRange(
                            extractor, i, muxer, muxerVideoTrack, currentTimeUs, segment
                        )
                        segmentDuration = maxOf(segmentDuration, duration)
                    } else if (mime.startsWith("audio/") && hasAudio) {
                        val duration = copyTrackWithTimeRange(
                            extractor, i, muxer, muxerAudioTrack, currentTimeUs, segment
                        )
                        segmentDuration = maxOf(segmentDuration, duration)
                    }
                }

                extractor.release()

                // currentTime累積（iOS版 currentTime += segment.duration）
                currentTimeUs += segmentDuration
                println("VideoComposer: Segment complete - Duration: ${segmentDuration}us, Total: ${currentTimeUs}us")
            }

            muxer.stop()
            muxer.release()

            println("VideoComposer: === createComposition COMPLETE ===")
            println("VideoComposer: Output: $outputPath")
            println("VideoComposer: Total duration: ${currentTimeUs}us (${currentTimeUs / 1000}ms)")

            return true

        } catch (e: Exception) {
            e.printStackTrace()
            println("VideoComposer: ERROR in createComposition: ${e.message}")

            try {
                muxer?.release()
            } catch (ignored: Exception) {
            }

            return false
        }
    }

    /**
     * iOS版 insertTimeRange の実装
     * セグメントの時間範囲をトラックに追加
     */
    private fun copyTrackWithTimeRange(
        extractor: MediaExtractor,
        trackIndex: Int,
        muxer: MediaMuxer,
        muxerTrackIndex: Int,
        baseTimeUs: Long,
        segment: VideoSegment
    ): Long {
        extractor.selectTrack(trackIndex)
        extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

        val bufferInfo = MediaCodec.BufferInfo()
        val buffer = java.nio.ByteBuffer.allocate(1024 * 1024)

        var sampleCount = 0
        var maxTimeUs = 0L

        while (true) {
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break

            val sampleTime = extractor.sampleTime
            if (sampleTime < 0) {
                extractor.advance()
                continue
            }

            bufferInfo.offset = 0
            bufferInfo.size = sampleSize
            bufferInfo.presentationTimeUs = sampleTime + baseTimeUs
            bufferInfo.flags = extractor.sampleFlags

            maxTimeUs = maxOf(maxTimeUs, sampleTime)

            muxer.writeSampleData(muxerTrackIndex, buffer, bufferInfo)
            sampleCount++

            extractor.advance()
        }

        val trackType = if (extractor.getTrackFormat(trackIndex)
                .getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) "Video" else "Audio"
        println("VideoComposer:   $trackType track - Copied $sampleCount samples, duration: ${maxTimeUs}us")

        extractor.unselectTrack(trackIndex)

        return maxTimeUs
    }

    /**
     * 既存のcomposeVideos()メソッド（後方互換性のため残す）
     */
    fun composeVideos(inputPaths: List<String>, outputPath: String): Boolean {
        var muxer: MediaMuxer? = null
        
        try {
            // 入力ファイルの存在確認
            for (path in inputPaths) {
                val file = File(path)
                if (!file.exists()) {
                    println("VideoComposer: File not found: $path")
                    return false
                }
                println("VideoComposer: File exists: $path (${file.length()} bytes)")
            }
            
            // 最初のファイルからフォーマット情報を取得
            val firstExtractor = MediaExtractor()
            firstExtractor.setDataSource(inputPaths[0])
            
            var videoFormat: MediaFormat? = null
            var audioFormat: MediaFormat? = null
            
            for (i in 0 until firstExtractor.trackCount) {
                val format = firstExtractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                
                when {
                    mime.startsWith("video/") && videoFormat == null -> {
                        videoFormat = format
                        println("VideoComposer: Found video track: $mime")
                    }
                    mime.startsWith("audio/") && audioFormat == null -> {
                        audioFormat = format
                        println("VideoComposer: Found audio track: $mime")
                    }
                }
            }
            firstExtractor.release()
            
            if (videoFormat == null) {
                println("VideoComposer: No video track found")
                return false
            }
            
            // Muxer作成
            muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxerVideoTrack = muxer.addTrack(videoFormat)
            val muxerAudioTrack = if (audioFormat != null) muxer.addTrack(audioFormat) else -1
            
            // 回転情報を設定（縦画面対応）
            muxer.setOrientationHint(90)
            
            muxer.start()
            println("VideoComposer: Muxer started")
            
            var currentTimeUs = 0L
            
            // 各ファイルをコピー
            for ((index, inputPath) in inputPaths.withIndex()) {
                println("VideoComposer: Processing file ${index + 1}/${inputPaths.size}, baseTime: $currentTimeUs")
                
                val extractor = MediaExtractor()
                extractor.setDataSource(inputPath)
                
                var maxDuration = 0L
                
                // ビデオトラックとオーディオトラックをコピー
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                    
                    if (mime.startsWith("video/")) {
                        val duration = copyTrack(extractor, i, muxer, muxerVideoTrack, currentTimeUs)
                        maxDuration = maxOf(maxDuration, duration)
                    } else if (mime.startsWith("audio/") && muxerAudioTrack != -1) {
                        val duration = copyTrack(extractor, i, muxer, muxerAudioTrack, currentTimeUs)
                        maxDuration = maxOf(maxDuration, duration)
                    }
                }
                
                extractor.release()
                currentTimeUs += maxDuration
            }
            
            muxer.stop()
            muxer.release()
            println("VideoComposer: Composition complete: $outputPath")
            
            return true
            
        } catch (e: Exception) {
            e.printStackTrace()
            println("VideoComposer: Error: ${e.message}")
            
            try {
                muxer?.release()  // stop()を削除
            } catch (ignored: Exception) {
            }
            
            return false
        }
    }
    
    private fun copyTrack(
        extractor: MediaExtractor, 
        trackIndex: Int, 
        muxer: MediaMuxer, 
        muxerTrackIndex: Int,
        baseTimeUs: Long
    ): Long {
        extractor.selectTrack(trackIndex)
        extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        
        val bufferInfo = MediaCodec.BufferInfo()
        val buffer = java.nio.ByteBuffer.allocate(1024 * 1024)
        
        var sampleCount = 0
        var maxTimeUs = 0L
        
        while (true) {
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break
            
            val sampleTime = extractor.sampleTime
            if (sampleTime < 0) {
                extractor.advance()
                continue
            }
            
            bufferInfo.offset = 0
            bufferInfo.size = sampleSize
            bufferInfo.presentationTimeUs = sampleTime + baseTimeUs
            bufferInfo.flags = extractor.sampleFlags
            
            maxTimeUs = maxOf(maxTimeUs, sampleTime)
            
            muxer.writeSampleData(muxerTrackIndex, buffer, bufferInfo)
            sampleCount++
            
            extractor.advance()
        }
        
        println("VideoComposer: Copied $sampleCount samples, duration: $maxTimeUs us")
        extractor.unselectTrack(trackIndex)
        
        return maxTimeUs
    }
}