import '../../platform/method_channel_security.dart';

class DeviceEnvironmentDatasource {
  final MethodChannelSecurity _channel;

  const DeviceEnvironmentDatasource(this._channel);

  Future<bool> isDeveloperModeEnabled() => _channel.isDeveloperModeEnabled();

  Future<bool> isUsbDebuggingEnabled() => _channel.isUsbDebuggingEnabled();

  Future<bool> isMockLocationEnabled() => _channel.isMockLocationEnabled();

  Future<bool> isOnExternalStorage() => _channel.isOnExternalStorage();
}
