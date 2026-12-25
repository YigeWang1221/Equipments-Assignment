import React, { useCallback, useEffect, useState } from 'react';
import {
  AlertTriangle,
  Clock,
  Cpu,
  Gauge,
  RefreshCw,
} from 'lucide-react';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { api } from '../services/api';
import {
  MOCK_BREAKDOWN,
  MOCK_OVERVIEW,
  MOCK_TRENDS,
  MOCK_UTILIZATION,
} from '../services/mockData';
import {
  AnalyticsOverview,
  BorrowBreakdownItem,
  BorrowStatus,
  BorrowTrendPoint,
  EquipmentUtilizationItem,
} from '../types';
import { useRealtime } from '../context/RealtimeContext';

const STATUS_COLORS: Record<BorrowStatus, string> = {
  APPROVED: '#4f46e5',
  RETURNED: '#10b981',
  PENDING: '#f59e0b',
  OVERDUE: '#ef4444',
  REJECTED: '#64748b',
  CANCELLED: '#94a3b8',
  EXPIRED: '#a855f7',
};

export const DashboardPage: React.FC = () => {
  const { subscribe } = useRealtime();

  const [overview, setOverview] = useState<AnalyticsOverview>(MOCK_OVERVIEW);
  const [utilization, setUtilization] =
    useState<EquipmentUtilizationItem[]>(MOCK_UTILIZATION);
  const [breakdown, setBreakdown] =
    useState<BorrowBreakdownItem[]>(MOCK_BREAKDOWN);
  const [trends, setTrends] = useState<BorrowTrendPoint[]>(MOCK_TRENDS);
  const [loading, setLoading] = useState(false);
  const [offlineFallback, setOfflineFallback] = useState(false);
  const [lastUpdated, setLastUpdated] = useState<string>(
    new Date().toLocaleTimeString()
  );

  const fetchDashboard = useCallback(async () => {
    setLoading(true);
    try {
      const [ov, util, brk, trd] = await Promise.all([
        api.getAnalyticsOverview(),
        api.getEquipmentUtilization(),
        api.getBorrowBreakdown(),
        api.getBorrowTrends(),
      ]);
      setOverview(ov);
      setUtilization(util);
      setBreakdown(brk);
      setTrends(trd);
      setOfflineFallback(false);
    } catch {
      setOverview(MOCK_OVERVIEW);
      setUtilization(MOCK_UTILIZATION);
      setBreakdown(MOCK_BREAKDOWN);
      setTrends(MOCK_TRENDS);
      setOfflineFallback(true);
    } finally {
      setLoading(false);
      setLastUpdated(new Date().toLocaleTimeString());
    }
  }, []);

  useEffect(() => {
    void fetchDashboard();
  }, [fetchDashboard]);

  useEffect(() => {
    const unsubBorrows = subscribe('/topic/borrows', () => {
      void fetchDashboard();
    });
    const unsubEquip = subscribe('/topic/equipment', () => {
      void fetchDashboard();
    });
    return () => {
      unsubBorrows();
      unsubEquip();
    };
  }, [subscribe, fetchDashboard]);

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <h1 className="page-title">Lab Utilization Analytics</h1>
          <p className="page-subtitle">
            Real-time inventory utilization, borrow state distribution, and
            14-day activity trends.
          </p>
        </div>
        <div className="page-actions">
          {offlineFallback && (
            <span className="pill pill-muted">Demo Telemetry</span>
          )}
          <span className="meta-timestamp">Updated {lastUpdated}</span>
          <button
            type="button"
            className="btn-secondary"
            onClick={() => void fetchDashboard()}
            disabled={loading}
          >
            <RefreshCw size={15} className={loading ? 'spin' : ''} />
            <span>Refresh</span>
          </button>
        </div>
      </div>

      {/* 4 KPI Cards */}
      <div className="kpi-grid">
        <div className="kpi-card">
          <div className="kpi-head">
            <span className="kpi-label">Total Equipment Units</span>
            <span className="kpi-icon kpi-icon-indigo">
              <Cpu size={18} />
            </span>
          </div>
          <div className="kpi-value">{overview.totalEquipmentUnits}</div>
          <div className="kpi-foot">
            <strong>{overview.borrowedUnits}</strong> currently checked out
          </div>
        </div>

        <div className="kpi-card">
          <div className="kpi-head">
            <span className="kpi-label">Fleet Utilization</span>
            <span className="kpi-icon kpi-icon-emerald">
              <Gauge size={18} />
            </span>
          </div>
          <div className="kpi-value">{overview.utilizationRate.toFixed(1)}%</div>
          <div className="kpi-foot">
            Optimal band: <strong>60% – 85%</strong>
          </div>
        </div>

        <div className="kpi-card">
          <div className="kpi-head">
            <span className="kpi-label">Pending Approvals</span>
            <span className="kpi-icon kpi-icon-amber">
              <Clock size={18} />
            </span>
          </div>
          <div className="kpi-value">{overview.pendingApprovals}</div>
          <div className="kpi-foot">Awaiting teacher / admin review</div>
        </div>

        <div className="kpi-card">
          <div className="kpi-head">
            <span className="kpi-label">Overdue Borrows</span>
            <span className="kpi-icon kpi-icon-rose">
              <AlertTriangle size={18} />
            </span>
          </div>
          <div className="kpi-value">{overview.overdueBorrows}</div>
          <div className="kpi-foot">Flagged by scheduler for return</div>
        </div>
      </div>

      {/* Charts Row 1: Equipment Utilization BarChart + Borrow Distribution Donut */}
      <div className="charts-grid-2">
        <section className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Equipment Utilization by Device</h2>
              <p className="card-subtitle">
                Total fleet capacity vs. active borrowed units
              </p>
            </div>
          </div>
          <div className="chart-box">
            <ResponsiveContainer width="100%" height={300}>
              <BarChart
                data={utilization}
                margin={{ top: 10, right: 16, left: -12, bottom: 20 }}
              >
                <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
                <XAxis
                  dataKey="name"
                  tick={{ fontSize: 11, fill: '#475569' }}
                  interval={0}
                  angle={-14}
                  textAnchor="end"
                  height={48}
                />
                <YAxis tick={{ fontSize: 12, fill: '#475569' }} />
                <Tooltip
                  contentStyle={{
                    borderRadius: 10,
                    border: '1px solid #e2e8f0',
                    boxShadow: '0 8px 20px rgba(15, 23, 42, 0.08)',
                  }}
                />
                <Legend wrapperStyle={{ fontSize: 12 }} />
                <Bar
                  dataKey="total"
                  name="Total Units"
                  fill="#cbd5e1"
                  radius={[6, 6, 0, 0]}
                />
                <Bar
                  dataKey="borrowed"
                  name="Borrowed Units"
                  fill="#4f46e5"
                  radius={[6, 6, 0, 0]}
                />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </section>

        <section className="card">
          <div className="card-header">
            <div>
              <h2 className="card-title">Borrow State Machine Distribution</h2>
              <p className="card-subtitle">
                Breakdown across lifecycle states
              </p>
            </div>
          </div>
          <div className="chart-box">
            <ResponsiveContainer width="100%" height={300}>
              <PieChart>
                <Pie
                  data={breakdown}
                  dataKey="count"
                  nameKey="status"
                  cx="50%"
                  cy="48%"
                  innerRadius={64}
                  outerRadius={104}
                  paddingAngle={3}
                >
                  {breakdown.map((entry) => (
                    <Cell
                      key={entry.status}
                      fill={STATUS_COLORS[entry.status] || '#6366f1'}
                    />
                  ))}
                </Pie>
                <Tooltip
                  contentStyle={{
                    borderRadius: 10,
                    border: '1px solid #e2e8f0',
                  }}
                />
                <Legend
                  verticalAlign="bottom"
                  height={36}
                  wrapperStyle={{ fontSize: 12 }}
                />
              </PieChart>
            </ResponsiveContainer>
          </div>
        </section>
      </div>

      {/* Charts Row 2: 14-Day Borrow Activity Trends AreaChart */}
      <section className="card">
        <div className="card-header">
          <div>
            <h2 className="card-title">14-Day Lab Borrow Activity Trends</h2>
            <p className="card-subtitle">
              Daily requested, approved, and returned hardware transactions
            </p>
          </div>
        </div>
        <div className="chart-box">
          <ResponsiveContainer width="100%" height={280}>
            <AreaChart
              data={trends}
              margin={{ top: 10, right: 20, left: -12, bottom: 0 }}
            >
              <defs>
                <linearGradient id="gradRequested" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%" stopColor="#6366f1" stopOpacity={0.32} />
                  <stop offset="95%" stopColor="#6366f1" stopOpacity={0.02} />
                </linearGradient>
                <linearGradient id="gradApproved" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%" stopColor="#0ea5e9" stopOpacity={0.28} />
                  <stop offset="95%" stopColor="#0ea5e9" stopOpacity={0.02} />
                </linearGradient>
                <linearGradient id="gradReturned" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="5%" stopColor="#10b981" stopOpacity={0.28} />
                  <stop offset="95%" stopColor="#10b981" stopOpacity={0.02} />
                </linearGradient>
              </defs>
              <CartesianGrid strokeDasharray="3 3" stroke="#e2e8f0" />
              <XAxis dataKey="date" tick={{ fontSize: 12, fill: '#475569' }} />
              <YAxis tick={{ fontSize: 12, fill: '#475569' }} />
              <Tooltip
                contentStyle={{
                  borderRadius: 10,
                  border: '1px solid #e2e8f0',
                }}
              />
              <Legend wrapperStyle={{ fontSize: 12 }} />
              <Area
                type="monotone"
                dataKey="requested"
                name="Requested"
                stroke="#6366f1"
                strokeWidth={2}
                fillOpacity={1}
                fill="url(#gradRequested)"
              />
              <Area
                type="monotone"
                dataKey="approved"
                name="Approved"
                stroke="#0ea5e9"
                strokeWidth={2}
                fillOpacity={1}
                fill="url(#gradApproved)"
              />
              <Area
                type="monotone"
                dataKey="returned"
                name="Returned"
                stroke="#10b981"
                strokeWidth={2}
                fillOpacity={1}
                fill="url(#gradReturned)"
              />
            </AreaChart>
          </ResponsiveContainer>
        </div>
      </section>
    </div>
  );
};
