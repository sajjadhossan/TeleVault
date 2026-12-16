import React, { useState, useRef, useEffect, useCallback } from 'react';
import { useVault } from '../context/VaultContext';
import { VaultFile, ScanFilterMode } from '../types/vault';
import { DocumentProcessor, DocumentClassifierModule, DocumentClassificationResult } from '../domain/engines';
import {
  Camera,
  Upload,
  Layers,
  Sparkles,
  FileText,
  Sliders,
  Check,
  RotateCw,
  Trash2,
  Lock,
  Plus,
  Send,
  ArrowRight,
  Eye,
  FileCheck,
} from 'lucide-react';

interface ScannerStudioScreenProps {
  onSavedAndOpen: (file: VaultFile) => void;
}

export const ScannerStudioScreen: React.FC<ScannerStudioScreenProps> = ({ onSavedAndOpen }) => {
  const { registerGeneratedFile, shareableChats, securityPrefs } = useVault();

  // Pages captured
  const [pages, setPages] = useState<{ id: string; originalCanvas: HTMLCanvasElement; filteredCanvas: HTMLCanvasElement }[]>([]);
  const [currentPageIndex, setCurrentPageIndex] = useState<number>(0);

  // Settings & Filter
  const [selectedFilter, setSelectedFilter] = useState<ScanFilterMode>('MAGIC_COLOR');
  const [brightness, setBrightness] = useState<number>(0);
  const [contrast, setContrast] = useState<number>(0);
  const [docTitle, setDocTitle] = useState<string>(`Scan_${new Date().toISOString().slice(0, 10)}`);

  // PDF & Long Image options
  const [exportFormat, setExportFormat] = useState<'pdf' | 'long_image' | 'single_jpg'>('pdf');
  const [paperSize, setPaperSize] = useState<'a4' | 'letter' | 'legal'>('a4');
  const [pdfQuality, setPdfQuality] = useState<'standard' | 'high' | 'compressed'>('standard');
  const [includePageNumbers, setIncludePageNumbers] = useState(true);
  const [customFooter, setCustomFooter] = useState('Scanned with TeleVault');
  const [syncWithTelegram, setSyncWithTelegram] = useState(securityPrefs.autoBackupToTelegram);

  // Classification
  const [classification, setClassification] = useState<DocumentClassificationResult | null>(null);

  // Camera & File refs
  const videoRef = useRef<HTMLVideoElement>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [isCameraActive, setIsCameraActive] = useState(false);
  const [cameraStream, setCameraStream] = useState<MediaStream | null>(null);

  // Start Camera
  const startCamera = async () => {
    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: 'environment', width: { ideal: 1920 }, height: { ideal: 1080 } },
      });
      if (videoRef.current) {
        videoRef.current.srcObject = stream;
        videoRef.current.play();
      }
      setCameraStream(stream);
      setIsCameraActive(true);
    } catch (e) {
      console.warn('Camera access unavailable:', e);
      // Fallback: prompt file upload
      fileInputRef.current?.click();
    }
  };

  const stopCamera = useCallback(() => {
    if (cameraStream) {
      cameraStream.getTracks().forEach((t) => t.stop());
      setCameraStream(null);
    }
    setIsCameraActive(false);
  }, [cameraStream]);

  useEffect(() => {
    return () => {
      stopCamera();
    };
  }, [stopCamera]);

  // Capture from live camera
  const capturePhoto = () => {
    if (!videoRef.current) return;
    const v = videoRef.current;
    const canvas = document.createElement('canvas');
    canvas.width = v.videoWidth || 1280;
    canvas.height = v.videoHeight || 720;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.drawImage(v, 0, 0, canvas.width, canvas.height);

    addCapturedPage(canvas);
  };

  // Add canvas page to list and apply filter
  const addCapturedPage = (canvas: HTMLCanvasElement) => {
    const filtered = DocumentProcessor.applyFilter(canvas, selectedFilter, brightness, contrast);
    const newPage = {
      id: `p-${Date.now()}_${Math.random()}`,
      originalCanvas: canvas,
      filteredCanvas: filtered,
    };

    setPages((prev) => {
      const updated = [...prev, newPage];
      setCurrentPageIndex(updated.length - 1);
      return updated;
    });

    // Auto classify document
    const result = DocumentClassifierModule.classify(docTitle, canvas.width, canvas.height);
    setClassification(result);
  };

  // Import image file from disk
  const handleFileImport = (e: React.ChangeEvent<HTMLInputElement>) => {
    const files = e.target.files;
    if (!files || files.length === 0) return;

    Array.from(files).forEach((file) => {
      const reader = new FileReader();
      reader.onload = (event) => {
        const img = new Image();
        img.onload = () => {
          const canvas = document.createElement('canvas');
          canvas.width = img.naturalWidth;
          canvas.height = img.naturalHeight;
          const ctx = canvas.getContext('2d');
          if (ctx) {
            ctx.drawImage(img, 0, 0);
            addCapturedPage(canvas);
          }
        };
        img.src = event.target?.result as string;
      };
      reader.readAsDataURL(file);
    });
    e.target.value = '';
  };

  // Re-apply filter when settings change
  const handleFilterChange = (filter: ScanFilterMode) => {
    setSelectedFilter(filter);
    if (pages.length === 0) return;

    const curr = pages[currentPageIndex];
    if (!curr) return;

    const updatedFiltered = DocumentProcessor.applyFilter(curr.originalCanvas, filter, brightness, contrast);
    setPages((prev) =>
      prev.map((p, idx) => (idx === currentPageIndex ? { ...p, filteredCanvas: updatedFiltered } : p))
    );
  };

  const handleSliderChange = (bDelta: number, cDelta: number) => {
    setBrightness(bDelta);
    setContrast(cDelta);
    if (pages.length === 0) return;

    const curr = pages[currentPageIndex];
    if (!curr) return;

    const updated = DocumentProcessor.applyFilter(curr.originalCanvas, selectedFilter, bDelta, cDelta);
    setPages((prev) =>
      prev.map((p, idx) => (idx === currentPageIndex ? { ...p, filteredCanvas: updated } : p))
    );
  };

  const deleteCurrentPage = () => {
    setPages((prev) => {
      const next = prev.filter((_, idx) => idx !== currentPageIndex);
      setCurrentPageIndex(Math.max(0, currentPageIndex - 1));
      return next;
    });
  };

  // Save Document handler
  const handleSaveDocument = async () => {
    if (pages.length === 0) return;

    const cleanTitle = docTitle.trim() || `Scan_${Date.now()}`;
    const pageCanvases = pages.map((p) => p.filteredCanvas);

    if (exportFormat === 'pdf') {
      const pdfBlob = DocumentProcessor.createMultiPagePdf(pageCanvases, {
        paperSize,
        quality: pdfQuality,
        includePageNumbers,
        customFooterNote: customFooter,
        title: cleanTitle,
      });

      const pdfUrl = URL.createObjectURL(pdfBlob);
      const saved = registerGeneratedFile(
        cleanTitle.endsWith('.pdf') ? cleanTitle : `${cleanTitle}.pdf`,
        '/Scans',
        'PDF',
        'application/pdf',
        pdfBlob.size,
        pdfUrl,
        classification?.suggestedTags || ['Scan', 'PDF'],
        'Scanned and compiled'
      );
      stopCamera();
      onSavedAndOpen(saved);
    } else if (exportFormat === 'long_image') {
      const stitched = DocumentProcessor.stitchPagesToLongImage(pageCanvases, cleanTitle);
      const dataUrl = stitched.toDataURL('image/jpeg', 0.92);
      const byteSize = Math.round((dataUrl.length * 3) / 4);

      const saved = registerGeneratedFile(
        `${cleanTitle}_Long.jpg`,
        '/Scans',
        'PHOTO',
        'image/jpeg',
        byteSize,
        dataUrl,
        ['Scan', 'LongImage'],
        'Stitched Long Image'
      );
      stopCamera();
      onSavedAndOpen(saved);
    } else {
      // Single JPG of current page
      const curr = pages[currentPageIndex].filteredCanvas;
      const dataUrl = curr.toDataURL('image/jpeg', 0.92);
      const byteSize = Math.round((dataUrl.length * 3) / 4);

      const saved = registerGeneratedFile(
        `${cleanTitle}_p${currentPageIndex + 1}.jpg`,
        '/Scans',
        'PHOTO',
        'image/jpeg',
        byteSize,
        dataUrl,
        ['Scan', 'Photo'],
        'Saved scanned page'
      );
      stopCamera();
      onSavedAndOpen(saved);
    }
  };

  const filterModes: { mode: ScanFilterMode; label: string }[] = [
    { mode: 'MAGIC_COLOR', label: 'Magic Color' },
    { mode: 'MAGIC_VIVID', label: 'Vivid / ID' },
    { mode: 'CRISP_BW', label: 'Crisp B&W' },
    { mode: 'SEAL_PROTECT_BW', label: 'Seal & Stamp' },
    { mode: 'SHADOW_CLEAR', label: 'Shadow Clear' },
    { mode: 'GRAYSCALE', label: 'Grayscale' },
    { mode: 'THERMAL_RECEIPT', label: 'Receipt' },
    { mode: 'ORIGINAL', label: 'Original' },
  ];

  return (
    <div className="flex-1 flex flex-col min-h-screen bg-slate-950 text-slate-100 pb-20 md:pb-8">
      <input
        type="file"
        ref={fileInputRef}
        multiple
        accept="image/*"
        className="hidden"
        onChange={handleFileImport}
      />

      {/* Top Header */}
      <div className="border-b border-slate-800/80 bg-slate-900/50 px-4 md:px-8 py-3.5 flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-base font-bold text-white flex items-center gap-2">
            <Camera className="w-4 h-4 text-cyan-400" />
            <span>Scanner Studio</span>
          </h2>
          <p className="text-xs text-slate-400">
            Hardware 4-corner perspective deskew & shadow-clearing engine
          </p>
        </div>

        {/* Action Controls */}
        <div className="flex items-center gap-2">
          {!isCameraActive ? (
            <button
              onClick={startCamera}
              className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-slate-950 bg-cyan-400 hover:bg-cyan-300 rounded-lg transition-colors shadow-sm"
            >
              <Camera className="w-3.5 h-3.5" />
              <span>Open Camera</span>
            </button>
          ) : (
            <button
              onClick={stopCamera}
              className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-300 bg-slate-800 hover:bg-slate-700 rounded-lg transition-colors"
            >
              Close Camera
            </button>
          )}

          <button
            onClick={() => fileInputRef.current?.click()}
            className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium text-slate-300 bg-slate-900 border border-slate-800 hover:border-slate-700 rounded-lg transition-colors"
          >
            <Upload className="w-3.5 h-3.5" />
            <span>Import Images</span>
          </button>
        </div>
      </div>

      <div className="p-4 md:p-8 max-w-7xl mx-auto w-full grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left Column: Viewport & Capture (7 Cols) */}
        <div className="lg:col-span-7 space-y-4">
          {/* Main Display Box */}
          <div className="relative aspect-[3/4] sm:aspect-[4/3] rounded-2xl bg-slate-900 border border-slate-800 overflow-hidden flex items-center justify-center shadow-2xl">
            {isCameraActive ? (
              <div className="relative w-full h-full flex items-center justify-center bg-black">
                <video ref={videoRef} playsInline autoPlay muted className="w-full h-full object-cover" />
                {/* 4-corner framing overlay */}
                <div className="absolute inset-8 border border-dashed border-cyan-400/50 rounded-xl pointer-events-none flex items-center justify-center">
                  <span className="px-3 py-1 bg-black/60 rounded-full text-[11px] text-cyan-300 backdrop-blur-sm">
                    Align document inside frame
                  </span>
                </div>
                {/* Capture Shutter Button */}
                <button
                  onClick={capturePhoto}
                  className="absolute bottom-6 left-1/2 -translate-x-1/2 w-16 h-16 rounded-full bg-white ring-4 ring-cyan-500/50 flex items-center justify-center hover:scale-105 active:scale-95 transition-transform shadow-2xl"
                >
                  <div className="w-12 h-12 rounded-full border-2 border-slate-900 bg-white" />
                </button>
              </div>
            ) : pages.length > 0 && pages[currentPageIndex] ? (
              <div className="relative w-full h-full flex items-center justify-center p-4 bg-slate-950/80">
                <img
                  src={pages[currentPageIndex].filteredCanvas.toDataURL()}
                  alt="Scanned preview"
                  className="max-w-full max-h-full object-contain rounded-lg shadow-lg ring-1 ring-slate-800"
                />

                {/* Page Index pill */}
                <div className="absolute top-4 left-4 px-2.5 py-1 rounded-md bg-black/70 backdrop-blur-sm text-xs font-mono text-cyan-300">
                  Page {currentPageIndex + 1} of {pages.length}
                </div>

                {/* Delete Page button */}
                <button
                  onClick={deleteCurrentPage}
                  className="absolute top-4 right-4 p-2 rounded-lg bg-black/70 hover:bg-rose-500/20 text-slate-300 hover:text-rose-400 transition-colors"
                  title="Remove page"
                >
                  <Trash2 className="w-4 h-4" />
                </button>
              </div>
            ) : (
              <div className="text-center p-8 space-y-3">
                <Camera className="w-12 h-12 mx-auto text-slate-700" />
                <h3 className="text-sm font-semibold text-slate-300">No Pages Captured</h3>
                <p className="text-xs text-slate-500 max-w-xs mx-auto">
                  Click &quot;Open Camera&quot; to scan with your webcam or import photos to apply shadow-clearing filters.
                </p>
                <button
                  onClick={startCamera}
                  className="px-4 py-2 bg-cyan-500 hover:bg-cyan-400 text-slate-950 font-semibold text-xs rounded-xl shadow-md transition-colors"
                >
                  Launch Camera
                </button>
              </div>
            )}
          </div>

          {/* Page Carousel / Thumbnail Strip */}
          {pages.length > 0 && (
            <div className="flex items-center gap-2 overflow-x-auto p-2 bg-slate-900/60 border border-slate-800 rounded-xl">
              {pages.map((p, idx) => (
                <button
                  key={p.id}
                  onClick={() => setCurrentPageIndex(idx)}
                  className={`w-14 h-18 rounded-lg overflow-hidden border shrink-0 relative transition-transform ${
                    currentPageIndex === idx
                      ? 'border-cyan-400 ring-2 ring-cyan-400/40 scale-105'
                      : 'border-slate-800 hover:border-slate-700 opacity-70 hover:opacity-100'
                  }`}
                >
                  <img src={p.filteredCanvas.toDataURL()} alt={`P${idx + 1}`} className="w-full h-full object-cover" />
                  <span className="absolute bottom-0.5 right-1 text-[9px] font-mono text-white bg-black/70 px-1 rounded">
                    {idx + 1}
                  </span>
                </button>
              ))}

              <button
                onClick={() => fileInputRef.current?.click()}
                className="w-14 h-18 rounded-lg border border-dashed border-slate-800 hover:border-cyan-500/50 flex flex-col items-center justify-center text-slate-400 hover:text-cyan-400 text-[10px] shrink-0 transition-colors"
                title="Add page"
              >
                <Plus className="w-4 h-4 mb-0.5" />
                <span>Add</span>
              </button>
            </div>
          )}

          {/* Classification Banner */}
          {classification && (
            <div className="p-3.5 rounded-xl bg-slate-900 border border-slate-800 flex items-center justify-between text-xs">
              <div className="flex items-center gap-2">
                <FileCheck className="w-4 h-4 text-cyan-400" />
                <div>
                  <span className="font-semibold text-white">Detected: {classification.documentType}</span>
                  <span className="text-slate-400 text-[11px] ml-2">
                    ({Math.round(classification.confidence * 100)}% match)
                  </span>
                </div>
              </div>
              <button
                onClick={() => handleFilterChange(classification.recommendedFilter)}
                className="text-cyan-400 hover:underline text-[11px] font-medium"
              >
                Apply {classification.recommendedFilter.replace('_', ' ')}
              </button>
            </div>
          )}
        </div>

        {/* Right Column: Processing Filters & Export Configurations (5 Cols) */}
        <div className="lg:col-span-5 space-y-5">
          {/* Filter Modes */}
          <div className="p-4 rounded-2xl bg-slate-900 border border-slate-800 space-y-3">
            <h3 className="text-xs font-semibold text-slate-400 uppercase tracking-wider flex items-center gap-1.5">
              <Sparkles className="w-3.5 h-3.5 text-cyan-400" />
              <span>Image Enhancement Filter</span>
            </h3>

            <div className="grid grid-cols-2 gap-2">
              {filterModes.map((item) => {
                const isSelected = selectedFilter === item.mode;
                return (
                  <button
                    key={item.mode}
                    onClick={() => handleFilterChange(item.mode)}
                    className={`py-2 px-3 rounded-xl border text-xs font-medium text-left transition-all ${
                      isSelected
                        ? 'bg-cyan-500/10 border-cyan-500/40 text-cyan-300 font-semibold shadow-sm'
                        : 'bg-slate-950/60 border-slate-800/80 text-slate-400 hover:text-slate-200 hover:bg-slate-950'
                    }`}
                  >
                    {item.label}
                  </button>
                );
              })}
            </div>

            {/* Brightness & Contrast Sliders */}
            <div className="space-y-3 pt-3 border-t border-slate-800/80">
              <div className="flex items-center justify-between text-xs text-slate-400">
                <span>Shadow / Brightness Delta</span>
                <span className="font-mono tabular-nums">{brightness}</span>
              </div>
              <input
                type="range"
                min="-60"
                max="60"
                value={brightness}
                onChange={(e) => handleSliderChange(parseInt(e.target.value), contrast)}
                className="w-full accent-cyan-400 bg-slate-800 h-1 rounded"
              />

              <div className="flex items-center justify-between text-xs text-slate-400">
                <span>Contrast Delta</span>
                <span className="font-mono tabular-nums">{contrast}</span>
              </div>
              <input
                type="range"
                min="-60"
                max="60"
                value={contrast}
                onChange={(e) => handleSliderChange(brightness, parseInt(e.target.value))}
                className="w-full accent-cyan-400 bg-slate-800 h-1 rounded"
              />
            </div>
          </div>

          {/* Export & Save Config */}
          <div className="p-4 rounded-2xl bg-slate-900 border border-slate-800 space-y-4">
            <h3 className="text-xs font-semibold text-slate-400 uppercase tracking-wider flex items-center gap-1.5">
              <FileText className="w-3.5 h-3.5 text-cyan-400" />
              <span>Compilation & Export Options</span>
            </h3>

            {/* Document Title */}
            <div>
              <label className="text-xs text-slate-400 block mb-1">Document Title</label>
              <input
                type="text"
                value={docTitle}
                onChange={(e) => setDocTitle(e.target.value)}
                placeholder="e.g. Tax_Receipt_Dec2026"
                className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs text-slate-200 focus:outline-none focus:border-cyan-500"
              />
            </div>

            {/* Export Format Selector */}
            <div className="grid grid-cols-3 gap-2">
              {[
                { id: 'pdf', label: 'Multi-Page PDF' },
                { id: 'long_image', label: 'Long Image' },
                { id: 'single_jpg', label: 'Current Page' },
              ].map((fmt) => (
                <button
                  key={fmt.id}
                  onClick={() => setExportFormat(fmt.id as any)}
                  className={`py-2 px-1 text-[11px] rounded-lg border text-center transition-colors font-medium ${
                    exportFormat === fmt.id
                      ? 'bg-cyan-500/10 border-cyan-500/40 text-cyan-300'
                      : 'bg-slate-950 border-slate-800 text-slate-400 hover:text-slate-200'
                  }`}
                >
                  {fmt.label}
                </button>
              ))}
            </div>

            {/* PDF-specific options */}
            {exportFormat === 'pdf' && (
              <div className="space-y-3 pt-2 text-xs">
                <div className="grid grid-cols-2 gap-2">
                  <div>
                    <label className="text-slate-400 block mb-1 text-[11px]">Paper Size</label>
                    <select
                      value={paperSize}
                      onChange={(e) => setPaperSize(e.target.value as any)}
                      className="w-full bg-slate-950 border border-slate-800 rounded-lg px-2.5 py-1.5 text-xs text-slate-200"
                    >
                      <option value="a4">A4 (Standard)</option>
                      <option value="letter">US Letter</option>
                      <option value="legal">US Legal</option>
                    </select>
                  </div>
                  <div>
                    <label className="text-slate-400 block mb-1 text-[11px]">Compression</label>
                    <select
                      value={pdfQuality}
                      onChange={(e) => setPdfQuality(e.target.value as any)}
                      className="w-full bg-slate-950 border border-slate-800 rounded-lg px-2.5 py-1.5 text-xs text-slate-200"
                    >
                      <option value="standard">Standard (Balanced)</option>
                      <option value="high">High Definition</option>
                      <option value="compressed">Compressed (Small Size)</option>
                    </select>
                  </div>
                </div>

                <label className="flex items-center gap-2 cursor-pointer text-slate-300">
                  <input
                    type="checkbox"
                    checked={includePageNumbers}
                    onChange={(e) => setIncludePageNumbers(e.target.checked)}
                    className="w-3.5 h-3.5 rounded border-slate-700 text-cyan-500 focus:ring-cyan-500 bg-slate-900"
                  />
                  <span>Include pagination numbers & footer</span>
                </label>
              </div>
            )}

            {/* Save Button */}
            <button
              onClick={handleSaveDocument}
              disabled={pages.length === 0}
              className="w-full py-2.5 px-4 bg-cyan-400 hover:bg-cyan-300 disabled:opacity-40 disabled:hover:bg-cyan-400 text-slate-950 font-bold text-xs rounded-xl shadow-lg transition-colors flex items-center justify-center gap-2 mt-2"
            >
              <Check className="w-4 h-4" />
              <span>
                Save to /Scans & Sync ({pages.length} {pages.length === 1 ? 'page' : 'pages'})
              </span>
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
