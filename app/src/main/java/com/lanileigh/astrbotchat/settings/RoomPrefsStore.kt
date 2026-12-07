package com.lanileigh.astrbotchat.settings

import android.content.Context

/**
 * 会话列表本地偏好：置顶、免打扰。只存房间 ID，不存任何聊天内容。
 */
class RoomPrefsStore(context: Context) {
    private val prefs = context.getSharedPreferences("room_prefs", Context.MODE_PRIVATE)
    private val cache = mutableMapOf<String, Boolean>()

    private fun read(key: String, def: Boolean): Boolean = cache.getOrPut(key) { prefs.getBoolean(key, def) }

    fun isPinned(roomId: String): Boolean = read("pin:$roomId", false)
    fun setPinned(roomId: String, value: Boolean) {
        cache["pin:$roomId"] = value
        prefs.edit().putBoolean("pin:$roomId", value).apply()
    }
    fun isMuted(roomId: String): Boolean = read("mute:$roomId", false)
    fun setMuted(roomId: String, value: Boolean) {
        cache["mute:$roomId"] = value
        prefs.edit().putBoolean("mute:$roomId", value).apply()
    }

    /** 用户主动退出/删除的房间，持久化记住，避免 SDK 本地残留导致重启后复现。 */
    fun isDismissed(roomId: String): Boolean = read("dismissed:$roomId", false)
    fun setDismissed(roomId: String, value: Boolean = true) {
        cache["dismissed:$roomId"] = value
        prefs.edit().putBoolean("dismissed:$roomId", value).apply()
    }

    /** 已确认的 2 人私聊房（服务端成员数为 2 但缺 m.direct 标记的历史房）。 */
    fun isKnownPrivate(roomId: String): Boolean = prefs.getBoolean("priv:$roomId", false)
    fun setKnownPrivate(roomId: String, value: Boolean = true) = prefs.edit().putBoolean("priv:$roomId", value).apply()

    /** 服务端 joined_rooms 缓存：校验失败时用上次成功的结果过滤幽灵房。 */
    var joinedRoomsCache: Set<String>
        get() = prefs.getStringSet("joined_cache", emptySet()) ?: emptySet()
        set(value) { prefs.edit().putStringSet("joined_cache", value).apply() }
}
