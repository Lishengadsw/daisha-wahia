package com.lanileigh.astrbotchat.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.absoluteValue

/** 头像底色：暖色系，避免饱和度过高抢正文。 */
private val AVATAR_COLORS = listOf(
    Color(0xFFD9C2A3),
    Color(0xFFC9A87C),
    Color(0xFFB8C4B0),
    Color(0xFFC7B5C9),
    Color(0xFFA9BCC9),
    Color(0xFFD8B4A0),
    Color(0xFFC2BFA3),
    Color(0xFFB0AEC4),
)

fun avatarColor(seed: String): Color {
    if (seed.isEmpty()) return AVATAR_COLORS.first()
    return AVATAR_COLORS[seed.hashCode().absoluteValue % AVATAR_COLORS.size]
}

fun initialOf(name: String): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "?"
    // 中文取首字，英文取首字母
    return trimmed.take(1).uppercase()
}

/** 圆形首字头像，带一点高光，接近 IM 软件的默认头像观感。 */
@Composable
fun InitialAvatar(
    name: String,
    seed: String = name,
    size: Dp = 44.dp,
    corner: Dp = size / 2,
    modifier: Modifier = Modifier,
) {
    val base = avatarColor(seed)
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.verticalGradient(
                    listOf(base.copy(alpha = 0.95f), base.copy(alpha = 0.72f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initialOf(name),
            color = Color(0xFF4A4238),
            fontWeight = FontWeight.SemiBold,
            fontSize = (size.value * 0.4f).sp
        )
    }
}

/** 群聊九宫格太花，这里用一个带圆角的方形底 + 房子符号。 */
@Composable
fun GroupAvatar(name: String, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size / 3.2f))
            .background(
                Brush.verticalGradient(listOf(Color(0xFFE3D5BE), Color(0xFFD3BE9E)))
            ),
        contentAlignment = Alignment.Center
    ) {
        Text("群", color = Color(0xFF5A4E3E), fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.34f).sp)
    }
}

/** 自己：用奶油色圆形 + 「我」。 */
@Composable
fun SelfAvatar(name: String, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color(0xFFE8DCC8), Color(0xFFD8C4A4)))),
        contentAlignment = Alignment.Center
    ) {
        Text(initialOf(name), color = Color(0xFF4A4238), fontWeight = FontWeight.SemiBold, fontSize = (size.value * 0.4f).sp)
    }
}

/**
 * 统一头像入口：有配置就显示图片，没有就退回首字头像。
 * descriptor 来自 AvatarStore：`preset:xxx` 或 `uri:...`。
 */
@Composable
fun AvatarImage(
    name: String,
    seed: String = name,
    size: Dp = 44.dp,
    descriptor: String?,
    isSelf: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    when (val desc = AvatarDescriptor.parse(descriptor)) {
        is AvatarDescriptor.Preset -> {
            Image(
                painter = painterResource(desc.preset.resId),
                contentDescription = name,
                modifier = modifier.size(size).clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        }
        is AvatarDescriptor.Image -> {
            // 头像只需 ~2x 显示尺寸，采样解码避免大图撑爆 Java heap。
            // 进程级位图缓存 + IO 后台解码：旧实现在 remember 里主线程同步解码，
            // 列表滚动回收后反复解码 → 掉帧。
            val sizeDp = size.value.toInt()
            var bitmap by remember(desc.uri, sizeDp) {
                mutableStateOf(AvatarBitmapCache.get(desc.uri, sizeDp))
            }
            LaunchedEffect(desc.uri, sizeDp) {
                if (bitmap != null) return@LaunchedEffect
                val bmp = withContext(Dispatchers.IO) {
                    AvatarBitmapCache.get(desc.uri, sizeDp)
                        ?: ImageDecode.fromUri(context, Uri.parse(desc.uri), (size.value * 2).toInt().coerceAtLeast(96))
                            ?.also { AvatarBitmapCache.put(desc.uri, sizeDp, it) }
                }
                if (bmp != null) bitmap = bmp
            }
            val shown = bitmap
            if (shown != null) {
                Image(
                    bitmap = shown,
                    contentDescription = name,
                    modifier = modifier.size(size).clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else if (isSelf) {
                SelfAvatar(name, size, modifier)
            } else {
                InitialAvatar(name, seed, size, modifier = modifier)
            }
        }
        null -> {
            if (isSelf) {
                SelfAvatar(name, size, modifier)
            } else {
                InitialAvatar(name, seed, size, modifier = modifier)
            }
        }
    }
}

/** 头像位图的进程级缓存，key = uri + 显示尺寸。 */
private object AvatarBitmapCache {
    private val lru = android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(48)

    private fun key(uri: String, sizeDp: Int) = sizeDp.toString() + "|" + uri

    fun get(uri: String, sizeDp: Int): androidx.compose.ui.graphics.ImageBitmap? = lru.get(key(uri, sizeDp))

    fun put(uri: String, sizeDp: Int, bitmap: androidx.compose.ui.graphics.ImageBitmap) {
        lru.put(key(uri, sizeDp), bitmap)
    }
}
