# 黛莎·瓦希娅 v0.18.12

高刷新率屏幕适配（60–165Hz），自动 + 手动。

## 功能
设置 → 外观 → **屏幕刷新率**：
- **自动（跟随系统）**：不干预，由系统调度（显示当前如「自动（90Hz）」）
- **手动档位**：列表只显示**设备实际支持**的刷新率（60Hz / 90Hz / 120Hz / 144Hz / 165Hz 等）
  - 选 60Hz 会立即把窗口锁到 60Hz 的 Display.Mode
  - 选回自动恢复默认

## 实现
- 新增 `system/RefreshRateController.kt`：
  - `supportedRates()`：读 `Display.supportedModes` 去重升序
  - `apply(mode)`：统一走 `WindowManager.LayoutParams.preferredDisplayModeId`
    （API 23+，minSdk 24 全覆盖；auto 置 0 交回系统）
  - `Mode` 存在 `appearance` 偏好文件的 `refresh_rate_mode`
- 注入：`MainActivity.onCreate` + `onResume` 应用当前设置（回前台重设，防系统重置）
- 设置页：外观分组新增「屏幕刷新率」行，对话框列「自动 + 支持档位」

## 已知
- `Window.setFrameRate` 在 Android 10（目标机型）不可用，未采用；统一 preferredDisplayModeId
- 档位显示取整（60.000004Hz → 60Hz），并按整数去重

## 验证
- 华为 TEL-AN10（Android 10，90Hz 屏）：显示「自动（90Hz）」，对话框 自动/60Hz/90Hz，
  选 60Hz → 立即显示 60Hz，选自动 → 恢复「自动（90Hz）」✓

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a，约 133 MB）。
