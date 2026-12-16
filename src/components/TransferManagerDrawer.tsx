import React from 'react';
import { useVault } from '../context/VaultContext';
import {
  X,
  Upload,
  Download,
  CheckCircle2,
  AlertCircle,
  XCircle,
  RotateCw,
  Trash2,
} from 'lucide-react';
import { formatFileSize } from '../types/vault';

interface TransferManagerDrawerProps {
  isOpen: boolean;
  onClose: () => void;
}

export const TransferManagerDrawer: React.FC<TransferManagerDrawerProps> = ({ isOpen, onClose }) => {
  const { allTransfers, cancelTransfer, retryTransfer, clearCompletedTransfers } = useVault();

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-50 bg-black/60 backdrop-blur-sm flex justify-end">
      <div className="w-full max-w-md bg-slate-900 border-l border-slate-800 h-full flex flex-col shadow-2xl animate-in slide-in-from-right duration-200">
        {/* Header */}
        <div className="p-4 border-b border-slate-800 flex items-center justify-between">
          <div>
            <h3 className="text-base font-semibold text-white">Transfers & Sync</h3>
            <p className="text-xs text-slate-400">
              {allTransfers.length} total transfer tasks
            </p>
          </div>
          <div className="flex items-center gap-2">
            <button
              onClick={clearCompletedTransfers}
              title="Clear completed"
              className="p-1.5 text-slate-400 hover:text-slate-200 rounded-lg hover:bg-slate-800 transition-colors"
            >
              <Trash2 className="w-4 h-4" />
            </button>
            <button
              onClick={onClose}
              className="p-1.5 text-slate-400 hover:text-slate-200 rounded-lg hover:bg-slate-800 transition-colors"
            >
              <X className="w-5 h-5" />
            </button>
          </div>
        </div>

        {/* Transfer list */}
        <div className="flex-1 overflow-y-auto p-4 space-y-3">
          {allTransfers.length === 0 ? (
            <div className="text-center py-12 text-slate-500">
              <Upload className="w-8 h-8 mx-auto mb-2 opacity-40" />
              <p className="text-sm">No active or past transfers</p>
            </div>
          ) : (
            allTransfers.map((task) => {
              const isUpload = task.transferType === 'UPLOAD';
              const isRunning = task.state === 'RUNNING';
              const isCompleted = task.state === 'COMPLETED';
              const isFailed = task.state === 'FAILED';
              const isCancelled = task.state === 'CANCELLED';

              return (
                <div
                  key={task.id}
                  className="bg-slate-950/60 border border-slate-800/80 rounded-xl p-3.5 space-y-2.5"
                >
                  <div className="flex items-start justify-between gap-2">
                    <div className="flex items-center gap-2.5 min-w-0">
                      <div className="w-8 h-8 rounded-lg bg-slate-900 border border-slate-800 flex items-center justify-center shrink-0">
                        {isUpload ? (
                          <Upload className="w-4 h-4 text-cyan-400" />
                        ) : (
                          <Download className="w-4 h-4 text-indigo-400" />
                        )}
                      </div>
                      <div className="min-w-0">
                        <p className="text-xs font-medium text-slate-200 truncate">{task.fileName}</p>
                        <div className="flex items-center gap-2 text-[11px] text-slate-400 font-mono tabular-nums">
                          <span>{formatFileSize(task.bytesTransferred)} / {formatFileSize(task.totalBytes)}</span>
                          <span aria-hidden="true">·</span>
                          <span className={isRunning ? 'text-cyan-400' : isCompleted ? 'text-emerald-400' : 'text-slate-400'}>
                            {task.state}
                          </span>
                        </div>
                      </div>
                    </div>

                    <div className="flex items-center gap-1 shrink-0">
                      {isRunning && (
                        <button
                          onClick={() => cancelTransfer(task.id)}
                          className="p-1 text-slate-400 hover:text-rose-400 transition-colors"
                          title="Cancel"
                        >
                          <XCircle className="w-4 h-4" />
                        </button>
                      )}
                      {(isFailed || isCancelled) && (
                        <button
                          onClick={() => retryTransfer(task.id)}
                          className="p-1 text-slate-400 hover:text-cyan-400 transition-colors"
                          title="Retry"
                        >
                          <RotateCw className="w-4 h-4" />
                        </button>
                      )}
                      {isCompleted && <CheckCircle2 className="w-4 h-4 text-emerald-400" />}
                    </div>
                  </div>

                  {/* Progress Bar */}
                  <div className="w-full bg-slate-800 h-1.5 rounded-full overflow-hidden">
                    <div
                      className={`h-full transition-all duration-300 ${
                        isCompleted
                          ? 'bg-emerald-500'
                          : isFailed
                          ? 'bg-rose-500'
                          : 'bg-cyan-500'
                      }`}
                      style={{ width: `${Math.round(task.progress * 100)}%` }}
                    />
                  </div>
                </div>
              );
            })
          )}
        </div>
      </div>
    </div>
  );
};
