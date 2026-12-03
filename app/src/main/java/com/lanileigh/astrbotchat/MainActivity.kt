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
import androidx.compose.ui.Modifier
import com.lanileigh.astrbotchat.easytier.EasyTierController
import com.lanileigh.astrbotchat.easytier.EasyTierStore
import com.lanileigh.astrbotchat.ui.MatrixRoot
import com.lanileigh.astrbotchat.ui.SplashScreen

@Composable
private fun AppEntry() {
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
        // 启动时自动接入虚拟局域网；首次会弹一次系统 VPN 授权。
        connectNetwork()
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
