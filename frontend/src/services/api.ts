import {
  AnalyticsOverview,
  BorrowBreakdownItem,
  BorrowRecord,
  BorrowRequestPayload,
  BorrowTrendPoint,
  CompleteUploadRequest,
  EquipmentItem,
  EquipmentUtilizationItem,
  ExportJob,
  MediaAsset,
  PresignUploadRequest,
  PresignUploadResponse,
  UserSession,
} from '../types';

export const AUTH_STORAGE_KEY = 'labsync_auth_session';

export function getStoredSession(): UserSession | null {
  try {
    const raw = localStorage.getItem(AUTH_STORAGE_KEY);
    if (!raw) return null;
    return JSON.parse(raw) as UserSession;
  } catch {
    return null;
  }
}

export function saveStoredSession(session: UserSession | null): void {
  if (!session) {
    localStorage.removeItem(AUTH_STORAGE_KEY);
  } else {
    localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(session));
  }
}

interface ApiEnvelope<T> {
  code?: number;
  success?: boolean;
  message?: string;
  data?: T;
}

export class ApiError extends Error {
  status: number;
  constructor(message: string, status: number) {
    super(message);
    this.status = status;
  }
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const session = getStoredSession();
  const headers = new Headers(init.headers || {});
  if (!headers.has('Content-Type') && init.body && !(init.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json');
  }
  if (session?.token) {
    headers.set('Authorization', `Bearer ${session.token}`);
  }

  const response = await fetch(path, {
    ...init,
    headers,
  });

  if (!response.ok) {
    let errMsg = `HTTP ${response.status} ${response.statusText}`;
    try {
      const errBody = (await response.json()) as ApiEnvelope<unknown>;
      if (errBody?.message) errMsg = errBody.message;
    } catch {
      // ignore non-JSON error body
    }
    throw new ApiError(errMsg, response.status);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  if (!text) return undefined as T;

  const parsed = JSON.parse(text) as ApiEnvelope<T> | T;
  if (
    parsed &&
    typeof parsed === 'object' &&
    'data' in parsed &&
    (parsed as ApiEnvelope<T>).data !== undefined
  ) {
    return (parsed as ApiEnvelope<T>).data as T;
  }
  return parsed as T;
}

export const api = {
  // Auth
  login: (username: string, password: string) =>
    request<UserSession>('/api/v1/auth/login', {
      method: 'POST',
      body: JSON.stringify({ username, password }),
    }),

  logout: () =>
    request<void>('/api/v1/auth/logout', {
      method: 'POST',
    }),

  revokeUserTokens: (userId: string, reason?: string) =>
    request<{ userId: string; revoked: boolean }>(
      `/api/v1/auth/revoke-user/${encodeURIComponent(userId)}`,
      {
        method: 'POST',
        body: JSON.stringify({ reason: reason || 'Admin manual revocation' }),
      }
    ),

  // Analytics
  getAnalyticsOverview: () => request<AnalyticsOverview>('/api/v1/analytics/overview'),
  getEquipmentUtilization: () =>
    request<EquipmentUtilizationItem[]>('/api/v1/analytics/equipment-utilization'),
  getBorrowBreakdown: () =>
    request<BorrowBreakdownItem[]>('/api/v1/analytics/borrow-breakdown'),
  getBorrowTrends: () => request<BorrowTrendPoint[]>('/api/v1/analytics/borrow-trends'),

  // Equipment & Borrows
  getEquipmentList: () => request<EquipmentItem[]>('/api/v1/equipment'),
  getBorrows: () => request<BorrowRecord[]>('/api/v1/borrows'),
  createBorrow: (payload: BorrowRequestPayload) =>
    request<BorrowRecord>('/api/v1/borrows', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  approveBorrow: (id: string) =>
    request<BorrowRecord>(`/api/v1/borrows/${encodeURIComponent(id)}/approve`, {
      method: 'POST',
    }),
  rejectBorrow: (id: string, reason?: string) =>
    request<BorrowRecord>(`/api/v1/borrows/${encodeURIComponent(id)}/reject`, {
      method: 'POST',
      body: JSON.stringify({ reason: reason || 'Rejected by reviewer' }),
    }),
  returnBorrow: (id: string) =>
    request<BorrowRecord>(`/api/v1/borrows/${encodeURIComponent(id)}/return`, {
      method: 'POST',
    }),
  cancelBorrow: (id: string) =>
    request<BorrowRecord>(`/api/v1/borrows/${encodeURIComponent(id)}/cancel`, {
      method: 'POST',
    }),

  // Media Direct-to-MinIO Pipeline
  presignUpload: (payload: PresignUploadRequest) =>
    request<PresignUploadResponse>('/api/v1/media/presign-upload', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  uploadDirectToPresignedUrl: (
    uploadUrl: string,
    file: File,
    onProgress: (pct: number) => void
  ): Promise<void> =>
    new Promise((resolve, reject) => {
      const xhr = new XMLHttpRequest();
      xhr.open('PUT', uploadUrl, true);
      xhr.setRequestHeader('Content-Type', file.type || 'application/octet-stream');

      xhr.upload.onprogress = (evt) => {
        if (evt.lengthComputable) {
          const pct = Math.min(100, Math.round((evt.loaded / evt.total) * 100));
          onProgress(pct);
        }
      };

      xhr.onload = () => {
        if (xhr.status >= 200 && xhr.status < 300) {
          onProgress(100);
          resolve();
        } else {
          reject(new Error(`MinIO PUT failed with status ${xhr.status}`));
        }
      };

      xhr.onerror = () => reject(new Error('Network error uploading directly to MinIO'));
      xhr.send(file);
    }),

  completeUpload: (payload: CompleteUploadRequest) =>
    request<MediaAsset>('/api/v1/media/complete', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  // Async Exports
  getExportJobs: () => request<ExportJob[]>('/api/v1/exports'),
  triggerGradesExport: (classId: string) =>
    request<ExportJob>(`/api/v1/exports/grades/${encodeURIComponent(classId)}`, {
      method: 'POST',
    }),
  triggerSubmissionsZipExport: (workId: string) =>
    request<ExportJob>(
      `/api/v1/exports/submissions/${encodeURIComponent(workId)}/zip`,
      {
        method: 'POST',
      }
    ),
};
