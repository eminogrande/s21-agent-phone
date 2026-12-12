# S21 bring-up: verified facts, failures, and safe next steps

This document is the implementation handoff for the connected Galaxy S21. It separates what was observed from what is still a hypothesis. Read it before touching the phone.

## 1. Current device state

| Item | Value |
|---|---|
| Device | Samsung Galaxy S21 5G, SM-G991B, Exynos 2100 |
| Codename | `o1s` |
| Serial | `R5CR701K92J` |
| Firmware before modifications | `G991BXXSJHZC2`, Android 15, One UI 7 |
| Bootloader | Unlocked by owner; owner observed `OEM LOCK: OFF (U)` |
| Verified boot state | `orange` |
| Current boot target | OrangeFox recovery |
| Recovery | OrangeFox R12.0 unofficial `o1s`, ChicletKernel TWRP base |
| Boot partition | HariKernel v5.2 AOSP-GSI image |
| System logical partition | RestlessOS 17.0.0 GSI, confirmed mountable |
| User data | Wiped during work; no user content is expected |
| USB | Connected and visible to ADB in recovery |

The owner wants the phone left in this unlocked, connected state. Do not relock it, wipe `EFS`, or continue destructive experiments without a baseline plan.

## 2. What worked

### Bootloader unlock

The correct sequence was the physical Samsung device-unlock flow:

1. Enable OEM unlocking in Android developer options.
2. Power off.
3. Hold Volume Up + Volume Down while connecting USB.
4. At the warning screen, long-press Volume Up for device-unlock mode.
5. Confirm with Volume Up.
6. Press Power/Side at the unlock-confirmation screen.

ADB-started Download Mode did not expose the unlock option. Downloading through `adb reboot download` produced ordinary Odin mode only.

### Heimdall flashing

- Intel/ Rosetta Heimdall 2.2.2 failed to close Samsung USB sessions.
- Native Apple Silicon Heimdall 2.0.2 worked and ended sessions cleanly.
- With the bootloader locked, uploads reached 100% and then failed session confirmation.
- After unlock, OrangeFox and a disabled-vbmeta image flashed cleanly to `RECOVERY` and `VBMETA`.
- The phone entered OrangeFox after a correct recovery boot-key sequence.

### Dynamic partitions

- `super` exists on `/dev/block/sda28`.
- Logical `system`, `vendor`, and `product` map to `dm-0`, `dm-1`, and `dm-2`.
- OrangeFox exposes fastbootd.
- `fastboot flash system` resized and wrote a 2.9 GB RestlessOS image in 12 sparse chunks successfully.
- The resulting system partition mounted in recovery and contained an Android 17 userspace.

### User data formatting

- `fastboot erase userdata` only cleared the block.
- OrangeFox could not mount the raw block.
- `make_f2fs -f /dev/block/sda34` created a valid filesystem.
- This is a recovery operation, not proof that Android completed a normal boot.

## 3. What did not work

| Attempt | Result | Lesson |
|---|---|---|
| Generic Omarchy/ARM ISO | No S21 kernel, drivers, or boot packaging | Never use a generic ISO for this phone |
| Treating RestlessOS as an official GrapheneOS port | It is an unofficial, unaffiliated GSI fork | Do not imply upstream security guarantees |
| Flashing recovery while locked | Session-end failure, stock recovery returned | Verify `OEM LOCK: OFF (U)` first |
| Intel Heimdall under Rosetta | USB session errors | Use native arm64 Heimdall |
| AnyKernel3 HariKernel repack | Boot continued to land in recovery | Samsung boot-image compatibility was not established |
| Zeroing the recovery partition | Phone went to Download Mode, reported boot-load failure/invalid magic | Do not remove recovery as a debugging step |
| Clearing `misc` | No normal Android boot resulted | The recovery boot was not caused by a stale BCB |
| TWRP AIO GSI fix | Contains vendor audio/property files only | It is not a boot-image fix |
| Repeatedly flashing | No additional information gained | Stop after two identical failures |

## 4. Why RestlessOS is not considered proven

RestlessOS was successfully written to the `system` logical partition and identified by OrangeFox as an Android 17 custom ROM. That is not the same as a completed Android boot.

No Android userspace boot was observed:

- the running kernel was always the OrangeFox recovery kernel;
- every reboot landed in recovery;
- the kernel command line showed `bootmode=2`;
- recovery logs showed `SecReboot(userrequested,recovery)`;
- no `sys.boot_completed=1` state was observed on Android;
- after recovery was erased, the bootloader did not fall through to a successful boot from `boot`.

### Leading hypothesis: boot-image rejection

A frontier-model diagnostic found:

- the OrangeFox recovery image uses Samsung boot-header v2 layout and boots;
- the AnyKernel-repacked HariKernel boot image uses header v3 / GKI layout;
- both images contain `SEANDROIDENFORCE`;
- the boot image has an AVB footer;
- `vbmeta` contains disabled-verification flags.

Samsung's bootloader may reject the repacked boot image and fall back to the valid recovery image. Erasing recovery would then leave no loadable image and explain the boot-load failure.

This remains a **hypothesis**, not a confirmed root cause. It must be tested with a known-good, device-specific boot image and a recovery that the target ROM supports.

### Alternative hypotheses

1. The boot image requires a Samsung-specific header, footer, or vendor-boot relationship that AnyKernel3 did not preserve.
2. The local inference/GSI path requires a different `vendor_boot` or boot configuration than this firmware provides.
3. Recovery was still selected by a boot-control mechanism outside the partitions inspected.
4. RestlessOS's generic system image is incompatible with this device's current vendor stack even with a valid boot image.

## 5. Device-specific evidence and documentation to verify

The community documentation for `o1s` says that when a ROM fails to boot after TWRP or OrangeFox, the ROM's own recovery should be tried before declaring the ROM broken. The iodé maintainer separately recommends a device-specific build over a GSI for this device.

Both statements are leads, not proof. The next implementer should read the exact release thread for the chosen baseline and follow its recovery and install method.

## 6. Safe implementation baseline

### Do

1. Keep the phone connected and unlocked.
2. Preserve every image in `artifacts/` and verify checksums before reuse.
3. Choose one device-specific `o1s` LineageOS build.
4. Verify source, release identity, hash, and install instructions.
5. Use the recovery required by that exact build.
6. Prove normal Android boot before building the agent.
7. Save logs from every boot attempt.
8. Test the agent app on a known-good Android device before custom-ROM integration.

### Do not

- Do not flash another generic GSI as the baseline.
- Do not erase `EFS`, `param`, `persist`, `vbmeta_system`, or `misc` casually.
- Do not flash images for `o1q`, `t2s`, `p3s`, or another S21 variant.
- Do not relock the bootloader with custom partitions.
- Do not claim Samsung/GrapheneOS-level security.
- Do not delete recovery or vendor partitions to force a boot.

## 7. Boot proof checklist

A real Android boot is proven only when all of these are true:

```sh
adb shell getprop sys.boot_completed
# 1

adb shell getprop ro.build.display.id
# identifies the intended build

adb shell getprop ro.orangefox.boot
# empty on normal Android

adb shell uname -r
# kernel from the intended ROM, not ChicletKernel recovery

adb shell getprop ro.boot.bootmode
# normal boot mode, not recovery
```

Also verify Wi-Fi, USB, charging, display, touch, camera, microphone, and reboot persistence. A boot animation alone is not proof.

## 8. Artifacts retained locally

These are intentionally git-ignored because they contain large images and device-specific state.

| File | SHA-256 |
|---|---|
| `RestlessOS-arm64-ab-17.0.0-202611021750.img.xz` | `321e4834585876c3f4e78a93f5ea2176046958cf0292aec3ffc09936f237e81a` |
| `OrangeFox-R12.0-Unofficial-o1s.img` | `b49725fa1cfe209c8f69d31714fb68f1d804edbfc9221239b837afff3058ac24` |
| `vbmeta_disabled.img` | `e9f0f23cf362fd9ed921ef7da04716e987370949cef7480d26afc60fd761bf5b` |
| `HariKernel_v5.2_AOSP-GSI_o1s.zip` | `6ee6a6b746cef7ce387853442b4dc3da1d79bdc5ad6a23eef3d42bedbab2dd9d` |
| `recovery-backup.img` | `0895ee67aaca2e28296fa3a1abfd8965792da81c7afdb2bb1c0aae01ffccf648` |
| `misc-backup.img` | `6c584ea71d4d62cab3429827f9e92dffd2b53c0f723f2508b47288d94c5f1d48` |

The RestlessOS archive also matched its published SHA-512 checksum. The original `recovery-backup.img` is the OrangeFox recovery read back from the phone.

## 9. Open technical questions

- Which device-specific `o1s` build is the correct baseline?
- Does the target ROM ship its own boot image and recovery?
- Is HariKernel necessary for the chosen build, or does it conflict with it?
- Which recovery does the chosen build require?
- Does the target build support VoLTE, eSIM, camera, and modem on this firmware?
- Can a custom build provide a privileged agent service without root?
- What is the thermal and battery impact of continuous local inference?
- Is the correct path a product on stock/LineageOS first, then a custom ROM later?
