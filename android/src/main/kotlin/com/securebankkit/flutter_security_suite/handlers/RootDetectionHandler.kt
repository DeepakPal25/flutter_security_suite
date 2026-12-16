package com.securebankkit.flutter_security_suite.handlers

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import java.io.File

/**
 * Detects whether the Android device is rooted.
 *
 * Checks (any one positive means "rooted"):
 *  - su binaries at well-known paths and on every `PATH` directory
 *  - Magisk / KernelSU / APatch artefacts
 *  - busybox binaries
 *  - root-management and root-cloaking apps (via PackageManager)
 *  - test-keys in build tags
 *  - dangerous system properties (`ro.debuggable=1`, `ro.secure=0`)
 *  - system partitions mounted read-write
 *  - SELinux in permissive mode
 *
 * No shell commands are executed: everything is read through the file
 * system, PackageManager or system properties.
 *
 * Note: On Android 11+ (API 30+) the package names must be declared in the
 * app's merged AndroidManifest.xml under <queries>. The library's
 * AndroidManifest already includes these declarations, which are merged
 * automatically by the Gradle build system.
 */
class RootDetectionHandler(private val context: Context) {

    fun isDeviceRooted(): Boolean {
        return checkSuBinaries() ||
            checkSuOnPath() ||
            checkMagiskArtifacts() ||
            checkBusybox() ||
            checkDangerousApps() ||
            checkRootCloakingApps() ||
            checkTestKeys() ||
            checkDangerousProps() ||
            checkRwSystemMounts() ||
            checkSelinuxPermissive()
    }

    private fun checkSuBinaries(): Boolean {
        val paths = listOf(
            "/system/app/Superuser.apk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/system/sd/xbin/su",
            "/system/bin/failsafe/su",
            "/data/local/su",
            "/su/bin/su",
            "/system/bin/.ext/su",
            "/system/usr/we-need-root/su",
            "/cache/su",
            "/data/su",
            "/dev/su",
            "/vendor/bin/su",
            "/odm/bin/su",
            "/product/bin/su",
        )
        return paths.any { exists(it) }
    }

    /** `su` (or Magisk's `magisk` binary) in any directory listed in PATH. */
    private fun checkSuOnPath(): Boolean {
        val path = System.getenv("PATH") ?: return false
        return path.split(':')
            .filter { it.isNotBlank() }
            .any { dir -> exists("$dir/su") || exists("$dir/magisk") }
    }

    /**
     * Files left by Magisk, KernelSU and APatch. Most live under /data/adb,
     * which is normally unreadable by apps, so a hit there means the
     * sandbox is already weakened; the /sbin and /dev paths are visible on
     * older Magisk versions.
     */
    private fun checkMagiskArtifacts(): Boolean {
        val paths = listOf(
            "/sbin/.magisk",
            "/sbin/.core/mirror",
            "/sbin/.core/img",
            "/sbin/magisk",
            "/cache/.disable_magisk",
            "/cache/magisk.log",
            "/dev/.magisk.unblock",
            "/data/adb/magisk",
            "/data/adb/magisk.img",
            "/data/adb/magisk.db",
            "/data/adb/modules",
            "/data/adb/ksu",
            "/data/adb/ksud",
            "/data/adb/ap",
            "/data/adb/apd",
            "/init.magisk.rc",
            "/system/etc/init/magisk",
        )
        return paths.any { exists(it) }
    }

    private fun checkBusybox(): Boolean {
        val dirs = listOf(
            "/sbin/",
            "/system/bin/",
            "/system/xbin/",
            "/system/sd/xbin/",
            "/system/bin/failsafe/",
            "/data/local/xbin/",
            "/data/local/bin/",
            "/data/local/",
            "/su/bin/",
            "/vendor/bin/",
        )
        val pathDirs = System.getenv("PATH")
            ?.split(':')
            ?.filter { it.isNotBlank() }
            ?.map { if (it.endsWith("/")) it else "$it/" }
            .orEmpty()
        return (dirs + pathDirs).distinct().any { exists("${it}busybox") }
    }

    private fun checkDangerousApps(): Boolean = anyPackageInstalled(ROOT_MANAGEMENT_PACKAGES)

    private fun checkRootCloakingApps(): Boolean = anyPackageInstalled(ROOT_CLOAKING_PACKAGES)

    private fun checkTestKeys(): Boolean {
        val buildTags = android.os.Build.TAGS
        return buildTags != null && buildTags.contains("test-keys")
    }

    /**
     * `ro.debuggable=1` lets `adb root` and any app be debugged;
     * `ro.secure=0` runs adbd as root. Neither is set on production
     * (user) builds.
     */
    private fun checkDangerousProps(): Boolean {
        return systemProperty("ro.debuggable") == "1" ||
            systemProperty("ro.secure") == "0"
    }

    /**
     * Parses /proc/mounts and reports system partitions mounted read-write,
     * which only happens after they were remounted by root. The rootfs "/"
     * of older non-system-as-root devices is legitimately rw and is ignored.
     */
    private fun checkRwSystemMounts(): Boolean {
        val sensitive = setOf(
            "/system",
            "/system/bin",
            "/system/sbin",
            "/system/xbin",
            "/vendor",
            "/vendor/bin",
            "/product",
            "/sbin",
            "/etc",
        )
        val lines = try {
            File("/proc/mounts").readLines()
        } catch (_: Exception) {
            return false
        }
        return lines.any { line ->
            // <device> <mount point> <fs type> <options> <dump> <pass>
            val parts = line.split(' ')
            if (parts.size < 4) return@any false
            val mountPoint = parts[1]
            val options = parts[3].split(',')
            mountPoint in sensitive && "rw" in options
        }
    }

    /**
     * SELinux in permissive mode disables most of the Android sandbox and
     * is a common side-effect of rooting. On many recent devices the
     * enforce file is unreadable to apps; an unreadable file is treated as
     * enforcing.
     */
    private fun checkSelinuxPermissive(): Boolean {
        val enforce = try {
            File("/sys/fs/selinux/enforce").readText().trim()
        } catch (_: Exception) {
            null
        }
        if (enforce == "0") return true
        return systemProperty("ro.boot.selinux") == "permissive" ||
            systemProperty("ro.build.selinux") == "0"
    }

    // ── Helpers ─────────────────────────────────────────

    private fun anyPackageInstalled(packages: List<String>): Boolean {
        val pm = context.packageManager
        return packages.any { pkg ->
            try {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
    }

    private fun exists(path: String): Boolean = try {
        File(path).exists()
    } catch (_: SecurityException) {
        false
    }

    companion object {
        /** Root managers / superuser apps. Keep in sync with <queries>. */
        val ROOT_MANAGEMENT_PACKAGES = listOf(
            "com.noshufou.android.su",
            "com.noshufou.android.su.elite",
            "eu.chainfire.supersu",
            "com.koushikdutta.superuser",
            "com.thirdparty.superuser",
            "com.yellowes.su",
            "com.topjohnwu.magisk",
            "io.github.vvb2060.magisk",
            "io.github.huskydg.magisk",
            "me.weishu.kernelsu",
            "me.bmax.apatch",
            "com.kingroot.kinguser",
            "com.kingo.root",
            "com.smedialink.oneclickroot",
            "com.zhiqupk.root.global",
            "com.alephzain.framaroot",
        )

        /** Apps that hide root or hook the runtime. Keep in sync with <queries>. */
        val ROOT_CLOAKING_PACKAGES = listOf(
            "com.devadvance.rootcloak",
            "com.devadvance.rootcloakplus",
            "de.robv.android.xposed.installer",
            "org.lsposed.manager",
            "com.saurik.substrate",
            "com.zachspong.temprootremovejb",
            "com.amphoras.hidemyroot",
            "com.amphoras.hidemyrootadfree",
            "com.formyhm.hiderootPremium",
            "com.formyhm.hideroot",
            "com.tsng.hidemyapplist",
            "com.github.capntrips.kernelflasher",
        )

        /**
         * Reads a system property via the hidden android.os.SystemProperties
         * class. Returns null when it cannot be read.
         */
        @SuppressLint("PrivateApi")
        fun systemProperty(name: String): String? = try {
            val clazz = Class.forName("android.os.SystemProperties")
            val get = clazz.getMethod("get", String::class.java)
            (get.invoke(null, name) as? String)?.takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        }
    }
}
