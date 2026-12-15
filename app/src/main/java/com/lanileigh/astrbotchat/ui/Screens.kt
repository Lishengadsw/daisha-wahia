@file:OptIn(ExperimentalMaterial3Api::class)

package com.lanileigh.astrbotchat.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lanileigh.astrbotchat.api.ChatEvent
import com.lanileigh.astrbotchat.data.GroupEntity
import com.lanileigh.astrbotchat.data.MessageEntity
import com.lanileigh.astrbotchat.data.PersonaEntity
import com.lanileigh.astrbotchat.data.PersonaRegistryEntity
import com.lanileigh.astrbotchat.data.ProfileEntity
import com.lanileigh.astrbotchat.data.SessionEntity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lanileigh.astrbotchat.repository.ChatRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call

// ============================ 身份 ============================

@Composable
fun ProfileRoute(
    repo: ChatRepository,
    onOpenHome: (String) -> Unit,
    onSettings: () -> Unit
) {
    val profiles by repo.observeProfiles().collectAsState(initial = emptyList())
    var showAdd by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("选择身份") },
                actions = { TextButton(onClick = onSettings) { Text("设置") } }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                text = { Text("新增身份") },
                icon = {}
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        "一个身份 = 一个 AstrBot WebChat 用户名。人格、记忆、会话都挂在这个身份上，" +
                            "不同身份之间互不相通。多台设备可以用不同身份登录。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            if (profiles.isEmpty()) {
                item {
                    Text(
                        "还没有身份，点右下角新增一个。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
            items(profiles, key = { it.id }) { profile ->
                Card(
                    onClick = {
                        repo.setActiveProfile(profile.id)
                        onOpenHome(profile.id)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MascotAvatar(46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    profile.displayName,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (profile.isAdmin) {
                                    Spacer(Modifier.width(6.dp))
                                    MiniTag("管理员", Color(0xFF854F0B))
                                }
                            }
                            Text(
                                "username: ${profile.username}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("进入", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddProfileDialog(
            onDismiss = { showAdd = false },
            onConfirm = { username, displayName, isAdmin, error ->
                if (username.isBlank()) {
                    error("username 不能为空")
                } else if (username.contains(':') || username.contains('!')) {
                    error("username 不能包含 : 或 !（会破坏 AstrBot 的 UMO 结构）")
                } else {
                    scope.launch { repo.addProfile(username, displayName, isAdmin) }
                    showAdd = false
                }
            }
        )
    }
}

@Composable
private fun AddProfileDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Boolean, (String) -> Unit) -> Unit
) {
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var isAdmin by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增身份") },
        text = {
            Column {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("username（AstrBot 侧的用户标识）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("显示名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = isAdmin, onCheckedChange = { isAdmin = it })
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("这是 AstrBot 管理员 ID", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "需要 API Key 带 chat:admin 子权限，否则会被 403 拒绝",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(username.trim(), displayName.trim(), isAdmin) { error = it } }) {
                Text("添加")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

// ============================ 主界面 ============================

@Composable
fun HomeRoute(
    repo: ChatRepository,
    profileId: String,
    onOpenChat: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onCreateGroup: (String) -> Unit
) {
    var tab by remember { mutableStateOf(0) }
    var profile by remember { mutableStateOf<ProfileEntity?>(null) }
    var showNewChat by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val sessions by repo.observePrivateSessions(profileId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val groups by repo.observeGroups(profileId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val personas by repo.observePersonas()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val registry by repo.observeRegistry()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    LaunchedEffect(profileId) {
        profile = repo.profile(profileId)
        repo.refreshPersonas { }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(profile?.displayName ?: "对话", style = MaterialTheme.typography.titleMedium)
                        Text(
                            when (tab) {
                                0 -> "${sessions.size} 个会话"
                                1 -> "${groups.size} 个群聊"
                                else -> profile?.username.orEmpty()
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = { TextButton(onClick = onBack) { Text("身份") } },
                actions = { TextButton(onClick = onSettings) { Text("设置") } }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Text("聊", fontWeight = FontWeight.Medium) },
                    label = { Text("聊天") }
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Text("群", fontWeight = FontWeight.Medium) },
                    label = { Text("群聊") }
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Text("我", fontWeight = FontWeight.Medium) },
                    label = { Text("我") }
                )
            }
        },
        floatingActionButton = {
            when (tab) {
                0 -> ExtendedFloatingActionButton(
                    onClick = { showNewChat = true },
                    text = { Text("新会话") },
                    icon = {}
                )
                1 -> ExtendedFloatingActionButton(
                    onClick = {
                        onCreateGroup(profileId)
                    },
                    text = { Text("新建群聊") },
                    icon = {}
                )
                else -> Unit
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                0 -> ChatListPane(
                    repo = repo,
                    sessions = sessions,
                    onOpen = onOpenChat
                )
                1 -> GroupListPane(
                    repo = repo,
                    groups = groups,
                    onOpen = onOpenGroup
                )
                else -> MePane(
                    repo = repo,
                    profile = profile,
                    personas = personas,
                    onRefreshPersonas = { repo.refreshPersonas { } },
                    onSettings = onSettings
                )
            }
        }
    }

    if (showNewChat) {
        PersonaPickerDialog(
            title = "选择人格开始会话",
            personas = personas,
            registry = registry,
            multi = false,
            onDismiss = { showNewChat = false },
            onRefresh = { repo.refreshPersonas { } },
            onConfirm = { picked, code ->
                showNewChat = false
                scope.launch {
                    val session = if (code != null) {
                        repo.newSessionFromRegistry(profileId, code)
                    } else {
                        picked.firstOrNull()?.let { repo.newSession(profileId, it) }
                    }
                    session?.let { onOpenChat(it.id) }
                }
            }
        )
    }
}

@Composable
private fun ChatListPane(
    repo: ChatRepository,
    sessions: List<SessionEntity>,
    onOpen: (String) -> Unit
) {
    if (sessions.isEmpty()) {
        EmptyHint(
            "还没有会话",
            "点右下角「新会话」，选一个人格就能开始。每个人格都是独立的人，上下文互不相通。"
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(vertical = 6.dp)
    ) {
        items(sessions, key = { it.id }) { session ->
            SessionRow(repo = repo, session = session, onClick = { onOpen(session.id) })
        }
    }
}

@Composable
private fun SessionRow(repo: ChatRepository, session: SessionEntity, onClick: () -> Unit) {
    val last by repo.observeLastMessage(session.id).collectAsState(initial = null)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PersonaAvatar(session.personaName, 48.dp, rounded = true)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    session.personaName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(6.dp))
                if (!session.personaBound) {
                    MiniTag("未绑定", bindColor(session))
                }
            }
            Text(
                last?.content?.replace("\n", " ")?.ifBlank { "还没有消息" } ?: "还没有消息",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                formatTime(session.updatedAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (session.title != "新会话") {
                Text(
                    session.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1
                )
            }
        }
    }
    HorizontalDivider(
        Modifier.padding(start = 74.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    )
}

@Composable
private fun GroupListPane(
    repo: ChatRepository,
    groups: List<GroupEntity>,
    onOpen: (String) -> Unit
) {
    if (groups.isEmpty()) {
        EmptyHint(
            "还没有群聊",
            "点右下角「新建群聊」，把几个人格拉进同一个群。" +
                "每个群友是一个独立身份 + 一个人格，彼此不知道对方的存在。"
        )
        return
    }
    LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
        items(groups, key = { it.id }) { group ->
            GroupRow(repo = repo, group = group, onClick = { onOpen(group.id) })
        }
    }
}

@Composable
private fun GroupRow(repo: ChatRepository, group: GroupEntity, onClick: () -> Unit) {
    val members by repo.observeMembers(group.id).collectAsState(initial = emptyList())
    val last by repo.observeLastGroupMessage(group.id).collectAsState(initial = null)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(48.dp)) {
            val first = members.getOrNull(0)?.personaName ?: group.title
            val second = members.getOrNull(1)?.personaName
            PersonaAvatar(first, 48.dp, rounded = true)
            if (second != null) {
                Box(Modifier.align(Alignment.BottomEnd)) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(2.dp)
                    ) {
                        PersonaAvatar(second, 22.dp, rounded = true)
                    }
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(group.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
                last?.let {
                    val who = it.personaName ?: "我"
                    "$who：${it.content.replace("\n", " ")}"
                } ?: "${members.size} 位群友",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            formatTime(group.updatedAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    HorizontalDivider(
        Modifier.padding(start = 74.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    )
}

@Composable
private fun MePane(
    repo: ChatRepository,
    profile: ProfileEntity?,
    personas: List<PersonaEntity>,
    onRefreshPersonas: () -> Unit,
    onSettings: () -> Unit
) {
    var refreshing by remember { mutableStateOf(false) }
    var showRegistryDialog by remember { mutableStateOf(false) }
    var editingRegistry by remember { mutableStateOf<PersonaRegistryEntity?>(null) }
    val registry by repo.observeRegistry().collectAsState(initial = emptyList())
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    MascotAvatar(56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            profile?.displayName ?: "未选择身份",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            "username: ${profile?.username.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (profile?.isAdmin == true) {
                            Spacer(Modifier.height(4.dp))
                            MiniTag("AstrBot 管理员", Color(0xFF854F0B))
                        }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    MascotAvatar(64.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("黛莎·瓦希娅", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "v0.8.0 · 服务端适配版",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "多个独立的她，住在同一台设备里。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("人格注册表", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "编号与类型固定，显示名和人设可随时改",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = {
                            editingRegistry = null
                            showRegistryDialog = true
                        }) { Text("新增") }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (registry.isEmpty()) {
                        Text(
                            "还没有注册项。刷新人格后会自动登记 P00，或手动新增。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        registry.forEach { entry ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        editingRegistry = entry
                                        showRegistryDialog = true
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PersonaAvatar(entry.displayName, 32.dp, rounded = true)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("${entry.code} · ${entry.displayName}")
                                    Text(
                                        typeLabel(entry.personaType) + " · " + entry.astrbotPersonaId,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { deleteRegistryEntry(repo, entry) }) { Text("删") }
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("人格库", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "服务端共 ${personas.size} 个人格",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                refreshing = true
                                repo.refreshPersonas { refreshing = false }
                            },
                            enabled = !refreshing
                        ) { Text(if (refreshing) "刷新中" else "刷新") }
                    }
                    if (personas.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowChips(personas.map { it.name })
                    }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("人格机制说明", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    NoteLine("一个角色 = 一个会话 = 一个固定 session，人格在建会话时就钉死在上面。")
                    NoteLine("绑定走 AstrBot 的会话配置覆盖（persona_id），不需要插件、不发命令。")
                    NoteLine("角色之间互不知情：服务端把它们当成不同 username、不同会话，记忆天然隔离。")
                    NoteLine("想换一个人说话，就新开一个角色会话；不存在“切换”。")
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("连接", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        repo.settings.baseUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "API Key: " + if (repo.settings.apiKey.isBlank()) "未设置" else "已保存（加密）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onSettings) { Text("打开连接设置") }
                }
            }
        }
        }
        if (showRegistryDialog) {
            RegistryDialog(
                repo = repo,
                personas = personas,
                initial = editingRegistry,
                onDismiss = { showRegistryDialog = false }
            )
        }
    }
}

// ============================ 私聊 ============================

@Composable
fun ChatRoute(
    repo: ChatRepository,
    sessionId: String,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val ui = remember { Handler(Looper.getMainLooper()) }

    var session by remember { mutableStateOf<SessionEntity?>(null) }
    var username by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    var streaming by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var currentCall by remember { mutableStateOf<Call?>(null) }
    var showPersonaSheet by remember { mutableStateOf(false) }

    val messages by repo.observeMessages(sessionId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val personas by repo.observePersonas()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val listState = rememberLazyListState()

    LaunchedEffect(sessionId) {
        val current = repo.session(sessionId)
        session = current
        username = current?.let { repo.usernameOf(it) }.orEmpty()
        nickname = current?.let { repo.profile(it.profileId)?.displayName }.orEmpty()
    }

    LaunchedEffect(messages.size, streaming.isNotBlank()) {
        val count = messages.size + if (streaming.isNotBlank()) 1 else 0
        if (count > 0) runCatching { listState.scrollToItem(count - 1) }
    }

    fun send() {
        val text = input.trim()
        val current = session ?: return
        if (text.isBlank() || sending) return
        input = ""
        streaming = ""
        error = null
        sending = true

        scope.launch {
            // 人格已在建会话时钉死，这里不做任何“切换”动作。
            if (!current.personaBound) {
                val bindError = repo.bindPersona(current)
                session = repo.session(sessionId)
                if (bindError != null) {
                    error = "角色绑定失败：$bindError"
                    input = text
                    sending = false
                    return@launch
                }
            }

            repo.insertLocalMessage(current.id, "user", text)
            val acc = StringBuilder()
            currentCall = repo.send(current, username, nickname, text) { event ->
                when (event) {
                    is ChatEvent.TextDelta -> {
                        acc.append(event.text)
                        ui.post { streaming = acc.toString() }
                    }
                    is ChatEvent.FinalText -> {
                        if (event.text.length >= acc.length) {
                            acc.clear()
                            acc.append(event.text)
                        }
                        ui.post { streaming = acc.toString() }
                    }
                    is ChatEvent.Error -> ui.post { error = event.message }
                    is ChatEvent.End -> {
                        val finalText = acc.toString().trim()
                        scope.launch(Dispatchers.IO) {
                            if (finalText.isNotBlank()) {
                                repo.insertLocalMessage(current.id, "assistant", finalText)
                            }
                            session = repo.session(sessionId)
                        }
                        ui.post {
                            streaming = ""
                            sending = false
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PersonaAvatar(session?.personaName ?: "A", 32.dp, rounded = true)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                session?.personaName ?: "会话",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(bindColor(session))
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    bindLabel(session),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = bindColor(session)
                                )
                            }
                        }
                    }
                },
                navigationIcon = { TextButton(onClick = onBack) { Text("返回") } },
                actions = {
                    TextButton(onClick = { showPersonaSheet = true }) { Text("人格") }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            session?.bindError?.let { issue ->
                Surface(
                    color = Color(0xFFB3261E).copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "角色未绑定：$issue（API Key 需要 data 权限）",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFB3261E),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    ChatBubble(
                        personaName = session?.personaName ?: "AI",
                        isUser = message.role == "user",
                        text = message.content,
                        time = message.createdAt
                    )
                }
                if (streaming.isNotBlank()) {
                    item {
                        ChatBubble(
                            personaName = session?.personaName ?: "AI",
                            isUser = false,
                            text = streaming,
                            time = System.currentTimeMillis()
                        )
                    }
                }
                error?.let { message ->
                    item {
                        Text(
                            message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp)
                        )
                    }
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("说点什么") },
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4
                )
                Spacer(Modifier.width(8.dp))
                if (sending) {
                    OutlinedButton(onClick = {
                        currentCall?.cancel()
                        sending = false
                        streaming = ""
                    }) { Text("停止") }
                } else {
                    Button(onClick = { send() }, enabled = input.isNotBlank()) { Text("发送") }
                }
            }
        }
    }

    if (showPersonaSheet) {
        RoleSheet(
            session = session,
            onDismiss = { showPersonaSheet = false },
            onRebind = {
                scope.launch {
                    val current = session ?: return@launch
                    val bindError = repo.bindPersona(current)
                    session = repo.session(sessionId)
                    if (bindError != null) error = "角色绑定失败：$bindError"
                }
            },
            onClear = {
                scope.launch {
                    repo.clearHistory(sessionId)
                    session = repo.session(sessionId)
                }
            }
        )
    }
}

@Composable
private fun RoleSheet(
    session: SessionEntity?,
    onDismiss: () -> Unit,
    onRebind: () -> Unit,
    onClear: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("这个角色", style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonaAvatar(session?.personaName ?: "?", 48.dp, rounded = true)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        session?.personaName ?: "未命名",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        bindLabel(session),
                        style = MaterialTheme.typography.labelSmall,
                        color = bindColor(session)
                    )
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InfoRow("服务端人格", session?.personaName ?: "-")
                    InfoRow("会话 ID", session?.astrbotSessionId?.take(18) ?: "-")
                    InfoRow("登录身份", session?.username ?: "跟随当前身份")
                }
            }
            session?.bindError?.let {
                Text(
                    "绑定失败：$it",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB3261E)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onRebind) { Text("重新绑定") }
                OutlinedButton(onClick = onClear) { Text("清空本地记录") }
            }
            Text(
                "角色在创建时就被钉死在这个会话上，这里没有也不需要“切换人格”。" +
                    "想换一个人说话，就新开一个角色会话。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

// ============================ 群聊 ============================

@Composable
fun GroupRoute(
    repo: ChatRepository,
    groupId: String,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val ui = remember { Handler(Looper.getMainLooper()) }

    var group by remember { mutableStateOf<GroupEntity?>(null) }
    var input by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var showMembers by remember { mutableStateOf(false) }

    val members by repo.observeMembers(groupId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val messages by repo.observeGroupMessages(groupId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val listState = rememberLazyListState()

    LaunchedEffect(groupId) {
        group = repo.group(groupId)
    }

    LaunchedEffect(messages.size, typing) {
        val count = messages.size + if (typing != null) 1 else 0
        if (count > 0) runCatching { listState.scrollToItem(count - 1) }
    }

    fun send() {
        val text = input.trim()
        val current = group ?: return
        if (text.isBlank() || sending) return
        input = ""
        error = null
        sending = true
        scope.launch(Dispatchers.IO) {
            repo.sendGroupMessage(
                group = current,
                text = text,
                onMemberStart = { member -> ui.post { typing = member.personaName } },
                onMemberDone = { member, _, err ->
                    ui.post {
                        typing = null
                        if (err != null) error = "${member.personaName}：$err"
                    }
                }
            )
            ui.post { typing = null; sending = false }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(group?.title ?: "群聊", style = MaterialTheme.typography.titleMedium)
                        Text(
                            members.joinToString("、") { it.personaName }.ifBlank { "无成员" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = { TextButton(onClick = onBack) { Text("返回") } },
                actions = {
                    TextButton(onClick = { showMembers = true }) { Text("成员") }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "客户端编排的群聊：每位群友是独立身份 + 独立人格，彼此不知道对方存在。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    if (message.role == "user") {
                        ChatBubble(
                            personaName = "我",
                            isUser = true,
                            text = message.content,
                            time = message.createdAt
                        )
                    } else {
                        ChatBubble(
                            personaName = message.personaName ?: "群友",
                            isUser = false,
                            text = message.content,
                            time = message.createdAt,
                            showName = true
                        )
                    }
                }
                typing?.let { name ->
                    item {
                        Row(
                            Modifier.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PersonaAvatar(name, 28.dp, rounded = true)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "$name 正在输入…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                error?.let {
                    item {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("对群里说") },
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = { send() }, enabled = input.isNotBlank() && !sending) {
                    Text(if (sending) "…" else "发送")
                }
            }
        }
    }

    if (showMembers) {
        GroupMemberDialog(
            repo = repo,
            groupId = groupId,
            members = members,
            onDismiss = { showMembers = false }
        )
    }
}

@Composable
private fun GroupMemberDialog(
    repo: ChatRepository,
    groupId: String,
    members: List<SessionEntity>,
    onDismiss: () -> Unit
) {
    val personas by repo.observePersonas().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("群成员") },
        text = {
            Column {
                members.forEach { member ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PersonaAvatar(member.personaName, 30.dp, rounded = true)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(member.personaName, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${member.username.orEmpty()} · ${bindLabel(member)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = bindColor(member)
                            )
                        }
                        TextButton(onClick = {
                            scope.launch { repo.removeGroupMember(member.id) }
                        }) { Text("移除") }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("加入新群友", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    personas.map { it.name }
                        .filter { name -> members.none { it.personaName == name } }
                        .chunked(3)
                        .forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { name ->
                                    AssistChip(
                                        onClick = {
                                            scope.launch { repo.addGroupMember(groupId, name) }
                                        },
                                        label = { Text(name) }
                                    )
                                }
                            }
                        }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

// ============================ 新建群 ============================

@Composable
fun CreateGroupRoute(
    repo: ChatRepository,
    profileId: String,
    onCreated: (String) -> Unit,
    onBack: () -> Unit
) {
    val personas by repo.observePersonas().collectAsState(initial = emptyList())
    var title by remember { mutableStateOf("") }
    val picked = remember { mutableStateListOf<String>() }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (personas.isEmpty()) repo.refreshPersonas { }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("新建群聊") },
                navigationIcon = { TextButton(onClick = onBack) { Text("返回") } }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    if (picked.isEmpty()) {
                        error = "至少选一个群友"
                    } else {
                        scope.launch {
                            val group = repo.newGroup(profileId, title, picked.toList())
                            if (group != null) onCreated(group.id) else error = "创建失败"
                        }
                    }
                },
                text = { Text("建群（${picked.size}）") },
                icon = {}
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("群名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            Text("把哪些人格拉进群", style = MaterialTheme.typography.titleSmall)
            Text(
                "每个群友会分配一个独立 username，这样各人格在服务端能同时生效、互不顶替。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            if (personas.isEmpty()) {
                TextButton(onClick = { repo.refreshPersonas { error = it } }) {
                    Text("人格库为空，点这里刷新")
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                personas.map { it.name }.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { name ->
                            FilterChip(
                                selected = picked.contains(name),
                                onClick = {
                                    if (picked.contains(name)) picked.remove(name) else picked.add(name)
                                },
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        PersonaAvatar(name, 18.dp)
                                        Spacer(Modifier.width(6.dp))
                                        Text(name)
                                    }
                                }
                            )
                        }
                    }
                }
            }
            error?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

// ============================ 人格注册表 ============================

private fun typeLabel(type: String) = when (type) {
    "host" -> "主人格"
    "sub" -> "副人格"
    else -> "独立人格"
}

private fun deleteRegistryEntry(repo: ChatRepository, entry: PersonaRegistryEntity) {
    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
        repo.deleteRegistry(entry)
    }
}

@Composable
private fun RegistryDialog(
    repo: ChatRepository,
    personas: List<PersonaEntity>,
    initial: PersonaRegistryEntity?,
    onDismiss: () -> Unit
) {
    var code by remember { mutableStateOf(initial?.code ?: "") }
    var displayName by remember { mutableStateOf(initial?.displayName ?: "") }
    var astrbotPersonaId by remember {
        mutableStateOf(initial?.astrbotPersonaId ?: personas.firstOrNull()?.name ?: "")
    }
    var personaType by remember { mutableStateOf(initial?.personaType ?: "sub") }
    var archiveAccess by remember { mutableStateOf(initial?.archiveAccess ?: "none") }
    var intrusion by remember { mutableStateOf(initial?.intrusionEnabled ?: false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新增人格注册项" else "编辑 ${initial.code}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = code, onValueChange = { code = it.uppercase() },
                    label = { Text("编号（P00 / P01 / I01）") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = displayName, onValueChange = { displayName = it },
                    label = { Text("显示名") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = astrbotPersonaId, onValueChange = { astrbotPersonaId = it },
                    label = { Text("AstrBot 人格 ID") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("类型", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("host" to "主人格", "sub" to "副人格", "independent" to "独立人格")
                        .forEach { (value, label) ->
                            FilterChip(
                                selected = personaType == value,
                                onClick = { personaType = value },
                                label = { Text(label) }
                            )
                        }
                }
                Text("档案库权限", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("none" to "不读写", "write_only" to "只写", "read" to "可读")
                        .forEach { (value, label) ->
                            FilterChip(
                                selected = archiveAccess == value,
                                onClick = { archiveAccess = value },
                                label = { Text(label) }
                            )
                        }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("允许偶发失控（仅主人格有效）", Modifier.weight(1f))
                    Switch(checked = intrusion, onCheckedChange = { intrusion = it })
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    code.isBlank() -> error = "编号不能为空"
                    displayName.isBlank() -> error = "显示名不能为空"
                    astrbotPersonaId.isBlank() -> error = "请填写 AstrBot 人格 ID"
                    else -> {
                        scope.launch {
                            repo.saveRegistry(
                                PersonaRegistryEntity(
                                    code = code.trim(),
                                    displayName = displayName.trim(),
                                    personaType = personaType,
                                    astrbotPersonaId = astrbotPersonaId.trim(),
                                    archiveAccess = archiveAccess,
                                    intrusionEnabled = intrusion,
                                    sortOrder = initial?.sortOrder ?: 0
                                )
                            )
                            onDismiss()
                        }
                    }
                }
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

// ============================ 通用组件 ============================

@Composable
private fun PersonaPickerDialog(
    title: String,
    personas: List<PersonaEntity>,
    registry: List<PersonaRegistryEntity>,
    multi: Boolean,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onConfirm: (List<String>, String?) -> Unit
) {
    val picked = remember { mutableStateListOf<String>() }
    var pickedCode by remember { mutableStateOf<String?>(null) }
    val groups = listOf("host" to "主人格", "sub" to "副人格", "independent" to "独立人格")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (registry.isNotEmpty()) {
                    groups.forEach { (type, label) ->
                        val entries = registry.filter { it.personaType == type }
                        if (entries.isNotEmpty()) {
                            Text(label, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            entries.forEach { entry ->
                                FilterChip(
                                    selected = pickedCode == entry.code,
                                    onClick = {
                                        pickedCode = if (pickedCode == entry.code) null else entry.code
                                        picked.clear()
                                    },
                                    label = { Text("${entry.code} · ${entry.displayName}") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                    Text("或直接用服务端人格（未注册）：", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (personas.isEmpty()) {
                    Text(
                        "人格库是空的，先刷新一次。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onRefresh) { Text("刷新人格") }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        personas.map { it.name }.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { name ->
                                    val selected = picked.contains(name)
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            pickedCode = null
                                            if (multi) {
                                                if (selected) picked.remove(name) else picked.add(name)
                                            } else {
                                                picked.clear()
                                                picked.add(name)
                                            }
                                        },
                                        label = { Text(name) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (pickedCode != null || picked.isNotEmpty()) onConfirm(picked.toList(), pickedCode) },
                enabled = pickedCode != null || picked.isNotEmpty()
            ) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun ChatBubble(
    personaName: String,
    isUser: Boolean,
    text: String,
    time: Long,
    showName: Boolean = false
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isUser) {
            PersonaAvatar(personaName, 32.dp, rounded = true)
            Spacer(Modifier.width(8.dp))
        }
        Column(
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 272.dp)
        ) {
            if (!isUser && showName) {
                Text(
                    personaName,
                    style = MaterialTheme.typography.labelSmall,
                    color = personaColor(personaName),
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                )
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (isUser) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                formatClock(time),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp)
            )
        }
        if (isUser) {
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text("我", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun MiniTag(text: String, color: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
private fun EmptyHint(title: String, body: String) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FlowChips(names: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        names.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { name ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = personaColor(name).copy(alpha = 0.12f)
                    ) {
                        Text(
                            name,
                            style = MaterialTheme.typography.labelMedium,
                            color = personaColor(name),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteLine(text: String) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Text("· ", style = MaterialTheme.typography.bodySmall)
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ============================ 设置 ============================

@Composable
fun SettingsRoute(
    repo: ChatRepository,
    onBack: () -> Unit
) {
    var baseUrl by remember { mutableStateOf(repo.settings.baseUrl) }
    var apiKey by remember { mutableStateOf(repo.settings.apiKey) }
    var groupContext by remember { mutableStateOf(repo.settings.groupContextInjection) }
    var status by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { "-" }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("连接设置") },
                navigationIcon = { TextButton(onClick = onBack) { Text("返回") } }
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            label = { Text("AstrBot 地址") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = apiKey,
                            onValueChange = { apiKey = it },
                            label = { Text("API Key") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation()
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                repo.settings.baseUrl = baseUrl
                                repo.settings.apiKey = apiKey
                                repo.settings.groupContextInjection = groupContext
                                onBack()
                            }) { Text("保存") }
                            OutlinedButton(
                                enabled = !testing,
                                onClick = {
                                    repo.settings.baseUrl = baseUrl
                                    repo.settings.apiKey = apiKey
                                    testing = true
                                    status = "测试中…"
                                    repo.probe { result ->
                                        testing = false
                                        status = result.fold(
                                            onSuccess = { "连接正常（HTTP $it）" },
                                            onFailure = { "连接失败：${it.message}" }
                                        )
                                    }
                                }
                            ) { Text("保存并测试") }
                        }
                        status?.let {
                            Spacer(Modifier.height(10.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("人格绑定", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(checked = groupContext, onCheckedChange = { groupContext = it })
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("群聊注入最近记录", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "让不同角色知道群里刚聊了什么",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        status = "正在重新绑定…"
                                        val id = repo.activeProfile()?.id
                                        val result = if (id != null) {
                                            repo.rebindAll(id)
                                        } else {
                                            com.lanileigh.astrbotchat.repository.RebindResult(0, 0)
                                        }
                                        status = "已重新绑定 ${result.success} 个角色" +
                                            if (result.failed > 0) "，失败 ${result.failed} 个" else ""
                                    }
                                }
                            ) { Text("重新绑定全部角色") }
                        }
                        Text(
                            "换过 API Key 或刚补上 data 权限后，用它把已有角色重新钉一遍。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("配置要点", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        NoteLine("API Key 在 WebUI → 设置 → OpenAPI 创建，需包含 chat 与 data 权限。")
                        NoteLine("data 权限用于把人格写进会话规则；没有它角色会显示「未绑定」。")
                        NoteLine("username 若等于 AstrBot 管理员 ID，Key 必须带 chat:admin，否则 403。")
                        NoteLine("人格在角色创建时静态绑定，不需要插件，也不会在聊天中切换。")
                        NoteLine("群聊注入的是眼前这条时间线的记录，不是角色之间的私记忆。")
                        NoteLine("默认地址是 EasyTier 内网 10.144.144.4:6185。")
                    }
                }
            }
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "黛莎·瓦希娅 v$versionName",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "当前版本",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}
