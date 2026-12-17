package com.lanileigh.astrbotchat.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import com.lanileigh.astrbotchat.net.MatrixRoomApi
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lanileigh.astrbotchat.settings.AvatarStore
import com.lanileigh.astrbotchat.settings.ChatBackgroundStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.matrix.android.sdk.api.session.Session
import org.matrix.android.sdk.api.session.content.ContentAttachmentData
import org.matrix.android.sdk.api.session.events.model.EventType
import org.matrix.android.sdk.api.session.getRoom
import org.matrix.android.sdk.api.session.room.model.message.MessageType
import org.matrix.android.sdk.api.session.room.timeline.Timeline
import org.matrix.android.sdk.api.session.room.timeline.TimelineEvent
import org.matrix.android.sdk.api.session.room.timeline.TimelineSettings
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.border
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.foundation.Canvas

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(session: Session, roomId: String, title: String, isGroup: Boolean = false, onBack: () -> Unit) {
    var events by remember { mutableStateOf<List<TimelineEvent>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var showEmoji by remember { mutableStateOf(false) }
    var showPlusMenu by remember { mutableStateOf(false) }
    var showRoomInfo by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingRecall by remember { mutableStateOf<TimelineEvent?>(null) }
    var showRecallEdit by remember { mutableStateOf(false) }
    var recallingText by remember { mutableStateOf("") }
    var uploading by remember { mutableStateOf(false) }
    var pendingImages by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val listState = rememberLazyListState()

    // ---- 已读状态 ----
    // 逻辑收拢到 ui/ChatReadState.kt（私聊 read position + receipts 双证据，群聊按回执人数）。
    // 只关心「自己发的最后一条」：微信也是这样，历史消息不逐个标已读。
    val myUserId = session.myUserId
    // 必须基于「排序后」的列表判断，否则最后一条自己的消息可能算错位置
    val sortedEvents = remember(events) {
        events.sortedWith(compareBy { it.root.originServerTs ?: Long.MAX_VALUE })
    }
    val lastMineIndex = remember(sortedEvents, myUserId) {
        sortedEvents.indexOfLast { it.senderInfo.userId == myUserId }
    }
    val lastMineEventId = remember(sortedEvents, lastMineIndex) {
        sortedEvents.getOrNull(lastMineIndex)?.eventId
    }
    val readLabel = rememberReadLabel(
        session = session,
        roomId = roomId,
        sortedEvents = sortedEvents,
        myUserId = myUserId,
        isGroup = isGroup,
        lastMineIndex = lastMineIndex,
        lastMineEventId = lastMineEventId,
    )
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val emojiRecents = remember {
        val prefs = context.getSharedPreferences("emoji_recent", android.content.Context.MODE_PRIVATE)
        mutableStateListOf<String>().apply {
            addAll(prefs.getString("list", "")?.split("|||")?.filter { it.isNotBlank() }?.take(30).orEmpty())
        }
    }
    fun rememberEmoji(value: String) {
        emojiRecents.remove(value); emojiRecents.add(0, value)
        while (emojiRecents.size > 30) emojiRecents.removeAt(emojiRecents.lastIndex)
        context.getSharedPreferences("emoji_recent", android.content.Context.MODE_PRIVATE)
            .edit().putString("list", emojiRecents.joinToString("|||")).apply()
    }
    val bgStore = remember { ChatBackgroundStore(context) }
    val emojiStore = remember { com.lanileigh.astrbotchat.settings.EmojiStore(context) }
    var customEmojis by remember { mutableStateOf(emojiStore.list()) }
    val avatarStore = remember { AvatarStore(context) }
    var backgroundDescriptor by remember(roomId) { mutableStateOf(bgStore.resolve(roomId)) }
    var showBackgroundPicker by remember { mutableStateOf(false) }
    val room = remember(roomId) { session.getRoom(roomId) }
    val myDisplayName = selfDisplayName(session)
    // 关键：membership 必须进 key。刚 join 的房间在 sync 到达前是 INVITE，
    // 此时 createTimeline 拿不到任何事件；等 sync 把它变成 JOIN 后必须重建 timeline，
    // 否则页面会一直空着（之前就是这个原因导致"加入后进群没消息"）。
    // roomSummary() 是快照，Compose 不会因为它变化而重组；
    // 刚 join 的房间要等 sync 把它从 INVITE 改成 JOIN，这里轮询等待，
    // 状态一变就递增 tick 触发 timeline 重建。
    // 已经是 JOIN 的房间初始就置 1，避免进聊天页时先建一个 joinTick=0 的 timeline 又立刻
    // 被重建 dispose（每次进入聊天页多建一次 + dispose 竞态）。
    var joinTick by remember(roomId) {
        androidx.compose.runtime.mutableIntStateOf(
            if (runCatching { room?.roomSummary()?.membership }.getOrNull() ==
                org.matrix.android.sdk.api.session.room.model.Membership.INVITE
            ) 0 else 1
        )
    }
    LaunchedEffect(roomId) {
        if (joinTick == 1) return@LaunchedEffect
        repeat(20) {
            val m = runCatching { room?.roomSummary()?.membership }.getOrNull()
            if (m != null && m != org.matrix.android.sdk.api.session.room.model.Membership.INVITE) {
                joinTick = 1
                return@LaunchedEffect
            }
            kotlinx.coroutines.delay(1000)
        }
    }
    val timeline = remember(roomId, joinTick) {
        room?.timelineService()?.createTimeline(null, TimelineSettings(initialSize = 40))
    }

    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    var backdrop by remember { mutableStateOf<ChatBackdrop?>(null) }
    var backdropOrigin by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(backgroundDescriptor, configuration.screenWidthDp, configuration.screenHeightDp, roomId) {
        backdrop = withContext(Dispatchers.Default) {
            val w = with(density) { configuration.screenWidthDp.dp.toPx().toInt() }
            val h = with(density) { configuration.screenHeightDp.dp.toPx().toInt() }
            when (val desc = BackgroundDescriptor.parse(backgroundDescriptor)) {
                is BackgroundDescriptor.Preset -> createPresetChatBackdrop(desc.preset, w, h)
                is BackgroundDescriptor.Image -> createImageChatBackdrop(context, desc.uri, w, h)
                is BackgroundDescriptor.Persona -> {
                    // auto：按对方 userId 取人格 code；群聊 / 非人格私聊不显示立绘，
                    // 回退默认背景（不用全家福）
                    val code = desc.code ?: personaCodeOf(room?.roomSummary()?.directUserId)
                    val resId = portraitResOf(code)
                    if (resId != null) createPersonaBackdrop(context, resId, w, h)
                    else createDefaultChatBackdrop(w, h)
                }
            }
        }
    }

    DisposableEffect(timeline) {
        val listener = object : Timeline.Listener {
            override fun onNewTimelineEvents(eventIds: List<String>) = Unit
            override fun onTimelineFailure(throwable: Throwable) {
                error = throwable.message
            }
            override fun onTimelineUpdated(snapshot: List<TimelineEvent>) {
                events = snapshot
            }
        }
        timeline?.addListener(listener)
        timeline?.start()
        onDispose {
            timeline?.removeListener(listener)
            timeline?.dispose()
        }
    }
    // 新 join 的房间：本地 membership 更新前 timeline 拉不到内容，
    // 这里补一次成员加载，帮助 state 尽快就绪（实测 join 后约 10s 才变 JOIN）。
    //
    // 注意：不要额外调 timeline.paginate()。DefaultTimeline.start() 内部已
    // openAround → loadMore(initialSize=40) 自动加载初始事件；而 paginate 在 SDK 的
    // timelineScope 上自起协程，不受我们取消控制，timeline 被 dispose（重建）后
    // 它正好走到 loadMore 会抛 IllegalStateException("You should call start before
    // using timeline") 崩溃（2026-12-16 实测：进私聊闪退回桌面）。
    LaunchedEffect(timeline) {
        runCatching { room?.membershipService()?.loadRoomMembersIfNeeded() }
    }

    // 进入聊天页、以及每次收到新消息时都标记已读：
    // 这样会话列表的未读红点（room.notificationCount）会随已读回执自动归零。
    LaunchedEffect(events.size) {
        if (events.isEmpty()) return@LaunchedEffect
        runCatching { listState.scrollToItem(events.lastIndex) }
        // 1) 走 SDK：更新本地已读标记 + 未读红点归零（会话列表依赖它）
        val rr = runCatching { room?.readService()?.markAsRead() }
        // 2) 再直发一次 HTTP 回执：SDK 在「本地已认为读过」时会跳过网络请求，
        //    那样对端永远显示未读。直发保证服务端一定收到 m.read。
        // 必须用排序后的列表：events 原始顺序不保证是时间升序，
        // 直接用 lastOrNull 可能取到最旧的事件，导致回执位置错误。
        val latestRealEventId = sortedEvents.lastOrNull { !it.eventId.startsWith("~") }?.eventId
        var httpOk: Boolean? = null
        if (latestRealEventId != null) {
            // 本地记录「这个会话已读到哪」，列表页据此判断未读（服务端 unread_notifications 不可用）
            runCatching {
                context.getSharedPreferences("readpos", android.content.Context.MODE_PRIVATE)
                    .edit().putString(roomId, latestRealEventId).apply()
            }
            val creds = session.sessionParams.credentials
            httpOk = MatrixRoomApi.sendReadReceipt(
                homeserver = session.sessionParams.homeServerUrl.orEmpty(),
                token = creds.accessToken,
                roomId = roomId,
                eventId = latestRealEventId,
            )
        }
    }
    // 离开聊天页时再兜底标记一次，避免最后一条来不及标记
    DisposableEffect(roomId) {
        onDispose {
            val r = room
            if (r != null) scope.launch { runCatching { r.readService().markAsRead() } }
        }
    }

    // 自定义表情：选一张图存进表情库
    val customEmojiPicker = rememberLauncherForActivityResult(PickImagesContract()) { uris ->
        val uri = uris.firstOrNull() ?: return@rememberLauncherForActivityResult
        scope.launch {
            withContext(Dispatchers.IO) { emojiStore.add(context, uri) }
            customEmojis = emojiStore.list()
        }
    }
    // 先选后发：选图只加入待发列表，点发送时才真正上传，可继续加文字
    val picker = rememberLauncherForActivityResult(PickImagesContract()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        pendingImages = (pendingImages + uris).distinct().take(9)
        showPlusMenu = false
        error = null
    }

    BackHandler { onBack() }

    Scaffold(
        containerColor = CreamBg,
        topBar = {
            TopAppBar(
                title = { Text(title, color = InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center
                    ) {
                        BackChevron(tint = Caramel, size = 24.dp)
                    }
                },
                actions = {
                    TextButton(onClick = { showRoomInfo = true }) {
                        // 私聊不能叫"群信息"——这里按会话类型给不同文案
                        Text(if (isGroup) "群信息" else "聊天信息", color = Caramel)
                    }
                    TextButton(onClick = { showBackgroundPicker = true }) {
                        Text("背景", color = Caramel)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CreamBg)
            )
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            backdrop?.let { bg ->
                ChatBackdropImage(
                    bg,
                    Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords -> backdropOrigin = coords.positionInWindow() }
                )
            }
            Column(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    sortedEvents,
                    key = { _, e -> e.localId },
                    // 消息与系统事件的布局差异很大，声明 contentType 可避免
                    // 复用池里不同类型 item 互相顶掉、导致滚动时抖动。
                    contentType = { _, e -> if (e.root.getClearType() == EventType.MESSAGE) "msg" else "sys" }
                ) { index, event ->
                    val type = event.root.getClearType()
                    if (type == EventType.MESSAGE) {
                        // 关键：回调必须 remember 缓存。若内联写 lambda，每次重组都是新实例，
                        // MessageBubble 永远不会被跳过重组 —— 这是滚动卡顿的主因。
                        val onRecall = remember(event) { { pendingRecall = event } }
                        val onEdit = remember(event) {
                            {
                                pendingRecall = event
                                recallingText = (event.root.getClearContent()?.get("body") as? String).orEmpty()
                                showRecallEdit = true
                            }
                        }
                        MessageBubble(
                            session = session,
                            event = event,
                            myDisplayName = myDisplayName,
                            avatarStore = avatarStore,
                            readLabel = if (index == lastMineIndex) readLabel else null,
                            onRecall = onRecall,
                            onRecallAndEdit = onEdit
                        )
                    }
                }
            }

            error?.let {
                Text(
                    it,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    color = Danger,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (uploading) {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("正在上传图片…", color = InkSecondary, style = MaterialTheme.typography.labelSmall)
                }
            }

        // 待发图片缩略图：横向可滚动，每张可删除
        if (pendingImages.isNotEmpty()) {
            androidx.compose.foundation.lazy.LazyRow(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(pendingImages) { uri ->
                    Box(Modifier.size(88.dp)) {
                        // 待发缩略图 88dp，采样解码（IO 后台解码，不阻塞主线程）
                        val bmpState = androidx.compose.runtime.produceState<ImageBitmap?>(
                            initialValue = null, uri
                        ) {
                            value = withContext(Dispatchers.IO) { ImageDecode.fromUri(context, uri, 200) }
                        }
                        val bmp = bmpState.value
                        if (bmp != null) {
                            Image(bmp, contentDescription = null,
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop)
                        } else {
                            Box(Modifier.fillMaxWidth().background(MilkTea, RoundedCornerShape(10.dp)))
                        }
                        IconButton(
                            onClick = { pendingImages = pendingImages - uri },
                            modifier = Modifier.size(22.dp).align(Alignment.TopEnd)
                                .background(CreamCard.copy(alpha = 0.85f), CircleShape)
                        ) { Text("×", color = InkPrimary, style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        }

        if (showPlusMenu) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(CreamCard)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Column(
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                        showPlusMenu = false
                        picker.launch(true)
                    },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(52.dp).background(MilkTea, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) { PictureIcon(tint = InkPrimary) }
                    Spacer(Modifier.height(4.dp))
                    Text("图片", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                }
            }
        }
        if (showEmoji) {
            EmojiPanel(
                recent = emojiRecents,
                custom = customEmojis,
                onPick = { emoji ->
                    input += emoji
                    rememberEmoji(emoji)
                },
                onAddCustom = {
                    customEmojiPicker.launch(false)
                },
                onSendCustom = { file ->
                    showEmoji = false
                    uploading = true
                    scope.launch {
                        try {
                            val uri = android.net.Uri.fromFile(file)
                            val attachment = withContext(Dispatchers.IO) { buildAttachment(context, uri) }
                            room?.sendService()?.sendMedia(
                                attachment = attachment,
                                compressBeforeSending = true,
                                roomIds = setOf(roomId)
                            )
                        } catch (t: Throwable) {
                            error = "表情发送失败：${t.message}"
                        } finally {
                            uploading = false
                        }
                    }
                },
                onDeleteCustom = { file ->
                    scope.launch {
                        withContext(Dispatchers.IO) { emojiStore.delete(file) }
                        customEmojis = emojiStore.list()
                    }
                }
            )
        }

            Row(
                Modifier
                    .fillMaxWidth()
                    .background(CreamCard, RoundedCornerShape(22.dp))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                IconButton(
                    onClick = {
                        showPlusMenu = !showPlusMenu
                        showEmoji = false
                    },
                    modifier = Modifier.size(42.dp)
                ) {
                    PlusIcon(tint = Caramel)
                }
                IconButton(
                    onClick = {
                        showEmoji = !showEmoji
                        showPlusMenu = false
                    },
                    modifier = Modifier.size(42.dp)
                ) {
                    SmileIcon(tint = Caramel)
                }
                TextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f).padding(horizontal = 2.dp),
                    placeholder = { Text("说点什么…", color = InkSecondary) },
                    maxLines = 4,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = InkPrimary,
                        fontSize = MaterialTheme.typography.bodyLarge.fontSize * FontState.scale
                    ),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        cursorColor = Caramel,
                        focusedPlaceholderColor = InkSecondary,
                        unfocusedPlaceholderColor = InkSecondary
                    )
                )
                Button(
                    onClick = {
                        val text = input.trim()
                        val images = pendingImages
                        if (text.isEmpty() && images.isEmpty()) return@Button
                        if (uploading) return@Button
                        input = ""
                        pendingImages = emptyList()
                        error = null
                        uploading = true
                        scope.launch {
                            try {
                                if (images.isNotEmpty()) {
                                    val attachments = withContext(Dispatchers.IO) {
                                        images.map { buildAttachment(context, it) }
                                    }
                                    room?.sendService()?.sendMedias(
                                        attachments = attachments,
                                        compressBeforeSending = true,
                                        roomIds = setOf(roomId)
                                    )
                                }
                                if (text.isNotEmpty()) room?.sendService()?.sendTextMessage(text)
                            } catch (t: Throwable) {
                                error = "发送失败：${t.message}"
                            } finally {
                                uploading = false
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    // 显式用应用焦糖色，避免跟随系统 Material 主色（VIVO 上变成突兀的紫色）
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = Caramel,
                        contentColor = if (ThemeState.isDark) Color(0xFF1C1A18) else Color.White
                    ),
                    modifier = Modifier.padding(start = 4.dp)
                ) { Text("发送") }
            }
        }

        }
    }

    // 撤回确认
    pendingRecall?.let { target ->
        Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CreamCard),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.padding(28.dp)
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("撤回这条消息？", color = InkPrimary, fontWeight = FontWeight.Medium)
                    Text("撤回后对方会看到「消息已撤回」，这条内容也不再进入记忆。", color = InkSecondary, style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { pendingRecall = null }, modifier = Modifier.weight(1f)) {
                            Text("取消", color = InkSecondary)
                        }
                        TextButton(
                            onClick = {
                                scope.launch {
                                    runCatching { room?.sendService()?.redactEvent(target.root, null) }
                                        .onFailure { error = "撤回失败：${it.message}" }
                                }
                                pendingRecall = null
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("仅撤回", color = Danger) }
                        TextButton(
                            onClick = {
                                scope.launch {
                                    runCatching { room?.sendService()?.redactEvent(target.root, null) }
                                        .onFailure { error = "撤回失败：${it.message}" }
                                }
                                recallingText = (target.root.getClearContent()?.get("body") as? String).orEmpty()
                                pendingRecall = null
                                showRecallEdit = true
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("撤回并重写", color = Caramel) }
                    }
                }
            }
        }
    }

    if (showRecallEdit) {
        Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.BottomCenter) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CreamCard),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("改完再发一次", color = InkPrimary, fontWeight = FontWeight.Medium)
                    OutlinedTextField(
                        recallingText, { recallingText = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 6
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { showRecallEdit = false }, modifier = Modifier.weight(1f)) {
                            Text("取消", color = InkSecondary)
                        }
                        Button(
                            onClick = {
                                val text = recallingText.trim()
                                showRecallEdit = false
                                if (text.isNotEmpty()) {
                                    room?.sendService()?.sendTextMessage(text)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("重发") }
                    }
                }
            }
        }

    }

    if (showRoomInfo) {
        RoomInfoSheet(
            session = session,
            roomId = roomId,
            isGroup = isGroup,
            onDismiss = { showRoomInfo = false },
            onLeft = { showRoomInfo = false; onBack() }
        )
    }

    if (showBackgroundPicker) {
        ChatBackgroundPickerSheet(
            roomId = roomId,
            current = backgroundDescriptor,
            onDismiss = { showBackgroundPicker = false },
            onApplied = { backgroundDescriptor = it }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    session: Session,
    event: TimelineEvent,
    myDisplayName: String,
    avatarStore: AvatarStore,
    readLabel: String?,
    onRecall: () -> Unit,
    onRecallAndEdit: () -> Unit,
) {
    val content = event.root.getClearContent()
    val body = content?.get("body") as? String ?: ""
    val msgType = content?.get("msgtype") as? String
    val mine = event.senderInfo.userId == session.myUserId
    val senderName = event.senderInfo.displayName
        ?: event.senderInfo.userId.substringBefore(':').removePrefix("@")
    var menu by remember { mutableStateOf(false) }
    var bubbleOrigin by remember { mutableStateOf(Offset.Zero) }
    val sentAt = event.root.originServerTs ?: 0L
    val time = remember(sentAt) { if (sentAt > 0) formatClock(sentAt) else "" }

    val screenWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val sidePadding = if (screenWidth >= 600) 12.dp else 2.dp
    Row(
        Modifier.fillMaxWidth().padding(horizontal = sidePadding, vertical = 3.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (mine) {
            Spacer(Modifier.weight(1f))
        } else {
            MatrixAvatar(
                session = session,
                userId = event.senderInfo.userId,
                name = senderName,
                size = 38.dp
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!mine) {
                    Text(
                        senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = avatarColor(event.senderInfo.userId).copy(alpha = 0.95f),
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    time,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary.copy(alpha = 0.7f)
                )
                // 已读状态只标在自己最后一条消息上
                if (readLabel != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        readLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (readLabel == "未读") InkSecondary.copy(alpha = 0.55f) else Caramel.copy(alpha = 0.75f)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            // 涟漪/按压阴影画在这个父 Box 上，必须和气泡同款圆角裁剪，
            // 否则长按时长按高亮会露出方角（用户反馈"选择时阴影是直角的"）。
            val pressShape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (mine) 20.dp else 6.dp,
                bottomEnd = if (mine) 6.dp else 20.dp,
            )
            Box(
                Modifier
                    .clip(pressShape)
                    .onGloballyPositioned { coords ->
                        val p = coords.positionInWindow()
                        val q = Offset((p.x / 4).toInt() * 4f, (p.y / 4).toInt() * 4f)
                        if (q != bubbleOrigin) bubbleOrigin = q
                    }
                    // 长按气泡弹出操作菜单（撤回 / 撤回并重写）。
                    // 只对自己的消息生效；子元素（如图片）的点击仍优先响应。
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { if (mine) menu = true }
                    )
            ) {
                BubbleSurface(mine = mine) {
                    when {
                        msgType == MessageType.MSGTYPE_IMAGE -> ImageBubble(session, content)
                        body.isBlank() -> Text(
                            "消息已撤回",
                            color = InkSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        else -> Text(
                            body, color = InkPrimary,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = MaterialTheme.typography.bodyLarge.fontSize * FontState.scale
                            )
                        )
                    }
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("撤回") }, onClick = {
                        menu = false
                        onRecall()
                    })
                    DropdownMenuItem(text = { Text("撤回并重写") }, onClick = {
                        menu = false
                        onRecallAndEdit()
                    })
                }
            }
        }

        if (mine) {
            Spacer(Modifier.width(8.dp))
            MatrixAvatar(
                session = session,
                userId = session.myUserId,
                name = myDisplayName,
                size = 38.dp
            )
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

/** 气泡外观：浅色渐变 + 外投影 + 顶部高光边，做出一点厚度。 */
@Composable
private fun BubbleSurface(
    mine: Boolean,
    content: @Composable () -> Unit,
) {
    // 纯色渐变气泡：不采样背景，用主题色系保证浅/深色主题下都协调。
    // 立体感来自三层：外阴影 + 顶部高光描边 + 内侧微光渐变。
    val shape = remember(mine) {
        RoundedCornerShape(
            topStart = 20.dp,
            topEnd = 20.dp,
            bottomStart = if (mine) 20.dp else 6.dp,
            bottomEnd = if (mine) 6.dp else 20.dp,
        )
    }

    // 己方 = 焦糖奶茶渐变；对方 = 奶油白渐变（深色主题下由 ThemeState 提供暗色值）
    val baseColors = remember(mine, ThemeState.isDark) {
        if (mine) {
            if (ThemeState.isDark) listOf(Color(0xFF6E5334), Color(0xFF4E3B26))
            else listOf(Color(0xFFF1DFC2), Color(0xFFE2C79E))
        } else {
            if (ThemeState.isDark) listOf(Color(0xFF37332D), Color(0xFF2C2924))
            else listOf(Color(0xFFFFFDF8), Color(0xFFF3EDE1))
        }
    }
    val contentColor = if (mine) {
        if (ThemeState.isDark) Color(0xFFF5EADA) else InkPrimary
    } else InkPrimary

    // 顶部亮、底部暗的渐变 + 描边高光 = 立体感
    val fillBrush = remember(baseColors) { Brush.verticalGradient(baseColors) }
    val borderBrush = remember(mine, ThemeState.isDark) {
        if (mine) {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (ThemeState.isDark) 0.22f else 0.75f),
                    Color.White.copy(alpha = 0.05f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = if (ThemeState.isDark) 0.16f else 0.95f),
                    Color.White.copy(alpha = 0.25f)
                )
            )
        }
    }

    Box(
        Modifier
            .shadow(
                elevation = if (ThemeState.isDark) 4.dp else 6.dp,
                shape = shape,
                ambientColor = Color(0x20000000),
                spotColor = if (ThemeState.isDark) Color(0x33000000) else Color(0x2B3A3024)
            )
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .widthIn(max = 268.dp)
    ) {
        // 顶部内侧微光，增强玻璃/立体质感
        Box(
            Modifier
                .fillMaxWidth()
                .height(18.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (ThemeState.isDark) 0.10f else 0.32f),
                            Color.White.copy(alpha = 0f)
                        )
                    )
                )
        )
        Box(Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                content()
            }
        }
    }
}

@Composable
private fun ImageBubble(session: Session, content: Map<String, Any?>?) {
    val url = content?.get("url") as? String
    val name = (content?.get("body") as? String) ?: "image"
    val mime = (content?.get("info") as? Map<*, *>)?.get("mimetype") as? String
    // 缓存必须是进程级的：之前用 remember { mutableStateMapOf() } 挂在 item 内，
    // LazyColumn 回收后缓存就没了，滚回来看图会重新下载 + 解码（滑动明显卡顿）。
    var bitmap by remember(url) { mutableStateOf(url?.let { ChatImageCache.get(it) }) }
    var loading by remember(url) { mutableStateOf(false) }
    var failed by remember(url) { mutableStateOf(false) }
    // 点击图片全屏放大；点任意处/返回键关闭。
    var zoomed by remember(url) { mutableStateOf(false) }

    LaunchedEffect(url) {
        val existing = bitmap
        if (url == null || existing != null) return@LaunchedEffect
        loading = true
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                val file = session.fileService().downloadFile(name, mime, url, null)
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                var sample = 1
                while (opts.outWidth / sample > 900 || opts.outHeight / sample > 900) sample *= 2
                BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?.asImageBitmap()
            }.getOrNull()
        }
        if (bmp != null) {
            ChatImageCache.put(url, bmp)
            bitmap = bmp
        } else {
            failed = true
        }
        loading = false
    }

    val shown = bitmap
    when {
        shown != null -> {
            // 图片跟气泡一样裁圆角，阴影/按压涟漪贴着圆角走，不再露出方角。
            Image(
                shown,
                contentDescription = name,
                modifier = Modifier
                    .widthIn(max = 240.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { zoomed = true },
                contentScale = ContentScale.Fit
            )
            if (zoomed) {
                Dialog(
                    onDismissRequest = { zoomed = false },
                    properties = DialogProperties(
                        dismissOnBackPress = true,
                        dismissOnClickOutside = true,
                        usePlatformDefaultWidth = false,
                    )
                ) {
                    // 双指缩放 + 拖动平移（放大后可移动看图）；单击关闭由 detectTapGestures
                    // 承担，且只在未缩放时关闭，避免捏合结束时误触关闭。
                    ZoomableImage(
                        bitmap = shown,
                        contentDescription = name,
                        onDismiss = { zoomed = false },
                    )
                }
            }
        }
        loading -> Box(Modifier.size(120.dp).background(CreamSoft), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
        else -> Text(if (failed) "[图片]" else "[图片] $name", color = InkSecondary)
    }
}

/**
 * 全屏看图层：支持双指捏合缩放、单指拖动、双击放大/复位。
 * 遮罩点击关闭；已缩放时优先让手势处理，避免捏合松手误关。
 */
@Composable
private fun ZoomableImage(
    bitmap: ImageBitmap,
    contentDescription: String,
    onDismiss: () -> Unit,
) {
    var scale by remember { mutableStateOf(1f) }
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }
    val minScale = 1f
    val maxScale = 5f

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xCC000000))
            // 遮罩点击关闭：只有一种情况——图片没被放大时点空白区域
            .pointerInput(Unit) {
                detectTapGestures { if (scale <= minScale + 0.01f) onDismiss() }
            },
        contentAlignment = Alignment.Center
    ) {
        Image(
            bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                    translationY = offsetY
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val next = (scale * zoom).coerceIn(minScale, maxScale)
                        scale = next
                        if (next <= minScale + 0.01f) {
                            // 缩回原尺寸时归位，避免图片停在偏移处
                            offsetX = 0f
                            offsetY = 0f
                        } else {
                            offsetX += pan.x
                            offsetY += pan.y
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            // 双击在放大/复位之间切换
                            if (scale > minScale + 0.01f) {
                                scale = minScale
                                offsetX = 0f
                                offsetY = 0f
                            } else {
                                scale = 2.5f
                            }
                        },
                        onTap = { if (scale <= minScale + 0.01f) onDismiss() }
                    )
                }
        )
    }
}

private fun buildAttachment(context: android.content.Context, uri: Uri): ContentAttachmentData {
    val resolver = context.contentResolver
    val mime = resolver.getType(uri) ?: "image/*"
    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "image.jpg"
    val size = runCatching {
        resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
    }.getOrDefault(0L)
    return ContentAttachmentData(
        size = size,
        date = System.currentTimeMillis(),
        name = name,
        queryUri = uri,
        mimeType = mime,
        type = ContentAttachmentData.Type.IMAGE,
    )
}

/**
 * 聊天相关偏好（全局 Compose 状态，设置页改动后聊天页立即生效）。
 */
object ChatPrefs {
    var showReadStatus by mutableStateOf(true)

    fun loadFrom(prefs: android.content.SharedPreferences) {
        showReadStatus = prefs.getBoolean("show_read_status", true)
    }
}

/**
 * 聊天图片的进程级缓存。
 * 用 url 作 key，最多保留 24 张（按屏幕内可见数量估），超出按 LRU 淘汰。
 */
private object ChatImageCache {
    private val lru = android.util.LruCache<String, ImageBitmap>(24)

    fun get(url: String): ImageBitmap? = lru.get(url)

    fun put(url: String, bitmap: ImageBitmap) {
        lru.put(url, bitmap)
    }
}
