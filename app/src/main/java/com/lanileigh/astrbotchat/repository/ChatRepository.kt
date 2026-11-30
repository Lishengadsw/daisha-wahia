package com.lanileigh.astrbotchat.repository

import android.content.Context
import android.net.Uri
import com.lanileigh.astrbotchat.api.AstrBotApi
import com.lanileigh.astrbotchat.api.ChatEvent
import com.lanileigh.astrbotchat.data.AppDatabase
import com.lanileigh.astrbotchat.data.GroupEntity
import com.lanileigh.astrbotchat.data.MessageEntity
import com.lanileigh.astrbotchat.data.PersonaEntity
import com.lanileigh.astrbotchat.data.PersonaRegistryEntity
import com.lanileigh.astrbotchat.data.ProfileEntity
import com.lanileigh.astrbotchat.data.SessionEntity
import com.lanileigh.astrbotchat.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import org.json.JSONObject
import java.util.UUID
import kotlin.coroutines.resume

private data class StreamResult(val reply: String, val error: String?, val sessionId: String?)
data class RebindResult(val success: Int, val failed: Int)

private data class RegistrySeed(
    val code: String,
    val displayName: String,
    val personaType: String,
    val sortOrder: Int,
    val intrusionEnabled: Boolean
)

private val registrySeeds = listOf(
    RegistrySeed("P00", "黛莎·瓦希娅", "host", 0, true),
    RegistrySeed("P01", "薇拉·瓦希娅", "sub", 1, true),
    RegistrySeed("P03", "莉莉丝·瓦希娅", "sub", 3, true),
    RegistrySeed("P04", "卡蜜拉·瓦希娅", "sub", 4, true),
    RegistrySeed("P05", "米娅·瓦希娅", "sub", 5, true),
    RegistrySeed("P06", "罗莎·瓦希娅", "sub", 6, true),
    RegistrySeed("P08", "伊芙·瓦希娅", "sub", 8, true),
    RegistrySeed("P09", "瑟琳·瓦希娅", "sub", 9, true),
    RegistrySeed("I01", "塔克", "independent", 101, false),
    RegistrySeed("I02", "罗林", "independent", 102, false)
)

/**
 * 业务编排层。
 *
 * 人格模型（这是「人格分裂」真正落地的地方）：
 * 1. 一个角色 = 一个会话 = 一个固定 session_id = 一条服务端 session rule；
 * 2. 角色在创建时就被钉死，之后不存在“切换人格”这个动作；
 * 3. 角色之间互不知情，靠的是服务端把它们当成不同的 username / 不同会话，
 *    记忆、上下文、人格绑定全部天然隔离；
 * 4. 群聊是客户端编排的“同一条时间线”，但每个角色仍然是独立的人。
 */
class ChatRepository(
    private val db: AppDatabase,
    val settings: SettingsStore,
    private val context: Context
) {
    // ---------- 观察 ----------

    fun observeProfiles() = db.profileDao().observeAll()
    fun observePersonas() = db.personaDao().observeAll()
    fun observeRegistry() = db.registryDao().observeAll()
    fun observePrivateSessions(profileId: String) = db.sessionDao().observePrivate(profileId)
    fun observeGroups(profileId: String) = db.groupDao().observe(profileId)
    fun observeMembers(groupId: String) = db.sessionDao().observeMembers(groupId)
    fun observeMessages(sessionId: String) = db.messageDao().observe(sessionId)
    fun observeGroupMessages(groupId: String) = db.messageDao().observeGroup(groupId)
    fun observeLastMessage(sessionId: String) = db.messageDao().observeLast(sessionId)
    fun observeLastGroupMessage(groupId: String) = db.messageDao().observeLastGroup(groupId)

    // ---------- 身份 ----------

    suspend fun addProfile(username: String, displayName: String, isAdmin: Boolean = false) {
        val name = username.trim()
        if (name.isBlank()) return
        if (name.contains(':') || name.contains('!')) return
        db.profileDao().upsert(
            ProfileEntity(
                username = name,
                displayName = displayName.trim().ifBlank { name },
                isAdmin = isAdmin,
                sortOrder = System.currentTimeMillis().toInt()
            )
        )
    }

    suspend fun updateProfile(profile: ProfileEntity) = db.profileDao().update(profile)

    suspend fun deleteProfile(profile: ProfileEntity) = db.profileDao().delete(profile)

    fun setActiveProfile(id: String) {
        settings.activeProfileId = id
    }

    suspend fun profile(id: String): ProfileEntity? = db.profileDao().get(id)

    suspend fun activeProfile(): ProfileEntity? {
        val id = settings.activeProfileId
        if (!id.isNullOrBlank()) {
            db.profileDao().get(id)?.let { return it }
        }
        return db.profileDao().observeAll().first().firstOrNull()
    }

    suspend fun usernameOf(session: SessionEntity): String =
        session.username ?: profile(session.profileId)?.username.orEmpty()

    // ---------- 人格 ----------

    fun refreshPersonas(onDone: (String?) -> Unit) {
        AstrBotApi.getPersonas(settings) { result ->
            CoroutineScope(Dispatchers.IO).launch {
                result.onSuccess { list ->
                    db.personaDao().clear()
                    val entities = list.map { PersonaEntity(id = it.id, name = it.name) }
                    db.personaDao().upsertAll(entities)
                    ensureRegistry(entities)
                    onDone(null)
                }.onFailure { error ->
                    onDone(error.message ?: "获取人格失败")
                }
            }
        }
    }

    suspend fun personaNames(): List<String> = db.personaDao().all().map { it.name }

    // ---------- 人格注册表 ----------

    suspend fun registryOnce(): List<PersonaRegistryEntity> = db.registryDao().enabled()

    suspend fun registry(code: String): PersonaRegistryEntity? = db.registryDao().get(code)

    suspend fun saveRegistry(entry: PersonaRegistryEntity) = db.registryDao().upsert(entry)

    suspend fun deleteRegistry(entry: PersonaRegistryEntity) = db.registryDao().delete(entry)

    /**
     * 按人格名把服务端人格批量登记到本地注册表。
     * 只补缺失项，不覆盖用户已改过的显示名、权限或固定身份。
     */
    private suspend fun ensureRegistry(personas: List<PersonaEntity>) {
        val existing = db.registryDao().observeAll().first().map { it.code }.toSet()
        registrySeeds.forEach { seed ->
            if (seed.code in existing) return@forEach
            val matched = personas.firstOrNull {
                it.name.startsWith(seed.code, ignoreCase = true)
            } ?: if (seed.code == "P00") {
                personas.firstOrNull { it.name.contains("黛莎", ignoreCase = true) }
            } else {
                null
            } ?: return@forEach

            db.registryDao().upsert(
                PersonaRegistryEntity(
                    code = seed.code,
                    displayName = seed.displayName,
                    personaType = seed.personaType,
                    astrbotPersonaId = matched.name,
                    archiveAccess = if (seed.code == "P00") "read" else "none",
                    intrusionEnabled = seed.intrusionEnabled,
                    sortOrder = seed.sortOrder
                )
            )
        }
    }

    /**
     * 把会话的人格写到服务端（幂等，可反复调用）。
     *
     * 返回 null 表示成功，否则是失败原因。最常见的失败原因是 API Key 没有 `data` 权限。
     */
    suspend fun bindPersona(session: SessionEntity): String? {
        val username = usernameOf(session)
        val sid = session.astrbotSessionId
        if (username.isBlank()) return failBind(session.id, "身份缺少 username")
        if (sid.isNullOrBlank()) return failBind(session.id, "会话缺少 session id")
        if (session.personaName.isBlank()) return failBind(session.id, "没有选择人格")

        val error = suspendCancellableCoroutine { continuation ->
            AstrBotApi.bindSessionPersona(
                settings = settings,
                username = username,
                sessionId = sid,
                personaName = session.personaName
            ) { result ->
                if (continuation.isActive) {
                    continuation.resume(result.exceptionOrNull()?.message)
                }
            }
        }
        db.sessionDao().get(session.id)?.let {
            db.sessionDao().update(it.copy(personaBound = error == null, bindError = error))
        }
        return error
    }

    private suspend fun failBind(sessionId: String, message: String): String {
        db.sessionDao().get(sessionId)?.let {
            db.sessionDao().update(it.copy(personaBound = false, bindError = message))
        }
        return message
    }

    /** 批量修复绑定（换了 API Key 或补了 data 权限之后用）。 */
    suspend fun rebindAll(profileId: String): RebindResult {
        var success = 0
        var failed = 0
        db.sessionDao().observePrivate(profileId).first().forEach { session ->
            if (bindPersona(session) == null) success++ else failed++
        }
        db.groupDao().observe(profileId).first().forEach { group ->
            db.sessionDao().membersOnce(group.id).forEach { member ->
                if (bindPersona(member) == null) success++ else failed++
            }
        }
        return RebindResult(success, failed)
    }

    // ---------- 会话 ----------

    suspend fun session(id: String): SessionEntity? = db.sessionDao().get(id)

    /**
     * 新建会话并立刻绑定人格。
     *
     * `session_id` 由客户端生成，这样在发第一条消息之前就知道 UMO，
     * 才有可能先把人格钉上去。
     */
    suspend fun newSession(profileId: String, personaName: String): SessionEntity {
        val session = SessionEntity(
            profileId = profileId,
            personaName = personaName,
            astrbotSessionId = UUID.randomUUID().toString()
        )
        db.sessionDao().insert(session)
        bindPersona(session)
        return db.sessionDao().get(session.id) ?: session
    }

    /** 从注册表创建角色：编号、类型、固定身份与会话都来自注册表。 */
    suspend fun newSessionFromRegistry(profileId: String, code: String): SessionEntity? {
        val entry = db.registryDao().get(code) ?: return null
        if (!entry.enabled) return null
        val base = (profile(profileId)?.username?.replace(Regex("[:!\\s]"), "_") ?: "user")
            .ifBlank { "user" }
        val session = SessionEntity(
            profileId = profileId,
            personaName = entry.astrbotPersonaId,
            registryCode = entry.code,
            username = entry.username ?: "$base-${entry.code.lowercase()}",
            astrbotSessionId = entry.astrbotSessionId ?: UUID.randomUUID().toString(),
            title = entry.displayName
        )
        db.sessionDao().insert(session)
        bindPersona(session)
        return db.sessionDao().get(session.id) ?: session
    }

    suspend fun renameSession(sessionId: String, title: String) {
        val session = db.sessionDao().get(sessionId) ?: return
        db.sessionDao().update(session.copy(title = title.trim().ifBlank { "新会话" }))
    }

    suspend fun deleteSession(sessionId: String) {
        db.messageDao().clearSession(sessionId)
        db.sessionDao().get(sessionId)?.let { db.sessionDao().delete(it) }
    }

    /** 只清本地聊天记录，服务端会话与人格绑定保留。 */
    suspend fun clearHistory(sessionId: String) {
        db.messageDao().clearSession(sessionId)
    }

    // ---------- 群聊 ----------

    suspend fun group(id: String): GroupEntity? = db.groupDao().get(id)

    suspend fun members(groupId: String): List<SessionEntity> = db.sessionDao().membersOnce(groupId)

    /**
     * 建群。每个成员是一个独立角色：独立 username、独立 session_id、独立人格绑定。
     */
    suspend fun newGroup(
        profileId: String,
        title: String,
        personaNames: List<String>
    ): GroupEntity? {
        val profile = profile(profileId) ?: return null
        val picked = personaNames.filter { it.isNotBlank() }.distinct()
        if (picked.isEmpty()) return null

        val group = GroupEntity(
            profileId = profileId,
            title = title.trim().ifBlank { "新群聊" }
        )
        db.groupDao().insert(group)

        val base = profile.username.replace(Regex("[:!\\s]"), "_").ifBlank { "user" }
        picked.forEachIndexed { index, persona ->
            val member = SessionEntity(
                profileId = profileId,
                personaName = persona,
                title = group.title,
                username = "$base-m${index + 1}",
                astrbotSessionId = UUID.randomUUID().toString(),
                groupId = group.id
            )
            db.sessionDao().insert(member)
            bindPersona(member)
        }
        return group
    }

    suspend fun renameGroup(groupId: String, title: String) {
        val group = db.groupDao().get(groupId) ?: return
        db.groupDao().update(group.copy(title = title.trim().ifBlank { group.title }))
    }

    suspend fun deleteGroup(groupId: String) {
        db.messageDao().clearGroup(groupId)
        db.sessionDao().deleteMembers(groupId)
        db.groupDao().get(groupId)?.let { db.groupDao().delete(it) }
    }

    suspend fun addGroupMember(groupId: String, personaName: String) {
        val group = db.groupDao().get(groupId) ?: return
        val profile = profile(group.profileId) ?: return
        val existing = db.sessionDao().membersOnce(groupId)
        if (existing.any { it.personaName == personaName }) return
        val base = profile.username.replace(Regex("[:!\\s]"), "_").ifBlank { "user" }
        val member = SessionEntity(
            profileId = group.profileId,
            personaName = personaName,
            title = group.title,
            username = "$base-m${existing.size + 1}",
            astrbotSessionId = UUID.randomUUID().toString(),
            groupId = groupId
        )
        db.sessionDao().insert(member)
        bindPersona(member)
    }

    suspend fun removeGroupMember(sessionId: String) {
        db.messageDao().clearSession(sessionId)
        db.sessionDao().get(sessionId)?.let { db.sessionDao().delete(it) }
    }

    /**
     * 群发一条消息：每个角色依次回复。
     *
     * 角色在服务端是不同的人，互相看不到对方的上下文，所以这里把最近的群聊记录
     * 拼进消息前缀，让它们“知道群里刚才说了什么”。
     */
    suspend fun sendGroupMessage(
        group: GroupEntity,
        text: String,
        onMemberStart: (SessionEntity) -> Unit,
        onMemberDone: (SessionEntity, String, String?) -> Unit
    ) {
        db.messageDao().insert(
            MessageEntity(groupId = group.id, role = "user", content = text)
        )

        val transcript = if (settings.groupContextInjection) buildTranscript(group.id) else ""
        val senderNickname = profile(group.profileId)?.displayName.orEmpty()

        for (member in members(group.id)) {
            onMemberStart(member)

            val bindError = if (!member.personaBound) bindPersona(member) else null
            if (bindError != null) {
                onMemberDone(member, "", "人格绑定失败：$bindError")
                continue
            }

            val payload = if (transcript.isBlank()) {
                text
            } else {
                "$transcript\n—— 以上是群聊记录，以下是新一轮发言 ——\n$text"
            }
            val segment = JSONObject().put("type", "plain").put("text", payload)
            val result = streamOnce(
                usernameOf(member), senderNickname, member.astrbotSessionId, listOf(segment)
            )

            if (result.sessionId != null && result.sessionId != member.astrbotSessionId) {
                db.sessionDao().update(member.copy(astrbotSessionId = result.sessionId))
            }

            val reply = result.reply.ifBlank { result.error.orEmpty() }
            if (reply.isNotBlank()) {
                db.messageDao().insert(
                    MessageEntity(
                        groupId = group.id,
                        role = "assistant",
                        personaName = member.personaName,
                        content = reply
                    )
                )
            }
            onMemberDone(member, reply, result.error)
        }

        db.groupDao().get(group.id)?.let {
            db.groupDao().update(it.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    private suspend fun buildTranscript(groupId: String): String {
        val recent = db.messageDao().recentGroup(groupId, 14).reversed()
        if (recent.isEmpty()) return ""
        val lines = recent.takeLast(12).map { message ->
            val who = if (message.role == "user") "对方" else (message.personaName ?: "群友")
            "$who：${message.content.take(200).replace("\n", " ")}"
        }
        return "（群聊记录，供你了解上下文）\n" + lines.joinToString("\n").take(1500)
    }

    // ---------- 消息 ----------

    suspend fun insertLocalMessage(
        sessionId: String,
        role: String,
        content: String,
        attachmentName: String? = null
    ) {
        db.messageDao().insert(
            MessageEntity(
                sessionId = sessionId,
                role = role,
                content = content,
                attachmentName = attachmentName
            )
        )
        db.sessionDao().get(sessionId)?.let { session ->
            db.sessionDao().update(session.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    /** 私聊：流式发送，回调里直接追加 token。 */
    fun send(
        session: SessionEntity,
        username: String,
        senderNickname: String,
        text: String,
        onEvent: (ChatEvent) -> Unit
    ): Call {
        val segments = listOf(JSONObject().put("type", "plain").put("text", text))
        return AstrBotApi.streamChat(
            settings = settings,
            username = username,
            senderNickname = senderNickname,
            sessionId = session.astrbotSessionId,
            segments = segments
        ) { event ->
            if (event is ChatEvent.SessionId) {
                CoroutineScope(Dispatchers.IO).launch {
                    db.sessionDao().get(session.id)?.let {
                        db.sessionDao().update(
                            it.copy(
                                astrbotSessionId = event.id,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
            onEvent(event)
        }
    }

    fun upload(uri: Uri, callback: (Result<String>) -> Unit) =
        AstrBotApi.uploadAttachment(context, settings, uri, callback)

    /** 连通性测试。 */
    fun probe(callback: (Result<Int>) -> Unit) = AstrBotApi.probe(settings, callback)

    // ---------- 内部 ----------

    private suspend fun streamOnce(
        username: String,
        senderNickname: String,
        sessionId: String?,
        segments: List<JSONObject>
    ): StreamResult = suspendCancellableCoroutine { continuation ->
        val text = StringBuilder()
        var error: String? = null
        var newSessionId: String? = null
        var finished = false

        fun finish() {
            if (finished) return
            finished = true
            if (continuation.isActive) {
                continuation.resume(StreamResult(text.toString().trim(), error, newSessionId))
            }
        }

        val call = AstrBotApi.streamChat(
            settings, username, senderNickname, sessionId, segments
        ) { event ->
            when (event) {
                is ChatEvent.SessionId -> newSessionId = event.id
                is ChatEvent.TextDelta -> text.append(event.text)
                is ChatEvent.FinalText -> {
                    if (event.text.length >= text.length) {
                        text.clear()
                        text.append(event.text)
                    }
                }
                is ChatEvent.Error -> error = event.message
                is ChatEvent.End -> finish()
            }
        }
        continuation.invokeOnCancellation { call.cancel() }
    }

    object Provider {
        @Volatile
        private var instance: ChatRepository? = null

        fun get(context: Context): ChatRepository = instance ?: synchronized(this) {
            instance ?: run {
                val app = context.applicationContext
                ChatRepository(AppDatabase.get(app), SettingsStore(app), app).also { instance = it }
            }
        }
    }
}
