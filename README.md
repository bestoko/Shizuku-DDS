**中文** | [English](README_EN.md)

# Shizuku for ANBERNIC RG DDS

让 **ANBERNIC RG DDS** 掌机用厂商自带的 `anbernicsu` 以 **root 身份**启动 Shizuku —— 不需要电脑、不需要 Wi-Fi、不需要无线调试。

> [!WARNING]
> **只适配 ANBERNIC RG DDS**（Qualcomm SG6275P / Android 16 / 固件 V1.5.25）。别的机器没有 `/system/bin/anbernicsu`，装了也用不起来，请用[官方 Shizuku](https://github.com/RikkaApps/Shizuku)。

> [!NOTE]
> 目前**不能开机自动启动**，每次开机要在厂商控制中心点一次脚本。原因见[已知限制](#已知限制)。

## 功能

- ✅ 用厂商 `anbernicsu` 以 UID 0 启动 `shizuku_server`（`root u:r:system_app:s0`）
- ✅ 完全离线：不接电脑、不开 Wi-Fi、不开无线调试
- ✅ 修掉上游 starter 在本机必然失败的 SELinux 预检查（策略查不到被当成"被拒绝"）
- ✅ 服务端向客户端上报 euid，管理器正确显示「正在运行 · root」
- ✅ 第三方应用可用（实测 MT 管理器能拿到 binder 并启动 root user service）
- ✅ 冷启动已验证：重启后关掉 Wi-Fi 同样能起来

## 兼容性

| 项目 | 支持 |
| --- | --- |
| 设备 | ANBERNIC RG DDS（`pineapple`，Qualcomm SG6275P） |
| 固件 | V1.5.25（Android 16，安全补丁 2026-04-05，`user/test-keys`） |
| Root | 无需 root，使用厂商自带的 `/system/bin/anbernicsu`（setuid+setgid root） |
| 启动方式 | 厂商「控制中心 → 掌机设置 → 高级 → Root 脚本」 |
| Shizuku 版本 | 13.6.2（`13.6.2.r1215.506f7080`） |
| 管理器包名 | `moe.shizuku.privileged.api`（与官方一致） |

## 前置条件

- 能安装 APK，且厂商控制中心里有「高级 → Root 脚本」入口（本机出厂版本 `1.0.55_DDS`）。
- 不需要解锁 Bootloader、不需要刷机、不需要电脑长期连接。

## 安装

1. 从 [Releases](https://github.com/bestoko/Shizuku-DDS/releases) 下载 `shizuku-dds.apk` 和 `Shizuku.sh`。
2. 安装管理器（同签名可覆盖安装并保留数据）：

   ```sh
   adb install -r shizuku-dds.apk
   ```

   也可以把 APK 拷到设备上直接点安装。
3. 导入脚本：把 `Shizuku.sh` 放到设备存储（例如 `/sdcard/Download/Shizuku.sh`），打开「控制中心 → 掌机设置 → 高级 → Root 脚本 → 脚本导入」，选中它。之后它会出现在「脚本管理」里。

> [!IMPORTANT]
> 脚本导入后会被复制到控制中心的私有目录。**以后改了共享存储里的文件必须重新导入**，否则执行的还是旧副本。

## 用法

每次开机（或想重启服务时）：

1. 打开「控制中心 → 掌机设置 → 高级 → Root 脚本 → 脚本管理」。
2. 点 `Shizuku` 右侧的 ▶。
3. 打开 Shizuku，主页显示「Shizuku 正在运行 · 版本 13.6, root」。

- **重启服务**：先在 Shizuku 右上角菜单里「停止 Shizuku」，再点脚本。脚本发现 `pidof shizuku_server` 成立会直接跳过。
- **给应用授权**：Shizuku 主页 →「已授权应用」→ 打开对应开关。

## 工作原理

这台机器没有 `/system/bin/su`，只有厂商的 `/system/bin/anbernicsu`（AOSP `su` 的克隆，setuid+setgid root）。

- 厂商控制中心执行脚本的进程是 **UID 1000**（`system_app` 域）。该域拥有
  `capability { chown dac_override dac_read_search fowner fsetid setgid setuid }`，所以 `anbernicsu`
  的 `setgid(0)` / `setuid(0)` 真的成功，进程变成**真实 UID 0**。
- 上游 starter 在 UID 0 分支会调 `selinux_check_access()` 检查"应用能不能连过来"，但本机策略里
  **没有任何域**拥有 `security:file write`，查询本身就失败返回 -1，被当成"被拒绝"，于是每次
  root 启动都退出。本 fork 先做一次「当前上下文对自己」的探路查询：探路都失败就判定策略不可查询、
  跳过预检查，把判断交给真正的 binder 连接（`untrusted_app` 与 `system_app` 同属 `appdomain`，
  `(allow appdomain appdomain (binder (call transfer)))` 本来就允许）。
- 配套改动：服务端向客户端上报 **euid**（否则 root 服务被当成非 root）、`AttributionSource` 用 euid、
  `shizuku.json` 换到可写目录。

完整证据链（SELinux 策略、AOSP 源码引用、实测日志）见 [`DDS-ROOT.md`](DDS-ROOT.md)。

> 顺带说明：**Shizuku 应用自己无法调用 anbernicsu**。Android 的 seccomp 策略按 uid 分界
> （`uid >= AID_APP_START(10000)` 用 app 策略），app 策略禁止 `setgid`，进程会被 SIGSYS 直接杀掉。
> 所以管理器里的「启动（针对已 root 设备）」按钮在本机一定失败，并会提示你去用厂商脚本。

## 已知限制

- **不能开机自动启动**：应用侧拿不到 `uid < 10000`（seccomp 按 uid 分界），而
  `android:sharedUserId="android.uid.system"` 在非 debuggable 固件上只允许预装应用加入
  （allowlist 在只读分区）。详见 `DDS-ROOT.md` 第 5 节。
- **授权列表不跨重启保存**：`system_app` 写不进管理器的 `app_data_file`，`shizuku.json` 落盘失败。
  root 模式下客户端权限本就隐式放行，功能上无影响。
- **USB ADB 启动路径未做回归验证**。注意：已有 root 服务在跑时，ADB 侧的 starter 无权 kill 它，
  会直接报错退出。
- 只在 V1.5.25 这一个固件版本上验证过；厂商更新固件后 `anbernicsu` 的行为可能变化。

## 排障

1. 看脚本有没有跑起来（日志标签 `TangShizuku`）：

   ```sh
   adb logcat -d -s TangShizuku:*
   ```

   正常会依次出现 `start uid=0`、`info: root mode, uid=0 euid=0`、`info: shizuku_starter exit with 0`。

2. 看服务在不在：

   ```sh
   adb shell 'ps -A -o USER,PID,LABEL,NAME | grep shizuku'
   ```

   正常是 `root ... u:r:system_app:s0 shizuku_server`。

3. 常见问题：
   - 点脚本没反应：确认「脚本管理」里那一份是最新导入的；看看设备上「Root 脚本」页有没有报错。
   - 日志里出现 `fatal: can't kill ... please try to stop existing Shizuku`：先在应用里「停止 Shizuku」再点脚本。
   - 管理器显示「未运行」但进程在：把管理器划掉重开，或重启设备后再点一次脚本。

## 源码结构与改动

| 路径 | 内容 |
| --- | --- |
| `shizuku-dds.apk` | 编译产物（与 Releases 里的文件相同） |
| `dds/Shizuku.sh` | 交给厂商 Root 脚本执行的脚本 |
| `DDS-ROOT.md` | 技术细节与证据 |
| `manager/src/main/jni/starter.cpp` | euid=0 视为 root 模式；SELinux 预检查改为"能查到才信" |
| `manager/src/main/java/moe/shizuku/manager/starter/DdsVendorSu.kt` | 探测并用 `/system/bin/anbernicsu` 启动 |
| `manager/src/main/java/moe/shizuku/manager/starter/StarterActivity.kt` | root 启动优先走厂商 su，失败再回退 libsu |
| `manager/src/main/java/moe/shizuku/manager/utils/EnvironmentUtils.kt` | `isRooted()` 也认 anbernicsu |
| `server/.../ShizukuService.java`、`server/.../api/IContentProviderUtils.java` | 上报 / 使用 euid |
| `server/.../ShizukuConfigManager.java` | `shizuku.json` 落在可写目录 |
| `manager/src/main/res/values*/strings.xml` | DDS 专用提示文案 |

构建：JDK 21 + Android SDK 37 + NDK 29，`./gradlew :manager:assembleDebug`。完整命令见 `DDS-ROOT.md`。

## 致谢

- [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku) —— 上游项目，本仓库是它的 fork。
- [HSSkyBoy/Shizuku](https://github.com/HSSkyBoy/Shizuku) —— 本 fork 基于的版本（`96f09290`）。
- [Nk-Be/Shizuku-API](https://github.com/Nk-Be/Shizuku-API) —— `api/` 子模块。
- [topjohnwu/libsu](https://github.com/topjohnwu/libsu) —— 标准 root shell 支持（本机用不到，保留回退路径）。

## 许可

与上游一致，见 [`LICENSE`](LICENSE)。
