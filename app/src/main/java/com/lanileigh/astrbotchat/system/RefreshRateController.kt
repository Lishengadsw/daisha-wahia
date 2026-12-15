package com.lanileigh.astrbotchat.system

import android.app.Activity
import androidx.activity.ComponentActivity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import com.lanileigh.astrbotchat.MainActivity
import android.view.Display
import android.view.WindowManager
import kotlin.math.abs

/**
 * 屏幕刷新率适配（60–165Hz 高刷屏）。
 *
 * 两种模式：
 *  - 自动（auto）：不干预，跟随系统/厂商调度。
 *  - 手动：把窗口帧率锁到用户选的档位（60/90/120/144/165Hz 等，取设备支持的 detect）。
 *
 * 版本差异：
 *  - API 30+：`Window.setFrameRate(rate, FRAME_RATE_COMPATIBILITY_DEFAULT)`，系统按需选 mode。
 *  - API 24–29（华为/荣耀等 Android 10）：没有 setFrameRate，改用
 *    `WindowManager.LayoutParams.preferredDisplayModeId` 指到最接近的 Display.Mode。
 *
 * 自动模式下 API 30+ 传 0f 恢复默认；低版本 preferredDisplayModeId = 0。
 */
object RefreshRateController {

    private const val PREF = "appearance"
    private const val KEY = "refresh_rate_mode"   // "auto" 或 "60"/"90"/"120"/"144"/"165"


    fun storedMode(context: Context): String =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, "auto") ?: "auto"

    fun saveMode(context: Context, mode: String) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit().putString(KEY, mode).apply()
    }

    /** 当前设置的中文展示，例如「自动（90Hz）」/「60Hz」 */
    fun label(context: Context): String {
        val mode = storedMode(context)
        val act = activityOf(context)
        val cur = act?.let { currentRate(it) } ?: 0f
        return if (mode == "auto") {
            if (cur > 0f) "自动（${cur.toInt()}Hz）" else "自动"
        } else {
            "${mode.toIntOrNull() ?: mode}Hz"
        }
    }

    /** 设备支持的刷新率（去重、升序），例如 [60, 90, 120] */
    fun supportedRates(activity: Activity): List<Float> {
        return runCatching {
            displayOf(activity).supportedModes.map { it.refreshRate }.distinct().sorted()
        }.getOrElse { emptyList() }
    }

    fun currentRate(activity: Activity): Float =
        runCatching { displayOf(activity).refreshRate }.getOrElse { 0f }

    /** 应用当前存下来的模式（启动 / 回前台时调用） */
    fun applyStored(activity: Activity) = apply(activity, storedMode(activity))

    /**
     * 保存选择。
     *
     * 实测结论（华为 Android 10 / 荣耀 Android 10）：
     * `preferredDisplayModeId` 只在**进程冷启动**时被 WindowManager 读取；
     * 同进程 recreate()、finish+startActivity、CLEAR_TASK 重启都不重读，
     * 系统也不允许普通 App 杀进程后拉起自己（AlarmManager 被拦截）。
     * 所以这里只保存，界面提示用户「重启 App 后生效」；重启后冷启动会应用。
     */
    fun selectAndApply(activity: Activity, mode: String) {
        saveMode(activity, mode)
    }

    fun apply(activity: Activity, mode: String) {
        runCatching {
            // 统一走 preferredDisplayModeId（API 23+，minSdk 24 全覆盖）。
            // 不依赖 Window.setFrameRate（高版本才公开，低版本还要走别的路），
            // 且它对 60–165Hz 的 Display.Mode 列表一视同仁。
            // mode = "auto" 时置 0，交回系统默认调度。
            val modeId = if (mode == "auto") 0 else {
                val rate = mode.toFloatOrNull() ?: return
                closestModeId(activity, rate)
            }
            val lp = activity.window.attributes
            @Suppress("DEPRECATION")
            lp.preferredDisplayModeId = modeId
            activity.window.attributes = lp
        }
    }

    private fun displayOf(activity: Activity): Display =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display ?: activity.windowManager.defaultDisplay
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }

    private fun setPreferredModeId(activity: Activity, modeId: Int) {
        val lp = activity.window.attributes
        @Suppress("DEPRECATION")
        lp.preferredDisplayModeId = modeId
        activity.window.attributes = lp
    }

    private fun closestModeId(activity: Activity, rate: Float): Int =
        runCatching {
            displayOf(activity).supportedModes
                .minByOrNull { abs(it.refreshRate - rate) }?.modeId ?: 0
        }.getOrElse { 0 }

    /** 从任意 Context（含 Compose 的 LocalContext）找到宿主 Activity */
    fun activityOf(context: Context): Activity? {
        var c: Context? = context
        while (c is ContextWrapper) {
            if (c is Activity) return c
            c = c.baseContext
        }
        return null
    }
}
