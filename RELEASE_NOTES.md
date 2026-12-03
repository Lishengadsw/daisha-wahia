# 黛莎·瓦希娅 v0.9.0

Matrix 重构版。整体协议从私有 WebChat HTTP 切换到开放的 Matrix，群聊变成真实房间。

## 本次发布内容

### 架构

- 全量转向 Matrix：App 使用 `matrix-android-sdk2` 作为客户端，不再直连 AstrBot WebChat。
- 人格是 homeserver 上的真实账号，由服务端创建；App 只持有用户自己的令牌，不下发任何 bot 凭据。
- 群聊是 Matrix 原生房间：成员列表、共享历史、@、撤回都是平台级事件，AstrBot 侧识别为 `GroupMessage`。
- 登录 / 会话恢复 / 房间列表 / 时间线 / 文本收发 已跑通。

### 新增能力

- **四栏结构**：消息、人格、群聊、我的。
- **手动建群**：不预生成房间，在「群聊」里填群名、逐行填要邀请的 user id 即可创建。
- **图片消息**：选图 → 压缩上传 → 以 `m.image` 发送；收到图片时按需下载并采样解码显示。
- **撤回与撤回重写**：长按自己的消息可「撤回」或「撤回并重写」；撤回走 `m.room.redaction`，重写是撤回后发一条新消息，bot 会按新内容回复，旧内容不再进入上下文。
- **邀请码注册**：App 内直接填邀请码注册，一人一码、一次性；注册成功后自动用同一组凭据登录。
- **EasyTier 内嵌**：内置 `libeasytier_android_jni.so`（arm64-v8a）与 `VpnService`，App 内可配置网络名称、密码、初始节点、代理网段，直接建立虚拟局域网，不需要另装 EasyTier。
- **奶油色主题**：背景、卡片、气泡统一为暖色系，聊天背景不透明，保证文字可读。

### 说明

- `daishaapp` 网络与 homeserver 由服务端方案维护，App 只负责连接。
- EasyTier 目前只打包 arm64-v8a；其他 ABI 需要自行交叉编译。
- 一个 Android 设备同时只能有一个 `VpnService`，与系统里的 EasyTier 互斥，连接时会提示接管。

## 构建产物

- `daisha-wahia.apk`：debug 签名，可直接安装（arm64-v8a）。
- 构建命令：`sh build-apk.sh`

## 已知限制

- 语音消息暂缓；语音/视频通话不在范围内。
- 多账号切换、表情面板、聊天背景仍在排期。
- Matrix 用户 ID 绑定 server name，更换域名无法无损迁移。
- 旧版 Release 与 APK 一律保留，可随时回滚到 v0.8.0（`main` 历史与 tag 完整）。

完整说明见 `README.md`，版本历史见 `CHANGELOG.md`。
