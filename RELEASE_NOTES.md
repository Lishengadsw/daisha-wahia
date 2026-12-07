# 黛莎·瓦希娅 v0.12.3

性能与闪烁修复：消息页/联系人页秒开，标签不再闪烁。

- 消息列表、联系人列表的房间元信息改用 Matrix SDK 同步字段（RoomSummary.isDirect / directUserId / otherMemberIds），删除异步 IO 查询——消除标题先显示旧值再刷新造成的闪烁。
- 好友列表增加进程内缓存：进联系人页先用缓存立即渲染，后台静默刷新；网络失败时保留缓存，不再闪空。
- 好友 API 刷新不再把 loaded 状态置回 false，标签自始至终显示「好友」。

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
