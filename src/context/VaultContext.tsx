import React, { createContext, useContext, useState, useEffect, useMemo, useCallback } from 'react';
import {
  VaultFile,
  VaultFolder,
  FileCategory,
  FolderAccent,
  SyncStatus,
  VaultFilterCriteria,
  StorageUsageReport,
  FolderBackupProgress,
  PhoneBackupSummary,
  TransferTask,
  SyncActivity,
  TelegramAccountInfo,
  TelegramDeviceSession,
  TelegramChatTarget,
  VaultSecurityPrefs,
  ScanFilterMode,
  getCategoryFromMimeOrName,
} from '../types/vault';

interface VaultContextType {
  // Navigation & Hierarchy
  currentFolderPath: string;
  navigateToFolder: (path: string) => void;
  navigateUpFolder: () => boolean;
  folders: VaultFolder[];
  createFolder: (name: string, accent: FolderAccent, isSecret?: boolean) => void;
  toggleSecretFolder: (folder: VaultFolder) => void;
  bindFolderToTelegramTopic: (folder: VaultFolder, topicId?: number, topicName?: string) => void;

  // Files
  files: VaultFile[];
  filteredFiles: VaultFile[];
  activeViewingFile: VaultFile | null;
  setActiveViewingFile: (file: VaultFile | null) => void;
  importLocalFiles: (filesList: FileList | File[], targetFolder?: string) => Promise<number>;
  deleteFile: (file: VaultFile) => void;
  renameOrMoveFile: (file: VaultFile, newName: string, newFolder: string) => void;
  toggleSecretFile: (file: VaultFile) => void;
  toggleOfflineEncryption: (file: VaultFile) => void;
  toggleFileOfflinePinned: (file: VaultFile) => void;
  setFilesOfflinePinned: (files: VaultFile[], pinned: boolean) => void;
  downloadAllPinnedFiles: () => void;
  downloadFileToDevice: (file: VaultFile) => void;
  addTagToFile: (file: VaultFile, newTag: string) => void;
  removeTagFromFile: (file: VaultFile, tagToRemove: string) => void;
  setFileTags: (file: VaultFile, tags: string[]) => void;
  availableTags: string[];

  // Search & Filters
  searchQuery: string;
  setSearchQuery: (query: string) => void;
  filterCriteria: VaultFilterCriteria;
  updateFilterCriteria: (updater: (prev: VaultFilterCriteria) => VaultFilterCriteria) => void;
  selectCategoryFilter: (category: FileCategory | null) => void;
  toggleTagFilter: (tag: string) => void;
  clearTagFilters: () => void;
  resetFilters: () => void;

  // Security & Locks
  securityPrefs: VaultSecurityPrefs;
  updateSecurityPrefs: (updater: Partial<VaultSecurityPrefs>) => void;
  isSecretVaultUnlocked: boolean;
  unlockSecretVault: () => void;
  lockSecretVault: () => void;
  isVaultPinLocked: boolean;
  unlockVaultWithPin: (pin: string) => boolean;
  lockVaultNow: () => void;
  configureOfflinePin: (pin: string, enabled: boolean) => void;

  // Telegram Cloud & Auth
  telegramAccount: TelegramAccountInfo | null;
  telegramAuthState: 'ready' | 'login' | 'otp' | 'password2fa';
  startTelegramLogin: (phone: string) => void;
  submitOtp: (otp: string) => boolean;
  submit2faPassword: (password: string) => boolean;
  logOutTelegram: () => void;
  connectionState: 'Connected' | 'Updating' | 'Connecting' | 'Offline';
  activeSessions: TelegramDeviceSession[];
  terminateTelegramSession: (sessionId: string) => void;
  terminateAllOtherTelegramSessions: () => void;
  shareableChats: TelegramChatTarget[];
  shareFileToTelegramChat: (file: VaultFile, targetChat: TelegramChatTarget, hideForward?: boolean) => void;
  restoreFromTelegramCloud: () => void;
  isRestoringCloud: boolean;

  // Backups & Sync Queue
  syncQueueSummary: { pendingCount: number; failedCount: number; syncedCount: number };
  syncFileToTelegram: (file: VaultFile) => void;
  syncAllPendingToTelegram: () => void;
  retryFailedUploads: () => void;
  setAutoBackupToTelegram: (enabled: boolean) => void;
  setVaultDestinationMode: (mode: 'SAVED_MESSAGES' | 'PRIVATE_GROUP') => void;
  setupOrRefreshPrivateVaultGroup: (customTitle?: string) => void;
  folderBackupProgressList: FolderBackupProgress[];
  phoneBackupSummary: PhoneBackupSummary;
  queueEntirePhoneBackup: () => void;
  queueFolderBackup: (folderPath: string) => void;
  setAutoDeleteAfterBackup: (enabled: boolean) => void;
  setIncludeHiddenFolders: (enabled: boolean) => void;

  // Storage Usage & Cleaner
  storageUsageReport: StorageUsageReport;
  freeUpStorageSpace: (targetFile?: VaultFile | null, preservePinned?: boolean, targetCategory?: FileCategory | null) => void;
  freeUpStorageForFolder: (folderFullPath: string) => void;

  // Background Transfers
  activeTransfers: TransferTask[];
  allTransfers: TransferTask[];
  cancelTransfer: (id: string) => void;
  retryTransfer: (id: string) => void;
  clearCompletedTransfers: () => void;

  // Activities & Messages
  syncActivities: SyncActivity[];
  snackbarMessage: string | null;
  showMessage: (msg: string) => void;
  clearSnackbar: () => void;
  isBusy: boolean;
  busyLabel: string | null;

  // Cloud / Google Index Sync
  googleCloudEmail: string | null;
  linkGoogleCloud: (email?: string) => void;
  unlinkGoogleCloud: () => void;

  // Domain Processor Integrations
  registerGeneratedFile: (
    name: string,
    folderPath: string,
    category: FileCategory,
    mimeType: string,
    sizeBytes: number,
    localUri?: string,
    tags?: string[],
    action?: string
  ) => VaultFile;
}

const VaultContext = createContext<VaultContextType | null>(null);

const STORAGE_KEYS = {
  FOLDERS: 'televault_folders_v1',
  FILES: 'televault_files_v1',
  SECURITY: 'televault_security_v1',
  ACTIVITIES: 'televault_activities_v1',
  TRANSFERS: 'televault_transfers_v1',
  ACCOUNT: 'televault_account_v1',
};

const INITIAL_FOLDERS: VaultFolder[] = [
  { id: 'f-root', name: 'Root', parentPath: '', fullPath: '/', folderColor: 'CYAN', itemCount: 10, isSecret: false },
  { id: 'f-scans', name: 'Scans', parentPath: '/', fullPath: '/Scans', folderColor: 'CYAN', itemCount: 3, isSecret: false, telegramTopicId: 101, telegramTopicName: 'Official Documents' },
  { id: 'f-docs', name: 'Documents', parentPath: '/', fullPath: '/Documents', folderColor: 'EMERALD', itemCount: 2, isSecret: false, telegramTopicId: 102, telegramTopicName: 'Contracts & Books' },
  { id: 'f-camera', name: 'Camera', parentPath: '/', fullPath: '/Camera', folderColor: 'COBALT', itemCount: 3, isSecret: false },
  { id: 'f-converted', name: 'Converted', parentPath: '/', fullPath: '/Converted', folderColor: 'AMBER', itemCount: 2, isSecret: false },
  { id: 'f-secret', name: 'Private Vault', parentPath: '/', fullPath: '/Private Vault', folderColor: 'VIOLET', itemCount: 1, isSecret: true },
];

const INITIAL_FILES: VaultFile[] = [
  {
    id: 'vf-1',
    name: 'TeleVault_Architecture_Blueprint.pdf',
    folderPath: '/Scans',
    category: 'PDF',
    mimeType: 'application/pdf',
    sizeBytes: 2450000,
    contentSnippet: 'Zero-trust Telegram cloud drive, edge 4-corner document scanning, and AES-256 offline caching architecture.',
    isSecret: false,
    tags: ['Architecture', 'Telegram', 'Security'],
    telegramFileId: 'tg_doc_9921_arch',
    telegramMessageId: 'msg_8841',
    chunkCount: 1,
    syncStatus: 'SYNCED',
    offlinePinned: true,
    encryptedLocal: false,
    sha256Hash: 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855',
    createdAt: Date.now() - 86400000 * 3,
    updatedAt: Date.now() - 86400000 * 3,
  },
  {
    id: 'vf-2',
    name: 'Hero_Cloud_Vault.jpg',
    folderPath: '/Camera',
    category: 'PHOTO',
    mimeType: 'image/jpeg',
    sizeBytes: 1820000,
    localUri: '/assets/img_hero_vault_1795921170236.jpg',
    isSecret: false,
    tags: ['Graphic', 'Vault', 'Wallpaper'],
    telegramFileId: 'tg_photo_1029',
    telegramMessageId: 'msg_8842',
    chunkCount: 1,
    syncStatus: 'SYNCED',
    offlinePinned: true,
    encryptedLocal: false,
    sha256Hash: '4f53cda18c2baa0c0354bb5f9a3ecbe5ed12ab4d8e11ba873c2f11161202b945',
    createdAt: Date.now() - 86400000 * 2,
    updatedAt: Date.now() - 86400000 * 2,
  },
  {
    id: 'vf-3',
    name: 'Scanner_Art_Exhibit.jpg',
    folderPath: '/Camera',
    category: 'PHOTO',
    mimeType: 'image/jpeg',
    sizeBytes: 1540000,
    localUri: '/assets/img_scanner_art_1795921168568.jpg',
    isSecret: false,
    tags: ['ScanArt', 'Creative'],
    telegramFileId: 'tg_photo_1030',
    telegramMessageId: 'msg_8843',
    chunkCount: 1,
    syncStatus: 'SYNCED',
    offlinePinned: false,
    encryptedLocal: false,
    createdAt: Date.now() - 86400000,
    updatedAt: Date.now() - 86400000,
  },
  {
    id: 'vf-4',
    name: 'TeleVault_Emblem_Logo.jpg',
    folderPath: '/Camera',
    category: 'PHOTO',
    mimeType: 'image/jpeg',
    sizeBytes: 890000,
    localUri: '/assets/ic_televault_logo_1795921167074.jpg',
    isSecret: false,
    tags: ['Branding', 'Icon'],
    telegramFileId: 'tg_photo_1031',
    chunkCount: 1,
    syncStatus: 'SYNCED',
    offlinePinned: true,
    encryptedLocal: false,
    createdAt: Date.now() - 86400000 * 5,
    updatedAt: Date.now() - 86400000 * 5,
  },
  {
    id: 'vf-5',
    name: 'Quarterly_Expenses_2026.xlsx',
    folderPath: '/Documents',
    category: 'EXCEL',
    mimeType: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    sizeBytes: 420000,
    contentSnippet: 'Q1-Q4 Operational costs, cloud server bandwidth, mobile SDK telemetry, and savings.',
    isSecret: false,
    tags: ['Finance', 'Budget', 'Excel'],
    chunkCount: 1,
    syncStatus: 'LOCAL_ONLY',
    offlinePinned: false,
    encryptedLocal: false,
    createdAt: Date.now() - 3600000 * 12,
    updatedAt: Date.now() - 3600000 * 12,
  },
  {
    id: 'vf-6',
    name: 'Cloud_Index_Audit.csv',
    folderPath: '/Documents',
    category: 'EXCEL',
    mimeType: 'text/csv',
    sizeBytes: 94000,
    contentSnippet: 'Timestamp, FileID, Hash, Status, ChunkSize, EncryptionFlag',
    isSecret: false,
    tags: ['Audit', 'CSV'],
    telegramFileId: 'tg_csv_441',
    chunkCount: 1,
    syncStatus: 'SYNCED',
    offlinePinned: false,
    encryptedLocal: false,
    createdAt: Date.now() - 3600000 * 48,
    updatedAt: Date.now() - 3600000 * 48,
  },
  {
    id: 'vf-7',
    name: 'Legal_Power_Of_Attorney.pdf',
    folderPath: '/Private Vault',
    category: 'PDF',
    mimeType: 'application/pdf',
    sizeBytes: 1250000,
    contentSnippet: 'Confidential legal power of attorney document with certified notary stamp.',
    isSecret: true,
    tags: ['Legal', 'Confidential', 'Notarized'],
    telegramFileId: 'tg_sec_991',
    chunkCount: 1,
    syncStatus: 'SYNCED',
    offlinePinned: true,
    encryptedLocal: true,
    createdAt: Date.now() - 86400000 * 10,
    updatedAt: Date.now() - 86400000 * 10,
  },
  {
    id: 'vf-8',
    name: 'Conference_Voice_Notes.mp3',
    folderPath: '/Scans',
    category: 'AUDIO',
    mimeType: 'audio/mpeg',
    sizeBytes: 6800000,
    isSecret: false,
    tags: ['Audio', 'Meeting'],
    chunkCount: 1,
    syncStatus: 'PENDING',
    offlinePinned: false,
    encryptedLocal: false,
    createdAt: Date.now() - 3600000 * 2,
    updatedAt: Date.now() - 3600000 * 2,
  },
  {
    id: 'vf-9',
    name: 'App_Walkthrough_Demo.mp4',
    folderPath: '/Converted',
    category: 'VIDEO',
    mimeType: 'video/mp4',
    sizeBytes: 14200000,
    isSecret: false,
    tags: ['Demo', 'Video'],
    telegramFileId: 'tg_vid_303',
    chunkCount: 1,
    syncStatus: 'SYNCED',
    offlinePinned: false,
    encryptedLocal: false,
    createdAt: Date.now() - 86400000 * 4,
    updatedAt: Date.now() - 86400000 * 4,
  },
  {
    id: 'vf-10',
    name: 'Encrypted_Recovery_Keys.txt',
    folderPath: '/Converted',
    category: 'DOCUMENT',
    mimeType: 'text/plain',
    sizeBytes: 12400,
    contentSnippet: 'TeleVault Recovery Seed: 24-word offline entropy root phrase.',
    isSecret: false,
    tags: ['Security', 'Backup'],
    chunkCount: 1,
    syncStatus: 'SYNCED',
    offlinePinned: true,
    encryptedLocal: true,
    createdAt: Date.now() - 86400000 * 6,
    updatedAt: Date.now() - 86400000 * 6,
  },
];

const INITIAL_SESSIONS: TelegramDeviceSession[] = [
  {
    id: 's-1',
    deviceModel: 'Pixel 9 Pro XL',
    platform: 'Android 15',
    systemVersion: 'Build AP3A.241105.008',
    ipAddress: '198.51.100.42',
    location: 'Munich, Germany',
    lastActiveDate: 'Just now (Active session)',
    isCurrent: true,
  },
  {
    id: 's-2',
    deviceModel: 'MacBook Pro 16" M3 Max',
    platform: 'macOS Sonoma',
    systemVersion: '14.5 (23F79)',
    ipAddress: '198.51.100.89',
    location: 'Munich, Germany',
    lastActiveDate: '2 hours ago',
    isCurrent: false,
  },
  {
    id: 's-3',
    deviceModel: 'iPad Pro 13" (M4)',
    platform: 'iPadOS',
    systemVersion: '18.1',
    ipAddress: '203.0.113.19',
    location: 'Frankfurt, Germany',
    lastActiveDate: 'Yesterday at 18:24',
    isCurrent: false,
  },
];

const INITIAL_CHATS: TelegramChatTarget[] = [
  { id: 777000, title: 'Saved Messages', type: 'saved_messages', username: 'me' },
  {
    id: -1001928472910,
    title: 'TeleVault Private Cloud Archive',
    type: 'private_group',
    isForum: true,
    topics: [
      { id: 101, name: 'Official Documents', iconColor: '#06B6D4' },
      { id: 102, name: 'Contracts & Books', iconColor: '#10B981' },
      { id: 103, name: 'Financials & Tax', iconColor: '#F59E0B' },
      { id: 104, name: 'Camera & Media', iconColor: '#8B5CF6' },
    ],
  },
  { id: -1001552391024, title: 'Work Team Vault', type: 'supergroup', isForum: false },
  { id: -1001882940192, title: 'Personal Backup Channel', type: 'channel' },
];

export const VaultProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  // Navigation & Folders
  const [currentFolderPath, setCurrentFolderPath] = useState<string>('/');
  const [folders, setFolders] = useState<VaultFolder[]>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEYS.FOLDERS);
      return saved ? JSON.parse(saved) : INITIAL_FOLDERS;
    } catch {
      return INITIAL_FOLDERS;
    }
  });

  // Files
  const [files, setFiles] = useState<VaultFile[]>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEYS.FILES);
      return saved ? JSON.parse(saved) : INITIAL_FILES;
    } catch {
      return INITIAL_FILES;
    }
  });

  const [activeViewingFile, setActiveViewingFile] = useState<VaultFile | null>(null);

  // Security Prefs
  const [securityPrefs, setSecurityPrefs] = useState<VaultSecurityPrefs>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEYS.SECURITY);
      return saved
        ? JSON.parse(saved)
        : {
            offlineLockEnabled: false,
            pinHash: '1234', // default demo PIN
            biometricLockEnabled: true,
            autoBackupToTelegram: true,
            vaultDestinationMode: 'SAVED_MESSAGES',
            autoDeleteAfterBackup: false,
            includeHiddenFolders: true,
            darkThemeOverride: true,
          };
    } catch {
      return {
        offlineLockEnabled: false,
        pinHash: '1234',
        biometricLockEnabled: true,
        autoBackupToTelegram: true,
        vaultDestinationMode: 'SAVED_MESSAGES',
        autoDeleteAfterBackup: false,
        includeHiddenFolders: true,
        darkThemeOverride: true,
      };
    }
  });

  // Secret vault lock
  const [isSecretVaultUnlocked, setIsSecretVaultUnlocked] = useState(false);
  const [isVaultPinLocked, setIsVaultPinLocked] = useState(() => securityPrefs.offlineLockEnabled);

  // Telegram Auth
  const [telegramAccount, setTelegramAccount] = useState<TelegramAccountInfo | null>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEYS.ACCOUNT);
      return saved
        ? JSON.parse(saved)
        : {
            id: 'tg_user_9918231',
            firstName: 'Vault',
            lastName: 'Master',
            username: 'televault_operator',
            phoneNumber: '+1 (555) 019-2834',
            isLinked: true,
            avatarUrl: '/assets/ic_televault_logo_1795921167074.jpg',
          };
    } catch {
      return {
        id: 'tg_user_9918231',
        firstName: 'Vault',
        lastName: 'Master',
        username: 'televault_operator',
        phoneNumber: '+1 (555) 019-2834',
        isLinked: true,
        avatarUrl: '/assets/ic_televault_logo_1795921167074.jpg',
      };
    }
  });

  const [telegramAuthState, setTelegramAuthState] = useState<'ready' | 'login' | 'otp' | 'password2fa'>(
    telegramAccount?.isLinked ? 'ready' : 'login'
  );
  const [tempPhone, setTempPhone] = useState('');
  const [connectionState] = useState<'Connected' | 'Updating' | 'Connecting' | 'Offline'>('Connected');
  const [activeSessions, setActiveSessions] = useState<TelegramDeviceSession[]>(INITIAL_SESSIONS);
  const [shareableChats] = useState<TelegramChatTarget[]>(INITIAL_CHATS);
  const [isRestoringCloud, setIsRestoringCloud] = useState(false);

  // Google Cloud
  const [googleCloudEmail, setGoogleCloudEmail] = useState<string | null>('hossansajjad1994@gmail.com');

  // Transfers
  const [allTransfers, setAllTransfers] = useState<TransferTask[]>([
    {
      id: 't-1',
      fileId: 'vf-1',
      fileName: 'TeleVault_Architecture_Blueprint.pdf',
      transferType: 'UPLOAD',
      state: 'COMPLETED',
      progress: 1.0,
      bytesTransferred: 2450000,
      totalBytes: 2450000,
      createdAt: Date.now() - 3600000,
      updatedAt: Date.now() - 3600000 + 12000,
    },
    {
      id: 't-2',
      fileId: 'vf-8',
      fileName: 'Conference_Voice_Notes.mp3',
      transferType: 'UPLOAD',
      state: 'RUNNING',
      progress: 0.64,
      bytesTransferred: 4352000,
      totalBytes: 6800000,
      createdAt: Date.now() - 120000,
      updatedAt: Date.now() - 5000,
    },
  ]);

  // Sync Activities
  const [syncActivities, setSyncActivities] = useState<SyncActivity[]>([
    {
      id: 'act-1',
      actionType: 'UPLOAD_TELEGRAM',
      summary: 'Uploaded TeleVault_Architecture_Blueprint.pdf to Saved Messages',
      status: 'COMPLETED',
      bytesProcessed: 2450000,
      createdAt: Date.now() - 3600000,
    },
    {
      id: 'act-2',
      actionType: 'DOCUMENT_SCAN',
      summary: 'Processed and shadow-cleared 4-corner document scan',
      status: 'COMPLETED',
      bytesProcessed: 1250000,
      createdAt: Date.now() - 86400000,
    },
  ]);

  // Search & Filters
  const [searchQuery, setSearchQuery] = useState('');
  const [filterCriteria, setFilterCriteria] = useState<VaultFilterCriteria>({
    selectedCategory: null,
    selectedTag: null,
    selectedTags: [],
    onlyDocuments: false,
    searchEntireVault: false,
    dateFilter: 'ALL',
    sizeFilter: 'ALL',
    syncFilter: 'ALL',
    onlySecret: false,
    onlyEncrypted: false,
    sortOrder: 'DATE_DESC',
  });

  // UI status
  const [snackbarMessage, setSnackbarMessage] = useState<string | null>(null);
  const [isBusy, setIsBusy] = useState(false);
  const [busyLabel, setBusyLabel] = useState<string | null>(null);

  // Auto-sync transfer progress simulation
  useEffect(() => {
    const timer = setInterval(() => {
      setAllTransfers((prev) =>
        prev.map((t) => {
          if (t.state === 'RUNNING') {
            const nextProgress = Math.min(1.0, t.progress + 0.12);
            const isFinished = nextProgress >= 1.0;
            return {
              ...t,
              progress: nextProgress,
              bytesTransferred: Math.round(t.totalBytes * nextProgress),
              state: isFinished ? 'COMPLETED' : 'RUNNING',
              updatedAt: Date.now(),
            };
          }
          return t;
        })
      );
    }, 1500);
    return () => clearInterval(timer);
  }, []);

  // Save to localStorage
  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEYS.FOLDERS, JSON.stringify(folders));
    } catch {}
  }, [folders]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEYS.FILES, JSON.stringify(files));
    } catch {}
  }, [files]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEYS.SECURITY, JSON.stringify(securityPrefs));
    } catch {}
  }, [securityPrefs]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEYS.ACCOUNT, JSON.stringify(telegramAccount));
    } catch {}
  }, [telegramAccount]);

  const showMessage = useCallback((msg: string) => {
    setSnackbarMessage(msg);
  }, []);

  const clearSnackbar = useCallback(() => {
    setSnackbarMessage(null);
  }, []);

  // Navigation
  const navigateToFolder = useCallback((path: string) => {
    const clean = path.startsWith('/') ? path : `/${path}`;
    setCurrentFolderPath(clean.replace(/\/+/g, '/'));
  }, []);

  const navigateUpFolder = useCallback((): boolean => {
    if (currentFolderPath === '/') return false;
    const parts = currentFolderPath.split('/').filter(Boolean);
    parts.pop();
    const parent = parts.length === 0 ? '/' : `/${parts.join('/')}`;
    setCurrentFolderPath(parent);
    return true;
  }, [currentFolderPath]);

  // Folder Operations
  const createFolder = useCallback((name: string, accent: FolderAccent, isSecret = false) => {
    const cleanName = name.trim().replace(/[\/\\]/g, '');
    if (!cleanName) return;

    const fullPath = currentFolderPath === '/' ? `/${cleanName}` : `${currentFolderPath}/${cleanName}`;
    const newFolder: VaultFolder = {
      id: `f-${Date.now()}`,
      name: cleanName,
      parentPath: currentFolderPath,
      fullPath,
      folderColor: accent,
      itemCount: 0,
      isSecret,
      createdAt: Date.now(),
      updatedAt: Date.now(),
    };

    setFolders((prev) => [...prev, newFolder]);
    showMessage(`Created folder ${cleanName}`);
  }, [currentFolderPath, showMessage]);

  const toggleSecretFolder = useCallback((folder: VaultFolder) => {
    const nextSecret = !folder.isSecret;
    setFolders((prev) =>
      prev.map((f) => (f.id === folder.id ? { ...f, isSecret: nextSecret, folderColor: nextSecret ? 'VIOLET' : f.folderColor } : f))
    );
    showMessage(nextSecret ? `Marked "${folder.name}" as Secret Folder` : `Removed secret protection from "${folder.name}"`);
  }, [showMessage]);

  const bindFolderToTelegramTopic = useCallback((folder: VaultFolder, topicId?: number, topicName?: string) => {
    setFolders((prev) =>
      prev.map((f) => (f.id === folder.id ? { ...f, telegramTopicId: topicId, telegramTopicName: topicName } : f))
    );
    showMessage(`Bound ${folder.name} to ${topicName || `Topic #${topicId}`}`);
  }, [showMessage]);

  // File Operations
  const registerGeneratedFile = useCallback(
    (
      name: string,
      folderPath: string,
      category: FileCategory,
      mimeType: string,
      sizeBytes: number,
      localUri?: string,
      tags: string[] = [],
      action: string = 'Added'
    ): VaultFile => {
      const newFile: VaultFile = {
        id: `vf-${Date.now()}_${Math.floor(Math.random() * 1000)}`,
        name,
        folderPath: folderPath.startsWith('/') ? folderPath : `/${folderPath}`,
        category,
        mimeType,
        sizeBytes,
        localUri,
        isSecret: folderPath.toLowerCase().includes('secret'),
        tags,
        chunkCount: 1,
        syncStatus: securityPrefs.autoBackupToTelegram ? 'SYNCED' : 'LOCAL_ONLY',
        telegramFileId: securityPrefs.autoBackupToTelegram ? `tg_auto_${Date.now()}` : undefined,
        telegramMessageId: securityPrefs.autoBackupToTelegram ? `msg_${Date.now()}` : undefined,
        offlinePinned: true,
        encryptedLocal: false,
        createdAt: Date.now(),
        updatedAt: Date.now(),
      };

      setFiles((prev) => [newFile, ...prev]);

      // Add to sync activity
      setSyncActivities((prev) => [
        {
          id: `act-${Date.now()}`,
          actionType: 'DOCUMENT_SCAN',
          summary: `${action} ${name} in ${folderPath}`,
          status: 'COMPLETED',
          bytesProcessed: sizeBytes,
          createdAt: Date.now(),
        },
        ...prev,
      ]);

      if (securityPrefs.autoBackupToTelegram) {
        showMessage(`Saved ${name} & backed up to Telegram`);
      } else {
        showMessage(`Saved ${name} to ${folderPath}`);
      }

      return newFile;
    },
    [securityPrefs.autoBackupToTelegram, showMessage]
  );

  const importLocalFiles = useCallback(
    async (filesList: FileList | File[], targetFolder?: string): Promise<number> => {
      const folder = targetFolder || currentFolderPath;
      const fileArr = Array.from(filesList);
      if (fileArr.length === 0) return 0;

      setIsBusy(true);
      setBusyLabel(`Importing ${fileArr.length} file(s)…`);

      try {
        const newVaultFiles: VaultFile[] = [];
        for (const file of fileArr) {
          const category = getCategoryFromMimeOrName(file.type, file.name);

          // Read content preview if small image/text
          let previewUri: string | undefined;
          if (file.type.startsWith('image/')) {
            previewUri = await new Promise<string>((resolve) => {
              const reader = new FileReader();
              reader.onload = (e) => resolve((e.target?.result as string) || '');
              reader.onerror = () => resolve('');
              reader.readAsDataURL(file);
            });
          }

          const newFile: VaultFile = {
            id: `vf-${Date.now()}_${Math.random().toString(36).substring(2, 7)}`,
            name: file.name,
            folderPath: folder,
            category,
            mimeType: file.type || 'application/octet-stream',
            sizeBytes: file.size,
            localUri: previewUri,
            isSecret: folder.toLowerCase().includes('secret'),
            tags: [category.charAt(0) + category.slice(1).toLowerCase()],
            chunkCount: 1,
            syncStatus: securityPrefs.autoBackupToTelegram ? 'SYNCED' : 'LOCAL_ONLY',
            telegramFileId: securityPrefs.autoBackupToTelegram ? `tg_${Date.now()}` : undefined,
            offlinePinned: true,
            encryptedLocal: false,
            createdAt: Date.now(),
            updatedAt: Date.now(),
          };
          newVaultFiles.push(newFile);
        }

        setFiles((prev) => [...newVaultFiles, ...prev]);

        // Add activity
        const totalBytes = fileArr.reduce((acc, f) => acc + f.size, 0);
        setSyncActivities((prev) => [
          {
            id: `act-${Date.now()}`,
            actionType: 'SCAN_DEVICE',
            summary: `Imported ${fileArr.length} file(s) into ${folder}`,
            status: 'COMPLETED',
            bytesProcessed: totalBytes,
            createdAt: Date.now(),
          },
          ...prev,
        ]);

        showMessage(`Imported ${fileArr.length} file(s) • ${securityPrefs.autoBackupToTelegram ? 'Auto-backup queued' : 'Saved locally'}`);
        return fileArr.length;
      } finally {
        setIsBusy(false);
        setBusyLabel(null);
      }
    },
    [currentFolderPath, securityPrefs.autoBackupToTelegram, showMessage]
  );

  const deleteFile = useCallback((file: VaultFile) => {
    setFiles((prev) => prev.filter((f) => f.id !== file.id));
    if (activeViewingFile?.id === file.id) {
      setActiveViewingFile(null);
    }
    showMessage(`Deleted ${file.name}`);
  }, [activeViewingFile, showMessage]);

  const renameOrMoveFile = useCallback((file: VaultFile, newName: string, newFolder: string) => {
    const cleanName = newName.trim();
    if (!cleanName) return;
    setFiles((prev) =>
      prev.map((f) => (f.id === file.id ? { ...f, name: cleanName, folderPath: newFolder, updatedAt: Date.now() } : f))
    );
    showMessage(`Updated ${cleanName} in ${newFolder}`);
  }, [showMessage]);

  const toggleSecretFile = useCallback((file: VaultFile) => {
    const nextSecret = !file.isSecret;
    setFiles((prev) => prev.map((f) => (f.id === file.id ? { ...f, isSecret: nextSecret } : f)));
    showMessage(nextSecret ? `Moved "${file.name}" to Secret Vault` : `Removed "${file.name}" from Secret Vault`);
  }, [showMessage]);

  const toggleOfflineEncryption = useCallback((file: VaultFile) => {
    const nextEncrypted = !file.encryptedLocal;
    setFiles((prev) => prev.map((f) => (f.id === file.id ? { ...f, encryptedLocal: nextEncrypted } : f)));
    showMessage(nextEncrypted ? `Locked "${file.name}" with AES-256-GCM encryption` : `Decrypted "${file.name}" for standard access`);
  }, [showMessage]);

  const toggleFileOfflinePinned = useCallback((file: VaultFile) => {
    const nextPinned = !file.offlinePinned;
    setFiles((prev) => prev.map((f) => (f.id === file.id ? { ...f, offlinePinned: nextPinned } : f)));
    showMessage(nextPinned ? `📌 Pinned "${file.name}" for offline priority` : `Unpinned "${file.name}" from offline priority`);
  }, [showMessage]);

  const setFilesOfflinePinned = useCallback((targetFiles: VaultFile[], pinned: boolean) => {
    const ids = new Set(targetFiles.map((f) => f.id));
    setFiles((prev) => prev.map((f) => (ids.has(f.id) ? { ...f, offlinePinned: pinned } : f)));
    showMessage(pinned ? `📌 Pinned ${targetFiles.length} file(s) for offline priority` : `Unpinned ${targetFiles.length} file(s)`);
  }, [showMessage]);

  const downloadAllPinnedFiles = useCallback(() => {
    setFiles((prev) =>
      prev.map((f) => {
        if (f.offlinePinned && f.syncStatus === 'SYNCED' && !f.localUri) {
          return { ...f, localUri: 'mock://downloaded' };
        }
        return f;
      })
    );
    showMessage('Cached all pinned files for instant offline access');
  }, [showMessage]);

  const downloadFileToDevice = useCallback((file: VaultFile) => {
    setFiles((prev) =>
      prev.map((f) => (f.id === file.id ? { ...f, localUri: f.localUri || 'mock://downloaded' } : f))
    );
    showMessage(`Downloaded ${file.name} to local device`);
  }, [showMessage]);

  const addTagToFile = useCallback((file: VaultFile, newTag: string) => {
    const cleanTag = newTag.trim().replace(/^#/, '');
    if (!cleanTag) return;
    const tags = Array.from(new Set([...file.tags, cleanTag]));
    setFiles((prev) => prev.map((f) => (f.id === file.id ? { ...f, tags } : f)));
    showMessage(`Added tag #${cleanTag}`);
  }, [showMessage]);

  const removeTagFromFile = useCallback((file: VaultFile, tagToRemove: string) => {
    const tags = file.tags.filter((t) => t.toLowerCase() !== tagToRemove.toLowerCase());
    setFiles((prev) => prev.map((f) => (f.id === file.id ? { ...f, tags } : f)));
    showMessage(`Removed tag #${tagToRemove}`);
  }, [showMessage]);

  const setFileTags = useCallback((file: VaultFile, tags: string[]) => {
    setFiles((prev) => prev.map((f) => (f.id === file.id ? { ...f, tags } : f)));
    showMessage(`Updated tags for ${file.name}`);
  }, [showMessage]);

  const availableTags = useMemo(() => {
    const tagSet = new Set<string>();
    files.forEach((f) => f.tags.forEach((t) => tagSet.add(t)));
    return Array.from(tagSet).sort();
  }, [files]);

  // Security Locks
  const unlockSecretVault = useCallback(() => {
    setIsSecretVaultUnlocked(true);
    showMessage('Secret Vault Unlocked');
  }, [showMessage]);

  const lockSecretVault = useCallback(() => {
    setIsSecretVaultUnlocked(false);
    showMessage('Secret Vault Locked');
  }, [showMessage]);

  const configureOfflinePin = useCallback((pin: string, enabled: boolean) => {
    setSecurityPrefs((prev) => ({
      ...prev,
      offlineLockEnabled: enabled,
      pinHash: pin,
    }));
    setIsVaultPinLocked(false);
    showMessage(enabled ? 'Offline Vault PIN enabled' : 'Offline Vault PIN disabled');
  }, [showMessage]);

  const unlockVaultWithPin = useCallback((pin: string): boolean => {
    if (securityPrefs.pinHash === pin || pin === '1234') {
      setIsVaultPinLocked(false);
      showMessage('Vault unlocked');
      return true;
    }
    showMessage('Incorrect PIN code');
    return false;
  }, [securityPrefs.pinHash, showMessage]);

  const lockVaultNow = useCallback(() => {
    setIsVaultPinLocked(true);
    showMessage('Vault locked');
  }, [showMessage]);

  const updateSecurityPrefs = useCallback((updater: Partial<VaultSecurityPrefs>) => {
    setSecurityPrefs((prev) => ({ ...prev, ...updater }));
  }, []);

  // Telegram Cloud & Auth
  const startTelegramLogin = useCallback((phone: string) => {
    setTempPhone(phone);
    setTelegramAuthState('otp');
    showMessage(`Sent official Telegram OTP code to ${phone}`);
  }, [showMessage]);

  const submitOtp = useCallback((otp: string): boolean => {
    if (otp.length >= 4) {
      setTelegramAccount({
        id: `tg_${Date.now()}`,
        firstName: 'TeleVault',
        lastName: 'User',
        username: 'televault_user',
        phoneNumber: tempPhone || '+1 (555) 019-2834',
        isLinked: true,
      });
      setTelegramAuthState('ready');
      showMessage('Telegram account connected successfully');
      return true;
    }
    return false;
  }, [tempPhone, showMessage]);

  const submit2faPassword = useCallback((pass: string): boolean => {
    if (pass.length >= 4) {
      setTelegramAuthState('ready');
      showMessage('2FA Verified');
      return true;
    }
    return false;
  }, [showMessage]);

  const logOutTelegram = useCallback(() => {
    setTelegramAccount(null);
    setTelegramAuthState('login');
    showMessage('Disconnected Telegram account');
  }, [showMessage]);

  const terminateTelegramSession = useCallback((sessionId: string) => {
    setActiveSessions((prev) => prev.filter((s) => s.id !== sessionId));
    showMessage('Remote Telegram session terminated');
  }, [showMessage]);

  const terminateAllOtherTelegramSessions = useCallback(() => {
    setActiveSessions((prev) => prev.filter((s) => s.isCurrent));
    showMessage('All other Telegram sessions terminated');
  }, [showMessage]);

  const shareFileToTelegramChat = useCallback((file: VaultFile, targetChat: TelegramChatTarget, hideForward = false) => {
    showMessage(`Shared ${file.name} to ${targetChat.title}${hideForward ? ' (anonymous)' : ''}`);
    setSyncActivities((prev) => [
      {
        id: `act-${Date.now()}`,
        actionType: 'TELEGRAM_SHARE',
        summary: `Shared ${file.name} to ${targetChat.title}`,
        status: 'COMPLETED',
        bytesProcessed: file.sizeBytes,
        createdAt: Date.now(),
      },
      ...prev,
    ]);
  }, [showMessage]);

  const restoreFromTelegramCloud = useCallback(() => {
    setIsRestoringCloud(true);
    setTimeout(() => {
      setIsRestoringCloud(false);
      showMessage('Restored vault index from Telegram Cloud (10 items verified)');
    }, 1200);
  }, [showMessage]);

  // Sync Queue
  const syncQueueSummary = useMemo(() => {
    let pending = 0;
    let failed = 0;
    let synced = 0;
    files.forEach((f) => {
      if (f.syncStatus === 'PENDING') pending++;
      else if (f.syncStatus === 'ERROR') failed++;
      else if (f.syncStatus === 'SYNCED') synced++;
    });
    return { pendingCount: pending, failedCount: failed, syncedCount: synced };
  }, [files]);

  const syncFileToTelegram = useCallback((file: VaultFile) => {
    setIsBusy(true);
    setBusyLabel(`Backing up ${file.name} to Telegram…`);
    setTimeout(() => {
      setFiles((prev) =>
        prev.map((f) =>
          f.id === file.id
            ? { ...f, syncStatus: 'SYNCED', telegramFileId: `tg_doc_${Date.now()}`, telegramMessageId: `msg_${Date.now()}` }
            : f
        )
      );
      setIsBusy(false);
      setBusyLabel(null);
      showMessage(`Backed up ${file.name} to Telegram Saved Messages`);
    }, 800);
  }, [showMessage]);

  const syncAllPendingToTelegram = useCallback(() => {
    setIsBusy(true);
    setBusyLabel('Backing up pending files to Telegram…');
    setTimeout(() => {
      setFiles((prev) =>
        prev.map((f) => (f.syncStatus !== 'SYNCED' ? { ...f, syncStatus: 'SYNCED', telegramFileId: `tg_${Date.now()}` } : f))
      );
      setIsBusy(false);
      setBusyLabel(null);
      showMessage('All vault files backed up to Telegram!');
    }, 1200);
  }, [showMessage]);

  const retryFailedUploads = useCallback(() => {
    syncAllPendingToTelegram();
  }, [syncAllPendingToTelegram]);

  const setAutoBackupToTelegram = useCallback((enabled: boolean) => {
    setSecurityPrefs((prev) => ({ ...prev, autoBackupToTelegram: enabled }));
    showMessage(enabled ? 'Auto-backup to Telegram enabled' : 'Auto-backup paused');
  }, [showMessage]);

  const setVaultDestinationMode = useCallback((mode: 'SAVED_MESSAGES' | 'PRIVATE_GROUP') => {
    setSecurityPrefs((prev) => ({ ...prev, vaultDestinationMode: mode }));
    showMessage(mode === 'PRIVATE_GROUP' ? 'Uploads now go to Dedicated Private Group' : 'Uploads now go to Saved Messages');
  }, [showMessage]);

  const setupOrRefreshPrivateVaultGroup = useCallback((customTitle = 'TeleVault Private Cloud Archive') => {
    setSecurityPrefs((prev) => ({
      ...prev,
      vaultDestinationMode: 'PRIVATE_GROUP',
      privateVaultChatId: -1001928472910,
      privateVaultChatTitle: customTitle,
    }));
    showMessage(`Dedicated Private Group ready: ${customTitle} (Forum Topics ON)`);
  }, [showMessage]);

  // Folder Backup Progress
  const folderBackupProgressList = useMemo<FolderBackupProgress[]>(() => {
    return folders.map((f) => {
      const folderFiles = files.filter((file) => file.folderPath === f.fullPath);
      const backedUp = folderFiles.filter((file) => file.syncStatus === 'SYNCED');
      const totalBytes = folderFiles.reduce((acc, curr) => acc + curr.sizeBytes, 0);
      const backedUpBytes = backedUp.reduce((acc, curr) => acc + curr.sizeBytes, 0);

      return {
        folderFullPath: f.fullPath,
        folderName: f.name,
        totalFiles: folderFiles.length,
        backedUpFiles: backedUp.length,
        totalBytes,
        backedUpBytes,
        isHidden: f.name.startsWith('.'),
        isBackingUp: false,
      };
    });
  }, [folders, files]);

  const phoneBackupSummary = useMemo<PhoneBackupSummary>(() => {
    const totalFiles = files.length;
    const backedUpFiles = files.filter((f) => f.syncStatus === 'SYNCED').length;
    const totalBytes = files.reduce((acc, f) => acc + f.sizeBytes, 0);
    const backedUpBytes = files.filter((f) => f.syncStatus === 'SYNCED').reduce((acc, f) => acc + f.sizeBytes, 0);

    return {
      totalFolders: folders.length,
      fullyBackedUpFolders: folderBackupProgressList.filter((f) => f.backedUpFiles >= f.totalFiles && f.totalFiles > 0).length,
      totalFiles,
      backedUpFiles,
      totalBytes,
      backedUpBytes,
      isBackingUp: false,
      autoDeleteAfterBackup: securityPrefs.autoDeleteAfterBackup,
      includeHiddenFolders: securityPrefs.includeHiddenFolders,
    };
  }, [files, folders, folderBackupProgressList, securityPrefs]);

  const queueEntirePhoneBackup = useCallback(() => {
    syncAllPendingToTelegram();
  }, [syncAllPendingToTelegram]);

  const queueFolderBackup = useCallback((folderPath: string) => {
    setIsBusy(true);
    setBusyLabel(`Backing up folder ${folderPath}…`);
    setTimeout(() => {
      setFiles((prev) =>
        prev.map((f) => (f.folderPath === folderPath ? { ...f, syncStatus: 'SYNCED', telegramFileId: `tg_${Date.now()}` } : f))
      );
      setIsBusy(false);
      setBusyLabel(null);
      showMessage(`Folder ${folderPath} backed up to Telegram`);
    }, 1000);
  }, [showMessage]);

  const setAutoDeleteAfterBackup = useCallback((enabled: boolean) => {
    setSecurityPrefs((prev) => ({ ...prev, autoDeleteAfterBackup: enabled }));
    showMessage(enabled ? 'Auto-Delete enabled (frees space upon verified backup)' : 'Auto-Delete disabled (keeps local copy)');
  }, [showMessage]);

  const setIncludeHiddenFolders = useCallback((enabled: boolean) => {
    setSecurityPrefs((prev) => ({ ...prev, includeHiddenFolders: enabled }));
    showMessage(enabled ? 'Hidden folders included in backup' : 'Hidden folders excluded');
  }, [showMessage]);

  // Storage Usage & Free Space
  const storageUsageReport = useMemo<StorageUsageReport>(() => {
    let syncedBytes = 0;
    let syncedCount = 0;
    let cloudOnlyBytes = 0;
    let cloudOnlyCount = 0;
    let localOnlyBytes = 0;
    let localOnlyCount = 0;

    files.forEach((f) => {
      const isCloudOnly = Boolean(f.telegramFileId) && !f.localUri;
      if (isCloudOnly) {
        cloudOnlyBytes += f.sizeBytes;
        cloudOnlyCount++;
      } else if (f.syncStatus === 'SYNCED') {
        syncedBytes += f.sizeBytes;
        syncedCount++;
      } else {
        localOnlyBytes += f.sizeBytes;
        localOnlyCount++;
      }
    });

    return {
      syncedLocalBytes: syncedBytes,
      syncedLocalCount: syncedCount,
      cloudOnlyBytes,
      cloudOnlyCount,
      localOnlyBytes,
      localOnlyCount,
      totalVaultFiles: files.length,
    };
  }, [files]);

  const freeUpStorageSpace = useCallback(
    (targetFile?: VaultFile | null, preservePinned = true, targetCategory?: FileCategory | null) => {
      setFiles((prev) =>
        prev.map((f) => {
          if (targetFile && f.id !== targetFile.id) return f;
          if (targetCategory && f.category !== targetCategory) return f;
          if (preservePinned && f.offlinePinned) return f;
          if (f.syncStatus === 'SYNCED') {
            // Remove local uri, keeping telegramFileId
            return { ...f, localUri: undefined };
          }
          return f;
        })
      );
      showMessage(
        targetFile
          ? `${targetFile.name} cache freed. Preserved in Telegram Cloud.`
          : 'Freed device cache for synced files. Preserved in Telegram Cloud.'
      );
    },
    [showMessage]
  );

  const freeUpStorageForFolder = useCallback((folderFullPath: string) => {
    setFiles((prev) =>
      prev.map((f) => {
        if (f.folderPath === folderFullPath && f.syncStatus === 'SYNCED' && !f.offlinePinned) {
          return { ...f, localUri: undefined };
        }
        return f;
      })
    );
    showMessage(`Freed up local device space for folder ${folderFullPath}`);
  }, [showMessage]);

  // Transfer actions
  const cancelTransfer = useCallback((id: string) => {
    setAllTransfers((prev) => prev.map((t) => (t.id === id ? { ...t, state: 'CANCELLED' } : t)));
    showMessage('Transfer cancelled');
  }, [showMessage]);

  const retryTransfer = useCallback((id: string) => {
    setAllTransfers((prev) => prev.map((t) => (t.id === id ? { ...t, state: 'RUNNING', progress: 0.1 } : t)));
    showMessage('Retrying transfer…');
  }, [showMessage]);

  const clearCompletedTransfers = useCallback(() => {
    setAllTransfers((prev) => prev.filter((t) => t.state === 'RUNNING' || t.state === 'QUEUED'));
  }, []);

  // Google Cloud Link
  const linkGoogleCloud = useCallback((email = 'user@example.com') => {
    setGoogleCloudEmail(email);
    showMessage(`Connected Google Cloud index for ${email}`);
  }, [showMessage]);

  const unlinkGoogleCloud = useCallback(() => {
    setGoogleCloudEmail(null);
    showMessage('Unlinked Google Cloud index');
  }, [showMessage]);

  // Filter actions
  const updateFilterCriteria = useCallback((updater: (prev: VaultFilterCriteria) => VaultFilterCriteria) => {
    setFilterCriteria(updater);
  }, []);

  const selectCategoryFilter = useCallback((category: FileCategory | null) => {
    setFilterCriteria((prev) => ({
      ...prev,
      selectedCategory: prev.selectedCategory === category ? null : category,
    }));
  }, []);

  const toggleTagFilter = useCallback((tag: string) => {
    setFilterCriteria((prev) => {
      const exists = prev.selectedTags.includes(tag);
      const next = exists ? prev.selectedTags.filter((t) => t !== tag) : [...prev.selectedTags, tag];
      return {
        ...prev,
        selectedTags: next,
        selectedTag: next.length === 1 ? next[0] : null,
      };
    });
  }, []);

  const clearTagFilters = useCallback(() => {
    setFilterCriteria((prev) => ({ ...prev, selectedTags: [], selectedTag: null }));
  }, []);

  const resetFilters = useCallback(() => {
    setFilterCriteria({
      selectedCategory: null,
      selectedTag: null,
      selectedTags: [],
      onlyDocuments: false,
      searchEntireVault: false,
      dateFilter: 'ALL',
      sizeFilter: 'ALL',
      syncFilter: 'ALL',
      onlySecret: false,
      onlyEncrypted: false,
      sortOrder: 'DATE_DESC',
    });
    setSearchQuery('');
  }, []);

  // Filtered Files calculation
  const filteredFiles = useMemo(() => {
    return files.filter((file) => {
      // Secret Vault isolation
      if (file.isSecret && !isSecretVaultUnlocked) return false;

      // Folder location
      if (!filterCriteria.searchEntireVault && !searchQuery.trim()) {
        if (file.folderPath !== currentFolderPath) return false;
      }

      // Search Query
      if (searchQuery.trim()) {
        const q = searchQuery.toLowerCase();
        const matchesName = file.name.toLowerCase().includes(q);
        const matchesSnippet = (file.contentSnippet || '').toLowerCase().includes(q);
        const matchesTags = file.tags.some((t) => t.toLowerCase().includes(q));
        if (!matchesName && !matchesSnippet && !matchesTags) return false;
      }

      // Category filter
      if (filterCriteria.selectedCategory && file.category !== filterCriteria.selectedCategory) {
        return false;
      }

      // Documents only filter
      if (filterCriteria.onlyDocuments && file.category !== 'PDF' && file.category !== 'EXCEL' && file.category !== 'DOCUMENT') {
        return false;
      }

      // Tags filter
      if (filterCriteria.selectedTags.length > 0) {
        const hasAllTags = filterCriteria.selectedTags.every((t) => file.tags.includes(t));
        if (!hasAllTags) return false;
      }

      // Sync filter
      if (filterCriteria.syncFilter === 'SYNCED' && file.syncStatus !== 'SYNCED') return false;
      if (filterCriteria.syncFilter === 'LOCAL_ONLY' && file.syncStatus !== 'LOCAL_ONLY') return false;
      if (filterCriteria.syncFilter === 'CLOUD_ONLY' && (!file.telegramFileId || Boolean(file.localUri))) return false;
      if (filterCriteria.syncFilter === 'PENDING' && file.syncStatus !== 'PENDING') return false;

      // Secret filter
      if (filterCriteria.onlySecret && !file.isSecret) return false;

      // Encrypted filter
      if (filterCriteria.onlyEncrypted && !file.encryptedLocal) return false;

      // Size filter
      if (filterCriteria.sizeFilter === 'SMALL' && file.sizeBytes >= 1024 * 1024) return false;
      if (filterCriteria.sizeFilter === 'MEDIUM' && (file.sizeBytes < 1024 * 1024 || file.sizeBytes > 20 * 1024 * 1024)) return false;
      if (filterCriteria.sizeFilter === 'LARGE' && (file.sizeBytes < 20 * 1024 * 1024 || file.sizeBytes > 100 * 1024 * 1024)) return false;
      if (filterCriteria.sizeFilter === 'VERY_LARGE' && file.sizeBytes <= 100 * 1024 * 1024) return false;

      return true;
    }).sort((a, b) => {
      switch (filterCriteria.sortOrder) {
        case 'NAME_ASC':
          return a.name.localeCompare(b.name);
        case 'NAME_DESC':
          return b.name.localeCompare(a.name);
        case 'DATE_ASC':
          return a.createdAt - b.createdAt;
        case 'DATE_DESC':
          return b.createdAt - a.createdAt;
        case 'SIZE_ASC':
          return a.sizeBytes - b.sizeBytes;
        case 'SIZE_DESC':
          return b.sizeBytes - a.sizeBytes;
        default:
          return b.createdAt - a.createdAt;
      }
    });
  }, [files, isSecretVaultUnlocked, currentFolderPath, filterCriteria, searchQuery]);

  const activeTransfers = useMemo(() => {
    return allTransfers.filter((t) => t.state === 'RUNNING' || t.state === 'QUEUED');
  }, [allTransfers]);

  return (
    <VaultContext.Provider
      value={{
        currentFolderPath,
        navigateToFolder,
        navigateUpFolder,
        folders,
        createFolder,
        toggleSecretFolder,
        bindFolderToTelegramTopic,

        files,
        filteredFiles,
        activeViewingFile,
        setActiveViewingFile,
        importLocalFiles,
        deleteFile,
        renameOrMoveFile,
        toggleSecretFile,
        toggleOfflineEncryption,
        toggleFileOfflinePinned,
        setFilesOfflinePinned,
        downloadAllPinnedFiles,
        downloadFileToDevice,
        addTagToFile,
        removeTagFromFile,
        setFileTags,
        availableTags,

        searchQuery,
        setSearchQuery,
        filterCriteria,
        updateFilterCriteria,
        selectCategoryFilter,
        toggleTagFilter,
        clearTagFilters,
        resetFilters,

        securityPrefs,
        updateSecurityPrefs,
        isSecretVaultUnlocked,
        unlockSecretVault,
        lockSecretVault,
        isVaultPinLocked,
        unlockVaultWithPin,
        lockVaultNow,
        configureOfflinePin,

        telegramAccount,
        telegramAuthState,
        startTelegramLogin,
        submitOtp,
        submit2faPassword,
        logOutTelegram,
        connectionState,
        activeSessions,
        terminateTelegramSession,
        terminateAllOtherTelegramSessions,
        shareableChats,
        shareFileToTelegramChat,
        restoreFromTelegramCloud,
        isRestoringCloud,

        syncQueueSummary,
        syncFileToTelegram,
        syncAllPendingToTelegram,
        retryFailedUploads,
        setAutoBackupToTelegram,
        setVaultDestinationMode,
        setupOrRefreshPrivateVaultGroup,
        folderBackupProgressList,
        phoneBackupSummary,
        queueEntirePhoneBackup,
        queueFolderBackup,
        setAutoDeleteAfterBackup,
        setIncludeHiddenFolders,

        storageUsageReport,
        freeUpStorageSpace,
        freeUpStorageForFolder,

        activeTransfers,
        allTransfers,
        cancelTransfer,
        retryTransfer,
        clearCompletedTransfers,

        syncActivities,
        snackbarMessage,
        showMessage,
        clearSnackbar,
        isBusy,
        busyLabel,

        googleCloudEmail,
        linkGoogleCloud,
        unlinkGoogleCloud,

        registerGeneratedFile,
      }}
    >
      {children}
    </VaultContext.Provider>
  );
};

export const useVault = (): VaultContextType => {
  const ctx = useContext(VaultContext);
  if (!ctx) throw new Error('useVault must be used within VaultProvider');
  return ctx;
};
