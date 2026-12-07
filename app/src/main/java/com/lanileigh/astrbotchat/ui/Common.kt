@file:OptIn(ExperimentalMaterial3Api::class)

package com.lanileigh.astrbotchat.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lanileigh.astrbotchat.R
import com.lanileigh.astrbotchat.data.SessionEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 人格配色：每个人格一个稳定的颜色，用来建立“不同的人”的视觉区分。 */
private val personaPalette = listOf(
    Color(0xFF534AB7),
    Color(0xFF0F6E56),
    Color(0xFF993C1D),
    Color(0xFF185FA5),
    Color(0xFF854F0B),
    Color(0xFF3B6D11),
    Color(0xFF8B2E5D),
    Color(0xFF2F5D62)
)

fun personaColor(name: String): Color =
    personaPalette[(name.hashCode() and Int.MAX_VALUE) % personaPalette.size]

/** 角色绑定状态：人格钉在会话上，绑不上就等于这个角色还没“上身”。 */
fun bindLabel(session: SessionEntity?): String = when {
    session == null -> "未选择角色"
    session.personaBound -> "角色已就位"
    session.bindError != null -> "角色未绑定"
    else -> "绑定中"
}

fun bindColor(session: SessionEntity?): Color = when {
    session == null -> Color(0xFF854F0B)
    session.personaBound -> Color(0xFF0F6E56)
    else -> Color(0xFFB3261E)
}

/** 应用吉祥物「黛莎·瓦希娅」的形象头像。 */
@Composable
fun MascotAvatar(
    size: Dp = 40.dp,
    rounded: Boolean = true
) {
    Image(
        painter = painterResource(R.drawable.ic_mascot),
        contentDescription = "黛莎·瓦希娅",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size)
            .clip(if (rounded) RoundedCornerShape(size / 3) else CircleShape)
    )
}

@Composable
fun PersonaAvatar(
    name: String,
    size: Dp = 40.dp,
    rounded: Boolean = false,
    highlight: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(if (rounded) RoundedCornerShape(size / 3) else CircleShape)
            .background(personaColor(name)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.take(1),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium
        )
        if (highlight) {
            Box(
                Modifier
                    .size(size)
                    .clip(if (rounded) RoundedCornerShape(size / 3) else CircleShape)
                    .background(Color.White.copy(alpha = 0.18f))
            )
        }
    }
}

fun formatTime(timestamp: Long): String {
    val diff = System.currentTimeMillis() - timestamp
    return when {
        diff < 60_000L -> "刚刚"
        diff < 3_600_000L -> "${diff / 60_000L}分钟前"
        diff < 86_400_000L -> "${diff / 3_600_000L}小时前"
        diff < 604_800_000L -> "${diff / 86_400_000L}天前"
        else -> SimpleDateFormat("MM-dd", Locale.getDefault()).format(Date(timestamp))
    }
}

fun formatClock(timestamp: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))

/** 轻量提示：操作成功/失败都给用户反馈，避免"点了没反应"的错觉。 */
fun showToast(context: android.content.Context, message: String) {
    android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
}
