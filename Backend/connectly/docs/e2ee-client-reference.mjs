// Reference client crypto for the React frontend (browser WebCrypto; also runs with: node docs/e2ee-client-reference.mjs).
// Keep the private key on the device (IndexedDB, non-extractable). No forward secrecy in this v1 design.
const { subtle } = globalThis.crypto;
const b64 = (buf) => btoa(String.fromCharCode(...new Uint8Array(buf)));
const b64url = (buf) => b64(buf).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
const unb64 = (s) => Uint8Array.from(atob(s.replace(/-/g, '+').replace(/_/g, '/')), (c) => c.charCodeAt(0));
const enc = new TextEncoder();

export const generateKeyPair = () => subtle.generateKey({ name: 'ECDH', namedCurve: 'P-256' }, false, ['deriveBits']);

// Value for PUT /api/keys/me
export const exportPublicKey = async (key) => b64(await subtle.exportKey('spki', key));

async function aesKey(myPrivate, theirPublicB64, conversationId) {
  const theirs = await subtle.importKey('spki', unb64(theirPublicB64), { name: 'ECDH', namedCurve: 'P-256' }, false, []);
  const secret = await subtle.deriveBits({ name: 'ECDH', public: theirs }, myPrivate, 256);
  const material = await subtle.importKey('raw', secret, 'HKDF', false, ['deriveKey']);
  return subtle.deriveKey(
    { name: 'HKDF', hash: 'SHA-256', salt: new Uint8Array(32), info: enc.encode(`connectly:v1:${conversationId}`) },
    material, { name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']);
}

// Key ids and conversation id are authenticated, so the server cannot swap them unnoticed.
const aad = (c, s, r) => enc.encode(`${c}:${s}:${r}`);

export async function encryptMessage({ text, conversationId, myPrivate, theirPublic, myKeyId, theirKeyId }) {
  const key = await aesKey(myPrivate, theirPublic, conversationId);
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const data = await subtle.encrypt(
    { name: 'AES-GCM', iv, additionalData: aad(conversationId, myKeyId, theirKeyId) }, key, enc.encode(text));
  return `e2ee:v1:${myKeyId}:${theirKeyId}:${b64url(iv)}:${b64url(data)}`;
}

// theirPublic is always the OTHER participant's key (the sender id or recipient id in the envelope).
export async function decryptMessage({ envelope, conversationId, myPrivate, theirPublic }) {
  const [, , senderKeyId, recipientKeyId, iv, data] = envelope.split(':');
  const key = await aesKey(myPrivate, theirPublic, conversationId);
  const plain = await subtle.decrypt(
    { name: 'AES-GCM', iv: unb64(iv), additionalData: aad(conversationId, senderKeyId, recipientKeyId) }, key, unb64(data));
  return new TextDecoder().decode(plain);
}

// Self-test (Node only)
if (typeof process !== 'undefined' && process.argv[1]?.endsWith('e2ee-client-reference.mjs')) {
  const a = await generateKeyPair(), b = await generateKeyPair();
  const aPub = await exportPublicKey(a.publicKey), bPub = await exportPublicKey(b.publicKey);
  const envelope = await encryptMessage({ text: 'vanakkam', conversationId: 7, myPrivate: a.privateKey, theirPublic: bPub, myKeyId: 1, theirKeyId: 2 });
  const out = await decryptMessage({ envelope, conversationId: 7, myPrivate: b.privateKey, theirPublic: aPub });
  if (out !== 'vanakkam') throw new Error('round trip failed');
  const tampered = await decryptMessage({ envelope, conversationId: 8, myPrivate: b.privateKey, theirPublic: aPub }).then(() => false, () => true);
  if (!tampered) throw new Error('tamper check failed');
  console.log('OK');
  console.log(aPub);
  console.log(envelope);
}
