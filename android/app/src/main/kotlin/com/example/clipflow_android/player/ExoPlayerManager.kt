package com.example.clipflow_android.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ConcatenatingMediaSource2
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DataSource
import java.io.File

/**
 * ExoPlayerManager - Manages ExoPlayer for gapless video playback
 *
 * Features:
 * - Gapless playback of multiple video segments using ConcatenatingMediaSource2
 * - Playback controls (play, pause, seek, stop)
 * - Event listener management
 * - Memory-efficient implementation with proper resource cleanup
 * - Error handling and state monitoring
 */
class ExoPlayerManager(private val context: Context) {

    // ExoPlayer instance
    private var exoPlayer: ExoPlayer? = null

    // Data source factory for creating MediaSource
    private lateinit var dataSourceFactory: DataSource.Factory

    // Current playlist of media items
    private val mediaItems = mutableListOf<MediaItem>()

    // Listener callbacks
    private val listeners = mutableListOf<PlayerEventListener>()

    // Player state tracking
    @Volatile
    private var isInitialized = false

    /**
     * Initialize ExoPlayer with optimal settings for gapless playback
     */
    fun initialize() {
        if (isInitialized) {
            return
        }

        try {
            // Create data source factory
            dataSourceFactory = DefaultDataSource.Factory(context)

            // Create ExoPlayer with optimized settings
            exoPlayer = ExoPlayer.Builder(context)
                .setSeekBackIncrementMs(5000)  // 5 second skip back
                .setSeekForwardIncrementMs(5000)  // 5 second skip forward
                .build()
                .apply {
                    // Enable gapless playback
                    // Media3 automatically handles gapless playback when using MediaItem playlist

                    // Set video scaling mode for consistent playback
                    videoScalingMode = Player.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING

                    // Set repeat mode (can be changed later)
                    repeatMode = Player.REPEAT_MODE_OFF

                    // Add player listener for event monitoring
                    addListener(createPlayerListener())
                }

            isInitialized = true
            notifyInitialized()

        } catch (e: Exception) {
            e.printStackTrace()
            notifyError("Failed to initialize ExoPlayer: ${e.message}")
        }
    }

    /**
     * Set playlist with multiple video segments for gapless playback
     *
     * @param videoPaths List of video file paths
     * @return true if playlist was set successfully
     */
    fun setPlaylist(videoPaths: List<String>): Boolean {
        if (!isInitialized) {
            initialize()
        }

        try {
            // Clear existing playlist
            mediaItems.clear()

            // Validate and create MediaItems
            for (path in videoPaths) {
                val file = File(path)
                if (!file.exists()) {
                    notifyError("Video file not found: $path")
                    return false
                }

                val mediaItem = MediaItem.Builder()
                    .setUri(Uri.fromFile(file))
                    .build()

                mediaItems.add(mediaItem)
            }

            if (mediaItems.isEmpty()) {
                notifyError("No valid video files provided")
                return false
            }

            // Set media items to player for gapless playback
            // Media3 automatically uses ConcatenatingMediaSource2 internally
            exoPlayer?.setMediaItems(mediaItems)

            // Prepare the player (loads media and prepares for playback)
            exoPlayer?.prepare()

            notifyPlaylistChanged(videoPaths.size)
            return true

        } catch (e: Exception) {
            e.printStackTrace()
            notifyError("Failed to set playlist: ${e.message}")
            return false
        }
    }

    /**
     * Add a single video to the end of the playlist
     *
     * @param videoPath Path to video file
     */
    fun addToPlaylist(videoPath: String) {
        if (!isInitialized) {
            initialize()
        }

        try {
            val file = File(videoPath)
            if (!file.exists()) {
                notifyError("Video file not found: $videoPath")
                return
            }

            val mediaItem = MediaItem.Builder()
                .setUri(Uri.fromFile(file))
                .build()

            mediaItems.add(mediaItem)
            exoPlayer?.addMediaItem(mediaItem)

        } catch (e: Exception) {
            e.printStackTrace()
            notifyError("Failed to add video to playlist: ${e.message}")
        }
    }

    /**
     * Start or resume playback
     */
    fun play() {
        exoPlayer?.let {
            it.playWhenReady = true
            notifyPlaybackStateChanged(true)
        } ?: run {
            notifyError("Player not initialized")
        }
    }

    /**
     * Pause playback
     */
    fun pause() {
        exoPlayer?.let {
            it.playWhenReady = false
            notifyPlaybackStateChanged(false)
        }
    }

    /**
     * Stop playback and reset position
     */
    fun stop() {
        exoPlayer?.let {
            it.stop()
            it.seekTo(0)
            notifyPlaybackStateChanged(false)
        }
    }

    /**
     * Seek to specific position in milliseconds
     *
     * @param positionMs Position in milliseconds
     */
    fun seekTo(positionMs: Long) {
        exoPlayer?.seekTo(positionMs)
    }

    /**
     * Seek to specific media item (video segment)
     *
     * @param index Media item index
     * @param positionMs Position within that media item (optional)
     */
    fun seekToMediaItem(index: Int, positionMs: Long = 0) {
        exoPlayer?.let {
            if (index >= 0 && index < it.mediaItemCount) {
                it.seekTo(index, positionMs)
            } else {
                notifyError("Invalid media item index: $index")
            }
        }
    }

    /**
     * Get current playback position in milliseconds
     */
    fun getCurrentPosition(): Long {
        return exoPlayer?.currentPosition ?: 0
    }

    /**
     * Get total duration in milliseconds
     */
    fun getDuration(): Long {
        return exoPlayer?.duration ?: 0
    }

    /**
     * Get current media item index
     */
    fun getCurrentMediaItemIndex(): Int {
        return exoPlayer?.currentMediaItemIndex ?: 0
    }

    /**
     * Check if player is currently playing
     */
    fun isPlaying(): Boolean {
        return exoPlayer?.isPlaying ?: false
    }

    /**
     * Get the ExoPlayer instance (for advanced usage, e.g., attaching to PlayerView)
     */
    fun getPlayer(): ExoPlayer? {
        return exoPlayer
    }

    /**
     * Set repeat mode
     *
     * @param mode Player.REPEAT_MODE_OFF, REPEAT_MODE_ONE, or REPEAT_MODE_ALL
     */
    fun setRepeatMode(mode: Int) {
        exoPlayer?.repeatMode = mode
    }

    /**
     * Set playback speed
     *
     * @param speed Playback speed (1.0 = normal, 0.5 = half speed, 2.0 = double speed)
     */
    fun setPlaybackSpeed(speed: Float) {
        exoPlayer?.setPlaybackSpeed(speed)
    }

    /**
     * Add event listener
     */
    fun addEventListener(listener: PlayerEventListener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener)
        }
    }

    /**
     * Remove event listener
     */
    fun removeEventListener(listener: PlayerEventListener) {
        listeners.remove(listener)
    }

    /**
     * Release player resources
     * IMPORTANT: Call this when done to prevent memory leaks
     */
    fun release() {
        try {
            exoPlayer?.release()
            exoPlayer = null
            mediaItems.clear()
            listeners.clear()
            isInitialized = false
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // ========================================
    // Internal Methods
    // ========================================

    /**
     * Create ExoPlayer event listener
     */
    private fun createPlayerListener(): Player.Listener {
        return object : Player.Listener {

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_IDLE -> {
                        notifyStateChanged(PlayerState.IDLE)
                    }
                    Player.STATE_BUFFERING -> {
                        notifyStateChanged(PlayerState.BUFFERING)
                    }
                    Player.STATE_READY -> {
                        notifyStateChanged(PlayerState.READY)
                    }
                    Player.STATE_ENDED -> {
                        notifyStateChanged(PlayerState.ENDED)
                        notifyPlaybackCompleted()
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                notifyPlaybackStateChanged(isPlaying)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val index = exoPlayer?.currentMediaItemIndex ?: 0
                notifyMediaItemChanged(index)
            }

            override fun onPlayerError(error: PlaybackException) {
                notifyError("Playback error: ${error.message}")
            }
        }
    }

    // ========================================
    // Notification Methods
    // ========================================

    private fun notifyInitialized() {
        listeners.forEach { it.onPlayerInitialized() }
    }

    private fun notifyPlaylistChanged(itemCount: Int) {
        listeners.forEach { it.onPlaylistChanged(itemCount) }
    }

    private fun notifyPlaybackStateChanged(isPlaying: Boolean) {
        listeners.forEach { it.onPlaybackStateChanged(isPlaying) }
    }

    private fun notifyStateChanged(state: PlayerState) {
        listeners.forEach { it.onStateChanged(state) }
    }

    private fun notifyMediaItemChanged(index: Int) {
        listeners.forEach { it.onMediaItemChanged(index) }
    }

    private fun notifyPlaybackCompleted() {
        listeners.forEach { it.onPlaybackCompleted() }
    }

    private fun notifyError(message: String) {
        listeners.forEach { it.onError(message) }
    }

    // ========================================
    // Interfaces and Enums
    // ========================================

    /**
     * Player state enum
     */
    enum class PlayerState {
        IDLE,       // Player is idle, not prepared
        BUFFERING,  // Player is buffering data
        READY,      // Player is ready to play
        ENDED       // Playback has ended
    }

    /**
     * Player event listener interface
     */
    interface PlayerEventListener {
        /**
         * Called when player is initialized
         */
        fun onPlayerInitialized() {}

        /**
         * Called when playlist is changed
         *
         * @param itemCount Number of items in playlist
         */
        fun onPlaylistChanged(itemCount: Int) {}

        /**
         * Called when playback state changes (playing/paused)
         *
         * @param isPlaying true if playing, false if paused
         */
        fun onPlaybackStateChanged(isPlaying: Boolean) {}

        /**
         * Called when player state changes
         *
         * @param state Current player state
         */
        fun onStateChanged(state: PlayerState) {}

        /**
         * Called when current media item changes (e.g., transitioning to next video)
         *
         * @param index Current media item index
         */
        fun onMediaItemChanged(index: Int) {}

        /**
         * Called when playback completes
         */
        fun onPlaybackCompleted() {}

        /**
         * Called when an error occurs
         *
         * @param message Error message
         */
        fun onError(message: String) {}
    }
}
