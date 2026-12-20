package com.rikkiuuu.vyd

import android.app.Application
import com.rikkiuuu.vyd.state.VydController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Owns the controller so downloads survive the activity being recreated. */
class VydApplication : Application() {
    lateinit var controller: VydController
        private set

    override fun onCreate() {
        super.onCreate()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val version = packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        controller = VydController(YtDlpEngine(this), AndroidPrefs(this), scope, version, AndroidBackgroundWork(this), AndroidNetworkMonitor(this))
        controller.start()
    }
}
