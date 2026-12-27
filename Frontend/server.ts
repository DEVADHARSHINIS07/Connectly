import 'dotenv/config';
import express from 'express';
import http from 'http';
import path from 'path';
import fs from 'fs';
import crypto from 'crypto';
import {WebSocketServer, WebSocket} from 'ws';
import {
  accessControlUpdateSchema,
  authorizedEmailSchema,
  forgotPasswordSchema,
  loginSchema,
  messagePayloadSchema,
  privacyUpdateSchema,
  profileUpdateSchema,
  registerSchema,
  resetPasswordSchema,
  safeUrlSchema,
  storyCreateSchema,
  verifyOtpSchema,
} from './src/shared/validation.ts';
import type {
  ChatMessage,
  MessageAttachment,
  SecurityOverview,
  StoryItem,
  WsClientEvent,
  WsServerEvent,
} from './src/shared/types.ts';
import {
  generateBackupCodes,
  generateOtpCode,
  generateToken,
  generateTotpSecret,
  hashPassword,
  parseUserAgent,
  RateLimiter,
  sha256,
  summarizeIp,
  verifyPassword,
  verifyTotpCode,
} from './server/security.ts';
import {store, UPLOADS_DIR, type StoredSession, type StoredUser} from './server/store.ts';

const PORT = Number(process.env.PORT) || 3000;
const SESSION_COOKIE_NAME = 'connectly_session';
const IS_PROD = process.env.NODE_ENV === 'production';

const authLimiter = new RateLimiter();
const uploadLimiter = new RateLimiter();

// Track active WebSocket connections per user and per session
interface ConnectedClient {
  ws: WebSocket;
  userId: string;
  sessionId: string;
  activeConversationId: string | null;
}

const clients = new Set<ConnectedClient>();

function getOnlineUserIds(): Set<string> {
  const ids = new Set<string>();
  for (const c of clients) {
    if (c.ws.readyState === WebSocket.OPEN) {
      ids.add(c.userId);
    }
  }
  return ids;
}

function sendJson(ws: WebSocket, event: WsServerEvent) {
  if (ws.readyState === WebSocket.OPEN) {
    ws.send(JSON.stringify(event));
  }
}

function broadcastToUser(userId: string, event: WsServerEvent) {
  for (const c of clients) {
    if (c.userId === userId) {
      sendJson(c.ws, event);
    }
  }
}

function broadcastToAll(event: WsServerEvent) {
  for (const c of clients) {
    sendJson(c.ws, event);
  }
}

function getEnvAuthorizedEmails(): string[] {
  const raw = process.env.AUTHORIZED_EMAILS || '';
  return raw
    .split(',')
    .map((e) => e.trim().toLowerCase())
    .filter(Boolean);
}

function isUserAdmin(user: StoredUser): boolean {
  const envList = getEnvAuthorizedEmails();
  if (envList.length > 0 && envList[0] === user.email.toLowerCase()) return true;
  return Boolean(user.isAdmin);
}

function isEmailAuthorized(email: string, existingUser?: StoredUser): boolean {
  const norm = email.trim().toLowerCase();
  const envList = getEnvAuthorizedEmails();
  if (envList.length > 0) {
    return envList.includes(norm);
  }
  const ac = store.getAccessControl();
  if (!ac.inviteOnly) return true;
  if (existingUser && isUserAdmin(existingUser)) return true;
  return ac.authorizedEmails.includes(norm);
}

function broadcastToAuthorizedStoryUsers(story: StoryItem, event: WsServerEvent) {
  for (const c of clients) {
    if (store.canViewStory(c.userId, story)) {
      sendJson(c.ws, event);
    }
  }
}

function broadcastPresence(user: StoredUser, online: boolean, lastSeenAt: string) {
  const hidden = user.privacy.lastSeenVisibility === 'NOBODY';
  for (const c of clients) {
    if (c.userId === user.id || !hidden) {
      sendJson(c.ws, {
        type: 'presence:update',
        userId: user.id,
        online: hidden && c.userId !== user.id ? false : online,
        lastSeenAt: hidden && c.userId !== user.id ? '' : lastSeenAt,
      });
    }
  }
}

function disconnectSession(sessionId: string) {
  for (const c of clients) {
    if (c.sessionId === sessionId) {
      sendJson(c.ws, {type: 'session:revoked', sessionId});
      c.ws.close(4001, 'Session revoked');
      clients.delete(c);
    }
  }
}

function disconnectUser(userId: string) {
  for (const c of clients) {
    if (c.userId === userId) {
      sendJson(c.ws, {type: 'session:revoked', sessionId: c.sessionId});
      c.ws.close(4001, 'Access revoked');
      clients.delete(c);
    }
  }
}

function parseCookies(cookieHeader: string | undefined): Record<string, string> {
  const map: Record<string, string> = {};
  if (!cookieHeader) return map;
  for (const part of cookieHeader.split(';')) {
    const idx = part.indexOf('=');
    if (idx === -1) continue;
    const key = part.slice(0, idx).trim();
    const val = part.slice(idx + 1).trim();
    if (key) map[key] = decodeURIComponent(val);
  }
  return map;
}

function isHttpsRequest(req: express.Request | http.IncomingMessage): boolean {
  const proto = req.headers['x-forwarded-proto'];
  if (typeof proto === 'string' && proto.split(',')[0].trim() === 'https') return true;
  if ('secure' in req && (req as express.Request).secure) return true;
  return false;
}

function setSessionCookie(req: express.Request, res: express.Response, token: string, rememberMe = true) {
  const maxAge = rememberMe ? 60 * 60 * 24 * 30 : undefined; // 30 days when Remember me is checked
  const parts = [
    `${SESSION_COOKIE_NAME}=${encodeURIComponent(token)}`,
    'Path=/',
    'HttpOnly',
    ...(maxAge ? [`Max-Age=${maxAge}`] : []),
  ];
  if (isHttpsRequest(req) || IS_PROD) {
    parts.push('Secure', 'SameSite=None', 'Partitioned');
  } else {
    parts.push('SameSite=Lax');
  }
  res.setHeader('Set-Cookie', parts.join('; '));
}

function clearSessionCookie(req: express.Request, res: express.Response) {
  const parts = [
    `${SESSION_COOKIE_NAME}=`,
    'Path=/',
    'HttpOnly',
    'Max-Age=0',
  ];
  if (isHttpsRequest(req) || IS_PROD) {
    parts.push('Secure', 'SameSite=None', 'Partitioned');
  } else {
    parts.push('SameSite=Lax');
  }
  res.setHeader('Set-Cookie', parts.join('; '));
}

function extractToken(req: express.Request | http.IncomingMessage): {token: string | null; viaCookie: boolean} {
  const authHeader = req.headers.authorization;
  if (typeof authHeader === 'string' && authHeader.startsWith('Bearer ')) {
    const bearer = authHeader.slice(7).trim();
    if (bearer) return {token: bearer, viaCookie: false};
  }
  const cookies = parseCookies(req.headers.cookie);
  const cookieToken = cookies[SESSION_COOKIE_NAME];
  if (cookieToken) return {token: cookieToken, viaCookie: true};
  return {token: null, viaCookie: false};
}

function resolveSession(token: string | null): {user: StoredUser; session: StoredSession} | null {
  if (!token) return null;
  const session = store.findSessionByTokenHash(sha256(token));
  if (!session) return null;
  const user = store.findUserById(session.userId);
  if (!user || user.isDirectoryContact) return null;
  return {user, session};
}

// Verify Origin matches Host/X-Forwarded-Host or custom client header on cookie-authed mutations
function verifyCsrf(req: express.Request): boolean {
  const method = req.method.toUpperCase();
  if (!['POST', 'PUT', 'PATCH', 'DELETE'].includes(method)) return true;
  if (req.headers['x-requested-with'] === 'ConnectlyClient') return true;
  const origin = req.headers.origin;
  if (!origin) return true;
  try {
    const originHost = new URL(origin).host;
    const forwardedHost = typeof req.headers['x-forwarded-host'] === 'string'
      ? req.headers['x-forwarded-host'].split(',')[0].trim()
      : undefined;
    const host = forwardedHost || req.headers.host;
    return Boolean(host && originHost === host);
  } catch {
    return false;
  }
}

interface AuthedRequest extends express.Request {
  authUser?: StoredUser;
  authSession?: StoredSession;
}

function requireAuthAllowUnverified(req: AuthedRequest, res: express.Response, next: express.NextFunction) {
  const {token, viaCookie} = extractToken(req);
  if (viaCookie && !verifyCsrf(req)) {
    res.status(403).json({error: 'Invalid request origin'});
    return;
  }
  const resolved = resolveSession(token);
  if (!resolved) {
    res.status(401).json({error: 'Authentication required'});
    return;
  }
  if (!isEmailAuthorized(resolved.user.email, resolved.user)) {
    store.revokeAllUserSessions(resolved.user.id);
    disconnectUser(resolved.user.id);
    clearSessionCookie(req, res);
    res.status(403).json({error: 'Access restricted. Only authorized people can access Connectly.'});
    return;
  }
  store.touchSession(resolved.session.id);
  req.authUser = resolved.user;
  req.authSession = resolved.session;
  next();
}

function requireAuth(req: AuthedRequest, res: express.Response, next: express.NextFunction) {
  requireAuthAllowUnverified(req, res, () => {
    if (!req.authUser?.emailVerified) {
      res.status(403).json({
        error: 'Email verification is required before accessing Connectly.',
        requiresEmailVerification: true,
      });
      return;
    }
    next();
  });
}

function requireAdmin(req: AuthedRequest, res: express.Response, next: express.NextFunction) {
  requireAuth(req, res, () => {
    if (!req.authUser || !isUserAdmin(req.authUser)) {
      res.status(403).json({error: 'Administrator access required'});
      return;
    }
    next();
  });
}

function getClientIpKey(req: express.Request): string {
  const forwarded = req.headers['x-forwarded-for'];
  if (typeof forwarded === 'string') return forwarded.split(',')[0].trim();
  return req.socket.remoteAddress || 'local';
}

const MIME_TO_EXT: Record<string, string> = {
  'image/png': '.png',
  'image/jpeg': '.jpg',
  'image/jpg': '.jpg',
  'image/webp': '.webp',
  'image/gif': '.gif',
  'application/pdf': '.pdf',
  'text/plain': '.txt',
};

function createUserSessionAndNotify(
  req: express.Request,
  res: express.Response,
  user: StoredUser,
  explicitPlatform?: 'Web' | 'iOS' | 'Android' | 'Desktop',
  rememberMe = true,
): {token: string; session: StoredSession} {
  const token = generateToken();
  const uaInfo = parseUserAgent(req.headers['user-agent'], explicitPlatform);
  const ipSummary = summarizeIp(getClientIpKey(req));
  const now = new Date().toISOString();

  const session: StoredSession = {
    id: crypto.randomUUID(),
    userId: user.id,
    tokenHash: sha256(token),
    deviceLabel: uaInfo.deviceLabel,
    platform: uaInfo.platform,
    browser: uaInfo.browser,
    ipSummary,
    createdAt: now,
    lastActiveAt: now,
    revoked: false,
  };
  store.createSession(session);
  store.updateUser(user.id, {lastSeenAt: now});

  if (user.privacy.loginAlertsEnabled) {
    store.addLoginAlert(user.id, {
      deviceLabel: uaInfo.deviceLabel,
      platform: uaInfo.platform,
      ipSummary,
      createdAt: now,
    });
  }

  setSessionCookie(req, res, token, rememberMe);
  return {token, session};
}

function buildMessageAndBroadcast(
  sender: StoredUser,
  conversationId: string,
  content: string,
  attachment: MessageAttachment | null,
  replyToId: string | null | undefined,
  clientTempId?: string,
): {message?: ChatMessage; error?: string} {
  const conv = store.findConversationById(conversationId);
  if (!conv || !conv.participantIds.includes(sender.id)) {
    return {error: 'Conversation not found'};
  }
  const cleanContent = content.trim();
  if (!cleanContent && !attachment) {
    return {error: 'Message cannot be empty'};
  }
  if (attachment && !safeUrlSchema(attachment.url)) {
    return {error: 'Invalid attachment URL'};
  }

  let replyTo = null;
  if (replyToId) {
    const target = store.findMessageById(replyToId);
    if (target && target.conversationId === conversationId) {
      const targetSender = store.findUserById(target.senderId);
      replyTo = {
        id: target.id,
        senderId: target.senderId,
        senderName: targetSender?.displayName || 'Unknown',
        content: target.content.slice(0, 140),
        hasAttachment: Boolean(target.attachment),
      };
    }
  }

  const recipientId = conv.participantIds[0] === sender.id ? conv.participantIds[1] : conv.participantIds[0];
  const onlineIds = getOnlineUserIds();
  const recipientOnline = onlineIds.has(recipientId);
  const now = new Date().toISOString();

  const message: ChatMessage = {
    id: crypto.randomUUID(),
    conversationId,
    senderId: sender.id,
    content: cleanContent,
    attachment: attachment || null,
    replyTo,
    reactions: [],
    status: recipientOnline ? 'DELIVERED' : 'SENT',
    createdAt: now,
    deliveredAt: recipientOnline ? now : null,
    readAt: null,
    ...(clientTempId ? {clientTempId} : {}),
  };

  store.addMessage(message);

  if (clientTempId) {
    broadcastToUser(sender.id, {type: 'message:ack', clientTempId, message});
  }
  broadcastToUser(sender.id, {type: 'message:new', message});
  broadcastToUser(recipientId, {type: 'message:new', message});

  return {message};
}

async function startServer() {
  const app = express();
  app.set('trust proxy', 1);
  app.use(express.json({limit: '7mb'}));

  // Security headers compatible with iframe embedding
  app.use((_req, res, next) => {
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('Referrer-Policy', 'strict-origin-when-cross-origin');
    next();
  });

  // --- Health ---
  app.get('/api/health', (_req, res) => {
    res.json({ok: true, service: 'connectly', timestamp: new Date().toISOString()});
  });

  // --- Auth Endpoints ---
  app.post('/api/auth/register', (req, res) => {
    const rate = authLimiter.check(`register:${getClientIpKey(req)}`, 8, 60_000);
    if (!rate.allowed) {
      res.status(429).json({
        error: `Too many registration attempts. Try again in ${rate.retryAfterSeconds}s.`,
        retryAfterSeconds: rate.retryAfterSeconds,
      });
      return;
    }
    const parsed = registerSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({error: parsed.error.issues[0]?.message || 'Invalid registration data'});
      return;
    }
    const {displayName, username, email, password} = parsed.data;
    if (!isEmailAuthorized(email)) {
      res.status(403).json({error: 'Access restricted. Only authorized people can create an account.'});
      return;
    }
    if (store.findUserByEmail(email)) {
      res.status(409).json({error: 'An account with this email already exists'});
      return;
    }
    if (store.findUserByUsername(username)) {
      res.status(409).json({error: 'That username is already taken'});
      return;
    }

    const {hash, salt} = hashPassword(password);
    const otpCode = generateOtpCode();
    const now = new Date().toISOString();
    const user: StoredUser = {
      id: crypto.randomUUID(),
      email,
      username,
      displayName,
      about: 'Hey there, I am using Connectly.',
      avatarUrl: null,
      passwordHash: hash,
      passwordSalt: salt,
      emailVerified: false,
      twoFactorEnabled: false,
      totpSecret: null,
      pendingTotpSecret: null,
      backupCodeHashes: [],
      lastSeenAt: now,
      privacy: {
        lastSeenVisibility: 'EVERYONE',
        profilePhotoVisibility: 'EVERYONE',
        aboutVisibility: 'EVERYONE',
        storyVisibility: 'EVERYONE',
        readReceiptsEnabled: true,
        loginAlertsEnabled: true,
      },
      createdAt: now,
      isDirectoryContact: false,
      otpHash: sha256(otpCode),
      otpExpiresAt: new Date(Date.now() + 10 * 60_000).toISOString(),
      otpPurpose: 'VERIFY_EMAIL',
    };

    store.createUser(user);

    // Do not issue a session cookie or bearer token until email OTP verification succeeds.
    const smtpConfigured = Boolean(process.env.SMTP_HOST);
    res.status(201).json({
      user: store.toUserProfile(user, getOnlineUserIds()),
      requiresEmailVerification: true,
      emailDeliveryMode: smtpConfigured ? 'SMTP' : 'PREVIEW',
      ...(smtpConfigured ? {} : {previewOtpCode: otpCode}),
    });
  });

  app.post('/api/auth/verify-otp', (req, res) => {
    const rate = authLimiter.check(`otp:${getClientIpKey(req)}`, 10, 60_000);
    if (!rate.allowed) {
      res.status(429).json({
        error: `Too many verification attempts. Try again in ${rate.retryAfterSeconds}s.`,
        retryAfterSeconds: rate.retryAfterSeconds,
      });
      return;
    }
    const parsed = verifyOtpSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({error: parsed.error.issues[0]?.message || 'Invalid verification code'});
      return;
    }
    const user = store.findUserByEmail(parsed.data.email);
    if (!user || !user.otpHash || !user.otpExpiresAt) {
      res.status(400).json({error: 'No active verification code found'});
      return;
    }
    if (Date.now() > new Date(user.otpExpiresAt).getTime()) {
      res.status(400).json({error: 'Verification code expired. Request a new one.'});
      return;
    }
    const suppliedHash = Buffer.from(sha256(parsed.data.code), 'hex');
    const storedHash = Buffer.from(user.otpHash, 'hex');
    if (suppliedHash.length !== storedHash.length || !crypto.timingSafeEqual(suppliedHash, storedHash)) {
      res.status(400).json({error: 'Incorrect 6-digit verification code'});
      return;
    }

    if (!isEmailAuthorized(user.email, user)) {
      res.status(403).json({error: 'Access restricted. Only authorized people can access Connectly.'});
      return;
    }
    store.updateUser(user.id, {
      emailVerified: true,
      otpHash: null,
      otpExpiresAt: null,
      otpPurpose: null,
    });
    const {token} = createUserSessionAndNotify(req, res, user, undefined, true);
    res.json({
      verified: true,
      token,
      user: store.toUserProfile(user, getOnlineUserIds()),
    });
  });

  app.post('/api/auth/resend-otp', (req, res) => {
    const rate = authLimiter.check(`resend:${getClientIpKey(req)}`, 4, 60_000);
    if (!rate.allowed) {
      res.status(429).json({
        error: `Please wait ${rate.retryAfterSeconds}s before requesting another code.`,
        retryAfterSeconds: rate.retryAfterSeconds,
      });
      return;
    }
    const parsed = forgotPasswordSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({error: 'Valid email is required'});
      return;
    }
    const user = store.findUserByEmail(parsed.data.email);
    if (!user) {
      res.json({sent: true});
      return;
    }
    const otpCode = generateOtpCode();
    store.updateUser(user.id, {
      otpHash: sha256(otpCode),
      otpExpiresAt: new Date(Date.now() + 10 * 60_000).toISOString(),
      otpPurpose: 'VERIFY_EMAIL',
    });
    const smtpConfigured = Boolean(process.env.SMTP_HOST);
    res.json({
      sent: true,
      emailDeliveryMode: smtpConfigured ? 'SMTP' : 'PREVIEW',
      ...(smtpConfigured ? {} : {previewOtpCode: otpCode}),
    });
  });

  app.post('/api/auth/login', (req, res) => {
    const rate = authLimiter.check(`login:${getClientIpKey(req)}`, 10, 60_000);
    if (!rate.allowed) {
      res.status(429).json({
        error: `Too many sign-in attempts. Wait ${rate.retryAfterSeconds}s and try again.`,
        retryAfterSeconds: rate.retryAfterSeconds,
      });
      return;
    }
    const parsed = loginSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({error: parsed.error.issues[0]?.message || 'Invalid credentials'});
      return;
    }
    const {email, password, totpCode, backupCode, rememberMe = true, platform} = parsed.data;
    const user = store.findUserByEmail(email);
    if (!user || !verifyPassword(password, user.passwordHash, user.passwordSalt)) {
      res.status(401).json({error: 'Invalid email or password'});
      return;
    }
    if (!isEmailAuthorized(user.email, user)) {
      res.status(403).json({error: 'Access restricted. Only authorized people can access Connectly.'});
      return;
    }
    if (!user.emailVerified) {
      const otpCode = generateOtpCode();
      store.updateUser(user.id, {
        otpHash: sha256(otpCode),
        otpExpiresAt: new Date(Date.now() + 10 * 60_000).toISOString(),
        otpPurpose: 'VERIFY_EMAIL',
      });
      const smtpConfigured = Boolean(process.env.SMTP_HOST);
      res.status(403).json({
        error: 'Verify your email address before signing in.',
        requiresEmailVerification: true,
        emailDeliveryMode: smtpConfigured ? 'SMTP' : 'PREVIEW',
        ...(smtpConfigured ? {} : {previewOtpCode: otpCode}),
      });
      return;
    }

    if (user.twoFactorEnabled && user.totpSecret) {
      let secondFactorOk = false;
      if (totpCode && verifyTotpCode(user.totpSecret, totpCode)) {
        secondFactorOk = true;
      } else if (backupCode) {
        const cleanBackupHash = sha256(backupCode.trim().toUpperCase());
        const idx = user.backupCodeHashes.indexOf(cleanBackupHash);
        if (idx !== -1) {
          user.backupCodeHashes.splice(idx, 1);
          store.updateUser(user.id, {backupCodeHashes: user.backupCodeHashes});
          secondFactorOk = true;
        }
      }
      if (!secondFactorOk) {
        res.status(401).json({
          error: totpCode || backupCode ? 'Invalid authenticator or backup code' : 'Two-factor authentication code required',
          requiresTwoFactor: true,
        });
        return;
      }
    }

    const {token} = createUserSessionAndNotify(req, res, user, platform, rememberMe);
    res.json({
      token,
      user: store.toUserProfile(user, getOnlineUserIds()),
      rateLimitRemaining: rate.remaining,
    });
  });

  app.post('/api/auth/forgot-password', (req, res) => {
    const rate = authLimiter.check(`forgot:${getClientIpKey(req)}`, 5, 60_000);
    if (!rate.allowed) {
      res.status(429).json({
        error: `Too many reset requests. Try again in ${rate.retryAfterSeconds}s.`,
        retryAfterSeconds: rate.retryAfterSeconds,
      });
      return;
    }
    const parsed = forgotPasswordSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({error: parsed.error.issues[0]?.message || 'Enter a valid email'});
      return;
    }
    const user = store.findUserByEmail(parsed.data.email);
    const smtpConfigured = Boolean(process.env.SMTP_HOST);
    if (!user) {
      res.json({sent: true, emailDeliveryMode: smtpConfigured ? 'SMTP' : 'PREVIEW'});
      return;
    }
    const otpCode = generateOtpCode();
    store.updateUser(user.id, {
      otpHash: sha256(otpCode),
      otpExpiresAt: new Date(Date.now() + 10 * 60_000).toISOString(),
      otpPurpose: 'RESET_PASSWORD',
    });
    res.json({
      sent: true,
      emailDeliveryMode: smtpConfigured ? 'SMTP' : 'PREVIEW',
      ...(smtpConfigured ? {} : {previewOtpCode: otpCode}),
    });
  });

  app.post('/api/auth/reset-password', (req, res) => {
    const rate = authLimiter.check(`reset:${getClientIpKey(req)}`, 8, 60_000);
    if (!rate.allowed) {
      res.status(429).json({
        error: `Too many attempts. Try again in ${rate.retryAfterSeconds}s.`,
        retryAfterSeconds: rate.retryAfterSeconds,
      });
      return;
    }
    const parsed = resetPasswordSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({error: parsed.error.issues[0]?.message || 'Invalid reset input'});
      return;
    }
    const user = store.findUserByEmail(parsed.data.email);
    if (!user || !user.otpHash || !user.otpExpiresAt || user.otpPurpose !== 'RESET_PASSWORD') {
      res.status(400).json({error: 'No active reset request for this email'});
      return;
    }
    if (Date.now() > new Date(user.otpExpiresAt).getTime()) {
      res.status(400).json({error: 'Reset code expired. Request a new code.'});
      return;
    }
    const suppliedResetHash = Buffer.from(sha256(parsed.data.code), 'hex');
    const storedResetHash = Buffer.from(user.otpHash, 'hex');
    if (suppliedResetHash.length !== storedResetHash.length || !crypto.timingSafeEqual(suppliedResetHash, storedResetHash)) {
      res.status(400).json({error: 'Incorrect 6-digit reset code'});
      return;
    }
    const {hash, salt} = hashPassword(parsed.data.newPassword);
    store.updateUser(user.id, {
      passwordHash: hash,
      passwordSalt: salt,
      otpHash: null,
      otpExpiresAt: null,
      otpPurpose: null,
    });
    // Revoke all existing sessions so stolen tokens cannot remain active after password reset
    const revokedIds = store.revokeAllUserSessions(user.id);
    for (const sid of revokedIds) {
      disconnectSession(sid);
    }
    res.json({reset: true});
  });

  app.post('/api/auth/logout', requireAuthAllowUnverified, (req: AuthedRequest, res) => {
    if (req.authUser && req.authSession) {
      store.revokeSession(req.authUser.id, req.authSession.id);
      disconnectSession(req.authSession.id);
    }
    clearSessionCookie(req, res);
    res.json({ok: true});
  });

  app.get('/api/auth/me', requireAuthAllowUnverified, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    if (!user.emailVerified) {
      res.status(403).json({
        error: 'Email verification required.',
        requiresEmailVerification: true,
      });
      return;
    }
    res.json({
      user: store.toUserProfile(user, getOnlineUserIds()),
      sessionId: req.authSession!.id,
    });
  });

  // --- Profile & Users ---
  app.patch('/api/users/me', requireAuth, (req: AuthedRequest, res) => {
    const parsed = profileUpdateSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({error: parsed.error.issues[0]?.message || 'Invalid profile update'});
      return;
    }
    const user = req.authUser!;
    const patch: Partial<StoredUser> = {};
    if (parsed.data.displayName !== undefined) patch.displayName = parsed.data.displayName;
    if (parsed.data.about !== undefined) patch.about = parsed.data.about;
    if (parsed.data.themeColor !== undefined) patch.themeColor = parsed.data.themeColor;
    if (parsed.data.avatarUrl !== undefined) {
      if (!safeUrlSchema(parsed.data.avatarUrl)) {
        res.status(400).json({error: 'Invalid profile picture URL'});
        return;
      }
      patch.avatarUrl = parsed.data.avatarUrl;
    }
    if (parsed.data.username !== undefined && parsed.data.username !== user.username) {
      const taken = store.findUserByUsername(parsed.data.username);
      if (taken && taken.id !== user.id) {
        res.status(409).json({error: 'Username is already taken'});
        return;
      }
      patch.username = parsed.data.username;
    }
    store.updateUser(user.id, patch);
    res.json({user: store.toUserProfile(user, getOnlineUserIds())});
  });

  app.patch('/api/users/me/privacy', requireAuth, (req: AuthedRequest, res) => {
    const parsed = privacyUpdateSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({error: 'Invalid privacy settings'});
      return;
    }
    const user = req.authUser!;
    const updatedPrivacy = {...user.privacy, ...parsed.data};
    store.updateUser(user.id, {privacy: updatedPrivacy});
    res.json({user: store.toUserProfile(user, getOnlineUserIds())});
  });

  app.delete('/api/users/me', requireAuth, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    const sessions = store.getUserSessions(user.id);
    for (const s of sessions) {
      disconnectSession(s.id);
    }
    store.deleteUser(user.id);
    clearSessionCookie(req, res);
    res.json({deleted: true});
  });

  app.get('/api/users/search', requireAuth, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    const q = typeof req.query.q === 'string' ? req.query.q.trim().toLowerCase() : '';
    const onlineIds = getOnlineUserIds();
    const matches = store
      .getAllUsers()
      .filter((u) => u.id !== user.id)
      .filter((u) => {
        if (!q) return true;
        return (
          u.displayName.toLowerCase().includes(q) ||
          u.username.toLowerCase().includes(q) ||
          (!u.isDirectoryContact && u.email.toLowerCase().includes(q))
        );
      })
      .slice(0, 30)
      .map((u) => store.toPublicSummary(u, onlineIds));
    res.json({users: matches});
  });

  // --- File Uploads ---
  app.post('/api/uploads', requireAuth, (req: AuthedRequest, res) => {
    const rate = uploadLimiter.check(`upload:${req.authUser!.id}`, 20, 60_000);
    if (!rate.allowed) {
      res.status(429).json({error: 'Upload rate limit reached. Please wait a moment.'});
      return;
    }
    const {name, mimeType, dataBase64} = req.body || {};
    if (typeof name !== 'string' || typeof mimeType !== 'string' || typeof dataBase64 !== 'string') {
      res.status(400).json({error: 'Invalid upload payload'});
      return;
    }
    const cleanMime = mimeType.toLowerCase();
    const ext = MIME_TO_EXT[cleanMime];
    if (!ext) {
      res.status(400).json({error: 'Unsupported file type. Upload PNG, JPG, WebP, GIF, PDF, or TXT.'});
      return;
    }
    const base64Body = dataBase64.includes(',') ? dataBase64.split(',')[1] : dataBase64;
    const buffer = Buffer.from(base64Body, 'base64');
    if (buffer.length === 0 || buffer.length > 4 * 1024 * 1024) {
      res.status(400).json({error: 'File must be smaller than 4 MB'});
      return;
    }
    const id = crypto.randomUUID();
    const safeFilename = `${id}${ext}`;
    const targetPath = path.resolve(UPLOADS_DIR, safeFilename);
    if (!targetPath.startsWith(UPLOADS_DIR + path.sep)) {
      res.status(400).json({error: 'Invalid file destination'});
      return;
    }
    fs.writeFileSync(targetPath, buffer);
    store.recordUpload(safeFilename, req.authUser!.id);
    const kind: 'IMAGE' | 'FILE' = cleanMime.startsWith('image/') ? 'IMAGE' : 'FILE';
    const attachment: MessageAttachment = {
      id,
      url: `/api/uploads/${safeFilename}`,
      name: path.basename(name).slice(0, 120),
      mimeType: cleanMime,
      sizeBytes: buffer.length,
      kind,
    };
    res.status(201).json({attachment});
  });

  app.get('/api/uploads/:filename', requireAuth, (req: AuthedRequest, res) => {
    const raw = req.params.filename;
    if (!raw || !/^[a-f0-9-]{36}\.(png|jpg|webp|gif|pdf|txt)$/.test(raw)) {
      res.status(400).json({error: 'Invalid filename'});
      return;
    }
    const resolved = path.resolve(UPLOADS_DIR, raw);
    if (!resolved.startsWith(UPLOADS_DIR + path.sep) || !fs.existsSync(resolved)) {
      res.status(404).json({error: 'File not found'});
      return;
    }
    if (!store.canUserAccessUpload(req.authUser!.id, raw)) {
      res.status(403).json({error: 'You are not authorized to view this file'});
      return;
    }
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('Cache-Control', 'private, max-age=86400');
    res.sendFile(resolved);
  });

  // --- Conversations & Messages ---
  app.get('/api/conversations', requireAuth, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    res.json({conversations: store.getUserConversations(user.id, getOnlineUserIds())});
  });

  app.post('/api/conversations', requireAuth, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    const participantId = typeof req.body?.participantId === 'string' ? req.body.participantId : '';
    const target = store.findUserById(participantId);
    if (!target || target.id === user.id) {
      res.status(404).json({error: 'Contact not found'});
      return;
    }
    const conv = store.getOrCreateConversation(user.id, target.id);
    const list = store.getUserConversations(user.id, getOnlineUserIds());
    const summary = list.find((c) => c.id === conv.id);
    res.status(201).json({conversation: summary});
  });

  app.get('/api/conversations/:id/messages', requireAuth, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    const conv = store.findConversationById(req.params.id);
    if (!conv || !conv.participantIds.includes(user.id)) {
      res.status(404).json({error: 'Conversation not found'});
      return;
    }
    const messages = store.getMessages(conv.id, 150);
    // Mark incoming messages as delivered
    const deliveredIds = store.markMessagesStatus(conv.id, user.id, 'DELIVERED');
    if (deliveredIds.length > 0) {
      const otherId = conv.participantIds[0] === user.id ? conv.participantIds[1] : conv.participantIds[0];
      broadcastToUser(otherId, {
        type: 'message:status',
        conversationId: conv.id,
        messageIds: deliveredIds,
        status: 'DELIVERED',
        timestamp: new Date().toISOString(),
      });
    }
    res.json({messages});
  });

  app.post('/api/messages', requireAuth, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    const parsed = messagePayloadSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({error: parsed.error.issues[0]?.message || 'Invalid message payload'});
      return;
    }
    const result = buildMessageAndBroadcast(
      user,
      parsed.data.conversationId,
      parsed.data.content,
      parsed.data.attachment || null,
      parsed.data.replyToId,
      parsed.data.clientTempId,
    );
    if (result.error) {
      res.status(400).json({error: result.error});
      return;
    }
    res.status(201).json({message: result.message});
  });

  app.post('/api/conversations/:id/read', requireAuth, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    const conv = store.findConversationById(req.params.id);
    if (!conv || !conv.participantIds.includes(user.id)) {
      res.status(404).json({error: 'Conversation not found'});
      return;
    }
    const readIds = store.markMessagesStatus(conv.id, user.id, 'READ');
    if (readIds.length > 0 && user.privacy.readReceiptsEnabled) {
      const otherId = conv.participantIds[0] === user.id ? conv.participantIds[1] : conv.participantIds[0];
      broadcastToUser(otherId, {
        type: 'message:status',
        conversationId: conv.id,
        messageIds: readIds,
        status: 'READ',
        timestamp: new Date().toISOString(),
      });
    }
    res.json({updatedCount: readIds.length});
  });

  app.post('/api/messages/:id/react', requireAuth, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    const emoji = typeof req.body?.emoji === 'string' ? req.body.emoji : '';
    const msg = store.findMessageById(req.params.id);
    if (!msg) {
      res.status(404).json({error: 'Message not found'});
      return;
    }
    const conv = store.findConversationById(msg.conversationId);
    if (!conv || !conv.participantIds.includes(user.id)) {
      res.status(403).json({error: 'Not authorized'});
      return;
    }
    const updated = store.toggleReaction(conv.id, msg.id, user.id, emoji);
    if (!updated) {
      res.status(400).json({error: 'Invalid reaction'});
      return;
    }
    for (const pid of conv.participantIds) {
      broadcastToUser(pid, {
        type: 'message:reaction',
        conversationId: conv.id,
        messageId: msg.id,
        reactions: updated.reactions,
      });
    }
    res.json({reactions: updated.reactions});
  });

  // --- Stories (24h expiry, privacy enforced) ---
  app.get('/api/stories', requireAuth, (req: AuthedRequest, res) => {
    res.json({stories: store.getActiveStories(req.authUser!.id)});
  });

  app.post('/api/stories', requireAuth, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    const parsed = storyCreateSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({error: parsed.error.issues[0]?.message || 'Invalid story'});
      return;
    }
    if (parsed.data.mediaUrl && !safeUrlSchema(parsed.data.mediaUrl)) {
      res.status(400).json({error: 'Invalid media URL'});
      return;
    }
    const now = Date.now();
    const story: StoryItem = {
      id: crypto.randomUUID(),
      authorId: user.id,
      authorName: user.displayName,
      authorUsername: user.username,
      authorAvatarUrl: user.avatarUrl,
      mediaType: parsed.data.mediaType,
      mediaUrl: parsed.data.mediaUrl || null,
      caption: parsed.data.caption,
      backgroundStyle: parsed.data.backgroundStyle,
      privacy: parsed.data.privacy,
      createdAt: new Date(now).toISOString(),
      expiresAt: new Date(now + 24 * 60 * 60_000).toISOString(),
      viewers: [],
      reactions: [],
      replies: [],
    };
    store.addStory(story);
    broadcastToAuthorizedStoryUsers(story, {type: 'story:new', story});
    res.status(201).json({story});
  });

  app.post('/api/stories/:id/view', requireAuth, (req: AuthedRequest, res) => {
    const existing = store.findStoryById(req.params.id);
    if (!existing || !store.canViewStory(req.authUser!.id, existing)) {
      res.status(404).json({error: 'Story not found or unauthorized'});
      return;
    }
    const updated = store.recordStoryView(req.params.id, req.authUser!);
    if (!updated) {
      res.status(404).json({error: 'Story not found or expired'});
      return;
    }
    broadcastToAuthorizedStoryUsers(updated, {type: 'story:updated', story: updated});
    res.json({story: updated});
  });

  app.post('/api/stories/:id/react', requireAuth, (req: AuthedRequest, res) => {
    const existing = store.findStoryById(req.params.id);
    if (!existing || !store.canViewStory(req.authUser!.id, existing)) {
      res.status(404).json({error: 'Story not found or unauthorized'});
      return;
    }
    const emoji = typeof req.body?.emoji === 'string' ? req.body.emoji : '';
    const updated = store.reactToStory(req.params.id, req.authUser!, emoji);
    if (!updated) {
      res.status(404).json({error: 'Story not found or expired'});
      return;
    }
    broadcastToAuthorizedStoryUsers(updated, {type: 'story:updated', story: updated});
    res.json({story: updated});
  });

  app.post('/api/stories/:id/reply', requireAuth, (req: AuthedRequest, res) => {
    const existing = store.findStoryById(req.params.id);
    if (!existing || !store.canViewStory(req.authUser!.id, existing)) {
      res.status(404).json({error: 'Story not found or unauthorized'});
      return;
    }
    const text = typeof req.body?.text === 'string' ? req.body.text : '';
    const updated = store.replyToStory(req.params.id, req.authUser!, text);
    if (!updated) {
      res.status(404).json({error: 'Story not found or expired'});
      return;
    }
    broadcastToAuthorizedStoryUsers(updated, {type: 'story:updated', story: updated});
    res.json({story: updated});
  });

  app.delete('/api/stories/:id', requireAuth, (req: AuthedRequest, res) => {
    const ok = store.deleteStory(req.params.id, req.authUser!.id);
    if (!ok) {
      res.status(404).json({error: 'Story not found'});
      return;
    }
    broadcastToAll({type: 'story:deleted', storyId: req.params.id});
    res.json({deleted: true});
  });

  // --- Security, Sessions, Alerts, Access Control & 2FA ---
  app.get('/api/security/overview', requireAuth, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    const admin = isUserAdmin(user);
    const envEmails = getEnvAuthorizedEmails();
    const ac = store.getAccessControl();
    const overview: SecurityOverview = {
      twoFactorEnabled: user.twoFactorEnabled,
      hasBackupCodes: user.backupCodeHashes.length > 0,
      backupCodesRemaining: user.backupCodeHashes.length,
      activeSessions: store.getUserSessions(user.id, req.authSession!.id),
      loginAlerts: store.getLoginAlerts(user.id),
      e2eeStatus: 'PENDING_BACKEND_EXCHANGE',
      isAdmin: admin,
      ...(admin
        ? {
            accessControl: {
              inviteOnly: ac.inviteOnly || envEmails.length > 0,
              authorizedEmails: ac.authorizedEmails,
              envOverrideActive: envEmails.length > 0,
              envAuthorizedCount: envEmails.length,
            },
          }
        : {}),
    };
    res.json(overview);
  });

  app.patch('/api/security/access-control', requireAdmin, (req: AuthedRequest, res) => {
    const parsed = accessControlUpdateSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({error: 'Invalid access control setting'});
      return;
    }
    if (getEnvAuthorizedEmails().length > 0) {
      res.status(400).json({error: 'Server environment variable AUTHORIZED_EMAILS overrides in-app toggle'});
      return;
    }
    // Automatically ensure the admin's own email is included when turning invite-only on
    if (parsed.data.inviteOnly && req.authUser) {
      store.addAuthorizedEmail(req.authUser.email);
    }
    store.setInviteOnly(parsed.data.inviteOnly);
    const ac = store.getAccessControl();
    res.json({
      accessControl: {
        inviteOnly: ac.inviteOnly,
        authorizedEmails: ac.authorizedEmails,
        envOverrideActive: false,
        envAuthorizedCount: 0,
      },
    });
  });

  app.post('/api/security/access-control/emails', requireAdmin, (req: AuthedRequest, res) => {
    const parsed = authorizedEmailSchema.safeParse(req.body);
    if (!parsed.success) {
      res.status(400).json({error: parsed.error.issues[0]?.message || 'Enter a valid email address'});
      return;
    }
    const list = store.addAuthorizedEmail(parsed.data.email);
    const envEmails = getEnvAuthorizedEmails();
    res.status(201).json({
      accessControl: {
        inviteOnly: store.getAccessControl().inviteOnly || envEmails.length > 0,
        authorizedEmails: list,
        envOverrideActive: envEmails.length > 0,
        envAuthorizedCount: envEmails.length,
      },
    });
  });

  app.delete('/api/security/access-control/emails/:email', requireAdmin, (req: AuthedRequest, res) => {
    const targetEmail = decodeURIComponent(req.params.email || '').trim().toLowerCase();
    if (!targetEmail) {
      res.status(400).json({error: 'Email is required'});
      return;
    }
    if (req.authUser && targetEmail === req.authUser.email.toLowerCase()) {
      res.status(400).json({error: 'You cannot remove your own admin email'});
      return;
    }
    const list = store.removeAuthorizedEmail(targetEmail);
    // Immediately revoke access for removed user if invite-only mode is active
    if (store.getAccessControl().inviteOnly) {
      const removedUser = store.findUserByEmail(targetEmail);
      if (removedUser && !isUserAdmin(removedUser)) {
        store.revokeAllUserSessions(removedUser.id);
        disconnectUser(removedUser.id);
      }
    }
    const envEmails = getEnvAuthorizedEmails();
    res.json({
      accessControl: {
        inviteOnly: store.getAccessControl().inviteOnly || envEmails.length > 0,
        authorizedEmails: list,
        envOverrideActive: envEmails.length > 0,
        envAuthorizedCount: envEmails.length,
      },
    });
  });

  app.post('/api/security/alerts/acknowledge', requireAuth, (req: AuthedRequest, res) => {
    store.acknowledgeAlerts(req.authUser!.id);
    res.json({ok: true});
  });

  app.delete('/api/sessions/:id', requireAuth, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    const targetId = req.params.id;
    const ok = store.revokeSession(user.id, targetId);
    if (!ok) {
      res.status(404).json({error: 'Session not found'});
      return;
    }
    disconnectSession(targetId);
    res.json({revoked: true, currentRevoked: targetId === req.authSession!.id});
  });

  app.post('/api/sessions/revoke-others', requireAuth, (req: AuthedRequest, res) => {
    const revoked = store.revokeAllOtherSessions(req.authUser!.id, req.authSession!.id);
    for (const id of revoked) {
      disconnectSession(id);
    }
    res.json({revokedCount: revoked.length});
  });

  app.post('/api/security/2fa/setup', requireAuth, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    const secret = generateTotpSecret();
    store.updateUser(user.id, {pendingTotpSecret: secret});
    const issuer = encodeURIComponent('Connectly');
    const account = encodeURIComponent(user.email);
    const otpauthUri = `otpauth://totp/${issuer}:${account}?secret=${secret}&issuer=${issuer}&algorithm=SHA1&digits=6&period=30`;
    res.json({secret, otpauthUri});
  });

  app.post('/api/security/2fa/enable', requireAuth, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    const code = typeof req.body?.code === 'string' ? req.body.code.trim() : '';
    if (!user.pendingTotpSecret) {
      res.status(400).json({error: 'Start 2FA setup first'});
      return;
    }
    if (!verifyTotpCode(user.pendingTotpSecret, code)) {
      res.status(400).json({error: 'That 6-digit authenticator code did not match. Check your device clock and try again.'});
      return;
    }
    const backupCodes = generateBackupCodes(6);
    store.updateUser(user.id, {
      twoFactorEnabled: true,
      totpSecret: user.pendingTotpSecret,
      pendingTotpSecret: null,
      backupCodeHashes: backupCodes.map((c) => sha256(c)),
    });
    res.json({enabled: true, backupCodes});
  });

  app.post('/api/security/2fa/disable', requireAuth, (req: AuthedRequest, res) => {
    const user = req.authUser!;
    const password = typeof req.body?.password === 'string' ? req.body.password : '';
    if (!verifyPassword(password, user.passwordHash, user.passwordSalt)) {
      res.status(401).json({error: 'Enter your current password to disable 2FA'});
      return;
    }
    store.updateUser(user.id, {
      twoFactorEnabled: false,
      totpSecret: null,
      pendingTotpSecret: null,
      backupCodeHashes: [],
    });
    res.json({enabled: false});
  });

  // --- Frontend Serving ---
  if (IS_PROD && fs.existsSync(path.resolve(process.cwd(), 'dist'))) {
    const distDir = path.resolve(process.cwd(), 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req, res) => {
      res.sendFile(path.resolve(distDir, 'index.html'));
    });
  } else {
    const {createServer: createViteServer} = await import('vite');
    const vite = await createViteServer({
      server: {
        middlewareMode: true,
        hmr: false,
        ws: false,
      },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  }

  // --- HTTP + WebSocket Server ---
  const server = http.createServer(app);
  const wss = new WebSocketServer({server, path: '/ws'});

  function registerClient(ws: WebSocket, user: StoredUser, session: StoredSession): ConnectedClient {
    const wasOnline = getOnlineUserIds().has(user.id);
    const client: ConnectedClient = {
      ws,
      userId: user.id,
      sessionId: session.id,
      activeConversationId: null,
    };
    clients.add(client);
    sendJson(ws, {type: 'auth:ok', userId: user.id});

    if (!wasOnline) {
      broadcastPresence(user, true, new Date().toISOString());
    }
    return client;
  }

  wss.on('connection', (ws, req) => {
    let client: ConnectedClient | null = null;

    // Support automatic HttpOnly cookie auth on WS upgrade (only verified, authorized accounts)
    const {token} = extractToken(req);
    const initialResolved = resolveSession(token);
    if (
      initialResolved &&
      initialResolved.user.emailVerified &&
      isEmailAuthorized(initialResolved.user.email, initialResolved.user)
    ) {
      client = registerClient(ws, initialResolved.user, initialResolved.session);
    }

    ws.on('message', (raw) => {
      let event: WsClientEvent;
      try {
        event = JSON.parse(String(raw)) as WsClientEvent;
      } catch {
        sendJson(ws, {type: 'error', message: 'Invalid JSON event'});
        return;
      }

      if (event.type === 'ping') {
        sendJson(ws, {type: 'pong'});
        return;
      }

      if (event.type === 'auth') {
        const resolved = resolveSession(event.token);
        if (!resolved || !resolved.user.emailVerified || !isEmailAuthorized(resolved.user.email, resolved.user)) {
          sendJson(ws, {type: 'auth:error', message: 'Authorized, verified session required'});
          return;
        }
        if (client) clients.delete(client);
        client = registerClient(ws, resolved.user, resolved.session);
        return;
      }

      if (!client) {
        sendJson(ws, {type: 'auth:error', message: 'Authenticate before sending events'});
        return;
      }

      const user = store.findUserById(client.userId);
      if (
        !user ||
        !user.emailVerified ||
        !store.isSessionActive(client.sessionId) ||
        !isEmailAuthorized(user.email, user)
      ) {
        sendJson(ws, {type: 'session:revoked', sessionId: client.sessionId});
        ws.close(4001, 'Access revoked');
        clients.delete(client);
        return;
      }

      if (event.type === 'conversation:join') {
        const conv = store.findConversationById(event.conversationId);
        if (conv && conv.participantIds.includes(user.id)) {
          client.activeConversationId = conv.id;
        }
        return;
      }

      if (event.type === 'typing:update') {
        const conv = store.findConversationById(event.conversationId);
        if (!conv || !conv.participantIds.includes(user.id)) return;
        const otherId = conv.participantIds[0] === user.id ? conv.participantIds[1] : conv.participantIds[0];
        broadcastToUser(otherId, {
          type: 'typing:update',
          conversationId: conv.id,
          userId: user.id,
          isTyping: Boolean(event.isTyping),
        });
        return;
      }

      if (event.type === 'message:send') {
        const result = buildMessageAndBroadcast(
          user,
          event.conversationId,
          event.content,
          event.attachment || null,
          event.replyToId,
          event.clientTempId,
        );
        if (result.error) {
          sendJson(ws, {type: 'error', message: result.error});
        }
        return;
      }

      if (event.type === 'message:read') {
        const conv = store.findConversationById(event.conversationId);
        if (!conv || !conv.participantIds.includes(user.id)) return;
        const readIds = store.markMessagesStatus(conv.id, user.id, 'READ', event.messageIds);
        if (readIds.length > 0 && user.privacy.readReceiptsEnabled) {
          const otherId = conv.participantIds[0] === user.id ? conv.participantIds[1] : conv.participantIds[0];
          broadcastToUser(otherId, {
            type: 'message:status',
            conversationId: conv.id,
            messageIds: readIds,
            status: 'READ',
            timestamp: new Date().toISOString(),
          });
        }
        return;
      }

      if (event.type === 'message:react') {
        const conv = store.findConversationById(event.conversationId);
        if (!conv || !conv.participantIds.includes(user.id)) return;
        const updated = store.toggleReaction(conv.id, event.messageId, user.id, event.emoji);
        if (!updated) return;
        for (const pid of conv.participantIds) {
          broadcastToUser(pid, {
            type: 'message:reaction',
            conversationId: conv.id,
            messageId: event.messageId,
            reactions: updated.reactions,
          });
        }
      }
    });

    ws.on('close', () => {
      if (!client) return;
      const uid = client.userId;
      clients.delete(client);
      if (!getOnlineUserIds().has(uid)) {
        const lastSeenAt = new Date().toISOString();
        const disconnectedUser = store.updateUser(uid, {lastSeenAt});
        if (disconnectedUser) {
          broadcastPresence(disconnectedUser, false, lastSeenAt);
        }
      }
    });
  });

  server.listen(PORT, '0.0.0.0', () => {
    console.log(`Connectly server listening on http://localhost:${PORT}`);
  });
}

startServer().catch((err) => {
  console.error('Failed to start Connectly server:', err);
  process.exit(1);
});
