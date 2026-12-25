import React, { useState } from 'react';
import {
  Check,
  KeyRound,
  Minus,
  ShieldAlert,
  ShieldCheck,
  UserX,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useRealtime } from '../context/RealtimeContext';
import { api } from '../services/api';
import { MOCK_REVOCATIONS } from '../services/mockData';
import { RevocationAuditEntry } from '../types';

interface PermissionRow {
  capability: string;
  endpoint: string;
  admin: boolean;
  teacher: boolean;
  student: boolean;
}

const RBAC_MATRIX: PermissionRow[] = [
  {
    capability: 'View Lab Analytics & Utilization Charts',
    endpoint: 'GET /api/v1/analytics/*',
    admin: true,
    teacher: true,
    student: false,
  },
  {
    capability: 'Submit Equipment Borrow Request',
    endpoint: 'POST /api/v1/borrows',
    admin: true,
    teacher: true,
    student: true,
  },
  {
    capability: 'Approve / Reject / Mark Returned Borrows',
    endpoint: 'POST /api/v1/borrows/{id}/{approve|reject|return}',
    admin: true,
    teacher: true,
    student: false,
  },
  {
    capability: 'Rich-Text Editor & Direct-to-MinIO Video Upload',
    endpoint: 'POST /api/v1/media/{presign-upload|complete}',
    admin: true,
    teacher: true,
    student: true,
  },
  {
    capability: 'Trigger Async Excel & PDF+QR ZIP Exports',
    endpoint: 'POST /api/v1/exports/*',
    admin: true,
    teacher: true,
    student: false,
  },
  {
    capability: 'Instant Redis JWT Token Revocation',
    endpoint: 'POST /api/v1/auth/revoke-user/{userId}',
    admin: true,
    teacher: false,
    student: false,
  },
];

export const AdminPage: React.FC = () => {
  const { user } = useAuth();
  const { notify } = useRealtime();

  const [targetUserId, setTargetUserId] = useState('stu_20230142');
  const [reason, setReason] = useState('Security audit — forced session invalidation');
  const [revoking, setRevoking] = useState(false);
  const [auditLog, setAuditLog] =
    useState<RevocationAuditEntry[]>(MOCK_REVOCATIONS);

  const handleRevoke = async (e: React.FormEvent) => {
    e.preventDefault();
    const uid = targetUserId.trim();
    if (!uid) return;
    setRevoking(true);

    try {
      await api.revokeUserTokens(uid, reason.trim());
      const entry: RevocationAuditEntry = {
        id: `REV-${Math.floor(200 + Math.random() * 800)}`,
        userId: uid,
        revokedBy: user?.username || 'admin',
        revokedAt: new Date().toISOString(),
        reason: reason.trim() || 'Admin manual revocation',
        mode: 'LIVE_REDIS',
      };
      setAuditLog((prev) => [entry, ...prev]);
      notify(
        'JWT Revoked (Redis)',
        `All active tokens for ${uid} have been invalidated immediately.`,
        'warning'
      );
    } catch {
      const entry: RevocationAuditEntry = {
        id: `REV-${Math.floor(200 + Math.random() * 800)}`,
        userId: uid,
        revokedBy: user?.username || 'admin',
        revokedAt: new Date().toISOString(),
        reason: reason.trim() || 'Admin manual revocation',
        mode: 'DEMO',
      };
      setAuditLog((prev) => [entry, ...prev]);
      notify(
        'JWT Revoked (Demo Fallback)',
        `Simulated Redis revocation for ${uid}.`,
        'warning'
      );
    } finally {
      setRevoking(false);
    }
  };

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1 className="page-title">Admin RBAC & Token Revocation Console</h1>
          <p className="page-subtitle">
            3-tier role permission matrix and instant Redis JWT blacklist
            enforcement.
          </p>
        </div>
        <span className="pill role-badge role-admin">
          <ShieldCheck size={14} />
          <span>ADMIN ONLY</span>
        </span>
      </div>

      {/* Role Permissions Matrix */}
      <section className="card">
        <div className="card-header">
          <div>
            <h2 className="card-title">3-Tier Role Permissions Matrix</h2>
            <p className="card-subtitle">
              Enforced on both Spring Security API guards and SPA route gates
            </p>
          </div>
        </div>

        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Platform Capability</th>
                <th>API Surface</th>
                <th className="th-center">ADMIN</th>
                <th className="th-center">TEACHER</th>
                <th className="th-center">STUDENT</th>
              </tr>
            </thead>
            <tbody>
              {RBAC_MATRIX.map((row) => (
                <tr key={row.capability}>
                  <td className="cell-primary">{row.capability}</td>
                  <td>
                    <code className="code-id">{row.endpoint}</code>
                  </td>
                  <td className="td-center">
                    {row.admin ? (
                      <span className="perm-yes">
                        <Check size={15} />
                      </span>
                    ) : (
                      <span className="perm-no">
                        <Minus size={15} />
                      </span>
                    )}
                  </td>
                  <td className="td-center">
                    {row.teacher ? (
                      <span className="perm-yes">
                        <Check size={15} />
                      </span>
                    ) : (
                      <span className="perm-no">
                        <Minus size={15} />
                      </span>
                    )}
                  </td>
                  <td className="td-center">
                    {row.student ? (
                      <span className="perm-yes">
                        <Check size={15} />
                      </span>
                    ) : (
                      <span className="perm-no">
                        <Minus size={15} />
                      </span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {/* Instant Redis Token Revocation */}
      <div className="charts-grid-2">
        <section className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Instant Redis Token Revocation</h2>
              <p className="card-subtitle">
                Calls <code>POST /api/v1/auth/revoke-user/{'{userId}'}</code> to
                evict active JWTs immediately
              </p>
            </div>
            <span className="kpi-icon kpi-icon-rose">
              <KeyRound size={18} />
            </span>
          </div>

          <form onSubmit={handleRevoke} className="revoke-form">
            <label className="field">
              <span>Target User ID</span>
              <input
                type="text"
                value={targetUserId}
                onChange={(e) => setTargetUserId(e.target.value)}
                placeholder="e.g., stu_20230142 or tch_0042"
                required
              />
            </label>

            <label className="field">
              <span>Revocation Reason (Audit Trail)</span>
              <input
                type="text"
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                placeholder="Reason for immediate session termination"
                required
              />
            </label>

            <div className="alert-warn">
              <ShieldAlert size={16} />
              <span>
                Revoking a user writes their revocation timestamp into Redis,
                immediately rejecting all previously issued Bearer tokens.
              </span>
            </div>

            <button
              type="submit"
              className="btn-danger"
              disabled={revoking}
            >
              <UserX size={16} />
              <span>
                {revoking ? 'Revoking Tokens...' : 'Revoke All Active Tokens'}
              </span>
            </button>
          </form>
        </section>

        <section className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Revocation Audit Log</h2>
              <p className="card-subtitle">
                Recent administrative JWT invalidation actions
              </p>
            </div>
          </div>

          <div className="audit-list">
            {auditLog.map((item) => (
              <div key={item.id} className="audit-item">
                <div className="audit-top">
                  <code className="code-id">{item.userId}</code>
                  <span
                    className={`pill ${
                      item.mode === 'LIVE_REDIS' ? 'pill-ok' : 'pill-muted'
                    }`}
                  >
                    {item.mode === 'LIVE_REDIS' ? 'Redis Evicted' : 'Demo Mode'}
                  </span>
                </div>
                <p className="audit-reason">{item.reason}</p>
                <div className="audit-meta">
                  By <strong>{item.revokedBy}</strong> ·{' '}
                  {new Date(item.revokedAt).toLocaleString()}
                </div>
              </div>
            ))}
          </div>
        </section>
      </div>
    </div>
  );
};
