package com.lanileigh.astrbotchat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.lanileigh.astrbotchat.repository.ChatRepository
import com.lanileigh.astrbotchat.ui.AstrBotChatApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ChatRepository.Provider.get(this)
        setContent {
            AstrBotChatApp()
        }
    }
}
