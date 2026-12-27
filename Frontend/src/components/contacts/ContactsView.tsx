import {useEffect, useState} from 'react';
import {Search} from 'lucide-react';
import {useConnectlyStore} from '../../stores/useConnectlyStore';
import {Avatar} from '../ui/Avatar';

export function ContactsView() {
  const {contacts, loadContacts, startChatWith} = useConnectlyStore();
  const [query, setQuery] = useState('');

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadContacts(query);
    }, 180);
    return () => window.clearTimeout(timer);
  }, [query, loadContacts]);

  return (
    <div className="flex h-full flex-col overflow-y-auto bg-[#F3F6FC] pb-24 dark:bg-[#081124] lg:pb-8">
      <div className="mx-auto w-full max-w-4xl px-4 py-6 pt-safe sm:px-6 lg:py-8">
        <div>
          <h1 className="font-display text-2xl font-bold tracking-tight text-[#0F172A] dark:text-white sm:text-3xl">
            Contacts
          </h1>
          <p className="mt-1 text-sm text-[#52627A] dark:text-[#93A5C0]">
            Search Connectly directory members or any registered user by name, username, or email.
          </p>
        </div>

        <div className="relative mt-5">
          <Search className="pointer-events-none absolute left-4 top-1/2 h-4 w-4 -translate-y-1/2 text-[#7B8BA3]" />
          <input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search by name, @username, or email"
            className="min-h-[48px] w-full rounded-2xl border border-[#D7E1F1] bg-white pl-11 pr-4 text-sm text-[#0F172A] placeholder:text-[#7B8BA3] focus:border-accent focus:outline-none focus:ring-2 focus:ring-[var(--connectly-accent)]/25 dark:border-[#20335C] dark:bg-[#0E1936] dark:text-slate-100"
          />
        </div>

        {contacts.length === 0 ? (
          <div className="mt-8 rounded-2xl border border-[#D7E1F1] bg-white p-10 text-center dark:border-[#20335C] dark:bg-[#0E1936]">
            <p className="font-display text-sm font-semibold text-[#0F172A] dark:text-white">
              No matching people found
            </p>
            <p className="mt-1 text-xs text-[#52627A] dark:text-[#93A5C0]">
              Try a different username or invite a friend to register on Connectly.
            </p>
          </div>
        ) : (
          <div className="mt-6 grid grid-cols-1 gap-3 sm:grid-cols-2">
            {contacts.map((person) => (
              <div
                key={person.id}
                className="flex items-center justify-between gap-3 rounded-2xl border border-[#D7E1F1] bg-white p-4 dark:border-[#20335C] dark:bg-[#0E1936]"
              >
                <div className="flex min-w-0 items-center gap-3">
                  <Avatar name={person.displayName} src={person.avatarUrl} size="md" online={person.online} />
                  <div className="min-w-0">
                    <p className="truncate font-display text-sm font-semibold text-[#0F172A] dark:text-white">
                      {person.displayName}
                    </p>
                    <p className="truncate text-xs text-[#52627A] dark:text-[#93A5C0]">
                      @{person.username}
                      {person.online ? ' · Online' : ''}
                    </p>
                    {person.about && (
                      <p className="mt-0.5 truncate text-xs text-[#52627A] dark:text-[#93A5C0]">
                        {person.about}
                      </p>
                    )}
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => void startChatWith(person.id)}
                  className="inline-flex min-h-[40px] items-center rounded-xl bg-accent-soft px-3.5 text-xs font-semibold text-accent transition-colors hover:bg-accent hover:text-white whitespace-nowrap shrink-0"
                >
                  Chat
                </button>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
