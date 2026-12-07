package com.lanileigh.astrbotchat.settings

import android.content.Context

/**
 * 会话列表本地偏好：置顶、免打扰。只存房间 ID，不存任何聊天内容。
 */
class RoomPrefsStore(context: Context) {
    private val prefs = context.getSharedPreferences("room_prefs", Context.MODE_PRIVATE)

    fun isPinned(roomId: String): Boolean = prefs.getBoolean("pin:$roomId", false)
    fun setPinned(roomId: String, value: Boolean) = prefs.edit().putBoolean("pin:$roomId", value).apply()
    fun isMuted(roomId: String): Boolean = prefs.getBoolean("mute:$roomId", false)
    fun setMuted(roomId: String, value: Boolean) = prefs.edit().putBoolean("mute:$roomId", value).apply()
}
