# 黛莎·瓦希娅 v0.15.1

修复 ZUK 闪退与内存占用，优化滚动流畅度。

## 闪退根因（已修复）
- ZUK Z2 的 Dalvik heap 上限仅 56MB，而图片解码走的是 `BitmapFactory.decodeStream` **全尺寸**：
  一张 4000×3000 照片要 48MB，必然 OOM 闪退。
- 新增 `ImageDecode`：先读尺寸再按目标大小降采样（`inSampleSize`），
  头像按 2 倍显示尺寸、缩略图 200px、表情 160px。
- 头像、聊天图片缩略图、自定义表情全部改走采样解码。

## 内存与流畅度
- 实测聊天页内存：Graphics **20MB → 2.4MB**，Native 44MB → 28MB，Dalvik 59MB → 34MB。
- 头像改为**内存缓存**：列表每个头像不再重复查 SDK / 重复下载。
- `AvatarStore` / `RoomPrefsStore` 加内存缓存：滚动时不再反复读 SharedPreferences。
- 气泡回调 lambda 用 `remember` 缓存：此前每次重组都新建实例，导致 MessageBubble 永远无法跳过重组。
- 气泡的 shape / gradient brush 缓存，减少滚动时的对象分配。
- 位置订阅量化到 4px，减少无谓重组。

## 实测帧率（ZUK Z2，滚动聊天记录）
- 50th 13ms / 90th 19ms / 卡顿帧约 20%。
- 已确认液态玻璃与阴影都不是主因（关掉仅改善约 2.4%）；
  瓶颈来自该机型（骁龙 820 + Android 7）跑 Compose 的基础帧时间，属硬件限制。
- 荣耀 10 Lite 上内存与滚动同样受益。

## 仓库整理
- 新增 `assets/daisha-wahia/*.xml` 到 .gitignore，避免调试 dump 文件误入。
- README 同步版本与性能说明。

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
