# 黛莎·瓦希娅 v0.18.27 更新说明

**版本**：v0.18.27（versionCode 76）｜**上一版**：v0.18.26（75）
**平台**：Android / arm64-v8a｜**签名**：debug｜**日期**：2026-12-16
**一句话**：新增两张原画质内置头像，头像菜单可以直接挑；顺带修好「选完头像不即时刷新」。

---

## 一、新增：两张内置头像

按现有黛莎系列画风（日系水彩 + 彩铅手绘、暖米色纯背景、1:1 1024×1024 头像特写）新生成两个全新人物，与已有 10 个人物均不重复：

| 菜单名 | 形象 |
|---|---|
| 新形象·男 | 暖栗色微卷短发、琥珀色眼睛、鼻梁淡雀斑、白衬衫 + 米色针织背心，浅笑 |
| 新形象·女 | 灰蓝色齐肩波波头、灰绿色眼睛、米色针织开衫 + 浅蓝衬衫，安静腼腆 |

- **原画质打包**：两张以 1024×1024 原始 PNG 直接进 `res/drawable-nodpi`，未转 webp、未二次压缩（`avatar_new_m.png` 1.5MB、`avatar_new_f.png` 1.7MB）。APK 由 151.2MB → 155.0MB。
- **头像菜单改造**：原来只有「从相册选择图片 / 恢复默认」，现在多了内置头像网格，当前选中的会描边高亮，已有配置在进入菜单时正确回显。「我的头像」和联系人头像设置两个入口都能用。
- **不影响人格素材**：新增 `USER_AVATAR_PRESETS` 与 10 张人格头像分开；`guessAvatarForUser()` 按用户名猜头像时排除这两张，避免「用户名碰巧命中新头像」这种误判。

## 二、修复：选完头像不即时刷新

- **现象**：在头像菜单点「确定」后，「我的」页头像不变，要切一次 tab 才出现（典型管头不顾尾）。
- **原因**：tab 内容包在 `AnimatedContent` 内，内部 composition 被缓存；外层的 `avatarVersion++` 没有传导到「我的」页读取的 `avatarStore.self()`。
- **修法**：`MeTab` 里把版本号显式放进 key —— `remember(avatarVersion) { avatarStore.self() }`，descriptor 用它。
- 同时修了空选时「确定」按钮亮着可点的问题（`enabled = !selected.isNullOrBlank()`），以及相册按钮文案只在选了 uri 图片时才显示「已选图片 · 点此更换」。

## 三、怎么用

「我的」页 → 点右侧「头像」→ 点内置头像（或从相册选图）→「确定」；想换回默认点「恢复默认」。联系人头像同理，在联系人资料页设置。

## 四、验证结果

真机（荣耀 X10 / 9WDGK21B25000133，账号 lanileigh → 显示名「阿藜」）：

| 检查项 | 结果 |
|---|---|
| 内置头像网格显示 / 选中高亮 / 当前值回显 | 通过 |
| 男 → 女 → 恢复默认 → 男，全部当场生效（不切 tab） | 通过 |
| 「确定」在未选时禁用 | 通过 |
| 头像配置持久化（`preset:new_m`），重启 App 后保持 | 通过 |
| 崩溃 / FATAL 日志 | 0 |

两台测试设备（荣耀 HRY-AL00a、荣耀 X10）均已安装 0.18.27；当前 X10 上使用的是「新形象·男」。

## 五、改动文件

```
app/build.gradle.kts                 versionCode 76 / versionName 0.18.27
ui/AvatarCatalog.kt                  新增 new_m / new_f + USER_AVATAR_PRESETS
ui/AvatarPicker.kt                   内置头像网格、选中回显与高亮、确定按钮状态
ui/HomeShell.kt                      selfAvatar 绑定 avatarVersion（即时刷新）
res/drawable-nodpi/avatar_new_m.png  原画质男头像
res/drawable-nodpi/avatar_new_f.png  原画质女头像
README.md / CHANGELOG.md / RELEASE_NOTES.md
```

## 六、获取与回滚

- 下载：<https://github.com/Lishengadsw/daisha-wahia/releases/tag/v0.18.27>（`daisha-wahia.apk`，155.0MB）
- 安装：`adb push` + `pm install -r -d -t`（不要带 `-g`）
- 回滚：旧版 Release 与 APK 附件全部保留，直接下载上一版覆盖安装即可。

> 说明：v0.18.26 的「改名后旧会话显示旧名字」修复、以及服务端把 conduwuit 默认 `new_user_displayname_suffix`（` 🏳️‍⚧️`）覆盖为空的改动，都不属于本版代码变更，但已在本版实机环境中生效。
