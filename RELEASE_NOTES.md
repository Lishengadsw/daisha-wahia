# 黛莎·瓦希娅 v0.15.0

联系人资料页 + 图片选择器直连图库 + README 重写。

## 联系人资料页（仿 QQ 二级页）
- 点击联系人不直接进聊天，而是进入资料页：
  大头像 / 昵称 / Matrix 账号 / 「发消息」主按钮 / 资料卡（昵称、账号、关系）/ 「移除好友」。
- 「移除好友」走服务端好友 API，弹二次确认，移除后返回联系人列表。
- 按钮配色统一为焦糖色（此前是 Material 默认紫色）。

## 图片选择器
- **修复**：在 Android 10 及以下设备（ZUK Z2 / 荣耀 10 Lite）点"图片"会打开文件管理器。
  原因是 AndroidX 的 `PickVisualMedia` 在旧设备回退到 `ACTION_OPEN_DOCUMENT`。
- 改为自定义 `PickImagesContract`：`ACTION_GET_CONTENT` + 智能挑选图库应用
  （包名/类名含 gallery、photo、album、picker，且排除文件管理器），
  找到就用显式 Intent 直接打开；找不到才回退系统选择器。
- 实测 ZUK 直接进入小米图库 `PickGalleryActivity`，不再出现"打开方式"或文件管理器。
- 头像、聊天背景、自定义表情的选图也统一走同一套逻辑。

## 文档
- README 重写：设计原则、功能状态（已实现 / 未实现及原因）、开发约定（6 条踩坑总结）、已知限制。

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
