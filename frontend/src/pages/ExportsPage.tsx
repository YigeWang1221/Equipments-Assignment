import React, { useCallback, useEffect, useState } from 'react';
import {
  Archive,
  CheckCircle2,
  Clock,
  Download,
  FileSpreadsheet,
  Loader2,
  RefreshCw,
  XCircle,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useRealtime } from '../context/RealtimeContext';
import { api } from '../services/api';
import { MOCK_EXPORT_JOBS } from '../services/mockData';
import { ExportJob, ExportJobStatus } from '../types';

export const ExportsPage: React.FC = () => {
  const { user } = useAuth();
  const { subscribe, notify, emitLocalEvent } = useRealtime();

  const [jobs, setJobs] = useState<ExportJob[]>(MOCK_EXPORT_JOBS);
  const [classId, setClassId] = useState('CLS-EMB-2026A');
  const [workId, setWorkId] = useState('WRK-LAB04');
  const [loading, setLoading] = useState(false);
  const [triggering, setTriggering] = useState<'GRADES' | 'ZIP' | null>(null);

  const loadJobs = useCallback(async () => {
    setLoading(true);
    try {
      const list = await api.getExportJobs();
      setJobs(list);
    } catch {
      // retain current queue in offline/demo mode
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadJobs();
  }, [loadJobs]);

  useEffect(() => {
    return subscribe('/topic/exports', (evt) => {
      const p = evt.payload;
      if (p && typeof p.id === 'string') {
        setJobs((prev) =>
          prev.map((j) =>
            j.id === p.id
              ? {
                  ...j,
                  status: (p.status as ExportJobStatus) || j.status,
                  progress:
                    typeof p.progress === 'number' ? p.progress : j.progress,
                  downloadUrl:
                    typeof p.downloadUrl === 'string'
                      ? p.downloadUrl
                      : j.downloadUrl,
                  completedAt:
                    typeof p.completedAt === 'string'
                      ? p.completedAt
                      : j.completedAt,
                }
              : j
          )
        );
      } else {
        void loadJobs();
      }
    });
  }, [subscribe, loadJobs]);

  const simulateAsyncProgress = (job: ExportJob) => {
    const steps: Array<{ delay: number; status: ExportJobStatus; progress: number }> = [
      { delay: 650, status: 'PROCESSING', progress: 35 },
      { delay: 1400, status: 'PROCESSING', progress: 78 },
      { delay: 2200, status: 'COMPLETED', progress: 100 },
    ];
    steps.forEach((s) => {
      window.setTimeout(() => {
        setJobs((prev) =>
          prev.map((item) =>
            item.id === job.id
              ? {
                  ...item,
                  status: s.status,
                  progress: s.progress,
                  downloadUrl:
                    s.status === 'COMPLETED'
                      ? `/api/v1/exports/${job.id}/download`
                      : undefined,
                  completedAt:
                    s.status === 'COMPLETED'
                      ? new Date().toISOString()
                      : undefined,
                }
              : item
          )
        );
        if (s.status === 'COMPLETED') {
          emitLocalEvent(
            '/topic/exports',
            'EXPORT_COMPLETED',
            `Export ${job.id} (${job.label}) is ready to download`
          );
        }
      }, s.delay);
    });
  };

  const handleGradesExport = async () => {
    setTriggering('GRADES');
    try {
      const created = await api.triggerGradesExport(classId);
      setJobs((prev) => [created, ...prev]);
      notify('Export Queued', `Grades export ${created.id} queued`, 'info');
    } catch {
      const demoJob: ExportJob = {
        id: `EXP-${Math.floor(4100 + Math.random() * 899)}`,
        type: 'GRADES_EXCEL',
        targetId: classId,
        label: `${classId} — Bulk Excel Grade Export (.xlsx)`,
        status: 'QUEUED',
        progress: 10,
        createdBy: user?.username || 'teacher',
        createdAt: new Date().toISOString(),
      };
      setJobs((prev) => [demoJob, ...prev]);
      emitLocalEvent(
        '/topic/exports',
        'EXPORT_QUEUED',
        `Queued ${demoJob.label} (${demoJob.id})`
      );
      simulateAsyncProgress(demoJob);
    } finally {
      setTriggering(null);
    }
  };

  const handleSubmissionsZip = async () => {
    setTriggering('ZIP');
    try {
      const created = await api.triggerSubmissionsZipExport(workId);
      setJobs((prev) => [created, ...prev]);
      notify('Export Queued', `Submissions ZIP ${created.id} queued`, 'info');
    } catch {
      const demoJob: ExportJob = {
        id: `EXP-${Math.floor(4100 + Math.random() * 899)}`,
        type: 'SUBMISSIONS_ZIP',
        targetId: workId,
        label: `${workId} — HTML-Sanitized PDF + QR-Code Archive (.zip)`,
        status: 'QUEUED',
        progress: 12,
        createdBy: user?.username || 'teacher',
        createdAt: new Date().toISOString(),
      };
      setJobs((prev) => [demoJob, ...prev]);
      emitLocalEvent(
        '/topic/exports',
        'EXPORT_QUEUED',
        `Queued ${demoJob.label} (${demoJob.id})`
      );
      simulateAsyncProgress(demoJob);
    } finally {
      setTriggering(null);
    }
  };

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1 className="page-title">Async Export Center</h1>
          <p className="page-subtitle">
            Trigger non-blocking Excel gradebooks and HTML-sanitized PDF +
            QR-code ZIP archives, tracked live via STOMP{' '}
            <code>/topic/exports</code>.
          </p>
        </div>
        <div className="page-actions">
          <button
            type="button"
            className="btn-secondary"
            onClick={() => void loadJobs()}
            disabled={loading}
          >
            <RefreshCw size={15} className={loading ? 'spin' : ''} />
            <span>Refresh Queue</span>
          </button>
        </div>
      </div>

      {/* Trigger Cards */}
      <div className="charts-grid-2">
        <section className="card export-trigger-card">
          <div className="export-trigger-head">
            <span className="kpi-icon kpi-icon-emerald">
              <FileSpreadsheet size={20} />
            </span>
            <div>
              <h2 className="card-title">Bulk Excel Grade Export</h2>
              <p className="card-subtitle">
                <code>POST /api/v1/exports/grades/{'{classId}'}</code>
              </p>
            </div>
          </div>
          <div className="export-trigger-body">
            <label className="field">
              <span>Class Identifier</span>
              <select
                value={classId}
                onChange={(e) => setClassId(e.target.value)}
              >
                <option value="CLS-EMB-2026A">
                  CLS-EMB-2026A · Embedded Systems 2026-A
                </option>
                <option value="CLS-EMB-2026B">
                  CLS-EMB-2026B · Embedded Systems 2026-B
                </option>
                <option value="CLS-FPGA-2026">
                  CLS-FPGA-2026 · Digital Logic & FPGA Design
                </option>
              </select>
            </label>
            <button
              type="button"
              className="btn-primary"
              disabled={triggering === 'GRADES'}
              onClick={() => void handleGradesExport()}
            >
              <FileSpreadsheet size={16} />
              <span>
                {triggering === 'GRADES'
                  ? 'Queueing...'
                  : 'Generate Gradebook (.xlsx)'}
              </span>
            </button>
          </div>
        </section>

        <section className="card export-trigger-card">
          <div className="export-trigger-head">
            <span className="kpi-icon kpi-icon-indigo">
              <Archive size={20} />
            </span>
            <div>
              <h2 className="card-title">Sanitized PDF + QR-Code ZIP</h2>
              <p className="card-subtitle">
                <code>POST /api/v1/exports/submissions/{'{workId}'}/zip</code>
              </p>
            </div>
          </div>
          <div className="export-trigger-body">
            <label className="field">
              <span>Assignment / Work Identifier</span>
              <select
                value={workId}
                onChange={(e) => setWorkId(e.target.value)}
              >
                <option value="WRK-LAB04">
                  WRK-LAB04 · STM32H7 DMA & Motor Control
                </option>
                <option value="WRK-LAB03">
                  WRK-LAB03 · I2C / SPI Sensor Fusion
                </option>
                <option value="WRK-LAB05">
                  WRK-LAB05 · Pipelined RISC-V Verilog
                </option>
              </select>
            </label>
            <button
              type="button"
              className="btn-primary"
              disabled={triggering === 'ZIP'}
              onClick={() => void handleSubmissionsZip()}
            >
              <Archive size={16} />
              <span>
                {triggering === 'ZIP'
                  ? 'Queueing...'
                  : 'Build PDF + QR Archive (.zip)'}
              </span>
            </button>
          </div>
        </section>
      </div>

      {/* Live Job Queue Table */}
      <section className="card">
        <div className="card-header">
          <div>
            <h2 className="card-title">Live Export Job Queue</h2>
            <p className="card-subtitle">
              Real-time worker progress transitions:{' '}
              <code>QUEUED → PROCESSING → COMPLETED</code>
            </p>
          </div>
        </div>

        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Job ID</th>
                <th>Artifact</th>
                <th>Status</th>
                <th>Progress</th>
                <th>Requested</th>
                <th className="th-right">Download</th>
              </tr>
            </thead>
            <tbody>
              {jobs.map((job) => (
                <tr key={job.id}>
                  <td>
                    <code className="code-id">{job.id}</code>
                  </td>
                  <td>
                    <div className="cell-primary">{job.label}</div>
                    <div className="cell-secondary">
                      Target: {job.targetId} · by {job.createdBy}
                    </div>
                  </td>
                  <td>
                    <span className={`job-pill job-${job.status.toLowerCase()}`}>
                      {job.status === 'QUEUED' && <Clock size={13} />}
                      {job.status === 'PROCESSING' && (
                        <Loader2 size={13} className="spin" />
                      )}
                      {job.status === 'COMPLETED' && <CheckCircle2 size={13} />}
                      {job.status === 'FAILED' && <XCircle size={13} />}
                      <span>{job.status}</span>
                    </span>
                  </td>
                  <td style={{ minWidth: 160 }}>
                    <div className="job-progress">
                      <div className="progress-track">
                        <div
                          className={`progress-fill ${
                            job.status === 'COMPLETED'
                              ? 'bar-ok'
                              : job.status === 'FAILED'
                                ? 'bar-danger'
                                : 'bar-indigo'
                          }`}
                          style={{ width: `${job.progress}%` }}
                        />
                      </div>
                      <span className="job-pct">{job.progress}%</span>
                    </div>
                  </td>
                  <td>{new Date(job.createdAt).toLocaleTimeString()}</td>
                  <td className="td-right">
                    {job.status === 'COMPLETED' && job.downloadUrl ? (
                      <a
                        href={job.downloadUrl}
                        className="btn-action btn-approve"
                        download
                      >
                        <Download size={14} />
                        <span>Download</span>
                      </a>
                    ) : (
                      <span className="cell-secondary">Pending...</span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
};
