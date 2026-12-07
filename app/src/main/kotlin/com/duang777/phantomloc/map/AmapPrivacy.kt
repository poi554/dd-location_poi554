package com.duang777.phantomloc.map

import android.content.Context
import com.amap.api.maps.MapsInitializer
import com.amap.api.services.core.ServiceSettings

/**
 * 高德隐私合规：创建任何 MapView 或搜索对象之前必须先调用。
 * 每次进程启动都要重新调用，所以 Application 启动时会按已保存的同意状态补调一次。
 */
object AmapPrivacy {
    fun apply(context: Context, agreed: Boolean) {
        val app = context.applicationContext
        MapsInitializer.updatePrivacyShow(app, true, true)
        MapsInitializer.updatePrivacyAgree(app, agreed)
        ServiceSettings.updatePrivacyShow(app, true, true)
        ServiceSettings.updatePrivacyAgree(app, agreed)
    }
}
