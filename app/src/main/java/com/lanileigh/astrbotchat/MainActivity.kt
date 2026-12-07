package com.lanileigh.astrbotchat

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import android.content.res.Configuration
import com.lanileigh.astrbotchat.easytier.EasyTierController
import com.lanileigh.astrbotchat.easytier.EasyTierStore
import com.lanileigh.astrbotchat.ui.MatrixRoot
import com.lanileigh.astrbotchat.ui.ThemeState
import com.lanileigh.astrbotchat.ui.SplashScreen

@Composable
private fun AppEntry() {
    val context = LocalContext.current
    // 主题：读取已保存偏好 + 跟随系统时监听深色模式
    val configuration = LocalConfiguration.current
    LaunchedEffect(configuration.uiMode) {
        ThemeState.systemDark =
            (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("appearance", android.content.Context.MODE_PRIVATE)
        ThemeState.loadFrom(prefs.getString("theme_mode", "light"))
        com.lanileigh.astrbotchat.ui.FontState.loadFrom(prefs.getFloat("font_scale", 1.0f))
    }
    var splash by remember { mutableStateOf(true) }
    Box(Modifier.fillMaxSize()) {
        MatrixRoot()
        if (splash) {
            SplashScreen(onDone = { splash = false })
        }
    }
}

class MainActivity : ComponentActivity() {

    private lateinit var vpnPermission: ActivityResultLauncher<Intent>

    override fun onCreate(savedInstanceState: Bundle?) {
        vpnPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) connectNetwork()
        }
        super.onCreate(savedInstanceState)
        setContent {
            AppEntry()
        }
        // 启动时自动接入黛莎网络；首次会弹一次系统 VPN 授权。
        connectNetwork()
    }

    override fun onResume() {
        super.onResume()
        // 回到前台立刻恢复同步：
        // App 进后台时系统会暂停/回收长连接，若回来不主动重启，新消息要等到下次调度才到，
        // 表现为"切回来很久才看到消息"。（被其他 App 的弹窗遮挡也会触发这种情况。）
        runCatching {
            MatrixHolder.session?.let { s ->
                s.open()
                s.syncService().startSync(true)
            }
        }
    }

    private fun connectNetwork() {
        if (EasyTierController.isActive) return
        val prepareIntent = VpnService.prepare(this)
        if (prepareIntent != null) {
            runCatching { vpnPermission.launch(prepareIntent) }
        } else {
            EasyTierController.connect(this, EasyTierStore(this).load())
        }
    }
}
