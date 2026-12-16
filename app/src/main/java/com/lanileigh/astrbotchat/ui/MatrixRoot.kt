package com.lanileigh.astrbotchat.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.lanileigh.astrbotchat.MatrixHolder
import com.lanileigh.astrbotchat.easytier.EasyTierController
import com.lanileigh.astrbotchat.easytier.EasyTierProfile
import com.lanileigh.astrbotchat.easytier.EasyTierState
import com.lanileigh.astrbotchat.easytier.EasyTierStore
import com.lanileigh.astrbotchat.net.AuthApi
import com.lanileigh.astrbotchat.settings.AccountStore
import com.lanileigh.astrbotchat.settings.AvatarStore
import com.lanileigh.astrbotchat.settings.SavedAccount
import org.matrix.android.sdk.api.auth.data.Credentials
import org.matrix.android.sdk.api.auth.data.HomeServerConnectionConfig
import org.matrix.android.sdk.api.session.Session
import kotlinx.coroutines.launch

const val DEFAULT_HOMESERVER = "https://daisha-matrix.duckdns.org"
const val DEFAULT_AUTH_BASE = "https://daisha-auth.duckdns.org"

@Composable
fun MatrixRoot() {
    val context = LocalContext.current
    val accountStore = remember { AccountStore(context) }
    val avatarStore = remember { AvatarStore(context) }
    var session by remember { mutableStateOf(MatrixHolder.session) }
    var showAccounts by remember { mutableStateOf(false) }
    var accountsVersion by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    // 同步迁移旧版全局头像到当前账号，保证首帧就读到正确的 per-account key。
    session?.let { avatarStore.migrateLegacySelf(it.myUserId) }

    if (session == null) {
        AuthScreen(accountStore = accountStore, onLoggedIn = { logged ->
            session = logged
        })
    } else {
        HomeShell(
            session = session!!,
            onSwitchAccount = { showAccounts = true },
            onLoggedOut = {
                // 退出登录只清当前会话，账号仍保留在列表中（QQ 式：下次可直接切回）
                session!!.syncService().stopSync()
                session!!.close()
                MatrixHolder.session = null
                session = null
            }
        )
    }

    if (showAccounts && session != null) {
        val accounts = remember(accountsVersion) { accountStore.all() }
        AccountSwitchSheet(
            currentUserId = session!!.myUserId,
            accounts = accounts,
            session = session!!,
            avatarStore = avatarStore,
            onNameResolved = { userId, name ->
                val acc = accountStore.get(userId)
                // 昵称写回账号存储：服务端 profile 是权威源，避免快照过期
                if (acc != null && acc.displayName != name) {
                    accountStore.save(acc.copy(displayName = name))
                    accountsVersion++
                }
            },
            onDismiss = { showAccounts = false },
            onPick = { target ->
                showAccounts = false
                scope.launch {
                    switchAccount(context, accountStore, target.userId)?.let { newSession ->
                        MatrixHolder.session = newSession
                        session = newSession
                    }
                }
            },
            onRemove = { userId ->
                accountStore.remove(userId)
                avatarStore.clearAccount(userId)
                // 刷新列表：用版本号触发重组
                accountsVersion++
                showAccounts = false
                showAccounts = true
            }
        )
    }
}

/** 用保存的凭据恢复另一个账号并切换（停掉旧账号同步）。 */
private suspend fun switchAccount(context: android.content.Context, store: AccountStore, userId: String): Session? {
    val account = store.get(userId) ?: return null
    return runCatching {
        MatrixHolder.session?.let { old ->
            old.syncService().stopSync()
            old.close()
        }
        val config = HomeServerConnectionConfig.Builder()
            .withHomeServerUri(android.net.Uri.parse(account.homeserver))
            .build()
        val credentials = Credentials(
            userId = account.userId,
            accessToken = account.accessToken,
            refreshToken = null,
            homeServer = null,
            deviceId = account.deviceId,
        )
        val restored = MatrixHolder.awaitMatrix().authenticationService()
            .createSessionFromSso(config, credentials)
        restored.open()
        restored.syncService().startSync(true)
        store.touch(userId)
        restored
    }.getOrNull()
}

@Composable
private fun AuthScreen(
    accountStore: AccountStore,
    onLoggedIn: (Session) -> Unit,
) {
    var mode by remember { mutableStateOf(0) } // 0 登录 1 注册
    var registered by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    val context = LocalContext.current
    val store = remember { EasyTierStore(context) }
    val network by EasyTierController.state.collectAsState()
    var showNetwork by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(CreamBg)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.height(40.dp))
            Text("黛莎·瓦希娅", style = MaterialTheme.typography.headlineMedium, color = InkPrimary, fontWeight = FontWeight.Bold)
            Text("她们住在一间只有你知道的房子里", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
            Spacer(Modifier.height(20.dp))

            NetworkBanner(network = network, onConfigure = { showNetwork = true })

            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TabChip("登录", mode == 0) { mode = 0 }
                TabChip("邀请码注册", mode == 1) { mode = 1 }
            }
            Spacer(Modifier.height(12.dp))
            if (mode == 0) {
                LoginCard(
                    accountStore = accountStore,
                    initialUser = registered?.first ?: "",
                    initialPassword = registered?.second ?: "",
                    initialHomeserver = registered?.third ?: DEFAULT_HOMESERVER,
                    autoLogin = registered != null,
                    onLoggedIn = onLoggedIn,
                )
            } else {
                RegisterCard(
                    onRegistered = { username, password, homeserver ->
                        registered = Triple(username, password, homeserver)
                        mode = 0
                    }
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showNetwork) {
        NetworkDialog(store = store, onDismiss = { showNetwork = false })
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = if (selected) MilkTea else CreamCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Text(
            label,
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            color = if (selected) InkPrimary else InkSecondary,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun NetworkBanner(network: EasyTierState, onConfigure: () -> Unit) {
    val (text, color) = when (network) {
        is EasyTierState.Connected -> "黛莎网络已连接" to Success
        is EasyTierState.Connecting -> (network.detail) to Caramel
        is EasyTierState.Failed -> ("网络未连接：${network.message}") to Danger
        EasyTierState.Stopped -> "黛莎网络未连接" to InkSecondary
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CreamCard),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Spacer(Modifier.width(10.dp))
            Text(text, Modifier.weight(1f), color = InkPrimary, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onConfigure) { Text("设置", color = Caramel) }
        }
    }
}

@Composable
private fun LoginCard(
    accountStore: AccountStore,
    initialUser: String = "",
    initialPassword: String = "",
    initialHomeserver: String = DEFAULT_HOMESERVER,
    autoLogin: Boolean = false,
    onLoggedIn: (org.matrix.android.sdk.api.session.Session) -> Unit,
) {
    var homeserver by remember(initialHomeserver) { mutableStateOf(initialHomeserver) }
    var username by remember(initialUser) { mutableStateOf(initialUser) }
    var password by remember(initialPassword) { mutableStateOf(initialPassword) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CreamCard),
        shape = RoundedCornerShape(22.dp)
    ) {
        // 登录动作抽成函数：按钮点击与键盘「完成」共用同一路径。
        val doLogin: () -> Unit = {
            if (!loading) {
                loading = true
                error = null
                scope.launch {
                    try {
                        val config = HomeServerConnectionConfig.Builder()
                            .withHomeServerUri(Uri.parse(homeserver.trim()))
                            .build()
                        val logged = MatrixHolder.awaitMatrix().authenticationService().directAuthentication(
                            config, username.trim(), password, "daisha-wahia"
                        )
                        logged.open()
                        logged.syncService().startSync(true)
                        MatrixHolder.session = logged
                        // 保存账号到多账号列表
                        runCatching {
                            val cp = logged.sessionParams.credentials
                            accountStore.save(
                                SavedAccount(
                                    userId = cp.userId,
                                    homeserver = homeserver.trim(),
                                    accessToken = cp.accessToken,
                                    deviceId = cp.deviceId,
                                    lastActiveAt = System.currentTimeMillis()
                                )
                            )
                        }
                        onLoggedIn(logged)
                    } catch (t: Throwable) {
                        error = t.message ?: t.toString()
                    } finally {
                        loading = false
                    }
                }
            }
        }
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(homeserver, { homeserver = it }, label = { Text("Homeserver") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(username, { username = it }, label = { Text("用户名") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(
                password, { password = it }, label = { Text("密码") }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                // 键盘右下角显示「完成」，按下即提交登录，避免键盘遮挡登录按钮。
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = androidx.compose.ui.text.input.ImeAction.Done
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onDone = { doLogin() }
                )
            )
            error?.let { Text(it, color = Danger, style = MaterialTheme.typography.bodySmall) }
            Button(
                onClick = {
                    if (loading) return@Button
                    doLogin()
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !loading
            ) {
                if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text(if (autoLogin) "正在登录…" else "登录")
            }
        }
    }
}

@Composable
private fun RegisterCard(onRegistered: (String, String, String) -> Unit) {
    var invite by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var authBase by remember { mutableStateOf(DEFAULT_AUTH_BASE) }
    var homeserver by remember { mutableStateOf(DEFAULT_HOMESERVER) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CreamCard),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("一人一码，注册后不可重复使用", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
            OutlinedTextField(invite, { invite = it }, label = { Text("邀请码") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(username, { username = it }, label = { Text("用户名") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(
                password, { password = it }, label = { Text("密码") }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                visualTransformation = PasswordVisualTransformation()
            )
            OutlinedTextField(authBase, { authBase = it }, label = { Text("注册服务地址") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(homeserver, { homeserver = it }, label = { Text("Homeserver") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            error?.let { Text(it, color = Danger, style = MaterialTheme.typography.bodySmall) }
            Button(
                onClick = {
                    if (loading) return@Button
                    if (invite.isBlank() || username.isBlank() || password.isBlank()) {
                        error = "邀请码、用户名、密码都要填"
                        return@Button
                    }
                    loading = true
                    error = null
                    scope.launch {
                        when (val r = AuthApi.register(authBase, invite, username.trim(), password, "daisha-wahia")) {
                            is AuthApi.Result.Ok -> onRegistered(username.trim(), password, homeserver)
                            is AuthApi.Result.Failed -> error = r.message
                        }
                        loading = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !loading
            ) {
                if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text("注册并登录")
            }
        }
    }
}

/** 连接/断开黛莎网络，并允许改网络参数。 */
@Composable
fun NetworkDialog(store: EasyTierStore, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val state by EasyTierController.state.collectAsState()
    var profile by remember { mutableStateOf(store.load()) }
    var networkName by remember { mutableStateOf(profile.networkName) }
    var secret by remember { mutableStateOf(profile.networkSecret) }
    var peers by remember { mutableStateOf(profile.peers.joinToString("\n")) }
    var proxy by remember { mutableStateOf(profile.proxyNetworks.joinToString("\n")) }

    val vpnPermission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            EasyTierController.connect(context, profile)
        }
    }

    fun connectWith(p: EasyTierProfile) {
        store.save(p)
        val intent: Intent? = VpnService.prepare(context)
        if (intent != null) vpnPermission.launch(intent) else EasyTierController.connect(context, p)
    }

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
                Text("黛莎网络", style = MaterialTheme.typography.titleMedium, color = InkPrimary, fontWeight = FontWeight.Bold)
                Text(
                    when (val s = state) {
                        is EasyTierState.Connected -> "已连接 ${s.ipv4 ?: ""}，${s.peers} 个节点"
                        is EasyTierState.Connecting -> s.detail
                        is EasyTierState.Failed -> "失败：${s.message}"
                        EasyTierState.Stopped -> "未连接"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                OutlinedTextField(networkName, { networkName = it }, label = { Text("网络名称") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(
                    secret, { secret = it }, label = { Text("网络密码") }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
                OutlinedTextField(peers, { peers = it }, label = { Text("初始节点（每行一个）") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(proxy, { proxy = it }, label = { Text("代理网段（每行一个）") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            val p = profile.copy(
                                networkName = networkName.trim(),
                                networkSecret = secret,
                                peers = peers.lines().map { it.trim() }.filter { it.isNotEmpty() },
                                proxyNetworks = proxy.lines().map { it.trim() }.filter { it.isNotEmpty() },
                            )
                            profile = p
                            connectWith(p)
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(if (state is EasyTierState.Connected) "重新连接" else "连接") }
                    OutlinedButton(
                        onClick = { EasyTierController.disconnect() },
                        modifier = Modifier.weight(1f)
                    ) { Text("断开") }
                }
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("完成") }
            }
        }
    }
}

/** QQ 式账号面板：弹出已登录账号列表，可切换/移除，并可去登录新账号。 */
@Composable
fun AccountSwitchSheet(
    currentUserId: String,
    accounts: List<SavedAccount>,
    session: Session,
    avatarStore: AvatarStore,
    onNameResolved: (String, String) -> Unit,
    onDismiss: () -> Unit,
    onPick: (SavedAccount) -> Unit,
    onRemove: (String) -> Unit,
) {
    // 昵称不用登录时的快照：每个账号进列表时从服务端 profile 拉权威值并写回账号存储。
    LaunchedEffect(accounts) {
        accounts.forEach { acc ->
            val remote = runCatching {
                session.profileService().getDisplayName(acc.userId).getOrNull()
            }.getOrNull()?.takeIf { it.isNotBlank() }
            if (remote != null && remote != acc.displayName) onNameResolved(acc.userId, remote)
        }
    }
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
                Text("切换账号", style = MaterialTheme.typography.titleMedium, color = InkPrimary, fontWeight = FontWeight.Bold)
                Text("已登录 ${accounts.size} 个账号", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                accounts.forEach { acc ->
                    val isCurrent = acc.userId == currentUserId
                    Card(
                        onClick = { if (!isCurrent) onPick(acc) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isCurrent) MilkTea else CreamBg
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            AvatarImage(
                                name = acc.displayName
                                    ?: acc.userId.substringBefore(':').removePrefix("@"),
                                seed = acc.userId,
                                descriptor = avatarStore.self(acc.userId),
                                size = 36.dp,
                                isSelf = true,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    acc.displayName ?: acc.userId.substringBefore(':').removePrefix("@"),
                                    color = InkPrimary, style = MaterialTheme.typography.bodyMedium
                                )
                                Text(acc.userId, color = InkSecondary, style = MaterialTheme.typography.labelSmall)
                            }
                            if (isCurrent) {
                                Text("当前", color = Caramel, style = MaterialTheme.typography.labelSmall)
                            } else {
                                TextButton(onClick = { onRemove(acc.userId) }) { Text("移除", color = Danger) }
                            }
                        }
                    }
                }
                OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("取消") }
            }
        }
    }
}
