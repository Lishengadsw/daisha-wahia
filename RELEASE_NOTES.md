# 黛莎·瓦希娅 v0.18.15

底层代码审查与整理：把聊天/群聊里「打补丁堆出来的逻辑」收拢，不改变行为。

## 审查发现的补丁堆积

### ChatScreen.kt 已读逻辑（77 行、4 层）
- 三次修复叠加：HTTP 回执（v0.18.2）/ 双重证据（v0.18.6）/ 回执人数
- 实际 bug：`readLabel` 的 `remember` key **漏了 `readUpToMe`** ——
  peerReadUpTo 轮询更新后标签不重算（可能一直显旧值）
- 性能：`LaunchedEffect(lastMineEventId, events.size, roomId)` 让**每次收到任何消息**
  都重跑 6×1.5s 的 peer read position 轮询

### HomeShell.kt 会话可见性（3 层过滤 + 去重 + 2 段清理）
- 过滤链：JOIN → dismissed → 幽灵房 → 同 peer 去重
- 清理：幽灵房 leave + 同 peer 空 direct 房 leave
- 散落在 `RoomListTab` 里，与 UI 状态混在一起

## 重构
1. 新增 `ui/ChatReadState.kt` — `rememberReadLabel(...)`：
   - 收拢 read position 轮询 + receipts + 最终标签
   - **修**：`remember` key 补上 `readUpToMe`（之前漏了）
   - **修**：轮询只依赖 `lastMineEventId`（去掉 `events.size`），不再每收到消息都重跑
2. 新增 `ui/RoomVisibility.kt`：
   - `visibleRoomsOf(rooms, roomPrefs)` — 纯函数（JOIN/未 dismiss/非幽灵/同 peer 去重）
   - `cleanupRooms(rooms, serverJoined, session)` — 幽灵房 + 同 peer 空房 leave
3. `ChatScreen.kt`：删掉旧已读块（−77 行），改调 `rememberReadLabel`
4. `HomeShell.kt`：`RoomListTab` 改调 `visibleRoomsOf` / `cleanupRooms`

## 回归验证（华为 ↔ 荣耀）
- 启动 0 崩溃；荣耀列表仍是 1 个 tester（去重有效）
- 荣耀进会话 → 已读；华为发消息 → 未读；荣耀收到后 → 华为「已读」✓
- 消息收发正常

说明：这是行为等价重构（除两个已修 bug），未改发送/撤回/图片/群聊交互。

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a，约 133 MB）。
