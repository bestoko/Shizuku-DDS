# Shizuku for ANBERNIC RG DDS

> **仅适配一台机型：ANBERNIC RG DDS（高通 SG6275P / Android 16 / 固件 V1.5.25）。**
> 其它机型请使用[官方 Shizuku](https://github.com/RikkaApps/Shizuku)。本仓库的改动用到了这台机器
> 独有的 `/system/bin/anbernicsu` 和厂商控制中心，换机器一定不能用。

本仓库是 [Shizuku](https://github.com/RikkaApps/Shizuku) 的一个 fork，目标是让 RG DDS 在
**不接电脑、不开 Wi-Fi、不开无线调试**的情况下获得 Shizuku 服务。做法是用厂商自带的
`/system/bin/anbernicsu`（一个 AOSP `su` 的克隆）以 UID 0 启动 Shizuku 服务端。

## 文件

| 文件 | 说明 |
|---|---|
| [`shizuku-dds.apk`](./shizuku-dds.apk) | 编译好的管理器，包名仍是 `moe.shizuku.privileged.api`。SHA-256 `3F01971A90200FCE0109B9FFA06BB21B1C0A6F096CEA8AFE126D2783B4C96A9B` |
| [`dds/Shizuku.sh`](./dds/Shizuku.sh) | 交给厂商「Root 脚本」执行的脚本。SHA-256 `5B0C189A29A9D7273796DACF27D5394869FF965B11B92187D0281A0390D50FE3` |
| [`DDS-ROOT.md`](./DDS-ROOT.md) | 机制、改动清单、证据与限制（偏技术） |

APK 由本仓库当前源码构建（构建时 HEAD 为 `506f7080`，其后只有文档改动，代码未变），因此版本号显示为
`13.6.2.r1215.506f7080`。用本机 Android Debug 密钥签名（证书 SHA-256
`56e5ac76eb531b8bbd0c17571fdb352ca8b752492c9bada92591b5450f7a0485`）。
自己重新构建时只要仍用同一把调试密钥就能覆盖安装并保留数据。

## 安装与启动

1. 安装 APK（同名同签名可直接覆盖；换签名需要先卸载）：

   ```sh
   adb install -r shizuku-dds.apk
   ```

   也可以在设备上直接点击 APK 安装。

2. 让厂商控制中心拿到脚本：

   - 把 `dds/Shizuku.sh` 放到设备存储，例如 `/sdcard/Download/Shizuku.sh`；
   - 打开厂商「控制中心 → 掌机设置 → 高级 → Root 脚本 → 脚本导入」，选中该 `.sh`；
   - 之后这个脚本会出现在「脚本管理」里。

   > 脚本被导入后会复制到控制中心的私有目录。**以后修改了共享存储里的文件，必须重新导入**。
   > 控制中心只列出 `.sh`，会跳过空行和以 `#` 开头的行，把其余每行当作独立进程启动。

3. 每次开机（或想重启服务时）：

   - 打开「控制中心 → 掌机设置 → 高级 → Root 脚本 → 脚本管理」；
   - 点 `Shizuku` 右侧的 ▶；
   - 打开 Shizuku，主页显示「Shizuku 正在运行 · 版本 13.6, root」。

   如果服务已经在跑，脚本会因为 `pidof shizuku_server` 成立而直接跳过——想重启请先在
   Shizuku 菜单里「停止 Shizuku」，再点脚本。

4. 给需要的应用授权：Shizuku 主页 →「已授权应用」，打开对应开关即可。

## 为什么必须这样启动

* 这台机器**没有** `/system/bin/su`，只有 `/system/bin/anbernicsu`（setuid+setgid root）。
* 从 UID 1000 的厂商进程执行它时，`setgid(0)` / `setuid(0)` 会成功，进程真正变成 UID 0
  （`system_app` 域拥有 `setgid setuid dac_override` 等 capability）。
* **普通应用做不到**：Android 的 seccomp 策略按 uid 分界（`uid >= 10000` 用 app 策略），
  app 策略禁止 `setgid`，进程会被 SIGSYS 直接杀死。所以管理器的「启动（针对已 root 设备）」
  按钮在这台机器上会失败，并提示你去用厂商脚本。

更多细节与排除过的方案见 [`DDS-ROOT.md`](./DDS-ROOT.md)。

## 已验证

在 RG DDS（序列号 `d61784bf`，V1.5.25）上实测：

- 脚本启动后 `shizuku_server` 为 `root u:r:system_app:s0`，starter 日志 `info: root mode, uid=0 euid=0`；
- 管理器显示「正在运行 · 版本 13.6, root」，应用管理页可列出全部已安装应用；
- 第三方客户端可用：MT 管理器（`bin.mt.plus`）接收 binder 并成功启动 root user service；
- 冷启动：重启后不开 Wi-Fi、不开无线调试、不接电脑数据，按上面的步骤同样能以 root 启动。

## 已知限制

- **不能开机自动启动**，每次开机要点一次脚本。原因是 seccomp 按 uid 分界，应用拿不到
  UID < 10000；而共享 UID `android.uid.system` 在非 debuggable 固件上只允许预装应用加入
  （`/system/etc/sysconfig/package-shareduid-allowlist.xml` 在只读分区）。详见 `DDS-ROOT.md` 第 5 节。
- **授权列表不跨重启保存**：`system_app` 写不进管理器的 `app_data_file`，`shizuku.json`
  落盘会失败。root 模式下客户端权限本来就是隐式放行，功能上无影响。
- **USB ADB 启动路径未做回归验证**。注意：如果当前已有 root 服务在跑，ADB 侧的 starter
  无权 kill 它，会直接报错退出——先在应用里「停止 Shizuku」。
- 只在这一个固件版本上验证过。厂商更新固件后 `anbernicsu` 的行为可能变化。

## 回退

卸载本 APK，装回官方或原厂版本的 Shizuku 即可。root 服务由 `anbernicsu` 启动，普通
`adb shell` 无权结束它，请用应用内的「停止 Shizuku」。卸载应用会清除已授权的应用列表。

## 许可

与上游一致，见 [`LICENSE`](./LICENSE)。
