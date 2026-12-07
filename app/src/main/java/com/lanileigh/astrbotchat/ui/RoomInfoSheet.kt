package com.lanileigh.astrbotchat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lanileigh.astrbotchat.settings.RoomPrefsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.matrix.android.sdk.api.session.Session
import org.matrix.android.sdk.api.session.getRoom
import org.matrix.android.sdk.api.session.room.members.roomMemberQueryParams
import org.matrix.android.sdk.api.session.room.model.Membership

data class MemberInfo(val userId: String, val name: String, val isMe: Boolean)

/**
 * 会话详情面板。
 *
 * 私聊与群聊是两个不同的东西，面板内容必须分开：
 * - 私聊：只显示对方资料 + 删除会话。**没有**邀请、改名、退出群聊。
 * - 群聊：成员列表、邀请、改名、退出。
 */
@Composable
fun RoomInfoSheet(
    session: Session,
    roomId: String,
    isGroup: Boolean,
    onDismiss: () -> Unit,
    onLeft: () -> Unit,
) {
    val context = LocalContext.current
    val room = remember(roomId) { session.getRoom(roomId) }
    var members by remember { mutableStateOf<List<MemberInfo>>(emptyList()) }
    var roomName by remember { mutableStateOf("") }
    var showInvite by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(roomId) {
        withContext(Dispatchers.IO) {
            val r = session.getRoom(roomId)
            roomName = r?.roomSummary()?.displayName
                ?: if (isGroup) "群聊" else "私聊"
            val list = runCatching {
                r?.membershipService()?.getRoomMembers(
                    roomMemberQueryParams { memberships = listOf(Membership.JOIN) }
                )
            }.getOrNull().orEmpty().map { m ->
                MemberInfo(
                    userId = m.userId,
                    name = m.displayName?.takeIf { it.isNotBlank() }
                        ?: m.userId.substringBefore(':').removePrefix("@"),
                    isMe = m.userId == session.myUserId
                )
            }
            members = list
        }
    }

    // 私聊的另一方（用于展示对方资料）
    val peer = members.firstOrNull { !it.isMe }

    Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.BottomCenter) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            colors = CardDefaults.cardColors(containerColor = CreamCard),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(
                Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    if (isGroup) "群聊信息" else "聊天信息",
                    style = MaterialTheme.typography.titleMedium, color = InkPrimary,
                    fontWeight = FontWeight.Bold
                )

                if (isGroup) {
                    Text(roomName, color = InkPrimary, style = MaterialTheme.typography.bodyLarge)
                    Text("房间 ID：$roomId", color = InkSecondary, style = MaterialTheme.typography.labelSmall)
                } else {
                    // 私聊：展示对方资料，不暴露内部房间概念
                    peer?.let { p ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MatrixAvatar(
                                session = session, userId = p.userId, name = p.name, size = 52.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.name, color = InkPrimary,
                                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                                Text(p.userId, color = InkSecondary,
                                    style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    } ?: Text("对方已不在该会话", color = InkSecondary,
                        style = MaterialTheme.typography.bodySmall)
                }

                if (isGroup) {
                    Text("成员（${members.size}）", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    members.forEach { m ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(36.dp).background(avatarColor(m.userId), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                                Text(m.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(m.name + if (m.isMe) "（我）" else "", color = InkPrimary, style = MaterialTheme.typography.bodyMedium)
                                Text(m.userId, color = InkSecondary, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                error?.let { Text(it, color = Danger, style = MaterialTheme.typography.bodySmall) }

                if (isGroup) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showInvite = true }, modifier = Modifier.weight(1f)) { Text("邀请成员") }
                        OutlinedButton(onClick = { showRename = true }, modifier = Modifier.weight(1f)) { Text("修改群名") }
                    }
                    TextButton(onClick = { confirmLeave = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("退出群聊", color = Danger)
                    }
                } else {
                    // 私聊：只提供「删除会话」。它是本地隐藏，不通知对方，与微信删除聊天一致。
                    // 注意这里不做 leaveRoom —— 退出房间会让对方看到你离开，那不是私聊语义。
                    TextButton(onClick = { confirmLeave = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("删除会话", color = Danger)
                    }
                }

                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("关闭") }
            }
        }
    }

    if (showInvite) {
        var inviteInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showInvite = false },
            title = { Text("邀请成员") },
            text = {
                OutlinedTextField(
                    inviteInput, { inviteInput = it },
                    label = { Text("user id，每行一个") },
                    placeholder = { Text("@tester2:daisha-matrix.duckdns.org") },
                    minLines = 2
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val ids = inviteInput.lines().map { it.trim() }.filter { it.startsWith("@") }
                    if (ids.isEmpty()) { showInvite = false; return@TextButton }
                    scope.launch {
                        try {
                            ids.forEach { room?.membershipService()?.invite(it) }
                            showInvite = false
                        } catch (t: Throwable) { error = "邀请失败：${t.message}" }
                    }
                }) { Text("邀请") }
            },
            dismissButton = { TextButton(onClick = { showInvite = false }) { Text("取消") } }
        )
    }

    if (showRename) {
        var nameInput by remember { mutableStateOf(roomName) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("修改群名") },
            text = { OutlinedTextField(nameInput, { nameInput = it }, label = { Text("群名称") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            room?.stateService()?.sendStateEvent("m.room.name", "", mapOf("name" to nameInput.trim()))
                            roomName = nameInput.trim()
                            showRename = false
                        } catch (t: Throwable) { error = "改名失败：${t.message}" }
                    }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("取消") } }
        )
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(if (isGroup) "退出群聊" else "删除会话") },
            text = {
                Text(
                    if (isGroup) "退出后将不再收到该群消息，确定吗？"
                    else "删除后这个会话会从列表里消失，对方不会收到通知，聊天记录也不再显示。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        if (isGroup) {
                            runCatching {
                                withContext(Dispatchers.IO) { session.roomService().leaveRoom(roomId) }
                            }.onFailure { error = "退出失败：${it.message}"; return@launch }
                        } else {
                            // 私聊只做本地隐藏
                            runCatching { RoomPrefsStore(context).setDismissed(roomId, true) }
                                .onFailure { error = "删除失败：${it.message}"; return@launch }
                        }
                        confirmLeave = false
                        onLeft()
                    }
                }) { Text(if (isGroup) "退出" else "删除", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("取消") } }
        )
    }
}
