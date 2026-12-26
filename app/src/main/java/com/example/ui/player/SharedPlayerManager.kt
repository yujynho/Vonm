package com.example.ui.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.ui.components.PlayerFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks active standalone Miniplayer overlays (e.g. Onlyhaven / Pawchive video previews)
 * using unique owner tokens so the bottom navigation bar reliably fades out while any video
 * preview is active and never gets stuck visible or hidden across recompositions or swipes.
 */
object VideoPlaybackOverlayTracker {
    private val lock = Any()
    private val activeTokens = HashSet<Any>()
    private val _isAnyMiniplayerActive = MutableStateFlow(false)
    val isAnyMiniplayerActive: StateFlow<Boolean> = _isAnyMiniplayerActive.asStateFlow()

    fun setMiniplayerActive(token: Any, active: Boolean) {
        val hasActive = synchronized(lock) {
            if (active) {
                activeTokens.add(token)
            } else {
                activeTokens.remove(token)
            }
            activeTokens.isNotEmpty()
        }
        _isAnyMiniplayerActive.value = hasActive
    }
}

class SharedPlayerManager(private val context: Context) {
    private var _exoPlayer: ExoPlayer? = null

    private val playbackCallbackLock = Any()
    private var pendingOnPlaybackStarted: (() -> Unit)? = null
    private var sawFreshMediaTransitionOrBuffer: Boolean = true

    private val actualPlaybackListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            synchronized(playbackCallbackLock) {
                if (pendingOnPlaybackStarted != null) {
                    sawFreshMediaTransitionOrBuffer = true
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_BUFFERING || playbackState == Player.STATE_IDLE) {
                synchronized(playbackCallbackLock) {
                    if (pendingOnPlaybackStarted != null) {
                        sawFreshMediaTransitionOrBuffer = true
                    }
                }
            } else if (playbackState == Player.STATE_READY) {
                val player = _exoPlayer
                if (player != null && player.isPlaying) {
                    dispatchPendingPlaybackStartedIfReady(fromRenderedFirstFrame = false)
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                val player = _exoPlayer
                if (player != null && player.playbackState == Player.STATE_READY) {
                    dispatchPendingPlaybackStartedIfReady(fromRenderedFirstFrame = false)
                }
            }
        }

        override fun onRenderedFirstFrame() {
            val player = _exoPlayer
            if (player != null &&
                player.playWhenReady &&
                player.playbackState != Player.STATE_IDLE &&
                player.playbackState != Player.STATE_ENDED
            ) {
                dispatchPendingPlaybackStartedIfReady(fromRenderedFirstFrame = true)
            }
        }
    }

    private fun dispatchPendingPlaybackStartedIfReady(fromRenderedFirstFrame: Boolean) {
        val callback = synchronized(playbackCallbackLock) {
            val cb = pendingOnPlaybackStarted ?: return
            if (!fromRenderedFirstFrame && !sawFreshMediaTransitionOrBuffer) {
                return
            }
            pendingOnPlaybackStarted = null
            sawFreshMediaTransitionOrBuffer = true
            cb
        }
        callback()
    }

    /**
     * Registers a one-shot callback that runs strictly when the player actually starts playing
     * the upcoming media (after buffering/preparation succeeds or the first frame renders).
     * Never fires if resolution fails, is canceled, or playback errors before starting.
     */
    fun armOnActualPlaybackStarted(
        requireFreshPrepare: Boolean = true,
        onStarted: () -> Unit
    ) {
        synchronized(playbackCallbackLock) {
            pendingOnPlaybackStarted = onStarted
            sawFreshMediaTransitionOrBuffer = !requireFreshPrepare
        }
    }

    fun clearPendingPlaybackStarted() {
        synchronized(playbackCallbackLock) {
            pendingOnPlaybackStarted = null
            sawFreshMediaTransitionOrBuffer = true
        }
    }

    @OptIn(UnstableApi::class)
    fun getPlayer(): ExoPlayer {
        val existing = _exoPlayer
        if (existing != null) return existing

        val newPlayer = PlayerFactory.createPlayer(context)
        newPlayer.addListener(actualPlaybackListener)
        _exoPlayer = newPlayer
        return newPlayer
    }

    fun stopPlayer() {
        clearPendingPlaybackStarted()
        com.example.ui.components.PlayerSessionTracker.clearSession(_exoPlayer)
        _exoPlayer?.stop()
        _exoPlayer?.clearMediaItems()
    }

    fun release() {
        clearPendingPlaybackStarted()
        com.example.ui.components.PlayerSessionTracker.clearSession(_exoPlayer)
        _exoPlayer?.removeListener(actualPlaybackListener)
        _exoPlayer?.release()
        _exoPlayer = null
    }
}
