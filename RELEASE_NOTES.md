# 黛莎·瓦希娅 v0.18.26

修复：改名后旧会话仍显示旧名字。

## 根因
服务端 profile 已改为「阿藜」，但 App 的「我的」/设置页/聊天页读的是 Matrix SDK 本地用户表（`userService().getUser()`），它只在 sync 下发 `m.room.member` 时更新；刚注册、几乎没加入房间的账号本地缓存会一直停在注册时的名字（如 `lanileigh 🏳️‍⚧️`）。重新登录（新建 session）才会刷新 → 不是服务端没改。

## 修复
- 新增 `selfDisplayName(session)`：以服务端 `profileService().getDisplayName()` 为权威数据源，进页面时主动拉一次，SDK 本地值仅作离线兜底。
- 「我的」页、设置页、聊天页自己的显示名统一走这个入口（数据源头统一，不在 UI 显示点打补丁）。

## 备注
服务端同时把 conduwuit 默认的 `new_user_displayname_suffix`（` 🏳️‍⚧️`）覆盖为空，新注册账号不再自动带性别/旗帜后缀。

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
