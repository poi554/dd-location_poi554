package com.duang777.phantomloc.setup

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.content.ContextCompat

/** 就绪向导里的六项检查。 */
enum class SetupStep(val title: String, val summary: String, val required: Boolean) {
    LOCATION("定位权限", "用于在首页显示当前位置，以及在 Android 14+ 启动模拟定位前台服务", true),
    NOTIFICATION("通知权限", "显示模拟中的通知，并提供停止 / 暂停按钮（Android 13+）", false),
    OVERLAY("悬浮窗权限", "在其他应用上方显示摇杆，边玩边走", false),
    DEVELOPER_OPTIONS("开启开发者选项", "关于手机里连点「版本号」7 次，再输入锁屏密码", true),
    MOCK_APP("选为模拟位置信息应用", "开发者选项 → 选择模拟位置信息应用 → DD定位", true),
    BATTERY("忽略电池优化", "避免锁屏或切到后台后，系统把模拟服务杀掉", false),
}

enum class StepStatus { DONE, TODO, NOT_NEEDED }

object SetupChecks {
    private const val OP_MOCK_LOCATION = "android:mock_location"

    fun status(context: Context, step: SetupStep): StepStatus = when (step) {
        SetupStep.LOCATION -> done(hasLocationPermission(context))
        SetupStep.NOTIFICATION ->
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                StepStatus.NOT_NEEDED
            } else {
                done(isGranted(context, Manifest.permission.POST_NOTIFICATIONS))
            }
        SetupStep.OVERLAY -> done(Settings.canDrawOverlays(context))
        SetupStep.DEVELOPER_OPTIONS -> done(developerOptionsEnabled(context))
        SetupStep.MOCK_APP -> done(isMockLocationApp(context))
        SetupStep.BATTERY -> done(isIgnoringBatteryOptimizations(context))
    }

    fun all(context: Context): Map<SetupStep, StepStatus> = SetupStep.entries.associateWith { status(context, it) }

    /** 必需项里还没完成的，用来拦住「开始模拟」。 */
    fun missingRequired(context: Context): List<SetupStep> =
        SetupStep.entries.filter { it.required && status(context, it) == StepStatus.TODO }

    fun hasLocationPermission(context: Context): Boolean =
        isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION) || isGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun developerOptionsEnabled(context: Context): Boolean =
        Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1

    /**
     * Q+ 直接查 AppOps 的 mock_location；更老的系统没有公开查询，
     * 只能试着注册一个测试源，没被选中会抛 SecurityException。
     */
    fun isMockLocationApp(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = ops.unsafeCheckOpNoThrow(OP_MOCK_LOCATION, Process.myUid(), context.packageName)
            return mode == AppOpsManager.MODE_ALLOWED
        }
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return try {
            @Suppress("DEPRECATION")
            lm.addTestProvider(
                LocationManager.GPS_PROVIDER, false, false, false, false, true, true, true,
                ProviderProperties.POWER_USAGE_LOW, ProviderProperties.ACCURACY_FINE,
            )
            runCatching { lm.removeTestProvider(LocationManager.GPS_PROVIDER) }
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    /**
     * 每一步对应的系统设置深链。运行时权限（定位 / 通知）由界面直接发起请求，不走这里。
     * 返回的 Intent 按优先级排列，调用方依次尝试，第一个能启动的为准。
     */
    fun deepLinks(context: Context, step: SetupStep): List<Intent> {
        val pkg = Uri.parse("package:${context.packageName}")
        return when (step) {
            SetupStep.LOCATION, SetupStep.NOTIFICATION -> listOf(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg),
            )
            SetupStep.OVERLAY -> listOf(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg),
            )
            SetupStep.DEVELOPER_OPTIONS ->
                if (developerOptionsEnabled(context)) {
                    listOf(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
                } else {
                    listOf(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS), Intent(Settings.ACTION_SETTINGS))
                }
            SetupStep.MOCK_APP -> listOf(
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
                Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
            )
            SetupStep.BATTERY -> listOf(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg),
            )
        }
    }

    /** 依次尝试深链，返回是否有一个成功打开。 */
    fun open(context: Context, step: SetupStep): Boolean {
        for (intent in deepLinks(context, step)) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: Exception) {
                // 换下一个。
            }
        }
        return false
    }

    private fun done(ok: Boolean) = if (ok) StepStatus.DONE else StepStatus.TODO

    private fun isGranted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
