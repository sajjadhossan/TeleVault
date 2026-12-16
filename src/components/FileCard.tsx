import React from 'react';
import { VaultFile, formatFileSize } from '../types/vault';
import {
  FileText,
  FileSpreadsheet,
  Image as ImageIcon,
  Video,
  Music,
  File,
  Lock,
  Pin,
  Cloud,
  HardDrive,
  MoreVertical,
  Share2,
  Trash2,
  Eye,
  Tag,
} from 'lucide-react';

interface FileCardProps {
  file: VaultFile;
  onOpen: (file: VaultFile) => void;
  onTogglePin: (file: VaultFile) => void;
  onToggleEncrypt: (file: VaultFile) => void;
  onShare: (file: VaultFile) => void;
  onDelete: (file: VaultFile) => void;
  onEditTags: (file: VaultFile) => void;
  layout?: 'grid' | 'list';
}

export const FileCard: React.FC<FileCardProps> = ({
  file,
  onOpen,
  onTogglePin,
  onToggleEncrypt,
  onShare,
  onDelete,
  onEditTags,
  layout = 'grid',
}) => {
  const getFileIcon = () => {
    switch (file.category) {
      case 'PDF':
        return <FileText className="w-5 h-5 text-rose-400" />;
      case 'EXCEL':
        return <FileSpreadsheet className="w-5 h-5 text-emerald-400" />;
      case 'PHOTO':
        return <ImageIcon className="w-5 h-5 text-cyan-400" />;
      case 'VIDEO':
        return <Video className="w-5 h-5 text-indigo-400" />;
      case 'AUDIO':
        return <Music className="w-5 h-5 text-amber-400" />;
      case 'DOCUMENT':
        return <FileText className="w-5 h-5 text-blue-400" />;
      default:
        return <File className="w-5 h-5 text-slate-400" />;
    }
  };

  const isCloudOnly = Boolean(file.telegramFileId) && !file.localUri;
  const formattedDate = new Date(file.createdAt).toLocaleDateString(undefined, {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
  });

  if (layout === 'list') {
    return (
      <div className="group flex items-center justify-between p-3 rounded-xl bg-slate-900/60 hover:bg-slate-900 border border-slate-800/80 hover:border-slate-700 transition-all">
        <div className="flex items-center gap-3 min-w-0 flex-1 cursor-pointer" onClick={() => onOpen(file)}>
          <div className="w-10 h-10 rounded-lg bg-slate-950 border border-slate-800/80 flex items-center justify-center shrink-0 overflow-hidden">
            {file.localUri && file.category === 'PHOTO' ? (
              <img src={file.localUri} alt={file.name} className="w-full h-full object-cover" />
            ) : (
              getFileIcon()
            )}
          </div>
          <div className="min-w-0 flex-1">
            <h4 className="text-xs font-semibold text-slate-200 truncate group-hover:text-cyan-300 transition-colors">
              {file.name}
            </h4>
            {/* Clean unboxed metadata with typographic separators */}
            <div className="flex items-center gap-2 text-[11px] text-slate-400 font-mono tabular-nums mt-0.5">
              <span>{formatFileSize(file.sizeBytes)}</span>
              <span aria-hidden="true">·</span>
              <span>{file.category}</span>
              <span aria-hidden="true">·</span>
              <span>{formattedDate}</span>
              {file.tags.length > 0 && (
                <>
                  <span aria-hidden="true">·</span>
                  <span className="text-cyan-400/80">#{file.tags[0]}</span>
                </>
              )}
            </div>
          </div>
        </div>

        {/* Status Indicators & Actions */}
        <div className="flex items-center gap-1.5 shrink-0 ml-3">
          {file.offlinePinned && (
            <span title="Pinned offline">
              <Pin className="w-3.5 h-3.5 text-cyan-400" />
            </span>
          )}
          {file.encryptedLocal && (
            <span title="AES-256 Encrypted">
              <Lock className="w-3.5 h-3.5 text-amber-400" />
            </span>
          )}
          {file.syncStatus === 'SYNCED' ? (
            <span title="Backed up to Telegram">
              <Cloud className="w-3.5 h-3.5 text-cyan-400/70" />
            </span>
          ) : (
            <span title="Local only">
              <HardDrive className="w-3.5 h-3.5 text-slate-500" />
            </span>
          )}

          <div className="flex items-center gap-1 opacity-80 group-hover:opacity-100 transition-opacity ml-2">
            <button
              onClick={() => onShare(file)}
              className="p-1.5 text-slate-400 hover:text-cyan-400 rounded-lg hover:bg-slate-800 transition-colors"
              title="Share to Telegram"
            >
              <Share2 className="w-3.5 h-3.5" />
            </button>
            <button
              onClick={() => onEditTags(file)}
              className="p-1.5 text-slate-400 hover:text-slate-200 rounded-lg hover:bg-slate-800 transition-colors"
              title="Edit tags"
            >
              <Tag className="w-3.5 h-3.5" />
            </button>
            <button
              onClick={() => onDelete(file)}
              className="p-1.5 text-slate-400 hover:text-rose-400 rounded-lg hover:bg-slate-800 transition-colors"
              title="Delete file"
            >
              <Trash2 className="w-3.5 h-3.5" />
            </button>
          </div>
        </div>
      </div>
    );
  }

  // Grid Layout
  return (
    <div className="group relative flex flex-col justify-between p-3.5 rounded-2xl bg-slate-900/70 hover:bg-slate-900 border border-slate-800/80 hover:border-slate-700/90 transition-all hover:shadow-xl">
      <div>
        {/* Preview Container */}
        <div
          onClick={() => onOpen(file)}
          className="w-full h-32 rounded-xl bg-slate-950/80 border border-slate-800/70 flex items-center justify-center overflow-hidden mb-3 cursor-pointer group-hover:border-slate-700 transition-colors relative"
        >
          {file.localUri && file.category === 'PHOTO' ? (
            <img src={file.localUri} alt={file.name} className="w-full h-full object-cover transition-transform duration-300 group-hover:scale-105" />
          ) : (
            <div className="p-4 flex flex-col items-center justify-center text-center">
              {getFileIcon()}
              {file.contentSnippet && (
                <p className="text-[10px] text-slate-500 line-clamp-2 mt-2 font-mono">
                  {file.contentSnippet}
                </p>
              )}
            </div>
          )}

          {/* Top badges */}
          <div className="absolute top-2 left-2 flex items-center gap-1.5">
            {file.encryptedLocal && (
              <span className="p-1 rounded-md bg-amber-950/80 text-amber-400 border border-amber-800/60" title="AES-256 Encrypted">
                <Lock className="w-3 h-3" />
              </span>
            )}
            {file.offlinePinned && (
              <span className="p-1 rounded-md bg-cyan-950/80 text-cyan-400 border border-cyan-800/60" title="Pinned offline">
                <Pin className="w-3 h-3" />
              </span>
            )}
          </div>

          <div className="absolute top-2 right-2">
            {file.syncStatus === 'SYNCED' ? (
              <span className="p-1 rounded-md bg-slate-950/80 text-cyan-400/80 border border-slate-800" title="Telegram Cloud Synced">
                <Cloud className="w-3 h-3" />
              </span>
            ) : (
              <span className="p-1 rounded-md bg-slate-950/80 text-slate-500 border border-slate-800" title="Local only">
                <HardDrive className="w-3 h-3" />
              </span>
            )}
          </div>
        </div>

        {/* Title */}
        <h4
          onClick={() => onOpen(file)}
          className="text-xs font-semibold text-slate-100 truncate group-hover:text-cyan-300 transition-colors cursor-pointer"
          title={file.name}
        >
          {file.name}
        </h4>

        {/* Clean Unboxed Metadata */}
        <div className="flex items-center gap-1.5 text-[11px] text-slate-400 font-mono tabular-nums mt-1">
          <span>{formatFileSize(file.sizeBytes)}</span>
          <span aria-hidden="true">·</span>
          <span>{formattedDate}</span>
        </div>

        {/* Tags */}
        {file.tags.length > 0 && (
          <div className="flex flex-wrap gap-1 mt-2">
            {file.tags.slice(0, 2).map((tag) => (
              <span key={tag} className="text-[10px] text-cyan-400/80">
                #{tag}
              </span>
            ))}
            {file.tags.length > 2 && (
              <span className="text-[10px] text-slate-500">+{file.tags.length - 2}</span>
            )}
          </div>
        )}
      </div>

      {/* Action Bar */}
      <div className="flex items-center justify-between pt-3 mt-3 border-t border-slate-800/60">
        <button
          onClick={() => onTogglePin(file)}
          className={`p-1.5 rounded-lg text-xs transition-colors ${
            file.offlinePinned
              ? 'text-cyan-400 bg-cyan-950/40'
              : 'text-slate-400 hover:text-slate-200 hover:bg-slate-800'
          }`}
          title={file.offlinePinned ? 'Unpin from offline' : 'Pin for offline priority'}
        >
          <Pin className="w-3.5 h-3.5" />
        </button>

        <button
          onClick={() => onToggleEncrypt(file)}
          className={`p-1.5 rounded-lg text-xs transition-colors ${
            file.encryptedLocal
              ? 'text-amber-400 bg-amber-950/40'
              : 'text-slate-400 hover:text-slate-200 hover:bg-slate-800'
          }`}
          title={file.encryptedLocal ? 'Decrypt file' : 'Lock with AES-256 encryption'}
        >
          <Lock className="w-3.5 h-3.5" />
        </button>

        <button
          onClick={() => onShare(file)}
          className="p-1.5 text-slate-400 hover:text-cyan-400 rounded-lg hover:bg-slate-800 transition-colors"
          title="Share via Telegram"
        >
          <Share2 className="w-3.5 h-3.5" />
        </button>

        <button
          onClick={() => onEditTags(file)}
          className="p-1.5 text-slate-400 hover:text-slate-200 rounded-lg hover:bg-slate-800 transition-colors"
          title="Manage Tags"
        >
          <Tag className="w-3.5 h-3.5" />
        </button>

        <button
          onClick={() => onDelete(file)}
          className="p-1.5 text-slate-400 hover:text-rose-400 rounded-lg hover:bg-slate-800 transition-colors"
          title="Delete file"
        >
          <Trash2 className="w-3.5 h-3.5" />
        </button>
      </div>
    </div>
  );
};
