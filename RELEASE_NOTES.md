# 黛莎·瓦希娅 v0.18.17

人格立绘背景：把 10 个人格的立绘/头像内置进 APP，聊天页按对话人格自动匹配立绘铺满。

## 功能
- **人格立绘背景**：进入某人格的私聊，自动用 TA 的立绘作背景（原图铺满，不淡化）。
  - 覆盖 P00/P01/P03/P04/P05/P06/P08/P09/I01/I02 共 10 个人格
  - 群聊 / 无法识别人格时用「瓦希娅一家」全家福兜底
  - 仍可在「背景」里手动选预设或相册图覆盖（手动设置优先）
- **人格头像更新**：10 个人格头像换成新版（更清晰的 WebP）。
- 立绘 21 张（10 立绘 + 10 头像 + 全家福）转 WebP，28.4MB → 1.4MB，APK 体积几乎不变。

## 实现
- `ui/PersonaBackdrop.kt`：`@p00:...` → `p00` → `R.drawable.bg_p00` 映射 + 采样解码 + centerCrop 铺满（防 OOM）。
- `BackgroundDescriptor` 新增 `Persona(code)` 类型（`persona:auto` = 自动按对方 userId）。
- `ChatBackgroundStore` 默认背景改为 `persona:auto`；旧用户的 preset/uri 手动设置不受影响。

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
