import React, { useState } from 'react';
import { VaultProvider, useVault } from './context/VaultContext';
import { TopBar } from './components/TopBar';
import { NavigationRail } from './components/NavigationRail';
import { PinLockModal } from './components/PinLockModal';
import { TransferManagerDrawer } from './components/TransferManagerDrawer';
import { StorageCleanerModal } from './components/StorageCleanerModal';

// Screens
import { TelegramLoginScreen } from './screens/TelegramLoginScreen';
import { ExplorerScreen } from './screens/ExplorerScreen';
import { GalleryScreen } from './screens/GalleryScreen';
import { ScannerStudioScreen } from './screens/ScannerStudioScreen';
import { ToolsHubScreen } from './screens/ToolsHubScreen';
import { TelegramCloudScreen } from './screens/TelegramCloudScreen';
import { FileViewerScreen } from './screens/FileViewerScreen';
import { OfflineCacheManagerScreen } from './screens/OfflineCacheManagerScreen';
import { FormatConversionUtilityScreen } from './screens/FormatConversionUtilityScreen';

import { VaultFile } from './types/vault';
import { X, RefreshCw } from 'lucide-react';

const MainShell: React.FC = () => {
  const {
    telegramAuthState,
    isVaultPinLocked,
    unlockVaultWithPin,
    activeViewingFile,
    setActiveViewingFile,
    isBusy,
    busyLabel,
    snackbarMessage,
    clearSnackbar,
    lockVaultNow,
  } = useVault();

  const [currentTab, setCurrentTab] = useState<'explorer' | 'gallery' | 'scanner' | 'studio' | 'cloud' | 'cache_manager' | 'format_converter'>('explorer');
  const [transfersOpen, setTransfersOpen] = useState(false);
  const [storageCleanerOpen, setStorageCleanerOpen] = useState(false);

  // If unauthenticated with Telegram, show Telegram login
  if (telegramAuthState !== 'ready') {
    return <TelegramLoginScreen />;
  }

  // If Vault PIN locked, show PIN lock overlay
  if (isVaultPinLocked) {
    return <PinLockModal onUnlock={unlockVaultWithPin} />;
  }

  const handleOpenFile = (file: VaultFile) => {
    setActiveViewingFile(file);
  };

  const handleCloseViewer = () => {
    setActiveViewingFile(null);
  };

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100 flex flex-col font-sans">
      {/* Top Header */}
      <TopBar
        currentTab={currentTab}
        onNavigateTab={(tab) => {
          setActiveViewingFile(null);
          setCurrentTab(tab as any);
        }}
        onOpenTransfers={() => setTransfersOpen(true)}
        onOpenStorageCleaner={() => setStorageCleanerOpen(true)}
        onOpenLockModal={lockVaultNow}
      />

      {/* Busy Banner */}
      {isBusy && (
        <div className="bg-cyan-950/80 border-b border-cyan-500/30 px-4 py-2 flex items-center justify-between text-xs text-cyan-300">
          <div className="flex items-center gap-2">
            <RefreshCw className="w-3.5 h-3.5 animate-spin text-cyan-400" />
            <span className="font-medium">{busyLabel || 'Processing operation…'}</span>
          </div>
          <div className="w-24 bg-cyan-900/50 h-1.5 rounded-full overflow-hidden">
            <div className="bg-cyan-400 h-full w-2/3 animate-pulse" />
          </div>
        </div>
      )}

      {/* Primary Viewport */}
      <main className="flex-1 flex flex-col">
        {activeViewingFile ? (
          <FileViewerScreen
            file={activeViewingFile}
            onBack={handleCloseViewer}
            onOpenConverted={(newFile) => setActiveViewingFile(newFile)}
          />
        ) : currentTab === 'explorer' ? (
          <ExplorerScreen
            onOpenFile={handleOpenFile}
            onNavigateToCloud={() => setCurrentTab('cloud')}
            onNavigateToScanner={() => setCurrentTab('scanner')}
            onNavigateToCacheManager={() => setCurrentTab('cache_manager')}
            onNavigateToConverter={() => setCurrentTab('format_converter')}
          />
        ) : currentTab === 'gallery' ? (
          <GalleryScreen onOpenFile={handleOpenFile} />
        ) : currentTab === 'scanner' ? (
          <ScannerStudioScreen onSavedAndOpen={handleOpenFile} />
        ) : currentTab === 'studio' ? (
          <ToolsHubScreen
            onOpenFile={handleOpenFile}
            onNavigateToConverter={() => setCurrentTab('format_converter')}
          />
        ) : currentTab === 'cloud' ? (
          <TelegramCloudScreen />
        ) : currentTab === 'cache_manager' ? (
          <OfflineCacheManagerScreen
            onOpenFile={handleOpenFile}
            onBack={() => setCurrentTab('explorer')}
          />
        ) : currentTab === 'format_converter' ? (
          <FormatConversionUtilityScreen
            onOpenFile={handleOpenFile}
            onBack={() => setCurrentTab('explorer')}
          />
        ) : null}
      </main>

      {/* Mobile Bottom Navigation Rail */}
      {!activeViewingFile && (
        <NavigationRail
          currentTab={currentTab}
          onNavigateTab={(tab) => {
            setActiveViewingFile(null);
            setCurrentTab(tab as any);
          }}
        />
      )}

      {/* Drawers & Modals */}
      <TransferManagerDrawer isOpen={transfersOpen} onClose={() => setTransfersOpen(false)} />
      <StorageCleanerModal isOpen={storageCleanerOpen} onClose={() => setStorageCleanerOpen(false)} />

      {/* Snackbar Toast */}
      {snackbarMessage && (
        <div className="fixed bottom-16 md:bottom-6 right-4 z-50 bg-slate-900 border border-slate-700/80 text-white text-xs px-4 py-2.5 rounded-xl shadow-2xl flex items-center gap-3 animate-in fade-in slide-in-from-bottom-2 duration-200">
          <span>{snackbarMessage}</span>
          <button onClick={clearSnackbar} className="text-slate-400 hover:text-white">
            <X className="w-3.5 h-3.5" />
          </button>
        </div>
      )}
    </div>
  );
};

export const App: React.FC = () => {
  return (
    <VaultProvider>
      <MainShell />
    </VaultProvider>
  );
};

export default App;
