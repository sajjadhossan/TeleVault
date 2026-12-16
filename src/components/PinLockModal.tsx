import React, { useState } from 'react';
import { Lock, ShieldCheck, KeyRound } from 'lucide-react';

interface PinLockModalProps {
  onUnlock: (pin: string) => boolean;
}

export const PinLockModal: React.FC<PinLockModalProps> = ({ onUnlock }) => {
  const [pin, setPin] = useState('');
  const [error, setError] = useState(false);

  const handleDigit = (digit: string) => {
    if (pin.length < 6) {
      const next = pin + digit;
      setPin(next);
      setError(false);
      if (next.length === 4) {
        const success = onUnlock(next);
        if (!success) {
          setError(true);
        }
      }
    }
  };

  const handleDelete = () => {
    setPin((prev) => prev.slice(0, -1));
    setError(false);
  };

  return (
    <div className="fixed inset-0 z-50 bg-slate-950/95 backdrop-blur-xl flex items-center justify-center p-4">
      <div className="w-full max-w-sm bg-slate-900 border border-slate-800 rounded-2xl p-6 shadow-2xl flex flex-col items-center text-center">
        <div className="w-14 h-14 rounded-2xl bg-cyan-500/10 border border-cyan-500/20 flex items-center justify-center text-cyan-400 mb-4">
          <Lock className="w-7 h-7" />
        </div>

        <h2 className="text-xl font-bold text-white mb-1">TeleVault Locked</h2>
        <p className="text-xs text-slate-400 mb-6">
          Enter your 4-digit offline vault PIN to access encrypted files
        </p>

        {/* PIN Dots */}
        <div className="flex items-center gap-3 mb-6">
          {[0, 1, 2, 3].map((idx) => {
            const isFilled = pin.length > idx;
            return (
              <div
                key={idx}
                className={`w-3.5 h-3.5 rounded-full transition-all duration-200 ${
                  error
                    ? 'bg-rose-500 ring-2 ring-rose-500/50'
                    : isFilled
                    ? 'bg-cyan-400 ring-2 ring-cyan-400/40 scale-110'
                    : 'bg-slate-800 border border-slate-700'
                }`}
              />
            );
          })}
        </div>

        {error && (
          <p className="text-xs text-rose-400 mb-4 font-medium animate-shake">
            Incorrect passcode. Try default (1234).
          </p>
        )}

        {/* Keypad */}
        <div className="grid grid-cols-3 gap-3 w-full max-w-[260px] mb-6">
          {['1', '2', '3', '4', '5', '6', '7', '8', '9', '', '0', 'del'].map((key, i) => {
            if (key === '') return <div key={i} />;
            if (key === 'del') {
              return (
                <button
                  key={i}
                  onClick={handleDelete}
                  className="h-12 flex items-center justify-center rounded-xl bg-slate-800/60 hover:bg-slate-800 text-slate-300 text-sm font-medium transition-colors active:scale-95"
                >
                  Delete
                </button>
              );
            }
            return (
              <button
                key={i}
                onClick={() => handleDigit(key)}
                className="h-12 flex items-center justify-center rounded-xl bg-slate-800/80 hover:bg-slate-750 text-white text-lg font-semibold transition-colors active:scale-95 border border-slate-750 hover:border-slate-600"
              >
                {key}
              </button>
            );
          })}
        </div>

        <div className="flex items-center gap-2 text-xs text-slate-500">
          <KeyRound className="w-3.5 h-3.5" />
          <span>Default demo PIN is 1234</span>
        </div>
      </div>
    </div>
  );
};
