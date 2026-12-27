import {useEffect, useRef, useState} from 'react';
import {Camera, LogOut} from 'lucide-react';
import {formatDistanceToNow} from 'date-fns';
import type {PrivacyVisibility} from '../../shared/types';
import {api} from '../../services/api';
import {getOrCreateLocalKeyInfo, rotateLocalKeyInfo, type LocalDeviceKeyInfo} from '../../services/crypto';
import {useConnectlyStore, type SettingsTab} from '../../stores/useConnectlyStore';
import {Avatar} from '../ui/Avatar';
import {PWAInstallButton} from '../ui/PWAInstallButton';
import {ThemeColorPanel} from './ThemeColorPicker';

export function SettingsView() {
  const {
    user,
    settingsTab,
    setSettingsTab,
    securityOverview,
    updateCurrentUser,
    loadSecurity,
    logout,
    showToast,
  } = useConnectlyStore();

  // Profile form state
  const [displayName, setDisplayName] = useState(user?.displayName || '');
  const [username, setUsername] = useState(user?.username || '');
  const [about, setAbout] = useState(user?.about || '');
  const [savingProfile, setSavingProfile] = useState(false);
  const avatarInputRef = useRef<HTMLInputElement | null>(null);

  // 2FA setup state
  const [setupSecret, setSetupSecret] = useState<string | null>(null);
  const [setupUri, setSetupUri] = useState<string | null>(null);
  const [verifyTotpCode, setVerifyTotpCode] = useState('');
  const [backupCodes, setBackupCodes] = useState<string[] | null>(null);
  const [disablePassword, setDisablePassword] = useState('');

  // Local device key info
  const [keyInfo, setKeyInfo] = useState<LocalDeviceKeyInfo | null>(null);

  // Delete confirmation
  const [confirmDelete, setConfirmDelete] = useState(false);

  // Admin access control state
  const [newAuthorizedEmail, setNewAuthorizedEmail] = useState('');
  const [accessBusy, setAccessBusy] = useState(false);

  useEffect(() => {
    setDisplayName(user?.displayName || '');
    setUsername(user?.username || '');
    setAbout(user?.about || '');
  }, [user]);

  useEffect(() => {
    if (settingsTab === 'security') {
      void getOrCreateLocalKeyInfo().then(setKeyInfo).catch(() => undefined);
    }
  }, [settingsTab]);

  if (!user) return null;

  const tabs: Array<{id: SettingsTab; label: string}> = [
    {id: 'profile', label: 'Profile'},
    {id: 'appearance', label: 'Theme'},
    {id: 'privacy', label: 'Privacy'},
    {id: 'security', label: 'Security'},
    {id: 'install', label: 'Mobile & App'},
  ];

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingProfile(true);
    try {
      const {user: updated} = await api.updateProfile({displayName, username, about});
      updateCurrentUser(updated);
      showToast('Profile saved', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not update profile', 'error');
    } finally {
      setSavingProfile(false);
    }
  };

  const handleAvatarUpload = async (file: File | undefined) => {
    if (!file) return;
    try {
      const {attachment} = await api.uploadFile(file);
      if (attachment.kind !== 'IMAGE') {
        showToast('Choose an image file', 'error');
        return;
      }
      const {user: updated} = await api.updateProfile({avatarUrl: attachment.url});
      updateCurrentUser(updated);
      showToast('Profile photo updated', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Upload failed', 'error');
    }
  };

  const handlePrivacyChange = async (patch: Record<string, PrivacyVisibility | boolean>) => {
    try {
      const {user: updated} = await api.updatePrivacy(patch);
      updateCurrentUser(updated);
      showToast('Privacy setting updated', 'success');
    } catch {
      showToast('Could not update privacy setting', 'error');
    }
  };

  const handleStart2FA = async () => {
    try {
      const res = await api.setup2FA();
      setSetupSecret(res.secret);
      setSetupUri(res.otpauthUri);
      setBackupCodes(null);
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not start 2FA setup', 'error');
    }
  };

  const handleEnable2FA = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const res = await api.enable2FA(verifyTotpCode);
      setBackupCodes(res.backupCodes);
      setSetupSecret(null);
      setVerifyTotpCode('');
      updateCurrentUser({...user, twoFactorEnabled: true});
      await loadSecurity();
      showToast('Two-factor authentication enabled', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Verification failed', 'error');
    }
  };

  const handleDisable2FA = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.disable2FA(disablePassword);
      setDisablePassword('');
      updateCurrentUser({...user, twoFactorEnabled: false});
      await loadSecurity();
      showToast('Two-factor authentication disabled', 'info');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not disable 2FA', 'error');
    }
  };

  const handleRevokeSession = async (sessionId: string) => {
    try {
      const res = await api.revokeSession(sessionId);
      if (res.currentRevoked) {
        await logout();
      } else {
        await loadSecurity();
        showToast('Device session signed out', 'info');
      }
    } catch {
      showToast('Could not revoke session', 'error');
    }
  };

  const handleRevokeOthers = async () => {
    try {
      const {revokedCount} = await api.revokeOtherSessions();
      await loadSecurity();
      showToast(`Signed out ${revokedCount} other session${revokedCount === 1 ? '' : 's'}`, 'success');
    } catch {
      showToast('Could not sign out other sessions', 'error');
    }
  };

  const handleDeleteAccount = async () => {
    try {
      await api.deleteAccount();
      await logout();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not delete account', 'error');
    }
  };

  const handleToggleInviteOnly = async (next: boolean) => {
    setAccessBusy(true);
    try {
      await api.updateAccessControl(next);
      await loadSecurity();
      showToast(
        next ? 'Restricted access enabled: authorized emails only' : 'Open registration re-enabled',
        'success',
      );
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not update access rule', 'error');
    } finally {
      setAccessBusy(false);
    }
  };

  const handleAddAuthorizedEmail = async (e: React.FormEvent) => {
    e.preventDefault();
    const cleaned = newAuthorizedEmail.trim().toLowerCase();
    if (!cleaned) return;
    setAccessBusy(true);
    try {
      await api.addAuthorizedEmail(cleaned);
      setNewAuthorizedEmail('');
      await loadSecurity();
      showToast(`Authorized ${cleaned}`, 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not add email', 'error');
    } finally {
      setAccessBusy(false);
    }
  };

  const handleRemoveAuthorizedEmail = async (targetEmail: string) => {
    setAccessBusy(true);
    try {
      await api.removeAuthorizedEmail(targetEmail);
      await loadSecurity();
      showToast(`Removed ${targetEmail} from authorized list`, 'info');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Could not remove email', 'error');
    } finally {
      setAccessBusy(false);
    }
  };

  return (
    <div className="flex h-full flex-col overflow-y-auto bg-[#F4F6FB] pb-24 dark:bg-[#080E1A] lg:pb-8">
      <div className="mx-auto w-full max-w-4xl px-4 py-6 pt-safe sm:px-6 lg:py-8">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h1 className="font-display text-2xl font-bold tracking-tight text-[#0F172A] dark:text-white sm:text-3xl">
              Settings
            </h1>
            <p className="mt-1 text-sm text-[#52627A] dark:text-[#93A5C0]">
              {user.email} · {user.emailVerified ? 'Email verified' : 'Verification pending'}
            </p>
          </div>
          <button
            type="button"
            onClick={() => void logout()}
            className="inline-flex min-h-[40px] items-center gap-2 rounded-xl border border-[#D7E1F1] bg-white px-3.5 text-xs font-semibold text-rose-600 hover:bg-rose-50 dark:border-[#20335C] dark:bg-[#0E1936] dark:text-rose-400 dark:hover:bg-rose-500/10 whitespace-nowrap shrink-0"
          >
            <LogOut className="h-4 w-4" />
            Sign out
          </button>
        </div>

        {/* Sub-navigation tabs */}
        <div className="mt-6 flex items-center gap-1 overflow-x-auto rounded-xl bg-[#ECF0F7] p-1 dark:bg-[#111A2E]">
          {tabs.map((tab) => (
            <button
              key={tab.id}
              type="button"
              onClick={() => setSettingsTab(tab.id)}
              className={`inline-flex min-h-[40px] flex-1 items-center justify-center rounded-lg px-3 text-xs font-semibold transition-colors whitespace-nowrap shrink-0 sm:text-sm ${
                settingsTab === tab.id
                  ? 'bg-white text-[#0F172A] shadow-sm dark:bg-[#1C2A45] dark:text-white'
                  : 'text-[#52627A] hover:text-[#0F172A] dark:text-[#93A5C0] dark:hover:text-white'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="mt-6 space-y-6">
          {settingsTab === 'appearance' && <ThemeColorPanel />}

          {settingsTab === 'profile' && (
            <form
              onSubmit={(e) => void handleSaveProfile(e)}
              className="rounded-2xl border border-[#D7E1F1] bg-white p-6 dark:border-[#20335C] dark:bg-[#0E1936]"
            >
              <div className="flex flex-col items-start gap-5 border-b border-[#D7E1F1] pb-6 dark:border-[#20335C] sm:flex-row sm:items-center">
                <div className="relative">
                  <Avatar name={user.displayName} src={user.avatarUrl} size="xl" />
                  <input
                    ref={avatarInputRef}
                    type="file"
                    accept="image/png,image/jpeg,image/webp,image/gif"
                    className="hidden"
                    onChange={(e) => {
                      void handleAvatarUpload(e.target.files?.[0]);
                      e.target.value = '';
                    }}
                  />
                  <button
                    type="button"
                    onClick={() => avatarInputRef.current?.click()}
                    aria-label="Change profile picture"
                    className="absolute bottom-0 right-0 flex h-8 w-8 items-center justify-center rounded-full border-2 border-white bg-accent text-white hover:bg-accent-hover dark:border-[#0E1936]"
                  >
                    <Camera className="h-3.5 w-3.5" />
                  </button>
                </div>
                <div>
                  <h2 className="font-display text-lg font-bold text-[#0F172A] dark:text-white">
                    {user.displayName}
                  </h2>
                  <p className="text-sm text-[#52627A] dark:text-[#93A5C0]">@{user.username}</p>
                </div>
              </div>

              <div className="mt-6 grid grid-cols-1 gap-4 sm:grid-cols-2">
                <div className="space-y-1.5">
                  <label htmlFor="prof-name" className="text-xs font-semibold text-[#0F172A] dark:text-slate-200">
                    Display name
                  </label>
                  <input
                    id="prof-name"
                    value={displayName}
                    onChange={(e) => setDisplayName(e.target.value)}
                    className={inputClass}
                  />
                </div>
                <div className="space-y-1.5">
                  <label htmlFor="prof-username" className="text-xs font-semibold text-[#0F172A] dark:text-slate-200">
                    Username
                  </label>
                  <input
                    id="prof-username"
                    value={username}
                    onChange={(e) => setUsername(e.target.value.toLowerCase().replace(/[^a-z0-9_.]/g, ''))}
                    className={inputClass}
                  />
                </div>
              </div>

              <div className="mt-4 space-y-1.5">
                <label htmlFor="prof-about" className="text-xs font-semibold text-[#0F172A] dark:text-slate-200">
                  About / Bio
                </label>
                <textarea
                  id="prof-about"
                  rows={3}
                  maxLength={160}
                  value={about}
                  onChange={(e) => setAbout(e.target.value)}
                  className="w-full rounded-xl border border-[#D7E1F1] bg-[#F8FAFC] p-3 text-sm text-[#0F172A] focus:border-accent focus:outline-none dark:border-[#20335C] dark:bg-[#111A2E] dark:text-slate-100"
                />
              </div>

              <div className="mt-5 flex justify-end">
                <button
                  type="submit"
                  disabled={savingProfile}
                  className="min-h-[44px] rounded-xl bg-accent px-5 text-sm font-semibold text-white transition-colors hover:bg-accent-hover disabled:opacity-50"
                >
                  {savingProfile ? 'Saving…' : 'Save profile'}
                </button>
              </div>
            </form>
          )}

          {settingsTab === 'privacy' && (
            <div className="space-y-5">
              <div className="rounded-2xl border border-[#D7E1F1] bg-white p-6 dark:border-[#20335C] dark:bg-[#0E1936]">
                <h2 className="font-display text-base font-bold text-[#0F172A] dark:text-white">
                  Visibility controls
                </h2>
                <div className="mt-4 divide-y divide-[#DCE3EF] dark:divide-[#20304C]">
                  <PrivacyRow
                    label="Last seen status"
                    value={user.privacy.lastSeenVisibility}
                    onChange={(v) => void handlePrivacyChange({lastSeenVisibility: v})}
                  />
                  <PrivacyRow
                    label="Profile photo"
                    value={user.privacy.profilePhotoVisibility}
                    onChange={(v) => void handlePrivacyChange({profilePhotoVisibility: v})}
                  />
                  <PrivacyRow
                    label="About / Bio"
                    value={user.privacy.aboutVisibility}
                    onChange={(v) => void handlePrivacyChange({aboutVisibility: v})}
                  />
                  <PrivacyRow
                    label="Story audience"
                    value={user.privacy.storyVisibility}
                    onChange={(v) => void handlePrivacyChange({storyVisibility: v})}
                  />
                </div>

                <div className="mt-4 space-y-3 border-t border-[#D7E1F1] pt-4 dark:border-[#20335C]">
                  <ToggleRow
                    label="Read receipts"
                    description="Let contacts know when you have read their messages."
                    checked={user.privacy.readReceiptsEnabled}
                    onToggle={(next) => void handlePrivacyChange({readReceiptsEnabled: next})}
                  />
                  <ToggleRow
                    label="Login alerts"
                    description="Record an alert whenever your account signs in on a new device."
                    checked={user.privacy.loginAlertsEnabled}
                    onToggle={(next) => void handlePrivacyChange({loginAlertsEnabled: next})}
                  />
                </div>
              </div>

              <div className="rounded-2xl border border-rose-500/30 bg-white p-6 dark:bg-[#0E1936]">
                <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
                  <div>
                    <h3 className="font-display text-base font-bold text-rose-600 dark:text-rose-400">
                      Delete account
                    </h3>
                    <p className="mt-1 text-sm text-[#52627A] dark:text-[#93A5C0]">
                      Permanently removes your profile, conversations, stories, and active sessions.
                    </p>
                  </div>
                  {!confirmDelete ? (
                    <button
                      type="button"
                      onClick={() => setConfirmDelete(true)}
                      className="min-h-[42px] rounded-xl border border-rose-500/40 px-4 text-xs font-semibold text-rose-600 hover:bg-rose-50 dark:text-rose-400 dark:hover:bg-rose-500/10 whitespace-nowrap shrink-0"
                    >
                      Delete account
                    </button>
                  ) : (
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => setConfirmDelete(false)}
                        className="min-h-[40px] rounded-xl bg-[#ECF0F7] px-3 text-xs font-semibold text-[#0F172A] dark:bg-[#162238] dark:text-slate-100"
                      >
                        Cancel
                      </button>
                      <button
                        type="button"
                        onClick={() => void handleDeleteAccount()}
                        className="min-h-[40px] rounded-xl bg-rose-600 px-3 text-xs font-semibold text-white hover:bg-rose-700"
                      >
                        Confirm delete
                      </button>
                    </div>
                  )}
                </div>
              </div>
            </div>
          )}

          {settingsTab === 'security' && (
            <div className="space-y-5">
              {/* Authorized Access Control (Workspace Admin) */}
              {(securityOverview?.isAdmin || user.isAdmin) && securityOverview?.accessControl && (
                <div className="rounded-2xl border border-[#D7E1F1] bg-white p-6 dark:border-[#20335C] dark:bg-[#0E1936]">
                  <div className="flex flex-wrap items-start justify-between gap-4">
                    <div>
                      <h2 className="font-display text-base font-bold text-[#0F172A] dark:text-white">
                        Authorized access only
                      </h2>
                      <p className="mt-1 text-sm text-[#52627A] dark:text-[#93A5C0]">
                        {securityOverview.accessControl.envOverrideActive
                          ? `Controlled by server allowlist (${securityOverview.accessControl.envAuthorizedCount} authorized address${securityOverview.accessControl.envAuthorizedCount === 1 ? '' : 'es'}).`
                          : 'When enabled, only your admin account and approved emails can sign in or create accounts.'}
                      </p>
                    </div>
                    <button
                      type="button"
                      role="switch"
                      disabled={accessBusy || securityOverview.accessControl.envOverrideActive}
                      aria-checked={securityOverview.accessControl.inviteOnly}
                      aria-label="Restrict access to authorized people only"
                      onClick={() => void handleToggleInviteOnly(!securityOverview.accessControl!.inviteOnly)}
                      className={`relative inline-flex h-7 w-12 shrink-0 items-center rounded-full transition-colors disabled:opacity-60 ${
                        securityOverview.accessControl.inviteOnly ? 'bg-accent' : 'bg-slate-300 dark:bg-slate-700'
                      }`}
                    >
                      <span
                        className={`inline-block h-5 w-5 transform rounded-full bg-white shadow-sm transition-transform ${
                          securityOverview.accessControl.inviteOnly ? 'translate-x-6' : 'translate-x-1'
                        }`}
                      />
                    </button>
                  </div>

                  {!securityOverview.accessControl.envOverrideActive && (
                    <>
                      <form onSubmit={(e) => void handleAddAuthorizedEmail(e)} className="mt-4 flex flex-col gap-2.5 sm:flex-row">
                        <input
                          type="email"
                          required
                          value={newAuthorizedEmail}
                          onChange={(e) => setNewAuthorizedEmail(e.target.value)}
                          placeholder="Add authorized email (e.g. name@company.com)"
                          className={inputClass}
                        />
                        <button
                          type="submit"
                          disabled={accessBusy}
                          className="min-h-[44px] rounded-xl bg-accent px-5 text-sm font-semibold text-white transition-colors hover:bg-accent-hover disabled:opacity-50 whitespace-nowrap shrink-0"
                        >
                          Authorize
                        </button>
                      </form>

                      <div className="mt-4 divide-y divide-[#DCE3EF] dark:divide-[#20304C]">
                        {securityOverview.accessControl.authorizedEmails.length === 0 ? (
                          <p className="py-2 text-xs text-[#52627A] dark:text-[#93A5C0]">
                            No extra emails added yet. Turning restriction on automatically keeps your admin email authorized.
                          </p>
                        ) : (
                          securityOverview.accessControl.authorizedEmails.map((allowedEmail) => {
                            const isSelf = allowedEmail.toLowerCase() === user.email.toLowerCase();
                            return (
                              <div key={allowedEmail} className="flex items-center justify-between gap-3 py-2.5 text-sm">
                                <span className="truncate font-medium text-[#0F172A] dark:text-slate-100">
                                  {allowedEmail}
                                  {isSelf ? ' · Admin' : ''}
                                </span>
                                {!isSelf && (
                                  <button
                                    type="button"
                                    disabled={accessBusy}
                                    onClick={() => void handleRemoveAuthorizedEmail(allowedEmail)}
                                    className="min-h-[34px] rounded-lg px-2.5 text-xs font-semibold text-rose-600 hover:bg-rose-50 dark:text-rose-400 dark:hover:bg-rose-500/10 whitespace-nowrap shrink-0"
                                  >
                                    Remove
                                  </button>
                                )}
                              </div>
                            );
                          })
                        )}
                      </div>
                    </>
                  )}
                </div>
              )}

              {/* Two-Factor Authentication */}
              <div className="rounded-2xl border border-[#D7E1F1] bg-white p-6 dark:border-[#20335C] dark:bg-[#0E1936]">
                <div className="flex flex-wrap items-start justify-between gap-4">
                  <div>
                    <h2 className="font-display text-base font-bold text-[#0F172A] dark:text-white">
                      Two-factor authentication (TOTP)
                    </h2>
                    <p className="mt-1 text-sm text-[#52627A] dark:text-[#93A5C0]">
                      {user.twoFactorEnabled
                        ? `Enabled · ${securityOverview?.backupCodesRemaining ?? 0} backup codes remaining`
                        : 'Protect sign-ins with an authenticator app and one-time recovery codes.'}
                    </p>
                  </div>
                  {!user.twoFactorEnabled && !setupSecret && (
                    <button
                      type="button"
                      onClick={() => void handleStart2FA()}
                      className="min-h-[42px] rounded-xl bg-accent px-4 text-xs font-semibold text-white hover:bg-accent-hover whitespace-nowrap shrink-0"
                    >
                      Set up 2FA
                    </button>
                  )}
                </div>

                {setupSecret && (
                  <form onSubmit={(e) => void handleEnable2FA(e)} className="mt-5 space-y-4 border-t border-[#D7E1F1] pt-5 dark:border-[#20335C]">
                    <p className="text-sm text-[#52627A] dark:text-[#93A5C0]">
                      Add this secret key to your authenticator app (Google Authenticator, 1Password, or Authy), then confirm with the 6-digit code.
                    </p>
                    <div className="rounded-xl bg-[#ECF0F7] p-3 font-mono-tech text-sm font-semibold tracking-wider text-[#0F172A] dark:bg-[#162238] dark:text-[#22D3EE]">
                      {setupSecret}
                    </div>
                    {setupUri && (
                      <p className="break-all font-mono-tech text-[11px] text-[#52627A] dark:text-[#93A5C0]">
                        {setupUri}
                      </p>
                    )}
                    <div className="flex flex-col gap-3 sm:flex-row">
                      <input
                        required
                        inputMode="numeric"
                        maxLength={6}
                        value={verifyTotpCode}
                        onChange={(e) => setVerifyTotpCode(e.target.value.replace(/\D/g, ''))}
                        placeholder="Enter 6-digit code"
                        className={`${inputClass} font-mono-tech sm:max-w-[200px]`}
                      />
                      <button
                        type="submit"
                        className="min-h-[44px] rounded-xl bg-accent px-5 text-sm font-semibold text-white hover:bg-accent-hover"
                      >
                        Verify &amp; enable
                      </button>
                    </div>
                  </form>
                )}

                {backupCodes && (
                  <div className="mt-5 rounded-xl border border-cyan-500/30 bg-cyan-500/10 p-4">
                    <p className="text-xs font-semibold text-[#0891B2] dark:text-[#22D3EE]">
                      Save these recovery backup codes — they are shown once
                    </p>
                    <div className="mt-3 grid grid-cols-2 gap-2 font-mono-tech text-xs text-[#0F172A] dark:text-white sm:grid-cols-3">
                      {backupCodes.map((code) => (
                        <div key={code} className="rounded-lg bg-white px-2.5 py-1.5 text-center dark:bg-[#0E1936]">
                          {code}
                        </div>
                      ))}
                    </div>
                  </div>
                )}

                {user.twoFactorEnabled && (
                  <form onSubmit={(e) => void handleDisable2FA(e)} className="mt-5 flex flex-col gap-3 border-t border-[#D7E1F1] pt-5 dark:border-[#20335C] sm:flex-row sm:items-center">
                    <input
                      type="password"
                      required
                      value={disablePassword}
                      onChange={(e) => setDisablePassword(e.target.value)}
                      placeholder="Current password to disable 2FA"
                      className={`${inputClass} sm:max-w-xs`}
                    />
                    <button
                      type="submit"
                      className="min-h-[44px] rounded-xl border border-rose-500/35 px-4 text-xs font-semibold text-rose-600 hover:bg-rose-50 dark:text-rose-400 dark:hover:bg-rose-500/10 whitespace-nowrap"
                    >
                      Disable 2FA
                    </button>
                  </form>
                )}
              </div>

              {/* Active Device Sessions */}
              <div className="rounded-2xl border border-[#D7E1F1] bg-white p-6 dark:border-[#20335C] dark:bg-[#0E1936]">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <h2 className="font-display text-base font-bold text-[#0F172A] dark:text-white">
                      Active devices &amp; sessions
                    </h2>
                    <p className="mt-0.5 text-xs text-[#52627A] dark:text-[#93A5C0]">
                      Sign out any browser or phone you no longer recognize.
                    </p>
                  </div>
                  {(securityOverview?.activeSessions.length || 0) > 1 && (
                    <button
                      type="button"
                      onClick={() => void handleRevokeOthers()}
                      className="min-h-[38px] rounded-xl bg-[#ECF0F7] px-3.5 text-xs font-semibold text-[#0F172A] hover:bg-[#DCE3EF] dark:bg-[#162238] dark:text-slate-100 whitespace-nowrap"
                    >
                      Sign out other devices
                    </button>
                  )}
                </div>

                <div className="mt-4 divide-y divide-[#DCE3EF] dark:divide-[#20304C]">
                  {(securityOverview?.activeSessions || []).map((session) => (
                    <div key={session.id} className="flex items-center justify-between gap-3 py-3.5">
                      <div className="min-w-0">
                        <p className="truncate text-sm font-semibold text-[#0F172A] dark:text-white">
                          {session.deviceLabel}
                          {session.current ? ' · This device' : ''}
                        </p>
                        <p className="truncate text-xs text-[#52627A] dark:text-[#93A5C0]">
                          {session.platform} · {session.ipSummary} · Active{' '}
                          {formatDistanceToNow(new Date(session.lastActiveAt), {addSuffix: true})}
                        </p>
                      </div>
                      <button
                        type="button"
                        onClick={() => void handleRevokeSession(session.id)}
                        className="min-h-[36px] rounded-lg px-3 text-xs font-semibold text-rose-600 hover:bg-rose-50 dark:text-rose-400 dark:hover:bg-rose-500/10 whitespace-nowrap shrink-0"
                      >
                        {session.current ? 'Sign out' : 'Revoke'}
                      </button>
                    </div>
                  ))}
                </div>
              </div>

              {/* Login Alerts */}
              <div className="rounded-2xl border border-[#D7E1F1] bg-white p-6 dark:border-[#20335C] dark:bg-[#0E1936]">
                <div className="flex items-center justify-between gap-3">
                  <h2 className="font-display text-base font-bold text-[#0F172A] dark:text-white">
                    Recent login alerts
                  </h2>
                  {securityOverview?.loginAlerts.some((a) => !a.acknowledged) && (
                    <button
                      type="button"
                      onClick={() => {
                        void api.acknowledgeAlerts().then(() => loadSecurity());
                      }}
                      className="text-xs font-semibold text-accent hover:underline "
                    >
                      Mark all reviewed
                    </button>
                  )}
                </div>
                <div className="mt-3 space-y-2">
                  {(securityOverview?.loginAlerts || []).length === 0 ? (
                    <p className="text-xs text-[#52627A] dark:text-[#93A5C0]">No sign-in alerts recorded yet.</p>
                  ) : (
                    securityOverview?.loginAlerts.slice(0, 6).map((alert) => (
                      <div
                        key={alert.id}
                        className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-[#F4F6FB] px-3.5 py-2.5 text-xs dark:bg-[#111A2E]"
                      >
                        <span className="font-medium text-[#0F172A] dark:text-slate-100">
                          {alert.deviceLabel} · {alert.ipSummary}
                        </span>
                        <span className="font-mono-tech text-[#52627A] dark:text-[#93A5C0]">
                          {formatDistanceToNow(new Date(alert.createdAt), {addSuffix: true})}
                          {!alert.acknowledged ? ' · New' : ''}
                        </span>
                      </div>
                    ))
                  )}
                </div>
              </div>

              {/* Honest Encryption & Key Management */}
              <div className="rounded-2xl border border-[#D7E1F1] bg-white p-6 dark:border-[#20335C] dark:bg-[#0E1936]">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <h2 className="font-display text-base font-bold text-[#0F172A] dark:text-white">
                      Encryption &amp; local device keys
                    </h2>
                    <p className="mt-1 text-sm text-[#52627A] dark:text-[#93A5C0]">
                      Messages are protected in transit over TLS/WebSocket. Full end-to-end encryption is not claimed active until server-side key exchange and verification are connected.
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => {
                      void rotateLocalKeyInfo().then((next) => {
                        setKeyInfo(next);
                        showToast('Local device keypair rotated', 'info');
                      });
                    }}
                    className="min-h-[38px] rounded-xl bg-[#ECF0F7] px-3.5 text-xs font-semibold text-[#0F172A] hover:bg-[#DCE3EF] dark:bg-[#162238] dark:text-slate-100 whitespace-nowrap"
                  >
                    Rotate keypair
                  </button>
                </div>

                {keyInfo && (
                  <div className="mt-4 rounded-xl bg-[#F4F6FB] p-4 dark:bg-[#111A2E]">
                    <p className="text-xs text-[#52627A] dark:text-[#93A5C0]">
                      Algorithm: {keyInfo.algorithm} · Non-extractable private key stored locally · Backend E2EE exchange pending
                    </p>
                    <p className="mt-2 font-mono-tech text-sm font-semibold tracking-wider text-[#0F172A] dark:text-[#22D3EE]">
                      {keyInfo.publicKeyFingerprint}
                    </p>
                  </div>
                )}
              </div>
            </div>
          )}

          {settingsTab === 'install' && (
            <div className="space-y-5">
              <PWAInstallButton variant="panel" />
              <div className="rounded-2xl border border-[#D7E1F1] bg-white p-6 dark:border-[#20335C] dark:bg-[#0E1936]">
                <h3 className="font-display text-base font-bold text-[#0F172A] dark:text-white">
                  Cross-platform backend adapter
                </h3>
                <p className="mt-1.5 text-sm leading-relaxed text-[#52627A] dark:text-[#93A5C0]">
                  Connectly&apos;s TypeScript API contracts, Zod validation schemas, and WebSocket event definitions are isolated in{' '}
                  <span className="font-mono-tech text-xs text-[#0F172A] dark:text-slate-200">src/shared/</span> so this web &amp; mobile PWA client and a future React Native Expo app can share identical contracts. Set{' '}
                  <span className="font-mono-tech text-xs text-[#0F172A] dark:text-slate-200">VITE_SPRING_API_URL</span> and{' '}
                  <span className="font-mono-tech text-xs text-[#0F172A] dark:text-slate-200">VITE_SPRING_WS_URL</span> when connecting to an external Java Spring Boot server.
                </p>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

const inputClass =
  'min-h-[44px] w-full rounded-xl border border-[#D7E1F1] bg-[#F8FAFC] px-3.5 text-sm text-[#0F172A] focus:border-accent focus:outline-none focus:ring-2 focus:ring-[var(--connectly-accent)]/25 dark:border-[#20335C] dark:bg-[#111A2E] dark:text-slate-100';

function PrivacyRow({
  label,
  value,
  onChange,
}: {
  label: string;
  value: PrivacyVisibility;
  onChange: (value: PrivacyVisibility) => void;
}) {
  return (
    <div className="flex items-center justify-between gap-4 py-3.5">
      <span className="text-sm font-medium text-[#0F172A] dark:text-slate-100">{label}</span>
      <select
        value={value}
        onChange={(e) => onChange(e.target.value as PrivacyVisibility)}
        className="min-h-[38px] rounded-xl border border-[#D7E1F1] bg-[#F8FAFC] px-3 text-xs font-medium text-[#0F172A] dark:border-[#20335C] dark:bg-[#111A2E] dark:text-slate-100"
      >
        <option value="EVERYONE">Everyone</option>
        <option value="CONTACTS">Contacts</option>
        <option value="NOBODY">Nobody</option>
      </select>
    </div>
  );
}

function ToggleRow({
  label,
  description,
  checked,
  onToggle,
}: {
  label: string;
  description: string;
  checked: boolean;
  onToggle: (next: boolean) => void;
}) {
  return (
    <div className="flex items-center justify-between gap-4">
      <div>
        <p className="text-sm font-medium text-[#0F172A] dark:text-slate-100">{label}</p>
        <p className="text-xs text-[#52627A] dark:text-[#93A5C0]">{description}</p>
      </div>
      <button
        type="button"
        role="switch"
        aria-checked={checked}
        onClick={() => onToggle(!checked)}
        className={`relative inline-flex h-7 w-12 shrink-0 items-center rounded-full transition-colors ${
          checked ? 'bg-accent' : 'bg-slate-300 dark:bg-slate-700'
        }`}
      >
        <span
          className={`inline-block h-5 w-5 transform rounded-full bg-white shadow-sm transition-transform ${
            checked ? 'translate-x-6' : 'translate-x-1'
          }`}
        />
      </button>
    </div>
  );
}
