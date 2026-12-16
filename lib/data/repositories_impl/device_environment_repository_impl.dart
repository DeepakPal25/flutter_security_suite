import '../../core/exceptions/security_exception.dart';
import '../../core/result/security_result.dart';
import '../../core/utils/logger.dart';
import '../../domain/entities/device_environment_status.dart';
import '../../domain/repositories/device_environment_repository.dart';
import '../datasources/device_environment_datasource.dart';

class DeviceEnvironmentRepositoryImpl implements DeviceEnvironmentRepository {
  final DeviceEnvironmentDatasource _datasource;

  const DeviceEnvironmentRepositoryImpl(this._datasource);

  @override
  Future<SecurityResult<bool>> isDeveloperModeEnabled() =>
      _guard('Developer mode detection', _datasource.isDeveloperModeEnabled);

  @override
  Future<SecurityResult<bool>> isUsbDebuggingEnabled() =>
      _guard('USB debugging detection', _datasource.isUsbDebuggingEnabled);

  @override
  Future<SecurityResult<bool>> isMockLocationEnabled() =>
      _guard('Mock location detection', _datasource.isMockLocationEnabled);

  @override
  Future<SecurityResult<bool>> isOnExternalStorage() =>
      _guard('External storage detection', _datasource.isOnExternalStorage);

  @override
  Future<SecurityResult<DeviceEnvironmentStatus>> check() =>
      _guard('Device environment check', () async {
        final developerMode = await _datasource.isDeveloperModeEnabled();
        final usbDebugging = await _datasource.isUsbDebuggingEnabled();
        final mockLocation = await _datasource.isMockLocationEnabled();
        final externalStorage = await _datasource.isOnExternalStorage();
        return DeviceEnvironmentStatus(
          isDeveloperModeEnabled: developerMode,
          isUsbDebuggingEnabled: usbDebugging,
          isMockLocationEnabled: mockLocation,
          isOnExternalStorage: externalStorage,
        );
      });

  Future<SecurityResult<T>> _guard<T>(
    String label,
    Future<T> Function() body,
  ) async {
    try {
      SecurityLogger.info('$label started');
      return Success(await body());
    } catch (e, st) {
      SecurityLogger.error('$label failed', error: e, stackTrace: st);
      return Failure(
        PlatformSecurityException(
          platform: 'native',
          message: '$label failed: $e',
          originalError: e,
        ),
      );
    }
  }
}
