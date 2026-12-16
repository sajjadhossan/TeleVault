export type FileCategory =
  | 'PHOTO'
  | 'VIDEO'
  | 'AUDIO'
  | 'PDF'
  | 'EXCEL'
  | 'DOCUMENT'
  | 'OTHER';

export type SyncStatus = 'SYNCED' | 'LOCAL_ONLY' | 'PENDING' | 'ERROR';

export type FolderAccent =
  | 'CYAN'
  | 'COBALT'
  | 'EMERALD'
  | 'AMBER'
  | 'VIOLET'
  | 'CORAL';

export type ActivityAction =
  | 'UPLOAD_TELEGRAM'
  | 'TELEGRAM_SHARE'
  | 'CLOUD_RESTORE'
  | 'FREE_UP_SPACE'
  | 'DOWNLOAD_CLOUD'
  | 'SCAN_DEVICE'
  | 'CONVERT_FORMAT'
  | 'DOCUMENT_SCAN'
  | 'COMPRESS_PHOTO'
  | 'CLOUD_SYNC'
  | 'OFFLINE_PIN';

export type ActivityStatus = 'COMPLETED' | 'FAILED' | 'IN_PROGRESS';

export type ScanFilterMode =
  | 'ORIGINAL'
  | 'MAGIC_COLOR'
  | 'MAGIC_VIVID'
  | 'CRISP_BW'
  | 'SEAL_PROTECT_BW'
  | 'SHADOW_CLEAR'
  | 'GRAYSCALE'
  | 'THERMAL_RECEIPT';

export interface VaultFolder {
  id: string;
  userId?: string;
  name: string;
  parentPath: string;
  fullPath: string;
  folderColor: FolderAccent;
  itemCount: number;
  isSecret: boolean;
  telegramTopicId?: number;
  telegramTopicName?: string;
  createdAt?: number;
  updatedAt?: number;
}

export interface VaultFile {
  id: string;
  userId?: string;
  name: string;
  folderPath: string;
  category: FileCategory;
  mimeType: string;
  sizeBytes: number;
  localUri?: string; // Data URL, blob URL, or preview content
  contentSnippet?: string;
  isSecret: boolean;
  tags: string[];
  telegramFileId?: string;
  telegramMessageId?: string;
  chunkCount: number;
  telegramTargetChatId?: number;
  telegramTopicId?: number;
  syncStatus: SyncStatus;
  offlinePinned: boolean;
  encryptedLocal: boolean;
  sha256Hash?: string;
  createdAt: number;
  updatedAt: number;
}

export type VaultSortOrder =
  | 'NAME_ASC'
  | 'NAME_DESC'
  | 'DATE_DESC'
  | 'DATE_ASC'
  | 'SIZE_DESC'
  | 'SIZE_ASC';

export type VaultDateFilter = 'ALL' | 'TODAY' | 'THIS_WEEK' | 'THIS_MONTH';

export type VaultSizeFilter = 'ALL' | 'SMALL' | 'MEDIUM' | 'LARGE' | 'VERY_LARGE';

export type VaultSyncFilter = 'ALL' | 'SYNCED' | 'LOCAL_ONLY' | 'CLOUD_ONLY' | 'PENDING';

export interface VaultFilterCriteria {
  selectedCategory: FileCategory | null;
  selectedTag: string | null;
  selectedTags: string[];
  onlyDocuments: boolean;
  searchEntireVault: boolean;
  dateFilter: VaultDateFilter;
  sizeFilter: VaultSizeFilter;
  syncFilter: VaultSyncFilter;
  onlySecret: boolean;
  onlyEncrypted: boolean;
  sortOrder: VaultSortOrder;
}

export type TransferType = 'UPLOAD' | 'DOWNLOAD';
export type TransferState = 'QUEUED' | 'RUNNING' | 'PAUSED' | 'COMPLETED' | 'FAILED' | 'CANCELLED';

export interface TransferTask {
  id: string;
  fileId: string;
  fileName: string;
  transferType: TransferType;
  state: TransferState;
  progress: number; // 0..1
  bytesTransferred: number;
  totalBytes: number;
  errorMessage?: string;
  createdAt: number;
  updatedAt: number;
}

export interface StorageUsageReport {
  syncedLocalBytes: number;
  syncedLocalCount: number;
  cloudOnlyBytes: number;
  cloudOnlyCount: number;
  localOnlyBytes: number;
  localOnlyCount: number;
  totalVaultFiles: number;
}

export interface SyncActivity {
  id: string;
  userId?: string;
  actionType: ActivityAction;
  summary: string;
  status: ActivityStatus;
  bytesProcessed: number;
  createdAt: number;
}

export interface FolderBackupProgress {
  folderFullPath: string;
  folderName: string;
  totalFiles: number;
  backedUpFiles: number;
  totalBytes: number;
  backedUpBytes: number;
  isHidden: boolean;
  isBackingUp: boolean;
}

export interface PhoneBackupSummary {
  totalFolders: number;
  fullyBackedUpFolders: number;
  totalFiles: number;
  backedUpFiles: number;
  totalBytes: number;
  backedUpBytes: number;
  isBackingUp: boolean;
  autoDeleteAfterBackup: boolean;
  includeHiddenFolders: boolean;
}

export interface TelegramAccountInfo {
  id: string;
  firstName: string;
  lastName?: string;
  username?: string;
  phoneNumber: string;
  isLinked: boolean;
  avatarUrl?: string;
}

export interface TelegramDeviceSession {
  id: string;
  deviceModel: string;
  platform: string;
  systemVersion: string;
  ipAddress: string;
  location: string;
  lastActiveDate: string;
  isCurrent: boolean;
}

export interface TelegramForumTopic {
  id: number;
  name: string;
  iconColor: string;
}

export interface TelegramChatTarget {
  id: number;
  title: string;
  type: 'saved_messages' | 'private_group' | 'channel' | 'supergroup';
  username?: string;
  isForum?: boolean;
  topics?: TelegramForumTopic[];
}

export interface VaultSecurityPrefs {
  offlineLockEnabled: boolean;
  pinHash?: string;
  pinSalt?: string;
  biometricLockEnabled: boolean;
  autoBackupToTelegram: boolean;
  vaultDestinationMode: 'SAVED_MESSAGES' | 'PRIVATE_GROUP';
  privateVaultChatId?: number;
  privateVaultChatTitle?: string;
  autoDeleteAfterBackup: boolean;
  includeHiddenFolders: boolean;
  darkThemeOverride?: boolean;
}

export function formatFileSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  const kb = bytes / 1024;
  if (kb < 1024) return `${kb.toFixed(1)} KB`;
  const mb = kb / 1024;
  if (mb < 1024) return `${mb.toFixed(2)} MB`;
  const gb = mb / 1024;
  return `${gb.toFixed(2)} GB`;
}

export function getCategoryFromMimeOrName(mimeType?: string, fileName: string = ''): FileCategory {
  const lowerName = fileName.toLowerCase();
  const lowerMime = (mimeType || '').toLowerCase();

  if (
    lowerMime.startsWith('image/') ||
    lowerName.endsWith('.jpg') ||
    lowerName.endsWith('.jpeg') ||
    lowerName.endsWith('.png') ||
    lowerName.endsWith('.webp') ||
    lowerName.endsWith('.bmp') ||
    lowerName.endsWith('.gif') ||
    lowerName.endsWith('.svg')
  ) {
    return 'PHOTO';
  }
  if (
    lowerMime.startsWith('video/') ||
    lowerName.endsWith('.mp4') ||
    lowerName.endsWith('.mkv') ||
    lowerName.endsWith('.mov') ||
    lowerName.endsWith('.webm') ||
    lowerName.endsWith('.avi')
  ) {
    return 'VIDEO';
  }
  if (
    lowerMime.startsWith('audio/') ||
    lowerName.endsWith('.mp3') ||
    lowerName.endsWith('.wav') ||
    lowerName.endsWith('.m4a') ||
    lowerName.endsWith('.ogg') ||
    lowerName.endsWith('.flac')
  ) {
    return 'AUDIO';
  }
  if (lowerMime === 'application/pdf' || lowerName.endsWith('.pdf')) {
    return 'PDF';
  }
  if (
    lowerMime.includes('spreadsheet') ||
    lowerMime.includes('excel') ||
    lowerName.endsWith('.xlsx') ||
    lowerName.endsWith('.xls') ||
    lowerName.endsWith('.csv')
  ) {
    return 'EXCEL';
  }
  if (
    lowerMime.startsWith('text/') ||
    lowerName.endsWith('.txt') ||
    lowerName.endsWith('.md') ||
    lowerName.endsWith('.json') ||
    lowerName.endsWith('.xml') ||
    lowerName.endsWith('.doc') ||
    lowerName.endsWith('.docx')
  ) {
    return 'DOCUMENT';
  }
  return 'OTHER';
}
