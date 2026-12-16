import '../../core/result/security_result.dart';
import '../entities/device_environment_status.dart';
import '../repositories/device_environment_repository.dart';

/// Checks developer options, USB debugging, mock location and
/// external-storage installation.
class CheckDeviceEnvironmentUseCase {
  final DeviceEnvironmentRepository _repository;

  const CheckDeviceEnvironmentUseCase(this._repository);

  Future<SecurityResult<DeviceEnvironmentStatus>> call() => _repository.check();

  Future<SecurityResult<bool>> isDeveloperModeEnabled() =>
      _repository.isDeveloperModeEnabled();

  Future<SecurityResult<bool>> isUsbDebuggingEnabled() =>
      _repository.isUsbDebuggingEnabled();

  Future<SecurityResult<bool>> isMockLocationEnabled() =>
      _repository.isMockLocationEnabled();

  Future<SecurityResult<bool>> isOnExternalStorage() =>
      _repository.isOnExternalStorage();
}
