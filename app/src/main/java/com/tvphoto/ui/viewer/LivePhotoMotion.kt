package com.tvphoto.ui.viewer

import android.util.Log
import android.view.LayoutInflater
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.tvphoto.R
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicBoolean

/** How long the clip takes to appear over the still, and to leave it again. */
private const val LIVE_FADE_MILLIS = 220

private const val TAG = "LivePhotoMotion"

/**
 * Plays a Live Photo's motion over the still the viewer already drew.
 *
 * The design follows from what a Live Photo is. It is a **photograph** that owns a clip,
 * not a video: it is in a slideshow, it has 图评 comments and a code, it is browsed with the
 * same left/right, and it never has a play button. So the clip is an overlay on the picture,
 * not a mode the screen switches into — the picture underneath is already the same frame,
 * and every other layer of the viewer keeps working while this plays.
 *
 * It therefore starts by itself, once per arrival. That is the opposite of the rule for
 * videos, and deliberately so: a video that starts itself talks over the room for a minute
 * or five and cannot be paused without finding OK, while a Live Photo is one or two seconds
 * of the photograph you are already looking at. It also runs silent and with its audio track
 * disabled: it begins without anybody asking, and in a slideshow the room is already listening
 * to the background music — one unmuted clip per live photo would interrupt it for a second
 * and then hand it back. A video, which somebody did press OK on, keeps its sound.
 *
 * The player is laid over the still rather than replacing it, and `R.layout.live_photo_player`
 * is a TextureView with a transparent shutter so that no state of this composable is a black
 * rectangle where a photograph was. It fades in on its first rendered frame and out on its
 * last, and then reports [onFinished], at which point the caller drops it and the still —
 * whose pixels are still underneath every frame of this — is what is left on screen. A clip
 * that cannot be played reports the same thing and leaves the photograph alone; there is no
 * console on a television, and a failed motion is not a reason to blank a photo.
 *
 * The caller keys this on the photo, so paging away disposes the player mid-clip and paging
 * back plays it again from the beginning.
 */
@Composable
fun LivePhotoMotion(
    url: String,
    streams: DataSource.Factory,
    modifier: Modifier = Modifier,
    onFirstFrame: () -> Unit = {},
    onFinished: () -> Unit = {},
) {
    val context = LocalContext.current

    // `firstFrame` gates the fade-in, `ended` starts the fade-out, `failed` means there is
    // nothing to show at all. `reported` makes [onFinished] exactly-once: a clip that has
    // run to its end and a clip that errored are two different roads to the same door.
    var firstFrame by remember(url) { mutableStateOf(false) }
    var ended by remember(url) { mutableStateOf(false) }
    var failed by remember(url) { mutableStateOf(false) }
    var reported by remember(url) { mutableStateOf(false) }
    // A view's `post` can outlive the composable: paging away inside the first frame would
    // otherwise start a player that has already been released.
    val alive = remember(url) { AtomicBoolean(true) }
    val reportFinished = {
        if (!reported) {
            reported = true
            onFinished()
        }
    }

    val exoPlayer = remember(url, streams) {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(streams))
            .build()
            .apply {
                // Silent, and with the audio track not selected at all — not merely at zero
                // volume. A player with a volume of 0 still opens the audio decoder and asks
                // for audio focus; either would take the sound away from the slideshow's own
                // music for a second, which is exactly the "talked over" this avoids.
                volume = 0f
                setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus = */ false)
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                    .build()
                repeatMode = Player.REPEAT_MODE_OFF
                setMediaItem(MediaItem.fromUri(url))
                prepare()
            }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrame = true
                onFirstFrame()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) ended = true
            }

            override fun onPlayerError(error: PlaybackException) {
                // The still is the whole answer to a clip the television cannot decode —
                // a HEVC Live Photo on a box without HEVC, or a NAS that stopped answering.
                Log.i(TAG, "Live Photo clip did not play: $url", error)
                failed = true
                reportFinished()
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            alive.set(false)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    val visible by animateFloatAsState(
        targetValue = if (firstFrame && !ended && !failed) 1f else 0f,
        animationSpec = tween(LIVE_FADE_MILLIS),
        label = "live-photo-clip",
    )

    // The clip is done, but its last frame is not the photograph: let it fade out before the
    // caller drops it, so the still underneath is revealed rather than cut to.
    LaunchedEffect(ended) {
        if (!ended) return@LaunchedEffect
        delay(LIVE_FADE_MILLIS.toLong())
        reportFinished()
    }

    if (failed) return

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.live_photo_player, null) as PlayerView)
                .apply {
                    // A TextureView that claims to be opaque is composited as a black
                    // rectangle until its first frame; this one is a layer over a picture.
                    (videoSurfaceView as? TextureView)?.isOpaque = false
                    player = exoPlayer
                    // Prepared, but deliberately not playing yet: the surface arrives with
                    // this view, and a player already running when it attaches would start
                    // the clip partway through. The post runs after the view is attached and
                    // laid out, which is when that surface exists.
                    post {
                        if (alive.get()) exoPlayer.playWhenReady = true
                    }
                }
        },
        update = { view -> view.alpha = visible },
        onRelease = { view -> view.player = null },
    )
}
