[中文](README.md) | **English**

# Shizuku for ANBERNIC RG DDS

[Download APK](https://github.com/bestoko/Shizuku-DDS/releases/latest/download/shizuku-dds.apk) · [Stock firmware script](https://github.com/bestoko/Shizuku-DDS/releases/latest/download/Shizuku.sh) · [Releases](https://github.com/bestoko/Shizuku-DDS/releases)

This fork targets RG DDS (pineapple, Android 16). Both methods work offline.

## Install or upgrade

Install shizuku-dds.apk or run `adb install -r shizuku-dds.apk`. Updating from the previous DDS build preserves grants. Other builds with the same package name (moe.shizuku.privileged.api) and different signatures cannot be updated in place. Uninstalling clears data and grants.

### Standard root

1. Grant **Shizuku** root in KernelSU, KernelSU-Next or your su manager. A grant to ADB Shell alone is insufficient.
2. Start Shizuku using the rooted device option and check that it reports root.
3. Enable root startup on boot. Avoid running the vendor script or another startup job in parallel.
4. Authorize the launcher or other clients in Shizuku.

### Stock firmware without standard root

1. Save Shizuku.sh to Downloads.
2. Open Control Center → Handheld settings → Advanced → Root scripts → Import and select the file.
3. After each boot, tap ▶ next to Shizuku in Script management. Check the status in Shizuku. Import updated scripts again because Control Center stores a private copy.

On stock V1.5.25 the sandbox blocks setgid when a regular APK invokes anbernicsu. The manager directs you to Control Center. Direct vendor execution requires a suitable system identity. See the [stock firmware notes in Chinese](DDS-ROOT.md).

## Troubleshooting

LOCKED_BOOT_COMPLETED and BOOT_COMPLETED can arrive before Binder registration finishes. Duplicate servers may cause `unable to find token` and prevent the launcher from closing apps. Automatic requests are serialized. A successful command suppresses duplicate automatic starts for 10 seconds. Failed commands can be retried. An authorized su command failure never triggers a second vendor launch.

Run `adb shell pidof shizuku_server` and expect one PID. If two old servers remain, reboot after upgrading. If none appear, check root grants and boot settings or follow the stock instructions. Use `adb logcat -s TangShizuku` for script logs.

## Build and verification

The bundled APK is `13.6.2.r1221.7c328b77` from [7c328b77](https://github.com/bestoko/Shizuku-DDS/commit/7c328b77). Initialize submodules and run `./gradlew :manager:assembleDebug` with JDK 21. Local builds use your own signing key.

Verified on RG DDS with KernelSU-Next after reboot. Two broadcasts produced one server and the launcher closed a test app. The stock script is unchanged and was not retested on unrooted firmware for this release.

## Acknowledgements

- [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku) — the upstream project this repository forks.
- [HSSkyBoy/Shizuku](https://github.com/HSSkyBoy/Shizuku) — the version this fork is based on (`96f09290`).
- [Nk-Be/Shizuku-API](https://github.com/Nk-Be/Shizuku-API) — the `api/` submodule.
- [topjohnwu/libsu](https://github.com/topjohnwu/libsu) — standard root shell support.

## License

Same as upstream, see [`LICENSE`](LICENSE).
