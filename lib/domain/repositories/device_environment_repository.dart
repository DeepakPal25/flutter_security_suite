import '../../core/result/security_result.dart';
import '../entities/device_environment_status.dart';

/// Contract for device-configuration checks (developer options, USB
/// debugging, mock location, external-storage installation).
abstract class DeviceEnvironmentRepository {
  /// Returns `true` if developer options are enabled.
  Future<SecurityResult<bool>> isDeveloperModeEnabled();

  /// Returns `true` if USB (ADB) debugging is enabled.
  Future<SecurityResult<bool>> isUsbDebuggingEnabled();

  /// Returns `true` if a mock-location provider appears to be active.
  Future<SecurityResult<bool>> isMockLocationEnabled();

  /// Returns `true` if the app is installed on external storage.
  Future<SecurityResult<bool>> isOnExternalStorage();

  /// Runs all four checks.
  Future<SecurityResult<DeviceEnvironmentStatus>> check();
}
