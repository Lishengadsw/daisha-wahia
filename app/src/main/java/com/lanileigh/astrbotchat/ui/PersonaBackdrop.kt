package com.lanileigh.astrbotchat.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import com.lanileigh.astrbotchat.R

/**
 * 人格立绘背景：把人格编号（p00 / i01 等）映射到内置立绘资源，
 * 并在聊天页根据对方 Matrix userId 自动选用。
 *
 * 立绘是 `drawable-nodpi/bg_<code>.webp`（1024x1536，原图铺满）。
 * 全家福 `bg_family.webp` 作为群聊 / 无法识别人格时的兜底。
 */

/** 人格 code → 立绘资源 id。 */
private val PORTRAIT_BY_CODE = mapOf(
    "p00" to R.drawable.bg_p00,
    "p01" to R.drawable.bg_p01,
    "p03" to R.drawable.bg_p03,
    "p04" to R.drawable.bg_p04,
    "p05" to R.drawable.bg_p05,
    "p06" to R.drawable.bg_p06,
    "p08" to R.drawable.bg_p08,
    "p09" to R.drawable.bg_p09,
    "i01" to R.drawable.bg_i01,
    "i02" to R.drawable.bg_i02,
)

/** 从 Matrix userId 提取人格 code：@p00:daisha-matrix.duckdns.org → p00。 */
internal fun personaCodeOf(userId: String?): String? {
    if (userId.isNullOrBlank()) return null
    val localpart = userId.substringBefore(':').removePrefix("@").lowercase()
    return localpart.takeIf { it in PORTRAIT_BY_CODE }
}

/** 立绘资源 id；未知 code 返回全家福。 */
internal fun portraitResOf(code: String?): Int =
    code?.let { PORTRAIT_BY_CODE[it.lowercase()] } ?: R.drawable.bg_family

/** 从背景描述符值里取出 persona code；`persona:auto` 由调用方用对方 userId 解析。 */
internal fun personaCodeFromDescriptor(value: String): String? {
    if (!value.startsWith("persona:")) return null
    return value.removePrefix("persona:").takeIf { it != "auto" }
}

/**
 * 原图铺满生成背景（不加蒙层、不模糊）。
 * 先采样解码避免 OOM（旧机 heap 56MB），再缩放铺满。
 */
internal fun createPersonaBackdrop(
    context: Context,
    resId: Int,
    width: Int,
    height: Int,
): ChatBackdrop {
    val w = width.coerceAtLeast(1)
    val h = height.coerceAtLeast(1)
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.resources.openRawResource(resId).use { BitmapFactory.decodeStream(it, null, bounds) }
        // 按目标尺寸采样：取宽高比例中较小者，保证解码图不小于目标（避免糊）
        val sample = maxOf(1, minOf(bounds.outWidth / w, bounds.outHeight / h).coerceAtLeast(1))
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.resources.openRawResource(resId).use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return createDefaultChatBackdrop(w, h)

        // centerCrop：按填满屏幕所需比例缩放后居中裁切
        val scale = maxOf(w.toFloat() / decoded.width, h.toFloat() / decoded.height)
        val scaledW = (decoded.width * scale).toInt().coerceAtLeast(w)
        val scaledH = (decoded.height * scale).toInt().coerceAtLeast(h)
        val full = Bitmap.createScaledBitmap(decoded, scaledW, scaledH, true)
        if (full !== decoded) decoded.recycle()
        val left = (scaledW - w) / 2
        val top = (scaledH - h) / 2
        val cropped = Bitmap.createBitmap(full, left, top, w, h)
        if (cropped !== full) full.recycle()
        // 不模糊：模糊层用同一张图（ChatBackdropImage 只在特定构图用 blurred）
        ChatBackdrop(cropped.asImageBitmap(), cropped.asImageBitmap(), cropped)
    } catch (t: Throwable) {
        createDefaultChatBackdrop(w, h)
    }
}
