package com.thelaststudioonearth.sweephearts

import android.app.Application
import com.thelaststudioonearth.sweephearts.di.AppContainer
import com.thelaststudioonearth.sweephearts.di.AppGraph

class SweepHeartsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.install(AppContainer.production(this))
    }
}
