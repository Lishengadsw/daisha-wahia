package com.lanileigh.astrbotchat.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale

/**
 * 聊天页背景。display 是显示给用户的图，glass 是预模糊版本，
 * 气泡按自己在屏幕上的位置从 glass 里取对应区域，实现随背景变化的折射感。
 */
data class ChatBackdrop(
    val display: ImageBitmap,
    val glass: ImageBitmap,
    val source: Bitmap,
)

data class ChatBackgroundPreset(
    val key: String,
    val label: String,
    val base: String,
    val blobs: List<String>,
)

val CHAT_BACKGROUND_PRESETS = listOf(
    ChatBackgroundPreset(
        "cream", "奶油午後", "#F5F0E6",
        listOf("#66C9A87C", "#559AB5B0", "#44C7B5C9", "#44E8DCC8")
    ),
    ChatBackgroundPreset(
        "matcha", "抹茶", "#EDF1E4",
        listOf("#66A8BE8E", "#5588A574", "#447B9B6B", "#44C2D1A6")
    ),
    ChatBackgroundPreset(
        "rose", "玫瑰", "#F7EDEF",
        listOf("#66D7A0AE", "#55C287A0", "#44E6C0B6", "#44C9A6C4")
    ),
    ChatBackgroundPreset(
        "ocean", "海风", "#EAF1F3",
        listOf("#6689B7C8", "#556E9EAF", "#44A5C6D0", "#44C2D9DE")
    ),
    ChatBackgroundPreset(
        "lavender", "薰衣草", "#F1EEF6",
        listOf("#66B3A6C9", "#559C90BC", "#44C6B8D6", "#44D5CBE3")
    ),
    ChatBackgroundPreset(
        "honey", "蜂蜜", "#F8F0E0",
        listOf("#66E0C182", "#55D2A96B", "#44E8D6A0", "#44C8B584")
    ),
)

fun presetByKey(key: String): ChatBackgroundPreset =
    CHAT_BACKGROUND_PRESETS.firstOrNull { it.key == key }
        ?: CHAT_BACKGROUND_PRESETS.first()

/** SharedPreferences 里的描述符 → 预设或相册 Uri。 */
sealed interface BackgroundDescriptor {
    data class Preset(val preset: ChatBackgroundPreset) : BackgroundDescriptor
    data class Image(val uri: String) : BackgroundDescriptor
    /** 人格立绘：code 为 null 表示「自动」（由对方 userId 决定）。 */
    data class Persona(val code: String?) : BackgroundDescriptor

    companion object {
        fun parse(value: String): BackgroundDescriptor = when {
            value.startsWith("preset:") -> Preset(presetByKey(value.removePrefix("preset:")))
            value.startsWith("uri:") -> Image(value.removePrefix("uri:"))
            value.startsWith("persona:") ->
                Persona(value.removePrefix("persona:").takeIf { it.isNotBlank() && it != "auto" })
            else -> Preset(CHAT_BACKGROUND_PRESETS.first())
        }
    }
}

fun createDefaultChatBackdrop(width: Int, height: Int): ChatBackdrop =
    createPresetChatBackdrop(CHAT_BACKGROUND_PRESETS.first(), width, height)

fun createPresetChatBackdrop(
    preset: ChatBackgroundPreset,
    width: Int,
    height: Int,
): ChatBackdrop {
    val w = width.coerceAtLeast(1)
    val h = height.coerceAtLeast(1)
    val base = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(base)
    canvas.drawColor(Color.parseColor(preset.base))

    preset.blobs.forEachIndexed { index, color ->
        val cx = w * (0.15f + (index % 2) * 0.68f)
        val cy = h * (0.12f + (index / 2) * 0.56f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, w * 0.62f,
                Color.parseColor(color), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, w * 0.62f, paint)
    }
    return buildBackdrop(base, w, h)
}

/** 从相册 Uri 生成背景：缩放 + 轻微奶油色蒙层，保证气泡文字可读。 */
fun createImageChatBackdrop(
    context: Context,
    uriString: String,
    width: Int,
    height: Int,
): ChatBackdrop {
    val w = width.coerceAtLeast(1)
    val h = height.coerceAtLeast(1)
    try {
        val uri = Uri.parse(uriString)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val sample = maxOf(
            1,
            minOf(bounds.outWidth / w, bounds.outHeight / h).coerceAtLeast(1)
        )
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return createDefaultChatBackdrop(w, h)

        val scaled = Bitmap.createScaledBitmap(decoded, w, h, true)
        if (scaled !== decoded) decoded.recycle()
        val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#33FFFDF8")
            style = Paint.Style.FILL
        }
        Canvas(scaled).drawRect(0f, 0f, w.toFloat(), h.toFloat(), scrim)
        return buildBackdrop(scaled, w, h)
    } catch (t: Throwable) {
        return createDefaultChatBackdrop(w, h)
    }
}

private fun buildBackdrop(base: Bitmap, w: Int, h: Int): ChatBackdrop {
    val smallW = (w / 12).coerceAtLeast(1)
    val smallH = (h / 12).coerceAtLeast(1)
    val small = Bitmap.createScaledBitmap(base, smallW, smallH, true)
    val blurred = Bitmap.createScaledBitmap(small, w, h, true)
    if (small !== base) small.recycle()
    return ChatBackdrop(base.asImageBitmap(), blurred.asImageBitmap(), base)
}

@Composable
fun ChatBackdropImage(backdrop: ChatBackdrop, modifier: Modifier = Modifier) {
    Image(
        bitmap = backdrop.display,
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Crop
    )
}
