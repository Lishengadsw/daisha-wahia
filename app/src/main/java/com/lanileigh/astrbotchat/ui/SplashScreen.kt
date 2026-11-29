package com.lanileigh.astrbotchat.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.lanileigh.astrbotchat.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
        Image(
            painter = painterResource(wallpaper),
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
