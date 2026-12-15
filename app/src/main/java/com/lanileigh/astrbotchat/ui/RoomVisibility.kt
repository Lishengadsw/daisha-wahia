package com.lanileigh.astrbotchat.ui

import com.lanileigh.astrbotchat.settings.RoomPrefsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.matrix.android.sdk.api.session.Session
import org.matrix.android.sdk.api.session.room.model.Membership
import org.matrix.android.sdk.api.session.room.model.RoomSummary

/**
 * 会话列表的「可见性」规则：集中管理「哪些房间该显示、哪些该清理」。
 *
 * 历史上这里是被多次打补丁堆起来的：
 * - v0.12.x：只显示 JOIN（滤掉幽灵邀请）→ 后来改为不显示邀请（改走好友请求）
 * - v0.12.9：幽灵房 = 无标识 + 无消息 → 过滤
 * - v0.18.14：同 peer 多个 direct 房 → 只显示一个 + 空房自动 leave
 * 现在统一收拢成两个函数，HomeShell 只调用它们。
 */

/** 会话列表里应显示的房间。 */
internal fun visibleRoomsOf(
    rooms: List<RoomSummary>,
    roomPrefs: RoomPrefsStore,
): List<RoomSummary> {
    val sorted = rooms.filter { room ->
        if (room.membership != Membership.JOIN || roomPrefs.isDismissed(room.roomId)) return@filter false
        // 幽灵房：既无群名、也非 direct、又无任何消息 —— SDK 本地残留的空壳。
        // 服务端清理是异步的，这里同步挡一下，避免列表里出现一串 !id:domain。
        val noIdentity = room.name.isBlank() && !room.isDirect
        val noMessages = room.latestPreviewableEvent?.root?.eventId == null &&
            (room.notificationCount ?: 0) == 0
        !(noIdentity && noMessages)
    }.sortedWith(
        compareByDescending<RoomSummary> { roomPrefs.isPinned(it.roomId) }
            .thenByDescending { it.latestPreviewableEvent?.root?.originServerTs ?: 0L }
    )

    // 同一个 peer 的多个 direct 房只显示排序后的第一个（置顶 / 最新消息优先）。
    // 历史反复邀请/接受会积压多个 direct 房，全部列出就是「多个 tester 会话」。
    val seenPeers = HashSet<String>()
    return sorted.filter { room ->
        val peer = room.directUserId ?: return@filter true
        seenPeers.add(peer)
    }
}

/**
 * 清理服务端上的「不该显示」的房间（异步，不阻塞 UI）：
 * 1) 本地认为在、服务端 joined_rooms 里没有的 → leave（幽灵房）；
 * 2) 同 peer 多个 direct 房时，保留有消息/最新的，其余没消息的空房 leave。
 */
internal suspend fun cleanupRooms(
    rooms: List<RoomSummary>,
    serverJoined: Set<String>,
    session: Session,
) {
    // 1) 幽灵房
    rooms.filter { it.membership == Membership.JOIN && it.roomId !in serverJoined }
        .forEach { ghost ->
            withContext(Dispatchers.IO) { runCatching { session.roomService().leaveRoom(ghost.roomId) } }
        }

    // 2) 同 peer 的空重复 direct 房
    rooms.filter { it.membership == Membership.JOIN && it.directUserId != null }
        .groupBy { it.directUserId }
        .forEach { (_, group) ->
            if (group.size <= 1) return@forEach
            val keep = group.maxByOrNull {
                it.latestPreviewableEvent?.root?.originServerTs ?: 0L
            }
            group.filter { it.roomId != keep?.roomId }.forEach { dup ->
                val noMsg = dup.latestPreviewableEvent?.root?.eventId == null &&
                    (dup.notificationCount ?: 0) == 0
                if (noMsg) {
                    withContext(Dispatchers.IO) {
                        runCatching { session.roomService().leaveRoom(dup.roomId) }
                    }
                }
            }
        }
}
