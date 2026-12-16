package com.lanileigh.astrbotchat.ui

/**
 * 人格账号的设定名字（与 AstrBot 人格设定 / homeserver displayName 一致）。
 *
 * 用于把所有展示处（联系人、会话列表、聊天页标题、资料页）的
 * `@p00:...` 显示为「黛莎·瓦希娅」，而不是账号 ID `p00`。
 *
 * 用本地常量而非 SDK displayName：displayName 是本地合成值，
 * 会拼成员昵称（带 emoji）且跨设备不一致——这是项目既定规则。
 */
private val PERSONA_DISPLAY_NAMES = mapOf(
    "p00" to "黛莎·瓦希娅",
    "p01" to "薇拉·瓦希娅",
    "p03" to "莉莉丝·瓦希娅",
    "p04" to "卡蜜拉·瓦希娅",
    "p05" to "米娅·瓦希娅",
    "p06" to "罗莎·瓦希娅",
    "p08" to "伊芙·瓦希娅",
    "p09" to "瑟琳·瓦希娅",
    "i01" to "塔克·瓦希娅",
    "i02" to "罗林·瓦希娅",
)

/**
 * 输入可能是 Matrix userId（@p00:domain）、账号 ID（p00）或已是显示名。
 * 人格账号 → 设定名；其余保持原来的截取逻辑。
 */
internal fun displayNameOf(value: String): String {
    if (value.isBlank()) return value
    val localpart = value.substringBefore(':').removePrefix("@").lowercase()
    PERSONA_DISPLAY_NAMES[localpart]?.let { return it }
    // 非人格：原逻辑（取 @ 与 : 之间）
    return value.substringBefore(':').removePrefix("@").ifBlank { value }
}
