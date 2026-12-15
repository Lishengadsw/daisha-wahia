package com.lanileigh.astrbotchat.settings

import android.content.Context

/**
 * 聊天背景配置。
 *
 * 描述符格式：
 * - `persona:auto`  自动用对方人格立绘（默认，群聊/陌生人用全家福）
 * - `persona:<code>` 指定人格立绘（如 persona:p00）
 * - `preset:<key>`   内置风格
 * - `uri:<contentUri>` 相册自定义图片
 *
 * 全局一份，每个会话可覆盖；只改当前会话时用 setRoom，不改全局。
 */
class ChatBackgroundStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("chat_background", Context.MODE_PRIVATE)

    fun global(): String = prefs.getString(KEY_GLOBAL, DEFAULT) ?: DEFAULT

    fun setGlobal(descriptor: String) {
        prefs.edit().putString(KEY_GLOBAL, descriptor).apply()
    }

    fun room(roomId: String): String? = prefs.getString(roomKey(roomId), null)

    fun setRoom(roomId: String, descriptor: String) {
        prefs.edit().putString(roomKey(roomId), descriptor).apply()
    }

    fun clearRoom(roomId: String) {
        prefs.edit().remove(roomKey(roomId)).apply()
    }

    fun resolve(roomId: String): String = room(roomId) ?: global()

    private fun roomKey(roomId: String): String =
        "room_" + Integer.toHexString(roomId.hashCode())

    companion object {
        const val DEFAULT = "persona:auto"
        private const val KEY_GLOBAL = "global"
    }
}
