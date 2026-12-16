import React, { useState, useRef } from 'react';
import { useVault } from '../context/VaultContext';
import { VaultFile, formatFileSize } from '../types/vault';
import { FormatConverterEngine, DocumentProcessor } from '../domain/engines';
import {
  Wrench,
  Image as ImageIcon,
  FileText,
  FileSpreadsheet,
  RotateCw,
  Crop,
  Sliders,
  Check,
  Upload,
  ArrowRight,
  Sparkles,
  Download,
} from 'lucide-react';

interface ToolsHubScreenProps {
  onOpenFile: (file: VaultFile) => void;
  onNavigateToConverter: () => void;
}

export const ToolsHubScreen: React.FC<ToolsHubScreenProps> = ({
  onOpenFile,
  onNavigateToConverter,
}) => {
  const { registerGeneratedFile, files } = useVault();

  // Photo Optimizer State
  const [optimizerImage, setOptimizerImage] = useState<string | null>('/assets/img_hero_vault_1795921170236.jpg');
  const [imageName, setImageName] = useState('Hero_Vault_Optimized');
  const [quality, setQuality] = useState(82);
  const [maxDimension, setMaxDimension] = useState<number>(1600);
  const [outputFormat, setOutputFormat] = useState<'image/jpeg' | 'image/webp' | 'image/png'>('image/jpeg');
  const [rotation, setRotation] = useState(0);
  const [estimatedSize, setEstimatedSize] = useState<number>(340000);

  const fileInputRef = useRef<HTMLInputElement>(null);

  const handleImageUpload = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;

    setImageName(file.name.replace(/\.[^/.]+$/, ''));
    const reader = new FileReader();
    reader.onload = (event) => {
      setOptimizerImage(event.target?.result as string);
      setEstimatedSize(Math.round(file.size * (quality / 100)));
    };
    reader.readAsDataURL(file);
  };

  const handleRotate = () => {
    setRotation((prev) => (prev + 90) % 360);
  };

  const handleSaveOptimizedPhoto = async () => {
    if (!optimizerImage) return;

    const img = new Image();
    img.src = optimizerImage;
    await img.decode();

    const canvas = document.createElement('canvas');
    let width = img.naturalWidth;
    let height = img.naturalHeight;

    if (maxDimension > 0 && (width > maxDimension || height > maxDimension)) {
      if (width > height) {
        height = Math.round((height * maxDimension) / width);
        width = maxDimension;
      } else {
        width = Math.round((width * maxDimension) / height);
        height = maxDimension;
      }
    }

    canvas.width = rotation % 180 === 0 ? width : height;
    canvas.height = rotation % 180 === 0 ? height : width;

    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    ctx.translate(canvas.width / 2, canvas.height / 2);
    ctx.rotate((rotation * Math.PI) / 180);

    if (outputFormat === 'image/jpeg') {
      ctx.fillStyle = '#FFFFFF';
      ctx.fillRect(-width / 2, -height / 2, width, height);
    }
    ctx.drawImage(img, -width / 2, -height / 2, width, height);

    const ext = outputFormat === 'image/jpeg' ? 'jpg' : outputFormat === 'image/png' ? 'png' : 'webp';
    const dataUrl = canvas.toDataURL(outputFormat, quality / 100);
    const byteSize = Math.round((dataUrl.length * 3) / 4);

    const saved = registerGeneratedFile(
      `${imageName}_opt.${ext}`,
      '/Converted',
      'PHOTO',
      outputFormat,
      byteSize,
      dataUrl,
      ['Optimized', 'Compressed'],
      'Optimized & compressed photo'
    );
    onOpenFile(saved);
  };

  return (
    <div className="flex-1 flex flex-col min-h-screen bg-slate-950 text-slate-100 pb-20 md:pb-8">
      <input
        type="file"
        ref={fileInputRef}
        accept="image/*"
        className="hidden"
        onChange={handleImageUpload}
      />

      {/* Top Bar */}
      <div className="border-b border-slate-800/80 bg-slate-900/50 px-4 md:px-8 py-3.5 flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-bold text-white flex items-center gap-2">
            <Wrench className="w-4 h-4 text-cyan-400" />
            <span>Tools & Conversion Hub</span>
          </h2>
          <p className="text-xs text-slate-400">
            Interactive photo optimizer, byte compressor, and format transcoding utilities
          </p>
        </div>

        <button
          onClick={onNavigateToConverter}
          className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-slate-950 bg-cyan-400 hover:bg-cyan-300 rounded-lg transition-colors shadow-sm"
        >
          <span>All Format Converters</span>
          <ArrowRight className="w-3.5 h-3.5" />
        </button>
      </div>

      <div className="p-4 md:p-8 max-w-7xl mx-auto w-full space-y-8">
        {/* Quick Launch Conversion Utilities Strip */}
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <div
            onClick={onNavigateToConverter}
            className="p-4 rounded-2xl bg-slate-900/60 hover:bg-slate-900 border border-slate-800/80 hover:border-cyan-500/40 transition-all cursor-pointer group"
          >
            <div className="w-10 h-10 rounded-xl bg-cyan-500/10 border border-cyan-500/20 flex items-center justify-center text-cyan-400 mb-3 group-hover:scale-105 transition-transform">
              <FileSpreadsheet className="w-5 h-5" />
            </div>
            <h4 className="text-sm font-semibold text-white group-hover:text-cyan-300 transition-colors">
              PDF ⇄ Excel (.xlsx)
            </h4>
            <p className="text-xs text-slate-400 mt-1">
              Extract tabular streams into workbooks or export spreadsheets to multi-page PDF.
            </p>
          </div>

          <div
            onClick={onNavigateToConverter}
            className="p-4 rounded-2xl bg-slate-900/60 hover:bg-slate-900 border border-slate-800/80 hover:border-emerald-500/40 transition-all cursor-pointer group"
          >
            <div className="w-10 h-10 rounded-xl bg-emerald-500/10 border border-emerald-500/20 flex items-center justify-center text-emerald-400 mb-3 group-hover:scale-105 transition-transform">
              <ImageIcon className="w-5 h-5" />
            </div>
            <h4 className="text-sm font-semibold text-white group-hover:text-emerald-300 transition-colors">
              Multi-Image → PDF
            </h4>
            <p className="text-xs text-slate-400 mt-1">
              Compile scanned photo series into unified A4 document with footer notes.
            </p>
          </div>

          <div
            onClick={onNavigateToConverter}
            className="p-4 rounded-2xl bg-slate-900/60 hover:bg-slate-900 border border-slate-800/80 hover:border-amber-500/40 transition-all cursor-pointer group"
          >
            <div className="w-10 h-10 rounded-xl bg-amber-500/10 border border-amber-500/20 flex items-center justify-center text-amber-400 mb-3 group-hover:scale-105 transition-transform">
              <FileText className="w-5 h-5" />
            </div>
            <h4 className="text-sm font-semibold text-white group-hover:text-amber-300 transition-colors">
              Text ⇄ PDF Converter
            </h4>
            <p className="text-xs text-slate-400 mt-1">
              Extract plain text or render notes into paginated legal documents.
            </p>
          </div>

          <div
            onClick={onNavigateToConverter}
            className="p-4 rounded-2xl bg-slate-900/60 hover:bg-slate-900 border border-slate-800/80 hover:border-purple-500/40 transition-all cursor-pointer group"
          >
            <div className="w-10 h-10 rounded-xl bg-purple-500/10 border border-purple-500/20 flex items-center justify-center text-purple-400 mb-3 group-hover:scale-105 transition-transform">
              <Sliders className="w-5 h-5" />
            </div>
            <h4 className="text-sm font-semibold text-white group-hover:text-purple-300 transition-colors">
              Format Transcoder
            </h4>
            <p className="text-xs text-slate-400 mt-1">
              Convert between WEBP, PNG, and JPEG with hardware canvas rasterization.
            </p>
          </div>
        </div>

        {/* Primary Studio: Photo Optimizer & Compressor */}
        <div className="p-6 rounded-2xl bg-slate-900/80 border border-slate-800 shadow-xl space-y-6">
          <div className="flex flex-wrap items-center justify-between gap-4 pb-4 border-b border-slate-800">
            <div>
              <h3 className="text-base font-bold text-white flex items-center gap-2">
                <ImageIcon className="w-4 h-4 text-cyan-400" />
                <span>Photo Optimizer & Byte Compressor</span>
              </h3>
              <p className="text-xs text-slate-400 mt-0.5">
                Downscale resolution, adjust quality factor, and minimize file size before Telegram upload
              </p>
            </div>

            <button
              onClick={() => fileInputRef.current?.click()}
              className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-200 bg-slate-800 hover:bg-slate-750 border border-slate-700 rounded-lg transition-colors"
            >
              <Upload className="w-3.5 h-3.5" />
              <span>Choose Another Photo</span>
            </button>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-start">
            {/* Left: Interactive Canvas Preview */}
            <div className="lg:col-span-6 space-y-3">
              <div className="relative aspect-[4/3] rounded-xl bg-slate-950 border border-slate-800 overflow-hidden flex items-center justify-center p-4">
                {optimizerImage ? (
                  <img
                    src={optimizerImage}
                    alt="Preview"
                    style={{ transform: `rotate(${rotation}deg)` }}
                    className="max-w-full max-h-full object-contain transition-transform duration-200 rounded"
                  />
                ) : (
                  <span className="text-xs text-slate-500">No image loaded</span>
                )}
              </div>

              {/* Action buttons under canvas */}
              <div className="flex items-center justify-between text-xs">
                <button
                  onClick={handleRotate}
                  className="flex items-center gap-1.5 px-3 py-1.5 bg-slate-800 hover:bg-slate-750 rounded-lg text-slate-300 transition-colors"
                >
                  <RotateCw className="w-3.5 h-3.5" />
                  <span>Rotate 90° ({rotation}°)</span>
                </button>

                <div className="text-slate-400 font-mono text-[11px] tabular-nums">
                  Estimated size: <span className="text-cyan-400 font-semibold">{formatFileSize(estimatedSize)}</span>
                </div>
              </div>
            </div>

            {/* Right: Controls & Presets */}
            <div className="lg:col-span-6 space-y-5">
              {/* Output Name */}
              <div>
                <label className="text-xs text-slate-400 block mb-1">Export Base Name</label>
                <input
                  type="text"
                  value={imageName}
                  onChange={(e) => setImageName(e.target.value)}
                  className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-2 text-xs text-slate-200 focus:outline-none focus:border-cyan-500"
                />
              </div>

              {/* Format selection */}
              <div>
                <label className="text-xs text-slate-400 block mb-1.5">Output Codec Format</label>
                <div className="grid grid-cols-3 gap-2">
                  {[
                    { id: 'image/jpeg', label: 'JPEG (Standard)' },
                    { id: 'image/webp', label: 'WEBP (High Savings)' },
                    { id: 'image/png', label: 'PNG (Lossless)' },
                  ].map((fmt) => (
                    <button
                      key={fmt.id}
                      onClick={() => setOutputFormat(fmt.id as any)}
                      className={`py-2 px-1 text-xs rounded-lg border text-center transition-colors font-medium ${
                        outputFormat === fmt.id
                          ? 'bg-cyan-500/10 border-cyan-500/40 text-cyan-300'
                          : 'bg-slate-950 border-slate-800 text-slate-400 hover:text-slate-200'
                      }`}
                    >
                      {fmt.label}
                    </button>
                  ))}
                </div>
              </div>

              {/* Quality Slider */}
              <div className="space-y-1.5">
                <div className="flex items-center justify-between text-xs">
                  <span className="text-slate-400">Compression Quality</span>
                  <span className="font-mono text-cyan-400 font-bold tabular-nums">{quality}%</span>
                </div>
                <input
                  type="range"
                  min="20"
                  max="100"
                  value={quality}
                  onChange={(e) => {
                    const q = parseInt(e.target.value);
                    setQuality(q);
                    setEstimatedSize(Math.round(450000 * (q / 100)));
                  }}
                  className="w-full accent-cyan-400 bg-slate-800 h-1.5 rounded"
                />
              </div>

              {/* Max Dimension */}
              <div>
                <label className="text-xs text-slate-400 block mb-1.5">Max Resolution Limit</label>
                <div className="grid grid-cols-4 gap-2 text-xs">
                  {[
                    { val: 0, label: 'Original' },
                    { val: 1920, label: '1080p FHD' },
                    { val: 1280, label: '720p HD' },
                    { val: 800, label: '800px Compact' },
                  ].map((dim) => (
                    <button
                      key={dim.val}
                      onClick={() => setMaxDimension(dim.val)}
                      className={`py-1.5 rounded-lg border text-center transition-colors font-mono ${
                        maxDimension === dim.val
                          ? 'bg-cyan-500/10 border-cyan-500/40 text-cyan-300'
                          : 'bg-slate-950 border-slate-800 text-slate-400'
                      }`}
                    >
                      {dim.label}
                    </button>
                  ))}
                </div>
              </div>

              {/* Save & Optimize CTA */}
              <button
                onClick={handleSaveOptimizedPhoto}
                disabled={!optimizerImage}
                className="w-full py-2.5 px-4 bg-cyan-400 hover:bg-cyan-300 disabled:opacity-40 text-slate-950 font-bold text-xs rounded-xl shadow-lg transition-colors flex items-center justify-center gap-2"
              >
                <Check className="w-4 h-4" />
                <span>Save Optimized Photo to /Converted</span>
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
