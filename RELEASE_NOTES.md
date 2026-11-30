# 黛莎·瓦希娅 v0.8.0

服务端适配版。

## 本次发布内容

- 修正会话人格绑定：改用 `session_service_config`，规则值 `{"persona_id": "<人格名>"}`，解决服务端「不支持的规则键」导致的全部绑定失败。
- 聊天请求透传 `sender_nickname`，服务端支持后角色会叫昵称而非 username。
- 绑定失败拦截：私聊不再静默发送，恢复输入并提示；群聊跳过失败成员并显示原因。
- 注册表按 P00/P01/P03/P04/P05/P06/P08/P09/I01/I02 自动补齐。
- 设置页最底部显示当前版本号。
- 性能：开屏壁纸采样解码、主要页面生命周期感知收集。
- 保留 v0.7.1 的高清随机壁纸开屏与全部聊天能力。
- 仍需服务端完成：建 10 条人格、创建带 `chat` + `data` 的 API Key。
- 旧版 Release 与 APK 附件继续保留，可随时回滚。

## 构建产物

- `daisha-wahia.apk`：debug 签名，可直接安装到 Android 手机（v0.8.0 起改名，更早版本仍为 `app-debug.apk`）。
- 构建命令：`sh build-apk.sh`

## 已知限制

- 群聊为客户端编排，不是 AstrBot 真群。
- 图片上传 UI 尚未接入。
- 开发阶段 Room 使用 destructive migration，结构变更会清空本地数据。

完整说明见 `README.md`，版本历史见 `CHANGELOG.md`。
