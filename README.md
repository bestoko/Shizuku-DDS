**中文** | [English](README_EN.md)

# Shizuku for ANBERNIC RG DDS

[下载 APK](https://github.com/bestoko/Shizuku-DDS/releases/latest/download/shizuku-dds.apk) · [下载原厂脚本](https://github.com/bestoko/Shizuku-DDS/releases/latest/download/Shizuku.sh) · [版本记录](https://github.com/bestoko/Shizuku-DDS/releases)

适用于 RG DDS（pineapple，Android 16）。两种启动方式均可离线使用。

| 设备状态 | 启动方式 | 开机后 |
| --- | --- | --- |
| 已向 Shizuku 授予标准 Root | 管理器优先使用 libsu | 可开启 Root 开机自启 |
| 无标准 Root，固件带 anbernicsu | 厂商控制中心运行 Shizuku.sh | 每次开机点一次 ▶ |

## 安装和升级

安装 shizuku-dds.apk 或运行 `adb install -r shizuku-dds.apk`。从上一版 DDS 升级可保留授权。同包名 moe.shizuku.privileged.api 的其他签名版本无法直接覆盖。卸载会清除应用数据和授权。

### KernelSU、KernelSU-Next 等标准 Root

1. 在 Root 管理器中授权 **Shizuku**。仅给 ADB Shell 授权不够。
2. 打开 Shizuku，使用「针对已 root 设备」启动，确认主页显示正在运行且身份为 root。
3. 在设置中开启 Root 开机自启。无需再运行厂商脚本，请避免重复配置自启任务。
4. 在「已授权应用」中允许桌面或其他工具使用服务。

### 原厂系统没有标准 Root

1. 将 Shizuku.sh 保存到设备 Download 目录。
2. 打开「控制中心 → 掌机设置 → 高级 → Root 脚本 → 脚本导入」，选择脚本。
3. 每次开机在「脚本管理」点 Shizuku 右侧的 ▶，再打开管理器确认状态。控制中心保存脚本副本，更新脚本后需重新导入。

原厂 V1.5.25 会拦截普通 APK 调用 anbernicsu 时的 setgid。管理器会提示通过控制中心启动。直接执行厂商工具需要相应系统身份。详见[原厂固件测试记录](DDS-ROOT.md)。

## 排查「任务服务正在连接」

LOCKED_BOOT_COMPLETED 和 BOOT_COMPLETED 可能在 Binder 注册完成前先后到达。旧版可能启动两个进程，导致桌面任务服务回连时报 `unable to find token`。

新版串行处理自动启动请求。启动命令成功后 10 秒内跳过重复自动请求，失败允许重试。标准 Root 已授权时，即使启动命令失败也不会再执行厂商命令。

运行 `adb shell pidof shizuku_server` 应只返回一个 PID。旧版已有两个实例时，请升级后重启。没有 PID 时请检查 Root 授权和自启开关，或按原厂步骤启动。用 `adb logcat -s TangShizuku` 查看脚本日志。

## 构建与验证

APK 版本为 `13.6.2.r1221.7c328b77`，对应[源码提交](https://github.com/bestoko/Shizuku-DDS/commit/7c328b77)。使用 JDK 21，初始化子模块后运行 `./gradlew :manager:assembleDebug`。本地构建使用自己的签名。

RG DDS + KernelSU-Next 实机重启验证通过，两次广播只启动一个服务，桌面成功关闭测试应用。厂商脚本沿用上一版，本次未在无 Root 系统复测。

## 致谢

- [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku) —— 上游项目，本仓库是它的 fork。
- [HSSkyBoy/Shizuku](https://github.com/HSSkyBoy/Shizuku) —— 本 fork 基于的版本（`96f09290`）。
- [Nk-Be/Shizuku-API](https://github.com/Nk-Be/Shizuku-API) —— `api/` 子模块。
- [topjohnwu/libsu](https://github.com/topjohnwu/libsu) —— 标准 root shell 支持。

## 许可

与上游一致，见 [`LICENSE`](LICENSE)。
