# 黛莎·瓦希娅 v0.18.25

修复进入聊天页偶发闪退回桌面（SDK timeline 崩溃）。

## 根因
`ChatScreen` 在 `LaunchedEffect(timeline)` 里额外调了 `timeline.paginate(BACKWARDS, 40)`。paginate 在 SDK 自己的 timelineScope 上起协程，不受我们取消控制；而进聊天页时 `joinTick` 从 0→1 会让 timeline 重建并 dispose，旧 paginate 正好走到 `DefaultTimeline.loadMore` 就抛 `IllegalStateException: You should call start before using timeline`（SDK 线程未捕获 → 进程崩溃闪退）。实测 17:50-18:12 进人格私聊时连续崩溃多次。

## 修复
- `DefaultTimeline.start()` 内部已 `openAround → loadMore(initialSize=40)` 自动加载初始事件，删掉多余的 `paginate` 调用。
- `joinTick` 初始值按当前 membership 判定：已是 JOIN 直接为 1，不再每次进聊天页额外交替重建 timeline（少一次 dispose 竞态 + 少一次创建）。
- 保留 `loadRoomMembersIfNeeded` 帮助新 join 房就绪。

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
