// ECDH P-256, HKDF-SHA256 and AES-256-GCM message encryption.
// Recovery backups use PBKDF2-SHA256 + AES-256-GCM and are encrypted on-device.
import 'dart:convert';
import 'dart:math';
import 'dart:typed_data';
import 'package:pointycastle/export.dart';
import 'api.dart';

final _curve = ECCurve_prime256v1();
const _spki = '3059301306072a8648ce3d020106082a8648ce3d030107034200';
const _backupIterations = 310000;
late BigInt _private;
int _keyId = 0;
List<int> _ids = [];
final _cache = <int, String>{};

class E2eeRecoveryStatus {
  final bool hasLocalKey;
  final bool hasBackup;
  const E2eeRecoveryStatus({required this.hasLocalKey, required this.hasBackup});
  bool get requiresPassword => !hasLocalKey || !hasBackup;
  bool get isRestore => !hasLocalKey && hasBackup;
}

Uint8List _random(int n) {
  final r = Random.secure();
  return Uint8List.fromList(List.generate(n, (_) => r.nextInt(256)));
}

BigInt _big(List<int> b) => b.fold(BigInt.zero, (a, x) => (a << 8) | BigInt.from(x));
String _url(List<int> b) => base64Url.encode(b).replaceAll('=', '');
Uint8List _unb64(String s) => Uint8List.fromList(base64.decode(base64.normalize(s.replaceAll('-', '+').replaceAll('_', '/'))));

Uint8List _deriveBackupKey(String password, Uint8List salt) {
  final derivator = PBKDF2KeyDerivator(HMac(SHA256Digest(), 64))
    ..init(Pbkdf2Parameters(salt, _backupIterations, 32));
  return derivator.process(Uint8List.fromList(utf8.encode(password)));
}

Uint8List _backupCrypt(bool seal, String password, Uint8List salt, Uint8List nonce, int userId, Uint8List input) {
  final key = _deriveBackupKey(password, salt);
  final cipher = GCMBlockCipher(AESEngine())
    ..init(seal, AEADParameters(KeyParameter(key), 128, nonce, Uint8List.fromList(utf8.encode('connectly:key-backup:v2:$userId'))));
  return cipher.process(input);
}

Future<E2eeRecoveryStatus> getRecoveryStatus(int userId) async {
  final local = await storage.read(key: 'key_$userId');
  final saved = local == null ? null : jsonDecode(local);
  final hasLocal = saved is Map && saved['key'] is String && (saved['key'] as String).isNotEmpty;
  final backup = await api('/api/keys/backup');
  return E2eeRecoveryStatus(hasLocalKey: hasLocal, hasBackup: backup is Map && backup['exists'] == true);
}

Future<void> _saveLocal(int userId) async {
  await storage.write(key: 'key_$userId', value: jsonEncode({'key': _private.toString(), 'ids': _ids}));
}

Future<void> _saveEncryptedBackup(int userId, String password) async {
  final salt = _random(16);
  final nonce = _random(12);
  final plain = Uint8List.fromList(utf8.encode(jsonEncode({'key': _private.toString(), 'ids': _ids})));
  final encrypted = _backupCrypt(true, password, salt, nonce, userId, plain);
  await api('/api/keys/backup', method: 'PUT', body: {
    'encryptedPrivateKey': _url(encrypted),
    'salt': _url(salt),
    'nonce': _url(nonce),
    'version': 2,
  });
}

Future<void> completeKeySetup(int userId, {String? recoveryPassword}) async {
  final local = await storage.read(key: 'key_$userId');
  final backup = await api('/api/keys/backup');
  final hasBackup = backup is Map && backup['exists'] == true;

  if (local != null) {
    final saved = jsonDecode(local);
    if (saved is! Map || saved['key'] == null) throw StateError('Local encryption key data is invalid.');
    _private = BigInt.parse('${saved['key']}');
    _ids = saved['ids'] is List ? List<int>.from(saved['ids']) : <int>[];
  } else if (hasBackup) {
    if (recoveryPassword == null || recoveryPassword.isEmpty) throw StateError('Enter your E2EE Recovery Password.');
    if (backup['version'] != 2) throw StateError('This recovery backup version is not supported. Keep your old device available.');
    try {
      final plain = _backupCrypt(false, recoveryPassword, _unb64('${backup['salt']}'), _unb64('${backup['nonce']}'), userId, _unb64('${backup['encryptedPrivateKey']}'));
      final payload = jsonDecode(utf8.decode(plain));
      _private = BigInt.parse('${payload['key']}');
      _ids = payload['ids'] is List ? List<int>.from(payload['ids']) : <int>[];
    } catch (_) {
      throw StateError('Recovery password is incorrect or the backup is damaged. Try again.');
    }
  } else {
    if (recoveryPassword == null || recoveryPassword.isEmpty) throw StateError('Create an E2EE Recovery Password.');
    _private = _big(_random(32)) % (_curve.n - BigInt.one) + BigInt.one;
    _ids = [];
  }

  _cache.clear();
  final prefix = [for (var i = 0; i < _spki.length; i += 2) int.parse(_spki.substring(i, i + 2), radix: 16)];
  final public = (_curve.G * _private)!.getEncoded(false);
  final response = await api('/api/keys/me', method: 'PUT', body: {'publicKey': base64.encode([...prefix, ...public])});
  _keyId = response['keyId'] as int;
  if (!_ids.contains(_keyId)) _ids.add(_keyId);
  await _saveLocal(userId);
  if (!hasBackup) await _saveEncryptedBackup(userId, recoveryPassword!);
}

Uint8List _hmac(Uint8List key, List<int> data) => (HMac(SHA256Digest(), 64)..init(KeyParameter(key))).process(Uint8List.fromList(data));

Uint8List _gcm(bool seal, String theirKey, int cid, Uint8List iv, String aad, Uint8List input) {
  final spki = _unb64(theirKey);
  final point = _curve.curve.decodePoint(spki.sublist(spki.length - 65))!;
  var x = (point * _private)!.x!.toBigInteger()!;
  final secret = Uint8List(32);
  for (var i = 31; i >= 0; i--) { secret[i] = (x & BigInt.from(255)).toInt(); x >>= 8; }
  final key = _hmac(_hmac(Uint8List(32), secret), [...utf8.encode('connectly:v1:$cid'), 1]);
  final cipher = GCMBlockCipher(AESEngine())..init(seal, AEADParameters(KeyParameter(key), 128, iv, Uint8List.fromList(utf8.encode(aad))));
  return cipher.process(input);
}

Future<String> encrypt(int cid, int otherId, String text) async {
  final plain = Uint8List.fromList(utf8.encode(text));
  if (plain.length > 5800) throw Exception('Message is too long');
  final theirs = await api('/api/keys/users/$otherId');
  final iv = _random(12);
  final data = _gcm(true, theirs['publicKey'], cid, iv, '$cid:$_keyId:${theirs['keyId']}', plain);
  return 'e2ee:v1:$_keyId:${theirs['keyId']}:${_url(iv)}:${_url(data)}';
}

Future<String> decrypt(int cid, String? value) async {
  if (value == null || !value.startsWith('e2ee:v1:')) return value ?? '';
  try {
    final p = value.split(':');
    final sender = int.parse(p[2]), recipient = int.parse(p[3]);
    final other = _ids.contains(sender) ? recipient : sender;
    final key = _cache[other] ??= (await api('/api/keys/$other'))['publicKey'] as String;
    final text = utf8.decode(_gcm(false, key, cid, _unb64(p[4]), '$cid:$sender:$recipient', _unb64(p[5])));
    if (!text.startsWith('connectly-file:v1:')) return text;
    return '📎 ${jsonDecode(text.substring('connectly-file:v1:'.length))['name']}';
  } catch (_) {
    return 'Cannot decrypt on this device';
  }
}
