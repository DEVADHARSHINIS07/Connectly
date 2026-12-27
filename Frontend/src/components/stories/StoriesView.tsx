import {Plus, Trash2} from 'lucide-react';
import {formatDistanceToNow} from 'date-fns';
import {useConnectlyStore} from '../../stores/useConnectlyStore';
import {api} from '../../services/api';
import {Avatar} from '../ui/Avatar';

const BG_STYLES: Record<string, string> = {
  'navy-violet': 'from-[#0E1936] via-[#263C85] to-[#9769FA]',
  'cyan-navy': 'from-[#0E1936] via-[#133A6E] to-[#14C7FE]',
  'violet-cyan': 'from-[#14C7FE] via-[#347AFA] to-[#9769FA]',
};

interface StoriesViewProps {
  onOpenStory: (storyId: string) => void;
  onOpenNewStory: () => void;
}

export function StoriesView({onOpenStory, onOpenNewStory}: StoriesViewProps) {
  const {user, stories, loadStories, showToast} = useConnectlyStore();

  const handleDelete = async (e: React.MouseEvent, id: string) => {
    e.stopPropagation();
    try {
      await api.deleteStory(id);
      await loadStories();
      showToast('Story deleted', 'info');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not delete story', 'error');
    }
  };

  return (
    <div className="flex h-full flex-col overflow-y-auto bg-[#F3F6FC] pb-24 dark:bg-[#081124] lg:pb-8">
      <div className="mx-auto w-full max-w-5xl px-4 py-6 pt-safe sm:px-6 lg:py-8">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
          <div>
            <h1 className="font-display text-2xl font-bold tracking-tight text-[#0F172A] dark:text-white sm:text-3xl">
              Stories
            </h1>
            <p className="mt-1 text-sm text-[#52627A] dark:text-[#93A5C0]">
              Moments automatically expire after 24 hours · Viewers, reactions &amp; replies sync live
            </p>
          </div>
          <button
            type="button"
            onClick={onOpenNewStory}
            className="inline-flex min-h-[44px] items-center justify-center gap-2 rounded-xl bg-accent px-4 py-2 text-sm font-semibold text-white transition-colors hover:bg-accent-hover whitespace-nowrap shrink-0"
          >
            <Plus className="h-4 w-4" />
            New story
          </button>
        </div>

        {stories.length === 0 ? (
          <div className="mt-10 rounded-2xl border border-[#D7E1F1] bg-white p-12 text-center dark:border-[#20335C] dark:bg-[#0E1936]">
            <p className="font-display text-base font-semibold text-[#0F172A] dark:text-white">
              No active stories right now
            </p>
            <p className="mt-1 text-sm text-[#52627A] dark:text-[#93A5C0]">
              Share a photo or quick update with your contacts for the next 24 hours.
            </p>
          </div>
        ) : (
          <div className="mt-6 grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3">
            {stories.map((story) => {
              const isMine = story.authorId === user?.id;
              const gradient = BG_STYLES[story.backgroundStyle] || BG_STYLES['navy-violet'];
              let expiryLabel = 'Expires within 24h';
              try {
                expiryLabel = `Expires ${formatDistanceToNow(new Date(story.expiresAt), {addSuffix: true})}`;
              } catch {
                // Keep default
              }

              return (
                <div
                  key={story.id}
                  role="button"
                  tabIndex={0}
                  onClick={() => onOpenStory(story.id)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') {
                      e.preventDefault();
                      onOpenStory(story.id);
                    }
                  }}
                  className="group relative flex aspect-[3/4] cursor-pointer flex-col justify-between overflow-hidden rounded-3xl border border-[#D7E1F1] bg-[#0E1936] text-left shadow-sm transition-transform hover:-translate-y-0.5 focus:outline-none focus-visible:ring-2 focus-visible:ring-[var(--connectly-accent)] dark:border-[#20335C]"
                >
                  {story.mediaType === 'IMAGE' && story.mediaUrl ? (
                    <>
                      <img
                        src={story.mediaUrl}
                        alt={story.caption || `${story.authorName}'s story`}
                        referrerPolicy="no-referrer"
                        className="absolute inset-0 h-full w-full object-cover transition-transform duration-300 group-hover:scale-[1.03]"
                      />
                      <div className="absolute inset-0 bg-gradient-to-t from-black/85 via-black/25 to-black/45" />
                    </>
                  ) : (
                    <div className={`absolute inset-0 bg-gradient-to-br ${gradient}`} />
                  )}

                  <div className="relative z-10 flex items-center justify-between gap-2 p-4">
                    <div className="flex min-w-0 items-center gap-2.5">
                      <Avatar name={story.authorName} src={story.authorAvatarUrl} size="sm" />
                      <div className="min-w-0">
                        <p className="truncate font-display text-sm font-semibold text-white">
                          {story.authorName}
                        </p>
                        <p className="truncate text-[11px] text-white/75">
                          @{story.authorUsername}
                        </p>
                      </div>
                    </div>
                    {isMine && (
                      <button
                        type="button"
                        onClick={(e) => void handleDelete(e, story.id)}
                        aria-label="Delete story"
                        className="flex h-9 w-9 items-center justify-center rounded-xl bg-black/35 text-white/90 hover:bg-rose-600"
                      >
                        <Trash2 className="h-4 w-4" />
                      </button>
                    )}
                  </div>

                  {story.mediaType === 'TEXT' && (
                    <div className="relative z-10 flex flex-1 items-center justify-center px-6 text-center">
                      <p className="font-display text-xl font-semibold leading-snug text-white">
                        {story.caption}
                      </p>
                    </div>
                  )}

                  <div className="relative z-10 space-y-2 p-4">
                    {story.mediaType !== 'TEXT' && story.caption && (
                      <p className="line-clamp-2 text-sm leading-snug text-white">
                        {story.caption}
                      </p>
                    )}
                    <div className="flex items-center gap-2 text-[11px] text-white/80">
                      <span className="truncate">{expiryLabel}</span>
                      <span aria-hidden="true">·</span>
                      <span className="font-mono-tech whitespace-nowrap">
                        {story.viewers.length} {story.viewers.length === 1 ? 'view' : 'views'}
                      </span>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}
