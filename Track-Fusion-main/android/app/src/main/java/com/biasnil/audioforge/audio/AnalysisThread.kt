package com.biasnil.audioforge.audio

import android.os.Process
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * A small shared pool for key/BPM and genre work. Both pipelines used to
 * create separate pools, which could keep up to eight background workers
 * busy on a phone while playback, decoding and Compose also needed CPU time.
 */
val ANALYSIS_THREADS: Int = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)

private val sharedAnalysisDispatcher: CoroutineDispatcher =
    backgroundThreads("TrackFusion-analysis", ANALYSIS_THREADS)

/** Key/BPM analysis dispatcher. */
val AnalysisDispatcher: CoroutineDispatcher = sharedAnalysisDispatcher

/** Genre detection shares the same bounded workers to prevent CPU overcommit. */
val GenreDispatcher: CoroutineDispatcher = sharedAnalysisDispatcher

/**
 * Threads at Android's background priority: decoding whole songs is heavy,
 * and on a big library it used to compete with scrolling and playback for
 * the CPU. The screen and the music always come first.
 */
private fun backgroundThreads(name: String, count: Int): CoroutineDispatcher {
    val number = AtomicInteger()
    return Executors.newFixedThreadPool(count) { task ->
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            task.run()
        }, "$name-${number.incrementAndGet()}")
    }.asCoroutineDispatcher()
}
