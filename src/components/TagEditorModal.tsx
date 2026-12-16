import React, { useState } from 'react';
import { VaultFile } from '../types/vault';
import { X, Tag, Plus, Check } from 'lucide-react';

interface TagEditorModalProps {
  file: VaultFile | null;
  onClose: () => void;
  onAddTag: (file: VaultFile, tag: string) => void;
  onRemoveTag: (file: VaultFile, tag: string) => void;
}

const POPULAR_TAGS = ['Official', 'Invoice', 'Receipt', 'Contract', 'Tax', 'Personal', 'Archive', 'Urgent'];

export const TagEditorModal: React.FC<TagEditorModalProps> = ({
  file,
  onClose,
  onAddTag,
  onRemoveTag,
}) => {
  const [newTagInput, setNewTagInput] = useState('');

  if (!file) return null;

  const handleAdd = (e: React.FormEvent) => {
    e.preventDefault();
    const clean = newTagInput.trim().replace(/^#/, '');
    if (clean) {
      onAddTag(file, clean);
      setNewTagInput('');
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="w-full max-w-sm bg-slate-900 border border-slate-800 rounded-2xl p-5 shadow-2xl space-y-4">
        <div className="flex items-center justify-between pb-2 border-b border-slate-800">
          <div className="flex items-center gap-2">
            <Tag className="w-4 h-4 text-cyan-400" />
            <h3 className="text-sm font-semibold text-white">Tags for {file.name}</h3>
          </div>
          <button onClick={onClose} className="p-1 text-slate-400 hover:text-slate-200 rounded-lg">
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Current Tags */}
        <div className="space-y-1.5">
          <p className="text-xs text-slate-400 font-medium">Assigned Tags</p>
          <div className="flex flex-wrap gap-1.5 min-h-[32px]">
            {file.tags.length === 0 ? (
              <span className="text-xs text-slate-500 italic">No tags assigned</span>
            ) : (
              file.tags.map((tag) => (
                <span
                  key={tag}
                  className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md bg-slate-800 text-xs text-cyan-300 border border-slate-700"
                >
                  #{tag}
                  <button
                    onClick={() => onRemoveTag(file, tag)}
                    className="hover:text-rose-400 ml-0.5"
                    title="Remove tag"
                  >
                    <X className="w-3 h-3" />
                  </button>
                </span>
              ))
            )}
          </div>
        </div>

        {/* Add Tag Input */}
        <form onSubmit={handleAdd} className="flex gap-2">
          <input
            type="text"
            value={newTagInput}
            onChange={(e) => setNewTagInput(e.target.value)}
            placeholder="Add new tag…"
            className="flex-1 bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs text-slate-200 placeholder-slate-500 focus:outline-none focus:border-cyan-500"
          />
          <button
            type="submit"
            disabled={!newTagInput.trim()}
            className="px-3 py-1.5 bg-cyan-500 hover:bg-cyan-400 disabled:opacity-40 text-slate-950 font-semibold text-xs rounded-lg transition-colors flex items-center gap-1"
          >
            <Plus className="w-3.5 h-3.5" />
            <span>Add</span>
          </button>
        </form>

        {/* Suggested Tags */}
        <div className="pt-2 border-t border-slate-800/80">
          <p className="text-[11px] text-slate-400 mb-1.5">Quick Suggestions</p>
          <div className="flex flex-wrap gap-1.5">
            {POPULAR_TAGS.map((tag) => {
              const alreadyHas = file.tags.includes(tag);
              return (
                <button
                  key={tag}
                  onClick={() => (alreadyHas ? onRemoveTag(file, tag) : onAddTag(file, tag))}
                  className={`text-[11px] px-2 py-0.5 rounded transition-colors ${
                    alreadyHas
                      ? 'bg-cyan-500/20 text-cyan-300 border border-cyan-500/40'
                      : 'bg-slate-800 text-slate-400 hover:text-slate-200 border border-slate-700'
                  }`}
                >
                  #{tag}
                </button>
              );
            })}
          </div>
        </div>
      </div>
    </div>
  );
};
