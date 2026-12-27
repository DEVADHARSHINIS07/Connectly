import {create} from 'zustand';
import type {
  ChatMessage,
  ConversationSummary,
  MessageAttachment,
  PublicUserSummary,
  SecurityOverview,
  StoryItem,
  UserProfile,
  WsServerEvent,
} from '../shared/types';
import {api, setAuthToken} from '../services/api';
import {socketClient} from '../services/ws';
import {applyThemePalette, DEFAULT_THEME_COLOR_ID} from '../shared/themes';

export type NavSection = 'chats' | 'stories' | 'contacts' | 'settings';
export type SettingsTab = 'profile' | 'appearance' | 'privacy' | 'security' | 'install';

interface ConnectlyState {
  authLoading: boolean;
  user: UserProfile | null;
  sessionId: string | null;
  theme: 'light' | 'dark';
  themeColor: string;
  socketConnected: boolean;

  activeSection: NavSection;
  settingsTab: SettingsTab;
  selectedConversationId: string | null;
  mobileChatOpen: boolean;

  conversations: ConversationSummary[];
  messagesByConv: Record<string, ChatMessage[]>;
  typingByConv: Record<string, Record<string, boolean>>;
  stories: StoryItem[];
  contacts: PublicUserSummary[];
  securityOverview: SecurityOverview | null;
  toast: {message: string; tone: 'info' | 'error' | 'success'} | null;

  // Actions
  setTheme: (theme: 'light' | 'dark') => void;
  toggleTheme: () => void;
  setThemeColor: (colorId: string, persistToServer?: boolean) => Promise<void>;
  setActiveSection: (section: NavSection) => void;
  setSettingsTab: (tab: SettingsTab) => void;
  setMobileChatOpen: (open: boolean) => void;
  showToast: (message: string, tone?: 'info' | 'error' | 'success') => void;
  clearToast: () => void;

  bootstrapSession: () => Promise<void>;
  setAuthenticated: (user: UserProfile, token: string) => Promise<void>;
  updateCurrentUser: (user: UserProfile) => void;
  logout: () => Promise<void>;

  loadConversations: () => Promise<void>;
  selectConversation: (conversationId: string) => Promise<void>;
  startChatWith: (participantId: string) => Promise<string | null>;
  sendMessage: (conversationId: string, content: string, attachment?: MessageAttachment | null, replyTo?: ChatMessage | null) => Promise<void>;
  toggleReaction: (conversationId: string, messageId: string, emoji: string) => Promise<void>;
  emitTyping: (conversationId: string, isTyping: boolean) => void;

  loadStories: () => Promise<void>;
  loadContacts: (query?: string) => Promise<void>;
  loadSecurity: () => Promise<void>;
  handleWsEvent: (event: WsServerEvent) => void;
}

const getInitialTheme = (): 'light' | 'dark' => {
  if (typeof window === 'undefined') return 'dark';
  const stored = localStorage.getItem('connectly_theme');
  if (stored === 'light' || stored === 'dark') return stored;
  return 'dark';
};

const getInitialThemeColor = (): string => {
  if (typeof window === 'undefined') return DEFAULT_THEME_COLOR_ID;
  return localStorage.getItem('connectly_theme_color') || DEFAULT_THEME_COLOR_ID;
};

export const useConnectlyStore = create<ConnectlyState>((set, get) => ({
  authLoading: true,
  user: null,
  sessionId: null,
  theme: getInitialTheme(),
  themeColor: getInitialThemeColor(),
  socketConnected: false,

  activeSection: 'chats',
  settingsTab: 'profile',
  selectedConversationId: null,
  mobileChatOpen: false,

  conversations: [],
  messagesByConv: {},
  typingByConv: {},
  stories: [],
  contacts: [],
  securityOverview: null,
  toast: null,

  setTheme: (theme) => {
    localStorage.setItem('connectly_theme', theme);
    document.documentElement.classList.toggle('dark', theme === 'dark');
    const meta = document.querySelector('meta[name="theme-color"]');
    if (meta) meta.setAttribute('content', theme === 'dark' ? '#0E1936' : '#FFFFFF');
    set({theme});
  },

  toggleTheme: () => {
    get().setTheme(get().theme === 'dark' ? 'light' : 'dark');
  },

  setThemeColor: async (colorId, persistToServer = true) => {
    const clean = colorId.trim() || DEFAULT_THEME_COLOR_ID;
    localStorage.setItem('connectly_theme_color', clean);
    applyThemePalette(clean);
    set({themeColor: clean});
    const currentUser = get().user;
    if (persistToServer && currentUser) {
      set({user: {...currentUser, themeColor: clean}});
      try {
        const {user: updated} = await api.updateProfile({themeColor: clean});
        set({user: updated});
      } catch {
        get().showToast('Theme updated locally; could not sync to profile', 'info');
      }
    }
  },

  setActiveSection: (section) => {
    set({activeSection: section});
    if (section === 'stories') get().loadStories();
    if (section === 'contacts') get().loadContacts();
    if (section === 'settings') get().loadSecurity();
  },

  setSettingsTab: (tab) => {
    set({settingsTab: tab});
    if (tab === 'security') get().loadSecurity();
  },

  setMobileChatOpen: (open) => set({mobileChatOpen: open}),

  showToast: (message, tone = 'info') => {
    set({toast: {message, tone}});
    window.setTimeout(() => {
      if (get().toast?.message === message) {
        set({toast: null});
      }
    }, 3600);
  },

  clearToast: () => set({toast: null}),

  bootstrapSession: async () => {
    const theme = get().theme;
    document.documentElement.classList.toggle('dark', theme === 'dark');
    applyThemePalette(get().themeColor);
    try {
      const {user, sessionId} = await api.me();
      const resolvedColor = user.themeColor || DEFAULT_THEME_COLOR_ID;
      applyThemePalette(resolvedColor);
      localStorage.setItem('connectly_theme_color', resolvedColor);
      set({user, sessionId, themeColor: resolvedColor, authLoading: false});
      socketClient.connect();
      await Promise.all([get().loadConversations(), get().loadStories(), get().loadContacts()]);
    } catch {
      setAuthToken(null);
      applyThemePalette(DEFAULT_THEME_COLOR_ID);
      set({user: null, sessionId: null, themeColor: DEFAULT_THEME_COLOR_ID, authLoading: false});
    }
  },

  setAuthenticated: async (user, token) => {
    setAuthToken(token);
    const resolvedColor = user.themeColor || DEFAULT_THEME_COLOR_ID;
    applyThemePalette(resolvedColor);
    localStorage.setItem('connectly_theme_color', resolvedColor);
    set({user, themeColor: resolvedColor, authLoading: false});
    socketClient.connect();
    await Promise.all([get().loadConversations(), get().loadStories(), get().loadContacts()]);
    const convs = get().conversations;
    if (convs.length > 0 && window.innerWidth >= 1024) {
      await get().selectConversation(convs[0].id);
    }
  },

  updateCurrentUser: (user) => set({user}),

  logout: async () => {
    try {
      await api.logout();
    } catch {
      // Proceed with local cleanup even if server session already expired
    }
    socketClient.disconnect();
    setAuthToken(null);
    set({
      user: null,
      sessionId: null,
      conversations: [],
      messagesByConv: {},
      typingByConv: {},
      selectedConversationId: null,
      mobileChatOpen: false,
      securityOverview: null,
      activeSection: 'chats',
    });
  },

  loadConversations: async () => {
    try {
      const {conversations} = await api.getConversations();
      set({conversations});
    } catch {
      // Leave current state intact on transient network failure
    }
  },

  selectConversation: async (conversationId) => {
    set({selectedConversationId: conversationId, mobileChatOpen: true, activeSection: 'chats'});
    socketClient.send({type: 'conversation:join', conversationId});
    try {
      const {messages} = await api.getMessages(conversationId);
      set((state) => ({
        messagesByConv: {...state.messagesByConv, [conversationId]: messages},
        conversations: state.conversations.map((c) => (c.id === conversationId ? {...c, unreadCount: 0} : c)),
      }));
      await api.markConversationRead(conversationId);
      socketClient.send({type: 'message:read', conversationId});
    } catch (err) {
      get().showToast(err instanceof Error ? err.message : 'Unable to load conversation', 'error');
    }
  },

  startChatWith: async (participantId) => {
    try {
      const {conversation} = await api.startConversation(participantId);
      set((state) => {
        const exists = state.conversations.some((c) => c.id === conversation.id);
        return {
          conversations: exists ? state.conversations : [conversation, ...state.conversations],
        };
      });
      await get().selectConversation(conversation.id);
      return conversation.id;
    } catch (err) {
      get().showToast(err instanceof Error ? err.message : 'Could not start conversation', 'error');
      return null;
    }
  },

  sendMessage: async (conversationId, content, attachment = null, replyTo = null) => {
    const me = get().user;
    if (!me) return;
    const clean = content.trim();
    if (!clean && !attachment) return;

    const clientTempId = `tmp_${Date.now()}_${Math.random().toString(36).slice(2, 8)}`;
    const optimistic: ChatMessage = {
      id: clientTempId,
      clientTempId,
      conversationId,
      senderId: me.id,
      content: clean,
      attachment,
      replyTo: replyTo
        ? {
            id: replyTo.id,
            senderId: replyTo.senderId,
            senderName: replyTo.senderId === me.id ? me.displayName : get().conversations.find((c) => c.id === conversationId)?.participant.displayName || 'Contact',
            content: replyTo.content.slice(0, 140),
            hasAttachment: Boolean(replyTo.attachment),
          }
        : null,
      reactions: [],
      status: 'SENT',
      createdAt: new Date().toISOString(),
      deliveredAt: null,
      readAt: null,
    };

    set((state) => ({
      messagesByConv: {
        ...state.messagesByConv,
        [conversationId]: [...(state.messagesByConv[conversationId] || []), optimistic],
      },
      conversations: state.conversations
        .map((c) => (c.id === conversationId ? {...c, lastMessage: optimistic, updatedAt: optimistic.createdAt} : c))
        .sort((a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime()),
    }));

    // Send over WebSocket when open; otherwise fall back to REST API
    const sentViaWs = socketClient.send({
      type: 'message:send',
      conversationId,
      content: clean,
      attachment,
      replyToId: replyTo?.id || null,
      clientTempId,
    });

    if (!sentViaWs) {
      try {
        const {message} = await api.sendMessageRest({
          conversationId,
          content: clean,
          attachment,
          replyToId: replyTo?.id || null,
          clientTempId,
        });
        get().handleWsEvent({type: 'message:ack', clientTempId, message});
      } catch (err) {
        set((state) => ({
          messagesByConv: {
            ...state.messagesByConv,
            [conversationId]: (state.messagesByConv[conversationId] || []).filter((m) => m.id !== clientTempId),
          },
        }));
        get().showToast(err instanceof Error ? err.message : 'Message failed to send', 'error');
      }
    }
  },

  toggleReaction: async (conversationId, messageId, emoji) => {
    const sentViaWs = socketClient.send({type: 'message:react', conversationId, messageId, emoji});
    if (!sentViaWs) {
      try {
        const {reactions} = await api.toggleReaction(messageId, emoji);
        get().handleWsEvent({type: 'message:reaction', conversationId, messageId, reactions});
      } catch {
        get().showToast('Could not update reaction', 'error');
      }
    }
  },

  emitTyping: (conversationId, isTyping) => {
    socketClient.send({type: 'typing:update', conversationId, isTyping});
  },

  loadStories: async () => {
    try {
      const {stories} = await api.getStories();
      set({stories});
    } catch {
      // Ignore transient error
    }
  },

  loadContacts: async (query = '') => {
    try {
      const {users} = await api.searchUsers(query);
      set({contacts: users});
    } catch {
      // Ignore transient error
    }
  },

  loadSecurity: async () => {
    try {
      const overview = await api.getSecurityOverview();
      set({securityOverview: overview});
    } catch {
      // Ignore transient error
    }
  },

  handleWsEvent: (event) => {
    const state = get();
    if (event.type === 'message:ack') {
      const {clientTempId, message} = event;
      const list = state.messagesByConv[message.conversationId] || [];
      const alreadyReal = list.some((m) => m.id === message.id);
      const next = alreadyReal
        ? list.filter((m) => m.id !== clientTempId)
        : list.map((m) => (m.id === clientTempId ? message : m));
      set({
        messagesByConv: {...state.messagesByConv, [message.conversationId]: next},
        conversations: state.conversations
          .map((c) => (c.id === message.conversationId ? {...c, lastMessage: message, updatedAt: message.createdAt} : c))
          .sort((a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime()),
      });
      return;
    }

    if (event.type === 'message:new') {
      const msg = event.message;
      const existingList = state.messagesByConv[msg.conversationId] || [];
      // Idempotency guard against duplicate broadcasts / reconnect races
      if (existingList.some((m) => m.id === msg.id || (msg.clientTempId && m.id === msg.clientTempId))) {
        return;
      }
      const isViewing = state.selectedConversationId === msg.conversationId && state.activeSection === 'chats';
      const isIncoming = msg.senderId !== state.user?.id;

      const convExists = state.conversations.some((c) => c.id === msg.conversationId);
      if (!convExists) {
        get().loadConversations();
      }

      set({
        messagesByConv: {
          ...state.messagesByConv,
          [msg.conversationId]: [...existingList, msg],
        },
        conversations: state.conversations
          .map((c) =>
            c.id === msg.conversationId
              ? {
                  ...c,
                  lastMessage: msg,
                  updatedAt: msg.createdAt,
                  unreadCount: isIncoming && !isViewing ? c.unreadCount + 1 : c.unreadCount,
                }
              : c,
          )
          .sort((a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime()),
      });

      if (isIncoming && isViewing) {
        socketClient.send({type: 'message:read', conversationId: msg.conversationId, messageIds: [msg.id]});
      }
      return;
    }

    if (event.type === 'message:status') {
      const {conversationId, messageIds, status, timestamp} = event;
      const list = state.messagesByConv[conversationId];
      const idSet = new Set(messageIds);
      const nextList = list
        ? list.map((m) => {
            if (!idSet.has(m.id)) return m;
            return {
              ...m,
              status,
              deliveredAt: status === 'DELIVERED' || status === 'READ' ? m.deliveredAt || timestamp : m.deliveredAt,
              readAt: status === 'READ' ? timestamp : m.readAt,
            };
          })
        : undefined;
      set({
        ...(nextList ? {messagesByConv: {...state.messagesByConv, [conversationId]: nextList}} : {}),
        conversations: state.conversations.map((c) => {
          if (c.id !== conversationId || !c.lastMessage || !idSet.has(c.lastMessage.id)) return c;
          return {...c, lastMessage: {...c.lastMessage, status}};
        }),
      });
      return;
    }

    if (event.type === 'message:reaction') {
      const {conversationId, messageId, reactions} = event;
      const list = state.messagesByConv[conversationId];
      if (!list) return;
      set({
        messagesByConv: {
          ...state.messagesByConv,
          [conversationId]: list.map((m) => (m.id === messageId ? {...m, reactions} : m)),
        },
      });
      return;
    }

    if (event.type === 'typing:update') {
      const {conversationId, userId, isTyping} = event;
      const current = state.typingByConv[conversationId] || {};
      set({
        typingByConv: {
          ...state.typingByConv,
          [conversationId]: {...current, [userId]: isTyping},
        },
      });
      return;
    }

    if (event.type === 'presence:update') {
      const {userId, online, lastSeenAt} = event;
      set({
        conversations: state.conversations.map((c) =>
          c.participant.id === userId ? {...c, participant: {...c.participant, online, lastSeenAt}} : c,
        ),
        contacts: state.contacts.map((u) => (u.id === userId ? {...u, online, lastSeenAt} : u)),
      });
      return;
    }

    if (event.type === 'story:new') {
      if (state.stories.some((s) => s.id === event.story.id)) return;
      set({stories: [event.story, ...state.stories]});
      return;
    }

    if (event.type === 'story:updated') {
      set({stories: state.stories.map((s) => (s.id === event.story.id ? event.story : s))});
      return;
    }

    if (event.type === 'story:deleted') {
      set({stories: state.stories.filter((s) => s.id !== event.storyId)});
      return;
    }

    if (event.type === 'session:revoked') {
      setAuthToken(null);
      socketClient.disconnect();
      set({user: null, sessionId: null});
      get().showToast('Your session was signed out from another device.', 'info');
    }
  },
}));

// Wire socket listeners once at module level
socketClient.onEvent((event) => {
  useConnectlyStore.getState().handleWsEvent(event);
});
socketClient.onStatus((connected) => {
  useConnectlyStore.setState({socketConnected: connected});
});
