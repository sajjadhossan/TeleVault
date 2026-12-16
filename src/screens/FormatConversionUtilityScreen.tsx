import React, { useState, useRef } from 'react';
import { useVault } from '../context/VaultContext';
import { VaultFile } from '../types/vault';
import { FormatConverterEngine, DocumentProcessor } from '../domain/engines';
import {
  ArrowLeft,
  FileSpreadsheet,
  FileText,
  Image as ImageIcon,
  Sliders,
  Check,
  Upload,
  Plus,
  Trash2,
  Table,
  RotateCw,
} from 'lucide-react';

interface FormatConversionUtilityScreenProps {
  onOpenFile: (file: VaultFile) => void;
  onBack: () => void;
}

export const FormatConversionUtilityScreen: React.FC<FormatConversionUtilityScreenProps> = ({
  onOpenFile,
  onBack,
}) => {
  const { registerGeneratedFile, files } = useVault();

  const [activeTab, setActiveTab] = useState<'pdf_excel' | 'excel_pdf' | 'images_pdf' | 'text_pdf' | 'new_sheet'>('pdf_excel');

  // PDF to Excel state
  const [pdfTextSnippet, setPdfTextSnippet] = useState(
    'Item Description, Quantity, Unit Price, Total (USD)\nTeleVault Cloud Storage Subscription (Annual), 1, 48.00, 48.00\nAES-256 Offline Hardware Key Security, 2, 19.50, 39.00\nDocument OCR & Scan Engine License, 1, 15.00, 15.00\nTotal Amount Due, , , $102.00'
  );
  const [pdfTitle, setPdfTitle] = useState('Invoice_Data_Extracted');

  // Text to PDF state
  const [rawText, setRawText] = useState(
    'TeleVault Technical Architecture & Protocol Specification\n\n1. Zero-Trust Telegram Saved Messages Sync:\nAll uploads are streamed via MTProto protocol to the user\'s private cloud storage.\n\n2. Offline Hardware Encryption:\nFiles pinned for offline priority are sealed using AES-256-GCM hardware cipher.\n\n3. Format Transcoding Engine:\nSupports bidirectional document conversions between PDF, Excel (.xlsx), CSV, and WebP.'
  );
  const [textDocTitle, setTextDocTitle] = useState('TeleVault_Architecture_Brief');

  // New Spreadsheet Grid state
  const [gridRows, setGridRows] = useState<string[][]>([
    ['Product ID', 'Item Name', 'Category', 'Price', 'In Stock'],
    ['SKU-101', 'Secure Offline Key', 'Hardware', '$45.00', '120'],
    ['SKU-102', 'Cloud Vault License', 'Software', '$12.00', '850'],
    ['SKU-103', 'Document Scanner Stand', 'Accessory', '$29.99', '45'],
  ]);
  const [newSheetTitle, setNewSheetTitle] = useState('Inventory_Ledger_2026');

  // Convert PDF -> Excel
  const handlePdfToExcel = async () => {
    const { blob, fileName } = await FormatConverterEngine.convertPdfToExcel(pdfTitle, pdfTextSnippet);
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
    onOpenFile(saved);
  };

  // Convert Text -> PDF
  const handleTextToPdf = () => {
    const { blob, fileName } = FormatConverterEngine.convertTextToPdf(rawText, textDocTitle);
    const url = URL.createObjectURL(blob);
    const saved = registerGeneratedFile(
      fileName,
      '/Converted',
      'PDF',
      'application/pdf',
      blob.size,
      url,
      ['Converted', 'PDF'],
      'Rendered Text to PDF'
    );
    onOpenFile(saved);
  };

  // Create New Spreadsheet
  const handleCreateNewSheet = () => {
    const { blob, fileName } = FormatConverterEngine.createNewSpreadsheet(newSheetTitle, gridRows);
    const url = URL.createObjectURL(blob);
    const saved = registerGeneratedFile(
      fileName,
      '/Documents',
      'EXCEL',
      'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
      blob.size,
      url,
      ['Spreadsheet', 'Excel'],
      'Created New Spreadsheet'
    );
    onOpenFile(saved);
  };

  const addGridRow = () => {
    setGridRows((prev) => [...prev, ['NEW', 'Item', 'Category', '$0.00', '0']]);
  };

  const updateGridCell = (rIdx: number, cIdx: number, val: string) => {
    setGridRows((prev) =>
      prev.map((row, r) => (r === rIdx ? row.map((cell, c) => (c === cIdx ? val : cell)) : row))
    );
  };

  return (
    <div className="flex-1 flex flex-col min-h-screen bg-slate-950 text-slate-100 pb-20 md:pb-8">
      {/* Header */}
      <div className="border-b border-slate-800/80 bg-slate-900/50 px-4 md:px-8 py-3.5 flex items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <button
            onClick={onBack}
            className="p-1.5 text-slate-400 hover:text-slate-200 bg-slate-900 border border-slate-800 rounded-lg transition-colors"
          >
            <ArrowLeft className="w-4 h-4" />
          </button>
          <div>
            <h2 className="text-base font-bold text-white flex items-center gap-2">
              <FileSpreadsheet className="w-4 h-4 text-cyan-400" />
              <span>Format Conversion Utility Suite</span>
            </h2>
            <p className="text-xs text-slate-400">
              Native OOXML Excel parsing, multi-page PDF generation, and CSV extraction
            </p>
          </div>
        </div>
      </div>

      <div className="p-4 md:p-8 max-w-5xl mx-auto w-full space-y-6">
        {/* Navigation Tabs */}
        <div className="flex items-center gap-2 overflow-x-auto pb-1 border-b border-slate-800">
          {[
            { id: 'pdf_excel', label: 'PDF → Excel (.xlsx)' },
            { id: 'text_pdf', label: 'Text → PDF' },
            { id: 'new_sheet', label: 'New Spreadsheet Grid' },
          ].map((tab) => (
            <button
              key={tab.id}
              onClick={() => setActiveTab(tab.id as any)}
              className={`px-4 py-2 text-xs font-semibold rounded-t-xl transition-colors whitespace-nowrap ${
                activeTab === tab.id
                  ? 'bg-slate-900 text-cyan-400 border-t-2 border-cyan-400 border-x border-slate-800'
                  : 'text-slate-400 hover:text-slate-200'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        {/* Tab 1: PDF to Excel (.xlsx) */}
        {activeTab === 'pdf_excel' && (
          <div className="p-6 rounded-2xl bg-slate-900/80 border border-slate-800 shadow-xl space-y-5">
            <div>
              <h3 className="text-sm font-bold text-white">Extract PDF Stream to Excel Workbook (.xlsx)</h3>
              <p className="text-xs text-slate-400 mt-0.5">
                Paste tabular comma-separated text or sample invoice stream to generate OpenXML spreadsheet.
              </p>
            </div>

            <div>
              <label className="text-xs text-slate-400 block mb-1">Target Workbook Name</label>
              <input
                type="text"
                value={pdfTitle}
                onChange={(e) => setPdfTitle(e.target.value)}
                className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs text-white focus:outline-none focus:border-cyan-500 font-mono"
              />
            </div>

            <div>
              <label className="text-xs text-slate-400 block mb-1">CSV / Tabular Data Stream</label>
              <textarea
                rows={6}
                value={pdfTextSnippet}
                onChange={(e) => setPdfTextSnippet(e.target.value)}
                className="w-full bg-slate-950 border border-slate-800 rounded-xl p-3 text-xs text-slate-200 font-mono focus:outline-none focus:border-cyan-500"
              />
            </div>

            <button
              onClick={handlePdfToExcel}
              className="px-5 py-2.5 bg-cyan-400 hover:bg-cyan-300 text-slate-950 font-bold text-xs rounded-xl shadow-md transition-colors flex items-center gap-2"
            >
              <FileSpreadsheet className="w-4 h-4" />
              <span>Convert & Save to /Converted (.xlsx)</span>
            </button>
          </div>
        )}

        {/* Tab 2: Text to PDF */}
        {activeTab === 'text_pdf' && (
          <div className="p-6 rounded-2xl bg-slate-900/80 border border-slate-800 shadow-xl space-y-5">
            <div>
              <h3 className="text-sm font-bold text-white">Render Plain Text or Notes to PDF</h3>
              <p className="text-xs text-slate-400 mt-0.5">
                Formats raw markdown or notes onto A4 paper with automated page-wrapping and headers.
              </p>
            </div>

            <div>
              <label className="text-xs text-slate-400 block mb-1">Document Header Title</label>
              <input
                type="text"
                value={textDocTitle}
                onChange={(e) => setTextDocTitle(e.target.value)}
                className="w-full bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs text-white focus:outline-none focus:border-cyan-500"
              />
            </div>

            <div>
              <label className="text-xs text-slate-400 block mb-1">Document Body Text</label>
              <textarea
                rows={8}
                value={rawText}
                onChange={(e) => setRawText(e.target.value)}
                className="w-full bg-slate-950 border border-slate-800 rounded-xl p-3 text-xs text-slate-200 font-mono focus:outline-none focus:border-cyan-500 leading-relaxed"
              />
            </div>

            <button
              onClick={handleTextToPdf}
              className="px-5 py-2.5 bg-cyan-400 hover:bg-cyan-300 text-slate-950 font-bold text-xs rounded-xl shadow-md transition-colors flex items-center gap-2"
            >
              <FileText className="w-4 h-4" />
              <span>Render to PDF & Save</span>
            </button>
          </div>
        )}

        {/* Tab 3: Interactive New Spreadsheet Grid */}
        {activeTab === 'new_sheet' && (
          <div className="p-6 rounded-2xl bg-slate-900/80 border border-slate-800 shadow-xl space-y-5">
            <div className="flex flex-wrap items-center justify-between gap-4">
              <div>
                <h3 className="text-sm font-bold text-white">Interactive Spreadsheet Creator</h3>
                <p className="text-xs text-slate-400 mt-0.5">
                  Direct in-vault spreadsheet table editor with one-click export to .xlsx
                </p>
              </div>

              <div className="flex items-center gap-2">
                <button
                  onClick={addGridRow}
                  className="px-3 py-1.5 bg-slate-800 hover:bg-slate-750 text-slate-200 rounded-lg text-xs font-medium border border-slate-700 flex items-center gap-1.5"
                >
                  <Plus className="w-3.5 h-3.5 text-cyan-400" />
                  <span>Add Row</span>
                </button>
                <button
                  onClick={handleCreateNewSheet}
                  className="px-4 py-1.5 bg-cyan-400 hover:bg-cyan-300 text-slate-950 font-bold text-xs rounded-lg shadow-sm flex items-center gap-1.5"
                >
                  <Check className="w-3.5 h-3.5" />
                  <span>Export .xlsx</span>
                </button>
              </div>
            </div>

            <div>
              <label className="text-xs text-slate-400 block mb-1">Workbook File Name</label>
              <input
                type="text"
                value={newSheetTitle}
                onChange={(e) => setNewSheetTitle(e.target.value)}
                className="w-full max-w-sm bg-slate-950 border border-slate-800 rounded-lg px-3 py-1.5 text-xs text-white focus:outline-none focus:border-cyan-500 font-mono"
              />
            </div>

            {/* Editable Grid */}
            <div className="overflow-x-auto border border-slate-800 rounded-xl bg-slate-950">
              <table className="w-full text-left text-xs border-collapse">
                <thead>
                  <tr className="bg-slate-900/80 border-b border-slate-800 text-slate-400 font-mono">
                    {gridRows[0].map((header, c) => (
                      <th key={c} className="p-2 border-r border-slate-800 last:border-r-0">
                        <input
                          type="text"
                          value={header}
                          onChange={(e) => updateGridCell(0, c, e.target.value)}
                          className="bg-transparent text-slate-200 font-semibold focus:outline-none w-full"
                        />
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60 font-mono tabular-nums text-slate-300">
                  {gridRows.slice(1).map((row, r) => (
                    <tr key={r} className="hover:bg-slate-900/40">
                      {row.map((cell, c) => (
                        <td key={c} className="p-2 border-r border-slate-800/80 last:border-r-0">
                          <input
                            type="text"
                            value={cell}
                            onChange={(e) => updateGridCell(r + 1, c, e.target.value)}
                            className="bg-transparent text-slate-300 focus:outline-none w-full"
                          />
                        </td>
                      ))}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
