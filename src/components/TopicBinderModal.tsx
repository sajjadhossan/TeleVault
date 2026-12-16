import React, { useState } from 'react';
import { VaultFolder, TelegramForumTopic } from '../types/vault';
import { X, MessageSquare, Hash, Check } from 'lucide-react';

interface TopicBinderModalProps {
  folder: VaultFolder | null;
  onClose: () => void;
  onBind: (folder: VaultFolder, topicId?: number, topicName?: string) => void;
}

const DEFAULT_TOPICS: TelegramForumTopic[] = [
  { id: 101, name: 'Official Documents', iconColor: '#06B6D4' },
  { id: 102, name: 'Contracts & Books', iconColor: '#10B981' },
  { id: 103, name: 'Financials & Tax', iconColor: '#F59E0B' },
  { id: 104, name: 'Camera & Media', iconColor: '#8B5CF6' },
  { id: 105, name: 'Archived Scans', iconColor: '#EC4899' },
];

export const TopicBinderModal: React.FC<TopicBinderModalProps> = ({ folder, onClose, onBind }) => {
  const [selectedTopicId, setSelectedTopicId] = useState<number | undefined>(folder?.telegramTopicId);

  if (!folder) return null;

  const handleSave = () => {
    const topic = DEFAULT_TOPICS.find((t) => t.id === selectedTopicId);
    onBind(folder, selectedTopicId, topic?.name);
    onClose();
  };

  const handleUnbind = () => {
    onBind(folder, undefined, undefined);
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="w-full max-w-sm bg-slate-900 border border-slate-800 rounded-2xl p-5 shadow-2xl space-y-4">
        <div className="flex items-center justify-between pb-2 border-b border-slate-800">
          <div className="flex items-center gap-2">
            <MessageSquare className="w-4 h-4 text-cyan-400" />
            <h3 className="text-sm font-semibold text-white">Bind to Telegram Topic</h3>
          </div>
          <button onClick={onClose} className="p-1 text-slate-400 hover:text-slate-200 rounded-lg">
            <X className="w-4 h-4" />
          </button>
        </div>

        <p className="text-xs text-slate-400">
          Route files in <span className="text-cyan-300 font-medium">{folder.name}</span> directly into a dedicated Telegram Forum Topic.
        </p>

        {/* Topic List */}
        <div className="space-y-1.5 max-h-48 overflow-y-auto">
          {DEFAULT_TOPICS.map((topic) => {
            const isSelected = selectedTopicId === topic.id;
            return (
              <button
                key={topic.id}
                onClick={() => setSelectedTopicId(topic.id)}
                className={`w-full flex items-center justify-between p-2.5 rounded-xl border text-left transition-colors ${
                  isSelected
                    ? 'bg-cyan-500/10 border-cyan-500/40 text-cyan-200'
                    : 'bg-slate-950/40 border-slate-800/80 hover:bg-slate-800 text-slate-300'
                }`}
              >
                <div className="flex items-center gap-2">
                  <Hash className="w-4 h-4" style={{ color: topic.iconColor }} />
                  <span className="text-xs font-medium">{topic.name}</span>
                </div>
                {isSelected && <Check className="w-4 h-4 text-cyan-400" />}
              </button>
            );
          })}
        </div>

        {/* Actions */}
        <div className="flex items-center justify-between gap-2 pt-2 border-t border-slate-800">
          {folder.telegramTopicId ? (
            <button
              onClick={handleUnbind}
              className="px-3 py-1.5 text-xs text-rose-400 hover:bg-rose-500/10 rounded-lg transition-colors"
            >
              Unbind
            </button>
          ) : (
            <div />
          )}

          <div className="flex items-center gap-2">
            <button
              onClick={onClose}
              className="px-3 py-1.5 text-xs text-slate-400 hover:text-slate-200 rounded-lg"
            >
              Cancel
            </button>
            <button
              onClick={handleSave}
              className="px-4 py-1.5 bg-cyan-500 hover:bg-cyan-400 text-slate-950 font-semibold text-xs rounded-lg transition-colors"
            >
              Save Binding
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
