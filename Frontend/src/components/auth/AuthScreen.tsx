import {useState} from 'react';
import {ArrowLeft, ArrowRight, AtSign, Check, CheckCircle2, Eye, EyeOff, Lock, Mail, User} from 'lucide-react';
import {api, ApiError} from '../../services/api';
import {useConnectlyStore} from '../../stores/useConnectlyStore';
import {ConnectlyMark} from '../ui/BrandLogo';

type AuthMode = 'login' | 'register' | 'verify-otp' | 'forgot' | 'reset';

export function AuthScreen() {
  const {setAuthenticated, showToast} = useConnectlyStore();
  const [mode, setMode] = useState<AuthMode>('login');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [showPassword, setShowPassword] = useState(false);
  const [rememberMe, setRememberMe] = useState(true);

  // Fields
  const [displayName, setDisplayName] = useState('');
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [otpCode, setOtpCode] = useState('');
  const [previewOtp, setPreviewOtp] = useState<string | null>(null);
  const [newPassword, setNewPassword] = useState('');
  const [requires2FA, setRequires2FA] = useState(false);
  const [totpCode, setTotpCode] = useState('');
  const [backupCode, setBackupCode] = useState('');

  const resetMessages = () => {
    setError(null);
    setInfo(null);
  };

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    resetMessages();
    setBusy(true);
    try {
      const res = await api.login({
        email,
        password,
        rememberMe,
        ...(requires2FA && totpCode ? {totpCode} : {}),
        ...(requires2FA && backupCode ? {backupCode} : {}),
      });
      await setAuthenticated(res.user, res.token);
      showToast(`Signed in as ${res.user.displayName}`, 'success');
    } catch (err) {
      if (err instanceof ApiError && err.data.requiresTwoFactor) {
        setRequires2FA(true);
      }
      if (err instanceof ApiError && err.data.requiresEmailVerification) {
        const preview = typeof err.data.previewOtpCode === 'string' ? err.data.previewOtpCode : null;
        setPreviewOtp(preview);
        if (preview) setOtpCode(preview);
        setInfo('Verify your email with the 6-digit code to finish signing in.');
        setMode('verify-otp');
        setError(null);
        return;
      }
      setError(err instanceof Error ? err.message : 'Unable to sign in');
    } finally {
      setBusy(false);
    }
  };

  const handleRegister = async (e: React.FormEvent) => {
    e.preventDefault();
    resetMessages();
    setBusy(true);
    try {
      const res = await api.register({displayName, username, email, password});
      setPreviewOtp(res.previewOtpCode || null);
      setOtpCode(res.previewOtpCode || '');
      setInfo(
        res.emailDeliveryMode === 'PREVIEW'
          ? 'Preview verification code generated below because no SMTP server is connected.'
          : 'We sent a 6-digit verification code to your email.',
      );
      setMode('verify-otp');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Registration failed');
    } finally {
      setBusy(false);
    }
  };

  const handleVerifyOtp = async (e: React.FormEvent) => {
    e.preventDefault();
    resetMessages();
    setBusy(true);
    try {
      const res = await api.verifyOtp(email, otpCode);
      if (res.token) {
        await setAuthenticated(res.user, res.token);
        showToast('Email verified. Welcome to Connectly!', 'success');
      } else {
        setInfo('Email verified. Please sign in to continue.');
        setMode('login');
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Verification failed');
    } finally {
      setBusy(false);
    }
  };

  const handleResendOtp = async () => {
    resetMessages();
    setBusy(true);
    try {
      const res = await api.resendOtp(email);
      setPreviewOtp(res.previewOtpCode || null);
      if (res.previewOtpCode) setOtpCode(res.previewOtpCode);
      setInfo('A fresh 6-digit verification code has been issued.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not resend code');
    } finally {
      setBusy(false);
    }
  };

  const handleForgot = async (e: React.FormEvent) => {
    e.preventDefault();
    resetMessages();
    setBusy(true);
    try {
      const res = await api.forgotPassword(email);
      setPreviewOtp(res.previewOtpCode || null);
      if (res.previewOtpCode) setOtpCode(res.previewOtpCode);
      setInfo('If an account exists for that email, a 6-digit reset code is ready.');
      setMode('reset');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Request failed');
    } finally {
      setBusy(false);
    }
  };

  const handleReset = async (e: React.FormEvent) => {
    e.preventDefault();
    resetMessages();
    setBusy(true);
    try {
      await api.resetPassword(email, otpCode, newPassword);
      setInfo('Password updated. You can now sign in with your new password.');
      setPassword('');
      setNewPassword('');
      setMode('login');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Password reset failed');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="relative flex min-h-[100dvh] w-full flex-col justify-center overflow-hidden bg-gradient-to-b from-[#07112E] via-[#09122B] to-[#0A0E24] px-5 py-8 text-white pt-safe pb-safe sm:px-8">
      {/* Top-left electric blue organic wave */}
      <svg
        aria-hidden="true"
        viewBox="0 0 600 420"
        className="pointer-events-none fixed left-0 top-0 h-56 w-auto opacity-95 sm:h-72 lg:h-[360px]"
        preserveAspectRatio="xMinYMin slice"
      >
        <defs>
          <linearGradient id="tlWave" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor="#14C7FE" />
            <stop offset="55%" stopColor="#1D6BFF" />
            <stop offset="100%" stopColor="#0E2E7A" stopOpacity="0.2" />
          </linearGradient>
        </defs>
        <path
          d="M0,0 L430,0 C395,125 275,205 140,225 C75,235 28,260 0,300 Z"
          fill="url(#tlWave)"
        />
      </svg>

      {/* Top-right orchid violet organic wave */}
      <svg
        aria-hidden="true"
        viewBox="0 0 560 400"
        className="pointer-events-none fixed right-0 top-0 h-52 w-auto opacity-90 sm:h-64 lg:h-[320px]"
        preserveAspectRatio="xMaxYMin slice"
      >
        <defs>
          <linearGradient id="trWave" x1="1" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#9747FF" />
            <stop offset="55%" stopColor="#5D2CE0" stopOpacity="0.78" />
            <stop offset="100%" stopColor="#261A5E" stopOpacity="0" />
          </linearGradient>
        </defs>
        <path
          d="M170,0 L560,0 L560,295 C475,270 390,225 320,165 C255,110 210,55 170,0 Z"
          fill="url(#trWave)"
        />
      </svg>

      {/* Bottom intersecting cyan-blue & orchid-violet waves */}
      <svg
        aria-hidden="true"
        viewBox="0 0 1440 280"
        className="pointer-events-none fixed bottom-0 left-0 right-0 h-32 w-full sm:h-40 lg:h-48"
        preserveAspectRatio="none"
      >
        <defs>
          <linearGradient id="bWaveBlue" x1="0" y1="0" x2="1" y2="0.4">
            <stop offset="0%" stopColor="#08A6FF" />
            <stop offset="45%" stopColor="#2962FF" />
            <stop offset="100%" stopColor="#512DA8" stopOpacity="0.85" />
          </linearGradient>
          <linearGradient id="bWaveViolet" x1="0" y1="1" x2="1" y2="0">
            <stop offset="0%" stopColor="#2638A6" stopOpacity="0.65" />
            <stop offset="58%" stopColor="#7C3AED" stopOpacity="0.9" />
            <stop offset="100%" stopColor="#B44CFF" />
          </linearGradient>
        </defs>
        <path
          d="M0,120 C240,65 520,165 820,210 C1080,248 1280,195 1440,140 L1440,280 L0,280 Z"
          fill="url(#bWaveBlue)"
        />
        <path
          d="M0,255 C260,275 560,235 840,175 C1090,122 1285,80 1440,65 L1440,280 L0,280 Z"
          fill="url(#bWaveViolet)"
        />
      </svg>

      {/* Subtle ambient glow behind center */}
      <div
        aria-hidden="true"
        className="pointer-events-none fixed left-1/2 top-1/3 h-72 w-72 -translate-x-1/2 -translate-y-1/2 rounded-full bg-[#347AFA]/18 blur-3xl"
      />

      {/* Main Centered Auth Column */}
      <div className="relative z-10 mx-auto flex w-full max-w-[390px] flex-col items-center pb-14 pt-6 sm:pb-20">
        {/* Crisp Glowing Connectly Mark */}
        <div className="mb-4 flex h-24 w-24 items-center justify-center sm:h-28 sm:w-28">
          <ConnectlyMark
            withFrame={false}
            className="h-full w-full drop-shadow-[0_0_28px_rgba(52,122,250,0.45)]"
          />
        </div>

        {/* Two-tone Wordmark matching reference */}
        <h1 className="font-display text-[2.45rem] font-bold leading-none tracking-tight sm:text-[2.75rem]">
          <span className="text-white">Connect</span>
          <span className="text-[#9E5CFF]">ly</span>
        </h1>

        {/* Tagline */}
        <p className="mt-2.5 text-sm font-medium tracking-wide text-slate-200/90">
          Chat<span className="mx-2 text-[#64748B]">•</span>Connect<span className="mx-2 text-[#64748B]">•</span>Belong
        </p>

        {/* Gradient accent bar */}
        <div
          aria-hidden="true"
          className="mt-4 h-[3.5px] w-16 rounded-full"
          style={{backgroundImage: 'linear-gradient(90deg, #14C7FE 0%, #347AFA 50%, #A855F7 100%)'}}
        />

        {/* Form Content */}
        <div className="mt-8 w-full">
          {error && (
            <div
              role="alert"
              className="mb-4 rounded-2xl border border-rose-400/35 bg-rose-500/15 px-4 py-2.5 text-xs font-medium text-rose-200 backdrop-blur-md"
            >
              {error}
            </div>
          )}

          {info && (
            <div className="mb-4 flex items-start gap-2 rounded-2xl border border-[#14C7FE]/35 bg-[#14C7FE]/10 px-4 py-2.5 text-xs font-medium text-cyan-100 backdrop-blur-md">
              <CheckCircle2 className="mt-0.5 h-3.5 w-3.5 shrink-0 text-[#14C7FE]" />
              <span>{info}</span>
            </div>
          )}

          {mode === 'login' && (
            <form onSubmit={handleLogin} className="space-y-4">
              <DarkInput
                icon={<Mail className="h-5 w-5" />}
                type="email"
                required
                autoComplete="email"
                value={email}
                onChange={setEmail}
                placeholder="Email address"
                ariaLabel="Email address"
              />

              <DarkInput
                icon={<Lock className="h-5 w-5" />}
                type={showPassword ? 'text' : 'password'}
                required
                autoComplete="current-password"
                value={password}
                onChange={setPassword}
                placeholder="Password"
                ariaLabel="Password"
                rightSlot={
                  <button
                    type="button"
                    onClick={() => setShowPassword((v) => !v)}
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    className="flex h-9 w-9 items-center justify-center rounded-lg text-slate-300 transition-colors hover:text-white"
                  >
                    {showPassword ? <Eye className="h-5 w-5" /> : <EyeOff className="h-5 w-5" />}
                  </button>
                }
              />

              {requires2FA && (
                <div className="space-y-3 rounded-2xl border border-[#4E69A8]/50 bg-[#142040]/80 p-4 backdrop-blur-md">
                  <p className="text-xs font-semibold text-white">Two-factor verification required</p>
                  <input
                    inputMode="numeric"
                    maxLength={6}
                    value={totpCode}
                    onChange={(e) => setTotpCode(e.target.value.replace(/\D/g, ''))}
                    placeholder="6-digit authenticator code"
                    className="font-mono-tech min-h-[44px] w-full rounded-xl border border-[#4E69A8]/50 bg-[#0D1631]/90 px-3.5 text-sm tracking-widest text-white placeholder:text-slate-400 focus:border-[#14C7FE] focus:outline-none"
                  />
                  <input
                    value={backupCode}
                    onChange={(e) => setBackupCode(e.target.value.toUpperCase())}
                    placeholder="Or recovery backup code (ABCD-1234)"
                    className="font-mono-tech min-h-[44px] w-full rounded-xl border border-[#4E69A8]/50 bg-[#0D1631]/90 px-3.5 text-sm text-white placeholder:text-slate-400 focus:border-[#14C7FE] focus:outline-none"
                  />
                </div>
              )}

              <div className="flex items-center justify-between pt-0.5 text-sm">
                <button
                  type="button"
                  role="checkbox"
                  aria-checked={rememberMe}
                  onClick={() => setRememberMe((v) => !v)}
                  className="inline-flex items-center gap-2.5 text-slate-100 transition-colors hover:text-white"
                >
                  <span
                    className={`flex h-5 w-5 items-center justify-center rounded-md border transition-colors ${
                      rememberMe
                        ? 'border-[#2563EB] bg-[#2563EB] text-white'
                        : 'border-[#566C9C] bg-[#142040]/70'
                    }`}
                  >
                    {rememberMe && <Check className="h-3.5 w-3.5 stroke-[3]" />}
                  </span>
                  <span className="font-medium">Remember me</span>
                </button>

                <button
                  type="button"
                  onClick={() => {
                    setMode('forgot');
                    resetMessages();
                  }}
                  className="font-medium text-[#A864FF] transition-colors hover:text-[#C79BFF]"
                >
                  Forgot password?
                </button>
              </div>

              <button
                type="submit"
                disabled={busy}
                className="mt-2 flex min-h-[54px] w-full items-center justify-center gap-2 rounded-full px-6 text-base font-semibold text-white shadow-[0_10px_28px_rgba(52,122,250,0.35)] transition-all hover:brightness-110 active:scale-[0.99] disabled:opacity-60"
                style={{
                  backgroundImage: 'linear-gradient(90deg, #16C8FE 0%, #3F7CFF 48%, #B252FF 100%)',
                }}
              >
                <span>{busy ? 'Signing In…' : 'Sign In'}</span>
                <ArrowRight className="h-4.5 w-4.5" />
              </button>

              <p className="pt-2 text-center text-sm text-slate-200/90">
                Don&apos;t have an account?{' '}
                <button
                  type="button"
                  onClick={() => {
                    setMode('register');
                    setRequires2FA(false);
                    resetMessages();
                  }}
                  className="font-semibold text-[#14C7FE] transition-colors hover:text-[#6EE2FF]"
                >
                  Create account
                </button>
              </p>
            </form>
          )}

          {mode === 'register' && (
            <form onSubmit={handleRegister} className="space-y-3.5">
              <DarkInput
                icon={<User className="h-5 w-5" />}
                required
                value={displayName}
                onChange={setDisplayName}
                placeholder="Display name"
                ariaLabel="Display name"
              />
              <DarkInput
                icon={<AtSign className="h-5 w-5" />}
                required
                value={username}
                onChange={(val) => setUsername(val.toLowerCase().replace(/[^a-z0-9_.]/g, ''))}
                placeholder="Username (e.g. maya.design)"
                ariaLabel="Username"
              />
              <DarkInput
                icon={<Mail className="h-5 w-5" />}
                type="email"
                required
                autoComplete="email"
                value={email}
                onChange={setEmail}
                placeholder="Email address"
                ariaLabel="Email address"
              />
              <DarkInput
                icon={<Lock className="h-5 w-5" />}
                type={showPassword ? 'text' : 'password'}
                required
                autoComplete="new-password"
                value={password}
                onChange={setPassword}
                placeholder="Password (8+ chars, letter & number)"
                ariaLabel="Password"
                rightSlot={
                  <button
                    type="button"
                    onClick={() => setShowPassword((v) => !v)}
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    className="flex h-9 w-9 items-center justify-center rounded-lg text-slate-300 transition-colors hover:text-white"
                  >
                    {showPassword ? <Eye className="h-5 w-5" /> : <EyeOff className="h-5 w-5" />}
                  </button>
                }
              />

              <button
                type="submit"
                disabled={busy}
                className="mt-2 flex min-h-[54px] w-full items-center justify-center gap-2 rounded-full px-6 text-base font-semibold text-white shadow-[0_10px_28px_rgba(52,122,250,0.35)] transition-all hover:brightness-110 active:scale-[0.99] disabled:opacity-60"
                style={{
                  backgroundImage: 'linear-gradient(90deg, #16C8FE 0%, #3F7CFF 48%, #B252FF 100%)',
                }}
              >
                <span>{busy ? 'Creating Account…' : 'Create Account'}</span>
                <ArrowRight className="h-4.5 w-4.5" />
              </button>

              <p className="pt-2 text-center text-sm text-slate-200/90">
                Already have an account?{' '}
                <button
                  type="button"
                  onClick={() => {
                    setMode('login');
                    resetMessages();
                  }}
                  className="font-semibold text-[#14C7FE] transition-colors hover:text-[#6EE2FF]"
                >
                  Sign in
                </button>
              </p>
            </form>
          )}

          {mode === 'verify-otp' && (
            <form onSubmit={handleVerifyOtp} className="space-y-4">
              <p className="text-center text-sm text-slate-200">
                Enter the 6-digit verification code for{' '}
                <span className="font-semibold text-white">{email}</span>
              </p>

              {previewOtp && (
                <div className="rounded-2xl border border-[#14C7FE]/40 bg-[#14C7FE]/10 px-4 py-3 text-center text-sm text-cyan-100">
                  Preview code:{' '}
                  <span className="font-mono-tech font-bold tracking-widest text-[#14C7FE]">{previewOtp}</span>
                </div>
              )}

              <input
                required
                inputMode="numeric"
                maxLength={6}
                value={otpCode}
                onChange={(e) => setOtpCode(e.target.value.replace(/\D/g, ''))}
                placeholder="000000"
                className="font-mono-tech min-h-[54px] w-full rounded-2xl border border-[#4E69A8]/60 bg-[#182546]/80 px-4 text-center text-xl tracking-[0.4em] text-white placeholder:text-slate-400 backdrop-blur-md focus:border-[#14C7FE] focus:outline-none"
              />

              <button
                type="submit"
                disabled={busy}
                className="flex min-h-[54px] w-full items-center justify-center gap-2 rounded-full px-6 text-base font-semibold text-white shadow-[0_10px_28px_rgba(52,122,250,0.35)] transition-all hover:brightness-110 disabled:opacity-60"
                style={{
                  backgroundImage: 'linear-gradient(90deg, #16C8FE 0%, #3F7CFF 48%, #B252FF 100%)',
                }}
              >
                {busy ? 'Verifying…' : 'Verify & Continue'}
              </button>

              <div className="flex items-center justify-between text-xs font-medium">
                <button
                  type="button"
                  onClick={handleResendOtp}
                  disabled={busy}
                  className="text-[#14C7FE] hover:underline"
                >
                  Resend code
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setMode('login');
                    resetMessages();
                  }}
                  className="text-slate-300 hover:text-white"
                >
                  Back to Sign In
                </button>
              </div>
            </form>
          )}

          {mode === 'forgot' && (
            <form onSubmit={handleForgot} className="space-y-4">
              <button
                type="button"
                onClick={() => {
                  setMode('login');
                  resetMessages();
                }}
                className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-300 hover:text-white"
              >
                <ArrowLeft className="h-3.5 w-3.5" />
                Back to Sign In
              </button>

              <p className="text-sm text-slate-200">
                Enter your account email and we&apos;ll issue a 6-digit password reset code.
              </p>

              <DarkInput
                icon={<Mail className="h-5 w-5" />}
                type="email"
                required
                value={email}
                onChange={setEmail}
                placeholder="Email address"
                ariaLabel="Email address"
              />

              <button
                type="submit"
                disabled={busy}
                className="flex min-h-[54px] w-full items-center justify-center rounded-full px-6 text-base font-semibold text-white shadow-[0_10px_28px_rgba(52,122,250,0.35)] transition-all hover:brightness-110 disabled:opacity-60"
                style={{
                  backgroundImage: 'linear-gradient(90deg, #16C8FE 0%, #3F7CFF 48%, #B252FF 100%)',
                }}
              >
                {busy ? 'Sending…' : 'Send Reset Code'}
              </button>
            </form>
          )}

          {mode === 'reset' && (
            <form onSubmit={handleReset} className="space-y-4">
              {previewOtp && (
                <div className="rounded-2xl border border-[#14C7FE]/40 bg-[#14C7FE]/10 px-4 py-3 text-center text-sm text-cyan-100">
                  Preview code:{' '}
                  <span className="font-mono-tech font-bold tracking-widest text-[#14C7FE]">{previewOtp}</span>
                </div>
              )}
              <input
                required
                inputMode="numeric"
                maxLength={6}
                value={otpCode}
                onChange={(e) => setOtpCode(e.target.value.replace(/\D/g, ''))}
                placeholder="6-digit reset code"
                className="font-mono-tech min-h-[52px] w-full rounded-2xl border border-[#4E69A8]/60 bg-[#182546]/80 px-4 text-center text-lg tracking-widest text-white placeholder:text-slate-400 focus:border-[#14C7FE] focus:outline-none"
              />
              <DarkInput
                icon={<Lock className="h-5 w-5" />}
                type="password"
                required
                value={newPassword}
                onChange={setNewPassword}
                placeholder="New password"
                ariaLabel="New password"
              />
              <button
                type="submit"
                disabled={busy}
                className="flex min-h-[54px] w-full items-center justify-center rounded-full px-6 text-base font-semibold text-white shadow-[0_10px_28px_rgba(52,122,250,0.35)] transition-all hover:brightness-110 disabled:opacity-60"
                style={{
                  backgroundImage: 'linear-gradient(90deg, #16C8FE 0%, #3F7CFF 48%, #B252FF 100%)',
                }}
              >
                {busy ? 'Updating…' : 'Update Password'}
              </button>
            </form>
          )}
        </div>
      </div>
    </div>
  );
}

function DarkInput({
  icon,
  type = 'text',
  required,
  autoComplete,
  value,
  onChange,
  placeholder,
  ariaLabel,
  rightSlot,
}: {
  icon: React.ReactNode;
  type?: string;
  required?: boolean;
  autoComplete?: string;
  value: string;
  onChange: (value: string) => void;
  placeholder: string;
  ariaLabel: string;
  rightSlot?: React.ReactNode;
}) {
  return (
    <div className="flex min-h-[54px] items-center gap-3 rounded-2xl border border-[#4C6291]/60 bg-[#182342]/75 px-4 backdrop-blur-md transition-colors focus-within:border-[#14C7FE]/80 focus-within:bg-[#1C2A4F]/85">
      <span className="shrink-0 text-slate-200">{icon}</span>
      <input
        type={type}
        required={required}
        autoComplete={autoComplete}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        placeholder={placeholder}
        aria-label={ariaLabel}
        className="w-full min-w-0 bg-transparent text-[15px] text-white placeholder:text-slate-400/90 focus:outline-none"
      />
      {rightSlot && <span className="shrink-0">{rightSlot}</span>}
    </div>
  );
}
