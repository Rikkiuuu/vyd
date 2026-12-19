package com.rikkiuuu.vyd.platform

/**
 * Keeps the app alive while downloads run (Android: a foreground service with a notification).
 * [active] is how many downloads are running, [percent] their average progress, or null if unknown.
 */
interface BackgroundWork {
    fun update(active: Int, percent: Int?)
}

object NoBackgroundWork : BackgroundWork {
    override fun update(active: Int, percent: Int?) {}
}
