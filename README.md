# TeleVault — Web Edition (React + TypeScript + Vite)

TeleVault is a zero-trust Telegram-integrated file storage, document scanner, format converter, and offline-ready cloud file manager rewritten from Android Kotlin/Jetpack Compose into a modern, responsive React web application.

---

## 🌟 Core Features & Architecture

### 1. Zero-Trust Telegram Cloud Storage & MTProto Sync
- **Saved Messages Storage**: Back up files directly to personal Telegram Saved Messages cloud storage.
- **Dedicated Private Vault Groups & Forum Topics**: Automatically organize files by folders into distinct Telegram forum topics.
- **Real-Time Transfer Manager**: Track background upload and download tasks with live byte progress, cancel, and retry capabilities.
- **Remote Session Management**: View all active connected devices and terminate unauthorized sessions remotely.

### 2. Explorer & Folder Hierarchy
- **Breadcrumb Navigation**: Full hierarchical folder path navigation with parent and child tree exploration.
- **Folder Accents & Secret Vault**: Color-coded folders (Cyan, Cobalt, Emerald, Amber, Violet, Coral) with private PIN/biometric lock isolation.
- **Comprehensive Search & Multi-Filters**: Filter by category (PDF, Excel, Photos, Documents, Audio, Video), tags, date, size, and sync status.

### 3. Media Gallery
- Categorized photo, video, and audio gallery with high-resolution visual previews.
- In-app media playback controls and multi-select batch management.

### 4. Scanner Studio
- **Camera & Image Importer**: Live webcam framing or image file import.
- **Perspective Deskew & Shadow-Clearing Engine**: 8 real-time document enhancement filters (Magic Color, Vivid / ID Card, Crisp B&W, Seal & Stamp Color, Shadow Clear, Grayscale, Receipt).
- **Document Classifier**: Automated detection of IDs, Receipts, Invoices, Contracts, and Books.
- **Multi-Page Compilation**: Compile into standard A4/Letter PDFs with custom footer notes and page numbers, or stitch into vertical Long Images.

### 5. Format Conversion & Tools Hub
- **Photo Optimizer & Compressor**: Quality slider, max resolution downscaling, rotation, and JPEG/PNG/WebP transcoding with live byte savings.
- **PDF ⇄ Excel (.xlsx)**: Extract tabular streams to OpenXML spreadsheets and export workbooks to paginated PDF.
- **Text ⇄ PDF**: Convert raw markdown and notes into formatted PDF documents.
- **Interactive Spreadsheet Grid**: In-vault table editor with direct `.xlsx` export.

### 6. Storage Optimizer & Offline Cache
- **Storage Usage Analyzer**: Clear synced local device cache while preserving files securely in Telegram Cloud.
- **Offline Priority Pinning**: Pin critical files for zero-latency local availability protected with hardware AES-256 cipher simulation.

---

## 🚀 Development & Build

```bash
# Run local development server (Port 3000, 0.0.0.0)
npm run dev

# Production build
npm run build
```
