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
 * 生成与开屏动画同等清晰度的立绘背景。
 *
 * 背景源图用开屏同款 2048x3072 高清立绘（低清 1024 源放大必然发糊）。
 * 采样策略与开屏一致：按屏幕宽度 2 的幂下采样到接近屏幕宽度，
 * 保留高清源锐利细节的同时避免解码整张大图。铺满由 Image(ContentScale.Crop) 完成。
 */
internal fun createPersonaBackdrop(
    context: Context,
    resId: Int,
    width: Int,
    height: Int,
): ChatBackdrop {
    return try {
        // 与开屏动画同样的采样策略：按屏幕宽度 2 的幂采样。
        // 背景源图是 2048x3072 高清版（同开屏），下采样到接近屏幕宽度，
        // 既保留锐利细节又不浪费内存；直接用低清源放大才会糊。
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.resources.openRawResource(resId).use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val targetWidth = width * 0.9f
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetWidth) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.resources.openRawResource(resId).use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return createDefaultChatBackdrop(width, height)
        val image = decoded.asImageBitmap()
        ChatBackdrop(image, image, decoded)
    } catch (t: Throwable) {
        createDefaultChatBackdrop(width, height)
    }
}
