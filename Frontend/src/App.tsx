/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import {useEffect, useState} from 'react';
import {CircleDashed, MessageCircle, Settings, Users} from 'lucide-react';
import {useConnectlyStore, type NavSection} from './stores/useConnectlyStore';
import {AuthScreen} from './components/auth/AuthScreen';
import {ConversationList} from './components/chat/ConversationList';
import {ChatWindow} from './components/chat/ChatWindow';
import {StoriesView} from './components/stories/StoriesView';
import {NewStoryModal, StoryViewerModal} from './components/stories/StoryViewerModal';
import {ContactsView} from './components/contacts/ContactsView';
import {SettingsView} from './components/settings/SettingsView';
import {Avatar} from './components/ui/Avatar';
import {BrandLogo} from './components/ui/BrandLogo';
import {OfflineIndicator} from './components/ui/PWAInstallButton';

export default function App() {
  const {
    authLoading,
    user,
    activeSection,
    setActiveSection,
    mobileChatOpen,
    conversations,
    toast,
    clearToast,
    bootstrapSession,
  } = useConnectlyStore();

  const [viewingStoryId, setViewingStoryId] = useState<string | null>(null);
  const [newStoryOpen, setNewStoryOpen] = useState(false);

  useEffect(() => {
    void bootstrapSession();
  }, [bootstrapSession]);

  const totalUnread = conversations.reduce((sum, c) => sum + c.unreadCount, 0);

  if (authLoading) {
    return (
      <div className="flex min-h-screen flex-col items-center justify-center gap-4 bg-[#F4F6FB] dark:bg-[#080E1A]">
        <BrandLogo size="lg" />
        <p className="text-sm text-[#52627A] dark:text-[#93A5C0]">Loading workspace…</p>
      </div>
    );
  }

  if (!user) {
    return (
      <>
        <AuthScreen />
        <OfflineIndicator />
        <ToastBanner toast={toast} onClose={clearToast} />
      </>
    );
  }

  const navItems: Array<{id: NavSection; label: string; icon: React.ReactNode; badge?: number}> = [
    {id: 'chats', label: 'Chats', icon: <MessageCircle className="h-5 w-5" />, badge: totalUnread},
    {id: 'stories', label: 'Stories', icon: <CircleDashed className="h-5 w-5" />},
    {id: 'contacts', label: 'Contacts', icon: <Users className="h-5 w-5" />},
    {id: 'settings', label: 'Settings', icon: <Settings className="h-5 w-5" />},
  ];

  const showMobileBottomNav = !(activeSection === 'chats' && mobileChatOpen);

  return (
    <div className="flex h-[100dvh] w-full overflow-hidden bg-[#F3F6FC] text-[#0F172A] dark:bg-[#081124] dark:text-slate-100">
      {/* Desktop Left Navigation Rail */}
      <aside className="hidden w-[76px] shrink-0 flex-col items-center justify-between border-r border-[#D7E1F1] bg-white py-5 dark:border-[#20335C] dark:bg-[#0E1936] lg:flex">
        <div className="flex flex-col items-center gap-6">
          <button
            type="button"
            onClick={() => setActiveSection('chats')}
            aria-label="Connectly Home"
            className="focus:outline-none"
          >
            <BrandLogo size="md" showWordmark={false} />
          </button>

          <nav className="flex flex-col items-center gap-2" aria-label="Primary navigation">
            {navItems.map((item) => {
              const active = activeSection === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setActiveSection(item.id)}
                  title={item.label}
                  aria-label={item.label}
                  className={`relative flex h-12 w-12 items-center justify-center rounded-2xl transition-colors ${
                    active
                      ? 'bg-accent text-white shadow-sm'
                      : 'text-[#51627E] hover:bg-[#EAF0FA] hover:text-[#0F172A] dark:text-[#93A8CA] dark:hover:bg-[#152447] dark:hover:text-white'
                  }`}
                >
                  {item.icon}
                  {Boolean(item.badge && item.badge > 0) && (
                    <span className="font-mono-tech absolute -right-1 -top-1 inline-flex h-5 min-w-[20px] items-center justify-center rounded-full bg-[#14C7FE] px-1 text-[10px] font-bold text-[#0E1936]">
                      {item.badge}
                    </span>
                  )}
                </button>
              );
            })}
          </nav>
        </div>

        <div className="flex flex-col items-center">
          <button
            type="button"
            onClick={() => setActiveSection('settings')}
            aria-label="Open profile settings"
            className="rounded-full focus:outline-none focus-visible:ring-2 focus-visible:ring-[var(--connectly-accent)]"
          >
            <Avatar name={user.displayName} src={user.avatarUrl} size="sm" />
          </button>
        </div>
      </aside>

      {/* Main Content Area */}
      <main className="relative flex min-w-0 flex-1 overflow-hidden">
        {activeSection === 'chats' && (
          <div className="flex h-full w-full overflow-hidden">
            <div
              className={`h-full w-full shrink-0 lg:w-[340px] xl:w-[372px] ${
                mobileChatOpen ? 'hidden lg:block' : 'block'
              }`}
            >
              <ConversationList
                onOpenStory={(id) => setViewingStoryId(id)}
                onOpenNewStory={() => setNewStoryOpen(true)}
              />
            </div>
            <div className={`h-full min-w-0 flex-1 ${mobileChatOpen ? 'block' : 'hidden lg:block'}`}>
              <ChatWindow />
            </div>
          </div>
        )}

        {activeSection === 'stories' && (
          <div className="h-full w-full">
            <StoriesView
              onOpenStory={(id) => setViewingStoryId(id)}
              onOpenNewStory={() => setNewStoryOpen(true)}
            />
          </div>
        )}

        {activeSection === 'contacts' && (
          <div className="h-full w-full">
            <ContactsView />
          </div>
        )}

        {activeSection === 'settings' && (
          <div className="h-full w-full">
            <SettingsView />
          </div>
        )}
      </main>

      {/* Mobile Bottom Tab Bar (iOS & Android thumb zone) */}
      {showMobileBottomNav && (
        <nav
          aria-label="Mobile navigation"
          className="fixed bottom-0 left-0 right-0 z-40 border-t border-[#D7E1F1] bg-white/95 backdrop-blur-md pb-safe dark:border-[#20335C] dark:bg-[#0E1936]/95 lg:hidden"
        >
          <div className="grid h-16 grid-cols-4 items-center">
            {navItems.map((item) => {
              const active = activeSection === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setActiveSection(item.id)}
                  className={`relative flex min-h-[48px] flex-col items-center justify-center gap-1 transition-colors ${
                    active ? 'text-accent' : 'text-[#51627E] dark:text-[#93A8CA]'
                  }`}
                >
                  <span className="relative">
                    {item.icon}
                    {Boolean(item.badge && item.badge > 0) && (
                      <span className="font-mono-tech absolute -right-2 -top-1 inline-flex h-4 min-w-[16px] items-center justify-center rounded-full bg-accent px-1 text-[9px] font-bold text-white">
                        {item.badge}
                      </span>
                    )}
                  </span>
                  <span className="text-[11px] font-medium tracking-tight">{item.label}</span>
                </button>
              );
            })}
          </div>
        </nav>
      )}

      {/* Overlays */}
      {viewingStoryId && (
        <StoryViewerModal storyId={viewingStoryId} onClose={() => setViewingStoryId(null)} />
      )}
      {newStoryOpen && <NewStoryModal onClose={() => setNewStoryOpen(false)} />}
      <OfflineIndicator />
      <ToastBanner toast={toast} onClose={clearToast} />
    </div>
  );
}

function ToastBanner({
  toast,
  onClose,
}: {
  toast: {message: string; tone: 'info' | 'error' | 'success'} | null;
  onClose: () => void;
}) {
  if (!toast) return null;
  const toneClass =
    toast.tone === 'error'
      ? 'bg-rose-600 text-white'
      : toast.tone === 'success'
        ? 'bg-[#0B1221] text-white border border-[#22D3EE]/40 dark:bg-[#162238]'
        : 'bg-[#0B1221] text-white dark:bg-[#162238]';

  return (
    <div className="fixed left-1/2 top-4 z-50 -translate-x-1/2 px-4">
      <button
        type="button"
        onClick={onClose}
        className={`rounded-xl px-4 py-2.5 text-xs font-semibold shadow-xl ${toneClass}`}
      >
        {toast.message}
      </button>
    </div>
  );
}
