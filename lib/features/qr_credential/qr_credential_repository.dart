import 'dart:convert';

import 'package:crypto/crypto.dart';
import 'package:flutter/foundation.dart';

import '../../core/platform/native_bridge.dart';
import '../../core/utilities/log.dart';

/// Minimal key/value port so the repository is testable without Android.
abstract class SecureKeyValueStore {
  Future<String?> read(String key);
  Future<void> write(String key, String value);
  Future<void> delete(String key);
}

/// Backed by the Android Keystore through the native bridge: the credential is encrypted
/// with an AES-256-GCM key that never leaves the Keystore, so it is never stored as plain text.
class NativeSecureKeyValueStore implements SecureKeyValueStore {
  NativeSecureKeyValueStore(this._bridge);
  final NativeBridge _bridge;

  @override
  Future<String?> read(String key) => _bridge.secureRead(key);
  @override
  Future<void> write(String key, String value) => _bridge.secureWrite(key, value);
  @override
  Future<void> delete(String key) => _bridge.secureDelete(key);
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
  /// The one QR code the app creates, always with this exact content, so a printed copy never
  /// has to be replaced. ("Sleep is worse than prayer" - the text to read when waking up.)
  static const universalText = 'ঘুমের চেয়ে সালাত উত্তম';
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

  /// Registers the fixed app QR code ([universalText]). It is always the same code, so it only
  /// ever has to be printed once.
  Future<String> generateAndRegister() async {
    await _register(universalText, QrSource.generated);
    return universalText;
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
