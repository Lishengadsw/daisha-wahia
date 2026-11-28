# 黛莎·瓦希娅 v0.3.0

静态人格绑定版。

## 本次发布内容

- 项目名称与应用显示名改为「黛莎·瓦希娅」。
- 删除人格切换命令层；角色创建时通过 AstrBot `POST /api/v1/sessions/rules` 静态绑定人格。
- 每个角色使用固定 `username` + 固定 `session_id`，人格互不知情、上下文与记忆隔离。
- 顶部显示绑定状态（角色已就位 / 未绑定）；设置页可一键重新绑定全部角色。
- 保留 SSE 流式私聊、客户端编排群聊、多身份 Profile、本地历史。
- API Key 需 `chat` + `data` 两个 scope；管理员 ID 另需 `chat:admin`。

## 构建产物

- `app-debug.apk`：debug 签名，可直接安装到 Android 手机。
- 构建命令：`sh build-apk.sh`

## 已知限制

- 群聊为客户端编排，不是 AstrBot 真群。
- 图片上传 UI 尚未接入。
- 开发阶段 Room 使用 destructive migration，结构变更会清空本地数据。

完整说明见 `README.md`，版本历史见 `CHANGELOG.md`。
