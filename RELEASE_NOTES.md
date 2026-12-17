# 黛莎·瓦希娅 v0.18.29 更新说明

**版本**：v0.18.29（versionCode 78）｜**上一版**：v0.18.28（77）
**一句话**：聊天里的图片可点击全屏放大，图片圆角与气泡贴合。

## 改动
- `ui/ChatScreen.kt` 的 `ImageBubble`：
  - 图片加 `clip(RoundedCornerShape(12.dp))`——圆角与聊天气泡一致，点击涟漪/阴影不再露出方角。
  - 图片加 `clickable` → 点开全屏 Dialog：黑色半透明遮罩 + 图片铺满宽度（`ContentScale.Fit` 保持比例）。
  - 「管头又管尾」：点图片、点遮罩、点返回键都能关闭（`dismissOnBackPress` / `dismissOnClickOutside`）。
- 缓存仍是进程级 `ChatImageCache`，放大复用同一张已解码位图，不重复下载。

## 验证
真机荣耀 X10（tester 账号，P00 私聊）：bot 发的 OOTD 卡片圆角贴合气泡 ✓；点图片全屏放大 ✓；点遮罩关闭回到聊天 ✓；0 崩溃。

## 获取
<https://github.com/Lishengadsw/daisha-wahia/releases/tag/v0.18.29>
