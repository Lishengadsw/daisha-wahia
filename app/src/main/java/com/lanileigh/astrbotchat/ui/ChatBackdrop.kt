package com.lanileigh.astrbotchat.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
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

/** 默认奶油色氛围背景；以后接「聊天背景」选择器时替换这里即可。 */
fun createDefaultChatBackdrop(width: Int, height: Int): ChatBackdrop {
    val w = width.coerceAtLeast(1)
    val h = height.coerceAtLeast(1)
    val base = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(base)
    canvas.drawColor(Color.parseColor("#F5F0E6"))

    fun blob(cx: Float, cy: Float, radius: Float, argb: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, radius, argb, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(cx, cy, radius, paint)
    }

    blob(w * 0.18f, h * 0.12f, w * 0.62f, Color.parseColor("#66C9A87C"))
    blob(w * 0.88f, h * 0.34f, w * 0.58f, Color.parseColor("#559AB5B0"))
    blob(w * 0.30f, h * 0.68f, w * 0.72f, Color.parseColor("#44C7B5C9"))
    blob(w * 0.78f, h * 0.92f, w * 0.55f, Color.parseColor("#44E8DCC8"))

    // 降采样再放大，得到便宜又平滑的模糊图，气泡直接用它采样。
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
