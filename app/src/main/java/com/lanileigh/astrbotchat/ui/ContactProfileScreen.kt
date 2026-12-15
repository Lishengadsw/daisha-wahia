package com.lanileigh.astrbotchat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.matrix.android.sdk.api.session.Session

/**
 * 联系人资料页（仿 QQ 二级页）：点头像看资料，再从资料页进聊天。
 * 只读展示 + 「发消息」「移除好友」两个动作。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ContactProfileScreen(
    session: Session,
    userId: String,
    displayName: String,
    isFriend: Boolean,
    hasRoom: Boolean,
    onBack: () -> Unit,
    onSendMessage: () -> Unit,
    onRemoved: () -> Unit,
) {
    BackHandler { onBack() }
    val scope = rememberCoroutineScope()
    var confirmRemove by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = CreamBg,
        topBar = {
            TopAppBar(
                title = { Text("资料", color = InkPrimary, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    Text(
                        "‹",
                        color = InkPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(start = 16.dp, end = 8.dp).clip(CircleShape).clickable { onBack() }
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CreamBg)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
        ) {
            // 头部：大头像 + 昵称 + 账号
            Column(
                Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MatrixAvatar(session = session, userId = userId, name = displayName, size = 96.dp)
                Spacer(Modifier.height(12.dp))
                Text(displayName, color = InkPrimary,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    userId.removePrefix("@").takeIf { it.isNotBlank() } ?: userId,
                    color = InkSecondary, style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }

            // 主操作
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSendMessage,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Caramel, contentColor = Color.White)
                ) { Text(if (hasRoom) "发消息" else "发起聊天") }
            }

            Spacer(Modifier.height(18.dp))

            // 资料卡
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                    .background(CreamCard, RoundedCornerShape(16.dp))
                    .padding(vertical = 4.dp)
            ) {
                ProfileRow("昵称", displayName)
                ProfileRow("Matrix 账号", userId)
                ProfileRow("关系", if (isFriend) "好友" else "来自会话")
            }

            Spacer(Modifier.height(18.dp))

            if (isFriend) {
                Text(
                    "移除好友",
                    color = Danger,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { confirmRemove = true }
                        .padding(vertical = 14.dp),
                    textAlign = TextAlign.Center
                )
            }
            message?.let {
                Text(it, color = InkSecondary, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("移除好友", color = InkPrimary) },
            text = { Text("移除后对方会从你的联系人里消失，聊天记录仍保留。", color = InkSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    if (busy) return@TextButton
                    busy = true
                    scope.launch {
                        val token = session.sessionParams.credentials.accessToken
                        val r = withContext(Dispatchers.IO) {
                            com.lanileigh.astrbotchat.net.FriendsApi.remove(token, userId)
                        }
                        busy = false
                        when (r) {
                            is com.lanileigh.astrbotchat.net.FriendsApi.Result.Ok -> onRemoved()
                            is com.lanileigh.astrbotchat.net.FriendsApi.Result.Failed ->
                                message = "移除失败：${r.message}"
                        }
                    }
                }) { Text("移除", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = InkSecondary, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.width(16.dp))
        Text(
            value, color = InkPrimary, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f), textAlign = TextAlign.End, maxLines = 2
        )
    }
}
