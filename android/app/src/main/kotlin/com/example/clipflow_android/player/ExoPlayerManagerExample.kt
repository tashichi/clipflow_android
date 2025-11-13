package com.example.clipflow_android.player

import android.content.Context
import androidx.media3.common.Player

/**
 * ExoPlayerManager Usage Example
 *
 * This file demonstrates how to use ExoPlayerManager for gapless video playback.
 */
class ExoPlayerManagerExample(private val context: Context) {

    /**
     * Example 1: Basic gapless playback with multiple videos
     */
    fun basicGaplessPlayback() {
        // Create player manager
        val playerManager = ExoPlayerManager(context)

        // Initialize player
        playerManager.initialize()

        // Set up event listener
        playerManager.addEventListener(object : ExoPlayerManager.PlayerEventListener {
            override fun onPlayerInitialized() {
                println("Player initialized successfully")
            }

            override fun onPlaylistChanged(itemCount: Int) {
                println("Playlist changed: $itemCount videos loaded")
            }

            override fun onPlaybackStateChanged(isPlaying: Boolean) {
                println("Playback state: ${if (isPlaying) "Playing" else "Paused"}")
            }

            override fun onMediaItemChanged(index: Int) {
                println("Now playing video segment: $index")
            }

            override fun onPlaybackCompleted() {
                println("Playback completed!")
            }

            override fun onError(message: String) {
                println("Error: $message")
            }
        })

        // Set playlist with multiple video segments
        val videoPaths = listOf(
            "/storage/emulated/0/ClipFlow/clip_001.mp4",
            "/storage/emulated/0/ClipFlow/clip_002.mp4",
            "/storage/emulated/0/ClipFlow/clip_003.mp4"
        )

        if (playerManager.setPlaylist(videoPaths)) {
            // Start playback
            playerManager.play()
        }

        // Don't forget to release when done
        // playerManager.release()
    }

    /**
     * Example 2: Playback controls
     */
    fun playbackControls() {
        val playerManager = ExoPlayerManager(context)
        playerManager.initialize()

        // Set playlist
        val videoPaths = listOf("/path/to/video1.mp4", "/path/to/video2.mp4")
        playerManager.setPlaylist(videoPaths)

        // Play
        playerManager.play()

        // Pause after 5 seconds (in real app, use Handler or coroutines)
        Thread.sleep(5000)
        playerManager.pause()

        // Seek to 10 seconds
        playerManager.seekTo(10000)

        // Resume playback
        playerManager.play()

        // Seek to specific video segment
        playerManager.seekToMediaItem(1, 0) // Jump to second video at position 0

        // Stop and reset
        playerManager.stop()

        // Release resources
        playerManager.release()
    }

    /**
     * Example 3: Advanced features
     */
    fun advancedFeatures() {
        val playerManager = ExoPlayerManager(context)
        playerManager.initialize()

        val videoPaths = listOf("/path/to/video1.mp4", "/path/to/video2.mp4")
        playerManager.setPlaylist(videoPaths)

        // Set repeat mode
        playerManager.setRepeatMode(Player.REPEAT_MODE_ALL) // Loop entire playlist

        // Set playback speed
        playerManager.setPlaybackSpeed(1.5f) // 1.5x speed

        // Get playback info
        val currentPos = playerManager.getCurrentPosition()
        val duration = playerManager.getDuration()
        val currentIndex = playerManager.getCurrentMediaItemIndex()
        val isPlaying = playerManager.isPlaying()

        println("Position: $currentPos / $duration ms")
        println("Current segment: $currentIndex")
        println("Is playing: $isPlaying")

        playerManager.play()
    }

    /**
     * Example 4: Dynamic playlist (adding videos on the fly)
     */
    fun dynamicPlaylist() {
        val playerManager = ExoPlayerManager(context)
        playerManager.initialize()

        // Start with initial playlist
        playerManager.setPlaylist(listOf("/path/to/video1.mp4"))
        playerManager.play()

        // Add more videos while playing (for continuous recording scenario)
        playerManager.addToPlaylist("/path/to/video2.mp4")
        playerManager.addToPlaylist("/path/to/video3.mp4")

        // Player will seamlessly continue to next videos
    }

    /**
     * Example 5: Attaching to PlayerView (for UI display)
     */
    fun attachToPlayerView() {
        val playerManager = ExoPlayerManager(context)
        playerManager.initialize()

        // Get the underlying ExoPlayer instance
        val exoPlayer = playerManager.getPlayer()

        // Attach to PlayerView (in your Activity/Fragment)
        // playerView.player = exoPlayer

        // Set playlist and play
        val videoPaths = listOf("/path/to/video1.mp4", "/path/to/video2.mp4")
        playerManager.setPlaylist(videoPaths)
        playerManager.play()
    }

    /**
     * Example 6: Monitoring playback progress
     */
    fun monitorProgress() {
        val playerManager = ExoPlayerManager(context)
        playerManager.initialize()

        // Set up detailed listener
        playerManager.addEventListener(object : ExoPlayerManager.PlayerEventListener {
            override fun onStateChanged(state: ExoPlayerManager.PlayerState) {
                when (state) {
                    ExoPlayerManager.PlayerState.IDLE ->
                        println("State: IDLE")
                    ExoPlayerManager.PlayerState.BUFFERING ->
                        println("State: BUFFERING")
                    ExoPlayerManager.PlayerState.READY ->
                        println("State: READY - Can start playback")
                    ExoPlayerManager.PlayerState.ENDED ->
                        println("State: ENDED - Playback finished")
                }
            }

            override fun onMediaItemChanged(index: Int) {
                println("Transitioned to video segment: $index")
                // This is called automatically during gapless transitions
            }
        })

        val videoPaths = listOf("/path/to/video1.mp4", "/path/to/video2.mp4")
        playerManager.setPlaylist(videoPaths)
        playerManager.play()
    }
}
