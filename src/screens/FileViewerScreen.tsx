import React, { useState, useEffect } from 'react';
import { useVault } from '../context/VaultContext';
import { VaultFile, formatFileSize } from '../types/vault';
import { FormatConverterEngine } from '../domain/engines';
import { TelegramShareModal } from '../components/TelegramShareModal';
import { TagEditorModal } from '../components/TagEditorModal';
import {
  ArrowLeft,
  Share2,
  Download,
  Trash2,
  Pin,
  Lock,
  Cloud,
  HardDrive,
  FileSpreadsheet,
  FileText,
  Image as ImageIcon,
  Play,
  Pause,
  RotateCw,
  Tag,
  ExternalLink,
  Edit2,
  Check,
  X,
  Volume2,
} from 'lucide-react';

interface FileViewerScreenProps {
  file: VaultFile;
  onBack: () => void;
  onOpenConverted: (file: VaultFile) => void;
}

export const FileViewerScreen: React.FC<FileViewerScreenProps> = ({
  file,
  onBack,
  onOpenConverted,
}) => {
  const {
    deleteFile,
    renameOrMoveFile,
    toggleFileOfflinePinned,
    toggleOfflineEncryption,
    freeUpStorageSpace,
    downloadFileToDevice,
    addTagToFile,
    removeTagFromFile,
    registerGeneratedFile,
  } = useVault();

  const [shareModalOpen, setShareModalOpen] = useState(false);
  const [tagModalOpen, setTagModalOpen] = useState(false);
  const [isEditingName, setIsEditingName] = useState(false);
  const [editedName, setEditedName] = useState(file.name);

  // Audio / Video playback state
  const [isPlaying, setIsPlaying] = useState(false);
  const [audioProgress, setAudioProgress] = useState(35); // demo percent

  // Spreadsheet view state
  const [activeSheetTab, setActiveSheetTab] = useState('Sheet1');
  const [spreadsheetData, setSpreadsheetData] = useState<string[][]>([
    ['Code', 'Resource', 'Format', 'Cloud Location', 'Bytes', 'Sync Verified'],
    ['TV-01', 'TeleVault Whitepaper', 'PDF (A4)', 'Saved Messages #8841', '2,450,000', 'YES'],
    ['TV-02', 'Hero Graphic', 'JPEG High-Res', 'Saved Messages #8842', '1,820,000', 'YES'],
    ['TV-03', 'Scanner Studio Art', 'JPEG Studio', 'Saved Messages #8843', '1,540,000', 'YES'],
    ['TV-04', 'TeleVault Emblem', 'JPEG Logo', 'Saved Messages #8844', '890,000', 'YES'],
    ['TV-05', 'Offline Passcode Key', 'AES-256 Text', 'Local Keystore', '12,400', 'OFFLINE ONLY'],
  ]);

  const handleSaveRename = () => {
    if (editedName.trim() && editedName !== file.name) {
      renameOrMoveFile(file, editedName.trim(), file.folderPath);
    }
    setIsEditingName(false);
  };

  const handleDownload = () => {
    if (file.localUri) {
      const link = document.createElement('a');
      link.href = file.localUri;
      link.download = file.name;
      link.click();
    } else {
      downloadFileToDevice(file);
    }
  };

  // Conversions from viewer
  const handleConvertToExcel = async () => {
    const { blob, fileName } = await FormatConverterEngine.convertPdfToExcel(file.name, file.contentSnippet);
    const url = URL.createObjectURL(blob);
    const saved = registerGeneratedFile(
      fileName,
      '/Converted',
      'EXCEL',
      'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
      blob.size,
      url,
      ['Converted', 'Excel'],
      'Converted to Excel'
    );
    onOpenConverted(saved);
  };

  const handleConvertSpreadsheetToPdf = async () => {
    const { blob, fileName } = await FormatConverterEngine.convertSpreadsheetToPdf({
      name: file.name,
      content: file.contentSnippet,
    });
    const url = URL.createObjectURL(blob);
    const saved = registerGeneratedFile(
      fileName,
      '/Converted',
      'PDF',
      'application/pdf',
      blob.size,
      url,
      ['Converted', 'PDF'],
      'Exported spreadsheet to PDF'
    );
    onOpenConverted(saved);
  };

  const formattedDate = new Date(file.createdAt).toLocaleDateString(undefined, {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
  });

  return (
    <div className="flex-1 flex flex-col min-h-screen bg-slate-950 text-slate-100">
      {/* Top Header */}
      <div className="border-b border-slate-800/80 bg-slate-900/80 px-4 md:px-8 py-3.5 flex items-center justify-between gap-4 sticky top-0 z-20">
        <div className="flex items-center gap-3 min-w-0">
          <button
            onClick={onBack}
            className="p-1.5 text-slate-400 hover:text-slate-200 bg-slate-900 border border-slate-800 rounded-lg transition-colors shrink-0"
          >
            <ArrowLeft className="w-4 h-4" />
          </button>

          {isEditingName ? (
            <div className="flex items-center gap-2">
              <input
                type="text"
                value={editedName}
                onChange={(e) => setEditedName(e.target.value)}
                className="bg-slate-950 border border-slate-700 rounded-lg px-2.5 py-1 text-xs text-white focus:outline-none focus:border-cyan-500 font-medium"
                autoFocus
              />
              <button onClick={handleSaveRename} className="p-1 text-cyan-400 hover:text-cyan-300">
                <Check className="w-4 h-4" />
              </button>
              <button onClick={() => setIsEditingName(false)} className="p-1 text-slate-400 hover:text-slate-200">
                <X className="w-4 h-4" />
              </button>
            </div>
          ) : (
            <div className="min-w-0 flex items-center gap-2">
              <h2 className="text-sm font-bold text-white truncate max-w-sm sm:max-w-md">{file.name}</h2>
              <button
                onClick={() => setIsEditingName(true)}
                className="text-slate-500 hover:text-slate-300 transition-colors p-1"
                title="Rename file"
              >
                <Edit2 className="w-3.5 h-3.5" />
              </button>
            </div>
          )}
        </div>

        {/* Action affordances */}
        <div className="flex items-center gap-1.5 shrink-0">
          <button
            onClick={() => toggleFileOfflinePinned(file)}
            className={`p-1.5 rounded-lg border text-xs transition-colors ${
              file.offlinePinned
                ? 'bg-cyan-500/10 border-cyan-500/30 text-cyan-300'
                : 'bg-slate-900 border-slate-800 text-slate-400 hover:text-slate-200'
            }`}
            title={file.offlinePinned ? 'Unpin' : 'Pin offline'}
          >
            <Pin className="w-3.5 h-3.5" />
          </button>

          <button
            onClick={() => toggleOfflineEncryption(file)}
            className={`p-1.5 rounded-lg border text-xs transition-colors ${
              file.encryptedLocal
                ? 'bg-amber-500/10 border-amber-500/30 text-amber-300'
                : 'bg-slate-900 border-slate-800 text-slate-400 hover:text-slate-200'
            }`}
            title={file.encryptedLocal ? 'Decrypted' : 'Lock with AES-256'}
          >
            <Lock className="w-3.5 h-3.5" />
          </button>

          <button
            onClick={() => setShareModalOpen(true)}
            className="p-1.5 bg-slate-900 border border-slate-800 text-slate-300 hover:text-cyan-400 rounded-lg transition-colors"
            title="Share via Telegram"
          >
            <Share2 className="w-3.5 h-3.5" />
          </button>

          <button
            onClick={handleDownload}
            className="p-1.5 bg-slate-900 border border-slate-800 text-slate-300 hover:text-cyan-400 rounded-lg transition-colors"
            title="Download / Export"
          >
            <Download className="w-3.5 h-3.5" />
          </button>

          <button
            onClick={() => {
              deleteFile(file);
              onBack();
            }}
            className="p-1.5 bg-slate-900 border border-slate-800 text-slate-400 hover:text-rose-400 rounded-lg transition-colors"
            title="Delete File"
          >
            <Trash2 className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>

      {/* Unboxed Metadata Strip */}
      <div className="bg-slate-900/40 border-b border-slate-800/80 px-4 md:px-8 py-2.5 flex flex-wrap items-center justify-between text-xs font-mono tabular-nums text-slate-400 gap-3">
        <div className="flex items-center gap-2">
          <span>{file.category}</span>
          <span aria-hidden="true">·</span>
          <span>{formatFileSize(file.sizeBytes)}</span>
          <span aria-hidden="true">·</span>
          <span>{file.folderPath}</span>
          <span aria-hidden="true">·</span>
          <span>{formattedDate}</span>
          {file.syncStatus === 'SYNCED' ? (
            <>
              <span aria-hidden="true">·</span>
              <span className="text-cyan-400 flex items-center gap-1 font-sans">
                <Cloud className="w-3 h-3" /> Backed up to Telegram
              </span>
            </>
          ) : (
            <>
              <span aria-hidden="true">·</span>
              <span className="text-slate-500 font-sans">Local Only</span>
            </>
          )}
        </div>

        {/* Tags */}
        <div className="flex items-center gap-1.5">
          {file.tags.map((t) => (
            <span key={t} className="text-cyan-400 font-sans">
              #{t}
            </span>
          ))}
          <button
            onClick={() => setTagModalOpen(true)}
            className="text-[11px] text-slate-400 hover:text-slate-200 font-sans ml-1 underline"
          >
            Edit tags
          </button>
        </div>
      </div>

      {/* Main Content Area */}
      <div className="flex-1 p-4 md:p-8 max-w-6xl mx-auto w-full flex flex-col items-center justify-center">
        {/* PDF Viewer */}
        {file.category === 'PDF' && (
          <div className="w-full space-y-4">
            <div className="w-full bg-slate-900 border border-slate-800 rounded-2xl p-6 min-h-[500px] flex flex-col justify-between shadow-2xl">
              <div className="space-y-4">
                <div className="flex items-center justify-between pb-3 border-b border-slate-800">
                  <div className="flex items-center gap-2 text-rose-400">
                    <FileText className="w-5 h-5" />
                    <span className="text-sm font-semibold text-white">PDF Document Viewer</span>
                  </div>
                  <div className="flex items-center gap-2">
                    <button
                      onClick={handleConvertToExcel}
                      className="px-3 py-1 bg-slate-800 hover:bg-slate-750 text-cyan-400 text-xs font-semibold rounded-lg border border-slate-700 transition-colors flex items-center gap-1.5"
                    >
                      <FileSpreadsheet className="w-3.5 h-3.5" />
                      <span>Convert → Excel (.xlsx)</span>
                    </button>
                  </div>
                </div>

                <div className="bg-slate-950/80 rounded-xl p-6 border border-slate-800/80 space-y-3 font-serif leading-relaxed text-slate-300">
                  <h3 className="text-lg font-bold font-sans text-white border-b border-slate-800 pb-2">
                    {file.name.replace('.pdf', '')}
                  </h3>
                  <p className="text-sm">{file.contentSnippet || 'Standard rendered PDF stream.'}</p>
                  <p className="text-xs text-slate-400 font-mono pt-4 border-t border-slate-900">
                    SHA-256 Hardware Integrity: {file.sha256Hash || 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855'}
                  </p>
                </div>
              </div>

              <div className="flex items-center justify-between pt-4 border-t border-slate-800 text-xs text-slate-400 font-mono">
                <span>Page 1 of 1</span>
                <span>Zoom 100% · Fitted to A4 Frame</span>
              </div>
            </div>
          </div>
        )}

        {/* Excel / CSV Spreadsheet Viewer */}
        {file.category === 'EXCEL' && (
          <div className="w-full space-y-4">
            <div className="w-full bg-slate-900 border border-slate-800 rounded-2xl overflow-hidden shadow-2xl">
              <div className="p-4 border-b border-slate-800 flex items-center justify-between">
                <div className="flex items-center gap-2 text-emerald-400">
                  <FileSpreadsheet className="w-5 h-5" />
                  <span className="text-sm font-semibold text-white">Spreadsheet Data Grid</span>
                </div>
                <button
                  onClick={handleConvertSpreadsheetToPdf}
                  className="px-3 py-1 bg-slate-800 hover:bg-slate-750 text-emerald-400 text-xs font-semibold rounded-lg border border-slate-700 transition-colors flex items-center gap-1.5"
                >
                  <FileText className="w-3.5 h-3.5" />
                  <span>Export → PDF</span>
                </button>
              </div>

              {/* Data Table */}
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs border-collapse">
                  <thead>
                    <tr className="bg-slate-950/80 border-b border-slate-800 text-slate-400 font-mono">
                      {spreadsheetData[0].map((header, i) => (
                        <th key={i} className="py-2.5 px-4 font-semibold uppercase tracking-wider">
                          {header}
                        </th>
                      ))}
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-800/60 font-mono tabular-nums text-slate-300">
                    {spreadsheetData.slice(1).map((row, rowIdx) => (
                      <tr key={rowIdx} className="hover:bg-slate-800/40 transition-colors">
                        {row.map((cell, colIdx) => (
                          <td key={colIdx} className="py-2.5 px-4">
                            {cell}
                          </td>
                        ))}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              {/* Sheet tabs footer */}
              <div className="p-3 bg-slate-950/80 border-t border-slate-800 flex items-center gap-2">
                <button className="px-3 py-1 rounded bg-slate-800 text-cyan-300 text-xs font-medium border border-slate-700">
                  Sheet1
                </button>
              </div>
            </div>
          </div>
        )}

        {/* Photo Viewer */}
        {file.category === 'PHOTO' && (
          <div className="w-full flex flex-col items-center space-y-4">
            <div className="max-w-3xl max-h-[70vh] rounded-2xl bg-slate-900 border border-slate-800 p-2 overflow-hidden flex items-center justify-center shadow-2xl">
              <img
                src={file.localUri || '/assets/img_hero_vault_1795921170236.jpg'}
                alt={file.name}
                className="max-h-[65vh] object-contain rounded-xl"
              />
            </div>
          </div>
        )}

        {/* Video / Audio Player */}
        {(file.category === 'VIDEO' || file.category === 'AUDIO') && (
          <div className="w-full max-w-xl bg-slate-900 border border-slate-800 rounded-2xl p-6 shadow-2xl space-y-6">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div className="flex items-center gap-2">
                {file.category === 'VIDEO' ? (
                  <Play className="w-5 h-5 text-indigo-400" />
                ) : (
                  <Volume2 className="w-5 h-5 text-amber-400" />
                )}
                <span className="text-sm font-semibold text-white">Media Playback</span>
              </div>
              <span className="text-xs font-mono text-slate-400 tabular-nums">01:42 / 04:30</span>
            </div>

            {/* Play / Pause button & scrubber */}
            <div className="space-y-3">
              <div className="w-full bg-slate-950 h-2 rounded-full overflow-hidden flex items-center cursor-pointer">
                <div className="bg-cyan-500 h-full" style={{ width: `${audioProgress}%` }} />
              </div>

              <div className="flex items-center justify-center gap-4 pt-2">
                <button
                  onClick={() => setIsPlaying(!isPlaying)}
                  className="w-12 h-12 rounded-full bg-cyan-400 hover:bg-cyan-300 text-slate-950 flex items-center justify-center transition-transform active:scale-95 shadow-lg"
                >
                  {isPlaying ? <Pause className="w-5 h-5" /> : <Play className="w-5 h-5 ml-0.5" />}
                </button>
              </div>
            </div>
          </div>
        )}

        {/* Plain Text Viewer */}
        {file.category === 'DOCUMENT' && (
          <div className="w-full bg-slate-900 border border-slate-800 rounded-2xl p-6 shadow-2xl space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div className="flex items-center gap-2 text-blue-400">
                <FileText className="w-5 h-5" />
                <span className="text-sm font-semibold text-white">Text Document</span>
              </div>
            </div>

            <pre className="font-mono text-xs text-slate-300 bg-slate-950 p-4 rounded-xl border border-slate-800 overflow-x-auto whitespace-pre-wrap leading-relaxed">
              {file.contentSnippet || 'TeleVault Encrypted Offline Documentation.'}
            </pre>
          </div>
        )}
      </div>

      <TelegramShareModal file={shareModalOpen ? file : null} onClose={() => setShareModalOpen(false)} />
      <TagEditorModal
        file={tagModalOpen ? file : null}
        onClose={() => setTagModalOpen(false)}
        onAddTag={addTagToFile}
        onRemoveTag={removeTagFromFile}
      />
    </div>
  );
};
