export type Role = 'ADMIN' | 'TEACHER' | 'STUDENT';

export interface UserSession {
  token: string;
  userId: string;
  username: string;
  displayName: string;
  role: Role;
  demoMode?: boolean;
}

export type RealtimeTopic =
  | '/topic/borrows'
  | '/topic/equipment'
  | '/topic/exports'
  | '/topic/media';

export interface RealtimeEvent {
  id: string;
  topic: RealtimeTopic;
  type: string;
  message: string;
  payload?: Record<string, unknown>;
  timestamp: string;
}

export interface ToastItem {
  id: string;
  title: string;
  message: string;
  variant: 'info' | 'success' | 'warning' | 'error';
  timestamp: string;
}

export interface AnalyticsOverview {
  totalEquipmentUnits: number;
  borrowedUnits: number;
  utilizationRate: number;
  pendingApprovals: number;
  overdueBorrows: number;
  activeAssignments?: number;
}

export interface EquipmentUtilizationItem {
  equipmentId: string;
  name: string;
  category: string;
  total: number;
  borrowed: number;
  available: number;
  utilizationPct: number;
}

export interface BorrowBreakdownItem {
  status: BorrowStatus;
  count: number;
}

export interface BorrowTrendPoint {
  date: string;
  requested: number;
  approved: number;
  returned: number;
}

export type BorrowStatus =
  | 'PENDING'
  | 'APPROVED'
  | 'RETURNED'
  | 'REJECTED'
  | 'CANCELLED'
  | 'EXPIRED'
  | 'OVERDUE';

export interface EquipmentItem {
  id: string;
  code: string;
  name: string;
  category: string;
  labRoom: string;
  total: number;
  used: number;
  status: 'AVAILABLE' | 'LOW_STOCK' | 'OUT_OF_STOCK';
}

export interface BorrowRecord {
  id: string;
  equipmentId: string;
  equipmentName: string;
  studentId: string;
  studentName: string;
  quantity: number;
  purpose: string;
  status: BorrowStatus;
  requestedAt: string;
  dueAt: string;
  updatedAt: string;
}

export interface BorrowRequestPayload {
  equipmentId: string;
  quantity: number;
  dueAt: string;
  purpose: string;
}

export interface PresignUploadRequest {
  fileName: string;
  contentType: string;
  sizeBytes: number;
  assignmentId?: string;
}

export interface PresignUploadResponse {
  mediaId: string;
  objectKey: string;
  uploadUrl: string;
  streamUrl: string;
  expiresInSeconds: number;
}

export interface CompleteUploadRequest {
  mediaId: string;
  objectKey: string;
  fileName: string;
  sizeBytes: number;
  contentType: string;
  assignmentId?: string;
}

export interface MediaAsset {
  id: string;
  fileName: string;
  contentType: string;
  sizeBytes: number;
  objectKey: string;
  streamUrl: string;
  uploadedAt: string;
  rangeSupported: boolean;
}

export type ExportJobStatus = 'QUEUED' | 'PROCESSING' | 'COMPLETED' | 'FAILED';

export interface ExportJob {
  id: string;
  type: 'GRADES_EXCEL' | 'SUBMISSIONS_ZIP';
  targetId: string;
  label: string;
  status: ExportJobStatus;
  progress: number;
  downloadUrl?: string;
  createdBy: string;
  createdAt: string;
  completedAt?: string;
  errorMessage?: string;
}

export interface RevocationAuditEntry {
  id: string;
  userId: string;
  revokedBy: string;
  revokedAt: string;
  reason: string;
  mode: 'LIVE_REDIS' | 'DEMO';
}
