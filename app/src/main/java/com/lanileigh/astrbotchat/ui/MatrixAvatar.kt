package com.lanileigh.astrbotchat.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.matrix.android.sdk.api.session.Session
import java.io.File

/**
 * 从 Matrix 用户资料读取头像（avatar_url），不再用本地手动指定。
 * 没有头像时回退到首字圆形头像。
 */
@Composable
fun MatrixAvatar(
    session: Session,
    userId: String,
    name: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    // 采样解码：头像只需 2 倍显示尺寸
    val reqPx = (size.value * 2).toInt().coerceAtLeast(96)
    // 进程级位图缓存：列表滚动回收后重新组合直接命中，不重复解码。
    // 旧实现把 ImageDecode 放在 remember 里同步跑 → 主线程解码, 滚动卡顿主因。
    var bitmap by remember(userId, reqPx) { mutableStateOf(MatrixAvatarBitmapCache.get(userId, reqPx)) }
    var avatarFile by remember(userId) { mutableStateOf<File?>(AvatarCache.memory[userId]) }

    LaunchedEffect(userId, reqPx) {
        if (bitmap != null) return@LaunchedEffect
        val file = avatarFile ?: withContext(Dispatchers.IO) {
            // 文件缓存命中就不再走 SDK 查询（列表里每个头像都会进组合，重复查询很贵）
            AvatarCache.memory[userId] ?: AvatarCache.load(session, userId)?.also { AvatarCache.memory[userId] = it }
        }
        if (file == null) return@LaunchedEffect
        if (avatarFile == null) avatarFile = file
        val bmp = withContext(Dispatchers.IO) {
            MatrixAvatarBitmapCache.get(userId, reqPx) ?: ImageDecode.fromFile(file.absolutePath, reqPx)?.also {
                MatrixAvatarBitmapCache.put(userId, reqPx, it)
            }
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
    } else {
        // 回退：首字圆形头像
        androidx.compose.foundation.layout.Box(
            modifier.size(size).clip(CircleShape).then(
                Modifier.background(avatarColor(userId))
            ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                name.take(1).uppercase(),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.42f).sp
            )
        }
    }
}

/** 头像位图的进程级 LRU 缓存：key = userId + 采样尺寸。 */
private object MatrixAvatarBitmapCache {
    private val lru = android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(64)

    private fun key(userId: String, reqPx: Int) = "$userId|$reqPx"

    fun get(userId: String, reqPx: Int): androidx.compose.ui.graphics.ImageBitmap? = lru.get(key(userId, reqPx))

    fun put(userId: String, reqPx: Int, bitmap: androidx.compose.ui.graphics.ImageBitmap) {
        lru.put(key(userId, reqPx), bitmap)
    }
}

/** 头像文件内存缓存 + 磁盘命中判断，避免反复查 SDK/重复下载。 */
private object AvatarCache {
    val memory: MutableMap<String, File> = java.util.concurrent.ConcurrentHashMap()

    suspend fun load(session: Session, userId: String): File? = runCatching {
        val fileName = "avatar_${userId.hashCode()}"
        val url = session.profileService().getAvatarUrl(userId).getOrNull()
            ?: session.userService().getUser(userId)?.avatarUrl
            ?: return@runCatching null
        val file = session.fileService().downloadFile(
            fileName = fileName,
            mimeType = "image/*",
            url = url,
            elementToDecrypt = null,
        )
        file.takeIf { it.exists() && it.length() > 0 }
    }.getOrNull()
}
