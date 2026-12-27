import {useState} from 'react';

interface AvatarProps {
  name: string;
  src?: string | null;
  size?: 'xs' | 'sm' | 'md' | 'lg' | 'xl';
  online?: boolean;
  storyRing?: boolean;
  className?: string;
}

const SIZE_MAP = {
  xs: 'h-7 w-7 text-[11px]',
  sm: 'h-9 w-9 text-xs',
  md: 'h-11 w-11 text-sm',
  lg: 'h-14 w-14 text-base',
  xl: 'h-20 w-20 text-xl',
};

const GRADIENT_POOL = [
  'from-[#14C7FE] to-[#347AFA]',
  'from-[#347AFA] to-[#9769FA]',
  'from-[#0EA5E9] to-[#6269FC]',
  'from-[#6269FC] to-[#C778FD]',
];

function initialsFrom(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return 'C';
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase();
}

function hashIndex(name: string): number {
  let sum = 0;
  for (let i = 0; i < name.length; i++) sum += name.charCodeAt(i);
  return sum % GRADIENT_POOL.length;
}

export function Avatar({name, src, size = 'md', online, storyRing, className = ''}: AvatarProps) {
  const [broken, setBroken] = useState(false);
  const showImage = Boolean(src) && !broken;
  const gradient = GRADIENT_POOL[hashIndex(name)];

  const avatarEl = (
    <div className={`relative inline-flex shrink-0 ${className}`}>
      {showImage ? (
        <img
          src={src || ''}
          alt={name}
          referrerPolicy="no-referrer"
          onError={() => setBroken(true)}
          className={`${SIZE_MAP[size]} rounded-full object-cover ring-1 ring-slate-200 dark:ring-slate-700/80`}
        />
      ) : (
        <div
          aria-label={name}
          className={`${SIZE_MAP[size]} flex items-center justify-center rounded-full bg-gradient-to-br ${gradient} font-display font-semibold text-white`}
        >
          {initialsFrom(name)}
        </div>
      )}
      {online && (
        <span
          aria-label="Online"
          title="Online"
          className="absolute bottom-0 right-0 h-3 w-3 rounded-full border-2 border-white bg-[#14C7FE] dark:border-[#0E1936]"
        />
      )}
    </div>
  );

  if (!storyRing) return avatarEl;

  return (
    <div className="bg-brand-gradient inline-flex rounded-full p-[2.5px]">
      <div className="rounded-full bg-white p-[2px] dark:bg-[#0E1936]">{avatarEl}</div>
    </div>
  );
}
