package com.lanileigh.astrbotchat.settings

import android.content.Context

/**
 * 头像配置：自己一个，每个联系人可单独覆盖。
 * 描述符：`preset:<key>` 或 `uri:<contentUri>`；空值表示用首字默认头像。
 */
class AvatarStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("avatars", Context.MODE_PRIVATE)

    // 内存缓存：列表滚动时每行都会问一次，避免反复命中 SharedPreferences
    private val cache = mutableMapOf<String, String?>()

    fun self(): String = prefs.getString(KEY_SELF, DEFAULT_SELF) ?: DEFAULT_SELF

    fun setSelf(descriptor: String) {
        prefs.edit().putString(KEY_SELF, descriptor).apply()
    }

    fun contact(userId: String): String? {
        if (cache.containsKey(userId)) return cache[userId]
        val v = prefs.getString(contactKey(userId), null)
        cache[userId] = v
        return v
    }

    fun setContact(userId: String, descriptor: String) {
        cache[userId] = descriptor
        prefs.edit().putString(contactKey(userId), descriptor).apply()
    }

    fun clearContact(userId: String) {
        cache.remove(userId)
        prefs.edit().remove(contactKey(userId)).apply()
    }

    private fun contactKey(userId: String): String =
        "contact_" + Integer.toHexString(userId.hashCode())

    companion object {
        const val DEFAULT_SELF = ""
        private const val KEY_SELF = "self"
    }
}
