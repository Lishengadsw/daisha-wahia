# 黛莎·瓦希娅 v0.18.5

修「加入群聊后进群一片空白」——群功能最后一处断点。

## 问题
收到群邀请 → 点「加入」→ 提示成功 → 进群**一条消息都没有**，
对端也收不到自己的消息。

## 两层根因
1. **`roomService.joinRoom()` 假成功**：SDK 调用返回正常（无异常），
   本地 state 被乐观更新成 JOIN（群列表显示「3 位成员」），
   但**服务端并没有真正加入**——对端的成员列表里根本没有自己。
   验证方式：华为侧群信息显示 3 人，荣耀侧同一房间只有 2 人。
2. **timeline 不随 membership 重建**：即使状态最终变成 JOIN，
   `remember(roomId)` 缓存的 timeline 也不会重建，页面永远空。

## 修复
1. 加入群改为**直连 HTTP** `POST /_matrix/client/v3/join/{roomId}`，
   不再用 SDK 的 joinRoom。实测返回 `HTTP 200 {"room_id":...}`，
   服务端真实加入成功。
2. `roomSummary()` 是快照、Compose 感知不到变化，改为**轮询 membership**：
   一旦从 INVITE 变为非 INVITE 就递增 tick，触发 timeline 重建。
3. 加入成功后做本地乐观更新，邀请卡片立即消失（不必等 sync 的约 10 秒）。

## 实测（华为 tester ↔ 荣耀 tester3）
- 荣耀邀请 tester → 华为点加入 → HTTP 200 → 华为进群**能看到历史消息**
- 华为发消息 → 荣耀 4 秒内收到（前台）
- 荣耀发消息 → 华为收到
- App 在后台时同步暂停，回前台自动补齐（设计行为）

## 本轮一并修好的
- 未读角标（v0.18.4）
- 群邀请入口（v0.18.4）
- 图片选择器进文件管理器（v0.18.3）

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
