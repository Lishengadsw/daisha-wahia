package com.lanileigh.astrbotchat.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * 采样解码：先读尺寸再按目标大小降采样，避免把 4000×3000 的整张图读进 Java heap。
 *
 * 背景：低端机（如 ZUK Z2）Dalvik heap 上限只有 56MB，全尺寸解码一张照片就要几十 MB，
 * 直接 OOM 闪退。所有列表缩略图、头像、表情一律走这里。
 */
object ImageDecode {

    /** 从 content Uri 解码到不超过 [reqPx] 像素的边长。 */
    fun fromUri(context: Context, uri: Uri, reqPx: Int): ImageBitmap? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val sample = sampleSize(bounds.outWidth, bounds.outHeight, reqPx)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?.asImageBitmap()
    }.getOrNull()

    /** 从文件路径解码到不超过 [reqPx] 像素的边长。 */
    fun fromFile(path: String, reqPx: Int): ImageBitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val sample = sampleSize(bounds.outWidth, bounds.outHeight, reqPx)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
    }.getOrNull()

    private fun sampleSize(width: Int, height: Int, reqPx: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        var w = width
        var h = height
        while (w / 2 >= reqPx && h / 2 >= reqPx) {
            w /= 2; h /= 2; sample *= 2
        }
        return sample
    }
}
