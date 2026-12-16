package com.lanileigh.astrbotchat.ui

import com.lanileigh.astrbotchat.R

data class AvatarPreset(
    val key: String,
    val label: String,
    val resId: Int,
)

val AVATAR_PRESETS = listOf(
    AvatarPreset("p00", "黛莎", R.drawable.avatar_p00),
    AvatarPreset("p01", "薇拉", R.drawable.avatar_p01),
    AvatarPreset("p03", "莉莉丝", R.drawable.avatar_p03),
    AvatarPreset("p04", "卡蜜拉", R.drawable.avatar_p04),
    AvatarPreset("p05", "米娅", R.drawable.avatar_p05),
    AvatarPreset("p06", "罗莎", R.drawable.avatar_p06),
    AvatarPreset("p08", "伊芙", R.drawable.avatar_p08),
    AvatarPreset("p09", "瑟琳", R.drawable.avatar_p09),
    AvatarPreset("i01", "塔克", R.drawable.avatar_i01),
    AvatarPreset("i02", "罗林", R.drawable.avatar_i02),
    // 用户可选的内置头像（原画质 PNG，未转 webp 压缩）。与人格素材分开：
    // 这两张是给账号自己/联系人挑的，不参与按用户名猜人格头像。
    AvatarPreset("new_m", "新形象·男", R.drawable.avatar_new_m),
    AvatarPreset("new_f", "新形象·女", R.drawable.avatar_new_f),
)

/** 用户头像菜单里供选择的内置头像（不含人格素材）。 */
val USER_AVATAR_PRESETS = listOf("new_m", "new_f").mapNotNull(::avatarPreset)

fun avatarPreset(key: String): AvatarPreset? =
    AVATAR_PRESETS.firstOrNull { it.key == key }

sealed interface AvatarDescriptor {
    data class Preset(val preset: AvatarPreset) : AvatarDescriptor
    data class Image(val uri: String) : AvatarDescriptor

    companion object {
        fun parse(value: String?): AvatarDescriptor? = when {
            value.isNullOrBlank() -> null
            value.startsWith("preset:") ->
                avatarPreset(value.removePrefix("preset:"))?.let { Preset(it) }
            value.startsWith("uri:") -> Image(value.removePrefix("uri:"))
            else -> null
        }
    }
}

/** 按 Matrix 用户名猜一个人格头像；只作为联系人没单独设置时的兜底。 */
fun guessAvatarForUser(userId: String): String? {
    val local = userId.substringBefore(':').removePrefix("@").lowercase()
    val hit = (AVATAR_PRESETS - USER_AVATAR_PRESETS.toSet())
        .firstOrNull { local == it.key || local.startsWith(it.key + "_") }
    return hit?.let { "preset:${it.key}" }
}
