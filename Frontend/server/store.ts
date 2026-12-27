import fs from 'fs';
import path from 'path';
import crypto from 'crypto';
import type {
  ChatMessage,
  ConversationSummary,
  DeviceSession,
  LoginAlert,
  PublicUserSummary,
  StoryItem,
  UserPrivacySettings,
  UserProfile,
} from '../src/shared/types.ts';

export interface StoredUser {
  id: string;
  email: string;
  username: string;
  displayName: string;
  about: string;
  avatarUrl: string | null;
  passwordHash: string;
  passwordSalt: string;
  emailVerified: boolean;
  twoFactorEnabled: boolean;
  totpSecret: string | null;
  pendingTotpSecret: string | null;
  backupCodeHashes: string[];
  lastSeenAt: string;
  privacy: UserPrivacySettings;
  themeColor?: string;
  createdAt: string;
  isDirectoryContact: boolean;
  isAdmin?: boolean;
  otpHash?: string | null;
  otpExpiresAt?: string | null;
  otpPurpose?: 'VERIFY_EMAIL' | 'RESET_PASSWORD' | null;
}

export interface StoredSession {
  id: string;
  userId: string;
  tokenHash: string;
  deviceLabel: string;
  platform: 'Web' | 'iOS' | 'Android' | 'Desktop';
  browser: string;
  ipSummary: string;
  createdAt: string;
  lastActiveAt: string;
  revoked: boolean;
}

export interface StoredConversation {
  id: string;
  participantIds: [string, string];
  updatedAt: string;
}

export interface StoredUpload {
  filename: string;
  uploaderId: string;
  createdAt: string;
}

export interface StoredAccessControl {
  inviteOnly: boolean;
  authorizedEmails: string[];
}

export interface StoreSchema {
  users: StoredUser[];
  sessions: StoredSession[];
  conversations: StoredConversation[];
  messages: ChatMessage[];
  stories: StoryItem[];
  loginAlerts: Array<LoginAlert & {userId: string}>;
  uploads: StoredUpload[];
  accessControl: StoredAccessControl;
}

export const DATA_DIR = path.resolve(process.cwd(), 'data');
export const UPLOADS_DIR = path.resolve(DATA_DIR, 'uploads');
const STORE_PATH = path.resolve(DATA_DIR, 'connectly-store.json');

const AVATAR_MAYA = '/src/assets/images/avatar_maya_1798369271772.jpg';
const AVATAR_ARJUN = '/src/assets/images/avatar_arjun_1798369273067.jpg';
const AVATAR_ELENA = '/src/assets/images/avatar_elena_1798369270741.jpg';
const AVATAR_MARCUS = '/src/assets/images/avatar_marcus_1798369270901.jpg';
const STORY_DESK = '/src/assets/images/story_studio_desk_1798369271298.jpg';
const STORY_SKYLINE = '/src/assets/images/story_city_horizon_1798369271298.jpg';

const defaultPrivacy = (): UserPrivacySettings => ({
  lastSeenVisibility: 'EVERYONE',
  profilePhotoVisibility: 'EVERYONE',
  aboutVisibility: 'EVERYONE',
  storyVisibility: 'EVERYONE',
  readReceiptsEnabled: true,
  loginAlertsEnabled: true,
});

function createInitialStore(): StoreSchema {
  const now = Date.now();
  const iso = (offsetMinutes: number) => new Date(now + offsetMinutes * 60_000).toISOString();

  // Directory profiles cannot be logged into (no valid login password hash);
  // they provide real searchable teammates, stories, and starter threads.
  const directoryUsers: StoredUser[] = [
    {
      id: 'dir-maya',
      email: 'maya.nair@connectly.local',
      username: 'maya.design',
      displayName: 'Maya Nair',
      about: 'Product design lead · Building calm cross-platform flows',
      avatarUrl: AVATAR_MAYA,
      passwordHash: '',
      passwordSalt: '',
      emailVerified: true,
      twoFactorEnabled: true,
      totpSecret: null,
      pendingTotpSecret: null,
      backupCodeHashes: [],
      lastSeenAt: iso(-3),
      privacy: defaultPrivacy(),
      createdAt: iso(-60 * 24 * 12),
      isDirectoryContact: true,
    },
    {
      id: 'dir-arjun',
      email: 'arjun.menon@connectly.local',
      username: 'arjun.dev',
      displayName: 'Arjun Menon',
      about: 'Spring Boot & WebSocket systems · Always refining delivery acks',
      avatarUrl: AVATAR_ARJUN,
      passwordHash: '',
      passwordSalt: '',
      emailVerified: true,
      twoFactorEnabled: true,
      totpSecret: null,
      pendingTotpSecret: null,
      backupCodeHashes: [],
      lastSeenAt: iso(-18),
      privacy: defaultPrivacy(),
      createdAt: iso(-60 * 24 * 10),
      isDirectoryContact: true,
    },
    {
      id: 'dir-elena',
      email: 'elena.vance@connectly.local',
      username: 'elena.vance',
      displayName: 'Elena Vance',
      about: 'Creative direction & brand identity for Connectly',
      avatarUrl: AVATAR_ELENA,
      passwordHash: '',
      passwordSalt: '',
      emailVerified: true,
      twoFactorEnabled: false,
      totpSecret: null,
      pendingTotpSecret: null,
      backupCodeHashes: [],
      lastSeenAt: iso(-46),
      privacy: defaultPrivacy(),
      createdAt: iso(-60 * 24 * 9),
      isDirectoryContact: true,
    },
    {
      id: 'dir-marcus',
      email: 'marcus.brooks@connectly.local',
      username: 'marcus.mobile',
      displayName: 'Marcus Brooks',
      about: 'iOS & Android architecture · Push, offline cache & gestures',
      avatarUrl: AVATAR_MARCUS,
      passwordHash: '',
      passwordSalt: '',
      emailVerified: true,
      twoFactorEnabled: true,
      totpSecret: null,
      pendingTotpSecret: null,
      backupCodeHashes: [],
      lastSeenAt: iso(-120),
      privacy: defaultPrivacy(),
      createdAt: iso(-60 * 24 * 7),
      isDirectoryContact: true,
    },
  ];

  const stories: StoryItem[] = [
    {
      id: 'story-maya-desk',
      authorId: 'dir-maya',
      authorName: 'Maya Nair',
      authorUsername: 'maya.design',
      authorAvatarUrl: AVATAR_MAYA,
      mediaType: 'IMAGE',
      mediaUrl: STORY_DESK,
      caption: 'Refining the twilight palette and rounded conversation spacing before mobile QA.',
      backgroundStyle: 'navy-violet',
      privacy: 'EVERYONE',
      createdAt: iso(-95),
      expiresAt: iso(24 * 60 - 95),
      viewers: [
        {
          userId: 'dir-arjun',
          displayName: 'Arjun Menon',
          username: 'arjun.dev',
          avatarUrl: AVATAR_ARJUN,
          viewedAt: iso(-72),
        },
        {
          userId: 'dir-elena',
          displayName: 'Elena Vance',
          username: 'elena.vance',
          avatarUrl: AVATAR_ELENA,
          viewedAt: iso(-48),
        },
      ],
      reactions: [
        {userId: 'dir-elena', displayName: 'Elena Vance', emoji: '✨', createdAt: iso(-44)},
      ],
      replies: [],
    },
    {
      id: 'story-marcus-skyline',
      authorId: 'dir-marcus',
      authorName: 'Marcus Brooks',
      authorUsername: 'marcus.mobile',
      authorAvatarUrl: AVATAR_MARCUS,
      mediaType: 'IMAGE',
      mediaUrl: STORY_SKYLINE,
      caption: 'Testing iOS Safari home-screen launch and Android safe-area gestures on the evening commute.',
      backgroundStyle: 'cyan-navy',
      privacy: 'EVERYONE',
      createdAt: iso(-180),
      expiresAt: iso(24 * 60 - 180),
      viewers: [
        {
          userId: 'dir-maya',
          displayName: 'Maya Nair',
          username: 'maya.design',
          avatarUrl: AVATAR_MAYA,
          viewedAt: iso(-150),
        },
      ],
      reactions: [],
      replies: [],
    },
    {
      id: 'story-arjun-note',
      authorId: 'dir-arjun',
      authorName: 'Arjun Menon',
      authorUsername: 'arjun.dev',
      authorAvatarUrl: AVATAR_ARJUN,
      mediaType: 'TEXT',
      mediaUrl: null,
      caption: 'WebSocket delivery & read events stay synced across desktop tabs and mobile devices.',
      backgroundStyle: 'violet-cyan',
      privacy: 'EVERYONE',
      createdAt: iso(-240),
      expiresAt: iso(24 * 60 - 240),
      viewers: [],
      reactions: [],
      replies: [],
    },
  ];

  return {
    users: directoryUsers,
    sessions: [],
    conversations: [],
    messages: [],
    stories,
    loginAlerts: [],
    uploads: [],
    accessControl: {
      inviteOnly: false,
      authorizedEmails: [],
    },
  };
}

class ConnectlyStore {
  private data: StoreSchema;
  private saveTimer: NodeJS.Timeout | null = null;

  constructor() {
    fs.mkdirSync(DATA_DIR, {recursive: true});
    fs.mkdirSync(UPLOADS_DIR, {recursive: true});
    if (fs.existsSync(STORE_PATH)) {
      try {
        const raw = fs.readFileSync(STORE_PATH, 'utf-8');
        const parsed = JSON.parse(raw) as Partial<StoreSchema>;
        this.data = {
          users: Array.isArray(parsed.users) ? parsed.users : createInitialStore().users,
          sessions: Array.isArray(parsed.sessions) ? parsed.sessions : [],
          conversations: Array.isArray(parsed.conversations) ? parsed.conversations : [],
          messages: Array.isArray(parsed.messages) ? parsed.messages : [],
          stories: Array.isArray(parsed.stories) ? parsed.stories : createInitialStore().stories,
          loginAlerts: Array.isArray(parsed.loginAlerts) ? parsed.loginAlerts : [],
          uploads: Array.isArray(parsed.uploads) ? parsed.uploads : [],
          accessControl: parsed.accessControl && typeof parsed.accessControl === 'object'
            ? {
                inviteOnly: Boolean(parsed.accessControl.inviteOnly),
                authorizedEmails: Array.isArray(parsed.accessControl.authorizedEmails)
                  ? parsed.accessControl.authorizedEmails.map((e) => String(e).trim().toLowerCase()).filter(Boolean)
                  : [],
              }
            : {inviteOnly: false, authorizedEmails: []},
        };
      } catch {
        this.data = createInitialStore();
        this.persistNow();
      }
    } else {
      this.data = createInitialStore();
      this.persistNow();
    }
    // Ensure earliest real account becomes admin if no admin has been designated yet
    const realUsers = this.data.users.filter((u) => !u.isDirectoryContact);
    if (realUsers.length > 0 && !realUsers.some((u) => u.isAdmin)) {
      realUsers[0].isAdmin = true;
      this.scheduleSave();
    }
    this.pruneExpiredStories();
  }

  private scheduleSave() {
    if (this.saveTimer) return;
    this.saveTimer = setTimeout(() => {
      this.saveTimer = null;
      this.persistNow();
    }, 150);
  }

  persistNow() {
    try {
      const tmp = `${STORE_PATH}.tmp`;
      fs.writeFileSync(tmp, JSON.stringify(this.data, null, 2), 'utf-8');
      fs.renameSync(tmp, STORE_PATH);
    } catch (err) {
      console.error('Failed to persist Connectly store:', err);
    }
  }

  pruneExpiredStories(): StoryItem[] {
    const now = Date.now();
    const expired = this.data.stories.filter((s) => new Date(s.expiresAt).getTime() <= now);
    if (expired.length > 0) {
      this.data.stories = this.data.stories.filter((s) => new Date(s.expiresAt).getTime() > now);
      this.scheduleSave();
    }
    return expired;
  }

  getAllUsers(): StoredUser[] {
    return this.data.users;
  }

  findUserById(id: string): StoredUser | undefined {
    return this.data.users.find((u) => u.id === id);
  }

  findUserByEmail(email: string): StoredUser | undefined {
    const norm = email.trim().toLowerCase();
    return this.data.users.find((u) => u.email.toLowerCase() === norm && !u.isDirectoryContact);
  }

  findUserByUsername(username: string): StoredUser | undefined {
    const norm = username.trim().toLowerCase();
    return this.data.users.find((u) => u.username.toLowerCase() === norm);
  }

  toUserProfile(user: StoredUser, onlineUserIds: Set<string>): UserProfile {
    return {
      id: user.id,
      email: user.email,
      username: user.username,
      displayName: user.displayName,
      about: user.about,
      avatarUrl: user.avatarUrl,
      emailVerified: user.emailVerified,
      twoFactorEnabled: user.twoFactorEnabled,
      online: onlineUserIds.has(user.id),
      lastSeenAt: user.lastSeenAt,
      privacy: user.privacy,
      themeColor: user.themeColor || 'connectly',
      createdAt: user.createdAt,
      isDirectoryContact: user.isDirectoryContact,
      isAdmin: Boolean(user.isAdmin),
    };
  }

  toPublicSummary(user: StoredUser, onlineUserIds: Set<string>): PublicUserSummary {
    const hideLastSeen = user.privacy.lastSeenVisibility === 'NOBODY';
    const hidePhoto = user.privacy.profilePhotoVisibility === 'NOBODY';
    const hideAbout = user.privacy.aboutVisibility === 'NOBODY';
    return {
      id: user.id,
      username: user.username,
      displayName: user.displayName,
      about: hideAbout ? '' : user.about,
      avatarUrl: hidePhoto ? null : user.avatarUrl,
      online: onlineUserIds.has(user.id),
      lastSeenAt: hideLastSeen ? '' : user.lastSeenAt,
      isDirectoryContact: user.isDirectoryContact,
    };
  }

  createUser(user: StoredUser) {
    const hasRealUsers = this.data.users.some((u) => !u.isDirectoryContact);
    if (!hasRealUsers) {
      user.isAdmin = true;
    }
    this.data.users.push(user);
    // Create welcome starter threads with directory contacts so the new user immediately
    // sees realistic conversation cards and can also search/message any real registered user.
    const now = Date.now();
    const starters: Array<{contactId: string; text: string; offsetMin: number}> = [
      {
        contactId: 'dir-maya',
        text: 'Welcome to Connectly! Your inbox, stories, and cross-device security settings are all ready.',
        offsetMin: -12,
      },
      {
        contactId: 'dir-arjun',
        text: 'Open Connectly in another browser tab or install it on your phone to test live message delivery and read receipts.',
        offsetMin: -28,
      },
      {
        contactId: 'dir-marcus',
        text: 'Tip: on iOS Safari tap Share -> Add to Home Screen, or use the Install button in Settings on Android & desktop.',
        offsetMin: -54,
      },
    ];

    for (const starter of starters) {
      if (!this.findUserById(starter.contactId)) continue;
      const conv = this.getOrCreateConversation(user.id, starter.contactId);
      const createdAt = new Date(now + starter.offsetMin * 60_000).toISOString();
      const msg: ChatMessage = {
        id: crypto.randomUUID(),
        conversationId: conv.id,
        senderId: starter.contactId,
        content: starter.text,
        attachment: null,
        replyTo: null,
        reactions: [],
        status: 'DELIVERED',
        createdAt,
        deliveredAt: createdAt,
        readAt: null,
      };
      this.data.messages.push(msg);
      conv.updatedAt = createdAt;
    }

    this.scheduleSave();
  }

  updateUser(id: string, patch: Partial<StoredUser>): StoredUser | undefined {
    const user = this.findUserById(id);
    if (!user) return undefined;
    Object.assign(user, patch);
    this.scheduleSave();
    return user;
  }

  deleteUser(id: string): boolean {
    const idx = this.data.users.findIndex((u) => u.id === id && !u.isDirectoryContact);
    if (idx === -1) return false;
    this.data.users.splice(idx, 1);
    const removedConvIds = new Set(
      this.data.conversations.filter((c) => c.participantIds.includes(id)).map((c) => c.id),
    );
    this.data.conversations = this.data.conversations.filter((c) => !removedConvIds.has(c.id));
    this.data.messages = this.data.messages.filter((m) => !removedConvIds.has(m.conversationId));
    this.data.stories = this.data.stories.filter((s) => s.authorId !== id);
    this.data.sessions = this.data.sessions.filter((s) => s.userId !== id);
    this.data.loginAlerts = this.data.loginAlerts.filter((a) => a.userId !== id);
    this.scheduleSave();
    return true;
  }

  createSession(session: StoredSession) {
    this.data.sessions.push(session);
    this.scheduleSave();
  }

  findSessionByTokenHash(tokenHash: string): StoredSession | undefined {
    return this.data.sessions.find((s) => s.tokenHash === tokenHash && !s.revoked);
  }

  isSessionActive(sessionId: string): boolean {
    return this.data.sessions.some((s) => s.id === sessionId && !s.revoked);
  }

  getUserSessions(userId: string, currentSessionId?: string): DeviceSession[] {
    return this.data.sessions
      .filter((s) => s.userId === userId && !s.revoked)
      .sort((a, b) => new Date(b.lastActiveAt).getTime() - new Date(a.lastActiveAt).getTime())
      .map((s) => ({
        id: s.id,
        deviceLabel: s.deviceLabel,
        platform: s.platform,
        browser: s.browser,
        ipSummary: s.ipSummary,
        createdAt: s.createdAt,
        lastActiveAt: s.lastActiveAt,
        current: s.id === currentSessionId,
      }));
  }

  revokeSession(userId: string, sessionId: string): boolean {
    const session = this.data.sessions.find((s) => s.id === sessionId && s.userId === userId && !s.revoked);
    if (!session) return false;
    session.revoked = true;
    this.scheduleSave();
    return true;
  }

  revokeAllOtherSessions(userId: string, keepSessionId: string): string[] {
    const revokedIds: string[] = [];
    for (const s of this.data.sessions) {
      if (s.userId === userId && s.id !== keepSessionId && !s.revoked) {
        s.revoked = true;
        revokedIds.push(s.id);
      }
    }
    if (revokedIds.length > 0) this.scheduleSave();
    return revokedIds;
  }

  revokeAllUserSessions(userId: string): string[] {
    const revokedIds: string[] = [];
    for (const s of this.data.sessions) {
      if (s.userId === userId && !s.revoked) {
        s.revoked = true;
        revokedIds.push(s.id);
      }
    }
    if (revokedIds.length > 0) this.scheduleSave();
    return revokedIds;
  }

  touchSession(sessionId: string) {
    const session = this.data.sessions.find((s) => s.id === sessionId);
    if (session) {
      session.lastActiveAt = new Date().toISOString();
      this.scheduleSave();
    }
  }

  addLoginAlert(userId: string, alert: Omit<LoginAlert, 'id' | 'acknowledged'>) {
    this.data.loginAlerts.unshift({
      ...alert,
      id: crypto.randomUUID(),
      userId,
      acknowledged: false,
    });
    // Keep last 20 alerts per user
    let count = 0;
    this.data.loginAlerts = this.data.loginAlerts.filter((a) => {
      if (a.userId !== userId) return true;
      count += 1;
      return count <= 20;
    });
    this.scheduleSave();
  }

  getLoginAlerts(userId: string): LoginAlert[] {
    return this.data.loginAlerts
      .filter((a) => a.userId === userId)
      .map(({userId: _uid, ...rest}) => rest);
  }

  acknowledgeAlerts(userId: string) {
    for (const a of this.data.loginAlerts) {
      if (a.userId === userId) a.acknowledged = true;
    }
    this.scheduleSave();
  }

  getOrCreateConversation(userA: string, userB: string): StoredConversation {
    const pair: [string, string] = userA < userB ? [userA, userB] : [userB, userA];
    const existing = this.data.conversations.find(
      (c) => c.participantIds[0] === pair[0] && c.participantIds[1] === pair[1],
    );
    if (existing) return existing;
    const created: StoredConversation = {
      id: `conv_${pair[0]}_${pair[1]}`,
      participantIds: pair,
      updatedAt: new Date().toISOString(),
    };
    this.data.conversations.push(created);
    this.scheduleSave();
    return created;
  }

  findConversationById(id: string): StoredConversation | undefined {
    return this.data.conversations.find((c) => c.id === id);
  }

  getUserConversations(userId: string, onlineUserIds: Set<string>): ConversationSummary[] {
    return this.data.conversations
      .filter((c) => c.participantIds.includes(userId))
      .map((conv) => {
        const otherId = conv.participantIds[0] === userId ? conv.participantIds[1] : conv.participantIds[0];
        const otherUser = this.findUserById(otherId);
        if (!otherUser) return null;
        const convMsgs = this.data.messages.filter((m) => m.conversationId === conv.id);
        const lastMessage = convMsgs.length > 0 ? convMsgs[convMsgs.length - 1] : null;
        const unreadCount = convMsgs.filter((m) => m.senderId !== userId && m.status !== 'READ').length;
        return {
          id: conv.id,
          participant: this.toPublicSummary(otherUser, onlineUserIds),
          lastMessage,
          unreadCount,
          updatedAt: lastMessage ? lastMessage.createdAt : conv.updatedAt,
        } satisfies ConversationSummary;
      })
      .filter((item): item is ConversationSummary => item !== null)
      .sort((a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime());
  }

  getMessages(conversationId: string, limit = 150): ChatMessage[] {
    const msgs = this.data.messages.filter((m) => m.conversationId === conversationId);
    return msgs.slice(Math.max(0, msgs.length - limit));
  }

  findMessageById(messageId: string): ChatMessage | undefined {
    return this.data.messages.find((m) => m.id === messageId);
  }

  addMessage(msg: ChatMessage) {
    // Idempotency guard
    if (this.data.messages.some((m) => m.id === msg.id)) return;
    this.data.messages.push(msg);
    const conv = this.findConversationById(msg.conversationId);
    if (conv) conv.updatedAt = msg.createdAt;
    this.scheduleSave();
  }

  markMessagesStatus(conversationId: string, readerId: string, targetStatus: 'DELIVERED' | 'READ', messageIds?: string[]): string[] {
    const updatedIds: string[] = [];
    const now = new Date().toISOString();
    for (const m of this.data.messages) {
      if (m.conversationId !== conversationId) continue;
      if (m.senderId === readerId) continue;
      if (messageIds && messageIds.length > 0 && !messageIds.includes(m.id)) continue;
      if (targetStatus === 'DELIVERED' && m.status === 'SENT') {
        m.status = 'DELIVERED';
        m.deliveredAt = now;
        updatedIds.push(m.id);
      } else if (targetStatus === 'READ' && m.status !== 'READ') {
        m.status = 'READ';
        if (!m.deliveredAt) m.deliveredAt = now;
        m.readAt = now;
        updatedIds.push(m.id);
      }
    }
    if (updatedIds.length > 0) this.scheduleSave();
    return updatedIds;
  }

  toggleReaction(conversationId: string, messageId: string, userId: string, emoji: string): ChatMessage | null {
    const msg = this.data.messages.find((m) => m.id === messageId && m.conversationId === conversationId);
    if (!msg) return null;
    const cleanEmoji = emoji.trim().slice(0, 8);
    if (!cleanEmoji) return null;
    let entry = msg.reactions.find((r) => r.emoji === cleanEmoji);
    if (!entry) {
      entry = {emoji: cleanEmoji, userIds: [userId]};
      msg.reactions.push(entry);
    } else if (entry.userIds.includes(userId)) {
      entry.userIds = entry.userIds.filter((uid) => uid !== userId);
      if (entry.userIds.length === 0) {
        msg.reactions = msg.reactions.filter((r) => r.emoji !== cleanEmoji);
      }
    } else {
      entry.userIds.push(userId);
    }
    this.scheduleSave();
    return msg;
  }

  canViewStory(userId: string, story: StoryItem): boolean {
    if (story.authorId === userId) return true;
    if (story.privacy === 'NOBODY') return false;
    if (story.privacy === 'EVERYONE') return true;
    // CONTACTS: viewer shares a conversation with author, or author is a directory contact
    const author = this.findUserById(story.authorId);
    if (author?.isDirectoryContact) return true;
    return this.data.conversations.some(
      (c) => c.participantIds.includes(userId) && c.participantIds.includes(story.authorId),
    );
  }

  getActiveStories(viewerId?: string): StoryItem[] {
    this.pruneExpiredStories();
    return this.data.stories
      .filter((s) => (viewerId ? this.canViewStory(viewerId, s) : true))
      .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime());
  }

  findStoryById(id: string): StoryItem | undefined {
    this.pruneExpiredStories();
    return this.data.stories.find((s) => s.id === id);
  }

  addStory(story: StoryItem) {
    this.data.stories.unshift(story);
    this.scheduleSave();
  }

  deleteStory(storyId: string, userId: string): boolean {
    const idx = this.data.stories.findIndex((s) => s.id === storyId && s.authorId === userId);
    if (idx === -1) return false;
    this.data.stories.splice(idx, 1);
    this.scheduleSave();
    return true;
  }

  recordStoryView(storyId: string, viewer: StoredUser): StoryItem | null {
    const story = this.findStoryById(storyId);
    if (!story) return null;
    if (story.authorId !== viewer.id && !story.viewers.some((v) => v.userId === viewer.id)) {
      story.viewers.unshift({
        userId: viewer.id,
        displayName: viewer.displayName,
        username: viewer.username,
        avatarUrl: viewer.avatarUrl,
        viewedAt: new Date().toISOString(),
      });
      this.scheduleSave();
    }
    return story;
  }

  reactToStory(storyId: string, user: StoredUser, emoji: string): StoryItem | null {
    const story = this.findStoryById(storyId);
    if (!story) return null;
    const clean = emoji.trim().slice(0, 8);
    if (!clean) return null;
    story.reactions = story.reactions.filter((r) => !(r.userId === user.id && r.emoji === clean));
    story.reactions.unshift({
      userId: user.id,
      displayName: user.displayName,
      emoji: clean,
      createdAt: new Date().toISOString(),
    });
    this.scheduleSave();
    return story;
  }

  replyToStory(storyId: string, user: StoredUser, text: string): StoryItem | null {
    const story = this.findStoryById(storyId);
    if (!story) return null;
    const clean = text.trim().slice(0, 280);
    if (!clean) return null;
    story.replies.push({
      id: crypto.randomUUID(),
      userId: user.id,
      displayName: user.displayName,
      text: clean,
      createdAt: new Date().toISOString(),
    });
    this.scheduleSave();
    return story;
  }

  recordUpload(filename: string, uploaderId: string) {
    this.data.uploads.push({filename, uploaderId, createdAt: new Date().toISOString()});
    this.scheduleSave();
  }

  canUserAccessUpload(userId: string, filename: string): boolean {
    const url = `/api/uploads/${filename}`;
    // Uploader can always view their own file
    const record = this.data.uploads.find((u) => u.filename === filename);
    if (record && record.uploaderId === userId) return true;

    // Avatar check (respect profilePhotoVisibility)
    for (const u of this.data.users) {
      if (u.avatarUrl === url) {
        if (u.id === userId) return true;
        if (u.privacy.profilePhotoVisibility === 'NOBODY') return false;
        if (u.privacy.profilePhotoVisibility === 'EVERYONE') return true;
        return this.data.conversations.some(
          (c) => c.participantIds.includes(userId) && c.participantIds.includes(u.id),
        );
      }
    }

    // Conversation message attachment check (only participants)
    const msg = this.data.messages.find((m) => m.attachment?.url === url);
    if (msg) {
      const conv = this.findConversationById(msg.conversationId);
      if (conv && conv.participantIds.includes(userId)) return true;
    }

    // Story media check (respect story privacy)
    const story = this.data.stories.find((s) => s.mediaUrl === url);
    if (story && this.canViewStory(userId, story)) return true;

    return false;
  }

  getAccessControl(): StoredAccessControl {
    return this.data.accessControl;
  }

  setInviteOnly(inviteOnly: boolean) {
    this.data.accessControl.inviteOnly = inviteOnly;
    this.scheduleSave();
  }

  addAuthorizedEmail(email: string): string[] {
    const norm = email.trim().toLowerCase();
    if (!this.data.accessControl.authorizedEmails.includes(norm)) {
      this.data.accessControl.authorizedEmails.push(norm);
      this.data.accessControl.authorizedEmails.sort();
      this.scheduleSave();
    }
    return this.data.accessControl.authorizedEmails;
  }

  removeAuthorizedEmail(email: string): string[] {
    const norm = email.trim().toLowerCase();
    this.data.accessControl.authorizedEmails = this.data.accessControl.authorizedEmails.filter((e) => e !== norm);
    this.scheduleSave();
    return this.data.accessControl.authorizedEmails;
  }
}

export const store = new ConnectlyStore();

