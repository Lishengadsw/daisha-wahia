package com.lanileigh.astrbotchat.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(session: Session, roomId: String, title: String, onBack: () -> Unit) {
    var events by remember { mutableStateOf<List<TimelineEvent>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingRecall by remember { mutableStateOf<TimelineEvent?>(null) }
    var showRecallEdit by remember { mutableStateOf(false) }
    var recallingText by remember { mutableStateOf("") }
    var uploading by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val room = remember(roomId) { session.getRoom(roomId) }
    val timeline = remember(roomId) {
        room?.timelineService()?.createTimeline(null, TimelineSettings(initialSize = 40))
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
        timeline?.paginate(Timeline.Direction.BACKWARDS, 40)
        onDispose {
            timeline?.removeListener(listener)
            timeline?.dispose()
        }
    }

    LaunchedEffect(events.size) {
        if (events.isNotEmpty()) runCatching { listState.scrollToItem(events.lastIndex) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploading = true
        error = null
        scope.launch {
            try {
                val attachment = withContext(Dispatchers.IO) { buildAttachment(context, uri) }
                room?.sendService()?.sendMedia(
                    attachment = attachment,
                    compressBeforeSending = true,
                    roomIds = setOf(roomId)
                )
            } catch (t: Throwable) {
                error = "图片发送失败：${t.message}"
            } finally {
                uploading = false
            }
        }
    }

    Scaffold(
        containerColor = CreamBg,
        topBar = {
            TopAppBar(
                title = { Text(title, color = InkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { TextButton(onClick = onBack) { Text("返回", color = Caramel) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CreamBg)
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(events, key = { it.localId }) { event ->
                    val type = event.root.getClearType()
                    if (type == EventType.MESSAGE) {
                        MessageBubble(
                            session = session,
                            event = event,
                            onRecall = { pendingRecall = event },
                            onRecallAndEdit = {
                                pendingRecall = event
                                recallingText = (event.root.getClearContent()?.get("body") as? String).orEmpty()
                                showRecallEdit = true
                            }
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

            Row(
                Modifier.fillMaxWidth().background(CreamSoft).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                ) { Text("图片", color = Caramel) }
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
                        error = null
                        room?.sendService()?.sendTextMessage(text)
                    },
                    shape = RoundedCornerShape(18.dp)
                ) { Text("发送") }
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
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    session: Session,
    event: TimelineEvent,
    onRecall: () -> Unit,
    onRecallAndEdit: () -> Unit,
) {
    val content = event.root.getClearContent()
    val body = content?.get("body") as? String ?: ""
    val msgType = content?.get("msgtype") as? String
    val mine = event.senderInfo.userId == session.myUserId
    var menu by remember { mutableStateOf(false) }

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
    ) {
        Box {
            Card(
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { if (mine) menu = true }
                    ),
                colors = CardDefaults.cardColors(containerColor = if (mine) MilkTea else CreamCard),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (!mine) {
                        Text(
                            event.senderInfo.displayName ?: event.senderInfo.userId,
                            style = MaterialTheme.typography.labelSmall,
                            color = Caramel
                        )
                    }
                    when {
                        msgType == MessageType.MSGTYPE_IMAGE -> ImageBubble(session, content)
                        body.isBlank() -> Text("消息已撤回", color = InkSecondary, style = MaterialTheme.typography.bodySmall)
                        else -> Text(body, color = InkPrimary)
                    }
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
}

@Composable
private fun ImageBubble(session: Session, content: Map<String, Any?>?) {
    val url = content?.get("url") as? String
    val name = (content?.get("body") as? String) ?: "image"
    val mime = (content?.get("info") as? Map<*, *>)?.get("mimetype") as? String
    val cache = remember { mutableStateMapOf<String, ImageBitmap>() }
    var loading by remember(url) { mutableStateOf(url != null) }
    var failed by remember(url) { mutableStateOf(false) }
    val bitmap = url?.let { cache[it] }

    LaunchedEffect(url) {
        if (url == null || cache[url] != null) return@LaunchedEffect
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
        if (bmp != null) cache[url] = bmp else failed = true
        loading = false
    }

    when {
        bitmap != null -> Image(bitmap, contentDescription = name, modifier = Modifier.widthIn(max = 240.dp), contentScale = ContentScale.Fit)
        loading -> Box(Modifier.size(120.dp).background(CreamSoft), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
        else -> Text(if (failed) "[图片]" else "[图片] $name", color = InkSecondary)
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
