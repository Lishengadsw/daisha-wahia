package com.lanileigh.astrbotchat.ui

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import com.lanileigh.astrbotchat.R

/** 开屏动画：播放全家福短片，播完或点击后进入主界面。 */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFF7EFE8))
            .clickable { onDone() },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { context ->
                VideoView(context).apply {
                    setVideoURI(
                        Uri.parse("android.resource://${context.packageName}/${R.raw.splash}")
                    )
                    setOnCompletionListener { onDone() }
                    setOnErrorListener { _, _, _ ->
                        onDone()
                        true
                    }
                    start()
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
