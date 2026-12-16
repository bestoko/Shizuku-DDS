# RG DDS：通过 anbernicsu 以 UID 0 启动 Shizuku

> 本文记录早期无标准 Root 的原厂固件测试。当前版本优先使用已授权的标准 Root，安装与自启请以 [README](README.md) 为准。

适用设备：ANBERNIC RG DDS，固件 V1.5.25（Android 16，`user/test-keys`，Bootloader 已解锁，SELinux Enforcing）。
本文件记录本 fork 相对上游 Shizuku 13.6.2 的差异，以及在这台机器上实测通过的启动方式。

## 1. 为什么用厂商的 anbernicsu

| 事实 | 证据 |
|---|---|
| 系统里没有 `/system/bin/su`，只有 `/system/bin/anbernicsu` | 该文件 mode `4777`，属主 root，类型 `system_file`；字符串与 AOSP `system/extras/su/su.c` 一致（`su [WHO [COMMAND...]]`） |
| 厂商控制中心的「Root 脚本」用它执行导入的 `.sh` | 反编译 `d2/a0.java`：`Runtime.getRuntime().exec("anbernicsu")`，把脚本逐行写入其 stdin |
| 该路径下脚本真的以 UID 0 运行 | 脚本内 `id -u` 输出 0；`shizuku_server` 进程 `ps` 显示 `root u:r:system_app:s0` |
| 原因：`system_app` 域拥有提权 capability | 策略 `(allow system_app system_app (capability (chown dac_override dac_read_search fowner fsetid setgid setuid)))`，所以 `setgid(0)`/`setuid(0)` 都成功，真实 UID 变成 0 |
| 普通应用**不能**这样用 | 应用沙箱的 seccomp 过滤器禁止 `setgid`（aarch64 系统调用 144）：`Fatal signal 31 (SIGSYS) ... syscall 144 in tid ... (anbernicsu)`，进程被直接杀死 |

结论：在这台机器上，**只有从厂商控制中心运行脚本才能拿到 UID 0**，Shizuku 自己的界面和其它应用都做不到。这与上游「点一下 root 启动」的假设不同。

## 2. 上游启动器的三个阻塞点（已修）

`manager/src/main/jni/starter.cpp`：

1. **只认真实 UID**。原代码 `uid = getuid()`，非 0 且非 2000 直接退出。改为 `euid == 0` 即视为 root 模式，兼容「只能提 euid」的 su。
2. **SELinux 预检查是假阴性**。原代码用 libselinux 的 `selinux_check_access("u:r:untrusted_app:s0", 当前上下文, "binder", ...)`，一旦返回非 0 就退出。但 `selinux_check_access` 需要写 `/sys/fs/selinux/access`，而本机策略里**没有任何域**拥有 `security:file write`，于是查询本身必然失败、返回 -1，和「被拒绝」无法区分。
   现在先做一次自检查询（当前上下文对自己），自检都失败就说明策略查不到，打印警告并跳过预检查，把判断交给真正的 binder 连接。
   实测该设备上 `untrusted_app` 与 `system_app` 同在 `appdomain`，存在 `(allow appdomain appdomain (binder (call transfer)))`，所以跳过是正确的：服务起来后应用确实连得上。
3. 顺带：读不到当前 SELinux 上下文时只警告，不再静默放过。

## 3. 客户端与服务器侧的配套修改

- `ShizukuService`：回复客户端时上报 **euid**（`android.system.Os.geteuid()`），否则 root 服务会被客户端当成非 root。
- `IContentProviderUtils`：`AttributionSource` 也用 euid，否则回调客户端 provider 时归属 uid 与实际 binder uid 不一致会被系统拒绝。
- `ShizukuConfigManager`：`shizuku.json` 不再写死 `/data/user_de/0/com.android.shell/`，依次探测 shell 目录、manager 自己的 device-encrypted 目录、`/data/local/tmp`，探测包含 create/rename/delete 三步（`AtomicFile` 三样都要）。root 模式下客户端权限本就隐式放行，配置落盘只影响持久化。
- manager：
  - `DdsVendorSu`：探测 `/system/bin/anbernicsu` 等路径。
  - `StarterActivity`：先试 `anbernicsu 0 <starter> --apk=...`，失败再退回 libsu；若退出码是 159（128+SIGSYS）会明确提示这是应用沙箱的 seccomp 拦截。
  - `EnvironmentUtils.isRooted()`：把存在 anbernicsu 也算作已 root，主页才会显示 root 启动卡片。

## 4. 实测通过的启动步骤（离线，无需电脑 / Wi-Fi / 无线调试）

1. 安装本仓库根目录的 `shizuku-dds.apk`（与已装版本同签名即可覆盖安装）。
2. 打开厂商「控制中心 → 掌机设置 → 高级 → Root 脚本 → 脚本导入」，选中本仓库的 `dds/Shizuku.sh`。
3. 打开「脚本管理」，点 `Shizuku` 右侧的 ▶。
4. 脚本以 UID 0 启动 `shizuku_server`；随后打开 Shizuku，主页显示「Shizuku 正在运行 · 版本 13.6, root」。

脚本内容见仓库内 `dds/Shizuku.sh`（由于厂商管理器逐行执行、跳过 `#` 行，逻辑必须写在一行里；下面为便于阅读做了换行）：

```sh
/system/bin/sh -c 'for i in $(seq 1 90); do
  apk=$(pm path --user 0 moe.shizuku.privileged.api | head -n1 | cut -d: -f2)
  exe="${apk%/*}/lib/arm64/libshizuku.so"
  if [ -n "$apk" ] && [ -x "$exe" ]; then
    pidof shizuku_server >/dev/null || "$exe" 2>&1 | log -t TangShizuku; exit
  fi
  sleep 1
done; log -t TangShizuku timeout' </dev/null >/dev/null 2>&1 &
```

注意：脚本已经跑过一次时 `pidof shizuku_server` 成立会直接跳过，所以想重启服务要先在 Shizuku 菜单里「停止 Shizuku」。

## 5. 已验证 / 未验证

已验证（2026-12-12，序列号 d61784bf）：

- 厂商脚本启动后 `shizuku_server` 为 `root u:r:system_app:s0`，starter 日志 `info: root mode, uid=0 euid=0`。
- 管理器主页显示「正在运行 · 版本 13.6, root」，应用管理页能列出全部已安装应用（经服务器以 UID 0 查询 PMS）。
- 第三方客户端：MT 管理器（`bin.mt.plus`）接收到 binder 并成功启动 user service，`ps` 中可见 `bin.mt.plus:cmd` 以 root 运行。
- 全部过程中没有 binder 相关的 avc 拒绝。
- **冷启动**：重启后先确认没有 `shizuku_server`、`adb_wifi_enabled=0`，再关掉 Wi-Fi（`svc wifi disable`，状态 `Wi-Fi is disabled`），然后走第 4 节的厂商脚本步骤，服务同样以 root 起来，管理器显示「正在运行 · root」。即整个过程不依赖电脑与网络。

未验证：

- 开机自动启动。厂商 `BootReceiver` 只拉起 `ControlCenterKtService`，没有执行导入脚本的入口；应用侧因为 seccomp 无法自行提权。要做到真正免点击，需要让 Shizuku 管理器本身以 `system_app`（UID 1000）身份运行，例如用设备所用的 platform 测试密钥签名并声明 `android:uid.system`——这会改变应用签名，需要卸载重装，尚未实施。
- 配置持久化。root 模式下 `/data/user_de/0/...` 对 `system_app` 不可写（`app_data_file` 带 MLS 类别），`shizuku.json` 落盘会失败，只影响「授权列表」跨重启保存。
- 通过 USB ADB 的旧启动路径未回归测试；若当前已有 root 服务在跑，ADB 侧的 starter 因无权 kill 会报错退出，需先在应用里停止服务。

## 5. 为什么「应用内自动启动」在这台机器上做不到

三条独立的硬限制，任何一条都足以挡住，已逐条验证：

1. **能不能调用 anbernicsu 完全由 uid 决定，不看 SELinux 域。** AOSP `com_android_internal_os_Zygote.cpp` 的 `SetUpSeccompFilter()`：
   ```c
   if (uid >= AID_APP_START) { set_app_seccomp_filter(); } else { set_system_seccomp_filter(); }
   ```
   `AID_APP_START` 是 10000。普通应用的 uid 都 ≥ 10000，拿到的是 app 策略，里面禁止 `setgid`（aarch64 系统调用 144），进程被 SIGSYS 直接杀掉。把应用改成 platform 签名只会得到 `platform_app` 域，uid 仍然是 10xxx，一样被杀——这也是为什么厂商自己也得从 UID 1000 的进程中执行 anbernicsu。
2. **拿不到 uid < 10000。** 唯一途径是声明 `android:sharedUserId="android.uid.system"`，但这台是 `ro.debuggable=0` 的版本，AOSP `ReconcilePackageUtils` 会拒绝非预装应用：
   `INSTALL_PARSE_FAILED_BAD_SHARED_USER_ID: Non-preload app ... signed with platform signature and joining shared uid: android.uid.system`
   放行条件二选一：`Build.IS_DEBUGGABLE`（改不了）或在 `/system/etc/sysconfig/package-shareduid-allowlist.xml` 里登记（该文件在只读的 /system，且当前只有 2 条测试条目）。
3. **写不了 /system。** 即使拿到 UID 0（厂商脚本路径），SELinux 里 `system_app` 只有 `capability { chown dac_override dac_read_search fowner fsetid setgid setuid }`，没有 `sys_admin`/写 `system_file` 的权限，`/` 又是 dm-verity 只读挂载。

所以自动启动必须由**不受 app 沙箱约束的 uid < 10000 进程**发起，而这台机器上只有两个：厂商控制中心（uid 1000，只能由 UI 触发，`BootReceiver` 不会跑导入的脚本），和 adbd（uid 2000，需要开机就有 adb 通道）。把 `adb_wifi_enabled` 打开后 adbd 的无线调试端口是随机端口且**不写进任何 app 可读的属性**（`service.adb.tls.port` 为空），Shizuku 只能靠 mDNS 发现，mDNS 需要网络；而 `persist.adb.tcp.port` / `service.adb.tcp.port` 分别属于 `default_prop` / `adbd_config_prop`，`system_app` 没有设置权限（shell 实测 `Failed to set property`），只有 `adbd`/`vendor_init` 能写。

结论：**这台固件上不存在「装个应用就能开机自动启动」的方案**。可选路线只有：保留厂商脚本手动点（离线可用）、打开无线调试让 Shizuku 的无线开机启动在联网时生效、或真正改系统（刷 KernelSU/自制 OTA，风险自负）。

## 6. 回退

卸载本版本、装回原版 APK 即可。服务可用应用内「停止 Shizuku」结束；root 服务由 `anbernicsu` 启动，普通 `adb shell` 无权结束它。
