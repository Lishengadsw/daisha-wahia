package com.lanileigh.astrbotchat.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import com.lanileigh.astrbotchat.net.MatrixRoomApi
import com.lanileigh.astrbotchat.settings.AvatarStore
import com.lanileigh.astrbotchat.settings.RoomPrefsStore
import com.lanileigh.astrbotchat.easytier.EasyTierController
import com.lanileigh.astrbotchat.easytier.EasyTierState
import com.lanileigh.astrbotchat.easytier.EasyTierStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
    var profileTarget by remember { mutableStateOf<ProfileTarget?>(null) }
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

    // 等黛莎网络连上后再预加载好友列表（提前加载会因 VPN 未就绪而超时）
    val netState by EasyTierController.state.collectAsState()
    LaunchedEffect(session, netState is EasyTierState.Connected) {
        if (netState !is EasyTierState.Connected) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            FriendCache.load(session.sessionParams.credentials.accessToken, force = true)
        }
    }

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

    // 房间列表在顶层订阅一次，三个 tab 共用。
    // 各 tab 自己 observeAsState(emptyList()) 会导致切 tab 时首帧是空列表 → 列表闪一下才出现，
    // 订阅上移后数据源跨 tab 保持不变，从结构上消除闪烁。
    val rooms by session.roomService()
        .getRoomSummariesLive(roomSummaryQueryParams { memberships = listOf(Membership.JOIN, Membership.INVITE) })
        .observeAsState(emptyList())

    // 下拉刷新：强制重建一次同步，并让联系人重新拉取好友列表
    var refreshing by remember { mutableStateOf(false) }
    var refreshSignal by remember { mutableStateOf(0) }
    val refreshAction: () -> Unit = {
        if (!refreshing) {
            refreshing = true
            refreshSignal++
            scope.launch {
                // 注意：直接调 startSync(true) 在同步已运行时是幂等的、什么都不会发生，
                // 那是"假刷新"。必须 stopSync 打断当前长轮询，再 startSync 发一次新请求，
                // 服务器才会立刻返回自上次 token 以来的新数据。
                withContext(Dispatchers.IO) {
                    runCatching {
                        session.syncService().stopSync()
                        delay(100)
                        session.syncService().startSync(true)
                    }
                }
                // 等这一轮同步把数据写进 LiveData
                delay(900)
                refreshing = false
            }
        }
    }

    // 聊天页不再是"早返回硬切"，而是覆盖在主界面上做滑入/滑出。
    // 退出动画期间 openRoomId 已经是 null，所以要把最后打开的房间记下来，
    // 否则动画播到一半 ChatScreen 会因为 roomId 为空而闪一下。
    var lastRoomId by remember { mutableStateOf<String?>(null) }
    var lastRoomTitle by remember { mutableStateOf("") }
    LaunchedEffect(openRoomId) {
        if (openRoomId != null) {
            lastRoomId = openRoomId
            lastRoomTitle = openRoomTitle
        }
    }

    profileTarget?.let { target ->
        ContactProfileScreen(
            session = session,
            userId = target.userId,
            displayName = target.name,
            isFriend = target.isFriend,
            hasRoom = target.room != null,
            onBack = { profileTarget = null },
            onSendMessage = {
                profileTarget = null
                scope.launch {
                    val roomId = target.room?.roomId
                        ?: withContext(Dispatchers.IO) { findOrCreateDirectRoom(session, target.userId) }
                    roomId?.let {
                        openRoomId = it
                        openRoomTitle = usernameOf(target.userId)
                    }
                }
            },
            onRemoved = { profileTarget = null }
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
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
            // Tab 切换加过渡：方向跟随左右，淡入 + 轻微横向位移。
            // 之前是硬切，四个页面之间跳变很生硬。
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val forward = targetState > initialState
                    val shift = 1f / 14f
                    (
                        slideInHorizontally(animationSpec = tween(260)) { w ->
                            if (forward) (w * shift).toInt() else -(w * shift).toInt()
                        } + fadeIn(animationSpec = tween(220))
                    ).togetherWith(
                        fadeOut(animationSpec = tween(140))
                    )
                },
                label = "tabSwitch"
            ) { currentTab ->
            when (currentTab) {
                0 -> PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = refreshAction,
                    modifier = Modifier.fillMaxSize()
                ) {
                    RoomListTab(
                    session, rooms, avatarStore, avatarVersion,
                    netConnected = netState is EasyTierState.Connected
                ) { room, peer ->
                    openRoomId = room.roomId
                    openRoomTitle = roomTitle(room)
                }
                }
                1 -> PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = refreshAction,
                    modifier = Modifier.fillMaxSize()
                ) {
                    ContactsTab(
                    session = session,
                    rooms = rooms,
                    netConnected = netState is EasyTierState.Connected,
                    avatarStore = avatarStore,
                    avatarVersion = avatarVersion,
                    onOpenProfile = { userId, name, room, isFriend ->
                        profileTarget = ProfileTarget(userId, name, room, isFriend)
                    },
                    onAvatar = { userId ->
                        avatarTargetUserId = userId
                        showAvatarPicker = true
                    },
                    refreshSignal = refreshSignal
                    )
                }
                2 -> PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = refreshAction,
                    modifier = Modifier.fillMaxSize()
                ) {
                    GroupsTab(session, rooms, avatarStore, avatarVersion, onCreate = { showCreate = true }) { room ->
                    openRoomId = room.roomId
                    openRoomTitle = roomTitle(room)
                }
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

        // 聊天页覆盖层：从右侧滑入、返回时滑出，与主界面 Tab 动画风格一致
        AnimatedVisibility(
            visible = openRoomId != null,
            enter = slideInHorizontally(animationSpec = tween(280)) { it } + fadeIn(tween(200)),
            exit = slideOutHorizontally(animationSpec = tween(240)) { it } + fadeOut(tween(180))
        ) {
            lastRoomId?.let { rid ->
                ChatScreen(
                    session = session,
                    roomId = rid,
                    title = lastRoomTitle.ifBlank { openRoomTitle },
                    // 群聊判定复用同一套规则，避免私聊里出现"群信息"
                    isGroup = session.getRoom(rid)?.roomSummary()?.let { isGroupRoom(it) } == true,
                    onBack = { openRoomId = null }
                )
            }
        }
    }
}

/**
 * 2 人房判定：SDK 的 isDirect 依赖账号 m.direct 标记，早期建的私聊可能没标记，
 * 会被误当群聊。这里用「除自己外只有 1 个成员」兜底，两种数据任一命中即视为私聊。
 */
private data class Trio(val userId: String, val room: RoomSummary)

private data class ProfileTarget(
    val userId: String,
    val name: String,
    val room: RoomSummary?,
    val isFriend: Boolean,
)

/**
 * 群聊判定：以服务端真实的 m.room.name 事件为准。
 * RoomSummary.name 就是该事件的内容（空串表示没有命名）。
 * 私聊不会设置房间名，SDK 的 displayName 是本地合成的对方昵称，不能用它判断。
 * isDirect 依赖 m.direct 标记，早期房间可能缺失，因此只作辅助。
 */
private fun isGroupRoom(room: RoomSummary): Boolean =
    !room.isDirect && room.name.isNotBlank()

/**
 * 未读数：优先用服务端 sync 给的 notificationCount；
 * 若为 0（Conduit 不返回 unread_notifications 字段），用本地读位置兜底判断：
 * 最后一条消息不是自己发的、且自己的 read receipt 没指向它 → 视为有未读。
 *
 * 这里返回 1 而不是真实条数：真实条数需要遍历 timeline，代价高；
 * UI 上「有未读」的提示才是关键，进入会话后 markAsRead 会立即归零。
 */
private fun unreadCountOf(room: RoomSummary, session: Session, context: android.content.Context): Int {
    val server = room.notificationCount
    if (server > 0) return server
    val last = room.latestPreviewableEvent?.root ?: return 0
    if (last.senderId == session.myUserId) return 0
    // 用本地记录的「已读位置」判断：SDK 的 getUserReadReceipt 内部 findFirst() 无序返回，
    // 且 Conduit 不返回 unread_notifications，只能自己记。
    val readPos = context.getSharedPreferences("readpos", android.content.Context.MODE_PRIVATE)
        .getString(room.roomId, null)
    return if (readPos == null || last.eventId != readPos) 1 else 0
}

/**
 * 会话标题的唯一来源。
 *
 * 绝不能直接用 SDK 的 displayName：
 * - 群：SDK 在没有 displayName 时会把成员昵称拼成「tester2 🏳️‍⚧️、tester 🏳️‍⚧️」，
 *   而且不同设备缓存不一致（VIVO 显示拼接名，荣耀显示群名）。
 *   m.room.name（RoomSummary.name）是服务端事实，两台设备必然一致。
 * - 私聊：用对方 userId 的用户名，不带 emoji、不带域名。
 */
private fun roomTitle(room: RoomSummary): String {
    if (isGroupRoom(room)) {
        return room.name.takeIf { it.isNotBlank() }
            ?: room.roomId
    }
    // 私聊 / 无名房：优先对方 userId
    room.directUserId?.let { return usernameOf(it) }
    // 没标记 direct 的无名房：不猜名字，用 roomId，避免显示拼接昵称
    return room.name.takeIf { it.isNotBlank() } ?: room.roomId
}

/** 私聊标题用 Matrix 用户名（@ 之前、: 之前的部分），不用带 emoji 的显示名。 */
private fun usernameOf(value: String): String =
    value.substringBefore(':').removePrefix("@").ifBlank { value }

@Composable
private fun RoomListTab(
    session: Session,
    rooms: List<RoomSummary>,
    avatarStore: AvatarStore,
    avatarVersion: Int,
    netConnected: Boolean,
    onOpen: (RoomSummary, String?) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val roomPrefs = remember { RoomPrefsStore(context) }
    var prefsVersion by remember { mutableStateOf(0) }
    var menuRoom by remember { mutableStateOf<RoomSummary?>(null) }
    // 服务端真实加入的房间（null=尚未校验）。SDK 本地会残留已 leave 的空房间，
    // 用服务端 joined_rooms 作为权威数据源过滤，避免幽灵空房间。
    val token = session.sessionParams.credentials.accessToken
    val homeserver = session.sessionParams.homeServerUrl ?: ""
    // 服务端真实房间列表（只用于清理，不用于过滤显示）
    var serverJoined by remember { mutableStateOf<Set<String>?>(null) }
    LaunchedEffect(token) {
        val server = MatrixRoomApi.fetchJoinedRooms(homeserver, token) ?: return@LaunchedEffect
        roomPrefs.joinedRoomsCache = server
        serverJoined = server
    }
    // 清理幽灵房：依赖 rooms，保证房间列表加载后再比对（之前只依赖 token，
    // 在 rooms 还是空列表时跑完，什么都没清掉——这是之前的 bug）。
    LaunchedEffect(serverJoined, rooms.size) {
        val server = serverJoined ?: return@LaunchedEffect
        rooms.filter { it.membership == Membership.JOIN && it.roomId !in server }
            .forEach { ghost ->
                withContext(Dispatchers.IO) { runCatching { session.roomService().leaveRoom(ghost.roomId) } }
            }
        // 同一个人可能积压了多个 direct 房（历史上反复邀请/接受造成）。
        // 保留有消息的那个，没消息的重复房自动 leave，从源头清掉「多个 tester 会话」。
        rooms.filter { it.membership == Membership.JOIN && it.directUserId != null }
            .groupBy { it.directUserId }
            .forEach { (_, group) ->
                if (group.size <= 1) return@forEach
                val keep = group.maxByOrNull {
                    it.latestPreviewableEvent?.root?.originServerTs ?: 0L
                }
                group.filter { it.roomId != keep?.roomId }.forEach { dup ->
                    val noMsg = dup.latestPreviewableEvent?.root?.eventId == null &&
                        (dup.notificationCount ?: 0) == 0
                    if (noMsg) {
                        withContext(Dispatchers.IO) { runCatching { session.roomService().leaveRoom(dup.roomId) } }
                    }
                }
            }
    }
    // 消息列表只显示已加入的房间。Matrix 房间邀请不作为消息展示——
    // 好友邀请统一走联系人页的「好友请求」（服务端好友 API，稳定可靠）。
    // 这样也彻底避免 SDK 本地残留 INVITE 变成幽灵邀请卡列表。
    val visibleRooms = remember(rooms, prefsVersion) {
        val sorted = rooms.filter { room ->
            if (room.membership != Membership.JOIN || roomPrefs.isDismissed(room.roomId)) return@filter false
            // 幽灵房：既没有群名、也不是 direct、又没有任何消息 —— SDK 里残留的空壳，
            // 只会在列表里显示一串 roomId。服务端清理是异步的，这里同步挡一下，
            // 避免用户看到莫名其妙的 !xxx:domain 条目。
            val noIdentity = room.name.isBlank() && !room.isDirect
            val noMessages = room.latestPreviewableEvent?.root?.eventId == null &&
                    (room.notificationCount ?: 0) == 0
            !(noIdentity && noMessages)
        }.sortedWith(compareByDescending<RoomSummary> { roomPrefs.isPinned(it.roomId) }
            .thenByDescending { it.latestPreviewableEvent?.root?.originServerTs ?: 0L })
        // 同一个 peer 的 direct 房只显示一个（排序后第一个 = 置顶/最新消息）。
        // 历史上反复邀请/接受会积压多个 direct 房，之前全部列出 → 「多个 tester 会话」。
        val seenPeers = HashSet<String>()
        sorted.filter { room ->
            val peer = room.directUserId ?: return@filter true
            seenPeers.add(peer)
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(visibleRooms, key = { it.roomId }) { room ->
            // RoomSummary 的 these 字段由 SDK 同步维护，直接用，无需异步查成员（消除闪烁）
            // isDirect 是 SDK 最稳定的字段：direct=私聊，否则群聊。
            // 不用 joinedMembersCount 判断——成员列表 lazy 加载时它会偏小（3人房报2人）。
            val peerId = if (room.isDirect) room.directUserId else null
            RoomRow(
                room, avatarStore,
                isGroup = isGroupRoom(room),
                peerName = peerId,
                pinned = roomPrefs.isPinned(room.roomId),
                muted = roomPrefs.isMuted(room.roomId),
                unread = unreadCountOf(room, session, context),
                onLongClick = { menuRoom = room },
            ) {
                onOpen(room, peerId)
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

    menuRoom?.let { room ->
        AlertDialog(
            onDismissRequest = { menuRoom = null },
            title = { Text("会话操作", color = InkPrimary) },
            text = {
                Column {
                    TextButton(onClick = {
                        val v = !roomPrefs.isPinned(room.roomId)
                        roomPrefs.setPinned(room.roomId, v)
                        prefsVersion++
                        menuRoom = null
                        showToast(context, if (v) "已置顶" else "已取消置顶")
                    }) { Text(if (roomPrefs.isPinned(room.roomId)) "取消置顶" else "置顶会话", color = Caramel) }
                    TextButton(onClick = {
                        val v = !roomPrefs.isMuted(room.roomId)
                        roomPrefs.setMuted(room.roomId, v)
                        prefsVersion++
                        menuRoom = null
                        showToast(context, if (v) "已免打扰" else "已取消免打扰")
                    }) { Text(if (roomPrefs.isMuted(room.roomId)) "取消免打扰" else "免打扰", color = Caramel) }
                    TextButton(onClick = {
                        val target = menuRoom ?: return@TextButton
                        val group = isGroupRoom(target)
                        roomPrefs.setDismissed(target.roomId)
                        prefsVersion++
                        scope.launch {
                            // 群聊：真正退出房间；私聊：只做本地隐藏，不 leaveRoom，
                            // 否则对方会看到"你已退出"，那不是私聊该有的行为。
                            if (group) {
                                withContext(Dispatchers.IO) {
                                    runCatching { session.roomService().leaveRoom(target.roomId) }
                                }
                            }
                            menuRoom = null
                            showToast(context, if (group) "已退出群聊" else "已删除会话")
                        }
                    }) {
                        Text(
                            if (menuRoom?.let { isGroupRoom(it) } == true) "退出群聊" else "删除会话",
                            color = Danger
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { menuRoom = null }) { Text("关闭") } }
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RoomRow(
    room: RoomSummary,
    avatarStore: AvatarStore,
    isGroup: Boolean,
    peerName: String? = null,
    pinned: Boolean = false,
    muted: Boolean = false,
    unread: Int = 0,
    onLongClick: () -> Unit = {},
    onClick: () -> Unit,
) {
    val latestEvent = room.latestPreviewableEvent
    val rawBody = latestEvent?.root?.getClearContent()?.get("body") as? String
    // 最后一条被撤回后正文为空，但事件仍在。此时显示"消息已撤回"，
    // 不要显示"还没有消息"——那会让用户以为整个会话是空的。
    val preview = when {
        !rawBody.isNullOrBlank() -> rawBody
        latestEvent != null -> "消息已撤回"
        else -> null
    }
    val timestamp = latestEvent?.root?.originServerTs
    val timeText = timestamp?.let { formatClock(it) }
    // 标题统一走 roomTitle()：群用 m.room.name，私聊用对方 userId，绝不用 SDK 拼接名
    val roomName = roomTitle(room)
    val title = roomName
    val avatarName = if (isGroup) roomName else (peerName?.let { usernameOf(it) } ?: roomName)
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (pinned) Text("置顶 ", color = Caramel, style = MaterialTheme.typography.labelSmall)
                Text(
                    title,
                    color = InkPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                preview?.takeIf { it.isNotBlank() } ?: "还没有消息",
                color = InkSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            if (timeText != null) {
                Text(timeText, color = InkSecondary, style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(6.dp))
            if (unread > 0 && !muted) {
                Box(
                    Modifier.size(18.dp).background(Caramel, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (unread > 99) "99+" else unread.toString(),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            } else if (muted && unread > 0) {
                Box(Modifier.size(8.dp).background(InkSecondary, CircleShape))
            }
        }
    }
}

/**
 * 好友列表进程内缓存：App 进入主页即预加载，联系人页直接用缓存秒开。
 * 缓存有效期 60 秒，过期或切换账号时后台刷新；刷新失败保留旧数据。
 */
private object FriendCache {
    private const val TTL_MS = 60_000L
    var token: String = ""
    var friends: List<FriendsApi.Friend> = emptyList()
    var loadedAt: Long = 0L
    private var loading = false

    fun isFresh(t: String): Boolean =
        token == t && loadedAt > 0 && System.currentTimeMillis() - loadedAt < TTL_MS

    suspend fun load(t: String, force: Boolean = false): List<FriendsApi.Friend>? {
        if (!force && isFresh(t)) return friends
        if (loading && token == t) return null
        loading = true
        try {
            when (val r = FriendsApi.list(t)) {
                is FriendsApi.Result.Ok -> {
                    token = t
                    friends = r.data
                    loadedAt = System.currentTimeMillis()
                    return r.data
                }
                is FriendsApi.Result.Failed -> return null  // 失败保留旧缓存
            }
        } finally {
            loading = false
        }
    }
}

@Composable
private fun ContactsTab(
    session: Session,
    rooms: List<RoomSummary>,
    netConnected: Boolean,
    avatarStore: AvatarStore,
    avatarVersion: Int,
    onOpenProfile: (String, String, RoomSummary?, Boolean) -> Unit,
    onAvatar: (String) -> Unit,
    refreshSignal: Int = 0,
) {
    val scope = rememberCoroutineScope()
    val token = session.sessionParams.credentials.accessToken

    // 先用缓存立即渲染，不等网络
    var friends by remember {
        mutableStateOf(if (FriendCache.token == token) FriendCache.friends else emptyList())
    }
    var friendsLoaded by remember { mutableStateOf(FriendCache.token == token && FriendCache.loadedAt > 0) }
    var showAdd by remember { mutableStateOf(false) }
    var showRequests by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf(0) }

    // 服务端好友列表（API 失败时静默回退到双人房推导）
    LaunchedEffect(token, refresh, netConnected, refreshSignal) {
        // 启动时已预加载；这里确保网络就绪且缓存就绪后同步到本地 state
        if (!netConnected) {
            // 网络未就绪时先用缓存（可能为空），等网络好了下面的 LaunchedEffect 会回来
            friends = FriendCache.friends
            return@LaunchedEffect
        }
        val result = withContext(Dispatchers.IO) {
            FriendCache.load(token, force = refresh > 0 || refreshSignal > 0)
        }
        friends = result ?: FriendCache.friends
        friendsLoaded = true
    }

    // 联系人 = 服务端好友关系（唯一真源）。
    // 不再把「本地双人房」混进来：那是消息列表的概念，混入会导致
    // 同一个人在联系人里既像好友又像私聊，语义混乱。
    // 每个好友若已有私聊房就带出来，点进去直接进房；没有就现建。
    val directByUser = remember(rooms) {
        rooms.filter { room ->
            // 排除「只有自己」的空房：历史上建房失败或被对方拒绝时会留下这种房，
            // 若把它当作联系人的私聊入口，点进去永远是空白且发不出去。
            room.isDirect && room.otherMemberIds.isNotEmpty() &&
                    (room.joinedMembersCount ?: 2) >= 2
        }.mapNotNull { room ->
            room.directUserId?.let { it to room }
        }
            // 同一个人可能有多个 direct 房（历史重复建房）——必须取「最近有消息」的那个，
            // 否则可能指向一个空房，导致点"发消息"进入空白会话且发不出去。
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, list) ->
                list.maxByOrNull { it.latestPreviewableEvent?.root?.originServerTs ?: 0L } ?: list.first()
            }
    }
    // 好友分组：服务端好友，唯一真源
    val friendEntries = remember(friends, directByUser) {
        friends.distinctBy { it.userId }.map { f ->
            Triple(f.userId, f.name, directByUser[f.userId])
        }
    }
    // 最近会话分组：有私聊房但尚未加好友的人（如 bot 人格），单列且不混入好友
    val strangerEntries = remember(rooms, friends) {
        val friendIds = friends.map { it.userId }.toSet()
        rooms.filter { it.isDirect }
            .mapNotNull { room -> room.directUserId?.let { Trio(it, room) } }
            .filter { it.userId !in friendIds }
            .distinctBy { it.userId }
            .map { Triple(it.userId, usernameOf(it.userId), it.room) }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { showAdd = true },
                modifier = Modifier.weight(1f),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = Caramel, contentColor = androidx.compose.ui.graphics.Color.White
                )
            ) { Text("添加好友") }
            OutlinedButton(onClick = { showRequests = true }, modifier = Modifier.weight(1f)) { Text("好友请求") }
        }
        LazyColumn(
            Modifier.fillMaxSize().weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (friendEntries.isNotEmpty()) {
                item(key = "hdr_friends") {
                    Text("我的好友（${friendEntries.size}）", color = InkSecondary,
                        style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                }
            }
            items(items = friendEntries, key = { triple: Triple<String, String, RoomSummary?> -> "f_" + triple.first }) { (userId, name, room) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenProfile(userId, name, room, true) }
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
                    }
                    // 头像取自 Matrix 用户资料，不再本地指定
                }
            }
            if (strangerEntries.isNotEmpty()) {
                item(key = "hdr_recent") {
                    Text("最近会话（未加好友）", color = InkSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp))
                }
                items(items = strangerEntries, key = { triple: Triple<String, String, RoomSummary?> -> "s_" + triple.first }) { (userId, name, room) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onOpenProfile(userId, name, room, false) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MatrixAvatar(session = session, userId = userId, name = usernameOf(name), size = 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(usernameOf(name), color = InkPrimary, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            if (friendEntries.isEmpty() && strangerEntries.isEmpty()) {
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
    // 第一优先：SDK 标记为 direct 且对方正是此人的房间（最准确）
    summaries.firstOrNull { it.isDirect && it.directUserId == peerId }?.let { room ->
        if (room.membership == Membership.INVITE) runCatching { session.roomService().joinRoom(room.roomId) }
        return@withContext room.roomId
    }

    for (room in summaries) {
        // 群聊必然有 m.room.name，私聊不会命名 —— 必须排除，
        // 否则懒加载成员时 3 人群可能只返回 1 个成员，被误判成私聊房（点私聊进群的根因）。
        if (room.name.isNotBlank()) continue
        // 已被标记为「与别人」的私聊，跳过；与本人匹配的已在上方处理
        if (room.isDirect && room.directUserId != null && room.directUserId != peerId) continue
        // 跳过只有自己的空房（建房失败/被拒后残留），否则会一直进空白会话
        if ((room.joinedMembersCount ?: 0) <= 1 && room.otherMemberIds.isEmpty()) continue
        // 注意：不要用 joinedMembersCount 预过滤。m.direct 是每个账号独立的账户数据，
        // 对方建的私聊房在自己视角 isDirect=false，且该字段在懒加载时可能报错值（3 人报 2 人），
        // 用它过滤会导致找不到已有房间、反复新建。直接以成员列表为准（权威、会真正查服务端）。
        // 以服务端 joined_members 为准：SDK 的 getRoomMembers 受懒加载与本地缓存影响，
        // 可能返回不完整列表，导致找不到已有私聊房而反复新建。
        val hs = session.sessionParams.homeServerUrl ?: ""
        val tk = session.sessionParams.credentials.accessToken
        val httpMembers = com.lanileigh.astrbotchat.net.MatrixRoomApi
            .fetchJoinedMemberIds(hs, tk, room.roomId)
        val members = httpMembers?.map { it to true }
            ?: runCatching {
                session.getRoom(room.roomId)?.membershipService()
                    ?.getRoomMembers(roomMemberQueryParams {
                        memberships = listOf(Membership.JOIN, Membership.INVITE)
                        excludeSelf = true
                    })
            }.getOrNull().orEmpty().map { it.userId to true }
        val others = members.map { it.first }.filter { it != session.myUserId }
        if (others.size == 1 && others.first() == peerId) {
            if (room.membership == Membership.INVITE) {
                runCatching { session.roomService().joinRoom(room.roomId) }
            }
            return@withContext room.roomId
        }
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
private fun GroupsTab(session: Session, rooms: List<RoomSummary>, avatarStore: AvatarStore, avatarVersion: Int, onCreate: () -> Unit, onOpen: (RoomSummary) -> Unit) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val roomPrefs = remember { RoomPrefsStore(context) }
    var prefsVersion by remember { mutableStateOf(0) }
    var menuRoom by remember { mutableStateOf<RoomSummary?>(null) }
    val token = session.sessionParams.credentials.accessToken
    val homeserver = session.sessionParams.homeServerUrl ?: ""
    // 预加载成员列表：SDK 默认 lazy loading，joinedMembersCount 可能不准（3人房显示2人），
    // 导致群聊判断错误。启动时补全，LiveData 更新后自动重算。
    // 预加载成员补齐 joinedMembersCount（SDK 默认 lazy loading 会偏小）
    LaunchedEffect(rooms.size) {
        withContext(Dispatchers.IO) {
            rooms.filter { it.membership == Membership.JOIN }.forEach { r ->
                runCatching { session.getRoom(r.roomId)?.membershipService()?.loadRoomMembersIfNeeded() }
            }
        }
    }

    // 同步推导：用 SDK 同步字段，显示信任 LiveData，只排除用户主动退出的房
    val groupRooms = remember(rooms, prefsVersion) {
        rooms.filter { room ->
            isGroupRoom(room) && !roomPrefs.isDismissed(room.roomId)
        }
    }

    // 待处理的群聊邀请：Matrix 房间邀请此前被整体隐藏（为了不做幽灵邀请卡），
    // 结果邀请发出后对方没有任何入口能接受。这里在群聊页顶部给一个明确入口。
    // 刚点过「加入」的房间：joinRoom 返回成功后本地 membership 要等 sync 才变 JOIN（实测约 10s），
    // 期间邀请卡片会一直赖着不走。用本地集合做乐观更新，立即隐藏。
    var handledInvites by remember { mutableStateOf(emptySet<String>()) }
    val inviteRooms = remember(rooms, handledInvites) {
        rooms.filter { it.membership == Membership.INVITE && it.roomId !in handledInvites }
    }

    Column(Modifier.fillMaxSize()) {
        if (inviteRooms.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = CreamSoft),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "群聊邀请（${inviteRooms.size}）",
                        color = InkPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    inviteRooms.forEach { invite ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    invite.name.takeIf { it.isNotBlank() } ?: invite.roomId,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    invite.inviterId?.substringBefore(":")?.removePrefix("@") ?: "邀请你加入",
                                    color = InkSecondary,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    val (ok, detail) = MatrixRoomApi.joinRoom(
                                        homeserver = session.sessionParams.homeServerUrl.orEmpty(),
                                        token = session.sessionParams.credentials.accessToken,
                                        roomId = invite.roomId,
                                    )
                                    if (ok) handledInvites = handledInvites + invite.roomId
                                    android.widget.Toast.makeText(
                                        context,
                                        if (ok) "已加入群聊" else "加入失败：" + detail.take(60),
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            }) { Text("加入", color = Caramel) }
                            TextButton(onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        runCatching { session.roomService().leaveRoom(invite.roomId) }
                                    }
                                    android.widget.Toast.makeText(context, "已忽略邀请", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }) { Text("忽略", color = InkSecondary) }
                        }
                    }
                }
            }
        }
        Card(
            onClick = onCreate,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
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
                GroupRow(room, onLongClick = { menuRoom = room }) { onOpen(room) }
            }
            if (groupRooms.isEmpty()) {
                item { Text("还没有群聊。", Modifier.padding(16.dp), color = InkSecondary) }
            }
        }
    }

    menuRoom?.let { room ->
        AlertDialog(
            onDismissRequest = { menuRoom = null },
            title = { Text("群聊操作", color = InkPrimary) },
            text = {
                Column {
                    TextButton(onClick = { menuRoom = null }) { Text("进入群聊", color = Caramel) }
                    TextButton(onClick = {
                        roomPrefs.setDismissed(room.roomId)
                        prefsVersion++
                        scope.launch {
                            withContext(Dispatchers.IO) { runCatching { session.roomService().leaveRoom(room.roomId) } }
                            menuRoom = null
                            showToast(context, "已退出群聊")
                        }
                    }) { Text("退出群聊", color = Danger) }
                }
            },
            confirmButton = { TextButton(onClick = { menuRoom = null }) { Text("关闭") } }
        )
    }
}

/** 群聊行：仿联系人样式，群头像 + 群名 + 成员数，不显示最后消息时间。 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun GroupRow(room: RoomSummary, onLongClick: () -> Unit = {}, onClick: () -> Unit) {
    val name = roomTitle(room).takeIf { it.isNotBlank() } ?: "群聊"
    val memberCount = room.joinedMembersCount ?: 0
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GroupAvatar(name, size = 46.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(name, color = InkPrimary, fontWeight = FontWeight.Medium, maxLines = 1)
            Text(
                if (memberCount >= 2) "$memberCount 位成员" else "群聊",
                color = InkSecondary, style = MaterialTheme.typography.labelSmall
            )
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
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable(onClick = onSwitchAccount).padding(16.dp),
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
            onClick = onSwitchAccount,
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CreamCard),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("切换账号", color = InkPrimary, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                Text("›", color = InkSecondary, style = MaterialTheme.typography.titleLarge)
            }
        }

        Card(
            onClick = onSettings,
            modifier = Modifier.fillMaxWidth(),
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
