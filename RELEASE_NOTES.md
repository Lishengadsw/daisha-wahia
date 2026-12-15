# 黛莎·瓦希娅 v0.18.16

清理旧群建新群测试时，暴露并修掉两个 bug。

## 1. 群列表把「被邀请中」的群也列出来了（重复显示）
- 现象：华为建新群邀请 tester3。荣耀在**群聊邀请卡片**看到该群的同时，
  **群列表**里也多出一条同名群（显示 2 位成员），邀请卡和列表重复。
- 根因：`GroupsTab` 的 `groupRooms` 只过滤 `isGroupRoom && !dismissed`，
  **没有过滤 `membership == JOIN`** —— INVITE 状态的群同时被邀请区块和群列表展示。
- 修复：`groupRooms` 加 `room.membership == Membership.JOIN`，INVITE 只走邀请卡。

## 2. Timeline paginate 崩溃（IllegalStateException）
- 崩溃栈（荣耀）：
  ```
  FATAL EXCEPTION: Matrix-DefaultTimeline_Thread
  java.lang.IllegalStateException: You should call start before using timeline
      at DefaultTimeline.loadMore(DefaultTimeline.kt:231)
  ```
- 根因：`DisposableEffect(timeline)` 里用 `scope.launch`（rememberCoroutineScope 是 ChatScreen 级）
  做 `loadRoomMembersIfNeeded() + paginate()`。timeline 重建/dispose 后这个协程**不会被取消**，
  继续对已 dispose 的 timeline 调 paginate。
- 修复：把这段挪到 `LaunchedEffect(timeline)`，随 timeline 变化自动取消；
  `DisposableEffect` 只保留 addListener/start + onDispose removeListener/dispose。

## 测试（旧群清理 → 建新群）
- 两台退出旧群「私聊测试」「ops-recall-test」→ 群聊页清空
- 华为建 NewTestGroup1845（邀请 tester3）→ 荣耀邀请卡 → 加入 → 进群 → 华为发 NewGroupMsg-2005 → 荣耀收到
- 华为建 SecondGroup1905（邀请 tester3）→ 荣耀**只在邀请卡**看到（群列表 1 次都不出现）→ 加入成功

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a，约 133 MB）。
