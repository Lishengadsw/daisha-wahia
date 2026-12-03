package com.lanileigh.astrbotchat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.livedata.observeAsState
import com.lanileigh.astrbotchat.BuildConfig
import com.lanileigh.astrbotchat.settings.AvatarStore
import com.lanileigh.astrbotchat.easytier.EasyTierController
import com.lanileigh.astrbotchat.easytier.EasyTierState
import com.lanileigh.astrbotchat.easytier.EasyTierStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.matrix.android.sdk.api.session.Session
import org.matrix.android.sdk.api.session.getRoom
import org.matrix.android.sdk.api.session.room.model.Membership
import org.matrix.android.sdk.api.session.room.model.RoomSummary
import org.matrix.android.sdk.api.session.room.model.create.CreateRoomParams
import org.matrix.android.sdk.api.session.room.roomSummaryQueryParams
import org.matrix.android.sdk.api.session.room.members.roomMemberQueryParams

private data class Tab(val label: String, val icon: String)

private val TABS = listOf(
    Tab("消息", "💬"),
    Tab("联系人", "👤"),
    Tab("群聊", "🏠"),
    Tab("我的", "⚙"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeShell(
    session: Session,
    onSwitchAccount: () -> Unit,
    onLoggedOut: () -> Unit,
) {
    var tab by remember { mutableStateOf(0) }
    var openRoomId by remember { mutableStateOf<String?>(null) }
    var openRoomTitle by remember { mutableStateOf("") }
    var showNetwork by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    var showAvatarPicker by remember { mutableStateOf(false) }
    var avatarTargetUserId by remember { mutableStateOf<String?>(null) }
    var avatarVersion by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val store = remember { EasyTierStore(context) }
    val avatarStore = remember { AvatarStore(context) }

    if (openRoomId != null) {
        ChatScreen(
            session = session,
            roomId = openRoomId!!,
            title = openRoomTitle,
            onBack = { openRoomId = null }
        )
        return
    }

    Scaffold(
        containerColor = CreamBg,
        topBar = {
            TopAppBar(
                title = { Text(TABS[tab].label, color = InkPrimary, fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CreamBg)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = CreamCard) {
                TABS.forEachIndexed { index, t ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Text(t.icon) },
                        label = { Text(t.label, style = MaterialTheme.typography.labelSmall) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedTextColor = InkPrimary,
                            unselectedTextColor = InkSecondary,
                            indicatorColor = MilkTea
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                0 -> RoomListTab(session, avatarStore, avatarVersion) { room, peer ->
                    openRoomId = room.roomId
                    openRoomTitle = peer?.let { usernameOf(it) } ?: (room.displayName ?: room.roomId)
                }
                1 -> ContactsTab(
                    session = session,
                    avatarStore = avatarStore,
                    avatarVersion = avatarVersion,
                    onOpen = { room, peer ->
                        openRoomId = room.roomId
                        openRoomTitle = usernameOf(peer)
                    },
                    onAvatar = { userId ->
                        avatarTargetUserId = userId
                        showAvatarPicker = true
                    }
                )
                2 -> GroupsTab(session, avatarStore, avatarVersion, onCreate = { showCreate = true }) { room ->
                    openRoomId = room.roomId
                    openRoomTitle = room.displayName ?: room.roomId
                }
                else -> MeTab(
                    session = session,
                    avatarStore = avatarStore,
                    avatarVersion = avatarVersion,
                    onConfigureNetwork = { showNetwork = true },
                    onAvatar = {
                        avatarTargetUserId = null
                        showAvatarPicker = true
                    },
                    onSwitchAccount = onSwitchAccount,
                    onLoggedOut = onLoggedOut
                )
            }
        }
    }

    if (showNetwork) NetworkDialog(store) { showNetwork = false }
    if (showCreate) CreateRoomDialog(session) { showCreate = false }
    if (showAvatarPicker) {
        val target = avatarTargetUserId
        AvatarPickerSheet(
            title = if (target == null) "我的头像" else "设置 ${usernameOf(target)} 的头像",
            current = if (target == null) avatarStore.self() else avatarStore.contact(target),
            onDismiss = { showAvatarPicker = false },
            onApplied = { desc ->
                if (target == null) avatarStore.setSelf(desc) else avatarStore.setContact(target!!, desc)
                avatarVersion++
            },
            onCleared = {
                if (target == null) avatarStore.setSelf(AvatarStore.DEFAULT_SELF)
                else avatarStore.clearContact(target!!)
                avatarVersion++
            }
        )
    }
}

private data class RoomMeta(val isGroup: Boolean, val peerName: String?)

/** 私聊标题用 Matrix 用户名（@ 之前、: 之前的部分），不用带 emoji 的显示名。 */
private fun usernameOf(value: String): String =
    value.substringBefore(':').removePrefix("@").ifBlank { value }

@Composable
private fun RoomListTab(session: Session, avatarStore: AvatarStore, avatarVersion: Int, onOpen: (RoomSummary, String?) -> Unit) {
    val rooms by session.roomService()
        .getRoomSummariesLive(roomSummaryQueryParams { memberships = Membership.activeMemberships() })
        .observeAsState(emptyList())
    var meta by remember { mutableStateOf<Map<String, RoomMeta>>(emptyMap()) }

    LaunchedEffect(rooms.size) {
        meta = withContext(Dispatchers.IO) {
            rooms.associate { room ->
                val members = runCatching {
                    session.getRoom(room.roomId)?.membershipService()
                        ?.getRoomMembers(roomMemberQueryParams {
                            memberships = listOf(Membership.JOIN)
                            excludeSelf = true
                        })
                }.getOrNull().orEmpty()
                val count = runCatching {
                    session.getRoom(room.roomId)?.membershipService()?.getNumberOfJoinedMembers()
                }.getOrNull() ?: (members.size + 1)
                room.roomId to RoomMeta(
                    isGroup = count > 2,
                    peerName = members.firstOrNull()?.userId
                )
            }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(rooms, key = { it.roomId }) { room ->
            val m = meta[room.roomId]
            RoomRow(room, avatarStore, isGroup = m?.isGroup ?: !room.isDirect, peerName = m?.peerName) {
                onOpen(room, m?.peerName)
            }
        }
        if (rooms.isEmpty()) {
            item {
                Text(
                    "还没有会话。去「群聊」新建一个房间，或让朋友邀请你。",
                    Modifier.padding(24.dp),
                    color = InkSecondary
                )
            }
        }
    }
}

@Composable
private fun RoomRow(
    room: RoomSummary,
    avatarStore: AvatarStore,
    isGroup: Boolean,
    peerName: String? = null,
    onClick: () -> Unit,
) {
    val preview = room.latestPreviewableEvent?.root?.getClearContent()?.get("body") as? String
    val roomName = room.displayName ?: room.roomId
    val title = if (!isGroup && peerName != null) usernameOf(peerName!!) else roomName
    val avatarName = if (isGroup) roomName else (peerName?.let { usernameOf(it) } ?: roomName)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isGroup) {
            GroupAvatar(avatarName, size = 46.dp)
        } else {
            AvatarImage(
                name = avatarName,
                seed = peerName ?: room.roomId,
                size = 46.dp,
                descriptor = peerName?.let { avatarStore.contact(it) ?: guessAvatarForUser(it) }
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = InkPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                preview?.takeIf { it.isNotBlank() } ?: "还没有消息",
                color = InkSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ContactsTab(
    session: Session,
    avatarStore: AvatarStore,
    avatarVersion: Int,
    onOpen: (RoomSummary, String) -> Unit,
    onAvatar: (String) -> Unit,
) {
    val rooms by session.roomService()
        .getRoomSummariesLive(roomSummaryQueryParams { memberships = Membership.activeMemberships() })
        .observeAsState(emptyList())
    val scope = rememberCoroutineScope()
    var directRooms by remember { mutableStateOf<List<Pair<RoomSummary, String>>>(emptyList()) }

    LaunchedEffect(rooms.size) {
        directRooms = withContext(Dispatchers.IO) {
            rooms.mapNotNull { room ->
                val members = runCatching {
                    session.getRoom(room.roomId)?.membershipService()
                        ?.getRoomMembers(roomMemberQueryParams {
                            memberships = listOf(Membership.JOIN)
                            excludeSelf = true
                        })
                }.getOrNull().orEmpty()
                if (members.size == 1) {
                    val other = members.first()
                    room to other.userId
                } else null
            }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(directRooms, key = { it.first.roomId }) { (room, name) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(room, name) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvatarImage(
                    name = usernameOf(name),
                    seed = room.roomId,
                    size = 46.dp,
                    descriptor = avatarStore.contact(name) ?: guessAvatarForUser(name)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(usernameOf(name), color = InkPrimary, fontWeight = FontWeight.Medium)
                    Text("私聊", color = InkSecondary, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = { onAvatar(name) }) { Text("换头像", color = Caramel) }
            }
        }
        if (directRooms.isEmpty()) {
            item { Text("还没有一对一的人。有人私聊你之后会出现在这里。", Modifier.padding(24.dp), color = InkSecondary) }
        }
    }
}

@Composable
private fun GroupsTab(session: Session, avatarStore: AvatarStore, avatarVersion: Int, onCreate: () -> Unit, onOpen: (RoomSummary) -> Unit) {
    val rooms by session.roomService()
        .getRoomSummariesLive(roomSummaryQueryParams { memberships = Membership.activeMemberships() })
        .observeAsState(emptyList())
    val scope = rememberCoroutineScope()
    var groupRooms by remember { mutableStateOf<List<RoomSummary>>(emptyList()) }

    LaunchedEffect(rooms.size) {
        groupRooms = withContext(Dispatchers.IO) {
            rooms.filter { room ->
                val count = runCatching {
                    session.getRoom(room.roomId)?.membershipService()?.getNumberOfJoinedMembers()
                }.getOrNull() ?: 0
                count > 2
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(12.dp).clickable(onClick = onCreate),
            colors = CardDefaults.cardColors(containerColor = MilkTea),
            shape = RoundedCornerShape(18.dp)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("＋", color = InkPrimary, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("新建群聊", color = InkPrimary, fontWeight = FontWeight.Medium)
                    Text("手动选成员，不预生成房间", color = InkSecondary, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(groupRooms, key = { it.roomId }) { room ->
                RoomRow(room, avatarStore, isGroup = true) { onOpen(room) }
            }
            if (groupRooms.isEmpty()) {
                item { Text("还没有群聊。", Modifier.padding(16.dp), color = InkSecondary) }
            }
        }
    }
}

@Composable
private fun MeTab(
    session: Session,
    avatarStore: AvatarStore,
    avatarVersion: Int,
    onConfigureNetwork: () -> Unit,
    onAvatar: () -> Unit,
    onSwitchAccount: () -> Unit,
    onLoggedOut: () -> Unit,
) {
    val network by EasyTierController.state.collectAsState()
    val displayName = remember(session.myUserId) {
        runCatching { session.userService().getUser(session.myUserId)?.displayName }.getOrNull()
            ?: session.myUserId.substringBefore(':').removePrefix("@")
    }
    Column(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CreamCard),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onSwitchAccount).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvatarImage(
                    name = displayName,
                    seed = session.myUserId,
                    size = 52.dp,
                    descriptor = avatarStore.self(),
                    isSelf = true
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(displayName, color = InkPrimary, fontWeight = FontWeight.Medium)
                    Text(session.myUserId, color = InkSecondary, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = onAvatar) { Text("头像", color = Caramel) }
            }
        }

        NetworkBanner(network = network, onConfigure = onConfigureNetwork)

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CreamCard),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("服务器", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                Text(session.sessionParams.homeServerUrl ?: "-", color = InkPrimary, style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = CreamSoft)
                Text("版本", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                Text("${BuildConfig.VERSION_NAME}", color = InkPrimary, style = MaterialTheme.typography.bodySmall)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onSwitchAccount),
            colors = CardDefaults.cardColors(containerColor = CreamCard),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("切换账号", color = InkPrimary, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                Text("›", color = InkSecondary, style = MaterialTheme.typography.titleLarge)
            }
        }

        Spacer(Modifier.weight(1f))
        TextButton(onClick = onLoggedOut, modifier = Modifier.fillMaxWidth()) {
            Text("退出登录", color = Danger)
        }
    }
}

@Composable
private fun CreateRoomDialog(session: Session, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var invites by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            colors = CardDefaults.cardColors(containerColor = CreamCard),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("新建群聊", style = MaterialTheme.typography.titleMedium, color = InkPrimary, fontWeight = FontWeight.Bold)
                OutlinedTextField(name, { name = it }, label = { Text("群名称") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(
                    invites, { invites = it },
                    label = { Text("邀请谁（每行一个 user id）") },
                    placeholder = { Text("@tester2:daisha-matrix.duckdns.org") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
                error?.let { Text(it, color = Danger, style = MaterialTheme.typography.bodySmall) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消", color = InkSecondary) }
                    Button(
                        onClick = {
                            if (busy) return@Button
                            busy = true
                            error = null
                            scope.launch {
                                try {
                                    val params = CreateRoomParams().apply {
                                        this.name = name.trim().ifBlank { "新群聊" }
                                        invitedUserIds.addAll(
                                            invites.lines().map { it.trim() }.filter { it.startsWith("@") }
                                        )
                                    }
                                    session.roomService().createRoom(params)
                                    onDismiss()
                                } catch (t: Throwable) {
                                    error = t.message ?: "创建失败"
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !busy
                    ) { Text(if (busy) "创建中…" else "创建") }
                }
            }
        }
    }
}
