# Marble Bypass

Marble Bypass lets you request bypass charging and resume normal charging from an Android app or a Quick Settings tile. It is designed for rooted POCO F5 and Redmi Note 12 Turbo phones running a compatible kernel.

**Author** Sakthi · [MIT License](LICENSE)

**Experimental v1.0** · Android 13 or later · Root required

The app shows the charging flag reported by the kernel. That flag alone cannot confirm electrical isolation of the battery. The command checks have been tested with simulated files. The APK has yet to be tested on a physical phone.

## Download v1.0 beta

[Download APK](https://github.com/sakthibalank-f/Marble-Bypass/raw/refs/heads/main/downloads/v1/MarbleBypass.apk) · [Source ZIP](https://github.com/sakthibalank-f/Marble-Bypass/raw/refs/heads/main/downloads/v1/MarbleBypass-source.zip) · [SHA-256 checksums](https://github.com/sakthibalank-f/Marble-Bypass/blob/main/downloads/v1/SHA256SUMS.txt)

## Before you install

- Confirm your device reports `marble` or `marblein` and your kernel supports the Xiaomi `smart_chg` interface described below. A matching model name alone is insufficient.
- Review [the root commands](src/in/sakthi/marblebypass/Policy.java) before granting access. Keep SELinux enforcing and use a restricted root profile where possible.
- Avoid using other charging controllers at the same time. Resuming can clear another controller’s request.
- The beta APK uses a one-time signing key. Future builds with a different key require uninstalling this version first. **Resume charging and verify it works before revoking root or uninstalling.**

## Using the app

1. Tap **Check access** and approve the root request if you trust the build. Opening the app leaves charging unchanged.
2. Connect USB power and tap **Enable bypass**. For quick access, tap **Add Quick Settings tile** or add the tile through the system tile editor.
3. Tap the tile while the phone is unlocked to toggle the request. Use **Refresh status** to check for changes made outside the app.
4. Tap **Resume charging** when finished. Closing the app can leave the request active. If a command times out, check the status and battery current before trying again.

## How the control works

On the supported interface, commands and reported values have different meanings.

| Action | Value written to `smart_chg` | Expected readback |
| --- | --- | --- |
| Request bypass with USB power connected | `3` | `2` |
| Clear the request and resume charging | `2` | `0` |

A reading of `0` means the request is clear. It does not establish a universal factory default. The app never writes `0`.

To inspect the device in a root-capable terminal without changing charging, run

```sh
su -c 'getprop ro.product.device; getenforce; ls -Zd /sys/class/qcom-battery/smart_chg; cat /sys/class/qcom-battery/smart_chg'
```

If the app becomes unavailable after enabling bypass, use the following recovery command **only if you have verified the same kernel interface and command meanings**. Then check the readback and confirm normal charging resumes.

```sh
su -c 'echo 2 > /sys/class/qcom-battery/smart_chg'
```

## Security and limitations

The app checks for UID 0, enforcing SELinux, a root process context in the expected format, and the node label `u:object_r:vendor_sysfs_battery_supply:s0` used on the targeted ArcvelleOS build. Unknown readbacks block writes. These checks cannot establish how tightly the root process is confined. The label can also apply to other battery files.

The app uses fixed commands and paths. It requests no Android permissions, keeps no persistent root shell, and makes no changes to file permissions or SELinux policy. Android protects tile binding with `BIND_QUICK_SETTINGS_TILE`. Root access is a separate, powerful grant.

Ofc use at your own risk.

## Build and test

Use Linux with JDK 21, Python 3, zip, Android SDK Platform 36 and Build Tools 36.0.0. Set `ANDROID_HOME` to the SDK directory.

```sh
python3 test/check.py
./build.sh
```

The unsigned APK is written to `build/unsigned.apk`. To sign your own builds, store your keystore outside the repository and back it up securely. Generate a key only once, then reuse it for updates.

```sh
keytool -genkeypair -keystore "$HOME/marble-release.p12" -alias marble -keyalg RSA -keysize 3072 -validity 10000
KEYSTORE="$HOME/marble-release.p12" ./build.sh
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --verbose --print-certs build/MarbleBypass.apk
```

## Verify the v1.0 beta

| SHA-256 | Digest |
| --- | --- |
| MarbleBypass.apk | `4fe58bcb016deda62ff5a46fa65ca74c9afa995bcccced6339fc80f1ade365d1` |
| Signing certificate | `4a6aa939f0cfb9c6ae18dc5655b842662ac3e82cac76694491d61dc02ea20269` |

## References

- [ArcvelleOS SELinux labels](https://github.com/ArcvelleOS/android_device_xiaomi_sm8450-common/blob/vertex/sepolicy/vendor/genfs_contexts)
- [ArcvelleOS charging module](https://github.com/ArcvelleOS/android_device_xiaomi_marble-kernel/blob/3428b49c29bc4469ee5270c35215cb768e626653/vendor_dlkm/qti_battery_charger_main.ko)
- [Related implementation for the same phone on a different kernel](https://github.com/tgiraud2007/android_kernel_xiaomi_sm8450-6.6/commit/f6bd1f172607978ca0beaed6412c6af0cebb2aa5)
- [KernelSU app profiles](https://kernelsu.org/guide/app-profile.html)
