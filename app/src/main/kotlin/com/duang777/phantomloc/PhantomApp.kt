package com.duang777.phantomloc

import android.app.Application
import com.duang777.phantomloc.data.AppGraph
import com.duang777.phantomloc.map.AmapPrivacy
import com.duang777.phantomloc.sim.MockLocationService
import com.duang777.phantomloc.sim.MockProviders
import com.duang777.phantomloc.sim.SimController
import com.duang777.phantomloc.sim.SimFailure

class PhantomApp : Application() {
    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        MockProviders.clearStale(this)
        // 已同意过的用户，每次进程启动都要在创建地图 / 搜索对象之前重新告知高德。
        if (graph.flags.value.privacyAgreed) AmapPrivacy.apply(this, agreed = true)
        SimController.install {
            try {
                MockLocationService.start(this)
            } catch (_: RuntimeException) {
                SimController.reportFailure(SimFailure.CANNOT_START_SERVICE)
            }
        }
    }

    companion object {
        lateinit var graph: AppGraph
            private set
    }
}
