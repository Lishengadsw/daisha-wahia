package com.lanileigh.astrbotchat.settings

import android.content.Context

/**
 * 头像配置：自己一个，每个联系人可单独覆盖。
 * 描述符：`preset:<key>` 或 `uri:<contentUri>`；空值表示用首字默认头像。
 */
class AvatarStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("avatars", Context.MODE_PRIVATE)

    fun self(): String = prefs.getString(KEY_SELF, DEFAULT_SELF) ?: DEFAULT_SELF

    fun setSelf(descriptor: String) {
        prefs.edit().putString(KEY_SELF, descriptor).apply()
    }

    fun contact(userId: String): String? = prefs.getString(contactKey(userId), null)

    fun setContact(userId: String, descriptor: String) {
        prefs.edit().putString(contactKey(userId), descriptor).apply()
    }

    fun clearContact(userId: String) {
        prefs.edit().remove(contactKey(userId)).apply()
    }

    private fun contactKey(userId: String): String =
        "contact_" + Integer.toHexString(userId.hashCode())

    companion object {
        const val DEFAULT_SELF = "preset:p00"
        private const val KEY_SELF = "self"
    }
}
