import {useEffect, useRef, useState} from 'react';
import {
  ArrowLeft,
  Check,
  CheckCheck,
  FileText,
  Paperclip,
  Reply,
  Send,
  SmilePlus,
  X,
} from 'lucide-react';
import {format, formatDistanceToNow} from 'date-fns';
import type {ChatMessage, MessageAttachment} from '../../shared/types';
import {api} from '../../services/api';
import {useConnectlyStore} from '../../stores/useConnectlyStore';
import {Avatar} from '../ui/Avatar';

const QUICK_REACTIONS = ['👍', '❤️', '😂', '🔥', '👏', '✨'];

export function ChatWindow() {
  const {
    user,
    conversations,
    messagesByConv,
    typingByConv,
    selectedConversationId,
    setMobileChatOpen,
    sendMessage,
    toggleReaction,
    emitTyping,
    showToast,
  } = useConnectlyStore();

  const [draft, setDraft] = useState('');
  const [replyTo, setReplyTo] = useState<ChatMessage | null>(null);
  const [pendingAttachment, setPendingAttachment] = useState<MessageAttachment | null>(null);
  const [uploading, setUploading] = useState(false);
  const [pickerMessageId, setPickerMessageId] = useState<string | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const bottomRef = useRef<HTMLDivElement | null>(null);
  const typingTimerRef = useRef<number | null>(null);
  const isTypingRef = useRef(false);

  const conversation = conversations.find((c) => c.id === selectedConversationId) || null;
  const messages = selectedConversationId ? messagesByConv[selectedConversationId] || [] : [];
  const typingMap = selectedConversationId ? typingByConv[selectedConversationId] || {} : {};
  const isOtherTyping = conversation ? Boolean(typingMap[conversation.participant.id]) : false;

  useEffect(() => {
    bottomRef.current?.scrollIntoView({behavior: 'smooth'});
  }, [messages.length, isOtherTyping, selectedConversationId]);

  useEffect(() => {
    setReplyTo(null);
    setPendingAttachment(null);
    setPickerMessageId(null);
  }, [selectedConversationId]);

  const stopTyping = () => {
    if (!selectedConversationId || !isTypingRef.current) return;
    isTypingRef.current = false;
    emitTyping(selectedConversationId, false);
  };

  const handleDraftChange = (val: string) => {
    setDraft(val);
    if (!selectedConversationId) return;
    if (val.trim().length > 0 && !isTypingRef.current) {
      isTypingRef.current = true;
      emitTyping(selectedConversationId, true);
    }
    if (typingTimerRef.current) window.clearTimeout(typingTimerRef.current);
    typingTimerRef.current = window.setTimeout(() => {
      stopTyping();
    }, 1800);
  };

  const handleFileSelect = async (file: File | undefined) => {
    if (!file) return;
    setUploading(true);
    try {
      const {attachment} = await api.uploadFile(file);
      setPendingAttachment(attachment);
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'File upload failed', 'error');
    } finally {
      setUploading(false);
    }
  };

  const handleSend = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedConversationId) return;
    if (!draft.trim() && !pendingAttachment) return;
    const text = draft;
    const att = pendingAttachment;
    const rep = replyTo;
    setDraft('');
    setPendingAttachment(null);
    setReplyTo(null);
    stopTyping();
    await sendMessage(selectedConversationId, text, att, rep);
  };

  const formatLastSeen = (iso: string) => {
    if (!iso) return 'Last seen hidden';
    try {
      return `Last seen ${formatDistanceToNow(new Date(iso), {addSuffix: true})}`;
    } catch {
      return 'Offline';
    }
  };

  if (!conversation) {
    return (
      <div className="hidden h-full flex-col items-center justify-center bg-[#F3F6FC] p-8 text-center dark:bg-[#081124] lg:flex">
        <div className="max-w-sm space-y-2">
          <h3 className="font-display text-xl font-semibold text-[#0F172A] dark:text-white">
            Select a conversation
          </h3>
          <p className="text-sm text-[#52627A] dark:text-[#93A5C0]">
            Choose a chat from the sidebar or search Contacts to start a real-time one-to-one message thread.
          </p>
        </div>
      </div>
    );
  }

  return (
    <div className="flex h-full flex-col bg-[#F3F6FC] dark:bg-[#081124]">
      {/* Chat Header */}
      <header className="flex min-h-[68px] shrink-0 items-center justify-between gap-3 border-b border-[#D7E1F1] bg-white/95 px-3 py-2.5 backdrop-blur-md pt-safe dark:border-[#20335C] dark:bg-[#0E1936]/95 sm:px-5">
        <div className="flex min-w-0 items-center gap-3">
          <button
            type="button"
            onClick={() => setMobileChatOpen(false)}
            aria-label="Back to chats"
            className="flex min-h-[44px] min-w-[44px] items-center justify-center rounded-xl text-[#0F172A] hover:bg-[#ECF0F7] dark:text-slate-100 dark:hover:bg-[#152447] lg:hidden"
          >
            <ArrowLeft className="h-5 w-5" />
          </button>
          <Avatar
            name={conversation.participant.displayName}
            src={conversation.participant.avatarUrl}
            size="md"
            online={conversation.participant.online}
          />
          <div className="min-w-0">
            <h2 className="truncate font-display text-sm font-semibold text-[#0F172A] dark:text-white sm:text-base">
              {conversation.participant.displayName}
            </h2>
            <p className="truncate text-xs text-[#52627A] dark:text-[#93A5C0]">
              {isOtherTyping ? (
                <span className="font-medium text-[#0891B2] dark:text-[#14C7FE]">Typing…</span>
              ) : conversation.participant.online ? (
                <span className="text-[#0891B2] dark:text-[#14C7FE]">Online</span>
              ) : (
                <span>{formatLastSeen(conversation.participant.lastSeenAt)}</span>
              )}
              {conversation.participant.username && (
                <>
                  <span aria-hidden="true"> · </span>
                  <span>@{conversation.participant.username}</span>
                </>
              )}
            </p>
          </div>
        </div>

        <span className="hidden text-xs text-[#52627A] dark:text-[#93A5C0] sm:inline whitespace-nowrap shrink-0">
          Direct thread
        </span>
      </header>

      {/* Message Stream */}
      <div className="flex-1 overflow-y-auto px-4 py-5 sm:px-6" onClick={() => setPickerMessageId(null)}>
        {messages.length === 0 ? (
          <div className="mx-auto my-14 max-w-xs text-center">
            <p className="font-display text-sm font-semibold text-[#0F172A] dark:text-slate-200">
              Start chatting with {conversation.participant.displayName}
            </p>
            <p className="mt-1 text-xs text-[#52627A] dark:text-[#93A5C0]">
              Messages sync instantaneously across connected browsers and installed phones.
            </p>
          </div>
        ) : (
          <div className="mx-auto flex max-w-3xl flex-col gap-3">
            {messages.map((msg) => {
              const isMine = msg.senderId === user?.id;
              return (
                <div
                  key={msg.id}
                  className={`animate-msg-enter group relative flex flex-col ${isMine ? 'items-end' : 'items-start'}`}
                >
                  <div className={`flex max-w-[85%] items-end gap-1.5 sm:max-w-[74%] ${isMine ? 'flex-row-reverse' : 'flex-row'}`}>
                    <div
                      className={`rounded-2xl px-4 py-2.5 text-sm leading-relaxed shadow-sm ${
                        isMine
                          ? 'rounded-tr-md bg-accent text-white'
                          : 'rounded-tl-md border border-[#D7E1F1] bg-white text-[#0F172A] dark:border-[#20335C] dark:bg-[#111A2E] dark:text-slate-100'
                      }`}
                    >
                      {msg.replyTo && (
                        <div
                          className={`mb-2 rounded-lg px-2.5 py-1.5 text-xs ${
                            isMine
                              ? 'bg-white/15 text-white/90'
                              : 'bg-[#ECF0F7] text-[#52627A] dark:bg-[#152447] dark:text-[#93A5C0]'
                          }`}
                        >
                          <p className="font-semibold">{msg.replyTo.senderName}</p>
                          <p className="truncate">{msg.replyTo.content || (msg.replyTo.hasAttachment ? 'Attachment' : '')}</p>
                        </div>
                      )}

                      {msg.attachment && (
                        <div className="mb-2">
                          {msg.attachment.kind === 'IMAGE' ? (
                            <a href={msg.attachment.url} target="_blank" rel="noreferrer" className="block overflow-hidden rounded-xl">
                              <img
                                src={msg.attachment.url}
                                alt={msg.attachment.name}
                                referrerPolicy="no-referrer"
                                className="max-h-64 w-full rounded-xl object-cover"
                              />
                            </a>
                          ) : (
                            <a
                              href={msg.attachment.url}
                              target="_blank"
                              rel="noreferrer"
                              className={`flex items-center gap-2.5 rounded-xl px-3 py-2 text-xs font-medium ${
                                isMine ? 'bg-white/15 text-white' : 'bg-[#ECF0F7] text-[#0F172A] dark:bg-[#152447] dark:text-slate-100'
                              }`}
                            >
                              <FileText className="h-4 w-4 shrink-0" />
                              <span className="truncate">{msg.attachment.name}</span>
                              <span className="font-mono-tech shrink-0 opacity-75">
                                {Math.max(1, Math.round(msg.attachment.sizeBytes / 1024))} KB
                              </span>
                            </a>
                          )}
                        </div>
                      )}

                      {msg.content && <p className="whitespace-pre-wrap break-words">{msg.content}</p>}

                      <div
                        className={`mt-1 flex items-center justify-end gap-1 font-mono-tech text-[10px] ${
                          isMine ? 'text-white/75' : 'text-[#52627A] dark:text-[#93A5C0]'
                        }`}
                      >
                        <span>{format(new Date(msg.createdAt), 'HH:mm')}</span>
                        {isMine && (
                          <span title={msg.status} aria-label={msg.status}>
                            {msg.status === 'READ' ? (
                              <CheckCheck className="h-3.5 w-3.5 text-[#14C7FE]" />
                            ) : msg.status === 'DELIVERED' ? (
                              <CheckCheck className="h-3.5 w-3.5" />
                            ) : (
                              <Check className="h-3.5 w-3.5" />
                            )}
                          </span>
                        )}
                      </div>
                    </div>

                    {/* Hover actions */}
                    <div className="flex items-center gap-0.5 opacity-0 transition-opacity group-hover:opacity-100 focus-within:opacity-100">
                      <button
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          setPickerMessageId(pickerMessageId === msg.id ? null : msg.id);
                        }}
                        aria-label="React to message"
                        className="flex h-8 w-8 items-center justify-center rounded-lg text-[#52627A] hover:bg-[#ECF0F7] dark:text-[#93A5C0] dark:hover:bg-[#152447]"
                      >
                        <SmilePlus className="h-4 w-4" />
                      </button>
                      <button
                        type="button"
                        onClick={() => setReplyTo(msg)}
                        aria-label="Reply to message"
                        className="flex h-8 w-8 items-center justify-center rounded-lg text-[#52627A] hover:bg-[#ECF0F7] dark:text-[#93A5C0] dark:hover:bg-[#152447]"
                      >
                        <Reply className="h-4 w-4" />
                      </button>
                    </div>
                  </div>

                  {/* Reaction picker */}
                  {pickerMessageId === msg.id && (
                    <div
                      onClick={(e) => e.stopPropagation()}
                      className="mt-1 flex items-center gap-1 rounded-xl border border-[#D7E1F1] bg-white p-1.5 shadow-lg dark:border-[#20335C] dark:bg-[#0E1936]"
                    >
                      {QUICK_REACTIONS.map((emoji) => (
                        <button
                          key={emoji}
                          type="button"
                          onClick={() => {
                            void toggleReaction(conversation.id, msg.id, emoji);
                            setPickerMessageId(null);
                          }}
                          className="flex h-8 w-8 items-center justify-center rounded-lg text-base transition-transform hover:scale-110 hover:bg-[#ECF0F7] dark:hover:bg-[#152447]"
                        >
                          {emoji}
                        </button>
                      ))}
                    </div>
                  )}

                  {/* Reactions row */}
                  {msg.reactions.length > 0 && (
                    <div className={`mt-1 flex flex-wrap gap-1 ${isMine ? 'justify-end' : 'justify-start'}`}>
                      {msg.reactions.map((r) => {
                        const mine = user ? r.userIds.includes(user.id) : false;
                        return (
                          <button
                            key={r.emoji}
                            type="button"
                            onClick={() => void toggleReaction(conversation.id, msg.id, r.emoji)}
                            className={`inline-flex items-center gap-1 rounded-full border px-2 py-0.5 text-xs transition-colors ${
                              mine
                                ? 'border-accent bg-accent-soft text-accent dark:bg-accent/25 '
                                : 'border-[#D7E1F1] bg-white text-[#52627A] dark:border-[#20335C] dark:bg-[#0E1936] dark:text-[#93A5C0]'
                            }`}
                          >
                            <span>{r.emoji}</span>
                            <span className="font-mono-tech text-[11px]">{r.userIds.length}</span>
                          </button>
                        );
                      })}
                    </div>
                  )}
                </div>
              );
            })}
            <div ref={bottomRef} />
          </div>
        )}
      </div>

      {/* Composer */}
      <form
        onSubmit={(e) => void handleSend(e)}
        className="shrink-0 border-t border-[#D7E1F1] bg-white px-3 py-2.5 pb-safe dark:border-[#20335C] dark:bg-[#0E1936] sm:px-5 sm:py-3"
      >
        {(replyTo || pendingAttachment) && (
          <div className="mx-auto mb-2.5 flex max-w-3xl flex-col gap-2">
            {replyTo && (
              <div className="flex items-center justify-between gap-2 rounded-xl bg-[#ECF0F7] px-3 py-2 text-xs dark:bg-[#152447]">
                <div className="min-w-0">
                  <p className="font-semibold text-accent ">
                    Replying to {replyTo.senderId === user?.id ? 'yourself' : conversation.participant.displayName}
                  </p>
                  <p className="truncate text-[#52627A] dark:text-[#93A5C0]">
                    {replyTo.content || 'Attachment'}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => setReplyTo(null)}
                  aria-label="Cancel reply"
                  className="flex h-7 w-7 items-center justify-center rounded-lg text-[#52627A] hover:bg-white dark:text-[#93A5C0] dark:hover:bg-[#0F182B]"
                >
                  <X className="h-3.5 w-3.5" />
                </button>
              </div>
            )}
            {pendingAttachment && (
              <div className="flex items-center justify-between gap-2 rounded-xl bg-[#ECF0F7] px-3 py-2 text-xs dark:bg-[#152447]">
                <span className="truncate font-medium text-[#0F172A] dark:text-slate-100">
                  Ready to attach: {pendingAttachment.name}
                </span>
                <button
                  type="button"
                  onClick={() => setPendingAttachment(null)}
                  aria-label="Remove attachment"
                  className="flex h-7 w-7 items-center justify-center rounded-lg text-[#52627A] hover:bg-white dark:text-[#93A5C0] dark:hover:bg-[#0F182B]"
                >
                  <X className="h-3.5 w-3.5" />
                </button>
              </div>
            )}
          </div>
        )}

        <div className="mx-auto flex max-w-3xl items-end gap-2">
          <input
            ref={fileInputRef}
            type="file"
            accept="image/png,image/jpeg,image/webp,image/gif,application/pdf,text/plain"
            className="hidden"
            onChange={(e) => {
              void handleFileSelect(e.target.files?.[0]);
              e.target.value = '';
            }}
          />

          <button
            type="button"
            onClick={() => fileInputRef.current?.click()}
            disabled={uploading}
            aria-label="Attach photo or file"
            title="Attach photo or file"
            className="flex min-h-[44px] min-w-[44px] shrink-0 items-center justify-center rounded-xl text-[#52627A] transition-colors hover:bg-[#ECF0F7] hover:text-accent dark:text-[#93A5C0] dark:hover:bg-[#152447]"
          >
            <Paperclip className="h-5 w-5" />
          </button>

          <textarea
            rows={1}
            value={draft}
            onChange={(e) => handleDraftChange(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && !e.shiftKey) {
                e.preventDefault();
                void handleSend(e);
              }
            }}
            placeholder={uploading ? 'Uploading attachment…' : `Message ${conversation.participant.displayName}`}
            className="max-h-32 min-h-[44px] flex-1 resize-none rounded-2xl bg-[#ECF0F7] px-4 py-2.5 text-sm text-[#0F172A] placeholder:text-[#7B8BA3] focus:outline-none focus:ring-2 focus:ring-[var(--connectly-accent)]/30 dark:bg-[#152447] dark:text-slate-100 dark:placeholder:text-[#64748B]"
          />

          <button
            type="submit"
            disabled={uploading || (!draft.trim() && !pendingAttachment)}
            aria-label="Send message"
            className="flex min-h-[44px] min-w-[44px] shrink-0 items-center justify-center rounded-2xl bg-accent text-white transition-colors hover:bg-accent-hover disabled:opacity-45"
          >
            <Send className="h-4 w-4" />
          </button>
        </div>
      </form>
    </div>
  );
}
