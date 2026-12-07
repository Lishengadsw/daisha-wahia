# 黛莎·瓦希娅 v0.16.3

启动优化：开屏动画不再"先卡一会才出来"。

## 问题
冷启动时先卡顿数秒，然后才出现开屏动画。实测 ZUK 冷启动 **9.8 秒**才画出首帧。

## 根因（三处叠加）
1. `Application.onCreate` 里**同步**构造 Matrix SDK（实测耗时 **2577ms**），还叠了
   `getLastAuthenticatedSession()` + `session.open()` + `startSync()` —— 全在主线程。
2. `AppEntry` 把 `MatrixRoot()` 和 `SplashScreen()` **同时**放进同一个 Box，
   MatrixRoot 的组合阻塞了开屏动画的首帧。
3. 之前为了修正群判断，关闭了 SDK 的成员懒加载（`lazyLoadMembersForStateEvents = false`），
   首次打开要加载所有房间的全部成员，进一步拖慢启动。

## 修复
- **SDK 初始化整体移到后台线程**（矩阵构造 + 会话恢复 + 打开数据库 + 启动同步）。
- **开屏动画独占首帧**：`if (splash) SplashScreen else MatrixRoot`，不再同时组合。
- **恢复成员懒加载**：群/私聊判定已改用 `m.room.name`（同步可得），不再依赖成员数。
- 开屏播完后若 SDK 未就绪，显示轻量等待指示器，避免闪一下登录页。
- **启动窗口背景改为品牌奶油色**（`windowBackground`），消除"点图标后先白屏一段"的突兀。
- 连网动作改为首帧之后再执行（`EasyTierStore` 走 EncryptedSharedPreferences，首次初始化较慢）。

## 效果（ZUK Z2 冷启动）
| 指标 | 优化前 | 优化后 |
| --- | --- | --- |
| 首帧时间 | 9.8s | **2.7s** |
| 启动瞬间画面 | 白屏 | **品牌奶油色** |
| 开屏动画出现 | 数秒后 | **首帧即出** |

## 说明
从启动到完整进入主页（会话列表可用）约 8.4s，剩余耗时来自 SDK 打开数据库与首次同步，
这部分已并行进行，不再阻塞开屏动画。

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
