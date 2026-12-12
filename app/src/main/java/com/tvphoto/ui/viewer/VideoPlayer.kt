package com.tvphoto.ui.viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView

/**
 * The viewer's one handle on the player it built: seek, and read where it is.
 *
 * The player lives inside [VideoPlayer] and is rebuilt per URL, so the screen that owns the
 * keys cannot hold it. This is the seam: the player attaches itself while composed, and the
 * transport bar reads and moves it through here. Every call is a no-op before a player
 * exists, which is what a video that has not been asked to play needs — the arrows are
 * paging then, and a seek has nowhere to go.
 */
class VideoHandle {

    private var player: Player? = null

    internal fun attach(player: Player) {
        this.player = player
    }

    internal fun detach(player: Player) {
        if (this.player === player) this.player = null
    }

    /** Moves [deltaMs] from where it is, clamped to the clip. */
    fun seekBy(deltaMs: Long) {
        val current = player ?: return
        val duration = current.duration.takeIf { it > 0 } ?: return
        current.seekTo((current.currentPosition + deltaMs).coerceIn(0L, duration))
    }

    fun positionMs(): Long = player?.currentPosition ?: 0L

    /** Zero until the media knows its own length. */
    fun durationMs(): Long = player?.duration?.takeIf { it > 0 } ?: 0L
}

/**
 * Plays a NAS video or Live Photo clip.
 *
 * Everything about the connection belongs to [streams]: the `AccessToken` header, the
 * 访问码 cookie, the pinned certificate and the timeouts are the app's own client's, and
 * the player is handed it rather than building a connection of its own. See
 * `OkHttpDataSource` for what the opposite — a bare media3 connection — cost here, which
 * was every video on a NAS whose certificate is only pinned.
 *
 * Range requests are supported server side, which is what makes seeking work; the data
 * source asks for the byte range media3 wants and nothing more.
 */
@Composable
fun VideoPlayer(
    url: String,
    streams: DataSource.Factory,
    playWhenReady: Boolean,
    modifier: Modifier = Modifier,
    handle: VideoHandle? = null,
    onFinished: () -> Unit = {},
) {
    val context = LocalContext.current

    val player = remember(url, streams) {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(streams))
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(url))
                repeatMode = Player.REPEAT_MODE_OFF
                prepare()
            }
    }

    LaunchedEffect(player, playWhenReady) {
        // A video that has run to its end is re-armed by the same key that started it: at
        // STATE_ENDED `playWhenReady = true` does nothing on its own, so pressing play again
        // used to look like the remote had stopped working. The press is a request to watch
        // this clip, which means from the beginning.
        if (playWhenReady && player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0)
        }
        player.playWhenReady = playWhenReady
    }

    DisposableEffect(player) {
        handle?.attach(player)
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) onFinished()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            handle?.detach(player)
            player.release()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                useController = false
                setKeepContentOnPlayerReset(true)
            }
        },
    )
}
