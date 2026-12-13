# S21 bring-up: recovery timeline and provenance

A factual record of how one Galaxy S21 5G (SM-G991B, Exynos 2100, codename `o1s`) reached a first Android boot on RestlessOS, and what the local evidence can and cannot show. Dates come from the retained artifacts and logs. File names, sizes and hashes are listed separately in [`../SOURCES.md`](../SOURCES.md); no hashes are repeated here.

## Status at release

- Android 17, build `2026110200`, `sys.boot_completed=1`.
- Kernel `5.4.242-Hari-v5.2-AOSP-GSI`; boot reason `reboot,factory_reset`.
- The bootloader was unlocked by the owner before any modification and has not been relocked by this work. Boot properties do not prove lock state in either direction.
- RestlessOS is an unofficial, unaffiliated Android 17 GSI fork, not an official GrapheneOS port.
- The installed system is a generic image on the existing vendor stack. No device-specific LineageOS system image was installed.

## Timeline

| Date | Event |
|---|---|
| December 11–12 | Stock Android 15 / One UI 7 was in place and the bootloader was locked. Recovery images flashed while locked reached 100% and then failed session confirmation. The Intel/Rosetta Heimdall build produced USB session errors. A generic ARM ISO was ruled out: no S21 kernel, drivers or boot packaging. |
| December 12, early | The owner unlocked the bootloader through the physical device-unlock flow; starting Download Mode through the running system did not expose that flow. Native Apple Silicon Heimdall 2.0.2 ended sessions cleanly. OrangeFox R12.0 (unofficial, TWRP-based) went to the recovery partition with a verification-disabled vbmeta, and the phone booted it. |
| December 12 | Dynamic partitions were mapped and fastbootd was used to resize and write the 2.9 GB RestlessOS image to the logical system partition in twelve sparse chunks (about 89 s). The partition mounted in recovery and contained an Android 17 userspace. |
| December 12 | User data was erased and then formatted as F2FS from recovery, because erasing alone left an unmountable block. This made storage usable but did not produce an Android boot. |
| December 12 | Boot attempts: a HariKernel v5.2 AOSP-GSI image repacked with AnyKernel3 did not boot during these attempts; reboots returned to recovery, with the recovery boot mode and a user-requested reboot reason. Clearing `misc` changed nothing. Zeroing the recovery partition sent the phone to Download Mode with a boot-load failure and invalid-magic report. A TWRP GSI fix was inspected and found to contain vendor audio and property files only.  |
| December 12, later | The existing recovery and `misc` readbacks were retained locally. A recovery restore also rewrote VBMETA. |
| December 13 | After verifying local backups of boot, vendor boot, DTBO, vbmeta and vbmeta_system, only recovery was replaced with the October 6 `o1s` Lineage recovery. Its readback matched. The owner performed a factory reset there. No LineageOS system package was installed; boot, vendor and system were not rewritten. |
| December 13 | The owner reported the first Android boot. After USB authorization we verified the running build, kernel and completion properties and provisioned the apps. |

## Provenance of retained artifacts

| Artifact | Role |
|---|---|
| RestlessOS 17.0.0 GSI archive and checksum file | The system image written to the logical system partition; archive matched its published digest. |
| OrangeFox R12.0 recovery image | Recovery used for flashing, formatting, mounting and log capture during the failed attempts. |
| HariKernel v5.2 AOSP-GSI archive | Early attempts returned to recovery. The eventual running kernel identifies itself as Hari v5.2 AOSP-GSI. |
| Disabled-verification vbmeta image | Flashed with the custom recovery in the early attempts; a VBMETA write also accompanied the later recovery restore, so its final state is not established by local evidence. |
| Recovery readback image | Byte copy of the OrangeFox recovery read back from the phone. |
| `misc` readback image | Byte copy taken before the `misc` clearing attempt. |
| October 6 Lineage recovery tar and extracted image | The image was the only partition payload used in the final recovery change. The backups were read from this phone, not from that release. |
| Lineage system package | Downloaded and retained complete; never installed. |
| Off-device fix package | Inspected only; contains vendor audio and property files, not a boot-image fix. |

## What the evidence supports

- A custom recovery can be written and booted on this unit while the bootloader is unlocked.
- A generic Android 17 system image can be written to the logical system partition and later mounted there.
- The October 6 Lineage recovery configuration and a factory reset preceded the first boot, and a new boot image was not part of that attempt. This weakens the earlier theory that the bootloader rejected the repacked boot image.
- The phone reached a normal Android boot, not just a recovery session: the observed build, kernel and completion properties are consistent with that, and the boot reason records a reset.

## What the evidence does not support

- It does not identify which single change caused the boot. The recovery swap, the reset and the reboot were not isolated experiments.
- It does not prove the boot image, vendor image or system image is correct or stable, only that this combination started once.
- It does not prove the bootloader is relocked, nor that any particular install method was used.
- It does not establish working telephony, VoLTE, eSIM, camera, microphone, audio, or Wi-Fi reliability. Android reported charging over USB; long-term charging and power behavior were not tested.
- It does not show that the earlier boot-header rejection hypothesis was false, only that it is no longer needed to explain this boot.

## Limits of diagnosis

- One device, one owner-performed reset, no control group and no repeat run. Some timestamps are file modification times, not console timestamps.
- Evidence is recovery-side logs and readback checks plus a small set of properties read from the running system. No successful-boot kernel log was retained.
- Recovery logs show the recovery boot mode and reboot reason; they cannot show why the bootloader selected one image over another.
- Partition contents outside the ones named above were not inspected, so a boot-control mechanism outside them cannot be excluded.
- The device identifiers, raw logs and backup images behind this account are deliberately not published here.

For public inputs, sizes and digests (not private readbacks), see [`../SOURCES.md`](../SOURCES.md).
