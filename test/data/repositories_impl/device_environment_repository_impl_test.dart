import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mocktail/mocktail.dart';
import 'package:flutter_security_suite/core/exceptions/security_exception.dart';
import 'package:flutter_security_suite/core/result/security_result.dart';
import 'package:flutter_security_suite/data/datasources/device_environment_datasource.dart';
import 'package:flutter_security_suite/data/repositories_impl/device_environment_repository_impl.dart';
import 'package:flutter_security_suite/domain/entities/device_environment_status.dart';

class MockDeviceEnvironmentDatasource extends Mock
    implements DeviceEnvironmentDatasource {}

void main() {
  late MockDeviceEnvironmentDatasource ds;
  late DeviceEnvironmentRepositoryImpl sut;

  setUp(() {
    ds = MockDeviceEnvironmentDatasource();
    sut = DeviceEnvironmentRepositoryImpl(ds);
  });

  void expectPlatformFailure(SecurityResult<Object?> result, String prefix) {
    expect(result.isFailure, isTrue);
    final error = (result as Failure).error;
    expect(error, isA<PlatformSecurityException>());
    expect(error.message, startsWith(prefix));
    expect(error.originalError, isNotNull);
  }

  void stubAll({
    bool developerMode = false,
    bool usbDebugging = false,
    bool mockLocation = false,
    bool externalStorage = false,
  }) {
    when(
      () => ds.isDeveloperModeEnabled(),
    ).thenAnswer((_) async => developerMode);
    when(
      () => ds.isUsbDebuggingEnabled(),
    ).thenAnswer((_) async => usbDebugging);
    when(
      () => ds.isMockLocationEnabled(),
    ).thenAnswer((_) async => mockLocation);
    when(
      () => ds.isOnExternalStorage(),
    ).thenAnswer((_) async => externalStorage);
  }

  group('isDeveloperModeEnabled', () {
    test('returns the native value', () async {
      stubAll(developerMode: true);
      expect((await sut.isDeveloperModeEnabled()).dataOrNull, isTrue);
    });

    test('wraps a platform error', () async {
      when(
        () => ds.isDeveloperModeEnabled(),
      ).thenThrow(PlatformException(code: 'ERR'));
      expectPlatformFailure(
        await sut.isDeveloperModeEnabled(),
        'Developer mode detection failed',
      );
      verify(() => ds.isDeveloperModeEnabled()).called(1);
    });
  });

  group('isUsbDebuggingEnabled', () {
    test('returns the native value', () async {
      stubAll(usbDebugging: true);
      expect((await sut.isUsbDebuggingEnabled()).dataOrNull, isTrue);
    });

    test('wraps a missing plugin', () async {
      when(
        () => ds.isUsbDebuggingEnabled(),
      ).thenThrow(MissingPluginException('no impl'));
      expectPlatformFailure(
        await sut.isUsbDebuggingEnabled(),
        'USB debugging detection failed',
      );
      verify(() => ds.isUsbDebuggingEnabled()).called(1);
    });
  });

  group('isMockLocationEnabled', () {
    test('returns the native value', () async {
      stubAll(mockLocation: true);
      expect((await sut.isMockLocationEnabled()).dataOrNull, isTrue);
    });

    test('wraps an asynchronous error', () async {
      when(
        () => ds.isMockLocationEnabled(),
      ).thenAnswer((_) => Future.error(StateError('boom')));
      expectPlatformFailure(
        await sut.isMockLocationEnabled(),
        'Mock location detection failed',
      );
      verify(() => ds.isMockLocationEnabled()).called(1);
    });
  });

  group('isOnExternalStorage', () {
    test('returns the native value', () async {
      stubAll(externalStorage: true);
      expect((await sut.isOnExternalStorage()).dataOrNull, isTrue);
    });

    test('wraps an error', () async {
      when(() => ds.isOnExternalStorage()).thenThrow(Exception('x'));
      expectPlatformFailure(
        await sut.isOnExternalStorage(),
        'External storage detection failed',
      );
      verify(() => ds.isOnExternalStorage()).called(1);
    });
  });

  group('check', () {
    test('combines all four checks', () async {
      stubAll(developerMode: true, mockLocation: true);

      final result = await sut.check();

      expect(
        result.dataOrNull,
        const DeviceEnvironmentStatus(
          isDeveloperModeEnabled: true,
          isUsbDebuggingEnabled: false,
          isMockLocationEnabled: true,
          isOnExternalStorage: false,
        ),
      );
      expect(result.dataOrNull!.isRisky, isTrue);
    });

    test('reports a clean device', () async {
      stubAll();
      expect((await sut.check()).dataOrNull!.isRisky, isFalse);
    });

    test('fails without a partial result when one check fails', () async {
      stubAll();
      when(() => ds.isUsbDebuggingEnabled()).thenThrow(Exception('x'));

      final result = await sut.check();

      expectPlatformFailure(result, 'Device environment check failed');
      expect(result.dataOrNull, isNull);
      verify(() => ds.isDeveloperModeEnabled()).called(1);
      verifyNever(() => ds.isMockLocationEnabled());
      verifyNever(() => ds.isOnExternalStorage());
    });
  });
}
