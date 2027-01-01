// Same wire format as chat-test.html: ECDH P-256, HKDF-SHA256, AES-256-GCM.
import 'dart:convert';
import 'dart:math';
import 'dart:typed_data';
import 'package:pointycastle/export.dart';
import 'api.dart';

final _curve = ECCurve_prime256v1();
const _spki = '3059301306072a8648ce3d020106082a8648ce3d030107034200';
late BigInt _private;
int _keyId = 0;
List<int> _ids = [];
final _cache = <int, String>{};

Uint8List _random(int n) {
  final r = Random.secure();
  return Uint8List.fromList(List.generate(n, (_) => r.nextInt(256)));
}

BigInt _big(List<int> b) => b.fold(BigInt.zero, (a, x) => (a << 8) | BigInt.from(x));
String _url(List<int> b) => base64Url.encode(b).replaceAll('=', '');
Uint8List _unb64(String s) => base64.decode(
  base64.normalize(s.replaceAll('-', '+').replaceAll('_', '/')),
);

Future<void> setupKeys(int userId) async {
  final saved = await storage.read(key: 'key_$userId');
  if (saved != null) {
    final j = jsonDecode(saved);
    _private = BigInt.parse(j['key']);
    _ids = List<int>.from(j['ids']);
  } else {
    _private = _big(_random(32)) % (_curve.n - BigInt.one) + BigInt.one;
    _ids = [];
  }
  _cache.clear();
  final prefix = [for (var i = 0; i < _spki.length; i += 2) int.parse(_spki.substring(i, i + 2), radix: 16)];
  final public = (_curve.G * _private)!.getEncoded(false);
  final res = await api('/api/keys/me', method: 'PUT', body: {'publicKey': base64.encode([...prefix, ...public])});
  _keyId = res['keyId'];
  if (!_ids.contains(_keyId)) _ids.add(_keyId);
  await storage.write(key: 'key_$userId', value: jsonEncode({'key': '$_private', 'ids': _ids}));
}

Uint8List _hmac(Uint8List key, List<int> data) =>
    (HMac(SHA256Digest(), 64)..init(KeyParameter(key))).process(Uint8List.fromList(data));

Uint8List _gcm(bool seal, String theirKey, int cid, Uint8List iv, String aad, Uint8List input) {
  final spki = _unb64(theirKey);
  final point = _curve.curve.decodePoint(spki.sublist(spki.length - 65))!;
  var x = (point * _private)!.x!.toBigInteger()!;
  final secret = Uint8List(32);
  for (var i = 31; i >= 0; i--) {
    secret[i] = (x & BigInt.from(255)).toInt();
    x >>= 8;
  }
  final key = _hmac(_hmac(Uint8List(32), secret), [...utf8.encode('connectly:v1:$cid'), 1]);
  final cipher = GCMBlockCipher(AESEngine())
    ..init(seal, AEADParameters(KeyParameter(key), 128, iv, Uint8List.fromList(utf8.encode(aad))));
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
