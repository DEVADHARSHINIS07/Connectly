export type MessageStatus = 'SENT' | 'DELIVERED' | 'READ';

export type PrivacyVisibility = 'EVERYONE' | 'CONTACTS' | 'NOBODY';

export interface UserPrivacySettings {
  lastSeenVisibility: PrivacyVisibility;
  profilePhotoVisibility: PrivacyVisibility;
  aboutVisibility: PrivacyVisibility;
  storyVisibility: PrivacyVisibility;
  readReceiptsEnabled: boolean;
  loginAlertsEnabled: boolean;
}

export interface UserProfile {
  id: string;
  email: string;
  username: string;
  displayName: string;
  about: string;
  avatarUrl: string | null;
  emailVerified: boolean;
  twoFactorEnabled: boolean;
  online: boolean;
  lastSeenAt: string;
  privacy: UserPrivacySettings;
  themeColor?: string;
  createdAt: string;
  isDirectoryContact?: boolean;
  isAdmin?: boolean;
}

export interface PublicUserSummary {
  id: string;
  username: string;
  displayName: string;
  about: string;
  avatarUrl: string | null;
  online: boolean;
  lastSeenAt: string;
  isDirectoryContact?: boolean;
}

export interface MessageAttachment {
  id: string;
  url: string;
  name: string;
  mimeType: string;
  sizeBytes: number;
  kind: 'IMAGE' | 'FILE';
}

export interface MessageReaction {
  emoji: string;
  userIds: string[];
}

export interface MessageReplyPreview {
  id: string;
  senderId: string;
  senderName: string;
  content: string;
  hasAttachment: boolean;
}

export interface ChatMessage {
  id: string;
  conversationId: string;
  senderId: string;
  content: string;
  attachment: MessageAttachment | null;
  replyTo: MessageReplyPreview | null;
  reactions: MessageReaction[];
  status: MessageStatus;
  createdAt: string;
  deliveredAt: string | null;
  readAt: string | null;
  clientTempId?: string;
}

export interface ConversationSummary {
  id: string;
  participant: PublicUserSummary;
  lastMessage: ChatMessage | null;
  unreadCount: number;
  updatedAt: string;
}

export type StoryMediaType = 'TEXT' | 'IMAGE' | 'VIDEO';

export interface StoryViewer {
  userId: string;
  displayName: string;
  username: string;
  avatarUrl: string | null;
  viewedAt: string;
}

export interface StoryReaction {
  userId: string;
  displayName: string;
  emoji: string;
  createdAt: string;
}

export interface StoryReply {
  id: string;
  userId: string;
  displayName: string;
  text: string;
  createdAt: string;
}

export interface StoryItem {
  id: string;
  authorId: string;
  authorName: string;
  authorUsername: string;
  authorAvatarUrl: string | null;
  mediaType: StoryMediaType;
  mediaUrl: string | null;
  caption: string;
  backgroundStyle: string;
  privacy: PrivacyVisibility;
  createdAt: string;
  expiresAt: string;
  viewers: StoryViewer[];
  reactions: StoryReaction[];
  replies: StoryReply[];
}

export interface DeviceSession {
  id: string;
  deviceLabel: string;
  platform: 'Web' | 'iOS' | 'Android' | 'Desktop';
  browser: string;
  ipSummary: string;
  createdAt: string;
  lastActiveAt: string;
  current: boolean;
}

export interface LoginAlert {
  id: string;
  deviceLabel: string;
  platform: string;
  ipSummary: string;
  createdAt: string;
  acknowledged: boolean;
}

export interface AccessControlSettings {
  inviteOnly: boolean;
  authorizedEmails: string[];
  envOverrideActive: boolean;
  envAuthorizedCount: number;
}

export interface SecurityOverview {
  twoFactorEnabled: boolean;
  hasBackupCodes: boolean;
  backupCodesRemaining: number;
  activeSessions: DeviceSession[];
  loginAlerts: LoginAlert[];
  e2eeStatus: 'LOCAL_KEYS_ONLY' | 'PENDING_BACKEND_EXCHANGE';
  isAdmin?: boolean;
  accessControl?: AccessControlSettings;
}

export type WsClientEvent =
  | {type: 'auth'; token: string}
  | {type: 'conversation:join'; conversationId: string}
  | {type: 'message:send'; conversationId: string; content: string; attachment?: MessageAttachment | null; replyToId?: string | null; clientTempId: string}
  | {type: 'message:read'; conversationId: string; messageIds?: string[]}
  | {type: 'message:react'; conversationId: string; messageId: string; emoji: string}
  | {type: 'typing:update'; conversationId: string; isTyping: boolean}
  | {type: 'ping'};

export type WsServerEvent =
  | {type: 'auth:ok'; userId: string}
  | {type: 'auth:error'; message: string}
  | {type: 'message:new'; message: ChatMessage}
  | {type: 'message:ack'; clientTempId: string; message: ChatMessage}
  | {type: 'message:status'; conversationId: string; messageIds: string[]; status: MessageStatus; timestamp: string}
  | {type: 'message:reaction'; conversationId: string; messageId: string; reactions: MessageReaction[]}
  | {type: 'typing:update'; conversationId: string; userId: string; isTyping: boolean}
  | {type: 'presence:update'; userId: string; online: boolean; lastSeenAt: string}
  | {type: 'story:new'; story: StoryItem}
  | {type: 'story:updated'; story: StoryItem}
  | {type: 'story:deleted'; storyId: string}
  | {type: 'session:revoked'; sessionId: string}
  | {type: 'error'; message: string; code?: string}
  | {type: 'pong'};
