import type {
  AccessControlSettings,
  ChatMessage,
  ConversationSummary,
  MessageAttachment,
  MessageReaction,
  PrivacyVisibility,
  PublicUserSummary,
  SecurityOverview,
  StoryItem,
  StoryMediaType,
  UserPrivacySettings,
  UserProfile,
} from '../shared/types';

// Optional external Spring Boot REST base (preserves monorepo backend adapter pattern).
const API_BASE = (import.meta.env.VITE_SPRING_API_URL || '').replace(/\/$/, '');

let inMemoryToken: string | null = null;

export function setAuthToken(token: string | null) {
  inMemoryToken = token;
}

export function getAuthToken(): string | null {
  return inMemoryToken;
}

export class ApiError extends Error {
  status: number;
  data: Record<string, unknown>;

  constructor(message: string, status: number, data: Record<string, unknown> = {}) {
    super(message);
    this.status = status;
    this.data = data;
  }
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers: Record<string, string> = {
    'X-Requested-With': 'ConnectlyClient',
    ...(options.headers as Record<string, string> | undefined),
  };

  if (options.body && !(options.body instanceof FormData)) {
    headers['Content-Type'] = 'application/json';
  }
  if (inMemoryToken) {
    headers['Authorization'] = `Bearer ${inMemoryToken}`;
  }

  const res = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers,
    credentials: 'include',
  });

  const text = await res.text();
  let json: Record<string, unknown> = {};
  if (text) {
    try {
      json = JSON.parse(text) as Record<string, unknown>;
    } catch {
      json = {error: 'Unexpected response from server'};
    }
  }

  if (!res.ok) {
    const message = typeof json.error === 'string' ? json.error : `Request failed (${res.status})`;
    throw new ApiError(message, res.status, json);
  }

  return json as T;
}

export const api = {
  // Auth
  register(payload: {displayName: string; username: string; email: string; password: string; platform?: 'Web' | 'iOS' | 'Android' | 'Desktop'}) {
    return request<{
      user: UserProfile;
      requiresEmailVerification: boolean;
      emailDeliveryMode: 'SMTP' | 'PREVIEW';
      previewOtpCode?: string;
    }>('/api/auth/register', {method: 'POST', body: JSON.stringify(payload)});
  },

  verifyOtp(email: string, code: string) {
    return request<{verified: boolean; token?: string; user: UserProfile}>('/api/auth/verify-otp', {
      method: 'POST',
      body: JSON.stringify({email, code}),
    });
  },

  resendOtp(email: string) {
    return request<{sent: boolean; emailDeliveryMode: 'SMTP' | 'PREVIEW'; previewOtpCode?: string}>('/api/auth/resend-otp', {
      method: 'POST',
      body: JSON.stringify({email}),
    });
  },

  login(payload: {email: string; password: string; totpCode?: string; backupCode?: string; rememberMe?: boolean; platform?: 'Web' | 'iOS' | 'Android' | 'Desktop'}) {
    return request<{token: string; user: UserProfile; rateLimitRemaining?: number}>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  forgotPassword(email: string) {
    return request<{sent: boolean; emailDeliveryMode: 'SMTP' | 'PREVIEW'; previewOtpCode?: string}>('/api/auth/forgot-password', {
      method: 'POST',
      body: JSON.stringify({email}),
    });
  },

  resetPassword(email: string, code: string, newPassword: string) {
    return request<{reset: boolean}>('/api/auth/reset-password', {
      method: 'POST',
      body: JSON.stringify({email, code, newPassword}),
    });
  },

  logout() {
    return request<{ok: boolean}>('/api/auth/logout', {method: 'POST'});
  },

  me() {
    return request<{user: UserProfile; sessionId: string}>('/api/auth/me');
  },

  // Profile & Users
  updateProfile(patch: {displayName?: string; username?: string; about?: string; avatarUrl?: string | null; themeColor?: string}) {
    return request<{user: UserProfile}>('/api/users/me', {
      method: 'PATCH',
      body: JSON.stringify(patch),
    });
  },

  updatePrivacy(patch: Partial<UserPrivacySettings>) {
    return request<{user: UserProfile}>('/api/users/me/privacy', {
      method: 'PATCH',
      body: JSON.stringify(patch),
    });
  },

  deleteAccount() {
    return request<{deleted: boolean}>('/api/users/me', {method: 'DELETE'});
  },

  searchUsers(q: string) {
    return request<{users: PublicUserSummary[]}>(`/api/users/search?q=${encodeURIComponent(q)}`);
  },

  // Uploads
  uploadFile(file: File) {
    return new Promise<{attachment: MessageAttachment}>((resolve, reject) => {
      if (file.size > 4 * 1024 * 1024) {
        reject(new Error('File must be smaller than 4 MB'));
        return;
      }
      const reader = new FileReader();
      reader.onerror = () => reject(new Error('Could not read file'));
      reader.onload = () => {
        request<{attachment: MessageAttachment}>('/api/uploads', {
          method: 'POST',
          body: JSON.stringify({
            name: file.name,
            mimeType: file.type || 'application/octet-stream',
            dataBase64: String(reader.result || ''),
          }),
        }).then(resolve, reject);
      };
      reader.readAsDataURL(file);
    });
  },

  // Conversations & Messages
  getConversations() {
    return request<{conversations: ConversationSummary[]}>('/api/conversations');
  },

  startConversation(participantId: string) {
    return request<{conversation: ConversationSummary}>('/api/conversations', {
      method: 'POST',
      body: JSON.stringify({participantId}),
    });
  },

  getMessages(conversationId: string) {
    return request<{messages: ChatMessage[]}>(`/api/conversations/${encodeURIComponent(conversationId)}/messages`);
  },

  sendMessageRest(payload: {
    conversationId: string;
    content: string;
    attachment?: MessageAttachment | null;
    replyToId?: string | null;
    clientTempId?: string;
  }) {
    return request<{message: ChatMessage}>('/api/messages', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  markConversationRead(conversationId: string) {
    return request<{updatedCount: number}>(`/api/conversations/${encodeURIComponent(conversationId)}/read`, {
      method: 'POST',
    });
  },

  toggleReaction(messageId: string, emoji: string) {
    return request<{reactions: MessageReaction[]}>(`/api/messages/${encodeURIComponent(messageId)}/react`, {
      method: 'POST',
      body: JSON.stringify({emoji}),
    });
  },

  // Stories
  getStories() {
    return request<{stories: StoryItem[]}>('/api/stories');
  },

  createStory(payload: {
    mediaType: StoryMediaType;
    mediaUrl?: string | null;
    caption: string;
    backgroundStyle: string;
    privacy: PrivacyVisibility;
  }) {
    return request<{story: StoryItem}>('/api/stories', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
  },

  viewStory(storyId: string) {
    return request<{story: StoryItem}>(`/api/stories/${encodeURIComponent(storyId)}/view`, {method: 'POST'});
  },

  reactStory(storyId: string, emoji: string) {
    return request<{story: StoryItem}>(`/api/stories/${encodeURIComponent(storyId)}/react`, {
      method: 'POST',
      body: JSON.stringify({emoji}),
    });
  },

  replyStory(storyId: string, text: string) {
    return request<{story: StoryItem}>(`/api/stories/${encodeURIComponent(storyId)}/reply`, {
      method: 'POST',
      body: JSON.stringify({text}),
    });
  },

  deleteStory(storyId: string) {
    return request<{deleted: boolean}>(`/api/stories/${encodeURIComponent(storyId)}`, {method: 'DELETE'});
  },

  // Security & Sessions
  getSecurityOverview() {
    return request<SecurityOverview>('/api/security/overview');
  },

  acknowledgeAlerts() {
    return request<{ok: boolean}>('/api/security/alerts/acknowledge', {method: 'POST'});
  },

  revokeSession(sessionId: string) {
    return request<{revoked: boolean; currentRevoked: boolean}>(`/api/sessions/${encodeURIComponent(sessionId)}`, {
      method: 'DELETE',
    });
  },

  revokeOtherSessions() {
    return request<{revokedCount: number}>('/api/sessions/revoke-others', {method: 'POST'});
  },

  setup2FA() {
    return request<{secret: string; otpauthUri: string}>('/api/security/2fa/setup', {method: 'POST'});
  },

  enable2FA(code: string) {
    return request<{enabled: boolean; backupCodes: string[]}>('/api/security/2fa/enable', {
      method: 'POST',
      body: JSON.stringify({code}),
    });
  },

  disable2FA(password: string) {
    return request<{enabled: boolean}>('/api/security/2fa/disable', {
      method: 'POST',
      body: JSON.stringify({password}),
    });
  },

  updateAccessControl(inviteOnly: boolean) {
    return request<{accessControl: AccessControlSettings}>('/api/security/access-control', {
      method: 'PATCH',
      body: JSON.stringify({inviteOnly}),
    });
  },

  addAuthorizedEmail(email: string) {
    return request<{accessControl: AccessControlSettings}>('/api/security/access-control/emails', {
      method: 'POST',
      body: JSON.stringify({email}),
    });
  },

  removeAuthorizedEmail(email: string) {
    return request<{accessControl: AccessControlSettings}>(
      `/api/security/access-control/emails/${encodeURIComponent(email)}`,
      {method: 'DELETE'},
    );
  },
};

