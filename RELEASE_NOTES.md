# 黛莎·瓦希娅 v0.18.11

修设置页「Homeserver」行文字被挤换行。

## 问题
设置页「服务器」分组的 Homeserver 行，左侧标签被挤成 `Homeserve` / `r` 两行。

## 根因
`SettingsRow` 里 label 用 `weight(1f)`，但右侧 value（长 URL）**没限制宽度** ——
它按内容宽占满剩余空间，把 label 压到只剩几个字符的宽度，`Text` 默认换行。

## 修复
- label：`maxLines = 1` + `Ellipsis`
- value：`weight(1f, fill = false)`（短值按内容宽、长值最多占一半）+ `maxLines = 1` + `Ellipsis`

## 验证
- 设置页截图：`Homeserver` 单行完整，右侧 `https://daisha-matrix…` 单行省略，整行整齐 ✓

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a，约 133 MB）。
