package com.satisfyread.app

import android.app.Application
import com.satisfyread.app.di.AppContainer
import com.satisfyread.app.work.VideoPoolScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SatisfyReadApp : Application() {

    val container: AppContainer by lazy { AppContainer(this) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            runCatching { VideoPoolScheduler.ensurePeriodic(this@SatisfyReadApp) }
        }
    }
}
