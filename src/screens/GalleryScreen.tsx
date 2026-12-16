import React, { useState, useMemo } from 'react';
import { useVault } from '../context/VaultContext';
import { VaultFile, formatFileSize } from '../types/vault';
import {
  Image as ImageIcon,
  Video,
  Music,
  Play,
  Pause,
  Volume2,
  Maximize2,
  Filter,
  Check,
  Download,
  Share2,
  Trash2,
  Pin,
  Lock,
  Cloud,
} from 'lucide-react';

interface GalleryScreenProps {
  onOpenFile: (file: VaultFile) => void;
}

export const GalleryScreen: React.FC<GalleryScreenProps> = ({ onOpenFile }) => {
  const { files, deleteFile, toggleFileOfflinePinned, downloadFileToDevice } = useVault();
  const [activeTab, setActiveTab] = useState<'ALL' | 'PHOTO' | 'VIDEO' | 'AUDIO'>('ALL');
  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set());

  // Filter media files
  const mediaFiles = useMemo(() => {
    return files.filter((f) => {
      if (f.category !== 'PHOTO' && f.category !== 'VIDEO' && f.category !== 'AUDIO') return false;
      if (activeTab !== 'ALL' && f.category !== activeTab) return false;
      return true;
    });
  }, [files, activeTab]);

  const toggleSelect = (id: string, e: React.MouseEvent) => {
    e.stopPropagation();
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const handleSelectAll = () => {
    if (selectedIds.size === mediaFiles.length) {
      setSelectedIds(new Set());
    } else {
      setSelectedIds(new Set(mediaFiles.map((m) => m.id)));
    }
  };

  const handleDeleteSelected = () => {
    const toDelete = files.filter((f) => selectedIds.has(f.id));
    toDelete.forEach((f) => deleteFile(f));
    setSelectedIds(new Set());
  };

  return (
    <div className="flex-1 flex flex-col min-h-screen bg-slate-950 text-slate-100 pb-20 md:pb-8">
      {/* Top Media Bar */}
      <div className="border-b border-slate-800/80 bg-slate-900/50 px-4 md:px-8 py-4 flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-bold text-white">Media Gallery</h2>
          <p className="text-xs text-slate-400">
            {mediaFiles.length} photos, videos & audio tracks in vault
          </p>
        </div>

        {/* Tab Switcher */}
        <div className="flex items-center gap-1 p-1 bg-slate-900 border border-slate-800 rounded-xl">
          {[
            { id: 'ALL', label: 'All Media' },
            { id: 'PHOTO', label: 'Photos' },
            { id: 'VIDEO', label: 'Videos' },
            { id: 'AUDIO', label: 'Audio' },
          ].map((tab) => {
            const isActive = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                onClick={() => setActiveTab(tab.id as any)}
                className={`px-3 py-1 text-xs font-medium rounded-lg transition-colors whitespace-nowrap ${
                  isActive
                    ? 'bg-slate-800 text-cyan-400 font-semibold shadow-sm'
                    : 'text-slate-400 hover:text-slate-200'
                }`}
              >
                {tab.label}
              </button>
            );
          })}
        </div>

        {/* Batch actions if selected */}
        {selectedIds.size > 0 && (
          <div className="flex items-center gap-2">
            <span className="text-xs text-cyan-400 font-medium">
              {selectedIds.size} selected
            </span>
            <button
              onClick={handleDeleteSelected}
              className="p-1.5 text-rose-400 hover:bg-rose-500/10 rounded-lg transition-colors"
              title="Delete Selected"
            >
              <Trash2 className="w-4 h-4" />
            </button>
          </div>
        )}
      </div>

      <div className="p-4 md:p-8 max-w-7xl mx-auto w-full space-y-6">
        {mediaFiles.length === 0 ? (
          <div className="text-center py-20 bg-slate-900/30 border border-dashed border-slate-800 rounded-2xl">
            <ImageIcon className="w-12 h-12 mx-auto text-slate-600 mb-3" />
            <h4 className="text-sm font-semibold text-slate-300 mb-1">No media in this category</h4>
            <p className="text-xs text-slate-500">
              Import camera photos, video walkthroughs, or voice recordings from the Explorer.
            </p>
          </div>
        ) : (
          <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 gap-3.5">
            {mediaFiles.map((item) => {
              const isSelected = selectedIds.has(item.id);
              const isPhoto = item.category === 'PHOTO';
              const isVideo = item.category === 'VIDEO';
              const isAudio = item.category === 'AUDIO';

              return (
                <div
                  key={item.id}
                  onClick={() => onOpenFile(item)}
                  className={`group relative rounded-xl overflow-hidden bg-slate-900 border transition-all cursor-pointer aspect-square ${
                    isSelected ? 'ring-2 ring-cyan-400 border-cyan-400' : 'border-slate-800 hover:border-slate-700'
                  }`}
                >
                  {/* Visual Content */}
                  {isPhoto && item.localUri ? (
                    <img
                      src={item.localUri}
                      alt={item.name}
                      className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-300"
                    />
                  ) : isVideo ? (
                    <div className="w-full h-full bg-slate-950 flex flex-col items-center justify-center text-indigo-400 p-2">
                      <div className="w-10 h-10 rounded-full bg-indigo-500/10 border border-indigo-500/20 flex items-center justify-center mb-1 group-hover:scale-110 transition-transform">
                        <Play className="w-5 h-5 ml-0.5" />
                      </div>
                      <span className="text-[10px] text-slate-400 font-mono">Video Clip</span>
                    </div>
                  ) : isAudio ? (
                    <div className="w-full h-full bg-slate-950 flex flex-col items-center justify-center text-amber-400 p-2">
                      <div className="w-10 h-10 rounded-full bg-amber-500/10 border border-amber-500/20 flex items-center justify-center mb-1 group-hover:scale-110 transition-transform">
                        <Music className="w-5 h-5" />
                      </div>
                      <span className="text-[10px] text-slate-400 font-mono">Audio Track</span>
                    </div>
                  ) : (
                    <div className="w-full h-full bg-slate-950 flex items-center justify-center text-cyan-400">
                      <ImageIcon className="w-8 h-8 opacity-40" />
                    </div>
                  )}

                  {/* Gradient Scrim for readable title */}
                  <div className="absolute inset-x-0 bottom-0 bg-gradient-to-t from-black/80 via-black/40 to-transparent p-2.5 pt-6 flex flex-col justify-end">
                    <p className="text-xs font-medium text-white truncate drop-shadow-sm">{item.name}</p>
                    <div className="flex items-center gap-1.5 text-[10px] text-slate-300 font-mono tabular-nums mt-0.5">
                      <span>{formatFileSize(item.sizeBytes)}</span>
                      {item.syncStatus === 'SYNCED' && (
                        <>
                          <span aria-hidden="true">·</span>
                          <Cloud className="w-3 h-3 text-cyan-300 inline" />
                        </>
                      )}
                    </div>
                  </div>

                  {/* Multi-select check overlay */}
                  <button
                    onClick={(e) => toggleSelect(item.id, e)}
                    className={`absolute top-2 left-2 w-6 h-6 rounded-md flex items-center justify-center transition-all ${
                      isSelected
                        ? 'bg-cyan-500 text-slate-950'
                        : 'bg-black/40 text-transparent hover:text-white border border-white/20'
                    }`}
                  >
                    <Check className="w-3.5 h-3.5" />
                  </button>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
};
