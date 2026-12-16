import React, { useState } from 'react';
import { VaultFile, TelegramChatTarget } from '../types/vault';
import { useVault } from '../context/VaultContext';
import { X, Send, EyeOff, ShieldCheck, Check } from 'lucide-react';

interface TelegramShareModalProps {
  file: VaultFile | null;
  onClose: () => void;
}

export const TelegramShareModal: React.FC<TelegramShareModalProps> = ({ file, onClose }) => {
  const { shareableChats, shareFileToTelegramChat } = useVault();
  const [selectedChatId, setSelectedChatId] = useState<number>(777000); // default Saved Messages
  const [hideForwardHeader, setHideForwardHeader] = useState(false);

  if (!file) return null;

  const handleShare = () => {
    const target = shareableChats.find((c) => c.id === selectedChatId) || shareableChats[0];
    shareFileToTelegramChat(file, target, hideForwardHeader);
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="w-full max-w-sm bg-slate-900 border border-slate-800 rounded-2xl p-5 shadow-2xl space-y-4">
        <div className="flex items-center justify-between pb-2 border-b border-slate-800">
          <div className="flex items-center gap-2">
            <Send className="w-4 h-4 text-cyan-400" />
            <h3 className="text-sm font-semibold text-white">Share via Telegram</h3>
          </div>
          <button onClick={onClose} className="p-1 text-slate-400 hover:text-slate-200 rounded-lg">
            <X className="w-4 h-4" />
          </button>
        </div>

        <p className="text-xs text-slate-300 truncate font-medium">
          {file.name}
        </p>

        {/* Destination Chats */}
        <div className="space-y-1.5 max-h-48 overflow-y-auto">
          {shareableChats.map((chat) => {
            const isSelected = selectedChatId === chat.id;
            return (
              <button
                key={chat.id}
                onClick={() => setSelectedChatId(chat.id)}
                className={`w-full flex items-center justify-between p-2.5 rounded-xl border text-left transition-colors ${
                  isSelected
                    ? 'bg-cyan-500/10 border-cyan-500/40 text-cyan-200'
                    : 'bg-slate-950/40 border-slate-800/80 hover:bg-slate-800 text-slate-300'
                }`}
              >
                <div>
                  <p className="text-xs font-medium">{chat.title}</p>
                  <p className="text-[10px] text-slate-500 capitalize">{chat.type.replace('_', ' ')}</p>
                </div>
                {isSelected && <Check className="w-4 h-4 text-cyan-400" />}
              </button>
            );
          })}
        </div>

        {/* Hide Forward Header Option */}
        <label className="flex items-center gap-2.5 p-2 rounded-lg bg-slate-950/40 border border-slate-800/80 cursor-pointer text-xs text-slate-300">
          <input
            type="checkbox"
            checked={hideForwardHeader}
            onChange={(e) => setHideForwardHeader(e.target.checked)}
            className="w-3.5 h-3.5 rounded border-slate-700 text-cyan-500 focus:ring-cyan-500 bg-slate-900"
          />
          <EyeOff className="w-3.5 h-3.5 text-slate-400" />
          <span>Hide forward header (send anonymously)</span>
        </label>

        {/* Actions */}
        <div className="flex items-center justify-end gap-2 pt-2 border-t border-slate-800">
          <button
            onClick={onClose}
            className="px-3 py-1.5 text-xs text-slate-400 hover:text-slate-200 rounded-lg"
          >
            Cancel
          </button>
          <button
            onClick={handleShare}
            className="px-4 py-1.5 bg-cyan-500 hover:bg-cyan-400 text-slate-950 font-semibold text-xs rounded-lg transition-colors flex items-center gap-1.5"
          >
            <Send className="w-3.5 h-3.5" />
            <span>Send Now</span>
          </button>
        </div>
      </div>
    </div>
  );
};
