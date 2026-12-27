import crypto from 'crypto';

// Session/token utilities, scrypt hashing, RFC 6238 TOTP 2FA, and auth rate limiting.

export function hashPassword(password: string, existingSalt?: string): {hash: string; salt: string} {
  const salt = existingSalt || crypto.randomBytes(16).toString('hex');
  const derived = crypto.scryptSync(password, salt, 64).toString('hex');
  return {hash: derived, salt};
}

export function verifyPassword(password: string, storedHash: string, salt: string): boolean {
  try {
    const derived = crypto.scryptSync(password, salt, 64);
    const stored = Buffer.from(storedHash, 'hex');
    if (derived.length !== stored.length) return false;
    return crypto.timingSafeEqual(derived, stored);
  } catch {
    return false;
  }
}

export function sha256(value: string): string {
  return crypto.createHash('sha256').update(value).digest('hex');
}

export function generateToken(): string {
  return crypto.randomBytes(32).toString('hex');
}

export function generateOtpCode(): string {
  const num = crypto.randomInt(100000, 1000000);
  return String(num);
}

// Base32 helpers for RFC 6238 TOTP
const BASE32_ALPHABET = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';

export function generateTotpSecret(): string {
  const bytes = crypto.randomBytes(20);
  let bits = '';
  for (const byte of bytes) {
    bits += byte.toString(2).padStart(8, '0');
  }
  let output = '';
  for (let i = 0; i + 5 <= bits.length; i += 5) {
    output += BASE32_ALPHABET[parseInt(bits.slice(i, i + 5), 2)];
  }
  return output;
}

function base32ToBuffer(secret: string): Buffer {
  const cleaned = secret.toUpperCase().replace(/[^A-Z2-7]/g, '');
  let bits = '';
  for (const char of cleaned) {
    const idx = BASE32_ALPHABET.indexOf(char);
    if (idx === -1) continue;
    bits += idx.toString(2).padStart(5, '0');
  }
  const bytes: number[] = [];
  for (let i = 0; i + 8 <= bits.length; i += 8) {
    bytes.push(parseInt(bits.slice(i, i + 8), 2));
  }
  return Buffer.from(bytes);
}

export function generateTotpCode(secret: string, windowOffset = 0): string {
  const key = base32ToBuffer(secret);
  const counter = Math.floor(Date.now() / 30000) + windowOffset;
  const counterBuf = Buffer.alloc(8);
  counterBuf.writeUInt32BE(Math.floor(counter / 0x100000000), 0);
  counterBuf.writeUInt32BE(counter >>> 0, 4);
  const hmac = crypto.createHmac('sha1', key).update(counterBuf).digest();
  const offset = hmac[hmac.length - 1] & 0x0f;
  const binary =
    ((hmac[offset] & 0x7f) << 24) |
    ((hmac[offset + 1] & 0xff) << 16) |
    ((hmac[offset + 2] & 0xff) << 8) |
    (hmac[offset + 3] & 0xff);
  return String(binary % 1000000).padStart(6, '0');
}

export function verifyTotpCode(secret: string, code: string): boolean {
  const cleanCode = code.trim();
  if (!/^\d{6}$/.test(cleanCode)) return false;
  for (const offset of [-1, 0, 1]) {
    const candidate = generateTotpCode(secret, offset);
    if (crypto.timingSafeEqual(Buffer.from(candidate), Buffer.from(cleanCode))) {
      return true;
    }
  }
  return false;
}

export function generateBackupCodes(count = 6): string[] {
  const codes: string[] = [];
  for (let i = 0; i < count; i++) {
    const a = crypto.randomBytes(2).toString('hex').toUpperCase();
    const b = crypto.randomBytes(2).toString('hex').toUpperCase();
    codes.push(`${a}-${b}`);
  }
  return codes;
}

interface RateBucket {
  count: number;
  resetAt: number;
}

export class RateLimiter {
  private buckets = new Map<string, RateBucket>();

  check(key: string, maxRequests: number, windowMs: number): {allowed: boolean; retryAfterSeconds: number; remaining: number} {
    const now = Date.now();
    const existing = this.buckets.get(key);
    if (!existing || now >= existing.resetAt) {
      this.buckets.set(key, {count: 1, resetAt: now + windowMs});
      return {allowed: true, retryAfterSeconds: 0, remaining: Math.max(0, maxRequests - 1)};
    }
    if (existing.count >= maxRequests) {
      return {
        allowed: false,
        retryAfterSeconds: Math.max(1, Math.ceil((existing.resetAt - now) / 1000)),
        remaining: 0,
      };
    }
    existing.count += 1;
    return {allowed: true, retryAfterSeconds: 0, remaining: Math.max(0, maxRequests - existing.count)};
  }
}

export function parseUserAgent(ua: string | undefined, explicitPlatform?: 'Web' | 'iOS' | 'Android' | 'Desktop'): {
  platform: 'Web' | 'iOS' | 'Android' | 'Desktop';
  browser: string;
  deviceLabel: string;
} {
  const agent = ua || '';
  let browser = 'Browser';
  if (/Edg\//i.test(agent)) browser = 'Edge';
  else if (/Chrome\//i.test(agent) && !/Chromium/i.test(agent)) browser = 'Chrome';
  else if (/Safari\//i.test(agent) && !/Chrome\//i.test(agent)) browser = 'Safari';
  else if (/Firefox\//i.test(agent)) browser = 'Firefox';

  let platform: 'Web' | 'iOS' | 'Android' | 'Desktop' = explicitPlatform || 'Web';
  let osLabel = 'Web Browser';
  if (/iPhone|iPad|iPod/i.test(agent)) {
    platform = 'iOS';
    osLabel = /iPad/i.test(agent) ? 'iPad' : 'iPhone';
  } else if (/Android/i.test(agent)) {
    platform = 'Android';
    osLabel = 'Android Device';
  } else if (/Macintosh/i.test(agent)) {
    osLabel = 'macOS';
  } else if (/Windows/i.test(agent)) {
    osLabel = 'Windows';
  } else if (/Linux/i.test(agent)) {
    osLabel = 'Linux';
  }

  return {
    platform,
    browser,
    deviceLabel: `${browser} on ${osLabel}`,
  };
}

export function summarizeIp(rawIp: string | undefined): string {
  if (!rawIp) return 'Local session';
  const cleaned = rawIp.replace('::ffff:', '').split(',')[0].trim();
  if (cleaned === '127.0.0.1' || cleaned === '::1') return 'Localhost';
  const parts = cleaned.split('.');
  if (parts.length === 4) {
    return `${parts[0]}.${parts[1]}.x.x`;
  }
  return cleaned.slice(0, 14);
}
