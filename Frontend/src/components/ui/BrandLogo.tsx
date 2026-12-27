export const CONNECTLY_LOGO_URL = '/connectly-logo.png';

export function ConnectlyMark({className = 'h-10 w-10', withFrame = true}: {className?: string; withFrame?: boolean}) {
  if (!withFrame) {
    return (
      <img
        src={CONNECTLY_LOGO_URL}
        alt="Connectly logo"
        draggable={false}
        className={`${className} object-contain select-none`}
      />
    );
  }

  return (
    <div
      className={`${className} relative inline-flex shrink-0 items-center justify-center overflow-hidden rounded-2xl bg-[#0B1433] p-1.5 ring-1 ring-white/10`}
    >
      <img
        src={CONNECTLY_LOGO_URL}
        alt="Connectly logo"
        draggable={false}
        className="h-full w-full object-contain select-none"
      />
    </div>
  );
}

export function BrandLogo({size = 'md', showWordmark = true}: {size?: 'sm' | 'md' | 'lg'; showWordmark?: boolean}) {
  const iconSize = size === 'sm' ? 'h-8 w-8 rounded-lg p-1' : size === 'lg' ? 'h-12 w-12 rounded-2xl p-1.5' : 'h-10 w-10 rounded-xl p-1.5';
  const textSize = size === 'sm' ? 'text-lg' : size === 'lg' ? 'text-2xl' : 'text-xl';

  return (
    <div className="inline-flex items-center gap-2.5 select-none">
      <ConnectlyMark className={iconSize} />
      {showWordmark && (
        <span className={`font-display ${textSize} font-bold tracking-tight whitespace-nowrap shrink-0`}>
          <span className="text-[#0F172A] dark:text-white">Connect</span>
          <span className="text-[#9E5CFF]">ly</span>
        </span>
      )}
    </div>
  );
}
