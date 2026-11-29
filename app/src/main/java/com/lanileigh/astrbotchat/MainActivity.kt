package com.lanileigh.astrbotchat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.lanileigh.astrbotchat.repository.ChatRepository
import com.lanileigh.astrbotchat.ui.AstrBotChatApp
import com.lanileigh.astrbotchat.ui.SplashScreen

@Composable
private fun AppEntry() {
    var splash by remember { mutableStateOf(true) }
    Box(Modifier.fillMaxSize()) {
        AstrBotChatApp()
        if (splash) {
            SplashScreen(onDone = { splash = false })
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ChatRepository.Provider.get(this)
        setContent {
            AppEntry()
        }
    }
}
