package com.example.clipflow_android

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import java.io.File
import java.nio.ByteBuffer

/**
 * VideoComposer - iOS AVComposition相当の動画合成クラス
 * 複数のVideoSegmentをシームレスに統合し、ギャップレス再生可能な動画を生成
 */
class VideoComposer(private val context: Context) {

    companion object {
        private const val TAG = "VideoComposer"
        private const val BUFFER_SIZE = 1024 * 1024  // 1MB
        private const val MICROSECONDS_PER_SECOND = 1_000_000L
    }

    /**
     * createComposition - iOS AVCompositionに相当するメソッド
     * 複数のVideoSegmentを統合して1つの動画を生成
     *
     * @param project プロジェクト（セグメントのリストを含む）
     * @param outputPath 出力ファイルパス
     * @param config 合成設定
     * @return CompositionResult
     */
    fun createComposition(
        project: Project,
        outputPath: String,
        config: CompositionConfiguration = CompositionConfiguration.defaultPortrait()
    ): CompositionResult {
        Log.d(TAG, "Starting composition for project: ${project.name}")
        Log.d(TAG, "Segments count: ${project.segments.size}")
        Log.d(TAG, "Output path: $outputPath")

        // バリデーション
        if (project.segments.isEmpty()) {
            return CompositionResult.Failure(
                CompositionError.INVALID_SEGMENTS,
                "No segments in project"
            )
        }

        if (!project.validateSegments()) {
            return CompositionResult.Failure(
                CompositionError.FILE_NOT_FOUND,
                "Some segment files not found"
            )
        }

        var muxer: MediaMuxer? = null
        val startTime = System.currentTimeMillis()

        try {
            // 出力ディレクトリの作成
            val outputFile = File(outputPath)
            outputFile.parentFile?.mkdirs()

            // 最初のセグメントからトラック情報を取得
            val trackInfoList = extractTrackInfo(project.segments[0].filePath)

            val videoTrackInfo = trackInfoList.find { it.isVideo() }
                ?: return CompositionResult.Failure(
                    CompositionError.UNSUPPORTED_FORMAT,
                    "No video track found"
                )

            val audioTrackInfo = trackInfoList.find { it.isAudio() }

            Log.d(TAG, "Video track: ${videoTrackInfo.mimeType}, ${videoTrackInfo.width}x${videoTrackInfo.height}")
            if (audioTrackInfo != null) {
                Log.d(TAG, "Audio track: ${audioTrackInfo.mimeType}, ${audioTrackInfo.sampleRate}Hz")
            }

            // Muxer作成とトラック追加
            muxer = MediaMuxer(outputPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            // ビデオトラックのフォーマット作成
            val videoFormat = createVideoFormat(videoTrackInfo, config)
            val muxerVideoTrack = muxer.addTrack(videoFormat)

            // オーディオトラックのフォーマット作成
            var muxerAudioTrack = -1
            if (config.enableAudio && audioTrackInfo != null) {
                val audioFormat = createAudioFormat(audioTrackInfo, config)
                muxerAudioTrack = muxer.addTrack(audioFormat)
            }

            // 向き補正
            if (config.autoOrientationCorrection) {
                val rotation = detectRotation(videoTrackInfo, project.segments[0].transform)
                muxer.setOrientationHint(rotation)
                Log.d(TAG, "Orientation hint set to: $rotation degrees")
            }

            muxer.start()
            Log.d(TAG, "Muxer started successfully")

            // セグメントを順次統合
            var currentTimeUs = 0L
            var totalDuration = 0L

            project.segments.forEachIndexed { index, segment ->
                Log.d(TAG, "Processing segment ${index + 1}/${project.segments.size}: ${segment.filePath}")

                val segmentDuration = mergeSegment(
                    segment = segment,
                    muxer = muxer,
                    muxerVideoTrack = muxerVideoTrack,
                    muxerAudioTrack = muxerAudioTrack,
                    baseTimeUs = currentTimeUs,
                    config = config
                )

                currentTimeUs += segmentDuration
                totalDuration += segmentDuration

                Log.d(TAG, "Segment merged. Duration: ${segmentDuration}us, Total: ${totalDuration}us")
            }

            // Muxer終了
            muxer.stop()
            muxer.release()
            muxer = null

            val fileSize = outputFile.length()
            val elapsedTime = System.currentTimeMillis() - startTime

            Log.d(TAG, "Composition completed successfully")
            Log.d(TAG, "Total duration: ${totalDuration}us (${totalDuration / MICROSECONDS_PER_SECOND}s)")
            Log.d(TAG, "File size: $fileSize bytes")
            Log.d(TAG, "Elapsed time: ${elapsedTime}ms")

            return CompositionResult.Success(
                outputPath = outputPath,
                duration = totalDuration,
                fileSize = fileSize
            )

        } catch (e: Exception) {
            Log.e(TAG, "Composition failed", e)

            try {
                muxer?.release()
            } catch (ignored: Exception) {
            }

            // エラー分類
            val error = when {
                e.message?.contains("No space left") == true -> CompositionError.INSUFFICIENT_STORAGE
                e is IllegalStateException -> CompositionError.ENCODING_ERROR
                e is IllegalArgumentException -> CompositionError.INVALID_SEGMENTS
                else -> CompositionError.UNKNOWN_ERROR
            }

            return CompositionResult.Failure(error, e.message ?: "Unknown error")
        }
    }

    /**
     * mergeSegment - 1つのセグメントをMuxerに統合
     */
    private fun mergeSegment(
        segment: VideoSegment,
        muxer: MediaMuxer,
        muxerVideoTrack: Int,
        muxerAudioTrack: Int,
        baseTimeUs: Long,
        config: CompositionConfiguration
    ): Long {
        val extractor = MediaExtractor()
        extractor.setDataSource(segment.filePath)

        var maxDuration = 0L

        try {
            // ビデオトラックとオーディオトラックを統合
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue

                val duration = when {
                    mime.startsWith("video/") -> {
                        copyTrack(
                            extractor = extractor,
                            trackIndex = i,
                            muxer = muxer,
                            muxerTrackIndex = muxerVideoTrack,
                            baseTimeUs = baseTimeUs,
                            segment = segment
                        )
                    }
                    mime.startsWith("audio/") && muxerAudioTrack != -1 && config.enableAudio -> {
                        copyTrack(
                            extractor = extractor,
                            trackIndex = i,
                            muxer = muxer,
                            muxerTrackIndex = muxerAudioTrack,
                            baseTimeUs = baseTimeUs,
                            segment = segment
                        )
                    }
                    else -> 0L
                }

                maxDuration = maxOf(maxDuration, duration)
            }

            return maxDuration

        } finally {
            extractor.release()
        }
    }

    /**
     * copyTrack - トラックデータをコピー（タイムスタンプ調整付き）
     */
    private fun copyTrack(
        extractor: MediaExtractor,
        trackIndex: Int,
        muxer: MediaMuxer,
        muxerTrackIndex: Int,
        baseTimeUs: Long,
        segment: VideoSegment
    ): Long {
        extractor.selectTrack(trackIndex)

        // セグメントの開始位置にシーク
        val startOffset = segment.getStartOffset()
        if (startOffset > 0) {
            extractor.seekTo(startOffset, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        } else {
            extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        }

        val bufferInfo = MediaCodec.BufferInfo()
        val buffer = ByteBuffer.allocate(BUFFER_SIZE)

        var sampleCount = 0
        var maxTimeUs = 0L
        val segmentDuration = segment.getEffectiveDuration()

        while (true) {
            buffer.clear()
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break

            val sampleTime = extractor.sampleTime
            if (sampleTime < 0) {
                extractor.advance()
                continue
            }

            // セグメントの範囲外の場合はスキップ
            if (segmentDuration > 0 && sampleTime > startOffset + segmentDuration) {
                break
            }

            // タイムスタンプを調整してシームレスに統合
            val adjustedTime = (sampleTime - startOffset) + baseTimeUs

            bufferInfo.offset = 0
            bufferInfo.size = sampleSize
            bufferInfo.presentationTimeUs = adjustedTime
            bufferInfo.flags = extractor.sampleFlags

            maxTimeUs = maxOf(maxTimeUs, sampleTime - startOffset)

            muxer.writeSampleData(muxerTrackIndex, buffer, bufferInfo)
            sampleCount++

            extractor.advance()
        }

        Log.d(TAG, "Copied $sampleCount samples from track $trackIndex, duration: ${maxTimeUs}us")
        extractor.unselectTrack(trackIndex)

        return maxTimeUs
    }

    /**
     * extractTrackInfo - トラック情報を抽出
     */
    private fun extractTrackInfo(filePath: String): List<TrackInfo> {
        val extractor = MediaExtractor()
        extractor.setDataSource(filePath)

        val trackInfoList = mutableListOf<TrackInfo>()

        try {
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue

                val trackInfo = TrackInfo(
                    trackIndex = i,
                    mimeType = mime,
                    duration = format.getLongOrDefault(MediaFormat.KEY_DURATION, 0L),
                    bitRate = format.getIntegerOrDefault(MediaFormat.KEY_BIT_RATE, 0),
                    width = format.getIntegerOrDefault(MediaFormat.KEY_WIDTH, 0),
                    height = format.getIntegerOrDefault(MediaFormat.KEY_HEIGHT, 0),
                    rotation = format.getIntegerOrDefault(MediaFormat.KEY_ROTATION, 0),
                    sampleRate = format.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, 0),
                    channelCount = format.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 0)
                )

                trackInfoList.add(trackInfo)
            }

            return trackInfoList

        } finally {
            extractor.release()
        }
    }

    /**
     * createVideoFormat - ビデオフォーマット作成
     */
    private fun createVideoFormat(
        trackInfo: TrackInfo,
        config: CompositionConfiguration
    ): MediaFormat {
        val format = MediaFormat.createVideoFormat(
            trackInfo.mimeType,
            trackInfo.width,
            trackInfo.height
        )

        // ビットレート設定
        format.setInteger(MediaFormat.KEY_BIT_RATE, config.videoBitRate)
        format.setInteger(MediaFormat.KEY_FRAME_RATE, config.frameRate)

        // I-Frameインターバル
        format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)

        return format
    }

    /**
     * createAudioFormat - オーディオフォーマット作成
     */
    private fun createAudioFormat(
        trackInfo: TrackInfo,
        config: CompositionConfiguration
    ): MediaFormat {
        val format = MediaFormat.createAudioFormat(
            trackInfo.mimeType,
            config.audioSampleRate,
            config.audioChannels
        )

        format.setInteger(MediaFormat.KEY_BIT_RATE, config.audioBitRate)

        return format
    }

    /**
     * detectRotation - 動画の回転を検出
     */
    private fun detectRotation(trackInfo: TrackInfo, transform: VideoTransform): Int {
        // トラック情報からの回転とトランスフォームの回転を組み合わせ
        val totalRotation = (trackInfo.rotation + transform.rotation) % 360
        return totalRotation
    }

    /**
     * レガシー互換メソッド - 既存のFlutterコードとの互換性のため
     */
    @Deprecated("Use createComposition instead")
    fun composeVideos(inputPaths: List<String>, outputPath: String): Boolean {
        // VideoSegmentのリストを作成
        val segments = inputPaths.map { path ->
            VideoSegment(filePath = path)
        }.toMutableList()

        // プロジェクトを作成
        val project = Project(
            name = "Legacy Composition",
            segments = segments
        )

        // 合成実行
        val result = createComposition(project, outputPath)

        return result is CompositionResult.Success
    }
}

/**
 * MediaFormat拡張関数
 */
private fun MediaFormat.getIntegerOrDefault(key: String, default: Int): Int {
    return try {
        if (containsKey(key)) getInteger(key) else default
    } catch (e: Exception) {
        default
    }
}

private fun MediaFormat.getLongOrDefault(key: String, default: Long): Long {
    return try {
        if (containsKey(key)) getLong(key) else default
    } catch (e: Exception) {
        default
    }
}