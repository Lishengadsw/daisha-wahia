package com.lanileigh.astrbotchat.settings

import android.content.Context

/**
 * 头像配置：每个账号自己的头像互相独立，每个联系人可单独覆盖。
 * 描述符：`preset:<key>` 或 `uri:<contentUri>`；空值表示用首字默认头像。
 *
 * 旧版本用全局唯一的 `self` key 存自己头像，切换账号后会串成上一个账号的图
 * （实测：lanileigh 设成男头像，切到别的账号还是那张）。现在按 userId 分 key。
 */
class AvatarStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("avatars", Context.MODE_PRIVATE)

    // 内存缓存：列表滚动时每行都会问一次，避免反复命中 SharedPreferences
    private val cache = mutableMapOf<String, String?>()

    /**
     * 旧版本全局 `self` 迁移到「升级时正在登录的账号」，只做一次。
     * 迁移完立刻删旧 key，避免之后又串到别的账号上。
     */
    fun migrateLegacySelf(currentUserId: String) {
        if (!prefs.contains(KEY_SELF_LEGACY)) return
        val legacy = prefs.getString(KEY_SELF_LEGACY, null)
        val key = selfKey(currentUserId)
        val edit = prefs.edit()
        if (!prefs.contains(key) && !legacy.isNullOrBlank()) edit.putString(key, legacy)
        edit.remove(KEY_SELF_LEGACY).apply()
    }

    fun self(userId: String): String =
        prefs.getString(selfKey(userId), DEFAULT_SELF) ?: DEFAULT_SELF

    fun setSelf(userId: String, descriptor: String) {
        prefs.edit().putString(selfKey(userId), descriptor).apply()
    }

    fun clearSelf(userId: String) {
        prefs.edit().remove(selfKey(userId)).apply()
    }

    /** 移除账号时清掉该账号的头像配置，不留失效数据。 */
    fun clearAccount(userId: String) {
        clearSelf(userId)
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

    private fun selfKey(userId: String): String =
        "self_" + Integer.toHexString(userId.hashCode())

    private fun contactKey(userId: String): String =
        "contact_" + Integer.toHexString(userId.hashCode())

    companion object {
        const val DEFAULT_SELF = ""
        private const val KEY_SELF_LEGACY = "self"
    }
}
