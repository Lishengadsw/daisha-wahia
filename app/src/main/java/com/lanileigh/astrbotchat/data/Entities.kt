package com.lanileigh.astrbotchat.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * 本地身份（Profile）。
 *
 * 对应 AstrBot 的一个 WebChat `username`。AstrBot 没有多账号体系，
 * 所谓“多账号”就是多个 username，共用同一把 API Key。
 *
 * [isAdmin] 为 true 表示该 username 是 AstrBot 管理员 ID，
 * 此时 API Key 必须带 `chat:admin` 子权限，否则请求会被 403 拒绝。
 */
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val username: String,
    val displayName: String,
    val isAdmin: Boolean = false,
    val sortOrder: Int = 0
)

/** 从 GET /api/v1/personas 拉到的人格缓存。 */
@Entity(tableName = "personas")
data class PersonaEntity(
    @PrimaryKey val id: String,
    val name: String,
    val promptPreview: String? = null
)

/**
 * 人格注册表。一个角色在这里登记稳定编号、类型与绑定参数；
 * 显示名/人设可以改，但 [code] 不变，因此后续能力可以按编号挂载。
 */
@Entity(tableName = "persona_registry", indices = [Index(value = ["code"], unique = true)])
data class PersonaRegistryEntity(
    @PrimaryKey val code: String,
    val displayName: String,
    val personaType: String = "independent",
    val astrbotPersonaId: String,
    val username: String? = null,
    val astrbotSessionId: String? = null,
    val archiveAccess: String = "none",
    val intrusionEnabled: Boolean = false,
    val colorHex: String? = null,
    val avatar: String? = null,
    val groupWhitelist: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val enabled: Boolean = true,
    val sortOrder: Int = 0
)

/**
 * 群聊（客户端编排，不是 AstrBot 真群）。
 *
 * AstrBot HTTP API 只能建 FriendMessage 会话，所以这里的“群”是
 * 本地编排的剧场：每个成员是一个独立 WebChat 用户 + 一个独立人格。
 */
@Entity(tableName = "chat_groups", indices = [Index(value = ["profileId"])])
data class GroupEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val profileId: String,
    val title: String,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 一个“角色会话”= 一个固定身份 + 一个固定人格。
 *
 * 这里没有“切换人格”：角色是独立的人，点谁就是跟谁聊。
 * [username] 与 [astrbotSessionId] 在角色创建时生成且不再变化，
 * 因此 UMO 稳定，人格可以通过 sessions/rules 静态绑定一次。
 *
 * @param personaBound 人格是否已成功写入服务端会话规则
 * @param bindError 绑定失败原因；非空时界面提示重试
 */
@Entity(
    tableName = "sessions",
    indices = [Index(value = ["profileId"]), Index(value = ["groupId"])]
)
data class SessionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val profileId: String,
    val personaName: String,
    val registryCode: String? = null,
    val username: String? = null,
    val astrbotSessionId: String? = null,
    val title: String = "新会话",
    val groupId: String? = null,
    val personaBound: Boolean = false,
    val bindError: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * 消息。私聊按 [sessionId] 归属；群聊消息 [sessionId] 为空、按 [groupId] 归属。
 *
 * @param personaName 群聊里由哪个人格说出，用于区分“群友”。
 */
@Entity(
    tableName = "messages",
    indices = [Index(value = ["sessionId"]), Index(value = ["groupId"])]
)
data class MessageEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val sessionId: String = "",
    val groupId: String? = null,
    val role: String,
    val personaName: String? = null,
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
    val attachmentName: String? = null
)
