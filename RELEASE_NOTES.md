# 黛莎·瓦希娅 v0.18.1

修复**新设备首次安装无法进入**的严重 bug（华为 TEL-AN10 / Android 10 实测发现）。

## 问题
新装 App 后一直停在开屏后的等待转圈，永远进不去登录页。

## 根因
`MatrixApplication` 的初始化线程里：

```kotlin
runCatching {
    val session = matrix.authenticationService().getLastAuthenticatedSession()
        ?: return@Thread          // ← 非局部返回
    ...
}
MatrixHolder.bootDone = true      // ← 永远执行不到
```

`return@Thread` 是**非局部返回**，会直接退出整个线程 lambda。
首次安装没有已登录账号 → `getLastAuthenticatedSession()` 返回 null → 直接 return
→ `bootDone` 永不置位 → UI 一直等。

**之前三台测试机都已登录过账号，所以从未触发。** 这是典型「只在干净安装才复现」的 bug。

## 修复
1. 把 `?: return@Thread` 改为 `if (session != null) { ... }` 结构，保证 `bootDone` 必定置位。
2. 顺带把 `Matrix(...)` 构造从后台线程**移回主线程**：SDK 内部会向主线程 Looper
   投递初始化任务并等待，放在后台线程在部分 ROM（实测华为 EMUI 10）有死锁风险。
   构造本身很快（1~2s），真正慢的会话恢复仍留在后台线程。
3. 初始化失败时写 `Log.e("BOOT", ...)` 并置位 `bootDone`，避免永远卡在等待页。

4. 登录页密码框加 `ImeAction.Done`：键盘右下角「完成」即可提交登录，
   不再需要点被键盘遮挡的登录按钮。

## 实测（华为 TEL-AN10，Android 10，SDK 29）
- 安装成功，冷启动 **1.15 秒**，0 崩溃
- 首次安装正确进入**登录页**（修复前永远转圈）
- 登录页：楷体、黛莎网络已连接、Homeserver 预填、布局正常
- 登录 tester → 消息列表：tester3 私聊 / ops-recall-test 群聊，标题与预览正确
- 聊天页：焦糖渐变气泡 + 阴影立体、对方奶油白气泡、楷体清晰、时间戳与「消息已撤回」正常
- 联系人（好友 1 人）、群聊页（2 位成员）、我的页（版本 0.18.1）均正常
- 深色模式：对话框深灰底 + 浅色楷体**清晰可读**（上一版白底白字问题已修）

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
