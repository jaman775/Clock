import 'dart:convert';
import 'dart:math';

import 'package:crypto/crypto.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';

import '../../core/utilities/log.dart';

/// Minimal key/value port so the repository is testable without Android.
abstract class SecureKeyValueStore {
  Future<String?> read(String key);
  Future<void> write(String key, String value);
  Future<void> delete(String key);
}

/// Backed by the Android Keystore (EncryptedSharedPreferences): the credential is
/// never stored as plain text on disk.
class FlutterSecureKeyValueStore implements SecureKeyValueStore {
  FlutterSecureKeyValueStore()
      : _storage = const FlutterSecureStorage(
          aOptions: AndroidOptions(encryptedSharedPreferences: true),
        );
  final FlutterSecureStorage _storage;

  @override
  Future<String?> read(String key) => _storage.read(key: key);
  @override
  Future<void> write(String key, String value) => _storage.write(key: key, value: value);
  @override
  Future<void> delete(String key) => _storage.delete(key: key);
}

class InMemorySecureStore implements SecureKeyValueStore {
  final Map<String, String> data = {};
  @override
  Future<String?> read(String key) async => data[key];
  @override
  Future<void> write(String key, String value) async => data[key] = value;
  @override
  Future<void> delete(String key) async => data.remove(key);
}

enum QrSource { generated, scanned }

/// The ONE universal QR credential used by every alarm in QR mode.
///
/// There is a single storage slot, so registering a new credential automatically
/// invalidates the previous one for all alarms.
class QrCredentialRepository extends ChangeNotifier {
  QrCredentialRepository(this._store);

  static const _key = 'qr_credential_v1';
  static const generatedPrefix = 'CLOCK-QR1:';
  static const maxLength = 1024;

  final SecureKeyValueStore _store;
  String? _value;
  DateTime? _registeredAt;
  QrSource? _source;

  bool get hasCredential => _value != null;

  /// Content to render as a QR code. Only available inside the app.
  String? get value => _value;
  DateTime? get registeredAt => _registeredAt;
  QrSource? get source => _source;

  Future<void> load() async {
    try {
      final raw = await _store.read(_key);
      if (raw != null) {
        final j = jsonDecode(raw) as Map<String, dynamic>;
        _value = j['v'] as String?;
        _registeredAt = DateTime.fromMillisecondsSinceEpoch((j['t'] as num).toInt());
        _source = QrSource.values.firstWhere((s) => s.name == j['s'], orElse: () => QrSource.scanned);
      }
    } catch (e, s) {
      // Corrupt data or Keystore problem: behave as "no credential registered".
      logError('QrCredential', e, s);
      _value = null;
    }
    notifyListeners();
  }

  /// Creates a new random credential (256 bits from a CSPRNG) and registers it.
  Future<String> generateAndRegister({Random? random}) async {
    final rng = random ?? Random.secure();
    final bytes = List<int>.generate(32, (_) => rng.nextInt(256));
    final value = '$generatedPrefix${base64UrlEncode(bytes).replaceAll('=', '')}';
    await _register(value, QrSource.generated);
    return value;
  }

  /// Registers an existing QR code content (scanned by the user).
  Future<void> register(String scanned) async {
    if (scanned.isEmpty || scanned.length > maxLength) {
      throw const FormatException('This QR code cannot be used as a credential.');
    }
    await _register(scanned, QrSource.scanned);
  }

  Future<void> _register(String value, QrSource source) async {
    final now = DateTime.now();
    await _store.write(
      _key,
      jsonEncode({'v': value, 't': now.millisecondsSinceEpoch, 's': source.name}),
    );
    _value = value;
    _registeredAt = now;
    _source = source;
    notifyListeners();
  }

  /// True only for the currently registered credential. Compares SHA-256 digests
  /// in constant time so timing reveals nothing about the stored value.
  bool verify(String scanned) {
    final current = _value;
    if (current == null || scanned.isEmpty) return false;
    final a = sha256.convert(utf8.encode(scanned)).bytes;
    final b = sha256.convert(utf8.encode(current)).bytes;
    var diff = 0;
    for (var i = 0; i < a.length; i++) {
      diff |= a[i] ^ b[i];
    }
    return diff == 0;
  }
}
