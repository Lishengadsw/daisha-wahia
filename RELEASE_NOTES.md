# 黛莎·瓦希娅 v0.12.5

群聊页闪烁修复：与消息页/联系人页一致，秒开无闪烁。

- 群聊列表改用 Matrix SDK 同步字段（RoomSummary.isDirect / joinedMembersCount）推导，删除异步成员查询。
- 进入群聊 tab 立即显示群列表，不再先闪「还没有群聊」。
- 群聊行同样显示最后消息时间。

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
