# 黛莎·瓦希娅 v0.18.0

全局楷体 + 修复深色模式下对话框看不清的问题。

## 1. 所有字体改为楷体
- 内嵌**霞鹜文楷**（LXGW WenKai，OFL 开源协议，可合法分发）。
- 原文件 24MB，按 GB2312 常用 6763 字 + ASCII/标点**子集化到 3.3MB**，
  日常聊天汉字全覆盖，APK 只增加约 3MB。
- 通过全局 `MaterialTheme.typography` 统一应用到所有文字样式
  （显示/标题/正文/标签全部 15 档）。

## 2. 深色模式对话框修复
- 症状：切深色后，设置页的二级菜单（主题、字体大小等对话框）背景还是白的，
  但文字是浅色 → 白底白字，完全看不见。
- 根因：App 入口没有提供 Material3 `colorScheme`，AlertDialog 用系统默认白色；
  而我们的文字色 `InkPrimary` 在深色主题下是浅色。
- 修复：在根 Composable 外统一包裹 `MaterialTheme`，提供完整的**浅色/深色 colorScheme**
  （surface / onSurface / surfaceVariant / onSurfaceVariant / primary 等全部定义）。
  这样**所有 12 处 AlertDialog** 自动跟随主题，不再逐个打补丁。

## 验证（荣耀 Android10 + VIVO Android17）
- 浅色：对话框浅底深楷体字，清晰；设置页整体浅色。
- 深色：对话框**深灰底 + 浅色楷体字**，清晰可读；设置页整体深色。
- 字体：截图确认中文笔画有楷书顿挫特征。
- 两台设备 0 崩溃。

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
