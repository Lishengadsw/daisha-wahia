# 黛莎·瓦希娅（Daisha Wahia）

一款独立的 AI 角色聊天 Android 客户端。名字取自知名国产模型 + 开发者的首字母。

这里不是「一个 AI 切换人格」，而是**多个独立的人格同时存在**：每个人格就是一个真实存在的「人」，有自己的身份、账号、会话和记忆，彼此不知道对方的真实身份。

> **当前开发分支：`matrix-v2`（Matrix 重构版，开发中）**
> 稳定可用版仍在 `main` 分支，标签 `v0.8.0`。

---

## 两条技术路线

| | `main`（v0.8.0，归档维护） | `matrix-v2`（当前开发） |
| --- | --- | --- |
| 协议 | 私有 WebChat HTTP API | **Matrix**（开放协议） |
| 群聊 | 客户端编排的「剧场」，服务端看到的是多个私聊 | **真实 Matrix 房间**，成员、历史、@ 原生共享 |
| 群插件 | 不触发 `GroupMessage` | AstrBot 识别为 `GroupMessage`，群插件可用 |
| 账号 | 本地 Profile + 共用一把 API Key | 每个身份一个 Matrix 账号，App 只持有用户自己的令牌 |
| 数据归属 | AstrBot 所在机器 | homeserver + AstrBot，全部在自有服务器 |
| 网络 | 直连局域网地址 | 内置 EasyTier 虚拟局域网 |

`main` 分支保留完整历史与全部 Release，可随时回滚。

---

## 架构（matrix-v2）

```
Android App（本仓库）
 ├─ Matrix 客户端（matrix-android-sdk2）
 ├─ EasyTier 内嵌（VpnService + JNI）
 └─ 注册 / 登录 / 会话 / 聊天 / 设置
        │  EasyTier 私有网络 / TLS
        ▼
自建 homeserver（Conduit）
        │
        ▼
AstrBot + Matrix 适配器（每个人格一个账号）
        │
        ▼
LLM / LivingMemory / 群插件
```

- **App 不直连 AstrBot**，也不持有任何 bot 的凭据。
- 人格是 homeserver 上的真实账号，由服务端创建；App 只看到「房间成员」。
- 群聊是 Matrix 原生房间，不是客户端伪造的时间线。
- 撤回、编辑重发走 Matrix `m.room.redaction`，bot 能感知。

---

## 功能状态（matrix-v2）

| 模块 | 状态 |
| --- | --- |
| Matrix 登录 / 会话恢复 | ✅ 已跑通 |
| 房间列表 / 最后消息预览 | ✅ 已跑通 |
| 聊天时间线 / 历史分页 | ✅ 已跑通 |
| 文本发送 / 接收 | ✅ 已跑通 |
| 图片选择 → 压缩 → 上传 → 发送 | ✅ 已接入 |
| 撤回 / 撤回并重写 | ✅ 已接入 |
| 注册（邀请码） | ✅ 已接入 |
| 手动建群 | ✅ 已接入 |
| EasyTier 内嵌（VpnService） | ✅ 已联调（虚拟 IP + 隧道内 HTTPS 收发） |
| 多账号切换 | ⏳ 待做 |
| 表情面板 / 颜文字 / 自定义表情 | ⏳ 待做 |
| 聊天背景 | ⏳ 待做 |
| 语音消息 | ⏸ 暂缓 |

---

## 角色形象

App 形象「黛莎·瓦希娅」采用用户提供的 P00 立绘与头像：浅棕长发、金瞳、白色连衣裙。素材源文件在 `assets/daisha-wahia/`：

- `final/daisha-full-white.png`：全身立绘
- `final/daisha-avatar.png`：应用内头像，同时用于程序图标
- `wallpapers/`：8 张人格立绘开屏壁纸，启动时随机一张

---

## 技术栈

| 层 | 选型 |
| --- | --- |
| 语言 | Kotlin 2.0.20 |
| UI | Jetpack Compose + Material 3（奶油色主题） |
| 协议 | Matrix Client-Server API（`matrix-android-sdk2` 1.6.10） |
| 网络加速 | EasyTier（`libeasytier_android_jni.so`，arm64-v8a） |
| 存储 | Room + EncryptedSharedPreferences |
| 构建 | Gradle 8.9 + AGP 8.6.1 |
| SDK | compileSdk 35，minSdk 24 |

### EasyTier 网络参数

默认网络名、密钥、初始节点、代理网段从 `local.properties` 注入（该文件已被 `.gitignore` 忽略），
在仓库里不出现网络密钥。留空则用户在 App 内手动填写。

```properties
easytier.network=daishaapp
easytier.secret=...
easytier.peers=tcp://<node>:12010,udp://<node>:12010
easytier.proxy=10.200.200.0/24
```

### EasyTier 原生库

`app/src/main/jniLibs/arm64-v8a/libeasytier_android_jni.so` 来自社区构建的 EasyTier Android 封装（v1.0.8，自包含，仅依赖 libc / libdl / liblog / libm）。
Kotlin 封装位于 `app/src/main/java/com/easytier/jni/`，接口对应 EasyTier 官方 `easytier-contrib/easytier-android-jni`。

> 原生库目前仅提供 arm64-v8a。armeabi-v7a / x86_64 需要自行交叉编译。

---

## 构建与安装

本机无需 Android Studio，命令行即可：

```bash
# 需先安装 Android SDK 到 D:/Android/Sdk（或自行修改 local.properties）
sh setup-sdk.sh          # 首次安装 SDK 时才需要
sh build-apk.sh          # 产出 app/build/outputs/apk/debug/app-debug.apk
sh install-apk.sh        # adb 安装到已连接手机
```

也可以在 Android Studio 中打开工程同步 Gradle 后运行。

### 首次启动

1. 同意系统的 VPN 授权（EasyTier 需要）；
2. 在设置页确认网络名称 / 密码 / 初始节点；
3. 用邀请码注册，或直接登录已有账号；
4. 进入房间列表开始聊天。

---

## 发布与回滚

- 每次较大版本改动都会同步到 GitHub，并用 `sh release.sh vX.Y.Z` 创建新 Release。
- **旧版 Release 与 APK 附件一律保留**，不删除、不覆盖；回滚时从 Releases 页面下载对应版本安装即可。
- `v0.8.0` 起附件命名为 `daisha-wahia.apk`，更早版本为 `app-debug.apk`。

---

## 已知限制

- 目前只支持 Android（arm64-v8a）；iOS 与桌面端不在当前排期。
- 内部团队使用，不做应用商店上架。
- homeserver 与人格账号由独立的服务端方案维护，不在本仓库。
- Matrix 用户 ID 绑定服务器名（server name），更换域名无法无损迁移。
- 语音消息暂缓；语音/视频通话不在范围内。

---

<details>
<summary>历史版本（main 分支，v0.1.0 – v0.8.0）</summary>

### v0.8.0

- 修正人格绑定为 `session_service_config`；昵称透传、绑定失败拦截、注册表自动补齐。
- 设置页底部显示版本号；开屏壁纸采样解码、页面生命周期感知收集。

### v0.7.1

- 8 张开屏壁纸提升至 2048×3072；随机选择与 3 秒过渡不变。

### v0.7.0

- 视频开屏改为 8 张人格立绘随机壁纸，3 秒淡入淡出过渡，主页预加载避免硬切。

### v0.6.0

- 换成用户提供的 P00 黛莎头像与立绘；图标与头像同步更新。
- 全家福提升分辨率并生成 5 秒开屏动画（已在 v0.7.0 移除）。

### v0.5.0

- 人格注册表：按 P00/P01/I01 等稳定编号管理角色类型、档案权限与固定身份；「我」页可维护注册项，新会话按类型分组选择。

### v0.4.0

- 全新黛莎形象：身份列表与「我」页面接入头像，新增关于卡片，桌面图标与主题色同步更新。

### v0.3.0

- 角色列表：每个角色拥有固定头像配色、人格名称和独立会话。
- 静态人格绑定：创建角色时写入 AstrBot 会话规则，不发任何聊天命令。
- 私聊：SSE 流式逐字显示，可停止生成，本地保存历史。
- 群聊：多角色依次回复，注入最近群聊记录作为上下文。
- 本地身份（Profile）切换，适配多设备不同账号。

### v0.1.0 – v0.2.0

- Kotlin + Jetpack Compose 工程骨架；Room 存储；SSE 流式对话；多会话与人格绑定雏形。
- 曾尝试用 `/切换人格` 命令切换人格，因 AstrBot HTTP API 无 persona 参数而废弃。

</details>

---

本项目为个人自用工具，按「能跑通、易改、可验证」优先。
