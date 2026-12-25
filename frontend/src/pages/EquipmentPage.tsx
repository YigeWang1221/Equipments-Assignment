import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  CheckCircle2,
  Cpu,
  Plus,
  RefreshCw,
  RotateCcw,
  Search,
  X,
  XCircle,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useRealtime } from '../context/RealtimeContext';
import { api } from '../services/api';
import { MOCK_BORROWS, MOCK_EQUIPMENT } from '../services/mockData';
import { BorrowRecord, BorrowStatus, EquipmentItem } from '../types';

const ALL_STATUSES: Array<BorrowStatus | 'ALL'> = [
  'ALL',
  'PENDING',
  'APPROVED',
  'OVERDUE',
  'RETURNED',
  'REJECTED',
  'CANCELLED',
  'EXPIRED',
];

export const EquipmentPage: React.FC = () => {
  const { user, hasRole } = useAuth();
  const { subscribe, notify, emitLocalEvent } = useRealtime();
  const isReviewer = hasRole(['ADMIN', 'TEACHER']);

  const [equipment, setEquipment] = useState<EquipmentItem[]>(MOCK_EQUIPMENT);
  const [borrows, setBorrows] = useState<BorrowRecord[]>(MOCK_BORROWS);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<BorrowStatus | 'ALL'>('ALL');
  const [loading, setLoading] = useState(false);
  const [busyId, setBusyId] = useState<string | null>(null);

  // Borrow Request Modal state
  const [modalOpen, setModalOpen] = useState(false);
  const [selectedEqId, setSelectedEqId] = useState<string>(MOCK_EQUIPMENT[0].id);
  const [quantity, setQuantity] = useState(1);
  const [dueAt, setDueAt] = useState(() => {
    const d = new Date(Date.now() + 7 * 86400_000);
    return d.toISOString().slice(0, 10);
  });
  const [purpose, setPurpose] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [eqList, borrowList] = await Promise.all([
        api.getEquipmentList(),
        api.getBorrows(),
      ]);
      setEquipment(eqList);
      setBorrows(borrowList);
    } catch {
      // keep current state (initialized from realistic fallback)
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  useEffect(() => {
    const u1 = subscribe('/topic/borrows', () => void loadData());
    const u2 = subscribe('/topic/equipment', () => void loadData());
    return () => {
      u1();
      u2();
    };
  }, [subscribe, loadData]);

  const filteredEquipment = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return equipment;
    return equipment.filter(
      (item) =>
        item.name.toLowerCase().includes(q) ||
        item.code.toLowerCase().includes(q) ||
        item.category.toLowerCase().includes(q) ||
        item.labRoom.toLowerCase().includes(q)
    );
  }, [equipment, search]);

  const filteredBorrows = useMemo(() => {
    return borrows.filter((b) =>
      statusFilter === 'ALL' ? true : b.status === statusFilter
    );
  }, [borrows, statusFilter]);

  const openBorrowModal = (eqId?: string) => {
    if (eqId) setSelectedEqId(eqId);
    setQuantity(1);
    setPurpose('');
    setModalOpen(true);
  };

  const handleCreateBorrow = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    const eq = equipment.find((x) => x.id === selectedEqId);
    const dueIso = new Date(`${dueAt}T17:00:00Z`).toISOString();

    try {
      const created = await api.createBorrow({
        equipmentId: selectedEqId,
        quantity,
        dueAt: dueIso,
        purpose: purpose.trim() || 'Lab coursework assignment',
      });
      setBorrows((prev) => [created, ...prev]);
      notify('Borrow Requested', `Submitted request ${created.id}`, 'success');
    } catch {
      const fallbackRecord: BorrowRecord = {
        id: `BR-2026-${Math.floor(1000 + Math.random() * 9000)}`,
        equipmentId: selectedEqId,
        equipmentName: eq?.name || selectedEqId,
        studentId: user?.userId || 'stu_demo',
        studentName: user?.displayName || 'Demo Student',
        quantity,
        purpose: purpose.trim() || 'Lab coursework assignment',
        status: 'PENDING',
        requestedAt: new Date().toISOString(),
        dueAt: dueIso,
        updatedAt: new Date().toISOString(),
      };
      setBorrows((prev) => [fallbackRecord, ...prev]);
      emitLocalEvent(
        '/topic/borrows',
        'BORROW_CREATED',
        `${fallbackRecord.studentName} requested ${quantity}x ${fallbackRecord.equipmentName}`
      );
    } finally {
      setSubmitting(false);
      setModalOpen(false);
    }
  };

  const applyTransition = async (
    record: BorrowRecord,
    action: 'approve' | 'reject' | 'return' | 'cancel'
  ) => {
    setBusyId(record.id);
    const nextStatusMap: Record<typeof action, BorrowStatus> = {
      approve: 'APPROVED',
      reject: 'REJECTED',
      return: 'RETURNED',
      cancel: 'CANCELLED',
    };
    const nextStatus = nextStatusMap[action];

    try {
      let updated: BorrowRecord;
      if (action === 'approve') updated = await api.approveBorrow(record.id);
      else if (action === 'reject') updated = await api.rejectBorrow(record.id);
      else if (action === 'return') updated = await api.returnBorrow(record.id);
      else updated = await api.cancelBorrow(record.id);

      setBorrows((prev) =>
        prev.map((b) => (b.id === record.id ? updated : b))
      );
      notify(
        'State Updated',
        `Borrow ${record.id} transitioned to ${updated.status}`,
        'success'
      );
    } catch {
      // Optimistic local state machine transition in Demo/Offline mode
      setBorrows((prev) =>
        prev.map((b) =>
          b.id === record.id
            ? { ...b, status: nextStatus, updatedAt: new Date().toISOString() }
            : b
        )
      );

      if (action === 'approve' || action === 'return') {
        const delta = action === 'approve' ? record.quantity : -record.quantity;
        setEquipment((prev) =>
          prev.map((eq) => {
            if (eq.id !== record.equipmentId) return eq;
            const used = Math.max(0, Math.min(eq.total, eq.used + delta));
            const avail = eq.total - used;
            const status =
              avail <= 0
                ? 'OUT_OF_STOCK'
                : avail / eq.total <= 0.25
                  ? 'LOW_STOCK'
                  : 'AVAILABLE';
            return { ...eq, used, status };
          })
        );
      }

      emitLocalEvent(
        '/topic/borrows',
        `BORROW_${nextStatus}`,
        `Borrow ${record.id} (${record.equipmentName}) → ${nextStatus}`
      );
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1 className="page-title">Equipment & Borrow State Machine</h1>
          <p className="page-subtitle">
            Live hardware inventory catalog and role-gated borrow approval
            lifecycle.
          </p>
        </div>
        <div className="page-actions">
          <button
            type="button"
            className="btn-secondary"
            onClick={() => void loadData()}
            disabled={loading}
          >
            <RefreshCw size={15} className={loading ? 'spin' : ''} />
            <span>Sync</span>
          </button>
          <button
            type="button"
            className="btn-primary"
            onClick={() => openBorrowModal()}
          >
            <Plus size={16} />
            <span>Request Borrow</span>
          </button>
        </div>
      </div>

      {/* Equipment Catalog */}
      <section className="card">
        <div className="card-header">
          <div>
            <h2 className="card-title">Hardware Inventory Catalog</h2>
            <p className="card-subtitle">
              Real-time stock allocation (`used / total`) synced via STOMP
            </p>
          </div>
          <div className="search-box">
            <Search size={15} />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search device, code, or lab room..."
            />
          </div>
        </div>

        <div className="equipment-grid">
          {filteredEquipment.map((item) => {
            const pct = item.total > 0 ? Math.round((item.used / item.total) * 100) : 0;
            const available = Math.max(0, item.total - item.used);
            const barClass =
              pct >= 95 ? 'bar-danger' : pct >= 75 ? 'bar-warn' : 'bar-ok';
            return (
              <div key={item.id} className="equipment-card">
                <div className="equipment-top">
                  <span className="equipment-code">{item.code}</span>
                  <span className={`pill pill-stock-${item.status.toLowerCase()}`}>
                    {item.status.replace('_', ' ')}
                  </span>
                </div>
                <h3 className="equipment-name">
                  <Cpu size={16} />
                  <span>{item.name}</span>
                </h3>
                <div className="equipment-meta">
                  <span>{item.category}</span>
                  <span>·</span>
                  <span>{item.labRoom}</span>
                </div>

                <div className="stock-meter">
                  <div className="stock-meter-labels">
                    <span>
                      Used: <strong>{item.used}</strong> / {item.total}
                    </span>
                    <span>
                      <strong>{available}</strong> free ({pct}%)
                    </span>
                  </div>
                  <div className="progress-track">
                    <div
                      className={`progress-fill ${barClass}`}
                      style={{ width: `${pct}%` }}
                    />
                  </div>
                </div>

                <div className="equipment-actions">
                  <button
                    type="button"
                    className="btn-secondary btn-sm btn-block"
                    disabled={available === 0}
                    onClick={() => openBorrowModal(item.id)}
                  >
                    {available === 0 ? 'Out of Stock' : 'Request Unit'}
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </section>

      {/* Borrow Requests State Machine Table */}
      <section className="card">
        <div className="card-header">
          <div>
            <h2 className="card-title">Borrow Requests Queue</h2>
            <p className="card-subtitle">
              {isReviewer
                ? 'Review pending requests, issue approvals, and record hardware returns'
                : 'Track your active lab equipment borrow requests'}
            </p>
          </div>
          <div className="filter-tabs">
            {ALL_STATUSES.map((st) => (
              <button
                key={st}
                type="button"
                className={`filter-tab ${statusFilter === st ? 'filter-tab-active' : ''}`}
                onClick={() => setStatusFilter(st)}
              >
                {st}
              </button>
            ))}
          </div>
        </div>

        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Request ID</th>
                <th>Equipment</th>
                <th>Borrower</th>
                <th>Qty</th>
                <th>Due Date</th>
                <th>Status</th>
                <th className="th-right">Actions</th>
              </tr>
            </thead>
            <tbody>
              {filteredBorrows.length === 0 ? (
                <tr>
                  <td colSpan={7} className="empty-cell">
                    No borrow records matching status <strong>{statusFilter}</strong>.
                  </td>
                </tr>
              ) : (
                filteredBorrows.map((rec) => {
                  const isOwner = user?.userId === rec.studentId;
                  return (
                    <tr key={rec.id}>
                      <td>
                        <code className="code-id">{rec.id}</code>
                      </td>
                      <td>
                        <div className="cell-primary">{rec.equipmentName}</div>
                        <div className="cell-secondary">{rec.purpose}</div>
                      </td>
                      <td>
                        <div className="cell-primary">{rec.studentName}</div>
                        <div className="cell-secondary">{rec.studentId}</div>
                      </td>
                      <td>
                        <strong>{rec.quantity}</strong>
                      </td>
                      <td>{new Date(rec.dueAt).toLocaleDateString()}</td>
                      <td>
                        <span className={`status-pill status-${rec.status.toLowerCase()}`}>
                          {rec.status}
                        </span>
                      </td>
                      <td className="td-right">
                        <div className="row-actions">
                          {isReviewer && rec.status === 'PENDING' && (
                            <>
                              <button
                                type="button"
                                className="btn-action btn-approve"
                                disabled={busyId === rec.id}
                                onClick={() => void applyTransition(rec, 'approve')}
                              >
                                <CheckCircle2 size={14} />
                                <span>Approve</span>
                              </button>
                              <button
                                type="button"
                                className="btn-action btn-reject"
                                disabled={busyId === rec.id}
                                onClick={() => void applyTransition(rec, 'reject')}
                              >
                                <XCircle size={14} />
                                <span>Reject</span>
                              </button>
                            </>
                          )}

                          {isReviewer &&
                            (rec.status === 'APPROVED' || rec.status === 'OVERDUE') && (
                              <button
                                type="button"
                                className="btn-action btn-return"
                                disabled={busyId === rec.id}
                                onClick={() => void applyTransition(rec, 'return')}
                              >
                                <RotateCcw size={14} />
                                <span>Mark Returned</span>
                              </button>
                            )}

                          {rec.status === 'PENDING' && (isOwner || !isReviewer) && (
                            <button
                              type="button"
                              className="btn-action btn-cancel"
                              disabled={busyId === rec.id}
                              onClick={() => void applyTransition(rec, 'cancel')}
                            >
                              <X size={14} />
                              <span>Cancel</span>
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      </section>

      {/* Request Borrow Modal */}
      {modalOpen && (
        <div className="modal-backdrop" onClick={() => setModalOpen(false)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <h3>New Equipment Borrow Request</h3>
              <button
                type="button"
                className="icon-btn"
                onClick={() => setModalOpen(false)}
                aria-label="Close modal"
              >
                <X size={18} />
              </button>
            </div>
            <form onSubmit={handleCreateBorrow} className="modal-form">
              <label className="field">
                <span>Equipment Device</span>
                <select
                  value={selectedEqId}
                  onChange={(e) => setSelectedEqId(e.target.value)}
                  required
                >
                  {equipment.map((eq) => (
                    <option
                      key={eq.id}
                      value={eq.id}
                      disabled={eq.total - eq.used <= 0}
                    >
                      {eq.name} ({eq.total - eq.used} available)
                    </option>
                  ))}
                </select>
              </label>

              <div className="form-row-2">
                <label className="field">
                  <span>Quantity</span>
                  <input
                    type="number"
                    min={1}
                    max={5}
                    value={quantity}
                    onChange={(e) => setQuantity(Number(e.target.value))}
                    required
                  />
                </label>

                <label className="field">
                  <span>Return Due Date</span>
                  <input
                    type="date"
                    value={dueAt}
                    onChange={(e) => setDueAt(e.target.value)}
                    required
                  />
                </label>
              </div>

              <label className="field">
                <span>Coursework / Lab Purpose</span>
                <textarea
                  rows={3}
                  value={purpose}
                  onChange={(e) => setPurpose(e.target.value)}
                  placeholder="e.g., Lab 4 STM32 DMA motor control verification"
                  required
                />
              </label>

              <div className="modal-footer">
                <button
                  type="button"
                  className="btn-secondary"
                  onClick={() => setModalOpen(false)}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="btn-primary"
                  disabled={submitting}
                >
                  {submitting ? 'Submitting...' : 'Submit Borrow Request'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
