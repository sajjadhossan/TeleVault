import React, { useState } from 'react';
import { useVault } from '../context/VaultContext';
import { VaultFile, formatFileSize, FileCategory } from '../types/vault';
import {
  ArrowLeft,
  HardDrive,
  Pin,
  Trash2,
  Download,
  CheckCircle2,
  Image,
  Video,
  FileText,
  Lock,
  Cloud,
} from 'lucide-react';

interface OfflineCacheManagerScreenProps {
  onOpenFile: (file: VaultFile) => void;
  onBack: () => void;
}

export const OfflineCacheManagerScreen: React.FC<OfflineCacheManagerScreenProps> = ({
  onOpenFile,
  onBack,
}) => {
  const {
    files,
    storageUsageReport,
    freeUpStorageSpace,
    toggleFileOfflinePinned,
    downloadAllPinnedFiles,
    downloadFileToDevice,
  } = useVault();

  const [activeFilter, setActiveFilter] = useState<'ALL' | 'PINNED' | 'UNPINNED'>('ALL');
  const [preservePinned, setPreservePinned] = useState(true);

  const displayFiles = files.filter((f) => {
    if (activeFilter === 'PINNED') return f.offlinePinned;
    if (activeFilter === 'UNPINNED') return !f.offlinePinned;
    return true;
  });

  const totalLocal = storageUsageReport.syncedLocalBytes + storageUsageReport.localOnlyBytes;

  return (
    <div className="flex-1 flex flex-col min-h-screen bg-slate-950 text-slate-100 pb-20 md:pb-8">
      {/* Header */}
      <div className="border-b border-slate-800/80 bg-slate-900/50 px-4 md:px-8 py-3.5 flex items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <button
            onClick={onBack}
            className="p-1.5 text-slate-400 hover:text-slate-200 bg-slate-900 border border-slate-800 rounded-lg transition-colors"
          >
            <ArrowLeft className="w-4 h-4" />
          </button>
          <div>
            <h2 className="text-base font-bold text-white flex items-center gap-2">
              <HardDrive className="w-4 h-4 text-cyan-400" />
              <span>Offline Cache & Priority Manager</span>
            </h2>
            <p className="text-xs text-slate-400">
              Pin critical documents for instant offline access and clear cached cloud copies
            </p>
          </div>
        </div>

        <button
          onClick={downloadAllPinnedFiles}
          className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-slate-950 bg-cyan-400 hover:bg-cyan-300 rounded-lg transition-colors shadow-sm"
        >
          <Download className="w-3.5 h-3.5" />
          <span>Cache All Pinned Files</span>
        </button>
      </div>

      <div className="p-4 md:p-8 max-w-7xl mx-auto w-full space-y-6">
        {/* Storage Overview Card */}
        <div className="p-6 rounded-2xl bg-slate-900/80 border border-slate-800 shadow-xl space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <h3 className="text-sm font-bold text-white">Device Cache Storage</h3>
              <p className="text-xs text-slate-400 mt-0.5">
                {formatFileSize(storageUsageReport.syncedLocalBytes)} of synced cache can be safely removed without losing data in Telegram Cloud
              </p>
            </div>

            <button
              onClick={() => freeUpStorageSpace(null, preservePinned, null)}
              className="px-4 py-2 bg-rose-500/10 hover:bg-rose-500/20 text-rose-400 border border-rose-500/30 rounded-xl text-xs font-semibold transition-colors flex items-center gap-2"
            >
              <Trash2 className="w-4 h-4" />
              <span>Free Up {formatFileSize(storageUsageReport.syncedLocalBytes)} Cache</span>
            </button>
          </div>

          {/* Progress bar */}
          <div className="h-3 w-full bg-slate-950 rounded-full overflow-hidden flex ring-1 ring-slate-800">
            <div
              className="bg-cyan-500 h-full transition-all"
              style={{ width: totalLocal > 0 ? `${(storageUsageReport.syncedLocalBytes / totalLocal) * 100}%` : '0%' }}
            />
            <div
              className="bg-amber-500 h-full transition-all"
              style={{ width: totalLocal > 0 ? `${(storageUsageReport.localOnlyBytes / totalLocal) * 100}%` : '0%' }}
            />
          </div>

          {/* Category Cleaners */}
          <div className="flex flex-wrap items-center gap-3 pt-2 text-xs">
            <span className="text-slate-400 font-medium">Clear Cache by Category:</span>
            <button
              onClick={() => freeUpStorageSpace(null, preservePinned, 'PHOTO')}
              className="px-2.5 py-1 bg-slate-800 hover:bg-slate-750 text-slate-300 rounded-lg border border-slate-700 transition-colors flex items-center gap-1.5"
            >
              <Image className="w-3.5 h-3.5 text-cyan-400" />
              <span>Photos</span>
            </button>
            <button
              onClick={() => freeUpStorageSpace(null, preservePinned, 'VIDEO')}
              className="px-2.5 py-1 bg-slate-800 hover:bg-slate-750 text-slate-300 rounded-lg border border-slate-700 transition-colors flex items-center gap-1.5"
            >
              <Video className="w-3.5 h-3.5 text-indigo-400" />
              <span>Videos</span>
            </button>
            <button
              onClick={() => freeUpStorageSpace(null, preservePinned, 'DOCUMENT')}
              className="px-2.5 py-1 bg-slate-800 hover:bg-slate-750 text-slate-300 rounded-lg border border-slate-700 transition-colors flex items-center gap-1.5"
            >
              <FileText className="w-3.5 h-3.5 text-emerald-400" />
              <span>Documents</span>
            </button>

            <label className="ml-auto flex items-center gap-2 cursor-pointer text-slate-300">
              <input
                type="checkbox"
                checked={preservePinned}
                onChange={(e) => setPreservePinned(e.target.checked)}
                className="w-3.5 h-3.5 rounded border-slate-700 text-cyan-500 focus:ring-cyan-500 bg-slate-900"
              />
              <Pin className="w-3 h-3 text-cyan-400" />
              <span>Preserve Pinned Files</span>
            </label>
          </div>
        </div>

        {/* Filter Segmented Control */}
        <div className="flex items-center gap-2">
          {[
            { id: 'ALL', label: 'All Files' },
            { id: 'PINNED', label: '📌 Pinned for Offline' },
            { id: 'UNPINNED', label: 'Cloud Only / Unpinned' },
          ].map((tab) => (
            <button
              key={tab.id}
              onClick={() => setActiveFilter(tab.id as any)}
              className={`px-3 py-1.5 rounded-lg text-xs font-medium border transition-colors ${
                activeFilter === tab.id
                  ? 'bg-cyan-500/10 border-cyan-500/40 text-cyan-300'
                  : 'bg-slate-900 border-slate-800 text-slate-400 hover:text-slate-200'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        {/* File Table / List */}
        <div className="space-y-2">
          {displayFiles.map((file) => {
            const isLocal = Boolean(file.localUri);
            return (
              <div
                key={file.id}
                className="flex items-center justify-between p-3.5 rounded-xl bg-slate-900/60 border border-slate-800 hover:border-slate-700 transition-colors"
              >
                <div className="flex items-center gap-3 min-w-0 cursor-pointer" onClick={() => onOpenFile(file)}>
                  <div className="w-9 h-9 rounded-lg bg-slate-950 border border-slate-800 flex items-center justify-center text-slate-400 shrink-0">
                    <FileText className="w-4 h-4" />
                  </div>
                  <div className="min-w-0">
                    <p className="text-xs font-semibold text-slate-200 truncate">{file.name}</p>
                    <div className="flex items-center gap-2 text-[11px] text-slate-400 font-mono tabular-nums mt-0.5">
                      <span>{formatFileSize(file.sizeBytes)}</span>
                      <span aria-hidden="true">·</span>
                      <span>{file.folderPath}</span>
                      <span aria-hidden="true">·</span>
                      <span className={isLocal ? 'text-emerald-400' : 'text-slate-500'}>
                        {isLocal ? 'Available Offline' : 'Cloud Only'}
                      </span>
                    </div>
                  </div>
                </div>

                <div className="flex items-center gap-2 shrink-0">
                  <button
                    onClick={() => toggleFileOfflinePinned(file)}
                    className={`p-1.5 rounded-lg border text-xs transition-colors flex items-center gap-1.5 ${
                      file.offlinePinned
                        ? 'bg-cyan-500/10 border-cyan-500/40 text-cyan-300 font-medium'
                        : 'bg-slate-900 border-slate-800 text-slate-400 hover:text-slate-200'
                    }`}
                  >
                    <Pin className="w-3.5 h-3.5" />
                    <span className="hidden sm:inline">{file.offlinePinned ? 'Pinned' : 'Pin'}</span>
                  </button>

                  {isLocal ? (
                    <button
                      onClick={() => freeUpStorageSpace(file, false, null)}
                      className="px-2.5 py-1 text-slate-400 hover:text-rose-400 bg-slate-900 hover:bg-rose-500/10 border border-slate-800 rounded-lg text-xs transition-colors"
                      title="Clear local copy (keep in cloud)"
                    >
                      Clear Cache
                    </button>
                  ) : (
                    <button
                      onClick={() => downloadFileToDevice(file)}
                      className="px-2.5 py-1 text-cyan-400 hover:text-cyan-300 bg-cyan-950/40 border border-cyan-800/40 rounded-lg text-xs transition-colors flex items-center gap-1"
                    >
                      <Download className="w-3 h-3" />
                      <span>Download</span>
                    </button>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
};
