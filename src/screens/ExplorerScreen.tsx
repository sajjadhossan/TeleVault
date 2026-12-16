import React, { useState, useRef } from 'react';
import { useVault } from '../context/VaultContext';
import {
  VaultFile,
  VaultFolder,
  FolderAccent,
  FileCategory,
  VaultSortOrder,
} from '../types/vault';
import { FileCard } from '../components/FileCard';
import { TagEditorModal } from '../components/TagEditorModal';
import { TopicBinderModal } from '../components/TopicBinderModal';
import { TelegramShareModal } from '../components/TelegramShareModal';
import {
  Folder,
  FolderPlus,
  Upload,
  Search,
  Filter,
  Grid,
  List as ListIcon,
  ChevronRight,
  Shield,
  ShieldAlert,
  ArrowUp,
  RefreshCw,
  HardDrive,
  FileSpreadsheet,
  X,
  MessageSquare,
  Lock,
} from 'lucide-react';

interface ExplorerScreenProps {
  onOpenFile: (file: VaultFile) => void;
  onNavigateToCloud: () => void;
  onNavigateToScanner: () => void;
  onNavigateToCacheManager: () => void;
  onNavigateToConverter: () => void;
}

export const ExplorerScreen: React.FC<ExplorerScreenProps> = ({
  onOpenFile,
  onNavigateToCloud,
  onNavigateToScanner,
  onNavigateToCacheManager,
  onNavigateToConverter,
}) => {
  const {
    currentFolderPath,
    navigateToFolder,
    navigateUpFolder,
    folders,
    createFolder,
    toggleSecretFolder,
    bindFolderToTelegramTopic,
    filteredFiles,
    importLocalFiles,
    deleteFile,
    toggleSecretFile,
    toggleOfflineEncryption,
    toggleFileOfflinePinned,
    addTagToFile,
    removeTagFromFile,
    searchQuery,
    setSearchQuery,
    filterCriteria,
    selectCategoryFilter,
    updateFilterCriteria,
    resetFilters,
    isSecretVaultUnlocked,
    unlockSecretVault,
    lockSecretVault,
    syncQueueSummary,
    syncAllPendingToTelegram,
  } = useVault();

  const [layoutMode, setLayoutMode] = useState<'grid' | 'list'>('grid');
  const [showNewFolderModal, setShowNewFolderModal] = useState(false);
  const [newFolderName, setNewFolderName] = useState('');
  const [newFolderAccent, setNewFolderAccent] = useState<FolderAccent>('CYAN');
  const [newFolderIsSecret, setNewFolderIsSecret] = useState(false);

  // Modals state
  const [tagModalFile, setTagModalFile] = useState<VaultFile | null>(null);
  const [shareModalFile, setShareModalFile] = useState<VaultFile | null>(null);
  const [topicModalFolder, setTopicModalFolder] = useState<VaultFolder | null>(null);

  const fileInputRef = useRef<HTMLInputElement>(null);

  const categories: { id: FileCategory | 'ALL'; label: string }[] = [
    { id: 'ALL', label: 'All Files' },
    { id: 'PDF', label: 'PDFs' },
    { id: 'EXCEL', label: 'Excel & CSV' },
    { id: 'PHOTO', label: 'Photos' },
    { id: 'DOCUMENT', label: 'Docs' },
    { id: 'AUDIO', label: 'Audio' },
    { id: 'VIDEO', label: 'Videos' },
  ];

  const handleCreateFolderSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (newFolderName.trim()) {
      createFolder(newFolderName.trim(), newFolderAccent, newFolderIsSecret);
      setNewFolderName('');
      setShowNewFolderModal(false);
    }
  };

  const handleFileInputChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    if (e.target.files && e.target.files.length > 0) {
      importLocalFiles(e.target.files);
      e.target.value = '';
    }
  };

  // Breadcrumbs
  const breadcrumbSegments = currentFolderPath === '/' ? [] : currentFolderPath.split('/').filter(Boolean);

  // Subfolders in current view
  const currentSubfolders = folders.filter((f) => {
    if (f.fullPath === '/') return false;
    if (f.isSecret && !isSecretVaultUnlocked) return false;
    return f.parentPath === currentFolderPath;
  });

  const getAccentColor = (accent: FolderAccent) => {
    switch (accent) {
      case 'CYAN':
        return 'text-cyan-400 bg-cyan-950/40 border-cyan-800/40';
      case 'COBALT':
        return 'text-blue-400 bg-blue-950/40 border-blue-800/40';
      case 'EMERALD':
        return 'text-emerald-400 bg-emerald-950/40 border-emerald-800/40';
      case 'AMBER':
        return 'text-amber-400 bg-amber-950/40 border-amber-800/40';
      case 'VIOLET':
        return 'text-purple-400 bg-purple-950/40 border-purple-800/40';
      case 'CORAL':
        return 'text-rose-400 bg-rose-950/40 border-rose-800/40';
    }
  };

  return (
    <div className="flex-1 flex flex-col min-h-screen bg-slate-950 text-slate-100 pb-20 md:pb-8">
      {/* Hidden file input for SAF / file import */}
      <input
        type="file"
        ref={fileInputRef}
        multiple
        className="hidden"
        onChange={handleFileInputChange}
      />

      {/* Breadcrumb Header Bar */}
      <div className="border-b border-slate-800/80 bg-slate-900/50 px-4 md:px-8 py-3.5 flex flex-wrap items-center justify-between gap-4">
        {/* Breadcrumb path */}
        <div className="flex items-center gap-1.5 text-xs font-medium text-slate-400 overflow-x-auto max-w-full py-0.5">
          <button
            onClick={() => navigateToFolder('/')}
            className={`hover:text-cyan-400 transition-colors flex items-center gap-1 ${
              currentFolderPath === '/' ? 'text-white font-semibold' : ''
            }`}
          >
            <Folder className="w-4 h-4 text-cyan-400" />
            <span>Vault</span>
          </button>

          {breadcrumbSegments.map((segment, index) => {
            const path = '/' + breadcrumbSegments.slice(0, index + 1).join('/');
            const isLast = index === breadcrumbSegments.length - 1;
            return (
              <React.Fragment key={path}>
                <ChevronRight className="w-3.5 h-3.5 text-slate-600 shrink-0" />
                <button
                  onClick={() => navigateToFolder(path)}
                  className={`hover:text-cyan-400 transition-colors truncate max-w-[140px] ${
                    isLast ? 'text-white font-semibold' : ''
                  }`}
                >
                  {segment}
                </button>
              </React.Fragment>
            );
          })}
        </div>

        {/* Action Buttons */}
        <div className="flex items-center gap-2 shrink-0">
          {currentFolderPath !== '/' && (
            <button
              onClick={navigateUpFolder}
              className="p-1.5 text-slate-400 hover:text-slate-200 bg-slate-900 border border-slate-800 rounded-lg transition-colors"
              title="Navigate Up"
            >
              <ArrowUp className="w-4 h-4" />
            </button>
          )}

          <button
            onClick={() => setShowNewFolderModal(true)}
            className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-200 bg-slate-900 border border-slate-800 hover:border-slate-700 rounded-lg transition-colors whitespace-nowrap"
          >
            <FolderPlus className="w-3.5 h-3.5 text-cyan-400" />
            <span>New Folder</span>
          </button>

          <button
            onClick={() => fileInputRef.current?.click()}
            className="flex items-center gap-1.5 px-3.5 py-1.5 text-xs font-semibold text-slate-950 bg-cyan-400 hover:bg-cyan-300 rounded-lg transition-colors shadow-sm whitespace-nowrap"
          >
            <Upload className="w-3.5 h-3.5" />
            <span>Import Files</span>
          </button>
        </div>
      </div>

      <div className="p-4 md:p-8 space-y-6 max-w-7xl mx-auto w-full">
        {/* Search, Filter Tabs & Layout Controls */}
        <div className="space-y-3">
          <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-3">
            {/* Search Input */}
            <div className="relative flex-1 max-w-md">
              <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                type="text"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Search files, content snippets, #tags…"
                className="w-full bg-slate-900 border border-slate-800 rounded-xl pl-9 pr-8 py-2 text-xs text-slate-200 placeholder-slate-500 focus:outline-none focus:border-cyan-500 transition-colors"
              />
              {searchQuery && (
                <button
                  onClick={() => setSearchQuery('')}
                  className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-200"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              )}
            </div>

            {/* View toggles & Sort */}
            <div className="flex items-center gap-2 self-end sm:self-auto">
              {/* Secret Vault Toggle */}
              {!isSecretVaultUnlocked ? (
                <button
                  onClick={unlockSecretVault}
                  className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-purple-300 bg-purple-950/40 border border-purple-800/40 rounded-lg hover:bg-purple-900/40 transition-colors whitespace-nowrap"
                  title="Unlock Secret Vault"
                >
                  <Shield className="w-3.5 h-3.5 text-purple-400" />
                  <span>Unlock Secret</span>
                </button>
              ) : (
                <button
                  onClick={lockSecretVault}
                  className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-purple-300 bg-purple-950/80 border border-purple-800/80 rounded-lg hover:bg-purple-900/50 transition-colors whitespace-nowrap"
                  title="Lock Secret Vault"
                >
                  <ShieldAlert className="w-3.5 h-3.5 text-purple-400" />
                  <span>Secret Unlocked</span>
                </button>
              )}

              {/* Sort Order */}
              <select
                value={filterCriteria.sortOrder}
                onChange={(e) => updateFilterCriteria((p) => ({ ...p, sortOrder: e.target.value as VaultSortOrder }))}
                className="bg-slate-900 border border-slate-800 text-xs text-slate-300 rounded-lg px-2.5 py-1.5 focus:outline-none focus:border-cyan-500"
              >
                <option value="DATE_DESC">Newest First</option>
                <option value="DATE_ASC">Oldest First</option>
                <option value="NAME_ASC">Name (A–Z)</option>
                <option value="NAME_DESC">Name (Z–A)</option>
                <option value="SIZE_DESC">Largest First</option>
                <option value="SIZE_ASC">Smallest First</option>
              </select>

              {/* Layout Mode */}
              <div className="flex items-center bg-slate-900 border border-slate-800 rounded-lg p-0.5">
                <button
                  onClick={() => setLayoutMode('grid')}
                  className={`p-1.5 rounded-md transition-colors ${
                    layoutMode === 'grid' ? 'bg-slate-800 text-cyan-400' : 'text-slate-400 hover:text-slate-200'
                  }`}
                  title="Grid view"
                >
                  <Grid className="w-3.5 h-3.5" />
                </button>
                <button
                  onClick={() => setLayoutMode('list')}
                  className={`p-1.5 rounded-md transition-colors ${
                    layoutMode === 'list' ? 'bg-slate-800 text-cyan-400' : 'text-slate-400 hover:text-slate-200'
                  }`}
                  title="List view"
                >
                  <ListIcon className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>
          </div>

          {/* Interactive Category Segmented Tabs (Functional Buttons) */}
          <div className="flex items-center gap-1.5 overflow-x-auto pb-1 no-scrollbar">
            {categories.map((cat) => {
              const isActive = cat.id === 'ALL' ? filterCriteria.selectedCategory === null : filterCriteria.selectedCategory === cat.id;
              return (
                <button
                  key={cat.id}
                  onClick={() => selectCategoryFilter(cat.id === 'ALL' ? null : cat.id)}
                  className={`px-3 py-1.5 text-xs font-medium rounded-lg transition-colors whitespace-nowrap shrink-0 ${
                    isActive
                      ? 'bg-cyan-500/10 text-cyan-300 border border-cyan-500/30'
                      : 'bg-slate-900 text-slate-400 hover:text-slate-200 border border-slate-800'
                  }`}
                >
                  {cat.label}
                </button>
              );
            })}

            {/* Quick link to Cache Manager & Converter */}
            <div className="ml-auto hidden lg:flex items-center gap-2">
              <button
                onClick={onNavigateToCacheManager}
                className="text-xs text-slate-400 hover:text-cyan-400 flex items-center gap-1 px-2.5 py-1 bg-slate-900/60 rounded-md border border-slate-800/80 transition-colors"
              >
                <HardDrive className="w-3 h-3" />
                <span>Offline Cache</span>
              </button>
              <button
                onClick={onNavigateToConverter}
                className="text-xs text-slate-400 hover:text-cyan-400 flex items-center gap-1 px-2.5 py-1 bg-slate-900/60 rounded-md border border-slate-800/80 transition-colors"
              >
                <FileSpreadsheet className="w-3 h-3" />
                <span>Converter Hub</span>
              </button>
            </div>
          </div>
        </div>

        {/* Sync Queue Banner if pending files */}
        {syncQueueSummary.pendingCount > 0 && (
          <div className="flex items-center justify-between p-3.5 rounded-xl bg-cyan-950/30 border border-cyan-800/40 text-xs">
            <div className="flex items-center gap-2 text-cyan-300">
              <RefreshCw className="w-4 h-4 animate-spin text-cyan-400" />
              <span>
                {syncQueueSummary.pendingCount} file(s) queued for Telegram backup
              </span>
            </div>
            <button
              onClick={syncAllPendingToTelegram}
              className="px-3 py-1 bg-cyan-500 text-slate-950 font-semibold rounded-lg hover:bg-cyan-400 transition-colors"
            >
              Sync All Now
            </button>
          </div>
        )}

        {/* Subfolders Grid */}
        {currentSubfolders.length > 0 && (
          <div className="space-y-2.5">
            <h3 className="text-xs font-semibold text-slate-400 uppercase tracking-wider">
              Folders ({currentSubfolders.length})
            </h3>
            <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-6 gap-3">
              {currentSubfolders.map((folder) => {
                const accentStyle = getAccentColor(folder.folderColor);
                return (
                  <div
                    key={folder.id}
                    className="group relative flex flex-col justify-between p-3 rounded-xl bg-slate-900/60 hover:bg-slate-900 border border-slate-800/80 hover:border-slate-700 transition-all cursor-pointer"
                    onClick={() => navigateToFolder(folder.fullPath)}
                  >
                    <div className="flex items-start justify-between mb-2">
                      <div className={`w-9 h-9 rounded-lg border flex items-center justify-center ${accentStyle}`}>
                        <Folder className="w-5 h-5" />
                      </div>
                      <div className="flex items-center gap-1">
                        {folder.isSecret && (
                          <span title="Secret Folder" className="text-purple-400">
                            <Lock className="w-3.5 h-3.5" />
                          </span>
                        )}
                        <button
                          onClick={(e) => {
                            e.stopPropagation();
                            setTopicModalFolder(folder);
                          }}
                          className={`p-1 rounded hover:bg-slate-800 transition-colors ${
                            folder.telegramTopicId ? 'text-cyan-400' : 'text-slate-500 hover:text-slate-300'
                          }`}
                          title={folder.telegramTopicName ? `Bound to ${folder.telegramTopicName}` : 'Bind to Telegram Forum Topic'}
                        >
                          <MessageSquare className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    </div>

                    <div>
                      <p className="text-xs font-semibold text-slate-200 truncate group-hover:text-cyan-300 transition-colors">
                        {folder.name}
                      </p>
                      <div className="flex items-center gap-1.5 text-[11px] text-slate-500 font-mono tabular-nums mt-0.5">
                        <span>{folder.itemCount} items</span>
                        {folder.telegramTopicName && (
                          <>
                            <span aria-hidden="true">·</span>
                            <span className="text-cyan-400/70 truncate max-w-[80px]">#{folder.telegramTopicName}</span>
                          </>
                        )}
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        )}

        {/* Files Grid / List */}
        <div className="space-y-3">
          <div className="flex items-center justify-between">
            <h3 className="text-xs font-semibold text-slate-400 uppercase tracking-wider">
              Files ({filteredFiles.length})
            </h3>
            {searchQuery && (
              <span className="text-xs text-slate-400">
                Found {filteredFiles.length} match(es) for &quot;{searchQuery}&quot;
              </span>
            )}
          </div>

          {filteredFiles.length === 0 ? (
            <div className="text-center py-16 px-4 bg-slate-900/30 border border-dashed border-slate-800 rounded-2xl">
              <Folder className="w-10 h-10 mx-auto text-slate-600 mb-3" />
              <h4 className="text-sm font-semibold text-slate-300 mb-1">No files in this view</h4>
              <p className="text-xs text-slate-500 max-w-sm mx-auto mb-4">
                Import documents or images from your device, or capture new scans with the built-in camera studio.
              </p>
              <div className="flex items-center justify-center gap-3">
                <button
                  onClick={() => fileInputRef.current?.click()}
                  className="px-4 py-2 bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-medium rounded-xl transition-colors"
                >
                  Import Files
                </button>
                <button
                  onClick={onNavigateToScanner}
                  className="px-4 py-2 bg-cyan-500 hover:bg-cyan-400 text-slate-950 text-xs font-semibold rounded-xl transition-colors"
                >
                  Open Scanner Studio
                </button>
              </div>
            </div>
          ) : layoutMode === 'grid' ? (
            <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-4 gap-4">
              {filteredFiles.map((file) => (
                <FileCard
                  key={file.id}
                  file={file}
                  onOpen={onOpenFile}
                  onTogglePin={toggleFileOfflinePinned}
                  onToggleEncrypt={toggleOfflineEncryption}
                  onShare={(f) => setShareModalFile(f)}
                  onDelete={deleteFile}
                  onEditTags={(f) => setTagModalFile(f)}
                  layout="grid"
                />
              ))}
            </div>
          ) : (
            <div className="space-y-2">
              {filteredFiles.map((file) => (
                <FileCard
                  key={file.id}
                  file={file}
                  onOpen={onOpenFile}
                  onTogglePin={toggleFileOfflinePinned}
                  onToggleEncrypt={toggleOfflineEncryption}
                  onShare={(f) => setShareModalFile(f)}
                  onDelete={deleteFile}
                  onEditTags={(f) => setTagModalFile(f)}
                  layout="list"
                />
              ))}
            </div>
          )}
        </div>
      </div>

      {/* New Folder Modal */}
      {showNewFolderModal && (
        <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="w-full max-w-sm bg-slate-900 border border-slate-800 rounded-2xl p-5 shadow-2xl space-y-4">
            <div className="flex items-center justify-between pb-2 border-b border-slate-800">
              <h3 className="text-sm font-semibold text-white">Create New Folder</h3>
              <button onClick={() => setShowNewFolderModal(false)} className="p-1 text-slate-400 hover:text-slate-200">
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleCreateFolderSubmit} className="space-y-4">
              <div>
                <label className="text-xs text-slate-400 font-medium block mb-1">Folder Name</label>
                <input
                  type="text"
                  value={newFolderName}
                  onChange={(e) => setNewFolderName(e.target.value)}
                  placeholder="e.g. Scans, Financials, Tax_2026"
                  className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs text-slate-200 placeholder-slate-500 focus:outline-none focus:border-cyan-500"
                  autoFocus
                />
              </div>

              {/* Accent Color Picker */}
              <div>
                <label className="text-xs text-slate-400 font-medium block mb-1.5">Color Accent</label>
                <div className="flex items-center gap-2">
                  {(['CYAN', 'COBALT', 'EMERALD', 'AMBER', 'VIOLET', 'CORAL'] as FolderAccent[]).map((acc) => {
                    const isSelected = newFolderAccent === acc;
                    return (
                      <button
                        key={acc}
                        type="button"
                        onClick={() => setNewFolderAccent(acc)}
                        className={`w-7 h-7 rounded-lg border flex items-center justify-center transition-transform ${getAccentColor(
                          acc
                        )} ${isSelected ? 'ring-2 ring-white scale-110' : ''}`}
                      >
                        <Folder className="w-4 h-4" />
                      </button>
                    );
                  })}
                </div>
              </div>

              {/* Secret folder toggle */}
              <label className="flex items-center gap-2.5 p-2 rounded-lg bg-slate-950/40 border border-slate-800/80 cursor-pointer text-xs text-slate-300">
                <input
                  type="checkbox"
                  checked={newFolderIsSecret}
                  onChange={(e) => setNewFolderIsSecret(e.target.checked)}
                  className="w-3.5 h-3.5 rounded border-slate-700 text-purple-500 focus:ring-purple-500 bg-slate-900"
                />
                <Shield className="w-3.5 h-3.5 text-purple-400" />
                <span>Mark as Secret Folder (Hidden until unlocked)</span>
              </label>

              <div className="flex items-center justify-end gap-2 pt-2 border-t border-slate-800">
                <button
                  type="button"
                  onClick={() => setShowNewFolderModal(false)}
                  className="px-3 py-1.5 text-xs text-slate-400 hover:text-slate-200"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={!newFolderName.trim()}
                  className="px-4 py-1.5 bg-cyan-500 hover:bg-cyan-400 disabled:opacity-40 text-slate-950 font-semibold text-xs rounded-lg transition-colors"
                >
                  Create
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Sub-modals */}
      <TagEditorModal
        file={tagModalFile}
        onClose={() => setTagModalFile(null)}
        onAddTag={addTagToFile}
        onRemoveTag={removeTagFromFile}
      />

      <TopicBinderModal
        folder={topicModalFolder}
        onClose={() => setTopicModalFolder(null)}
        onBind={bindFolderToTelegramTopic}
      />

      <TelegramShareModal
        file={shareModalFile}
        onClose={() => setShareModalFile(null)}
      />
    </div>
  );
};
