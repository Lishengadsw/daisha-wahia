package com.lanileigh.astrbotchat.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract

/**
 * 图片选择器：直接打开设备图库，而不是文件管理器。
 *
 * 背景：AndroidX 的 PickVisualMedia 只在 Android 11+ / 有 Play 服务时用系统照片选择器，
 * 旧设备（Android 10 及以下）会回退到 ACTION_OPEN_DOCUMENT —— 直接进文件管理器。
 *
 * 做法：先枚举能处理图片的应用，优先挑图库类（包名/类名含 gallery、photo、album、picker），
 * 找到就用显式 Intent 直接打开；找不到才回退到 ACTION_GET_CONTENT 让系统弹出选择器。
 */
class PickImagesContract : ActivityResultContract<Boolean, List<Uri>>() {

    override fun createIntent(context: Context, input: Boolean): Intent {
        // 优先 ACTION_PICK：它被所有 Android 版本和各家 ROM 的图库响应。
        // 实测华为/荣耀图库（com.huawei.photos）只注册了 ACTION_PICK，
        // 不响应 GET_CONTENT——用 GET_CONTENT 只能拿到文件管理器（DocumentsUI）。
        val pick = Intent(Intent.ACTION_PICK).apply {
            type = "image/*"
            if (input) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        findGalleryActivity(context, pick)?.let { gallery ->
            pick.component = gallery
            return pick
        }
        // 没找到图库才回退 GET_CONTENT（系统仍可能给文件管理器，但至少能用）
        return Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
            if (input) putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
    }

    private fun findGalleryActivity(context: Context, base: Intent): ComponentName? {
        val pm = context.packageManager
        // 同时看 GET_CONTENT 与 VIEW 的候选者
        val candidates = pm.queryIntentActivities(base, 0).map { it.activityInfo } +
                pm.queryIntentActivities(
                    Intent(Intent.ACTION_VIEW).setType("image/*"), 0
                ).map { it.activityInfo }

        val keyWords = listOf("gallery", "photo", "album", "picker", "相册", "图库")
        val hit = candidates.firstOrNull { info ->
            val pkg = info.packageName.lowercase()
            val name = info.name.lowercase()
            // 排除文件管理器
            val isFileManager = pkg.contains("fileexplorer") || pkg.contains("filemanager") ||
                    pkg.contains("files") || name.contains("fileactivity")
            !isFileManager && keyWords.any { pkg.contains(it) || name.contains(it) }
        } ?: return null
        return ComponentName(hit.packageName, hit.name)
    }

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val clip = intent.clipData
        if (clip != null && clip.itemCount > 0) {
            return (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
        }
        return listOfNotNull(intent.data)
    }
}
