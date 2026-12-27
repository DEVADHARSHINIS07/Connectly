// Same format as chat-test.html: ECDH P-256, HKDF-SHA256, AES-256-GCM.
import { p256 } from '@noble/curves/p256';
import { hkdf } from '@noble/hashes/hkdf';
import { sha256 } from '@noble/hashes/sha256';
import { gcm } from '@noble/ciphers/aes';
import * as Crypto from 'expo-crypto';
import * as SecureStore from 'expo-secure-store';
import { api } from './api';

const SPKI = '3059301306072a8648ce3d020106082a8648ce3d030107034200';
const hex = (h: string) => Uint8Array.from(h.match(/../g)!, (x) => parseInt(x, 16));
const toHex = (b: Uint8Array) => Array.from(b, (x) => x.toString(16).padStart(2, '0')).join('');
const b64 = (b: Uint8Array) => btoa(String.fromCharCode(...b));
const url = (b: Uint8Array) => b64(b).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
const unb64 = (s: string) => Uint8Array.from(atob(s.replace(/-/g, '+').replace(/_/g, '/')), (c) => c.charCodeAt(0));
const utf8 = (s: string) => new TextEncoder().encode(s);

let mine: { key: string; ids: number[]; keyId: number };
const cache: Record<number, string> = {};

export async function setupKeys(userId: number) {
  const slot = `key_${userId}`;
  const saved = JSON.parse((await SecureStore.getItemAsync(slot)) || 'null');
  mine = saved || { key: toHex(Crypto.getRandomBytes(32)), ids: [], keyId: 0 };
  const publicKey = b64(hex(SPKI + toHex(p256.getPublicKey(mine.key, false))));
  const res = await api('/api/keys/me', 'PUT', { publicKey });
  mine.keyId = res.keyId;
  if (!mine.ids.includes(res.keyId)) mine.ids.push(res.keyId);
  await SecureStore.setItemAsync(slot, JSON.stringify(mine));
}

function shared(theirSpki: string, cid: number) {
  const point = unb64(theirSpki).slice(-65);
  const secret = p256.getSharedSecret(mine.key, point).slice(1, 33);
  return hkdf(sha256, secret, new Uint8Array(32), utf8(`connectly:v1:${cid}`), 32);
}

export async function encrypt(cid: number, otherId: number, text: string) {
  if (utf8(text).length > 5800) throw new Error('Message is too long');
  const theirs = await api(`/api/keys/users/${otherId}`);
  const iv = Crypto.getRandomBytes(12);
  const aad = utf8(`${cid}:${mine.keyId}:${theirs.keyId}`);
  const data = gcm(shared(theirs.publicKey, cid), iv, aad).encrypt(utf8(text));
  return `e2ee:v1:${mine.keyId}:${theirs.keyId}:${url(iv)}:${url(data)}`;
}

export async function decrypt(cid: number, value?: string): Promise<string> {
  if (!value?.startsWith('e2ee:v1:')) return value || '';
  try {
    const [, , s, r, iv, data] = value.split(':');
    const other = mine.ids.includes(Number(s)) ? Number(r) : Number(s);
    cache[other] ??= (await api(`/api/keys/${other}`)).publicKey;
    const plain = gcm(shared(cache[other], cid), unb64(iv), utf8(`${cid}:${s}:${r}`)).decrypt(unb64(data));
    const text = new TextDecoder().decode(plain);
    if (!text.startsWith('connectly-file:v1:')) return text;
    const file = JSON.parse(text.slice('connectly-file:v1:'.length));
    return `📎 ${file.name}`;
  } catch {
    return 'Cannot decrypt on this device';
  }
}
