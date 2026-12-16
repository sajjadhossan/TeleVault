import React, { useState } from 'react';
import { useVault } from '../context/VaultContext';
import {
  X,
  HardDrive,
  Cloud,
  CheckCircle2,
  Trash2,
  Image,
  Video,
  FileText,
  Pin,
} from 'lucide-react';
import { formatFileSize, FileCategory } from '../types/vault';

interface StorageCleanerModalProps {
  isOpen: boolean;
  onClose: () => void;
}

export const StorageCleanerModal: React.FC<StorageCleanerModalProps> = ({ isOpen, onClose }) => {
  const { storageUsageReport, freeUpStorageSpace } = useVault();
  const [preservePinned, setPreservePinned] = useState(true);

  if (!isOpen) return null;

  const totalLocal = storageUsageReport.syncedLocalBytes + storageUsageReport.localOnlyBytes;
  const canFree = storageUsageReport.syncedLocalBytes;

  const handleFreeAll = () => {
    freeUpStorageSpace(null, preservePinned, null);
    onClose();
  };

  const handleFreeCategory = (cat: FileCategory) => {
    freeUpStorageSpace(null, preservePinned, cat);
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/70 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="w-full max-w-lg bg-slate-900 border border-slate-800 rounded-2xl p-6 shadow-2xl space-y-6">
        {/* Header */}
        <div className="flex items-center justify-between pb-3 border-b border-slate-800">
          <div className="flex items-center gap-2.5">
            <div className="w-9 h-9 rounded-xl bg-cyan-500/10 border border-cyan-500/20 flex items-center justify-center text-cyan-400">
              <HardDrive className="w-5 h-5" />
            </div>
            <div>
              <h3 className="text-base font-semibold text-white">Storage Optimizer</h3>
              <p className="text-xs text-slate-400">Free up local device cache safely</p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="p-1.5 text-slate-400 hover:text-slate-200 rounded-lg hover:bg-slate-800 transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Usage Breakdown Bar */}
        <div className="space-y-2">
          <div className="flex items-center justify-between text-xs font-mono">
            <span className="text-slate-400">Device Storage Used</span>
            <span className="text-white font-semibold tabular-nums">{formatFileSize(totalLocal)}</span>
          </div>

          <div className="h-3 w-full bg-slate-950 rounded-full overflow-hidden flex ring-1 ring-slate-800">
            {/* Synced / Cache */}
            <div
              className="bg-cyan-500 h-full transition-all"
              style={{
                width: totalLocal > 0 ? `${(storageUsageReport.syncedLocalBytes / totalLocal) * 100}%` : '0%',
              }}
              title={`Synced Local Cache: ${formatFileSize(storageUsageReport.syncedLocalBytes)}`}
            />
            {/* Local Only */}
            <div
              className="bg-amber-500 h-full transition-all"
              style={{
                width: totalLocal > 0 ? `${(storageUsageReport.localOnlyBytes / totalLocal) * 100}%` : '0%',
              }}
              title={`Local Only: ${formatFileSize(storageUsageReport.localOnlyBytes)}`}
            />
          </div>

          {/* Legend */}
          <div className="grid grid-cols-2 gap-2 pt-2 text-xs">
            <div className="p-2.5 rounded-lg bg-slate-950/60 border border-slate-800">
              <div className="flex items-center gap-1.5 text-cyan-400 font-medium mb-1">
                <span className="w-2 h-2 rounded-full bg-cyan-400" />
                <span>Synced (Safe to Clear)</span>
              </div>
              <p className="font-mono text-sm text-white tabular-nums">
                {formatFileSize(storageUsageReport.syncedLocalBytes)}
              </p>
              <p className="text-[11px] text-slate-500 mt-0.5">Backed up to Telegram</p>
            </div>

            <div className="p-2.5 rounded-lg bg-slate-950/60 border border-slate-800">
              <div className="flex items-center gap-1.5 text-amber-400 font-medium mb-1">
                <span className="w-2 h-2 rounded-full bg-amber-400" />
                <span>Local Only</span>
              </div>
              <p className="font-mono text-sm text-white tabular-nums">
                {formatFileSize(storageUsageReport.localOnlyBytes)}
              </p>
              <p className="text-[11px] text-slate-500 mt-0.5">Not yet in cloud</p>
            </div>
          </div>
        </div>

        {/* Preserve pinned option */}
        <label className="flex items-center gap-3 p-3 rounded-xl bg-slate-950/40 border border-slate-800/80 cursor-pointer hover:bg-slate-950/80 transition-colors">
          <input
            type="checkbox"
            checked={preservePinned}
            onChange={(e) => setPreservePinned(e.target.checked)}
            className="w-4 h-4 rounded border-slate-700 text-cyan-500 focus:ring-cyan-500 bg-slate-900"
          />
          <div className="flex-1">
            <div className="flex items-center gap-1.5 text-xs font-medium text-slate-200">
              <Pin className="w-3.5 h-3.5 text-cyan-400" />
              <span>Preserve Offline Pinned Files</span>
            </div>
            <p className="text-[11px] text-slate-400 mt-0.5">
              Keep prioritized documents and photos stored locally for offline speed
            </p>
          </div>
        </label>

        {/* Free Space CTAs */}
        <div className="space-y-3">
          <button
            onClick={handleFreeAll}
            disabled={canFree === 0}
            className="w-full py-2.5 px-4 bg-cyan-500 hover:bg-cyan-400 disabled:opacity-50 disabled:hover:bg-cyan-500 text-slate-950 font-semibold text-xs rounded-xl shadow-lg transition-colors flex items-center justify-center gap-2"
          >
            <Trash2 className="w-4 h-4" />
            <span>Free Up {formatFileSize(canFree)} (Clear Synced Cache)</span>
          </button>

          <div className="flex items-center gap-2 pt-1">
            <button
              onClick={() => handleFreeCategory('PHOTO')}
              className="flex-1 py-1.5 px-2 bg-slate-800 hover:bg-slate-750 text-slate-300 text-xs font-medium rounded-lg transition-colors flex items-center justify-center gap-1.5"
            >
              <Image className="w-3.5 h-3.5 text-slate-400" />
              <span>Photos</span>
            </button>
            <button
              onClick={() => handleFreeCategory('VIDEO')}
              className="flex-1 py-1.5 px-2 bg-slate-800 hover:bg-slate-750 text-slate-300 text-xs font-medium rounded-lg transition-colors flex items-center justify-center gap-1.5"
            >
              <Video className="w-3.5 h-3.5 text-slate-400" />
              <span>Videos</span>
            </button>
            <button
              onClick={() => handleFreeCategory('DOCUMENT')}
              className="flex-1 py-1.5 px-2 bg-slate-800 hover:bg-slate-750 text-slate-300 text-xs font-medium rounded-lg transition-colors flex items-center justify-center gap-1.5"
            >
              <FileText className="w-3.5 h-3.5 text-slate-400" />
              <span>Docs</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
