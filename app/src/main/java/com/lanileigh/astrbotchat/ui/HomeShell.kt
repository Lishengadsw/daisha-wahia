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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.OutlinedButton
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
import com.lanileigh.astrbotchat.net.FriendsApi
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
import org.matrix.android.sdk.api.session.room.model.create.CreateRoomPreset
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
    var showSettings by remember { mutableStateOf(false) }
    var avatarTargetUserId by remember { mutableStateOf<String?>(null) }
    var avatarVersion by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { EasyTierStore(context) }
    val avatarStore = remember { AvatarStore(context) }

    if (showSettings) {
        SettingsScreen(
            session = session,
            onBack = { showSettings = false },
            onConfigureNetwork = { showNetwork = true },
            onSwitchAccount = onSwitchAccount,
            onLoggedOut = onLoggedOut,
            onChangeAvatar = {
                showSettings = false
                avatarTargetUserId = null
                showAvatarPicker = true
            }
        )
        return
    }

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
                    onOpenFriend = { friend ->
                        // 找已有的双人房；没有就建一个并邀请，然后进聊天页
                        scope.launch {
                            val existing = withContext(Dispatchers.IO) {
                                findOrCreateDirectRoom(session, friend.userId)
                            }
                            existing?.let {
                                openRoomId = it
                                openRoomTitle = usernameOf(friend.userId)
                            }
                        }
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
                    onSettings = { showSettings = true },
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
        .getRoomSummariesLive(roomSummaryQueryParams { memberships = listOf(Membership.JOIN, Membership.INVITE) })
        .observeAsState(emptyList())
    var meta by remember { mutableStateOf<Map<String, RoomMeta>>(emptyMap()) }
    val scope = rememberCoroutineScope()

    val roomIdsKey = remember(rooms) { rooms.map { it.roomId }.sorted().joinToString("|") }
    LaunchedEffect(roomIdsKey) {
        meta = withContext(Dispatchers.IO) {
            rooms.associate { room ->
                val joined = runCatching {
                    session.getRoom(room.roomId)?.membershipService()
                        ?.getRoomMembers(roomMemberQueryParams {
                            memberships = listOf(Membership.JOIN)
                            excludeSelf = true
                        })
                }.getOrNull().orEmpty()
                // 对方还未接受邀请时，也要能从 INVITE 里取到名字，标题才不会变成空房/房号
                val invited = runCatching {
                    session.getRoom(room.roomId)?.membershipService()
                        ?.getRoomMembers(roomMemberQueryParams {
                            memberships = listOf(Membership.INVITE)
                            excludeSelf = true
                        })
                }.getOrNull().orEmpty()
                val count = runCatching {
                    session.getRoom(room.roomId)?.membershipService()?.getNumberOfJoinedMembers()
                }.getOrNull() ?: (joined.size + 1)
                room.roomId to RoomMeta(
                    isGroup = count > 2,
                    peerName = (joined + invited).firstOrNull()?.userId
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
            val isInvite = room.membership == Membership.INVITE
            RoomRow(
                room, avatarStore,
                isGroup = m?.isGroup ?: !room.isDirect,
                peerName = m?.peerName,
                isInvite = isInvite,
                onAccept = {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            runCatching { session.roomService().joinRoom(room.roomId) }
                        }
                    }
                },
                onReject = {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            runCatching { session.roomService().leaveRoom(room.roomId) }
                        }
                    }
                }
            ) {
                if (!isInvite) onOpen(room, m?.peerName)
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
    isInvite: Boolean = false,
    onAccept: () -> Unit = {},
    onReject: () -> Unit = {},
    onClick: () -> Unit,
) {
    val preview = if (isInvite) "邀请你加入聊天" else room.latestPreviewableEvent?.root?.getClearContent()?.get("body") as? String
    val timestamp = room.latestPreviewableEvent?.root?.originServerTs
    val timeText = timestamp?.let { formatClock(it) }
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
                color = if (isInvite) Caramel else InkSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isInvite) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onReject) { Text("拒绝", color = InkSecondary) }
                TextButton(onClick = onAccept) { Text("接受", color = Caramel) }
            }
        } else if (timeText != null) {
            // 微信式：最后一条消息时间显示在右侧顶部，小字灰色
            Box(Modifier.align(Alignment.Top)) {
                Text(timeText, color = InkSecondary, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun ContactsTab(
    session: Session,
    avatarStore: AvatarStore,
    avatarVersion: Int,
    onOpen: (RoomSummary, String) -> Unit,
    onOpenFriend: (FriendsApi.Friend) -> Unit,
    onAvatar: (String) -> Unit,
) {
    val rooms by session.roomService()
        .getRoomSummariesLive(roomSummaryQueryParams { memberships = listOf(Membership.JOIN, Membership.INVITE) })
        .observeAsState(emptyList())
    val scope = rememberCoroutineScope()
    val token = session.sessionParams.credentials.accessToken

    var friends by remember { mutableStateOf<List<FriendsApi.Friend>>(emptyList()) }
    var friendsLoaded by remember { mutableStateOf(false) }
    var directRooms by remember { mutableStateOf<List<Pair<RoomSummary, String>>>(emptyList()) }
    var showAdd by remember { mutableStateOf(false) }
    var showRequests by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf(0) }

    // 服务端好友列表（API 失败时静默回退到双人房推导）
    LaunchedEffect(token, refresh) {
        friendsLoaded = false
        when (val r = FriendsApi.list(token)) {
            is FriendsApi.Result.Ok -> friends = r.data
            is FriendsApi.Result.Failed -> friends = emptyList()
        }
        friendsLoaded = true
    }

    // 本地双人房推导，作为兜底 + 快速进房的依据
    val roomIdsKey = remember(rooms) { rooms.map { it.roomId }.sorted().joinToString("|") }
    LaunchedEffect(roomIdsKey, refresh) {
        directRooms = withContext(Dispatchers.IO) {
            rooms.mapNotNull { room ->
                // 一次查询拿 JOIN+INVITE，避免两次 IO
                val members = runCatching {
                    session.getRoom(room.roomId)?.membershipService()
                        ?.getRoomMembers(roomMemberQueryParams {
                            memberships = listOf(Membership.JOIN, Membership.INVITE)
                            excludeSelf = true
                        })
                }.getOrNull().orEmpty()
                if (members.size == 1) room to members.first().userId else null
            }
        }
    }

    // 合并：好友优先（带 name），双人房里不在好友列表的也显示（兜底）
    val directByUser = directRooms.associateBy { it.second }
    val entries = remember(friends, directRooms) {
        val result = mutableListOf<Triple<String, String, RoomSummary?>>()
        friends.forEach { f ->
            result.add(Triple(f.userId, f.name, directByUser[f.userId]?.first))
        }
        directRooms.forEach { (room, uid) ->
            if (friends.none { it.userId == uid }) {
                result.add(Triple(uid, usernameOf(uid), room))
            }
        }
        // 强制按 userId 去重：好友与双人房可能同时贡献同一人，
        // 重复 key 会让 LazyColumn 抛 IllegalArgumentException 直接闪退。
        result.distinctBy { it.first }.toList()
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = { showAdd = true }, modifier = Modifier.weight(1f)) { Text("添加好友") }
            OutlinedButton(onClick = { showRequests = true }, modifier = Modifier.weight(1f)) { Text("好友请求") }
        }
        LazyColumn(
            Modifier.fillMaxSize().weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items = entries, key = { triple: Triple<String, String, RoomSummary?> -> triple.first }) { (userId, name, room) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (room != null) onOpen(room, userId)
                            else onOpenFriend(FriendsApi.Friend(userId, name))
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MatrixAvatar(
                        session = session,
                        userId = userId,
                        name = usernameOf(name),
                        size = 46.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(usernameOf(name), color = InkPrimary, fontWeight = FontWeight.Medium)
                        Text(
                            if (!friendsLoaded || friends.any { it.userId == userId }) "好友" else "私聊",
                            color = InkSecondary, style = MaterialTheme.typography.labelSmall
                        )
                    }
                    // 头像取自 Matrix 用户资料，不再本地指定
                }
            }
            if (entries.isEmpty()) {
                item { Text("还没有好友。点「添加好友」发起请求。", Modifier.padding(24.dp), color = InkSecondary) }
            }
        }
    }

    if (showAdd) {
        AddFriendDialog(
            token = token,
            myUserId = session.myUserId,
            onDismiss = { showAdd = false },
            onAdded = { showAdd = false; refresh++ }
        )
    }
    if (showRequests) {
        FriendRequestsDialog(
            token = token,
            onDismiss = { showRequests = false },
            onChanged = { refresh++ }
        )
    }
}

/** 找与某人的双人房；没有就建一个并邀请，返回 roomId。 */
private suspend fun findOrCreateDirectRoom(session: Session, peerId: String): String? = withContext(Dispatchers.IO) {
    // 先找已有双人房
    val summaries = runCatching {
        session.roomService().getRoomSummaries(roomSummaryQueryParams { memberships = listOf(Membership.JOIN, Membership.INVITE) })
    }.getOrNull().orEmpty()
    for (room in summaries) {
        // 关键：把 INVITE 也算进来。否则「已邀请但对方未接受」的房间会被当成不存在，
        // 每次点好友都新建一个房，导致会话列表出现多个同名人私聊。
        val members = runCatching {
            session.getRoom(room.roomId)?.membershipService()
                ?.getRoomMembers(roomMemberQueryParams {
                    memberships = listOf(Membership.JOIN, Membership.INVITE)
                    excludeSelf = true
                })
        }.getOrNull().orEmpty()
        if (members.size == 1 && members.first().userId == peerId) return@withContext room.roomId
    }
    // 没有就建一个
    return@withContext runCatching {
        val params = CreateRoomParams().apply {
            invitedUserIds.add(peerId)
            preset = CreateRoomPreset.PRESET_TRUSTED_PRIVATE_CHAT
            isDirect = true
        }
        session.roomService().createRoom(params)
    }.getOrNull()
}

@Composable
private fun AddFriendDialog(token: String, myUserId: String, onDismiss: () -> Unit, onAdded: () -> Unit) {
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            colors = CardDefaults.cardColors(containerColor = CreamCard),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("添加好友", style = MaterialTheme.typography.titleMedium, color = InkPrimary, fontWeight = FontWeight.Bold)
                if (done) {
                    Text("请求已发出，等待对方接受。", color = InkPrimary)
                    TextButton(onClick = onAdded, modifier = Modifier.fillMaxWidth()) { Text("完成") }
                } else {
                    OutlinedTextField(
                        input, { input = it },
                        label = { Text("对方用户名") },
                        placeholder = { Text("username") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true
                    )
                    Text("提示：输入用户名即可，系统会自动补全服务器地址。", color = InkSecondary, style = MaterialTheme.typography.labelSmall)
                    error?.let { Text(it, color = Danger, style = MaterialTheme.typography.bodySmall) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消", color = InkSecondary) }
                        Button(
                            onClick = {
                                val name = input.trim().substringBefore(':').removePrefix("@")
                                if (name.isBlank()) { error = "请输入用户名"; return@Button }
                                busy = true; error = null
                                scope.launch {
                                    val server = myUserId.substringAfter(':', "").ifBlank { "daisha-matrix.duckdns.org" }
                                    val fullId = "@$name:$server"
                                    when (val r = FriendsApi.add(token, fullId)) {
                                        is FriendsApi.Result.Ok -> done = true
                                        is FriendsApi.Result.Failed -> error = r.message
                                    }
                                    busy = false
                                }
                            },
                            modifier = Modifier.weight(1f), enabled = !busy
                        ) { Text(if (busy) "发送中…" else "发送") }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendRequestsDialog(token: String, onDismiss: () -> Unit, onChanged: () -> Unit) {
    var requests by remember { mutableStateOf<FriendsApi.Requests?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(token) {
        when (val r = FriendsApi.requests(token)) {
            is FriendsApi.Result.Ok -> requests = r.data
            is FriendsApi.Result.Failed -> error = r.message
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            colors = CardDefaults.cardColors(containerColor = CreamCard),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(
                Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("好友请求", style = MaterialTheme.typography.titleMedium, color = InkPrimary, fontWeight = FontWeight.Bold)
                error?.let { Text(it, color = Danger, style = MaterialTheme.typography.bodySmall) }
                val incoming = requests?.incoming.orEmpty()
                if (incoming.isEmpty() && requests != null) {
                    Text("没有待处理请求", color = InkSecondary, style = MaterialTheme.typography.bodySmall)
                }
                incoming.forEach { req ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(req.name, color = InkPrimary, fontWeight = FontWeight.Medium)
                            Text(req.userId, color = InkSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick = {
                            busy = true
                            scope.launch {
                                FriendsApi.respond(token, req.id, accept = false)
                                requests = requests?.copy(incoming = incoming.filter { it.id != req.id })
                                busy = false; onChanged()
                            }
                        }, enabled = !busy) { Text("拒绝", color = InkSecondary) }
                        TextButton(onClick = {
                            busy = true
                            scope.launch {
                                when (FriendsApi.respond(token, req.id, accept = true)) {
                                    is FriendsApi.Result.Ok -> {
                                        requests = requests?.copy(incoming = incoming.filter { it.id != req.id })
                                        onChanged()
                                    }
                                    is FriendsApi.Result.Failed -> error = "接受失败"
                                }
                                busy = false
                            }
                        }, enabled = !busy) { Text("接受", color = Caramel) }
                    }
                }
                val outgoing = requests?.outgoing.orEmpty()
                if (outgoing.isNotEmpty()) {
                    Text("已发出", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    outgoing.forEach { req -> Text(req.name, color = InkSecondary, style = MaterialTheme.typography.bodySmall) }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("关闭") }
            }
        }
    }
}


@Composable
private fun GroupsTab(session: Session, avatarStore: AvatarStore, avatarVersion: Int, onCreate: () -> Unit, onOpen: (RoomSummary) -> Unit) {
    val rooms by session.roomService()
        .getRoomSummariesLive(roomSummaryQueryParams { memberships = listOf(Membership.JOIN, Membership.INVITE) })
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
    onSettings: () -> Unit,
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

        Card(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onSettings),
            colors = CardDefaults.cardColors(containerColor = CreamCard),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("设置", color = InkPrimary, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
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
                    placeholder = { Text("@username:your-server") },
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
