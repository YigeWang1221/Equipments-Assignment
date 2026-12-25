import React, { useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  Activity,
  BarChart3,
  Cpu,
  Download,
  FileCode2,
  LogOut,
  Menu,
  Radio,
  ShieldCheck,
  WifiOff,
  X,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useRealtime } from '../context/RealtimeContext';
import { Role } from '../types';

interface NavItem {
  to: string;
  label: string;
  icon: React.ReactNode;
  roles: Role[];
}

const NAV_ITEMS: NavItem[] = [
  {
    to: '/dashboard',
    label: 'Analytics Dashboard',
    icon: <BarChart3 size={18} />,
    roles: ['ADMIN', 'TEACHER'],
  },
  {
    to: '/equipment',
    label: 'Equipment & Borrows',
    icon: <Cpu size={18} />,
    roles: ['ADMIN', 'TEACHER', 'STUDENT'],
  },
  {
    to: '/assignments',
    label: 'Assignments & Media',
    icon: <FileCode2 size={18} />,
    roles: ['ADMIN', 'TEACHER', 'STUDENT'],
  },
  {
    to: '/exports',
    label: 'Async Export Center',
    icon: <Download size={18} />,
    roles: ['ADMIN', 'TEACHER'],
  },
  {
    to: '/admin',
    label: 'RBAC & Revocation',
    icon: <ShieldCheck size={18} />,
    roles: ['ADMIN'],
  },
];

export const Layout: React.FC = () => {
  const { user, isDemoMode, logout } = useAuth();
  const { connected, events, toasts, dismissToast } = useRealtime();
  const navigate = useNavigate();
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const visibleNav = NAV_ITEMS.filter(
    (item) => user && item.roles.includes(user.role)
  );

  const handleLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="topbar-left">
          <button
            type="button"
            className="icon-btn mobile-only"
            aria-label="Toggle navigation"
            onClick={() => setSidebarOpen((v) => !v)}
          >
            {sidebarOpen ? <X size={20} /> : <Menu size={20} />}
          </button>
          <div className="brand">
            <span className="brand-mark">
              <Cpu size={18} />
            </span>
            <div>
              <div className="brand-title">LabSync</div>
              <div className="brand-subtitle">Equipment & Assignments Platform</div>
            </div>
          </div>
        </div>

        <div className="topbar-right">
          {isDemoMode && (
            <span className="pill pill-demo" title="Running with offline demo fallback data">
              Demo Mode
            </span>
          )}

          <div
            className={`ws-indicator ${connected ? 'ws-live' : 'ws-offline'}`}
            title={
              connected
                ? 'STOMP WebSocket connected to /ws'
                : 'STOMP WebSocket reconnecting — demo/offline fallback active'
            }
          >
            {connected ? <Radio size={14} className="pulse-icon" /> : <WifiOff size={14} />}
            <span>{connected ? 'STOMP Live' : 'STOMP Reconnecting'}</span>
            {events.length > 0 && <span className="ws-count">{events.length}</span>}
          </div>

          {user && (
            <div className="user-chip">
              <div className="user-avatar">
                {user.displayName.slice(0, 2).toUpperCase()}
              </div>
              <div className="user-meta">
                <span className="user-name">{user.displayName}</span>
                <span className={`role-badge role-${user.role.toLowerCase()}`}>
                  {user.role}
                </span>
              </div>
            </div>
          )}

          <button
            type="button"
            className="btn-ghost-dark"
            onClick={handleLogout}
            title="Sign out"
          >
            <LogOut size={16} />
            <span className="hide-sm">Sign Out</span>
          </button>
        </div>
      </header>

      <div className="app-body">
        <aside className={`sidebar ${sidebarOpen ? 'sidebar-open' : ''}`}>
          <nav className="sidebar-nav">
            <div className="sidebar-section-label">Workspace</div>
            {visibleNav.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                onClick={() => setSidebarOpen(false)}
                className={({ isActive }) =>
                  `nav-link ${isActive ? 'nav-link-active' : ''}`
                }
              >
                {item.icon}
                <span>{item.label}</span>
              </NavLink>
            ))}
          </nav>

          <div className="sidebar-footer">
            <div className="feed-header">
              <Activity size={14} />
              <span>Realtime Feed</span>
            </div>
            {events.length === 0 ? (
              <p className="feed-empty">
                Listening on <code>/topic/borrows</code>,{' '}
                <code>/topic/equipment</code>, <code>/topic/exports</code>,{' '}
                <code>/topic/media</code>.
              </p>
            ) : (
              <ul className="feed-list">
                {events.slice(0, 4).map((ev) => (
                  <li key={ev.id} className="feed-item">
                    <span className="feed-topic">
                      {ev.topic.replace('/topic/', '')}
                    </span>
                    <span className="feed-msg">{ev.message}</span>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </aside>

        <main className="main-content">
          <Outlet />
        </main>
      </div>

      {toasts.length > 0 && (
        <div className="toast-stack" role="status" aria-live="polite">
          {toasts.map((toast) => (
            <div key={toast.id} className={`toast toast-${toast.variant}`}>
              <div className="toast-body">
                <div className="toast-title">{toast.title}</div>
                <div className="toast-message">{toast.message}</div>
              </div>
              <button
                type="button"
                className="toast-close"
                onClick={() => dismissToast(toast.id)}
                aria-label="Dismiss notification"
              >
                <X size={14} />
              </button>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
