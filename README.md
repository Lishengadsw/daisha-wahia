# 黛莎·瓦希娅（Daisha Wahia）

独立的 AI 角色聊天 Android 客户端。多个人格以**真实 Matrix 账号**共存——每个人格都有自己的身份、账号和记忆，彼此不知道对方的真实身份。

> 当前版本：**v0.18.21** · [最新 Release](https://github.com/Lishengadsw/daisha-wahia/releases/latest) · [更新日志](CHANGELOG.md)
> 平台：Android / arm64-v8a
> 用途：内部团队使用，不上架应用商店

**最近更新（v0.18.9 → v0.18.21）**：点击高亮贴合圆角（卡片 / 列表行 / 对话框选项 / emoji / 返回按钮）、设置页 Homeserver 行不换行、**高刷新率屏幕适配（60–165Hz，自动 + 手动）**、同 peer 多个重复会话去重与空房自动清理、群邀请只在邀请卡显示（不再重复进群列表）、timeline paginate 崩溃修复、底层代码审查重构（已读 `ChatReadState` / 可见性 `RoomVisibility`）、**人格立绘背景**（10 个人格立绘内置，按对话人格自动铺满）。详见 [RELEASE_NOTES.md](RELEASE_NOTES.md)。

---

## 设计原则

- **人格即账号**。人格不是 App 里的"角色卡"，而是 homeserver 上真实存在的 Matrix 用户。换设备登录同一账号，记忆仍然延续。
- **App 不持有 bot 凭据**，也不直连 AstrBot。所有人格逻辑在服务端。
- **聊天数据留在本地服务器**，云端注册站只存邀请码、账号与好友关系，不存聊天内容。
- **"互不知情"的含义**：不知道彼此的私事和真实身份，不是看不到对方发的消息。消息层共享、记忆层隔离、身份层隔离。

---

## 架构

```
App（本仓库）
 ├─ Matrix 客户端（matrix-android-sdk2 1.6.10）
 ├─ EasyTier 内嵌（VpnService + JNI，启动自动连网）
 ├─ 注册站客户端（邀请码注册、好友系统）
 └─ UI：会话 / 聊天 / 联系人 / 群聊 / 表情 / 背景 / 多账号 / 设置
        │  EasyTier 私有网络 + TLS
        ▼
Conduit homeserver（本地服务器）
        │
        ▼
AstrBot + Matrix 适配器（人格账号与群插件）
        │
        ▼
LLM / LivingMemory / 群插件
```

---

## 功能状态

### 已实现

| 模块 | 说明 |
| --- | --- |
| 登录 / 注册 / 会话恢复 | Matrix 登录，邀请码注册，多账号切换 |
| 消息 | 文本、图片（先选后发、多选、缩略图可删）、撤回、撤回重写、**已读回执显示** |
| 会话列表 | 长按置顶 / 免打扰 / 退出，未读角标（进入会话即已读），下拉刷新；**同 peer 多个 direct 房只显一个、空重复房自动清理** |
| 联系人 | 只认服务端好友，分「我的好友」「最近会话」两组；点头像进**资料页** |
| 会话信息 | **私聊**：对方资料 + 删除会话（本地隐藏，不通知对方）；**群聊**：成员 / 邀请 / 改名 / 退出 |
| 联系人资料页 | 大头像、昵称、Matrix 账号、关系、发消息、移除好友（仿 QQ 二级页） |
| 群聊 | 手动建群、群列表、长按退出、下拉刷新；群/私聊以 `m.room.name` 判定 |
| 表情 | Emoji 分组、颜文字、最近使用、**自定义表情图片**、长按放大预览 |
| 外观 | 主题三态（浅色 / 深色 / 跟随系统）、聊天字体三档、液态玻璃气泡、**屏幕刷新率（自动 / 手动，适配 60–165Hz）** |
| 聊天背景 | 预设 / 相册 / 纯色，全局或单会话 |
| 头像 | 取自 Matrix 用户资料，支持本地覆盖 |
| 设置 | 账号、网络、服务器、聊天、外观、存储、人格、关于；改密码、缓存明细、日志导出、自动下载开关 |
| 性能 | 图片/头像**进程级 LRU 缓存**（滚动不重复解码）、图片采样解码（防 OOM）、消息列表 `contentType`、回调 lambda 缓存、回前台自动恢复同步 |
| 过渡 | Tab 切换淡入 + 横向位移；**聊天页从右侧滑入 / 返回滑出** |

### 未实现

| 模块 | 原因 |
| --- | --- |
| 设备管理 | Matrix 删除设备需交互式认证（UIA）流程 |
| 在线表情包 | 依赖服务端 `meme_manager` 只读接口 |
| 语音消息 | 录制 / 编码 / 上传链路较长，暂缓 |
| 群聊 @ 提及 | 需验证 `m.mentions` 在 AstrBot 侧的处理 |
| 联系人 = 人格列表 | 需服务端为每个人格建 Matrix 账号（P0 人格系统） |

---

## 下一步 · 人格系统（P0，进行中）

**人格即账号**的落地顺序：

1. **AstrBot 侧建人格**（人工）：按人格 Prompt 设定写 `persona`（prompt + 预设对话）—— 先建 2 个（P00 黛莎 / P01 薇拉）验证，再铺 10 个
2. **homeserver 建账号**：每个人格对应一个独立 Matrix 账号
3. **绑定**：AstrBot 的 Matrix 适配器把「账号 → 人格」绑起来
4. **验证**：2 个 bot + 1 个房间，确认各人格不串（消息层共享、记忆层隔离、身份层隔离）
5. **App 侧**：联系人中的「人格列表」入口（当前未开始）

通过标准：群里叫某人格的名字，由对应账号回应；各人格的 LivingMemory 互不可见。

---

## 技术栈

| 层 | 选型 |
| --- | --- |
| 语言 | Kotlin 2.0.20 |
| UI | Jetpack Compose + Material 3（奶油 / 暖暗双主题） |
| Matrix | `matrix-android-sdk2` 1.6.10（JitPack） |
| VPN | EasyTier `libeasytier_android_jni.so`（arm64-v8a） |
| 存储 | Room + SharedPreferences（凭据走 EncryptedSharedPreferences） |
| 构建 | Gradle 8.9 / AGP 8.6.1 / SDK 35 / minSdk 24 |

**EasyTier 参数**（网络名、密钥、节点、代理网段）从 `local.properties` 注入 BuildConfig，该文件已 gitignore，**密钥不进仓库**。留空可在 App 内手动填写。

原生库取自社区 EasyTier Android 构建（v1.0.8 自包含版）。仓库源码目录里那份 520KB 的 `.so` 缺 `libeasytier_ffi.so`，不可用。**仅 arm64-v8a**。

---

## 构建与安装

```bash
sh build-apk.sh      # 产出 app/build/outputs/apk/debug/app-debug.apk
sh install-apk.sh    # adb 安装到已连接设备
```

首次启动：同意 VPN 授权 → 自动连入黛莎网络 → 邀请码注册或登录 → 进入会话列表。

---

## 开发约定

这些是踩过坑总结出来的，改动相关代码前请先读：

1. **显示数据一律来自 SDK 的 LiveData / Flow**。做法是让数据源正确（如调用 `markAsRead`、清理本地残留房间），**不要**在 UI 层加本地过滤状态去"假装修好"——那种修复重启即失效。
2. **只有用户偏好**（置顶 / 免打扰 / 主动退出）才用本地存储 + 版本号触发重算。
3. **新增"删除 / 退出 / 状态显示"功能时必须同时确认**：
   - 所有展示该数据的页面都生效（消息页与群聊页都有房间）；
   - 操作后 UI 立即刷新；
   - 重启后不复发（验证方式：连续重启 3 次）。
4. **群聊判定以 `RoomSummary.name` 为准**（即 `m.room.name` 事件）。不要用 `joinedMembersCount` / `otherMemberIds`：SDK 默认懒加载成员，3 人群可能只同步到 2 人。
5. **联系人只认服务端好友关系**，不要把本地双人房混进联系人列表。
6. **VpnService 必须 `addAllowedApplication(packageName)`**。Android 7 默认让 VPN 应用自身流量绕过隧道，不加会导致 App 内请求到不了 homeserver（表现为消息不同步，而 shell ping 正常）。

---

## 已知限制

- 仅 Android / arm64-v8a，32 位机型无法运行（原生库无 armeabi-v7a）。
- homeserver、注册站、AstrBot 人格由独立服务端维护，不在本仓库。
- Matrix 用户 ID 绑定 server name，更换域名无法无损迁移。
- 旧设备（Android 10 及以下）没有系统照片选择器。图片选择**优先 `ACTION_PICK`**（华为/荣耀图库只注册它，不响应 `GET_CONTENT`），枚举不到图库才回退 `GET_CONTENT`。

---

## 发布与回滚

```bash
sh release.sh vX.Y.Z   # 编译、提交、打 tag、推送、创建 Release 并上传 APK
```

- **旧 Release 与 APK 一律保留**，回滚 = 下载旧版 APK 安装。
- 版本号规则（开发阶段）：`v0.xx.xx`，小修改末位 +1，大修改中间位 +1 且末位归零。
- 仓库只保留功能源码与资源文件，不含任何账号密码或测试用户信息。
