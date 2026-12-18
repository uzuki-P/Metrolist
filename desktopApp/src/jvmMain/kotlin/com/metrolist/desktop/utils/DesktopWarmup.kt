package com.metrolist.desktop.utils

import com.metrolist.shared.playback.ffmpeg.FFmpegFrameGrabber
import com.metrolist.shared.utils.OsUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.sound.sampled.AudioSystem
import kotlin.coroutines.coroutineContext

/**
 * Warms native audio libraries after the first window frame is drawn so the first playback
 * request (including downloaded tracks) does not stall on FFmpeg DLL loading or mixer discovery.
 */
internal object DesktopWarmup {
    private val started = AtomicBoolean(false)

    fun start(scope: CoroutineScope) {
        if (!started.compareAndSet(false, true)) return
        scope.launch(Dispatchers.IO) {
            val thread = Thread.currentThread()
            val previous = thread.priority
            try {
                thread.priority = (Thread.NORM_PRIORITY - 1).coerceAtLeast(Thread.MIN_PRIORITY)
                coroutineContext.ensureActive()
                val _ = runCatching { FFmpegFrameGrabber.tryLoad() }
                if (OsUtil.isWindows) {
                    val _ = runCatching { AudioSystem.getMixerInfo() }
                }
            } catch (error: CancellationException) {
                throw error
            } finally {
                val _ = runCatching { thread.priority = previous }
            }
        }
    }
}
