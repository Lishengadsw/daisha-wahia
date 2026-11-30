# 黛莎·瓦希娅（Daisha Wahia）

一款独立的 AI 角色聊天 Android 客户端，后端接入自建的 [AstrBot](https://github.com/AstrBotDevs/AstrBot)。

名字取自知名国产模型+开发者的首字母。这里不是“一个 AI 切换人格”，而是**多个独立的人格同时存在**。每个人格就是一个独立的“人”，有自己的身份、会话、上下文和记忆，彼此不知道对方的存在。App 里点选某个角色，就是走过去跟那个人说话。

> 当前版本：**v0.8.0**（服务端适配版）

---

## 这是什么

- **不是** QQ / 微信式的通用 IM，也不需要好友系统和消息中转服务。
- **是** 一个直连 AstrBot HTTP API 的聊天壳：AstrBot 负责 AI 与记忆，App 负责角色呈现、会话管理、流式显示和本地存储。
- **群聊** 是客户端编排的“剧场”：一条消息按群成员角色分别调用 AstrBot，再把回复以不同头像和名字展示在同一条时间线上。
- **多设备/多身份** 通过本地 Profile 实现：一个 Profile 对应一个 AstrBot WebChat `username`，共用同一把 API Key。

## 角色形象

App 的形象「黛莎·瓦希娅」采用用户提供的 P00 立绘与头像：浅棕长发、金瞳、白色连衣裙。素材源文件在 `assets/daisha-wahia/`：

- `final/daisha-full-white.png`：全身立绘
- `final/daisha-avatar.png`：应用内头像，同时用于程序图标（已切成各密度 mipmap 与自适应图标）
- `wallpapers/`：8 张人格立绘开屏壁纸（工程内为 `res/drawable-nodpi/splash_*.jpg`），启动时随机一张

## 核心机制：人格分裂

1. 一个角色 = 一个会话 = 一个固定的 `username` + 一个固定的 `session_id`。
2. 建角色时，App 通过 `POST /api/v1/sessions/rules` 把人格写入该会话的 `agent.config.persona.persona_id`，**一次绑定，之后不再变化**。
3. 因此不存在“切换人格”这个动作；想跟另一个人聊，就点另一个角色。
4. 角色之间的短期上下文与长期记忆，在服务端天然按不同 username / 会话隔离。

> 注意：`PATCH /api/v1/conversations/{id}` 的 `persona_id` 只改记录字段，不影响运行时人格，本项目不使用它。

## 功能

### v0.8.0（当前版本）

- 修正人格绑定为 `session_service_config`；昵称透传、绑定失败拦截、注册表自动补齐。
- 设置页底部显示版本号；开屏壁纸采样解码、页面生命周期感知收集。
- 保留 v0.7.1 的高清壁纸开屏与全部聊天能力。

### v0.7.1

- 8 张开屏壁纸提升至 2048×3072，细节更清晰；随机选择与 3 秒过渡不变。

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
- 绑定状态提示：顶部显示“角色已就位 / 未绑定”，失败时提示补全 `data` 权限。
- 重新绑定全部角色：更换 API Key 或补权限后批量修复。
- 私聊：SSE 流式逐字显示，可停止生成，本地保存历史。
- 群聊：多角色依次回复，注入最近群聊记录作为上下文。
- 本地身份（Profile）切换，适配多设备不同账号。
- 连接设置：服务器地址、API Key 加密存储、连通性测试。
- 应用显示名改为「黛莎·瓦希娅」。

### v0.2.0

- 曾尝试用 `/切换人格`、`/当前人格` 等命令切换人格，并做服务端回执校准。
- 因 AstrBot HTTP API 没有 persona 参数、且用户不再需要“切换”范式，此方案已废弃。

### v0.1.0

- Kotlin + Jetpack Compose 工程骨架；Room 存储；SSE 流式对话；多会话与人格绑定雏形。

## 技术栈

| 层 | 选型 |
| --- | --- |
| 语言 | Kotlin |
| UI | Jetpack Compose + Material 3 |
| 网络 | OkHttp（SSE 流式） |
| 存储 | Room（Profile / Persona / Group / Session / Message） |
| 安全 | EncryptedSharedPreferences 保存 API Key |
| 构建 | Gradle 8.9 + Android Gradle Plugin 8.6.1 |
| SDK | compileSdk 35，minSdk 24 |

## 准备 AstrBot

1. AstrBot 版本需 >= 4.18.0（提供 HTTP API）。
2. WebUI → 设置 → OpenAPI → 创建 API Key。
3. Key 需要以下 scope：
   - `chat`：调用 `/api/v1/chat` 对话；
   - `data`：调用 `/api/v1/sessions/rules` 写入人格绑定；
   - `chat:admin`：仅当 `username` 等于 AstrBot 管理员 ID 时需要（否则 403）。
4. App 默认服务地址为 EasyTier 内网 `http://10.144.144.4:6185`，可在设置页修改。
5. Android 端已放行局域网明文 HTTP；API Key 不要提交到公共仓库。

## 构建与安装

本机无需 Android Studio，命令行即可：

```bash
# 需先安装 Android SDK 到 D:/Android/Sdk（或自行修改 local.properties）
sh setup-sdk.sh          # 首次安装 SDK 时才需要
sh build-apk.sh          # 本地产出 app/build/outputs/apk/debug/app-debug.apk
# release.sh 上传时会复制并命名为 daisha-wahia.apk
sh install-apk.sh        # adb 安装到已连接手机
```

也可以在 Android Studio 中直接打开工程同步 Gradle 后运行。

## 发布与回滚

- 每次较大版本改动都会同步到 GitHub，并用 `sh release.sh vX.Y.Z` 创建新 Release。
- **旧版 Release 与 APK 附件一律保留**，不删除、不覆盖；需要回滚时，从 Releases 页面下载对应版本的 APK 安装即可（v0.8.0 起命名为 `daisha-wahia.apk`，更早版本仍为 `app-debug.apk`）。

## 已知限制

- 群聊是客户端编排，不是 AstrBot 真群；服务端看到的是多个独立私聊，没有真群的群默认人格/群记忆。
- v0.3.0 未实现图片上传 UI（接口层已预留 `POST /api/v1/file`）。
- 开发阶段数据库结构变动会重建本地数据（Room 使用 destructive migration）。
- 首版为自用设计，不包含注册登录、内容审核、推送后端等上线必需能力。

## 路线

- 角色自定义头像与颜色。
- 图片/附件上传界面接入。
- 可选：多设备真实互聊的消息中转服务（独立项目，不属于本 App 当前范围）。

---

本项目为个人自用工具，按“能跑通、易改、可验证”优先。
