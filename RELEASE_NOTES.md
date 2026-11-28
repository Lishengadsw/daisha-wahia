# 黛莎·瓦希娅 v0.4.0

黛莎形象版。

## 本次发布内容

- 全新角色形象：粉发猫耳、金瞳、洛丽塔裙、长白丝/黑丝、小皮鞋。
- 桌面图标换新：各密度 mipmap、圆形图标与自适应图标，均使用新形象。
- 应用内身份列表、「我」页面与「关于」卡片接入新头像，主题色改为奶粉色系。
- 保留 v0.3.0 的全部能力：静态人格绑定、SSE 流式私聊、客户端编排群聊、多身份 Profile、本地历史、绑定状态与一键重绑。
- API Key 需 `chat` + `data` 两个 scope；管理员 ID 另需 `chat:admin`。
- 旧版 Release 与 APK 附件继续保留，可随时回滚到 v0.3.0。

## 构建产物

- `app-debug.apk`：debug 签名，可直接安装到 Android 手机。
- 构建命令：`sh build-apk.sh`

## 已知限制

- 群聊为客户端编排，不是 AstrBot 真群。
- 图片上传 UI 尚未接入。
- 开发阶段 Room 使用 destructive migration，结构变更会清空本地数据。

完整说明见 `README.md`，版本历史见 `CHANGELOG.md`。
