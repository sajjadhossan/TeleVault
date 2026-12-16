import React, { useState } from 'react';
import { useVault } from '../context/VaultContext';
import { formatFileSize, FolderBackupProgress } from '../types/vault';
import { StorageAnalyticsBreakdown } from '../components/StorageAnalyticsBreakdown';
import {
  Cloud,
  Shield,
  Smartphone,
  Laptop,
  Tablet,
  CheckCircle2,
  RefreshCw,
  LogOut,
  HardDrive,
  Lock,
  Unlock,
  Radio,
  Trash2,
  AlertCircle,
  FolderSync,
  XCircle,
  Database,
} from 'lucide-react';

export const TelegramCloudScreen: React.FC = () => {
  const {
    telegramAccount,
    connectionState,
    logOutTelegram,
    securityPrefs,
    setAutoBackupToTelegram,
    setVaultDestinationMode,
    setupOrRefreshPrivateVaultGroup,
    syncQueueSummary,
    syncAllPendingToTelegram,
    retryFailedUploads,
    folderBackupProgressList,
    phoneBackupSummary,
    queueEntirePhoneBackup,
    queueFolderBackup,
    setAutoDeleteAfterBackup,
    setIncludeHiddenFolders,
    activeSessions,
    terminateTelegramSession,
    terminateAllOtherTelegramSessions,
    configureOfflinePin,
    restoreFromTelegramCloud,
    isRestoringCloud,
    googleCloudEmail,
    linkGoogleCloud,
    unlinkGoogleCloud,
    freeUpStorageForFolder,
  } = useVault();

  const [pinInput, setPinInput] = useState('');
  const [showPinConfig, setShowPinConfig] = useState(false);

  const handlePinSave = () => {
    if (pinInput.length === 4) {
      configureOfflinePin(pinInput, true);
      setPinInput('');
      setShowPinConfig(false);
    }
  };

  const handleDisablePin = () => {
    configureOfflinePin('', false);
    setShowPinConfig(false);
  };

  return (
    <div className="flex-1 flex flex-col min-h-screen bg-slate-950 text-slate-100 pb-20 md:pb-8">
      {/* Header */}
      <div className="border-b border-slate-800/80 bg-slate-900/50 px-4 md:px-8 py-3.5 flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-bold text-white flex items-center gap-2">
            <Cloud className="w-4 h-4 text-cyan-400" />
            <span>Telegram Cloud & Auto-Backup</span>
          </h2>
          <p className="text-xs text-slate-400">
            MTProto Saved Messages storage, active session control, and zero-trust cloud sync
          </p>
        </div>

        {/* Restore from Cloud Button */}
        <button
          onClick={restoreFromTelegramCloud}
          disabled={isRestoringCloud}
          className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-slate-900 bg-cyan-400 hover:bg-cyan-300 disabled:opacity-50 rounded-lg transition-colors shadow-sm"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isRestoringCloud ? 'animate-spin' : ''}`} />
          <span>Restore Index from Cloud</span>
        </button>
      </div>

      <div className="p-4 md:p-8 max-w-7xl mx-auto w-full space-y-6">
        {/* Account Profile Card */}
        <div className="p-5 rounded-2xl bg-slate-900/80 border border-slate-800 shadow-xl flex flex-col sm:flex-row sm:items-center justify-between gap-4">
          <div className="flex items-center gap-4">
            <div className="w-12 h-12 rounded-xl bg-cyan-500/10 border border-cyan-500/20 flex items-center justify-center text-cyan-400 shrink-0">
              <Cloud className="w-6 h-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-sm font-bold text-white">
                  {telegramAccount ? `${telegramAccount.firstName} ${telegramAccount.lastName || ''}` : 'Not Connected'}
                </h3>
                <span className="text-[11px] font-mono text-cyan-400">
                  {telegramAccount?.username ? `@${telegramAccount.username}` : ''}
                </span>
                <span className="inline-flex items-center px-2 py-0.5 rounded text-[10px] font-medium bg-emerald-500/10 text-emerald-400 border border-emerald-500/20">
                  {connectionState}
                </span>
              </div>
              <p className="text-xs text-slate-400 font-mono mt-0.5">
                Phone: {telegramAccount?.phoneNumber || '+1 (555) 019-2834'} · User ID: {telegramAccount?.id || 'tg_9918231'}
              </p>
            </div>
          </div>

          <button
            onClick={logOutTelegram}
            className="flex items-center gap-1.5 px-3 py-1.5 text-xs text-rose-400 hover:text-rose-300 bg-rose-500/10 hover:bg-rose-500/20 border border-rose-500/20 rounded-xl transition-colors self-start sm:self-auto"
          >
            <LogOut className="w-3.5 h-3.5" />
            <span>Disconnect</span>
          </button>
        </div>

        {/* Visual Data Analytics Breakdown */}
        <StorageAnalyticsBreakdown />

        {/* 2-Column Grid: Backup Config & Sync Queue */}
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          {/* Left Column: Cloud Destination & Auto-Backup */}
          <div className="lg:col-span-6 space-y-6">
            {/* Auto-Backup Toggle Card */}
            <div className="p-5 rounded-2xl bg-slate-900/80 border border-slate-800 space-y-4">
              <div className="flex items-center justify-between">
                <div>
                  <h4 className="text-xs font-bold text-white uppercase tracking-wider">
                    Telegram Auto-Backup
                  </h4>
                  <p className="text-xs text-slate-400 mt-0.5">
                    Automatically upload all imported and scanned files in background
                  </p>
                </div>
                <label className="relative inline-flex items-center cursor-pointer">
                  <input
                    type="checkbox"
                    checked={securityPrefs.autoBackupToTelegram}
                    onChange={(e) => setAutoBackupToTelegram(e.target.checked)}
                    className="sr-only peer"
                  />
                  <div className="w-10 h-5 bg-slate-800 peer-focus:outline-none rounded-full peer peer-checked:after:translate-x-full peer-checked:after:border-white after:content-[''] after:absolute after:top-[2px] after:left-[2px] after:bg-white after:border-slate-300 after:border after:rounded-full after:h-4 after:w-4 after:transition-all peer-checked:bg-cyan-500"></div>
                </label>
              </div>

              {/* Destination Mode */}
              <div className="space-y-2 pt-3 border-t border-slate-800">
                <label className="text-xs text-slate-400 block font-medium">Backup Target Destination</label>
                <div className="grid grid-cols-2 gap-2">
                  <button
                    onClick={() => setVaultDestinationMode('SAVED_MESSAGES')}
                    className={`p-3 rounded-xl border text-left transition-colors ${
                      securityPrefs.vaultDestinationMode === 'SAVED_MESSAGES'
                        ? 'bg-cyan-500/10 border-cyan-500/40 text-cyan-200'
                        : 'bg-slate-950 border-slate-800 text-slate-400 hover:text-slate-200'
                    }`}
                  >
                    <p className="text-xs font-semibold">Saved Messages</p>
                    <p className="text-[11px] text-slate-500 mt-0.5">Personal zero-trust chat</p>
                  </button>

                  <button
                    onClick={() => setVaultDestinationMode('PRIVATE_GROUP')}
                    className={`p-3 rounded-xl border text-left transition-colors ${
                      securityPrefs.vaultDestinationMode === 'PRIVATE_GROUP'
                        ? 'bg-cyan-500/10 border-cyan-500/40 text-cyan-200'
                        : 'bg-slate-950 border-slate-800 text-slate-400 hover:text-slate-200'
                    }`}
                  >
                    <p className="text-xs font-semibold">Private Forum Group</p>
                    <p className="text-[11px] text-slate-500 mt-0.5">Organized by topics</p>
                  </button>
                </div>

                {securityPrefs.vaultDestinationMode === 'PRIVATE_GROUP' && (
                  <div className="p-3 rounded-xl bg-slate-950 border border-slate-800 flex items-center justify-between text-xs mt-2">
                    <div>
                      <span className="text-white font-medium">
                        {securityPrefs.privateVaultChatTitle || 'TeleVault Private Cloud Archive'}
                      </span>
                      <p className="text-[11px] text-slate-500">Forum Topics enabled for automatic folder routing</p>
                    </div>
                    <button
                      onClick={() => setupOrRefreshPrivateVaultGroup()}
                      className="text-cyan-400 hover:underline text-xs"
                    >
                      Refresh
                    </button>
                  </div>
                )}
              </div>
            </div>

            {/* Offline PIN & AES-256 Encryption */}
            <div className="p-5 rounded-2xl bg-slate-900/80 border border-slate-800 space-y-4">
              <div className="flex items-center justify-between">
                <div>
                  <h4 className="text-xs font-bold text-white uppercase tracking-wider flex items-center gap-1.5">
                    <Shield className="w-3.5 h-3.5 text-cyan-400" />
                    <span>Offline Vault PIN & AES-256 Lock</span>
                  </h4>
                  <p className="text-xs text-slate-400 mt-0.5">
                    Hardware key passcode protection for offline vault access
                  </p>
                </div>

                <button
                  onClick={() => setShowPinConfig(!showPinConfig)}
                  className="px-3 py-1 text-xs text-cyan-400 hover:text-cyan-300 bg-cyan-950/40 border border-cyan-800/40 rounded-lg transition-colors"
                >
                  {securityPrefs.offlineLockEnabled ? 'Manage PIN' : 'Enable PIN'}
                </button>
              </div>

              {showPinConfig && (
                <div className="p-3.5 rounded-xl bg-slate-950 border border-slate-800 space-y-3 pt-3">
                  <p className="text-xs text-slate-300">Set 4-digit numeric passcode</p>
                  <div className="flex gap-2">
                    <input
                      type="password"
                      maxLength={4}
                      value={pinInput}
                      onChange={(e) => setPinInput(e.target.value.replace(/\D/g, ''))}
                      placeholder="e.g. 1234"
                      className="bg-slate-900 border border-slate-800 rounded-lg px-3 py-1.5 text-xs text-white tracking-widest font-mono text-center w-28 focus:outline-none focus:border-cyan-500"
                    />
                    <button
                      onClick={handlePinSave}
                      disabled={pinInput.length !== 4}
                      className="px-3 py-1.5 bg-cyan-500 text-slate-950 text-xs font-semibold rounded-lg disabled:opacity-40"
                    >
                      Save PIN
                    </button>
                    {securityPrefs.offlineLockEnabled && (
                      <button
                        onClick={handleDisablePin}
                        className="px-3 py-1.5 text-rose-400 hover:bg-rose-500/10 text-xs rounded-lg"
                      >
                        Disable
                      </button>
                    )}
                  </div>
                </div>
              )}

              <div className="flex items-center gap-2 text-xs text-slate-400 pt-1">
                <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400" />
                <span>AES-256-GCM hardware cipher active for pinned offline files</span>
              </div>
            </div>

            {/* Google Cloud Index Sync */}
            <div className="p-5 rounded-2xl bg-slate-900/80 border border-slate-800 space-y-3">
              <div className="flex items-center justify-between">
                <div>
                  <h4 className="text-xs font-bold text-white uppercase tracking-wider flex items-center gap-1.5">
                    <Database className="w-3.5 h-3.5 text-indigo-400" />
                    <span>Firebase / Google Cloud Metadata Sync</span>
                  </h4>
                  <p className="text-xs text-slate-400 mt-0.5">
                    Multi-device folder & file catalog sync under zero-trust Firestore rules
                  </p>
                </div>
              </div>

              <div className="flex items-center justify-between p-3 rounded-xl bg-slate-950 border border-slate-800 text-xs">
                <span className="font-mono text-slate-300 truncate max-w-[220px]">
                  {googleCloudEmail || 'Unlinked'}
                </span>
                {googleCloudEmail ? (
                  <button
                    onClick={unlinkGoogleCloud}
                    className="text-rose-400 hover:underline text-xs"
                  >
                    Disconnect
                  </button>
                ) : (
                  <button
                    onClick={() => linkGoogleCloud()}
                    className="text-cyan-400 hover:underline text-xs font-medium"
                  >
                    Link Google Account
                  </button>
                )}
              </div>
            </div>
          </div>

          {/* Right Column: Folder Backup Hub & Active Sessions */}
          <div className="lg:col-span-6 space-y-6">
            {/* Folder Backup Hub */}
            <div className="p-5 rounded-2xl bg-slate-900/80 border border-slate-800 space-y-4">
              <div className="flex items-center justify-between">
                <div>
                  <h4 className="text-xs font-bold text-white uppercase tracking-wider flex items-center gap-1.5">
                    <FolderSync className="w-3.5 h-3.5 text-cyan-400" />
                    <span>Full Device & Folder Backup Hub</span>
                  </h4>
                  <p className="text-xs text-slate-400 mt-0.5">
                    {phoneBackupSummary.backedUpFiles} of {phoneBackupSummary.totalFiles} files backed up ({formatFileSize(phoneBackupSummary.backedUpBytes)} of {formatFileSize(phoneBackupSummary.totalBytes)})
                  </p>
                </div>

                <button
                  onClick={queueEntirePhoneBackup}
                  className="px-3 py-1.5 bg-cyan-400 hover:bg-cyan-300 text-slate-950 font-semibold text-xs rounded-lg transition-colors whitespace-nowrap"
                >
                  Backup All Folders
                </button>
              </div>

              {/* Toggles */}
              <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-3 pt-1 text-xs">
                <label className="flex items-center gap-2 cursor-pointer text-slate-300">
                  <input
                    type="checkbox"
                    checked={phoneBackupSummary.autoDeleteAfterBackup}
                    onChange={(e) => setAutoDeleteAfterBackup(e.target.checked)}
                    className="w-3.5 h-3.5 rounded border-slate-700 text-cyan-500 focus:ring-cyan-500 bg-slate-900"
                  />
                  <span>Auto-delete local copy after verified backup</span>
                </label>

                <label className="flex items-center gap-2 cursor-pointer text-slate-300">
                  <input
                    type="checkbox"
                    checked={phoneBackupSummary.includeHiddenFolders}
                    onChange={(e) => setIncludeHiddenFolders(e.target.checked)}
                    className="w-3.5 h-3.5 rounded border-slate-700 text-cyan-500 focus:ring-cyan-500 bg-slate-900"
                  />
                  <span>Include hidden folders</span>
                </label>
              </div>

              {/* Folder list with progress */}
              <div className="space-y-2.5 max-h-56 overflow-y-auto pt-2">
                {folderBackupProgressList.map((folder) => {
                  const percent = folder.totalFiles > 0 ? Math.round((folder.backedUpFiles / folder.totalFiles) * 100) : 100;
                  return (
                    <div
                      key={folder.folderFullPath}
                      className="p-3 rounded-xl bg-slate-950 border border-slate-800/80 space-y-1.5"
                    >
                      <div className="flex items-center justify-between text-xs">
                        <span className="font-medium text-slate-200">{folder.folderName}</span>
                        <div className="flex items-center gap-2">
                          <span className="font-mono text-slate-400 tabular-nums">
                            {folder.backedUpFiles}/{folder.totalFiles} files
                          </span>
                          <button
                            onClick={() => queueFolderBackup(folder.folderFullPath)}
                            className="text-cyan-400 hover:text-cyan-300 text-[11px]"
                          >
                            Sync
                          </button>
                        </div>
                      </div>

                      {/* Progress bar */}
                      <div className="w-full bg-slate-800 h-1.5 rounded-full overflow-hidden">
                        <div
                          className="bg-cyan-500 h-full transition-all"
                          style={{ width: `${percent}%` }}
                        />
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>

            {/* Remote Telegram Active Sessions */}
            <div className="p-5 rounded-2xl bg-slate-900/80 border border-slate-800 space-y-4">
              <div className="flex items-center justify-between">
                <div>
                  <h4 className="text-xs font-bold text-white uppercase tracking-wider flex items-center gap-1.5">
                    <Laptop className="w-3.5 h-3.5 text-cyan-400" />
                    <span>Active Telegram Sessions</span>
                  </h4>
                  <p className="text-xs text-slate-400 mt-0.5">
                    {activeSessions.length} connected device(s)
                  </p>
                </div>

                {activeSessions.length > 1 && (
                  <button
                    onClick={terminateAllOtherTelegramSessions}
                    className="px-2.5 py-1 text-xs text-rose-400 hover:bg-rose-500/10 rounded-lg transition-colors"
                  >
                    Terminate Other Sessions
                  </button>
                )}
              </div>

              <div className="space-y-2">
                {activeSessions.map((session) => (
                  <div
                    key={session.id}
                    className="p-3 rounded-xl bg-slate-950 border border-slate-800 flex items-center justify-between gap-3 text-xs"
                  >
                    <div className="flex items-center gap-2.5 min-w-0">
                      {session.deviceModel.toLowerCase().includes('mac') ? (
                        <Laptop className="w-4 h-4 text-cyan-400 shrink-0" />
                      ) : session.deviceModel.toLowerCase().includes('ipad') ? (
                        <Tablet className="w-4 h-4 text-cyan-400 shrink-0" />
                      ) : (
                        <Smartphone className="w-4 h-4 text-cyan-400 shrink-0" />
                      )}
                      <div className="min-w-0">
                        <p className="font-semibold text-slate-200 truncate">
                          {session.deviceModel}
                          {session.isCurrent && (
                            <span className="ml-1.5 text-[10px] text-cyan-400 font-mono font-normal">
                              (Current)
                            </span>
                          )}
                        </p>
                        <p className="text-[11px] text-slate-500 font-mono">
                          {session.platform} · {session.ipAddress} · {session.location}
                        </p>
                      </div>
                    </div>

                    {!session.isCurrent && (
                      <button
                        onClick={() => terminateTelegramSession(session.id)}
                        className="text-rose-400 hover:text-rose-300 text-[11px] font-medium"
                      >
                        Terminate
                      </button>
                    )}
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
