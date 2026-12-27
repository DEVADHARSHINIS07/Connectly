// Generates local ECDH P-256 identity keypairs via Web Crypto API for device key preview.
// Does NOT claim server-side E2EE is active until backend key-exchange protocol is verified.

export interface LocalDeviceKeyInfo {
  algorithm: string;
  publicKeyFingerprint: string;
  createdAt: string;
  publicKeyJwk: JsonWebKey;
}

const KEY_CACHE_NAME = 'connectly_local_device_key_pub';

function toHexGroups(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer);
  const hex = Array.from(bytes)
    .slice(0, 16)
    .map((b) => b.toString(16).padStart(2, '0').toUpperCase())
    .join('');
  return hex.match(/.{1,4}/g)?.join(' ') || hex;
}

export async function getOrCreateLocalKeyInfo(): Promise<LocalDeviceKeyInfo> {
  const cached = localStorage.getItem(KEY_CACHE_NAME);
  if (cached) {
    try {
      return JSON.parse(cached) as LocalDeviceKeyInfo;
    } catch {
      // Regenerate below
    }
  }
  return rotateLocalKeyInfo();
}

export async function rotateLocalKeyInfo(): Promise<LocalDeviceKeyInfo> {
  const pair = await crypto.subtle.generateKey(
    {name: 'ECDH', namedCurve: 'P-256'},
    false,
    ['deriveKey'],
  );
  const publicKeyJwk = await crypto.subtle.exportKey('jwk', pair.publicKey);
  const encoded = new TextEncoder().encode(JSON.stringify(publicKeyJwk));
  const digest = await crypto.subtle.digest('SHA-256', encoded);
  const info: LocalDeviceKeyInfo = {
    algorithm: 'ECDH P-256',
    publicKeyFingerprint: toHexGroups(digest),
    createdAt: new Date().toISOString(),
    publicKeyJwk,
  };
  // Only store the public metadata preview; private key remains non-extractable inside Web Crypto
  localStorage.setItem(KEY_CACHE_NAME, JSON.stringify(info));
  return info;
}
