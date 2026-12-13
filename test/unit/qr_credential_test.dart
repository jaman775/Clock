import 'package:clock_app/features/qr_credential/qr_credential_repository.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  late InMemorySecureStore store;
  late QrCredentialRepository repo;

  setUp(() {
    store = InMemorySecureStore();
    repo = QrCredentialRepository(store);
  });

  test('starts without a credential and rejects everything', () {
    expect(repo.hasCredential, false);
    expect(repo.verify('anything'), false);
    expect(repo.verify(''), false);
  });

  test('generated credential verifies, others do not', () async {
    final v = await repo.generateAndRegister();
    expect(v, startsWith(QrCredentialRepository.generatedPrefix));
    expect(repo.verify(v), true);
    expect(repo.verify('${v}x'), false);
    expect(repo.verify('not-the-code'), false);
  });

  test('generated credentials are unique', () async {
    final a = await repo.generateAndRegister();
    final b = await repo.generateAndRegister();
    expect(a, isNot(b));
  });

  test('replacing the credential invalidates the previous one globally', () async {
    final old = await repo.generateAndRegister();
    await repo.register('https://example.com/my-code');
    expect(repo.verify(old), false);
    expect(repo.verify('https://example.com/my-code'), true);
  });

  test('an existing QR code can be registered', () async {
    await repo.register('1234567890123');
    expect(repo.verify('1234567890123'), true);
    expect(repo.source, QrSource.scanned);
  });

  test('empty or oversized codes are rejected', () async {
    await expectLater(repo.register(''), throwsFormatException);
    await expectLater(repo.register('x' * 2000), throwsFormatException);
    expect(repo.hasCredential, false);
  });

  test('credential persists across repository instances', () async {
    final v = await repo.generateAndRegister();
    final fresh = QrCredentialRepository(store);
    await fresh.load();
    expect(fresh.verify(v), true);
  });

  test('corrupt stored data behaves as no credential', () async {
    store.data['qr_credential_v1'] = '{not json';
    await repo.load();
    expect(repo.hasCredential, false);
  });
}
