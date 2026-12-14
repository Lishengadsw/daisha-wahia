# 黛莎·瓦希娅 v0.18.2

修两个在真实双设备测试中暴露的问题。

## 1. 多设备同时连接时网络不通（EasyTier 虚拟 IP 冲突）
- 症状：两台设备同时连「黛莎网络」时都拿到 `10.200.200.3`，后连的那台
  ping 不通 homeserver（`10.200.200.2`），登录报
  `SocketTimeoutException ... port 443 ... after 60000ms`。
- 根因：EasyTier 的 DHCP 会把 hostname 当作分配依据，而两台 Android 的
  系统 hostname 都是 `localhost`。
- 修复：首次启动生成**设备唯一 hostname**（`daisha-<机型>-<ANDROID_ID后4位>`）
  并持久化，之后固定不变；用户仍可在设置里手改。
- 实测：两台同时启动分别拿到 `10.200.200.4` / `10.200.200.3`，都通 homeserver。

## 2. 已读状态永远显示「未读」
- 症状：对端明明打开了聊天，发送方仍一直显示「未读」。
- 三层原因，逐个修掉：
  1. **回执取错事件**：发回执时用 `events.lastOrNull`，而 `events` 原始顺序
     不保证时间升序，取到的可能是最旧的事件 → 回执位置落后于新消息。
     改用 `sortedEvents.lastOrNull`。
  2. **SDK 跳过发送**：`markAsRead()` 内部的 `SetReadMarkersTask` 在
     「本地已认为读过」时会**不发网络请求**，对端永远收不到 `m.read`。
     新增 `MatrixRoomApi.sendReadReceipt()` 直接 POST 回执（PUT 会 405），
     保证服务端一定收到。
  3. **查询方式不对**：`getEventReadReceiptsLive(eventId)` 只聚合「回执正好
     指向该事件」的情况，对端读到更新位置时查不到。改为查对方 read position
     （`getUserReadReceipt`）并与自己最后一条消息比较（时间戳优先，退化为索引；
     对端位置不在本地列表中按已读处理）。
- **真实双设备验证**（华为 tester ↔ 荣耀 tester3，两个不同账号）：
  华为发消息 → 显示「未读」→ 荣耀打开聊天 → 华为变为「已读」。
  这是本项目第一次完成真实双向已读验证（此前只验证过单侧伪造回执）。

## 顺带
- `MatrixRoomApi` 注释更新：说明它不再只是只读，`sendReadReceipt` 是唯一写操作。

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
