package com.securebankkit.flutter_security_suite.handlers

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Process
import android.provider.Settings

/**
 * Reports properties of the device environment that are not root, but that
 * raise the risk of tampering:
 *
 *  - Developer options enabled
 *  - USB debugging (ADB) enabled
 *  - Mock locations in use / a mock-location app allowed
 *  - App installed on external (adoptable / SD) storage
 *
 * None of these checks need a runtime permission. The mock-location check
 * additionally inspects the last known location only when the host app has
 * already been granted a location permission.
 */
class DeviceEnvironmentHandler(private val context: Context) {

    fun isDeveloperModeEnabled(): Boolean =
        globalSettingEnabled(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED)

    fun isUsbDebuggingEnabled(): Boolean =
        globalSettingEnabled(Settings.Global.ADB_ENABLED)

    /**
     * Heuristic mock-location detection:
     *  1. A known fake-GPS app is installed and has been selected as the
     *     mock-location app (AppOps OPSTR_MOCK_LOCATION is allowed for it).
     *  2. If the host app already holds a location permission, any last
     *     known location reported as mock.
     */
    fun isMockLocationEnabled(): Boolean {
        return isMockLocationAppSelected() || isLastKnownLocationMock()
    }

    fun isOnExternalStorage(): Boolean {
        val flags = context.applicationInfo.flags
        return (flags and ApplicationInfo.FLAG_EXTERNAL_STORAGE) != 0
    }

    // ── Helpers ─────────────────────────────────────────

    private fun globalSettingEnabled(name: String): Boolean = try {
        Settings.Global.getInt(context.contentResolver, name, 0) != 0
    } catch (_: Exception) {
        false
    }

    private fun isMockLocationAppSelected(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val pm = context.packageManager
        return MOCK_LOCATION_PACKAGES.any { pkg ->
            try {
                @Suppress("DEPRECATION")
                val uid = pm.getApplicationInfo(pkg, 0).uid
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_MOCK_LOCATION, uid, pkg)
                } else {
                    @Suppress("DEPRECATION")
                    appOps.checkOpNoThrow(AppOpsManager.OPSTR_MOCK_LOCATION, uid, pkg)
                }
                mode == AppOpsManager.MODE_ALLOWED
            } catch (_: PackageManager.NameNotFoundException) {
                false
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun hasLocationPermission(): Boolean {
        val pid = Process.myPid()
        val uid = Process.myUid()
        return context.checkPermission(Manifest.permission.ACCESS_FINE_LOCATION, pid, uid) ==
            PackageManager.PERMISSION_GRANTED ||
            context.checkPermission(Manifest.permission.ACCESS_COARSE_LOCATION, pid, uid) ==
            PackageManager.PERMISSION_GRANTED
    }

    @Suppress("MissingPermission")
    private fun isLastKnownLocationMock(): Boolean {
        if (!hasLocationPermission()) return false
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return try {
            lm.getProviders(true).any { provider ->
                val location = try {
                    lm.getLastKnownLocation(provider)
                } catch (_: SecurityException) {
                    null
                }
                location != null && isMock(location)
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun isMock(location: Location): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            location.isMock
        } else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }

    companion object {
        /** Popular fake-GPS apps. Keep in sync with <queries> in the manifest. */
        val MOCK_LOCATION_PACKAGES = listOf(
            "com.lexa.fakegps",
            "com.incorporateapps.fakegps.fre",
            "com.blogspot.newapphorizons.fakegps",
            "com.theappninjas.gpsjoystick",
            "com.theappninjas.fakegpsjoystick",
            "com.fakegps.mock",
            "com.rosteam.gpsemulator",
            "com.evezzon.fakegps",
            "com.gsmartstudio.fakegps",
            "com.hopefactory2021.fakegpslocation",
            "com.just4funtools.fakegpslocationprofessional",
            "ru.gavrikov.mocklocations",
            "com.divi.fakeGPS",
            "com.marlon.floating.fake.location",
        )
    }
}
