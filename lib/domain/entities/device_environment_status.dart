/// Result of the device-environment checks: developer options, USB
/// debugging, mock location and external-storage installation.
///
/// These describe how the device is *configured* rather than whether it is
/// compromised. Many legitimate users (and every developer) have developer
/// options turned on, so treat [isRisky] as a signal to tighten a flow (e.g.
/// require step-up auth), not necessarily to block the app.
///
/// All four fields are always `false` on iOS, which exposes none of these
/// settings to apps.
class DeviceEnvironmentStatus {
  /// `true` when Android developer options are enabled.
  final bool isDeveloperModeEnabled;

  /// `true` when Android USB (ADB) debugging is enabled.
  final bool isUsbDebuggingEnabled;

  /// `true` when a mock-location provider appears to be active. This is a
  /// best-effort heuristic; see `README.md` for details.
  final bool isMockLocationEnabled;

  /// `true` when the app is installed on external / adoptable storage,
  /// where its APK can be read or replaced more easily.
  final bool isOnExternalStorage;

  const DeviceEnvironmentStatus({
    required this.isDeveloperModeEnabled,
    required this.isUsbDebuggingEnabled,
    required this.isMockLocationEnabled,
    required this.isOnExternalStorage,
  });

  /// `true` when any device-environment check tripped.
  bool get isRisky =>
      isDeveloperModeEnabled ||
      isUsbDebuggingEnabled ||
      isMockLocationEnabled ||
      isOnExternalStorage;

  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is DeviceEnvironmentStatus &&
          other.isDeveloperModeEnabled == isDeveloperModeEnabled &&
          other.isUsbDebuggingEnabled == isUsbDebuggingEnabled &&
          other.isMockLocationEnabled == isMockLocationEnabled &&
          other.isOnExternalStorage == isOnExternalStorage;

  @override
  int get hashCode => Object.hash(
        isDeveloperModeEnabled,
        isUsbDebuggingEnabled,
        isMockLocationEnabled,
        isOnExternalStorage,
      );

  @override
  String toString() =>
      'DeviceEnvironmentStatus(isDeveloperModeEnabled: $isDeveloperModeEnabled, '
      'isUsbDebuggingEnabled: $isUsbDebuggingEnabled, '
      'isMockLocationEnabled: $isMockLocationEnabled, '
      'isOnExternalStorage: $isOnExternalStorage)';
}
