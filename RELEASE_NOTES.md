# 黛莎·瓦希娅 v0.18.6

修已读状态的两种误判。

## 问题
1. 刚发出的消息**立刻显示「已读」**（对方根本没看）。
2. 对端确实读过的历史消息**一直显示「未读」**。

## 根因
- `lastMineEventId` 在消息发出瞬间是 local echo（`~` 开头）的临时 ID，
  拿它去查回执会匹配到旧状态 → 误判已读。
- 只用 `getUserReadReceipt()` 判断也不行：SDK 内部用
  `ReadReceiptEntity.forMainTimelineWhere(...).findFirst()`，**无序返回**，
  可能拿到很旧的 position → 误判未读。

## 修复
两条证据取或，并排除 local echo：
1. **这条消息的 receipts**（`getEventReadReceiptsLive`，精确匹配该 eventId）
   —— 排除 `~` 开头的 local echo 阶段；
2. **对方 read position**（`getUserReadReceipt`）是否越过我的消息
   —— 覆盖「对方读到更靠后位置」的情况。

## 实测（华为 tester ↔ 荣耀 tester3）
- 荣耀发消息 → 华为未打开 → 荣耀显示**未读**（持续 7 秒确认）
- 华为打开会话 → 荣耀自动变**已读**

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
