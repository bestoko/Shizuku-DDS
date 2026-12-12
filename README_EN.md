[中文](README.md) | **English**

# Shizuku for ANBERNIC RG DDS

Start Shizuku as **root** on the **ANBERNIC RG DDS** handheld through the vendor's own `anbernicsu` — no PC, no Wi-Fi, no wireless debugging.

> [!WARNING]
> **Only for the ANBERNIC RG DDS** (Qualcomm SG6275P / Android 16 / firmware V1.5.25). Other devices do not ship `/system/bin/anbernicsu` and this build cannot work there; use the [official Shizuku](https://github.com/RikkaApps/Shizuku) instead.

> [!NOTE]
> There is **no boot autostart**: you have to run the vendor script once after every boot. See [Known limitations](#known-limitations).

## Features

- ✅ Starts `shizuku_server` as UID 0 via the vendor `anbernicsu` (`root u:r:system_app:s0`)
- ✅ Fully offline: no PC, no Wi-Fi, no wireless debugging
- ✅ Fixes the upstream starter's SELinux precheck, which can never pass on this firmware
  (the policy is not queryable, so every query fails like a denial)
- ✅ The server reports its effective uid, so the manager shows "running · root"
- ✅ Third-party clients work (MT Manager receives the binder and starts a root user service)
- ✅ Cold boot verified: after a reboot with Wi-Fi off it still comes up

## Compatibility

| Item | Supported |
| --- | --- |
| Device | ANBERNIC RG DDS (`pineapple`, Qualcomm SG6275P) |
| Firmware | V1.5.25 (Android 16, security patch 2026-04-05, `user/test-keys`) |
| Root | Not required; uses the vendor `/system/bin/anbernicsu` (setuid+setgid root) |
| Launch | Vendor "Control Center → Handheld settings → Advanced → Root scripts" |
| Shizuku version | 13.6.2 (`13.6.2.r1215.506f7080`) |
| Manager package | `moe.shizuku.privileged.api` (same as upstream) |

## Prerequisites

- You can install APKs and your Control Center has "Advanced → Root scripts"
  (the factory build here is `1.0.55_DDS`).
- No bootloader unlock, no flashing, no permanently attached PC.

## Installation

1. Download `shizuku-dds.apk` and `Shizuku.sh` from [Releases](https://github.com/bestoko/Shizuku-DDS/releases).
2. Install the manager (same-signature installs over the old one and keeps data):

   ```sh
   adb install -r shizuku-dds.apk
   ```

   You can also copy the APK to the device and tap it.
3. Import the script: copy `Shizuku.sh` to the device (e.g. `/sdcard/Download/Shizuku.sh`), then open
   "Control Center → Handheld settings → Advanced → Root scripts → Import script" and pick it. It will
   show up under "Script management".

> [!IMPORTANT]
> Importing copies the script into the Control Center's private directory. **If you edit the file on
> shared storage you must import it again**, otherwise the old copy is executed.

## Usage

After every boot (or whenever you want to restart the service):

1. Open "Control Center → Handheld settings → Advanced → Root scripts → Script management".
2. Tap ▶ next to `Shizuku`.
3. Open Shizuku; the home screen shows "running · version 13.6, root".

- **Restarting**: tap "Stop Shizuku" in the overflow menu first, then run the script. The script skips
  itself while `pidof shizuku_server` succeeds.
- **Authorising apps**: Shizuku home → "Authorized apps" → turn the switch on.

## How it works

This device has no `/system/bin/su`; it ships `/system/bin/anbernicsu` (an AOSP `su` clone, setuid+setgid root).

- The Control Center runs imported scripts from a **UID 1000** process (`system_app` domain). That
  domain has `capability { chown dac_override dac_read_search fowner fsetid setgid setuid }`, so
  `anbernicsu`'s `setgid(0)` / `setuid(0)` really succeed and the process becomes **real UID 0**.
- The upstream starter runs `selinux_check_access()` in its UID 0 branch to prove that apps may reach
  the server. On this firmware **no domain** has `security:file write`, so the query itself always
  fails with -1, which is indistinguishable from a denial — every root start aborted. This fork first
  probes with a query of the current context against itself; if even that fails the policy is not
  queryable, so the precheck is skipped and the real binder connection decides (`untrusted_app` and
  `system_app` are both in `appdomain`, and `(allow appdomain appdomain (binder (call transfer)))`
  already permits it).
- Supporting changes: report the **effective uid** to clients (otherwise a root server looks
  non-root), use it for the `AttributionSource`, and resolve `shizuku.json` in a writable directory.

The full evidence chain (SELinux policy, AOSP source references, device logs) is in [`DDS-ROOT.md`](DDS-ROOT.md) (Chinese).

> Note: **the Shizuku app itself cannot call anbernicsu.** Android selects its seccomp filter by uid
> (`uid >= AID_APP_START(10000)` gets the app filter), and the app filter forbids `setgid`, so the
> process is killed with SIGSYS. That is why the in-app "start (root)" button always fails here and
> points you at the vendor script instead.

## Known limitations

- **No boot autostart**: an app cannot reach `uid < 10000` (seccomp is uid-based), and
  `android:sharedUserId="android.uid.system"` is only allowed for preloaded apps on a
  non-debuggable build (the allowlist lives on the read-only system partition).
  See section 5 of `DDS-ROOT.md`.
- **The authorised app list is not persisted across reboots**: `system_app` cannot write the manager's
  `app_data_file`, so saving `shizuku.json` fails. In root mode clients are granted implicitly, so
  this has no functional impact.
- **The USB ADB start path was not regression-tested.** Note that the starter on that path cannot
  kill an existing root server and will abort — stop Shizuku in the app first.
- Verified on firmware V1.5.25 only; a vendor update may change `anbernicsu`'s behaviour.

## Troubleshooting

1. Check whether the script ran (log tag `TangShizuku`):

   ```sh
   adb logcat -d -s TangShizuku:*
   ```

   A good run prints `start uid=0`, `info: root mode, uid=0 euid=0` and
   `info: shizuku_starter exit with 0`.
2. Check whether the server is up:

   ```sh
   adb shell 'ps -A -o USER,PID,LABEL,NAME | grep shizuku'
   ```

   Expect `root ... u:r:system_app:s0 shizuku_server`.
3. Common cases:
   - Nothing happens on ▶: make sure the entry in "Script management" is the copy you just imported.
   - `fatal: can't kill ... please try to stop existing Shizuku`: stop Shizuku in the app, then run the script.
   - The manager says "not running" while the process exists: kill and reopen the manager, or reboot and run the script again.

## Repository layout and changes

| Path | Contents |
| --- | --- |
| `shizuku-dds.apk` | Prebuilt manager (same file as the release asset) |
| `dds/Shizuku.sh` | Script executed by the vendor Root scripts feature |
| `DDS-ROOT.md` | Technical details and evidence (Chinese) |
| `manager/src/main/jni/starter.cpp` | Treat euid 0 as root; trust the SELinux precheck only when it is queryable |
| `manager/.../starter/DdsVendorSu.kt` | Detects and uses `/system/bin/anbernicsu` |
| `manager/.../starter/StarterActivity.kt` | Root start tries the vendor su first, falls back to libsu |
| `manager/.../utils/EnvironmentUtils.kt` | `isRooted()` also accepts anbernicsu |
| `server/.../ShizukuService.java`, `server/.../api/IContentProviderUtils.java` | Report / use the effective uid |
| `server/.../ShizukuConfigManager.java` | `shizuku.json` resolves to a writable directory |
| `manager/src/main/res/values*/strings.xml` | DDS specific messages |

Build: JDK 21 + Android SDK 37 + NDK 29, `./gradlew :manager:assembleDebug`. Exact commands are in `DDS-ROOT.md`.

## Acknowledgements

- [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku) — the upstream project this repository forks.
- [HSSkyBoy/Shizuku](https://github.com/HSSkyBoy/Shizuku) — the version this fork is based on (`96f09290`).
- [Nk-Be/Shizuku-API](https://github.com/Nk-Be/Shizuku-API) — the `api/` submodule.
- [topjohnwu/libsu](https://github.com/topjohnwu/libsu) — standard root shell support (unused here, kept as a fallback).

## License

Same as upstream, see [`LICENSE`](LICENSE).
