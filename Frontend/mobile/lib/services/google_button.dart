import 'dart:async';
import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:google_sign_in/google_sign_in.dart';
import 'google_button_stub.dart' if (dart.library.js_interop) 'google_button_web.dart';

const webClientId = '29120515382-md5pvrn8aonrpk62tc5p6ledr0u11g4g.apps.googleusercontent.com';
const iosClientId = '29120515382-k0vgg8o32fd0ko1umcf1uud48nftcnrk.apps.googleusercontent.com';

class GoogleButton extends StatefulWidget {
  final Future<void> Function(String idToken) onToken;
  final void Function(String message) onError;
  const GoogleButton({super.key, required this.onToken, required this.onError});
  @override
  State<GoogleButton> createState() => _GoogleButtonState();
}

class _GoogleButtonState extends State<GoogleButton> {
  late final GoogleSignIn _googleSignIn;
  StreamSubscription<GoogleSignInAccount?>? _accountSubscription;
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    final isIos = !kIsWeb && defaultTargetPlatform == TargetPlatform.iOS;
    _googleSignIn = GoogleSignIn(
      scopes: const ['email', 'profile'],
      clientId: kIsWeb ? webClientId : (isIos ? iosClientId : null),
      serverClientId: kIsWeb ? null : webClientId,
    );
    if (kIsWeb) {
      _accountSubscription = _googleSignIn.onCurrentUserChanged.listen(
        (account) { if (account != null) _handleAccount(account); },
        onError: (Object error) => widget.onError('$error'),
      );
    }
  }

  Future<void> _handleAccount(GoogleSignInAccount account) async {
    if (_busy) return;
    _busy = true;
    try {
      final authentication = await account.authentication;
      final idToken = authentication.idToken;
      if (idToken == null || idToken.isEmpty) {
        throw Exception('Google did not provide an ID token. Check OAuth client configuration.');
      }
      await widget.onToken(idToken);
    } catch (e) {
      widget.onError('$e');
    } finally {
      _busy = false;
      if (mounted) setState(() {});
    }
  }

  Future<void> _signInMobile() async {
    if (_busy) return;
    setState(() => _busy = true);
    try {
      final account = await _googleSignIn.signIn();
      if (account != null) {
        final authentication = await account.authentication;
        final idToken = authentication.idToken;
        if (idToken == null || idToken.isEmpty) {
          throw Exception('Google did not provide an ID token. Check OAuth client configuration.');
        }
        await widget.onToken(idToken);
      }
    } catch (e) {
      widget.onError('$e');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  void dispose() {
    _accountSubscription?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    if (kIsWeb) return platformButton();
    return SizedBox(
      width: double.infinity, height: 48,
      child: OutlinedButton.icon(
        onPressed: _busy ? null : _signInMobile,
        icon: const Icon(Icons.g_mobiledata, size: 28),
        label: Text(_busy ? 'Connecting…' : 'Continue with Google'),
      ),
    );
  }
}
