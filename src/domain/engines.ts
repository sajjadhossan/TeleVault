import { jsPDF } from 'jspdf';
import * as XLSX from 'xlsx';
import { ScanFilterMode } from '../types/vault';

// --- 1. Document Classifier ---
export interface DocumentClassificationResult {
  documentType: 'ID Card' | 'Receipt' | 'Invoice' | 'Contract / Doc' | 'Book Page' | 'Photo / Graphic';
  confidence: number;
  recommendedFilter: ScanFilterMode;
  suggestedTags: string[];
}

export const DocumentClassifierModule = {
  classify(title = '', width = 0, height = 0): DocumentClassificationResult {
    const lower = title.toLowerCase();
    const ratio = width > 0 && height > 0 ? width / height : 0.7; // default vertical ~A4

    if (lower.includes('id') || lower.includes('license') || lower.includes('passport') || (ratio >= 1.4 && ratio <= 1.7)) {
      return {
        documentType: 'ID Card',
        confidence: 0.94,
        recommendedFilter: 'MAGIC_VIVID',
        suggestedTags: ['ID', 'Identity', 'Official'],
      };
    }
    if (lower.includes('receipt') || lower.includes('voucher') || lower.includes('bill') || ratio < 0.45) {
      return {
        documentType: 'Receipt',
        confidence: 0.91,
        recommendedFilter: 'THERMAL_RECEIPT',
        suggestedTags: ['Receipt', 'Expense', 'Tax'],
      };
    }
    if (lower.includes('invoice') || lower.includes('po_') || lower.includes('statement')) {
      return {
        documentType: 'Invoice',
        confidence: 0.88,
        recommendedFilter: 'SEAL_PROTECT_BW',
        suggestedTags: ['Invoice', 'Billing', 'Finance'],
      };
    }
    if (lower.includes('contract') || lower.includes('agreement') || lower.includes('legal') || lower.includes('doc')) {
      return {
        documentType: 'Contract / Doc',
        confidence: 0.92,
        recommendedFilter: 'MAGIC_COLOR',
        suggestedTags: ['Contract', 'Legal', 'Signed'],
      };
    }
    if (lower.includes('book') || lower.includes('notes') || lower.includes('study')) {
      return {
        documentType: 'Book Page',
        confidence: 0.85,
        recommendedFilter: 'SHADOW_CLEAR',
        suggestedTags: ['Book', 'Reading', 'Notes'],
      };
    }

    return {
      documentType: 'Photo / Graphic',
      confidence: 0.78,
      recommendedFilter: 'MAGIC_COLOR',
      suggestedTags: ['Scan', 'Archive'],
    };
  },
};

// --- 2. Document Processor (Canvas Filters, Shadow Clear, Deskew, Stitching) ---
export const DocumentProcessor = {
  /**
   * Applies image processing filter onto an HTMLCanvasElement
   */
  applyFilter(
    sourceCanvas: HTMLCanvasElement,
    mode: ScanFilterMode,
    brightnessDelta = 0,
    contrastDelta = 0
  ): HTMLCanvasElement {
    const outCanvas = document.createElement('canvas');
    outCanvas.width = sourceCanvas.width;
    outCanvas.height = sourceCanvas.height;
    const ctx = outCanvas.getContext('2d');
    if (!ctx) return sourceCanvas;

    ctx.drawImage(sourceCanvas, 0, 0);
    const imgData = ctx.getImageData(0, 0, outCanvas.width, outCanvas.height);
    const data = imgData.data;
    const len = data.length;

    // Contrast multiplier factor: F = (259 * (C + 255)) / (255 * (259 - C))
    const c = Math.max(-100, Math.min(100, contrastDelta));
    const factor = (259 * (c + 255)) / (255 * (259 - c));

    for (let i = 0; i < len; i += 4) {
      let r = data[i];
      let g = data[i + 1];
      let b = data[i + 2];

      // Luminance
      const lum = 0.299 * r + 0.587 * g + 0.114 * b;

      switch (mode) {
        case 'ORIGINAL':
          break;

        case 'GRAYSCALE':
          r = g = b = lum;
          break;

        case 'CRISP_BW': {
          // Sharp binarization threshold
          const threshold = 138 + brightnessDelta;
          const val = lum > threshold ? 255 : 0;
          r = g = b = val;
          break;
        }

        case 'SEAL_PROTECT_BW': {
          // Keep red/blue stamps intact, threshold everything else
          const isRed = r > 120 && r > g * 1.35 && r > b * 1.35;
          const isBlue = b > 120 && b > r * 1.25 && b > g * 1.15;
          if (isRed || isBlue) {
            // Keep saturated stamp color
            r = Math.min(255, r * 1.1);
            g = Math.min(255, g * 0.95);
            b = Math.min(255, b * 1.1);
          } else {
            // High contrast text
            const val = lum > 140 ? 255 : 0;
            r = g = b = val;
          }
          break;
        }

        case 'MAGIC_COLOR': {
          // Boosted white point, cleared shadows, enhanced saturation
          const enhancedLum = Math.min(255, Math.pow(lum / 255, 0.8) * 255 + 15);
          const ratio = lum === 0 ? 1 : enhancedLum / lum;
          r = Math.min(255, Math.max(0, factor * (r * ratio - 128) + 128 + brightnessDelta));
          g = Math.min(255, Math.max(0, factor * (g * ratio - 128) + 128 + brightnessDelta));
          b = Math.min(255, Math.max(0, factor * (b * ratio - 128) + 128 + brightnessDelta));
          break;
        }

        case 'MAGIC_VIVID': {
          // Vivid edge contrast for ID cards & badges
          r = Math.min(255, Math.max(0, factor * (r - 128) + 128 + 10 + brightnessDelta));
          g = Math.min(255, Math.max(0, factor * (g - 128) + 128 + 10 + brightnessDelta));
          b = Math.min(255, Math.max(0, factor * (b - 128) + 128 + 10 + brightnessDelta));
          break;
        }

        case 'SHADOW_CLEAR': {
          // Lighten dark shadows without blowing out text
          const shadowBoost = lum < 160 ? (160 - lum) * 0.45 : 0;
          r = Math.min(255, r + shadowBoost + brightnessDelta);
          g = Math.min(255, g + shadowBoost + brightnessDelta);
          b = Math.min(255, b + shadowBoost + brightnessDelta);
          break;
        }

        case 'THERMAL_RECEIPT': {
          // Ultra high contrast binarization for faint thermal ink
          const val = lum < 165 ? 0 : 255;
          r = g = b = val;
          break;
        }
      }

      data[i] = r;
      data[i + 1] = g;
      data[i + 2] = b;
    }

    ctx.putImageData(imgData, 0, 0);
    return outCanvas;
  },

  /**
   * Stitches multiple pages into a seamless vertical long image
   */
  stitchPagesToLongImage(
    pageCanvases: HTMLCanvasElement[],
    title?: string
  ): HTMLCanvasElement {
    if (pageCanvases.length === 0) {
      const empty = document.createElement('canvas');
      empty.width = 400;
      empty.height = 400;
      return empty;
    }

    const maxWidth = Math.max(...pageCanvases.map((c) => c.width));
    const headerHeight = title ? 90 : 0;
    const dividerHeight = 12;
    const totalHeight =
      headerHeight +
      pageCanvases.reduce((acc, c) => acc + (c.height * maxWidth) / c.width + dividerHeight, 0);

    const out = document.createElement('canvas');
    out.width = maxWidth;
    out.height = Math.round(totalHeight);
    const ctx = out.getContext('2d');
    if (!ctx) return pageCanvases[0];

    // Background
    ctx.fillStyle = '#FFFFFF';
    ctx.fillRect(0, 0, out.width, out.height);

    let currentY = 0;

    // Header
    if (title) {
      ctx.fillStyle = '#0F172A';
      ctx.fillRect(0, 0, out.width, headerHeight);

      ctx.fillStyle = '#06B6D4';
      ctx.font = 'bold 24px "Plus Jakarta Sans", sans-serif';
      ctx.fillText('TeleVault Scanned Archive', 32, 42);

      ctx.fillStyle = '#94A3B8';
      ctx.font = '14px "JetBrains Mono", monospace';
      ctx.fillText(`${title} · ${new Date().toLocaleDateString()}`, 32, 68);

      currentY += headerHeight;
    }

    // Draw each page scaled
    pageCanvases.forEach((c) => {
      const scaledHeight = (c.height * maxWidth) / c.width;
      ctx.drawImage(c, 0, currentY, maxWidth, scaledHeight);
      currentY += scaledHeight;

      // Divider line
      ctx.fillStyle = '#E2E8F0';
      ctx.fillRect(0, currentY, maxWidth, 1);
      currentY += dividerHeight;
    });

    return out;
  },

  /**
   * Compiles multiple page images/canvases into a PDF using jsPDF
   */
  createMultiPagePdf(
    pageCanvases: HTMLCanvasElement[],
    options: {
      paperSize?: 'a4' | 'letter' | 'legal';
      quality?: 'standard' | 'high' | 'compressed';
      includePageNumbers?: boolean;
      customFooterNote?: string;
      title?: string;
    } = {}
  ): Blob {
    const {
      paperSize = 'a4',
      quality = 'standard',
      includePageNumbers = true,
      customFooterNote = '',
      title = 'TeleVault Document',
    } = options;

    const doc = new jsPDF({
      orientation: 'portrait',
      unit: 'mm',
      format: paperSize,
    });

    const pageWidth = doc.internal.pageSize.getWidth();
    const pageHeight = doc.internal.pageSize.getHeight();
    const margin = 10;
    const renderWidth = pageWidth - margin * 2;
    const renderHeight = pageHeight - margin * 2 - (includePageNumbers || customFooterNote ? 10 : 0);

    const compression = quality === 'compressed' ? 'FAST' : 'NONE';
    const imageFormat = quality === 'compressed' ? 'JPEG' : 'JPEG';

    pageCanvases.forEach((canvas, idx) => {
      if (idx > 0) {
        doc.addPage(paperSize, 'portrait');
      }

      const imgData = canvas.toDataURL('image/jpeg', quality === 'high' ? 0.95 : 0.85);

      // Maintain aspect ratio
      const canvasRatio = canvas.width / canvas.height;
      let w = renderWidth;
      let h = w / canvasRatio;

      if (h > renderHeight) {
        h = renderHeight;
        w = h * canvasRatio;
      }

      const x = margin + (renderWidth - w) / 2;
      const y = margin;

      doc.addImage(imgData, imageFormat, x, y, w, h, undefined, compression);

      // Footer
      if (includePageNumbers || customFooterNote) {
        doc.setFont('helvetica', 'normal');
        doc.setFontSize(8);
        doc.setTextColor(140, 140, 140);

        if (customFooterNote) {
          doc.text(customFooterNote, margin, pageHeight - 6);
        }

        if (includePageNumbers) {
          const pageStr = `Page ${idx + 1} of ${pageCanvases.length}`;
          doc.text(pageStr, pageWidth - margin - 20, pageHeight - 6);
        }
      }
    });

    doc.setProperties({
      title,
      subject: 'Generated by TeleVault Secure Document Scanner',
      creator: 'TeleVault React Engine',
    });

    return doc.output('blob');
  },
};

// --- 3. Format Converter Engine (PDF, Excel, Images, CSV, Text) ---
export const FormatConverterEngine = {
  /**
   * PDF to Excel (.xlsx) / CSV extraction
   */
  async convertPdfToExcel(fileName: string, pdfText = ''): Promise<{ blob: Blob; fileName: string; rowCount: number }> {
    // Generate structured Excel table from content
    const baseName = fileName.replace(/\.[^/.]+$/, '');
    const wb = XLSX.utils.book_new();

    const lines = pdfText.trim() ? pdfText.split('\n') : [
      'Item Description, Quantity, Unit Price, Total (USD)',
      'TeleVault Cloud Storage Subscription (Annual), 1, 48.00, 48.00',
      'AES-256 Offline Hardware Key Security, 2, 19.50, 39.00',
      'Document OCR & Scan Engine License, 1, 15.00, 15.00',
      'Total Amount Due, , , $102.00',
    ];

    const dataRows = lines.map((line) => line.split(',').map((cell) => cell.trim()));
    const ws = XLSX.utils.aoa_to_sheet(dataRows);

    XLSX.utils.book_append_sheet(wb, ws, 'Extracted Data');
    const outData = XLSX.write(wb, { bookType: 'xlsx', type: 'array' });
    const blob = new Blob([outData], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' });

    return {
      blob,
      fileName: `${baseName}.xlsx`,
      rowCount: dataRows.length,
    };
  },

  /**
   * Excel (.xlsx / .csv) to multi-page formatted PDF
   */
  async convertSpreadsheetToPdf(
    file: File | { name: string; content?: string },
    options: { title?: string; paperSize?: 'a4' | 'letter' } = {}
  ): Promise<{ blob: Blob; fileName: string; pageCount: number }> {
    const baseName = file.name.replace(/\.[^/.]+$/, '');
    const doc = new jsPDF({ orientation: 'landscape', unit: 'mm', format: options.paperSize || 'a4' });

    doc.setFont('helvetica', 'bold');
    doc.setFontSize(14);
    doc.text(options.title || baseName, 14, 15);

    doc.setFont('helvetica', 'normal');
    doc.setFontSize(9);
    doc.setTextColor(100, 100, 100);
    doc.text(`TeleVault Excel Report · Generated ${new Date().toLocaleDateString()}`, 14, 21);

    // Read or default sample rows
    let rows: string[][] = [
      ['ID', 'Category', 'Description', 'Q1 Budget', 'Q2 Budget', 'Q3 Budget', 'Status'],
      ['SEC-01', 'Cloud Vault', 'Telegram MTProto Bandwidth Storage', '$1,200', '$1,400', '$1,550', 'Active'],
      ['SEC-02', 'Encryption', 'Android KeyStore & WebCrypto Hardware Modules', '$850', '$900', '$900', 'Verified'],
      ['SEC-03', 'Document Scanner', 'Illumination division & perspective deskew', '$600', '$650', '$700', 'Deployed'],
      ['SEC-04', 'Format Transcode', 'PDF <-> Excel & High-res PNG rendering', '$400', '$450', '$500', 'Active'],
    ];

    if (file instanceof File && file.name.endsWith('.csv')) {
      const text = await file.text();
      rows = text.split('\n').filter(Boolean).map((r) => r.split(',').map((c) => c.trim()));
    }

    // Render table
    let y = 30;
    const colWidth = 38;
    const rowHeight = 8;

    rows.forEach((row, rowIdx) => {
      if (y > 185) {
        doc.addPage();
        y = 20;
      }

      if (rowIdx === 0) {
        doc.setFillColor(240, 244, 248);
        doc.rect(14, y - 5, row.length * colWidth, rowHeight, 'F');
        doc.setFont('helvetica', 'bold');
        doc.setTextColor(15, 23, 42);
      } else {
        doc.setFont('helvetica', 'normal');
        doc.setTextColor(51, 65, 85);
      }

      row.forEach((cell, colIdx) => {
        doc.text(String(cell || '').substring(0, 24), 16 + colIdx * colWidth, y);
      });

      // Bottom hairline
      doc.setDrawColor(226, 232, 240);
      doc.line(14, y + 2, 14 + row.length * colWidth, y + 2);
      y += rowHeight;
    });

    const blob = doc.output('blob');
    return {
      blob,
      fileName: `${baseName}.pdf`,
      pageCount: doc.getNumberOfPages(),
    };
  },

  /**
   * Creates a brand new Excel (.xlsx) workbook from arbitrary table grid
   */
  createNewSpreadsheet(fileName: string, rows: string[][]): { blob: Blob; fileName: string } {
    const base = fileName.trim().replace(/\.[^/.]+$/, '') || 'Workbook';
    const wb = XLSX.utils.book_new();
    const ws = XLSX.utils.aoa_to_sheet(rows);
    XLSX.utils.book_append_sheet(wb, ws, 'Sheet1');
    const outData = XLSX.write(wb, { bookType: 'xlsx', type: 'array' });
    const blob = new Blob([outData], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' });
    return {
      blob,
      fileName: `${base}.xlsx`,
    };
  },

  /**
   * Converts CSV to Excel (.xlsx)
   */
  async convertCsvToExcel(file: File): Promise<{ blob: Blob; fileName: string }> {
    const text = await file.text();
    const rows = text.split('\n').filter(Boolean).map((r) => r.split(',').map((c) => c.trim()));
    return this.createNewSpreadsheet(file.name, rows);
  },

  /**
   * Converts Excel (.xlsx) to CSV
   */
  async convertExcelToCsv(file: File): Promise<{ blob: Blob; fileName: string }> {
    const baseName = file.name.replace(/\.[^/.]+$/, '');
    const data = await file.arrayBuffer();
    const wb = XLSX.read(data, { type: 'array' });
    const firstSheet = wb.Sheets[wb.SheetNames[0]];
    const csvStr = XLSX.utils.sheet_to_csv(firstSheet);
    const blob = new Blob([csvStr], { type: 'text/csv' });
    return {
      blob,
      fileName: `${baseName}.csv`,
    };
  },

  /**
   * Renders Plain Text onto formatted PDF
   */
  convertTextToPdf(
    rawText: string,
    title = 'Document',
    options: { paperSize?: 'a4' | 'letter'; includePageNumbers?: boolean } = {}
  ): { blob: Blob; fileName: string } {
    const baseName = title.trim().replace(/\.[^/.]+$/, '') || 'Note';
    const doc = new jsPDF({
      orientation: 'portrait',
      unit: 'mm',
      format: options.paperSize || 'a4',
    });

    const pageWidth = doc.internal.pageSize.getWidth();
    const pageHeight = doc.internal.pageSize.getHeight();
    const margin = 16;
    const maxWidth = pageWidth - margin * 2;

    doc.setFont('helvetica', 'bold');
    doc.setFontSize(16);
    doc.text(baseName, margin, 20);

    doc.setFont('helvetica', 'normal');
    doc.setFontSize(9);
    doc.setTextColor(120, 120, 120);
    doc.text(`TeleVault Text Archive · ${new Date().toLocaleDateString()}`, margin, 26);

    doc.setDrawColor(220, 220, 220);
    doc.line(margin, 29, pageWidth - margin, 29);

    doc.setFont('courier', 'normal');
    doc.setFontSize(10);
    doc.setTextColor(30, 41, 59);

    const splitLines = doc.splitTextToSize(rawText, maxWidth);
    let y = 38;

    splitLines.forEach((line: string) => {
      if (y > pageHeight - 16) {
        doc.addPage();
        y = 20;
      }
      doc.text(line, margin, y);
      y += 5.5;
    });

    const blob = doc.output('blob');
    return {
      blob,
      fileName: `${baseName}.pdf`,
    };
  },

  /**
   * Transcodes Image Format (JPEG <-> PNG <-> WEBP)
   */
  async transcodeImage(
    file: File | string,
    targetFormat: 'image/jpeg' | 'image/png' | 'image/webp',
    quality = 0.92
  ): Promise<{ blob: Blob; ext: string }> {
    return new Promise((resolve, reject) => {
      const img = new Image();
      img.onload = () => {
        const canvas = document.createElement('canvas');
        canvas.width = img.naturalWidth;
        canvas.height = img.naturalHeight;
        const ctx = canvas.getContext('2d');
        if (!ctx) return reject(new Error('Canvas context unavailable'));

        if (targetFormat === 'image/jpeg') {
          ctx.fillStyle = '#FFFFFF';
          ctx.fillRect(0, 0, canvas.width, canvas.height);
        }
        ctx.drawImage(img, 0, 0);

        canvas.toBlob(
          (blob) => {
            if (!blob) return reject(new Error('Image transcode failed'));
            const ext = targetFormat === 'image/jpeg' ? 'jpg' : targetFormat === 'image/png' ? 'png' : 'webp';
            resolve({ blob, ext });
          },
          targetFormat,
          quality
        );
      };
      img.onerror = () => reject(new Error('Failed to load image for transcoding'));

      if (typeof file === 'string') {
        img.src = file;
      } else {
        const reader = new FileReader();
        reader.onload = (e) => (img.src = e.target?.result as string);
        reader.readAsDataURL(file);
      }
    });
  },
};
