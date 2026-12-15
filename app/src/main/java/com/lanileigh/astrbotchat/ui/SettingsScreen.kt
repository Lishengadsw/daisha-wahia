package com.lanileigh.astrbotchat.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import com.lanileigh.astrbotchat.system.RefreshRateController
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lanileigh.astrbotchat.BuildConfig
import com.lanileigh.astrbotchat.easytier.EasyTierState
import com.lanileigh.astrbotchat.easytier.EasyTierStore
import org.matrix.android.sdk.api.session.Session

/**
 * 完整设置中心（对齐 docs/matrix/08 §12 的 8 组）。
 * 只做本地可完成的项；需要服务端的项（人格注册表、设备管理）显示入口说明。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    session: Session,
    onBack: () -> Unit,
    onConfigureNetwork: () -> Unit,
    onSwitchAccount: () -> Unit,
    onLoggedOut: () -> Unit,
    onChangeAvatar: () -> Unit,
) {
    BackHandler { onBack() }
    val network by com.lanileigh.astrbotchat.easytier.EasyTierController.state.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var dialog by remember { mutableStateOf<String?>(null) }
    var cacheSize by remember { mutableStateOf("计算中…") }
    var cacheDetail by remember { mutableStateOf("") }
    var oldPwd by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var pwdMsg by remember { mutableStateOf<String?>(null) }
    var pwdBusy by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("chat_settings", android.content.Context.MODE_PRIVATE) }
    var autoDownload by remember { mutableStateOf(prefs.getBoolean("auto_download_image", true)) }
    fun human(bytes: Long) = if (bytes < 1024 * 1024) "${bytes / 1024} KB" else "${bytes / (1024 * 1024)} MB"
    fun refreshCacheSize() {
        val total = context.cacheDir.walkTopDown().filter { it.isFile }.map { it.length() }.sum()
        cacheSize = human(total)
        val emoji = java.io.File(context.filesDir, "emoji").walkTopDown().filter { it.isFile }.map { it.length() }.sum()
        val bg = java.io.File(context.filesDir, "chat_bg").walkTopDown().filter { it.isFile }.map { it.length() }.sum()
        cacheDetail = "临时缓存 ${human(total)} · 表情 ${human(emoji)} · 背景 ${human(bg)}"
    }
    LaunchedEffect(Unit) { refreshCacheSize() }
    val avatarStore = remember { com.lanileigh.astrbotchat.settings.AvatarStore(context) }
    val bgStore = remember { com.lanileigh.astrbotchat.settings.ChatBackgroundStore(context) }
    val displayName = remember(session.myUserId) {
        runCatching { session.userService().getUser(session.myUserId)?.displayName }.getOrNull()
            ?: session.myUserId.substringBefore(':').removePrefix("@")
    }

    Scaffold(
        containerColor = CreamBg,
        topBar = {
            TopAppBar(
                title = { Text("设置", color = InkPrimary, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    Box(Modifier.size(48.dp).clip(CircleShape).clickable { onBack() }, contentAlignment = Alignment.Center) {
                        BackChevron(tint = Caramel, size = 24.dp)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CreamBg)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 账号
            SettingsGroup("账号") {
                SettingsRow("当前账号", displayName) { dialog = "account" }
                SettingsRow("切换账号", "已登录账号列表") { onSwitchAccount() }
                SettingsRow("修改头像", "本地相册") { onChangeAvatar() }
                SettingsRow("修改密码", "需要输入当前密码") { dialog = "password" }
                SettingsRow("退出登录", "", danger = true) { onLoggedOut() }
            }
            // 网络
            SettingsGroup("网络") {
                SettingsRow(
                    "黛莎网络",
                    when (network) {
                        is EasyTierState.Connected -> "已连接"
                        is EasyTierState.Connecting -> "连接中…"
                        is EasyTierState.Failed -> "失败"
                        EasyTierState.Stopped -> "未连接"
                        else -> "未知状态"
                    }
                ) { onConfigureNetwork() }
                SettingsRow("网络配置", "节点 / 密钥 / 代理网段") { onConfigureNetwork() }
            }
            // 服务器
            SettingsGroup("服务器") {
                SettingsRow("Homeserver", session.sessionParams.homeServerUrl ?: "-") { dialog = "server" }
                SettingsRow("注册服务", "daisha-auth") { dialog = "auth" }
            }
            // 聊天
            SettingsGroup("聊天") {
                SettingsRow("聊天背景", "当前风格与自定义图片") { dialog = "background" }
                SettingsRow("消息预览", "会话列表显示最后一条") { dialog = "preview" }
                SettingsRow(
                    "显示已读状态",
                    if (ChatPrefs.showReadStatus) "已开启" else "已关闭"
                ) {
                    ChatPrefs.showReadStatus = !ChatPrefs.showReadStatus
                    prefs.edit().putBoolean("show_read_status", ChatPrefs.showReadStatus).apply()
                }
            }
            // 外观
            SettingsGroup("外观") {
                SettingsRow("主题", com.lanileigh.astrbotchat.ui.ThemeState.label()) { dialog = "theme" }
                SettingsRow("字体大小", com.lanileigh.astrbotchat.ui.FontState.label()) { dialog = "fontsize" }
                SettingsRow("聊天气泡", "纯色渐变立体") { dialog = "bubble" }
                SettingsRow("屏幕刷新率", RefreshRateController.label(context)) { dialog = "refreshrate" }
            }
            // 存储
            SettingsGroup("存储") {
                SettingsRow("缓存占用", cacheSize) { dialog = "clearcache" }
                SettingsRow("缓存明细", cacheDetail) { dialog = "cachedetail" }
                SettingsRow(
                    "自动下载图片",
                    if (autoDownload) "已开启" else "仅点开时下载"
                ) {
                    autoDownload = !autoDownload
                    prefs.edit().putBoolean("auto_download_image", autoDownload).apply()
                }
                SettingsRow("导出日志", "分享给开发者排查") { dialog = "exportlog" }
                SettingsRow("背景与头像", "本地保存") { dialog = "storage" }
            }
            // 人格
            SettingsGroup("人格") {
                SettingsRow("人格注册表", "由服务端维护") { dialog = "persona" }
            }
            // 关于
            SettingsGroup("关于") {
                SettingsRow("版本", BuildConfig.VERSION_NAME) { dialog = "version" }
                SettingsRow("检查更新", "在 GitHub Releases 查看") { dialog = "update" }
                SettingsRow("使用说明", "内部团队使用") { dialog = "help" }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    dialog?.let { key ->
        val appearancePrefs = remember {
            context.getSharedPreferences("appearance", android.content.Context.MODE_PRIVATE)
        }
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(dialogTitle(key), color = InkPrimary) },
            text = {
                when (key) {
                    "refreshrate" -> Column {
                        val act = RefreshRateController.activityOf(context)
                        val rates = act?.let { RefreshRateController.supportedRates(it) } ?: emptyList()
                        val cur = RefreshRateController.storedMode(context)
                        // 自动 + 设备支持的每个档位（60/90/120/144/165 只显示设备真实支持的）
                        // 取整显示（60.000004Hz → 60Hz），并按整数去重
                        val options = listOf("auto" to "自动（跟随系统）") +
                            rates.map { f -> Math.round(f) }.distinct().map { r -> "$r" to "${r}Hz" }
                        options.forEach { (mode, label) ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                                    dialog = null
                                    if (act != null) {
                                        RefreshRateController.selectAndApply(act, mode)
                                    } else {
                                        RefreshRateController.saveMode(context, mode)
                                    }
                                    val rateLabel = if (mode == "auto") "自动" else "${mode}Hz"
                                    android.widget.Toast.makeText(
                                        context,
                                        "已选择 $rateLabel，重启 App 后生效",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(if (cur == mode) "● " else "○  ", color = Caramel)
                                Text(label, color = InkPrimary, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        if (rates.isEmpty()) {
                            Text("未读取到屏幕刷新率信息", color = InkSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    "theme" -> Column {
                        listOf("light" to "浅色", "dark" to "深色", "system" to "跟随系统").forEach { (mode, label) ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                                    com.lanileigh.astrbotchat.ui.ThemeState.updateMode(mode)
                                    appearancePrefs.edit().putString("theme_mode", mode).apply()
                                    dialog = null
                                }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (com.lanileigh.astrbotchat.ui.ThemeState.mode == mode) "● " else "○  ",
                                    color = Caramel
                                )
                                Text(label, color = InkPrimary, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    "fontsize" -> Column {
                        listOf(0.9f to "小", 1.0f to "标准", 1.15f to "大").forEach { (v, label) ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                                    com.lanileigh.astrbotchat.ui.FontState.updateScale(v)
                                    appearancePrefs.edit().putFloat("font_scale", v).apply()
                                    dialog = null
                                }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (kotlin.math.abs(com.lanileigh.astrbotchat.ui.FontState.scale - v) < 0.01f) "● " else "○  ",
                                    color = Caramel
                                )
                                Text(label, color = InkPrimary, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    "password" -> Column {
                        OutlinedTextField(
                            value = oldPwd, onValueChange = { oldPwd = it },
                            label = { Text("当前密码") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        )
                        OutlinedTextField(
                            value = newPwd, onValueChange = { newPwd = it },
                            label = { Text("新密码") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        pwdMsg?.let {
                            Text(it, color = if (it.startsWith("已")) Caramel else Danger,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                    "cachedetail" -> Text(cacheDetail, color = InkSecondary, style = MaterialTheme.typography.bodySmall)
                    "update" -> Text(
                        "当前版本 ${BuildConfig.VERSION_NAME}。\n\n新版本请到 github.com/Lishengadsw/daisha-wahia/releases 下载安装，旧版本会保留以便回滚。",
                        color = InkSecondary, style = MaterialTheme.typography.bodySmall
                    )
                    else -> Text(dialogBody(key, session, context), color = InkSecondary, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = {
                if (key == "password") {
                    if (oldPwd.isBlank() || newPwd.isBlank()) {
                        pwdMsg = "请填写当前密码和新密码"
                        return@TextButton
                    }
                    if (newPwd.length < 8) {
                        pwdMsg = "新密码至少 8 位"
                        return@TextButton
                    }
                    if (pwdBusy) return@TextButton
                    pwdBusy = true
                    pwdMsg = null
                    // 保留当前设备登录，避免改密后被踢下线
                    scope.launch {
                        val r = runCatching {
                            withContext(Dispatchers.IO) {
                                session.accountService().changePassword(oldPwd, newPwd, logoutAllDevices = false)
                            }
                        }
                        pwdBusy = false
                        pwdMsg = if (r.isSuccess) "已修改密码" else "修改失败：${r.exceptionOrNull()?.message ?: "未知错误"}"
                        if (r.isSuccess) {
                            oldPwd = ""; newPwd = ""
                            dialog = null
                        }
                    }
                    return@TextButton
                }
                if (key == "clearcache") {
                    runCatching { context.cacheDir.deleteRecursively() }
                    refreshCacheSize()
                }
                if (key == "exportlog") {
                    runCatching {
                        val log = Runtime.getRuntime().exec("logcat -d -t 500").inputStream.bufferedReader().readText()
                        val file = java.io.File(context.cacheDir, "daisha-log.txt")
                        file.writeText(log)
                        val uri = androidx.core.content.FileProvider.getUriForFile(
                            context, "${context.packageName}.fileprovider", file)
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_STREAM, uri)
                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(android.content.Intent.createChooser(intent, "导出日志"))
                    }
                }
                dialog = null
            }) { Text(if (key == "theme" || key == "fontsize") "关闭" else "确定", color = Caramel) } }
        )
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CreamCard),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = InkSecondary, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            content()
        }
    }
}

@Composable
private fun SettingsRow(label: String, value: String, danger: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            Modifier.weight(1f),
            color = if (danger) Danger else InkPrimary,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (value.isNotBlank()) {
            // value 用 weight(1f, fill = false)：短值按内容宽，长值（URL）最多占一半，
            // 否则它会挤得左侧 label 换行（Homeserve / r）。
            Text(
                value,
                Modifier.weight(1f, fill = false),
                color = InkSecondary,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(6.dp))
        }
        Text("›", color = InkSecondary, style = MaterialTheme.typography.titleMedium)
    }
}

private fun dialogTitle(key: String) = when (key) {
    "account" -> "当前账号"
    "server" -> "Homeserver"
    "auth" -> "注册服务"
    "background" -> "聊天背景"
    "preview" -> "消息预览"
    "theme" -> "主题"
    "fontsize" -> "字体大小"
    "password" -> "修改密码"
    "cachedetail" -> "缓存明细"
    "update" -> "检查更新"
    "bubble" -> "聊天气泡"
    "refreshrate" -> "屏幕刷新率"
    "clearcache" -> "清理缓存"
    "storage" -> "本地存储"
    "persona" -> "人格注册表"
    "version" -> "版本"
    "exportlog" -> "导出日志"
    "help" -> "使用说明"
    else -> "设置"
}

private fun dialogBody(key: String, session: Session, context: android.content.Context): String = when (key) {
    "account" -> "用户 ID：${session.myUserId}\n设备 ID：${session.sessionParams.deviceId}"
    "server" -> session.sessionParams.homeServerUrl ?: "-"
    "auth" -> "注册站负责邀请码验证、账号开通与好友关系，不保存聊天内容。"
    "background" -> "在任意聊天页点右上角「背景」即可选择；支持 6 套预设与相册图片，可仅本会话或全局应用。"
    "preview" -> "会话列表默认显示最后一条消息预览，暂未开关。"
    "theme" -> "选择界面配色。跟随系统会随手机深色模式自动切换。"
    "fontsize" -> "调整聊天文字大小。"
    "password" -> "修改 AstrBot homeserver 账号密码。"
    "cachedetail" -> "按类别统计本地占用。"
    "update" -> "本 App 不上架应用商店，新版本通过 GitHub Releases 发布。"
    "bubble" -> "气泡按聊天背景实时采样，形成动态液态玻璃效果。"
    "clearcache" -> "将清理 App 临时缓存目录，不影响账号、聊天记录与已保存的背景/头像。确定继续？"
    "storage" -> "聊天背景与自定义头像保存在 App 私有目录，退出登录不会删除。"
    "persona" -> "人格账号与注册表由服务端 AstrBot 维护，App 通过 Matrix 房间看到她们。"
    "version" -> "黛莎·瓦希娅 ${BuildConfig.VERSION_NAME}\nKotlin + Compose + Matrix SDK2 + EasyTier"
    "exportlog" -> "将最近 500 条运行日志导出并通过系统分享发送，便于排查问题。日志可能包含网络地址，不含聊天内容。"
    "help" -> "首次启动同意 VPN 授权后自动连入黛莎网络；用邀请码注册或登录已有账号；在联系人里添加好友开始聊天。"
    else -> ""
}
