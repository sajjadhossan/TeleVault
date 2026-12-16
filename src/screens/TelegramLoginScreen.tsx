import React, { useState } from 'react';
import { useVault } from '../context/VaultContext';
import {
  Cloud,
  Shield,
  KeyRound,
  ArrowRight,
  Smartphone,
  CheckCircle2,
  Lock,
} from 'lucide-react';

export const TelegramLoginScreen: React.FC = () => {
  const {
    telegramAuthState,
    startTelegramLogin,
    submitOtp,
    submit2faPassword,
  } = useVault();

  const [phone, setPhone] = useState('+1 (555) 019-2834');
  const [otp, setOtp] = useState('');
  const [password2fa, setPassword2fa] = useState('');

  const handlePhoneSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (phone.trim()) {
      startTelegramLogin(phone.trim());
    }
  };

  const handleOtpSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    submitOtp(otp.trim());
  };

  const handle2faSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    submit2faPassword(password2fa.trim());
  };

  const handleQuickDemoAccess = () => {
    startTelegramLogin('+1 (555) 019-2834');
    setTimeout(() => {
      submitOtp('88291');
    }, 100);
  };

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100 flex flex-col justify-center items-center p-4 md:p-8">
      <div className="w-full max-w-md bg-slate-900 border border-slate-800 rounded-3xl p-8 shadow-2xl space-y-6">
        {/* Brand Lockup */}
        <div className="flex flex-col items-center text-center space-y-3">
          <img
            src="/assets/ic_televault_logo_1795921167074.jpg"
            alt="TeleVault Emblem"
            className="w-16 h-16 rounded-2xl ring-2 ring-cyan-500/30 object-cover shadow-lg"
          />
          <div>
            <h1 className="text-2xl font-black tracking-tight text-white">TeleVault</h1>
            <p className="text-xs text-slate-400 mt-1 max-w-xs">
              Telegram-integrated file storage, document scanner, format converter & offline-ready cloud drive
            </p>
          </div>
        </div>

        {/* Step 1: Phone Input */}
        {telegramAuthState === 'login' && (
          <form onSubmit={handlePhoneSubmit} className="space-y-4 pt-2">
            <div>
              <label className="text-xs text-slate-400 font-medium block mb-1">
                Telegram Phone Number
              </label>
              <div className="relative">
                <Smartphone className="w-4 h-4 text-slate-500 absolute left-3 top-1/2 -translate-y-1/2" />
                <input
                  type="text"
                  value={phone}
                  onChange={(e) => setPhone(e.target.value)}
                  placeholder="+1 (555) 019-2834"
                  className="w-full bg-slate-950 border border-slate-800 rounded-xl pl-9 pr-3 py-2.5 text-xs text-white focus:outline-none focus:border-cyan-500 font-mono"
                  required
                />
              </div>
              <p className="text-[11px] text-slate-500 mt-1">
                An official login code will be sent to your Telegram app.
              </p>
            </div>

            <button
              type="submit"
              className="w-full py-2.5 px-4 bg-cyan-400 hover:bg-cyan-300 text-slate-950 font-bold text-xs rounded-xl shadow-lg transition-colors flex items-center justify-center gap-2"
            >
              <span>Continue with Telegram</span>
              <ArrowRight className="w-4 h-4" />
            </button>

            <button
              type="button"
              onClick={handleQuickDemoAccess}
              className="w-full py-2 text-xs text-slate-400 hover:text-cyan-400 text-center transition-colors font-medium"
            >
              Skip / Instant Demo Access
            </button>
          </form>
        )}

        {/* Step 2: OTP Verification */}
        {telegramAuthState === 'otp' && (
          <form onSubmit={handleOtpSubmit} className="space-y-4 pt-2">
            <div>
              <label className="text-xs text-slate-400 font-medium block mb-1">
                Enter Official Telegram Code
              </label>
              <div className="relative">
                <KeyRound className="w-4 h-4 text-slate-500 absolute left-3 top-1/2 -translate-y-1/2" />
                <input
                  type="text"
                  value={otp}
                  onChange={(e) => setOtp(e.target.value)}
                  placeholder="e.g. 88291"
                  className="w-full bg-slate-950 border border-slate-800 rounded-xl pl-9 pr-3 py-2.5 text-xs text-white focus:outline-none focus:border-cyan-500 font-mono tracking-widest text-center"
                  autoFocus
                  required
                />
              </div>
              <p className="text-[11px] text-slate-500 mt-1">
                Enter code delivered to your Telegram Saved Messages / Notifications. (Any 4+ digits for demo).
              </p>
            </div>

            <button
              type="submit"
              className="w-full py-2.5 px-4 bg-cyan-400 hover:bg-cyan-300 text-slate-950 font-bold text-xs rounded-xl shadow-lg transition-colors flex items-center justify-center gap-2"
            >
              <span>Verify & Connect Vault</span>
              <ArrowRight className="w-4 h-4" />
            </button>
          </form>
        )}

        {/* Step 3: 2FA Cloud Password */}
        {telegramAuthState === 'password2fa' && (
          <form onSubmit={handle2faSubmit} className="space-y-4 pt-2">
            <div>
              <label className="text-xs text-slate-400 font-medium block mb-1">
                Telegram 2FA Cloud Password
              </label>
              <div className="relative">
                <Lock className="w-4 h-4 text-slate-500 absolute left-3 top-1/2 -translate-y-1/2" />
                <input
                  type="password"
                  value={password2fa}
                  onChange={(e) => setPassword2fa(e.target.value)}
                  placeholder="Enter 2FA password"
                  className="w-full bg-slate-950 border border-slate-800 rounded-xl pl-9 pr-3 py-2.5 text-xs text-white focus:outline-none focus:border-cyan-500"
                  autoFocus
                  required
                />
              </div>
            </div>

            <button
              type="submit"
              className="w-full py-2.5 px-4 bg-cyan-400 hover:bg-cyan-300 text-slate-950 font-bold text-xs rounded-xl shadow-lg transition-colors"
            >
              Verify 2FA Password
            </button>
          </form>
        )}

        {/* Trust & Compliance Features */}
        <div className="pt-4 border-t border-slate-800/80 space-y-2 text-xs text-slate-400">
          <div className="flex items-center gap-2">
            <CheckCircle2 className="w-3.5 h-3.5 text-cyan-400 shrink-0" />
            <span>Official MTProto Saved Messages cloud storage</span>
          </div>
          <div className="flex items-center gap-2">
            <CheckCircle2 className="w-3.5 h-3.5 text-cyan-400 shrink-0" />
            <span>Zero broad storage permissions & AES-256 cipher</span>
          </div>
          <div className="flex items-center gap-2">
            <CheckCircle2 className="w-3.5 h-3.5 text-cyan-400 shrink-0" />
            <span>Offline-first caching with automatic sync</span>
          </div>
        </div>
      </div>
    </div>
  );
};
