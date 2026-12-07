# 黛莎·瓦希娅（Daisha Wahia）

独立的 AI 角色聊天 Android 客户端。多个独立人格以真实 Matrix 账号共存——每个人格都是「真实存在的人」，有自己的身份、账号和记忆，彼此不知道对方的真实身份。

> 当前版本：**v0.14.0**（Matrix 重构后持续迭代）。仅 Android / arm64-v8a，内部团队使用，不上架应用商店。

---

## 架构

```
App（本仓库）
 ├─ Matrix 客户端（matrix-android-sdk2 1.6.10）
 ├─ EasyTier 内嵌（VpnService + JNI，自动连网）
 ├─ 注册站客户端（邀请码注册、好友系统）
 └─ 会话 / 聊天 / 表情 / 背景 / 多账号 / 设置
        │  EasyTier 私有网络（daishaapp）+ TLS
        ▼
Conduit homeserver（本地服务器）
        │
        ▼
AstrBot + Matrix 适配器（人格账号与群插件）
        │
        ▼
LLM / LivingMemory / 群插件
```

**App 不持有任何 bot 凭据**，也不直连 AstrBot。人格是 homeserver 上的真实账号，由服务端创建；群聊是 Matrix 原生房间。聊天数据留在本地服务器，云端注册站只存邀请码、账号和好友关系（不含聊天内容）。

---

## 功能状态

| 模块 | 状态 |
| --- | --- |
| Matrix 登录 / 会话恢复 / 邀请码注册 | ✅ |
| 会话列表 / 时间线 / 文本收发 | ✅ |
| 图片先选后发（多选、缩略图、可加文字一起发） | ✅ |
| 撤回 / 撤回重写（`m.room.redaction`） | ✅ |
| 会话长按置顶 / 免打扰 / 退出 | ✅ |
| 未读角标（进入会话即已读） | ✅ |
| 好友系统（双向请求、好友列表、最近会话分组） | ✅ |
| 手动建群 / 群聊列表 / 群聊长按退出 | ✅ |
| 群聊与私聊判定（以 `m.room.name` 为准） | ✅ |
| EasyTier 内嵌、启动自动连网 | ✅ |
| 多账号切换（QQ 式账号列表） | ✅ |
| 表情面板（Emoji 分组 + 颜文字 + 最近使用 + 长按放大） | ✅ |
| 自定义表情图片（本地存储、点击发送、长按删除） | ✅ |
| 聊天背景（预设 + 相册 + 纯色，全局/单会话） | ✅ |
| 动态液态玻璃气泡（按背景采样） | ✅ |
| 头像（取自 Matrix 用户资料，可本地覆盖） | ✅ |
| 设置中心（账号 / 网络 / 服务器 / 聊天 / 外观 / 存储 / 人格 / 关于） | ✅ |
| 主题三态（浅色 / 深色 / 跟随系统） | ✅ |
| 聊天字体大小（小 / 标准 / 大） | ✅ |
| 修改密码 / 缓存分类统计 / 自动下载开关 / 检查更新 | ✅ |
| 运行日志导出 | ✅ |
| 设备管理（需交互式认证，暂缓） | 🔲 未做 |
| 语音消息 | ⏸ 暂缓 |
| 在线表情包（AstrBot meme_manager 资源广场） | 🔲 待服务端配合 |
| 联系人 = 人格列表（10 个人格账号） | 🔲 待服务端建号 |

---

## 技术栈

| 层 | 选型 |
| --- | --- |
| Kotlin | 2.0.20 |
| UI | Jetpack Compose + Material 3（奶油主题） |
| Matrix | `matrix-android-sdk2` 1.6.10（JitPack） |
| VPN | EasyTier `libeasytier_android_jni.so`（arm64-v8a） |
| 存储 | Room + EncryptedSharedPreferences |
| 构建 | Gradle 8.9 / AGP 8.6.1 / SDK 35，minSdk 24 |

**EasyTier 网络参数**（网络名、密钥、节点、代理网段）从 `local.properties` 注入 BuildConfig，该文件已被 `.gitignore` 忽略，**密钥不进仓库**。留空则在 App 内手动填写。

原生库来自社区 EasyTier Android 构建（v1.0.8 自包含版）。源码目录里那份 520KB 的 `.so` 缺 `libeasytier_ffi.so`，不可用。**只支持 arm64-v8a**。

---

## 构建与安装

```bash
sh build-apk.sh       # 产出 app/build/outputs/apk/debug/app-debug.apk
sh install-apk.sh     # adb 安装到已连接手机
```

首次启动：同意 VPN 授权 → 自动连入黛莎网络 → 邀请码注册或登录 → 进入会话列表。

---

## 发布与回滚

- 通过 `sh release.sh vX.Y.Z` 发版；**旧 Release 与 APK 一律保留**，可随时回滚。
- 版本号规则：开发阶段 `v0.xx.xx`，小修改末位 +1，大修改中间位 +1 且末位归零。
- 仓库只保留功能源码与资源文件，不含任何账号密码或测试用户信息。

---

## 已知限制

- 仅 Android / arm64-v8a；32 位机型无法运行（EasyTier 原生库无 armeabi-v7a 版本）。
- homeserver、注册站、AstrBot 人格由独立服务端方案维护，不在本仓库（见 `docs/matrix/`）。
- Matrix 用户 ID 绑定 server name，更换域名无法无损迁移。
- 表情面板当前为本地 Emoji + 颜文字；在线表情包需服务端暴露只读接口。
- **Android 7 及以下**：系统默认让 VPN 应用自身流量绕过隧道。本 App 已在 VpnService 中
  显式 `addAllowedApplication(packageName)` 纳入自身，否则 App 内请求到不了 homeserver
  （表现为消息不同步、状态不刷新，而 shell 层 ping 正常）。修改 EasyTier 接入代码时勿删除这一行。
- 群聊/私聊判定以 `RoomSummary.name`（即 `m.room.name` 事件）为准，不依赖成员数：
  SDK 默认懒加载成员，3 人群可能只同步到 2 人，按成员数判断会误判。

---

## 开发约定（重要）

- **显示数据一律来自 SDK LiveData / Flow**，做法是让数据源正确（如调用 `markAsRead`、
  清理本地残留房间），**不要**在 UI 层加本地过滤状态去"假装修好"——那种修复重启即失效。
- 只有用户偏好（置顶 / 免打扰 / 主动退出）才用本地存储 + 版本号触发重算。
- 新增任何"删除 / 退出 / 状态显示"功能时，必须同时确认三件事：
  ① 所有展示该数据的页面都生效（如消息页与群聊页都有房间）；
  ② 操作后 UI 立即刷新；
  ③ 重启后不复发（验证方式：连续重启 3 次）。
