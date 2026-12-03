# 黛莎·瓦希娅 v0.9.1

修 EasyTier 内嵌的联调问题。v0.9.0 的 EasyTier 配置键名写错，实际连不上网络，请直接用这一版。

## 修复内容

- **EasyTier 配置格式**：改用 EasyTier 2.x 的正确写法
  - 网络名 / 密钥放进 `[network_identity]`；
  - 初始节点写成 `[[peer]] uri = "..."`；
  - `mtu` / `enable_encryption` 放进 `[flags]`；
  - 开启 `dhcp = true`，否则拿不到虚拟 IP。

  这些字段写错时 EasyTier 不会报错，只会静默忽略，表现就是「一直等虚拟 IP」。
- **VPN 路由**：不再把本应用排除在隧道外。之前 App 自己被 `addDisallowedApplication` 排除，导致它连不上隧道里的 homeserver。
- **默认网络参数**：网络名、密钥、初始节点、代理网段从 `local.properties` 注入（该文件不进仓库），App 装好即可直接连，密钥不出现在源码里。
- 连接前先清理同名实例，避免旧配置残留。

## 实测结果

- 手机端 EasyTier 接入 `daishaapp`：虚拟 IP `10.200.200.3`，对端 p2p（tcp/udp，约 47 ms，0% 丢包）。
- 通过隧道用 `https://daisha-matrix.duckdns.org` 登录成功。
- 私聊发消息 → Conduit → AstrBot（tester2）→ 回复，全链路打通。
- Matrix 同步有长轮询延迟，新消息通常在 30 秒内出现。

## 构建产物

- `daisha-wahia.apk`：debug 签名，arm64-v8a。

## 已知限制

- 语音消息暂缓；多账号切换、表情面板、聊天背景仍在排期。
- v0.9.0 的 APK 里 EasyTier 不可用，但保留在 Releases 里供回滚比对。

完整说明见 `README.md`，版本历史见 `CHANGELOG.md`。
