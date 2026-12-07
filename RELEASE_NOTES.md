# 黛莎·瓦希娅 v0.12.11

修复 Android 7 设备（ZUK Z2）上 App 无法访问 homeserver 的问题 —— 这是近期"消息不刷新、状态不更新"的真正根源。

## 根因与修复
- Android 7 的 VpnService 默认让**宿主进程自身流量绕过 VPN**。App 与 EasyTier 在同一进程，
  导致 App 内的 Matrix 同步与 HTTP 请求到不了 homeserver（实测 OkHttp `connect timed out`，
  而 shell 层 ping / TCP 完全正常，服务端 curl 也返回 200）。
- 修复：VpnService 建立时 `addAllowedApplication(packageName)`，显式把本应用纳入隧道。
  EasyTier 连远端用公网地址不在代理网段内，不会回环。
- 验证：修复前荣耀机发消息 ZUK 45 秒收不到；修复后 20 秒内收到，且幽灵空房间被自动清理。

## 其他
- 移除诊断日志；群聊成员数预加载保留（用于补齐 joinedMembersCount）。
- 服务端校验（OkHttp 查询 joined_rooms）在该修复后也能正常工作。

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
