package com.rikkiuuu.vyd.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Whether the phone has an internet connection right now. */
interface NetworkMonitor {
    val online: StateFlow<Boolean>
}

object AlwaysOnline : NetworkMonitor {
    override val online: StateFlow<Boolean> = MutableStateFlow(true)
}
