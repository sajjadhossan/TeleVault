# TeleVault — Architectural Blueprint

## 1. Executive Summary
**TeleVault** is an Android-native (Kotlin + Jetpack Compose + Material 3) Telegram-integrated file storage, document scanning, media management, and format conversion suite built for Google Play Store compliance, zero-trust cloud synchronization, and encrypted offline access.

---

## 2. Layered Clean Architecture (MVVM + Unidirectional Data Flow)

```
┌─────────────────────────────────────────────────────────────────────────┐
│ Presentation Layer (Jetpack Compose + Material 3 + Navigation Compose)  │
│  • TelegramLoginScreen (TDLib Phone -> Official Telegram OTP -> 2FA)    │
│  • ExplorerScreen (Automated Folder Scanner + Breadcrumb Tree Nav)      │
│  • GalleryScreen (Categorized Photo Grid, Video Player, Audio Player)   │
│  • ScannerStudioScreen (CameraX + 4-Corner Auto-Crop + Shadow Clearing) │
│  • ToolsHubScreen (Photo Crop/Compress, PDF<->Excel, PDF<->Image)       │
│  • FileViewerScreen (Native PdfRenderer, OOXML .xlsx Grid, Media, Text) │
│  • TelegramCloudScreen (Auto-Backup Toggle, Optional Google Index Sync, │
│    AES-256-GCM Offline Lock + Real-Time Backup Activity Log)            │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ StateFlow<UiState> / Events
┌───────────────────────────────────▼─────────────────────────────────────┐
│ Domain / Processing Engines (Coroutines + Dispatchers.Default/IO)       │
│  • DocumentProcessor: Edge-luminance 4-corner detection, perspective    │
│    homography deskew (Matrix.setPolyToPoly), illumination-division      │
│    shadow clearing, Magic Color, adaptive B&W thresholding              │
│  • PhotoOptimizerEngine: Interactive aspect-ratio crop, rotation,       │
│    quality/resolution JPEG/WEBP/PNG compression with live byte savings  │
│  • FormatConverterEngine:                                               │
│      - PDF -> Excel (.xlsx) & CSV (PDF stream parser + OOXML ZIP)       │
│      - Excel (.xlsx/.csv) -> Multi-page PDF (XmlPullParser + PdfDoc)    │
│      - Images -> Multi-page A4 PDF (PdfDocument)                        │
│      - PDF -> High-res PNG/JPEG pages (PdfRenderer)                     │
│      - Image format transcoding (JPEG <-> PNG <-> WEBP)                 │
│  • FileScannerEngine: Recursive SAF OpenDocumentTree scanner, zero-perm │
│    Photo Picker / Document Picker importer, SHA-256 deduplication       │
│  • OfflineCryptoManager: Android KeyStore AES-256-GCM encryption +      │
│    salted SHA-256 offline vault passcode verification                   │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ Repository Interfaces
┌───────────────────────────────────▼─────────────────────────────────────┐
│ Data & Synchronization Layer (Offline-First Room + TDLib + Firestore)   │
│  • TdLibClientManager (org.drinkless.tdlib / MTProto):                  │
│      - Official Telegram Phone -> OTP -> Optional 2FA Cloud Password    │
│      - Resolves user's Saved Messages chat (CreatePrivateChat)          │
│      - Automatic background SendMessage(InputMessageDocument) uploads   │
│        with real-time UpdateFile upload progress tracking               │
│  • Room Database (VaultDatabase): Primary local file index, folder tree │
│    cache, Telegram backup status, encrypted flags & sync activity log   │
│  • Optional Firebase Firestore (Named Enterprise DB): Multi-device      │
│    metadata sync under /users/{uid}/... strictly gated by Google Auth   │
│  • DataStore Preferences: Auto-backup toggle, PIN hash, theme presets   │
└─────────────────────────────────────────────────────────────────────────┘
```

---

## 3. Data Model & Auto-Backup Synchronization Flow
- **Primary Drive & Backup Pipeline (Telegram Saved Messages + Room)**:
  1. Users log in directly with their Telegram phone number, enter the official OTP delivered to their Telegram app (and 2FA Cloud Password if enabled), and connect their personal Saved Messages vault.
  2. Every imported, SAF-scanned, document-scanned, compressed, or format-converted file writes immediately to app-private storage (`filesDir/televault/`) and **Room (`VaultDatabase`)** so the UI updates in `< 16ms` even offline.
  3. With **Auto-Backup to Telegram** enabled (default ON), `VaultRepository` automatically queues a background MTProto upload via `TdLibClientManager.uploadFileToSavedMessages(...)` and stores the confirmed `telegramFileId` and `telegramMessageId`.
- **Optional Cross-Device Index Sync (Firebase Firestore)**:
  - Strictly gated behind Google Sign-In (`CredentialManager` + `GetSignInWithGoogleOption`); zero unauthenticated queries are ever executed.
  - Mirrors `/users/{uid}/vaultFolders`, `/users/{uid}/vaultFiles`, and `/users/{uid}/syncActivities` under zero-trust `firestore.rules`.

---

## 4. Security & Google Play Store Compliance Matrix
| Requirement | Implementation |
|---|---|
| **Play Storage Policy** | Zero broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_*`, `MANAGE_EXTERNAL_STORAGE` omitted). Uses zero-permission **Android Photo Picker** (`PickMultipleVisualMedia`) and **Storage Access Framework** (`OpenDocumentTree` / `OpenMultipleDocuments`). |
| **Camera Permission** | Runtime `CAMERA` permission requested via `ActivityResultContracts.RequestPermission()` with full gallery-import fallback when denied. |
| **Authentication** | Primary Telegram Account MTProto Auth (Phone → Official Telegram OTP → 2FA Password) via TDLib + optional Google Sign-In via Jetpack `CredentialManager`. |
| **Zero-Trust Rules** | Strict per-user isolation under `/users/{uid}/...`, `isValid[Entity]` schema guards, immutable `createdAt`, verified via `firestore.test.js` on local Firestore emulator. |
| **Offline Encryption** | Android KeyStore-backed `AES/GCM/NoPadding` (256-bit) encryption for pinned offline vault files + optional salted SHA-256 PIN lock. |
| **Secrets Hygiene** | No hardcoded API IDs or hashes; `TELEGRAM_API_ID` and `TELEGRAM_API_HASH` injected via Secrets Gradle Plugin (`BuildConfig`) from `.env` / AI Studio Secrets panel. |
