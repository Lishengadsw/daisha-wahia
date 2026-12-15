# 黛莎·瓦希娅 v0.18.13

修「屏幕刷新率手动切换后没生效」。

## 问题
设置里选 60Hz，实际还是 90Hz 高刷。

## 排查（实测数据）
1. `dumpsys SurfaceFlinger` 显示 `refresh-rate: 90.0 fps`、gfxinfo 帧时间 5–10ms → 确实没降
2. 设置值 `refresh_rate_mode=60` 正确
3. 逐项测试「生效时机」：
   - 运行中改 attributes → 不生效
   - `recreate()` → 不生效
   - `finish()+startActivity` → 不生效
   - `CLEAR_TASK` 重启 → 不生效
   - **强制杀进程冷启动** → 生效（90→60/60→90 都生效）
4. 结论：`preferredDisplayModeId` 只在**进程冷启动**时被 WindowManager 读取；
   同进程换窗口都不重读。AlarmManager 杀进程后拉起也被系统拦截（华为 Android 10）。

## 修复
- 手动选择保存后，**Toast 提示「已选择 60Hz，重启 App 后生效」**
- 重启 App 冷启动时在窗口创建前应用（`onCreate` 第一行）→ 生效
- 移除无效的 recreate / AlarmManager 重启逻辑

## 限制（Android 10）
本机（华为 TEL-AN10 / 荣耀 HRY-AL00a）是 Android 10，没有 API 30+ 的
`Window.setFrameRate` 即时接口，因此手动切换需重启 App 生效；自动模式跟随系统无此限制。

## 验证
- 设 90 → 杀进程启动 → SurfaceFlinger 90fps ✓
- 设 60 → Toast 提示 → 杀进程启动 → 60fps ✓
- 再设 90 → 杀进程启动 → 90fps ✓（0 崩溃）

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a，约 133 MB）。
