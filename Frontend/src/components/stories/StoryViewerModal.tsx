import {useEffect, useRef, useState} from 'react';
import {Eye, Image as ImageIcon, Send, X} from 'lucide-react';
import {formatDistanceToNow} from 'date-fns';
import type {PrivacyVisibility} from '../../shared/types';
import {api} from '../../services/api';
import {useConnectlyStore} from '../../stores/useConnectlyStore';
import {Avatar} from '../ui/Avatar';

const STORY_EMOJIS = ['❤️', '🔥', '👏', '😂', '✨'];

const BG_OPTIONS = [
  {id: 'navy-violet', label: 'Twilight Violet', className: 'from-[#0E1936] via-[#263C85] to-[#9769FA]'},
  {id: 'cyan-navy', label: 'Ocean Slate', className: 'from-[#0E1936] via-[#133A6E] to-[#14C7FE]'},
  {id: 'violet-cyan', label: 'Aurora Pulse', className: 'from-[#14C7FE] via-[#347AFA] to-[#9769FA]'},
];

export function StoryViewerModal({storyId, onClose}: {storyId: string; onClose: () => void}) {
  const {stories, showToast} = useConnectlyStore();
  const story = stories.find((s) => s.id === storyId);
  const [replyText, setReplyText] = useState('');
  const [showViewers, setShowViewers] = useState(false);

  useEffect(() => {
    if (!storyId) return;
    void api.viewStory(storyId).catch(() => undefined);
  }, [storyId]);

  if (!story) return null;

  const bg = BG_OPTIONS.find((b) => b.id === story.backgroundStyle)?.className || BG_OPTIONS[0].className;

  const handleReact = async (emoji: string) => {
    try {
      await api.reactStory(story.id, emoji);
      showToast(`Reacted ${emoji}`, 'success');
    } catch {
      showToast('Could not react to story', 'error');
    }
  };

  const handleReply = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!replyText.trim()) return;
    try {
      await api.replyStory(story.id, replyText.trim());
      setReplyText('');
      showToast('Reply sent', 'success');
    } catch {
      showToast('Could not send reply', 'error');
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-[#080E1A]/90 p-0 backdrop-blur-md sm:p-6">
      <div className="relative flex h-full w-full flex-col overflow-hidden bg-[#0E1936] text-white sm:h-[680px] sm:max-w-[400px] sm:rounded-3xl sm:border sm:border-white/15">
        {story.mediaType === 'IMAGE' && story.mediaUrl ? (
          <>
            <img
              src={story.mediaUrl}
              alt={story.caption || 'Story'}
              referrerPolicy="no-referrer"
              className="absolute inset-0 h-full w-full object-cover"
            />
            <div className="absolute inset-0 bg-gradient-to-t from-black/90 via-black/25 to-black/60" />
          </>
        ) : (
          <div className={`absolute inset-0 bg-gradient-to-br ${bg}`} />
        )}

        {/* Top bar */}
        <div className="relative z-10 flex items-center justify-between p-4 pt-safe">
          <div className="flex min-w-0 items-center gap-2.5">
            <Avatar name={story.authorName} src={story.authorAvatarUrl} size="sm" />
            <div className="min-w-0">
              <p className="truncate font-display text-sm font-semibold">{story.authorName}</p>
              <p className="text-[11px] text-white/75">
                {formatDistanceToNow(new Date(story.createdAt), {addSuffix: true})} · {story.privacy.toLowerCase()}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close story"
            className="flex h-10 w-10 items-center justify-center rounded-xl bg-black/35 text-white hover:bg-black/55"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Center caption */}
        <div className="relative z-10 flex flex-1 flex-col justify-end px-5 pb-4">
          {story.caption && (
            <p className={story.mediaType === 'TEXT' ? 'mb-auto mt-auto text-center font-display text-2xl font-semibold leading-snug' : 'mb-3 text-sm leading-relaxed text-white'}>
              {story.caption}
            </p>
          )}

          {story.replies.length > 0 && (
            <div className="mb-3 max-h-24 space-y-1.5 overflow-y-auto rounded-2xl bg-black/45 p-3 backdrop-blur-sm">
              {story.replies.map((rep) => (
                <p key={rep.id} className="text-xs text-white/90">
                  <span className="font-semibold text-[#14C7FE]">{rep.displayName}: </span>
                  {rep.text}
                </p>
              ))}
            </div>
          )}

          <div className="mb-3 flex items-center justify-between gap-2">
            <div className="flex items-center gap-1.5">
              {STORY_EMOJIS.map((emoji) => (
                <button
                  key={emoji}
                  type="button"
                  onClick={() => void handleReact(emoji)}
                  className="flex h-9 w-9 items-center justify-center rounded-full bg-white/15 text-base backdrop-blur-sm transition-transform hover:scale-110 hover:bg-white/25"
                >
                  {emoji}
                </button>
              ))}
            </div>
            <button
              type="button"
              onClick={() => setShowViewers((v) => !v)}
              className="inline-flex min-h-[36px] items-center gap-1.5 rounded-full bg-white/15 px-3 text-xs font-medium backdrop-blur-sm hover:bg-white/25"
            >
              <Eye className="h-3.5 w-3.5" />
              <span className="font-mono-tech">{story.viewers.length}</span>
            </button>
          </div>

          {showViewers && (
            <div className="mb-3 max-h-36 overflow-y-auto rounded-2xl border border-white/15 bg-[#0F182B]/95 p-3 backdrop-blur-md">
              <p className="mb-2 text-xs font-semibold text-white/80">Viewed by</p>
              {story.viewers.length === 0 ? (
                <p className="text-xs text-white/60">No viewers yet.</p>
              ) : (
                <div className="space-y-2">
                  {story.viewers.map((v) => (
                    <div key={v.userId} className="flex items-center gap-2.5 text-xs">
                      <Avatar name={v.displayName} src={v.avatarUrl} size="xs" />
                      <div className="min-w-0 flex-1">
                        <p className="truncate font-medium">{v.displayName}</p>
                        <p className="text-[11px] text-white/60">@{v.username}</p>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}

          <form onSubmit={(e) => void handleReply(e)} className="flex items-center gap-2 pb-safe">
            <input
              value={replyText}
              onChange={(e) => setReplyText(e.target.value)}
              placeholder="Reply to story…"
              className="min-h-[44px] flex-1 rounded-full border border-white/20 bg-black/35 px-4 text-sm text-white placeholder:text-white/60 backdrop-blur-sm focus:border-[#22D3EE] focus:outline-none"
            />
            <button
              type="submit"
              aria-label="Send story reply"
              className="flex h-11 w-11 items-center justify-center rounded-full bg-accent text-white hover:bg-accent-hover"
            >
              <Send className="h-4 w-4" />
            </button>
          </form>
        </div>
      </div>
    </div>
  );
}

export function NewStoryModal({onClose}: {onClose: () => void}) {
  const {loadStories, showToast} = useConnectlyStore();
  const [caption, setCaption] = useState('');
  const [backgroundStyle, setBackgroundStyle] = useState('navy-violet');
  const [privacy, setPrivacy] = useState<PrivacyVisibility>('EVERYONE');
  const [mediaUrl, setMediaUrl] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const fileRef = useRef<HTMLInputElement | null>(null);

  const handleUpload = async (file: File | undefined) => {
    if (!file) return;
    setBusy(true);
    try {
      const {attachment} = await api.uploadFile(file);
      if (attachment.kind !== 'IMAGE') {
        showToast('Choose an image for your story', 'error');
        return;
      }
      setMediaUrl(attachment.url);
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Upload failed', 'error');
    } finally {
      setBusy(false);
    }
  };

  const handlePublish = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!caption.trim() && !mediaUrl) return;
    setBusy(true);
    try {
      await api.createStory({
        mediaType: mediaUrl ? 'IMAGE' : 'TEXT',
        mediaUrl,
        caption: caption.trim(),
        backgroundStyle,
        privacy,
      });
      await loadStories();
      showToast('Story published for 24 hours', 'success');
      onClose();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not publish story', 'error');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-end justify-center bg-[#080E1A]/65 p-4 backdrop-blur-sm sm:items-center">
      <form
        onSubmit={(e) => void handlePublish(e)}
        className="w-full max-w-md rounded-3xl border border-[#D7E1F1] bg-white p-6 shadow-2xl dark:border-[#20335C] dark:bg-[#0E1936]"
      >
        <div className="flex items-center justify-between">
          <h3 className="font-display text-lg font-bold text-[#0F172A] dark:text-white">
            Create 24-hour story
          </h3>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close modal"
            className="flex h-9 w-9 items-center justify-center rounded-xl text-[#52627A] hover:bg-[#ECF0F7] dark:text-[#93A5C0] dark:hover:bg-[#152447]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="mt-4 space-y-4">
          {mediaUrl && (
            <div className="relative overflow-hidden rounded-2xl">
              <img src={mediaUrl} alt="Story preview" className="h-48 w-full object-cover" />
              <button
                type="button"
                onClick={() => setMediaUrl(null)}
                className="absolute right-2 top-2 flex h-8 w-8 items-center justify-center rounded-full bg-black/60 text-white"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          )}

          <textarea
            rows={3}
            maxLength={280}
            value={caption}
            onChange={(e) => setCaption(e.target.value)}
            placeholder="Share an update with your contacts…"
            className="w-full rounded-xl border border-[#D7E1F1] bg-[#F8FAFC] p-3 text-sm text-[#0F172A] focus:border-accent focus:outline-none dark:border-[#20335C] dark:bg-[#111A2E] dark:text-slate-100"
          />

          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              {BG_OPTIONS.map((opt) => (
                <button
                  key={opt.id}
                  type="button"
                  title={opt.label}
                  onClick={() => setBackgroundStyle(opt.id)}
                  className={`h-8 w-8 rounded-full bg-gradient-to-br ${opt.className} ${
                    backgroundStyle === opt.id ? 'ring-2 ring-[var(--connectly-accent)] ring-offset-2 dark:ring-offset-[#0F182B]' : ''
                  }`}
                />
              ))}
            </div>

            <input
              ref={fileRef}
              type="file"
              accept="image/png,image/jpeg,image/webp,image/gif"
              className="hidden"
              onChange={(e) => {
                void handleUpload(e.target.files?.[0]);
                e.target.value = '';
              }}
            />
            <button
              type="button"
              onClick={() => fileRef.current?.click()}
              className="inline-flex min-h-[38px] items-center gap-1.5 rounded-xl bg-[#ECF0F7] px-3 text-xs font-semibold text-[#0F172A] hover:bg-[#DCE3EF] dark:bg-[#152447] dark:text-slate-100"
            >
              <ImageIcon className="h-3.5 w-3.5" />
              Add photo
            </button>
          </div>

          <div className="flex items-center justify-between gap-3">
            <label htmlFor="story-privacy" className="text-xs font-semibold text-[#52627A] dark:text-[#93A5C0]">
              Who can view
            </label>
            <select
              id="story-privacy"
              value={privacy}
              onChange={(e) => setPrivacy(e.target.value as PrivacyVisibility)}
              className="min-h-[38px] rounded-xl border border-[#D7E1F1] bg-[#F8FAFC] px-3 text-xs font-medium text-[#0F172A] dark:border-[#20335C] dark:bg-[#111A2E] dark:text-slate-100"
            >
              <option value="EVERYONE">Everyone</option>
              <option value="CONTACTS">Contacts only</option>
              <option value="NOBODY">Only me</option>
            </select>
          </div>

          <button
            type="submit"
            disabled={busy || (!caption.trim() && !mediaUrl)}
            className="flex min-h-[46px] w-full items-center justify-center rounded-xl bg-accent text-sm font-semibold text-white transition-colors hover:bg-accent-hover disabled:opacity-50"
          >
            {busy ? 'Publishing…' : 'Publish story'}
          </button>
        </div>
      </form>
    </div>
  );
}
