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
 * 原图铺满生成背景：完整解码原始分辨率，不做采样、不预缩放、不加蒙层、不模糊。
 *
 * 铺满由 Compose 的 Image(ContentScale.Crop) 用 GPU 完成，避免在 Bitmap 上
 * 先放大到屏幕再裁切造成的有损重采样（那正是背景发糊的原因）。
 * 立绘 WebP 已压缩到 1024x1536 / 单张约 40-150KB，原图解码不会 OOM。
 */
internal fun createPersonaBackdrop(
    context: Context,
    resId: Int,
    width: Int,
    height: Int,
): ChatBackdrop {
    return try {
        // inSampleSize=1：完整原始像素解码，不降采样
        val opts = BitmapFactory.Options().apply { inSampleSize = 1 }
        val original = context.resources.openRawResource(resId).use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return createDefaultChatBackdrop(width, height)
        // display / glass / source 用同一张原图；glass 层当前未被使用
        val image = original.asImageBitmap()
        ChatBackdrop(image, image, original)
    } catch (t: Throwable) {
        createDefaultChatBackdrop(width, height)
    }
}
