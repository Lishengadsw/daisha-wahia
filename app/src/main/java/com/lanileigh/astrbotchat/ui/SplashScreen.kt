package com.lanileigh.astrbotchat.ui

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.lanileigh.astrbotchat.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val splashWallpapers = listOf(
    R.drawable.splash_p00_daisha,
    R.drawable.splash_p01_vera,
    R.drawable.splash_p03_lilith,
    R.drawable.splash_p04_camilla,
    R.drawable.splash_p05_mia,
    R.drawable.splash_p06_rosa,
    R.drawable.splash_p08_eve,
    R.drawable.splash_p09_celine
)

/**
 * 静态壁纸开屏：每次启动随机一张。
 * 0–0.5s 淡入并轻微缩小，0.5–2.4s 停留，2.4–3.0s 淡出并轻微放大，总时长 3 秒。
 */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val wallpaper = remember { splashWallpapers.random() }
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, wallpaper) {
        value = withContext(Dispatchers.IO) {
            decodeSplashBitmap(context.resources, wallpaper)
        }
    }
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(1.08f) }

    LaunchedEffect(Unit) {
        launch {
            alpha.animateTo(1f, animationSpec = tween(500, easing = FastOutSlowInEasing))
        }
        launch {
            scale.animateTo(1f, animationSpec = tween(1200, easing = FastOutSlowInEasing))
        }
        delay(2400)
        launch {
            alpha.animateTo(0f, animationSpec = tween(600, easing = FastOutSlowInEasing))
        }
        launch {
            scale.animateTo(1.04f, animationSpec = tween(600, easing = FastOutSlowInEasing))
        }
        delay(600)
        onDone()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFF4EFE7))
    ) {
        bitmap?.let { image ->
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        this.alpha = alpha.value
                        scaleX = scale.value
                        scaleY = scale.value
                    },
                contentScale = ContentScale.Crop
            )
        }
    }
}

/** 按屏幕宽度做 2 的幂采样，避免开屏时解码整张 2048×3072 大图。 */
private fun decodeSplashBitmap(resources: Resources, resId: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeResource(resources, resId, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val targetWidth = resources.displayMetrics.widthPixels * 0.9f
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= targetWidth) {
        sample *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeResource(resources, resId, options)?.asImageBitmap()
}
