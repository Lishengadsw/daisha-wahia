# 黛莎·瓦希娅 v0.18.28 更新说明

**版本**：v0.18.28（versionCode 77）｜**上一版**：v0.18.27（76）
**一句话**：修复切换账号后头像串成上一个账号、以及切换账号面板的头像与昵称不对。

## 一、根因（三处都在数据源头）

| 问题 | 原因 |
|---|---|
| 切换账号后头像还是阿藜的 | `AvatarStore.self()` 用全局唯一 key `self` 存自己头像，不区分账号 |
| 切换账号面板昵称不对（显示 `lanileigh`） | `SavedAccount.displayName` 从登录到保存都没写入过，一直是 null，面板回退显示用户 ID localpart |
| 切换账号面板头像不对（固定大写字母圆块） | 面板里写死 `Box` + 用户 ID 首字母，完全没走 `AvatarImage` / 头像配置 |

## 二、修复

- **头像配置按账号隔离**：`AvatarStore` 改为 `self_<userId>` 分 key，提供 `self(userId)` / `setSelf(userId, ...)` / `clearSelf(userId)` / `clearAccount(userId)`；升级时把旧全局 `self` 一次性迁移到当时登录的账号并删除旧 key。
- **昵称以服务端 profile 为权威源**：打开切换账号面板时按账号批量拉 `profileService().getDisplayName()`，与快照不同就写回 `AccountStore`（持久化），列表随即刷新；不依赖登录时的快照。
- **面板头像走统一入口**：改用 `AvatarImage` + 该账号自己的 descriptor，未设置时按昵称首字显示默认头像。
- **管头又管尾**：`MeTab` 的头像 `remember` key 同时含 `avatarVersion` 与 `session.myUserId`（选完即时刷新 + 切账号即时切换）；移除账号时一并清掉该账号头像配置，不留失效数据。

## 三、验证结果

真机荣耀 X10（两个账号：lanileigh → 阿藜、tester）：

| 检查项 | 结果 |
|---|---|
| 切换账号面板：阿藜 + 男头像、tester + 服务端真实昵称与头像 | 通过 |
| 切到 tester 后「我的」页不再显示阿藜的男头像 | 通过 |
| 切回阿藜恢复男头像 + 「阿藜」 | 通过 |
| 给 tester 设女头像后两账号互不干扰（面板两张图各归各） | 通过 |
| 头像配置持久化（两个 `self_*` key）、连续重启 3 次均保持 | 通过 |
| 崩溃 / FATAL 日志 | 0 |

## 四、改动文件

```
settings/AvatarStore.kt   按账号分 key + 旧版迁移 + 移除账号清理
ui/HomeShell.kt            头像读写带 userId；selfAvatar 的 remember key 加 myUserId
ui/MatrixRoot.kt           账号昵称从服务端刷新并写回；AccountSwitchSheet 头像走 AvatarImage；onRemove 清理
app/build.gradle.kts / README.md / CHANGELOG.md / RELEASE_NOTES.md
```

## 五、获取与回滚

- 下载：<https://github.com/Lishengadsw/daisha-wahia/releases/tag/v0.18.28>（`daisha-wahia.apk`）
- 安装：`adb push` + `pm install -r -d -t`（不要带 `-g`）；旧版 Release 与 APK 全部保留，可随时回滚。

> 备注：面板里 tester 显示的 `tester 🏳️‍⚧️` 是该账号在服务端 profile 里的**真实显示名**（旧账号，注册时由 conduwuit 默认后缀生成）；App 现在如实显示权威值，未在 UI 层做去符号处理。新注册账号已不再带该后缀。
