# 黛莎·瓦希娅 v0.7.1

高清壁纸开屏版。

## 本次发布内容

- 8 张开屏壁纸从 1024×1536 提升到 2048×3072，细节更清晰，人物与配色不变。
- 保留 v0.7.0 的随机选择、3 秒淡入淡出与轻微缩放过渡。
- 保留人格注册表与全部聊天能力。
- API Key 需 `chat` + `data` 两个 scope；管理员 ID 另需 `chat:admin`。
- 旧版 Release 与 APK 附件继续保留，可随时回滚到 v0.7.0 / v0.6.0 / v0.5.0 / v0.4.0 / v0.3.0。

## 构建产物

- `app-debug.apk`：debug 签名，可直接安装到 Android 手机。
- 构建命令：`sh build-apk.sh`

## 已知限制

- 群聊为客户端编排，不是 AstrBot 真群。
- 图片上传 UI 尚未接入。
- 开发阶段 Room 使用 destructive migration，结构变更会清空本地数据。

完整说明见 `README.md`，版本历史见 `CHANGELOG.md`。
