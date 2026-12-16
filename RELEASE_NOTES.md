# 黛莎·瓦希娅 v0.18.23

性能优化：消除主线程图片解码导致的列表滚动卡顿。

## 修复
- **卡顿根因**：头像/表情/缩略图在 `remember` 里主线程同步解码，列表滚动回收再回来就重新解码。
- 改 `MatrixAvatar`（联系人/聊天页）：进程级位图 LRU 缓存 + IO 后台解码；文件缓存改 ConcurrentHashMap。
- 改 `AvatarImage`（本地相册头像）、`EmojiPanel` 自定义表情、`ChatScreen` 待发缩略图：同样后台解码。
- 首次解码后缓存命中直接显示，不再重复解码。

## 实测（荣耀 HRY-AL00a，gfxinfo）
- 联系人列表滚动 Janky：45.95% → 5.18%（热缓存），90th 57ms → 11ms
- 消息列表滚动 Janky：2.31%
- 聊天页滚动 Janky：5.67%
- 冷启动 Janky：15.57% → 6.42%

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
