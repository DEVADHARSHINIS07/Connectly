import {z} from 'zod';

export const usernameRegex = /^[a-z0-9_.]{3,28}$/;

export const loginSchema = z.object({
  email: z.string().trim().email('Enter a valid email address').max(120),
  password: z.string().min(6, 'Password must be at least 6 characters').max(128),
  totpCode: z.string().trim().regex(/^\d{6}$/, 'Enter the 6-digit code').optional(),
  backupCode: z.string().trim().min(6).max(20).optional(),
  rememberMe: z.boolean().optional(),
  platform: z.enum(['Web', 'iOS', 'Android', 'Desktop']).optional(),
});

export const registerSchema = z.object({
  displayName: z.string().trim().min(2, 'Display name is required').max(60),
  username: z
    .string()
    .trim()
    .toLowerCase()
    .regex(usernameRegex, 'Use 3–28 lowercase letters, numbers, underscores, or dots'),
  email: z.string().trim().toLowerCase().email('Enter a valid email address').max(120),
  password: z
    .string()
    .min(8, 'Use at least 8 characters')
    .max(128)
    .regex(/[A-Za-z]/, 'Include at least one letter')
    .regex(/[0-9]/, 'Include at least one number'),
  platform: z.enum(['Web', 'iOS', 'Android', 'Desktop']).optional(),
});

export const verifyOtpSchema = z.object({
  email: z.string().trim().toLowerCase().email().max(120),
  code: z.string().trim().regex(/^\d{6}$/, 'Enter the 6-digit verification code'),
});

export const forgotPasswordSchema = z.object({
  email: z.string().trim().toLowerCase().email('Enter a valid email address').max(120),
});

export const resetPasswordSchema = z.object({
  email: z.string().trim().toLowerCase().email().max(120),
  code: z.string().trim().regex(/^\d{6}$/, 'Enter the 6-digit reset code'),
  newPassword: z
    .string()
    .min(8, 'Use at least 8 characters')
    .max(128)
    .regex(/[A-Za-z]/, 'Include at least one letter')
    .regex(/[0-9]/, 'Include at least one number'),
});

export const profileUpdateSchema = z.object({
  displayName: z.string().trim().min(2).max(60).optional(),
  username: z.string().trim().toLowerCase().regex(usernameRegex).optional(),
  about: z.string().trim().max(160).optional(),
  avatarUrl: z.string().max(500).nullable().optional(),
  themeColor: z
    .string()
    .trim()
    .regex(/^(connectly|cyan|orchid|emerald|amber|rose|#[0-9a-fA-F]{6})$/, 'Invalid theme color')
    .optional(),
});

export const privacyUpdateSchema = z.object({
  lastSeenVisibility: z.enum(['EVERYONE', 'CONTACTS', 'NOBODY']).optional(),
  profilePhotoVisibility: z.enum(['EVERYONE', 'CONTACTS', 'NOBODY']).optional(),
  aboutVisibility: z.enum(['EVERYONE', 'CONTACTS', 'NOBODY']).optional(),
  storyVisibility: z.enum(['EVERYONE', 'CONTACTS', 'NOBODY']).optional(),
  readReceiptsEnabled: z.boolean().optional(),
  loginAlertsEnabled: z.boolean().optional(),
});

export const messagePayloadSchema = z.object({
  conversationId: z.string().min(1).max(120),
  content: z.string().trim().max(4000),
  replyToId: z.string().max(120).nullable().optional(),
  clientTempId: z.string().max(120).optional(),
  attachment: z
    .object({
      id: z.string().min(1).max(120),
      url: z.string().min(1).max(500),
      name: z.string().min(1).max(160),
      mimeType: z.string().min(1).max(120),
      sizeBytes: z.number().int().positive().max(4 * 1024 * 1024),
      kind: z.enum(['IMAGE', 'FILE']),
    })
    .nullable()
    .optional(),
});

export const storyCreateSchema = z.object({
  mediaType: z.enum(['TEXT', 'IMAGE', 'VIDEO']),
  mediaUrl: z.string().max(500).nullable().optional(),
  caption: z.string().trim().max(280),
  backgroundStyle: z.string().max(80).default('navy-violet'),
  privacy: z.enum(['EVERYONE', 'CONTACTS', 'NOBODY']).default('EVERYONE'),
});

export const authorizedEmailSchema = z.object({
  email: z.string().trim().toLowerCase().email('Enter a valid email address').max(120),
});

export const accessControlUpdateSchema = z.object({
  inviteOnly: z.boolean(),
});

export const safeUrlSchema = (url: string | null | undefined): boolean => {
  if (!url) return true;
  if (url.startsWith('/api/uploads/') || url.startsWith('/src/assets/images/')) {
    return !url.includes('..');
  }
  try {
    const parsed = new URL(url);
    return parsed.protocol === 'https:' || parsed.protocol === 'http:';
  } catch {
    return false;
  }
};

