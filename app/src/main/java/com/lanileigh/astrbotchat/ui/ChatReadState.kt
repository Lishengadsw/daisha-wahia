package com.lanileigh.astrbotchat.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.matrix.android.sdk.api.session.Session
import org.matrix.android.sdk.api.session.getRoom
import org.matrix.android.sdk.api.session.room.timeline.TimelineEvent

/**
 * 聊天页已读状态：把原先散落在 ChatScreen 里的三四层「打补丁」逻辑收拢到一处。
 *
 * 背景（三次修复叠加出来的复杂度）：
 * 1. Conduit 不返回 sync 的 unread_notifications，SDK 的 notificationCount 恒 0；
 * 2. SDK 的 getEventReadReceiptsLive(eventId) 只返回「回执正好指向该 eventId」的回执，
 *    对端读到更新的位置就查不到 → 永远未读；
 * 3. getUserReadReceipt 内部 findFirst() 无序返回，可能拿到旧值。
 *
 * 现在的统一判断（私聊）：
 *   readUpToMe（对方 read position 越过我的最后一条）  OR
 *   receipts 里有对方（这条消息的精确回执）
 * 群聊仍按 receipts 人数统计「N 人已读」。
 */

/** 完整计算：read position 轮询 + receipts + 最终标签。 */
@Composable
internal fun rememberReadLabel(
    session: Session,
    roomId: String,
    sortedEvents: List<TimelineEvent>,
    myUserId: String,
    isGroup: Boolean,
    lastMineIndex: Int,
    lastMineEventId: String?,
): String {
    val room = remember(roomId) { session.getRoom(roomId) }

    // ---- 1) 对自己最后一条消息的精确回执（谁正好读到这条） ----
    // local echo（~ 开头）还没被服务端确认，查它的回执会匹配到旧状态 → 刚发出就显示已读。
    val receiptsLive = remember(lastMineEventId, roomId) {
        val eid = lastMineEventId?.takeIf { !it.startsWith("~") }
        eid?.let {
            runCatching { room?.readService()?.getEventReadReceiptsLive(it) }.getOrNull()
        }
    }
    val receipts = receiptsLive?.observeAsState(emptyList())?.value ?: emptyList()

    // ---- 2) 对方的 read position（读到哪了） ----
    // 只在「我的最后一条消息变化」时查，不要跟着 events.size 反复轮询
    //（原实现每次收到任何消息都会重跑 6 次轮询，是典型的补丁残留）。
    var peerReadUpTo by remember(lastMineEventId, roomId) { mutableStateOf<String?>(null) }
    LaunchedEffect(lastMineEventId, roomId) {
        val peerId = room?.roomSummary()?.directUserId ?: return@LaunchedEffect
        if (lastMineEventId == null) return@LaunchedEffect
        // sync 到达前本地库还没更新，轮询几次即可
        repeat(6) {
            val upTo = runCatching { room.readService().getUserReadReceipt(peerId) }.getOrNull()
            if (upTo != null) {
                peerReadUpTo = upTo
                return@LaunchedEffect
            }
            kotlinx.coroutines.delay(1500)
        }
    }

    val readUpToMe = remember(peerReadUpTo, lastMineEventId, sortedEvents) {
        val upTo = peerReadUpTo
        val mine = lastMineEventId
        when {
            upTo == null || mine == null -> false
            upTo == mine -> true
            else -> {
                // 优先比时间戳（跨端事件列表不一致时索引不可靠）
                val upToTs = sortedEvents.firstOrNull { it.eventId == upTo }?.root?.originServerTs
                val mineTs = sortedEvents.firstOrNull { it.eventId == mine }?.root?.originServerTs
                if (upToTs != null && mineTs != null) {
                    upToTs >= mineTs
                } else {
                    val a = sortedEvents.indexOfFirst { it.eventId == upTo }
                    val b = sortedEvents.indexOfFirst { it.eventId == mine }
                    when {
                        a >= 0 && b >= 0 -> a >= b
                        // 对方读到的事件不在我的列表里 → 视为读到了更后面
                        a < 0 && b >= 0 -> true
                        else -> false
                    }
                }
            }
        }
    }

    val others = receipts.filter { it.roomMember.userId != myUserId }

    // ---- 3) 最终标签 ----
    // key 里必须包含 readUpToMe：之前漏了它，导致 peerReadUpTo 更新后标签不重算。
    return remember(receipts, readUpToMe, isGroup, ChatPrefs.showReadStatus) {
        when {
            !ChatPrefs.showReadStatus -> ""
            isGroup -> when {
                others.size >= 2 -> "${others.size} 人已读"
                others.isEmpty() && !readUpToMe -> "未读"
                else -> "已读"
            }
            readUpToMe || others.isNotEmpty() -> "已读"
            else -> "未读"
        }
    }
}
