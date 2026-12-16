import React from 'react';
import { useVault } from '../context/VaultContext';
import {
  Cloud,
  Lock,
  ArrowUpDown,
  HardDrive,
  ShieldAlert,
} from 'lucide-react';
import { formatFileSize } from '../types/vault';

interface TopBarProps {
  currentTab: string;
  onNavigateTab: (tab: string) => void;
  onOpenTransfers: () => void;
  onOpenStorageCleaner: () => void;
  onOpenLockModal: () => void;
}

export const TopBar: React.FC<TopBarProps> = ({
  currentTab,
  onNavigateTab,
  onOpenTransfers,
  onOpenStorageCleaner,
  onOpenLockModal,
}) => {
  const {
    telegramAccount,
    securityPrefs,
    isSecretVaultUnlocked,
    lockSecretVault,
    lockVaultNow,
    activeTransfers,
    syncQueueSummary,
    storageUsageReport,
  } = useVault();

  const navItems = [
    { id: 'explorer', label: 'Explorer' },
    { id: 'gallery', label: 'Gallery' },
    { id: 'scanner', label: 'Scanner' },
    { id: 'studio', label: 'Tools' },
    { id: 'cloud', label: 'Cloud' },
  ];

  return (
    <header className="border-b border-slate-800/80 bg-slate-950/80 backdrop-blur-md sticky top-0 z-30 px-4 md:px-6 py-3 flex items-center justify-between gap-8">
      {/* Zone 1: Single Brand Wordmark */}
      <div className="flex items-center gap-3 shrink-0">
        <button
          onClick={() => onNavigateTab('explorer')}
          className="flex items-center gap-2.5 text-left group transition-transform active:scale-95"
        >
          <img
            src="/assets/ic_televault_logo_1795921167074.jpg"
            alt="TeleVault Logo"
            className="w-8 h-8 rounded-lg object-cover ring-1 ring-cyan-500/30"
          />
          <div className="flex flex-col">
            <span className="text-base font-bold tracking-tight text-white group-hover:text-cyan-400 transition-colors whitespace-nowrap">
              TeleVault
            </span>
          </div>
        </button>
      </div>

      {/* Zone 2: 4–5 Clean Single-Line Navigation Links */}
      <nav className="hidden md:flex items-center gap-6 text-sm font-medium">
        {navItems.map((item) => {
          const isActive = currentTab === item.id;
          return (
            <button
              key={item.id}
              onClick={() => onNavigateTab(item.id)}
              className={`whitespace-nowrap shrink-0 transition-colors py-1 ${
                isActive
                  ? 'text-cyan-400 font-semibold border-b-2 border-cyan-400'
                  : 'text-slate-400 hover:text-slate-200'
              }`}
            >
              {item.label}
            </button>
          );
        })}
      </nav>

      {/* Zone 3: Primary Actions & State */}
      <div className="flex items-center gap-3 shrink-0">
        {/* Storage Cleaner Quick Trigger */}
        <button
          onClick={onOpenStorageCleaner}
          title="Storage Cleaner & Cache"
          className="hidden lg:flex items-center gap-2 px-2.5 py-1.5 text-xs text-slate-300 bg-slate-900 border border-slate-800 rounded-lg hover:border-slate-700 transition-colors whitespace-nowrap"
        >
          <HardDrive className="w-3.5 h-3.5 text-slate-400" />
          <span className="font-mono tabular-nums text-slate-200">
            {formatFileSize(storageUsageReport.syncedLocalBytes + storageUsageReport.localOnlyBytes)}
          </span>
          <span className="text-slate-400 text-[11px]">used</span>
        </button>

        {/* Background Transfers button */}
        <button
          onClick={onOpenTransfers}
          title="Background Transfers"
          className="relative flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-300 bg-slate-900 border border-slate-800 rounded-lg hover:bg-slate-800/80 transition-colors whitespace-nowrap"
        >
          <ArrowUpDown className={`w-3.5 h-3.5 ${activeTransfers.length > 0 ? 'text-cyan-400' : 'text-slate-400'}`} />
          <span className="hidden sm:inline">Transfers</span>
          {activeTransfers.length > 0 && (
            <span className="font-mono text-[10px] text-cyan-300 ml-0.5">
              ({activeTransfers.length})
            </span>
          )}
        </button>

        {/* Lock Controls */}
        {securityPrefs.offlineLockEnabled && (
          <button
            onClick={lockVaultNow}
            title="Lock Vault with PIN"
            className="p-2 text-amber-400 bg-amber-500/10 border border-amber-500/20 rounded-lg hover:bg-amber-500/20 transition-colors"
          >
            <Lock className="w-4 h-4" />
          </button>
        )}

        {isSecretVaultUnlocked && (
          <button
            onClick={lockSecretVault}
            title="Lock Secret Vault"
            className="flex items-center gap-1.5 px-2.5 py-1.5 text-xs font-medium text-purple-300 bg-purple-950/60 border border-purple-800/50 rounded-lg hover:bg-purple-900/50 transition-colors whitespace-nowrap"
          >
            <ShieldAlert className="w-3.5 h-3.5 text-purple-400" />
            <span className="hidden sm:inline">Lock Secret</span>
          </button>
        )}

        {/* Telegram Account link */}
        <button
          onClick={() => onNavigateTab('cloud')}
          className="flex items-center gap-2 pl-2 pr-3 py-1 text-xs font-medium text-slate-300 bg-slate-900 border border-slate-800 rounded-lg hover:border-cyan-500/40 transition-colors whitespace-nowrap"
        >
          <Cloud className={`w-3.5 h-3.5 ${telegramAccount ? 'text-cyan-400' : 'text-slate-500'}`} />
          <span className="truncate max-w-[100px] sm:max-w-[140px]">
            {telegramAccount?.username ? `@${telegramAccount.username}` : 'Connect Telegram'}
          </span>
        </button>
      </div>
    </header>
  );
};
