package com.lanileigh.astrbotchat

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.livedata.observeAsState
import kotlinx.coroutines.launch
import org.matrix.android.sdk.api.auth.data.HomeServerConnectionConfig
import org.matrix.android.sdk.api.session.Session
import org.matrix.android.sdk.api.session.getRoom
import org.matrix.android.sdk.api.session.events.model.EventType
import org.matrix.android.sdk.api.session.room.model.Membership
import org.matrix.android.sdk.api.session.room.model.RoomSummary
import org.matrix.android.sdk.api.session.room.roomSummaryQueryParams
import org.matrix.android.sdk.api.session.room.timeline.Timeline
import org.matrix.android.sdk.api.session.room.timeline.TimelineEvent
import org.matrix.android.sdk.api.session.room.timeline.TimelineSettings

private val CreamBg = Color(0xFFF5F0E6)
private val CreamCard = Color(0xFFFFFDF8)
private val CreamSoft = Color(0xFFF7F2E9)
private val MilkTea = Color(0xFFE8DCC8)
private val Caramel = Color(0xFFC9A87C)
private val InkPrimary = Color(0xFF3A352E)
private val InkSecondary = Color(0xFF9A9284)

@Composable
fun MatrixRoot() {
    var session by remember { mutableStateOf(MatrixHolder.session) }
    if (session == null) {
        MatrixLoginScreen(onLoggedIn = { session = it })
    } else {
        MatrixHomeScreen(session = session!!, onLogout = {
            MatrixHolder.session = null
            session = null
        })
    }
}

@Composable
private fun MatrixLoginScreen(onLoggedIn: (Session) -> Unit) {
    var homeserver by remember { mutableStateOf("https://daisha-matrix.duckdns.org") }
    var username by remember { mutableStateOf("tester3") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(CreamBg), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            colors = CardDefaults.cardColors(containerColor = CreamCard),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("黛莎·瓦希娅", style = MaterialTheme.typography.headlineSmall, color = InkPrimary, fontWeight = FontWeight.Bold)
                Text("连接矩阵", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                OutlinedTextField(homeserver, { homeserver = it }, label = { Text("Homeserver") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(username, { username = it }, label = { Text("用户名") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(password, { password = it }, label = { Text("密码") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation())
                error?.let { Text(it, color = Color(0xFFB44A4A), style = MaterialTheme.typography.bodySmall) }
                Button(
                    onClick = {
                        if (loading) return@Button
                        loading = true
                        error = null
                        scope.launch {
                            try {
                                val config = HomeServerConnectionConfig.Builder()
                                    .withHomeServerUri(Uri.parse(homeserver.trim()))
                                    .build()
                                val logged = MatrixHolder.matrix.authenticationService().directAuthentication(
                                    config, username.trim(), password, "daisha-matrix-v2"
                                )
                                logged.open()
                                logged.syncService().startSync(true)
                                MatrixHolder.session = logged
                                onLoggedIn(logged)
                            } catch (t: Throwable) {
                                error = t.message ?: t.toString()
                            } finally {
                                loading = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !loading
                ) {
                    if (loading) CircularProgressIndicator(Modifier.width(18.dp).height(18.dp), strokeWidth = 2.dp)
                    else Text("登录")
                }
                Text("测试：tester3 / tester2；服务器地址可改", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MatrixHomeScreen(session: Session, onLogout: () -> Unit) {
    var selectedRoom by remember { mutableStateOf<RoomSummary?>(null) }
    val rooms by session.roomService()
        .getRoomSummariesLive(roomSummaryQueryParams { memberships = Membership.activeMemberships() })
        .observeAsState(emptyList())

    if (selectedRoom != null) {
        MatrixChatScreen(session, selectedRoom!!.roomId, selectedRoom!!.displayName ?: selectedRoom!!.roomId) {
            selectedRoom = null
        }
        return
    }

    Scaffold(
        containerColor = CreamBg,
        topBar = {
            TopAppBar(
                title = { Text("黛莎的家", color = InkPrimary) },
                actions = { TextButton(onClick = onLogout) { Text("退出", color = Caramel) } }
            )
        }
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(rooms, key = { it.roomId }) { room ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable { selectedRoom = room },
                    colors = CardDefaults.cardColors(containerColor = CreamCard),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(44.dp).height(44.dp).background(MilkTea, RoundedCornerShape(22.dp)), contentAlignment = Alignment.Center) {
                            Text((room.displayName ?: "?").take(1), color = InkPrimary, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(room.displayName ?: room.roomId, color = InkPrimary, fontWeight = FontWeight.Medium)
                            Text(room.latestPreviewableEvent?.root?.getClearContent()?.get("body") as? String ?: "还没有消息", color = InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if (rooms.isEmpty()) {
                item { Text("还没有房间。用 tester2 邀请这个账号，或先创建一个群。", Modifier.padding(24.dp), color = InkSecondary) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MatrixChatScreen(session: Session, roomId: String, title: String, onBack: () -> Unit) {
    var events by remember { mutableStateOf<List<TimelineEvent>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var sendError by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val room = remember(roomId) { session.getRoom(roomId) }
    val timeline = remember(roomId) { room?.timelineService()?.createTimeline(null, TimelineSettings(initialSize = 30)) }

    DisposableEffect(timeline) {
        val listener = object : Timeline.Listener {
            override fun onNewTimelineEvents(eventIds: List<String>) = Unit
            override fun onTimelineFailure(throwable: Throwable) {
                sendError = throwable.message
            }
            override fun onTimelineUpdated(snapshot: List<TimelineEvent>) {
                events = snapshot
            }
        }
        timeline?.addListener(listener)
        timeline?.start()
        timeline?.paginate(Timeline.Direction.BACKWARDS, 30)
        onDispose {
            timeline?.removeListener(listener)
            timeline?.dispose()
        }
    }

    LaunchedEffect(events.size) {
        if (events.isNotEmpty()) listState.scrollToItem(events.lastIndex)
    }

    Scaffold(
        containerColor = CreamBg,
        topBar = {
            TopAppBar(
                title = { Text(title, color = InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { TextButton(onClick = onBack) { Text("返回", color = Caramel) } }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(events, key = { it.localId }) { event ->
                    val type = event.root.getClearType()
                    if (type == EventType.MESSAGE) {
                        val body = event.root.getClearContent()?.get("body") as? String ?: ""
                        val display = body.ifBlank { "[消息已撤回]" }
                        val mine = event.senderInfo.userId == session.myUserId
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = if (mine) MilkTea else CreamCard),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    if (!mine) Text(event.senderInfo.displayName ?: "", style = MaterialTheme.typography.labelSmall, color = Caramel)
                                    Text(display, color = if (body.isBlank()) InkSecondary else InkPrimary)
                                }
                            }
                        }
                    }
                }
            }
            sendError?.let { Text(it, color = Color(0xFFB44A4A), modifier = Modifier.padding(horizontal = 16.dp)) }
            Row(Modifier.fillMaxWidth().background(CreamSoft).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    input, { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("说点什么…", color = InkSecondary) },
                    maxLines = 4,
                    shape = RoundedCornerShape(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val text = input.trim()
                        if (text.isEmpty()) return@Button
                        input = ""
                        sendError = null
                        room?.sendService()?.sendTextMessage(text)
                    },
                    shape = RoundedCornerShape(18.dp)
                ) { Text("发送") }
            }
        }
    }
}
