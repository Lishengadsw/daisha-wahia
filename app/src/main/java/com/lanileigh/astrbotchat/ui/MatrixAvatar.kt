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
    var avatarFile by remember(userId) { mutableStateOf<File?>(null) }

    LaunchedEffect(userId) {
        avatarFile = withContext(Dispatchers.IO) {
            runCatching {
                val url = session.profileService().getAvatarUrl(userId).getOrNull()
                    ?: session.userService().getUser(userId)?.avatarUrl
                    ?: return@withContext null
                val file = session.fileService().downloadFile(
                    fileName = "avatar_${userId.hashCode()}",
                    mimeType = "image/*",
                    url = url,
                    elementToDecrypt = null,
                )
                file.takeIf { it.exists() && it.length() > 0 }
            }.getOrNull()
        }
    }

    val bitmap = remember(avatarFile) {
        avatarFile?.let { runCatching { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() }.getOrNull() }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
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
