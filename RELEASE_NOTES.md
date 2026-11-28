# 黛莎·瓦希娅 v0.5.0

人格注册表版。

## 本次发布内容

- 新增人格注册表：稳定编号、类型（主人格/副人格/独立人格）、AstrBot 人格 ID、固定身份、档案权限、失控开关、群白名单等字段。
- 「我」页可新增/编辑/删除注册项；首次刷新人格会自动登记 P00 黛莎。
- 新建会话按人格类型分组展示注册角色，创建时写入编号与固定 username/session。
- Room 数据库升到 v4；本次升级会清空本地数据（升级前手机无身份数据）。
- 保留 v0.4.0 的黛莎形象与全部聊天能力，以及 v0.3.0 的静态人格绑定、流式私聊、群聊剧场、多身份 Profile。
- API Key 需 `chat` + `data` 两个 scope；管理员 ID 另需 `chat:admin`。
- 旧版 Release 与 APK 附件继续保留，可随时回滚到 v0.4.0 或 v0.3.0。

## 构建产物

- `app-debug.apk`：debug 签名，可直接安装到 Android 手机。
- 构建命令：`sh build-apk.sh`

## 已知限制

- 群聊为客户端编排，不是 AstrBot 真群。
- 图片上传 UI 尚未接入。
- 开发阶段 Room 使用 destructive migration，结构变更会清空本地数据。

完整说明见 `README.md`，版本历史见 `CHANGELOG.md`。
