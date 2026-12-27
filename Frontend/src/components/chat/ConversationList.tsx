import {useMemo, useState} from 'react';
import {Check, CheckCheck, Plus, Search} from 'lucide-react';
import {formatDistanceToNowStrict} from 'date-fns';
import {useConnectlyStore} from '../../stores/useConnectlyStore';
import {Avatar} from '../ui/Avatar';
import {BrandLogo} from '../ui/BrandLogo';

interface ConversationListProps {
  onOpenStory: (storyId: string) => void;
  onOpenNewStory: () => void;
}

export function ConversationList({onOpenStory, onOpenNewStory}: ConversationListProps) {
  const {
    user,
    conversations,
    stories,
    selectedConversationId,
    typingByConv,
    selectConversation,
    setActiveSection,
  } = useConnectlyStore();
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState<'all' | 'unread'>('all');

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return conversations.filter((conv) => {
      if (filter === 'unread' && conv.unreadCount === 0) return false;
      if (!q) return true;
      return (
        conv.participant.displayName.toLowerCase().includes(q) ||
        conv.participant.username.toLowerCase().includes(q) ||
        (conv.lastMessage?.content.toLowerCase().includes(q) ?? false)
      );
    });
  }, [conversations, query, filter]);

  const formatShortTime = (iso: string | undefined) => {
    if (!iso) return '';
    try {
      const dist = formatDistanceToNowStrict(new Date(iso), {addSuffix: false});
      return dist
        .replace(' seconds', 's')
        .replace(' second', 's')
        .replace(' minutes', 'm')
        .replace(' minute', 'm')
        .replace(' hours', 'h')
        .replace(' hour', 'h')
        .replace(' days', 'd')
        .replace(' day', 'd');
    } catch {
      return '';
    }
  };

  return (
    <div className="flex h-full flex-col border-r border-[#D7E1F1] bg-white dark:border-[#20335C] dark:bg-[#0E1936]">
      {/* Header */}
      <div className="flex items-center justify-between px-4 pb-3 pt-4 pt-safe">
        <div className="lg:hidden">
          <BrandLogo size="sm" />
        </div>
        <h2 className="hidden font-display text-xl font-bold tracking-tight text-[#0F172A] dark:text-white lg:block">
          Chats
        </h2>
        <button
          type="button"
          onClick={() => setActiveSection('contacts')}
          aria-label="Start new chat"
          title="New conversation"
          className="flex min-h-[40px] min-w-[40px] items-center justify-center rounded-xl bg-[#ECF0F7] text-[#0F172A] transition-colors hover:bg-accent hover:text-white dark:bg-[#152447] dark:text-slate-100 dark:hover:bg-accent"
        >
          <Plus className="h-4 w-4" />
        </button>
      </div>

      {/* Stories strip */}
      <div className="border-b border-[#D7E1F1] px-4 pb-3.5 dark:border-[#20335C]">
        <div className="flex items-center gap-3 overflow-x-auto pb-1">
          <button
            type="button"
            onClick={onOpenNewStory}
            className="flex shrink-0 flex-col items-center gap-1.5 text-center"
          >
            <div className="relative">
              <Avatar name={user?.displayName || 'Me'} src={user?.avatarUrl} size="md" />
              <span className="absolute -bottom-0.5 -right-0.5 flex h-5 w-5 items-center justify-center rounded-full border-2 border-white bg-accent text-white dark:border-[#0F182B]">
                <Plus className="h-3 w-3" />
              </span>
            </div>
            <span className="w-14 truncate text-[11px] font-medium text-[#52627A] dark:text-[#93A5C0]">
              Your story
            </span>
          </button>

          {stories.slice(0, 8).map((story) => (
            <button
              key={story.id}
              type="button"
              onClick={() => onOpenStory(story.id)}
              className="flex shrink-0 flex-col items-center gap-1.5 text-center"
            >
              <Avatar name={story.authorName} src={story.authorAvatarUrl} size="md" storyRing />
              <span className="w-14 truncate text-[11px] font-medium text-[#0F172A] dark:text-slate-200">
                {story.authorName.split(' ')[0]}
              </span>
            </button>
          ))}
        </div>
      </div>

      {/* Search & filter */}
      <div className="space-y-3 px-4 py-3">
        <div className="relative">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#7B8BA3]" />
          <input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search conversations"
            className="min-h-[40px] w-full rounded-xl bg-[#ECF0F7] pl-9 pr-3 text-sm text-[#0F172A] placeholder:text-[#7B8BA3] focus:outline-none focus:ring-2 focus:ring-[var(--connectly-accent)]/30 dark:bg-[#152447] dark:text-slate-100 dark:placeholder:text-[#64748B]"
          />
        </div>

        <div className="flex items-center gap-1 rounded-lg bg-[#ECF0F7] p-1 dark:bg-[#152447]">
          <button
            type="button"
            onClick={() => setFilter('all')}
            className={`min-h-[32px] flex-1 rounded-md text-xs font-semibold transition-colors whitespace-nowrap ${
              filter === 'all'
                ? 'bg-white text-[#0F172A] shadow-sm dark:bg-[#0E1936] dark:text-white'
                : 'text-[#52627A] hover:text-[#0F172A] dark:text-[#93A5C0] dark:hover:text-white'
            }`}
          >
            All chats
          </button>
          <button
            type="button"
            onClick={() => setFilter('unread')}
            className={`min-h-[32px] flex-1 rounded-md text-xs font-semibold transition-colors whitespace-nowrap ${
              filter === 'unread'
                ? 'bg-white text-[#0F172A] shadow-sm dark:bg-[#0E1936] dark:text-white'
                : 'text-[#52627A] hover:text-[#0F172A] dark:text-[#93A5C0] dark:hover:text-white'
            }`}
          >
            Unread
          </button>
        </div>
      </div>

      {/* Conversation list */}
      <div className="flex-1 overflow-y-auto px-2.5 pb-20 lg:pb-4">
        {filtered.length === 0 ? (
          <div className="px-4 py-12 text-center">
            <p className="font-display text-sm font-semibold text-[#0F172A] dark:text-slate-200">
              {filter === 'unread' ? 'You are all caught up' : 'No matching conversations'}
            </p>
            <p className="mt-1 text-xs text-[#52627A] dark:text-[#93A5C0]">
              {filter === 'unread'
                ? 'Every incoming message has been read.'
                : 'Search contacts to start a new direct chat.'}
            </p>
          </div>
        ) : (
          <div className="space-y-1">
            {filtered.map((conv) => {
              const selected = conv.id === selectedConversationId;
              const typingMap = typingByConv[conv.id] || {};
              const isOtherTyping = Boolean(typingMap[conv.participant.id]);
              const lastMsg = conv.lastMessage;
              const isOwnLast = lastMsg?.senderId === user?.id;

              return (
                <button
                  key={conv.id}
                  type="button"
                  onClick={() => void selectConversation(conv.id)}
                  className={`flex min-h-[68px] w-full items-center gap-3 rounded-2xl px-3 py-2.5 text-left transition-colors ${
                    selected
                      ? 'bg-accent-soft dark:bg-accent-soft'
                      : 'hover:bg-[#F3F6FC] dark:hover:bg-[#141F35]'
                  }`}
                >
                  <Avatar
                    name={conv.participant.displayName}
                    src={conv.participant.avatarUrl}
                    size="md"
                    online={conv.participant.online}
                  />
                  <div className="min-w-0 flex-1">
                    <div className="flex items-baseline justify-between gap-2">
                      <p className="truncate font-display text-sm font-semibold text-[#0F172A] dark:text-slate-100">
                        {conv.participant.displayName}
                      </p>
                      <span className="font-mono-tech shrink-0 text-[11px] text-[#52627A] dark:text-[#93A5C0]">
                        {formatShortTime(lastMsg?.createdAt || conv.updatedAt)}
                      </span>
                    </div>
                    <div className="mt-0.5 flex items-center justify-between gap-2">
                      <p className="flex min-w-0 items-center gap-1 truncate text-xs text-[#52627A] dark:text-[#93A5C0]">
                        {isOtherTyping ? (
                          <span className="font-medium text-[#0891B2] dark:text-[#14C7FE]">Typing…</span>
                        ) : lastMsg ? (
                          <>
                            {isOwnLast && (
                              <span className="shrink-0">
                                {lastMsg.status === 'READ' ? (
                                  <CheckCheck className="h-3.5 w-3.5 text-[#0891B2] dark:text-[#14C7FE]" />
                                ) : lastMsg.status === 'DELIVERED' ? (
                                  <CheckCheck className="h-3.5 w-3.5 text-[#7B8BA3]" />
                                ) : (
                                  <Check className="h-3.5 w-3.5 text-[#7B8BA3]" />
                                )}
                              </span>
                            )}
                            <span className="truncate">
                              {lastMsg.content || (lastMsg.attachment?.kind === 'IMAGE' ? 'Photo attachment' : 'File attachment')}
                            </span>
                          </>
                        ) : (
                          <span>Start a conversation</span>
                        )}
                      </p>
                      {conv.unreadCount > 0 && (
                        <span className="font-mono-tech inline-flex h-5 min-w-[20px] shrink-0 items-center justify-center rounded-full bg-accent px-1.5 text-[11px] font-semibold text-white">
                          {conv.unreadCount}
                        </span>
                      )}
                    </div>
                  </div>
                </button>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}
