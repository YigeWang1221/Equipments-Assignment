import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowRight,
  Cpu,
  GraduationCap,
  Lock,
  ShieldCheck,
  Sparkles,
  User,
  Users,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { Role } from '../types';

export const LoginPage: React.FC = () => {
  const { login, loginDemo } = useAuth();
  const navigate = useNavigate();

  const [username, setUsername] = useState('prof.zhang');
  const [password, setPassword] = useState('••••••••');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const navigateByRole = (role: Role) => {
    if (role === 'STUDENT') {
      navigate('/equipment', { replace: true });
    } else {
      navigate('/dashboard', { replace: true });
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const session = await login(username.trim(), password);
      navigateByRole(session.role);
    } catch (err) {
      const message =
        err instanceof Error ? err.message : 'Unable to reach authentication server';
      setError(
        `${message}. If the backend is offline locally, use a 1-click Demo Mode role below.`
      );
    } finally {
      setLoading(false);
    }
  };

  const handleDemo = (role: Role) => {
    const session = loginDemo(role);
    navigateByRole(session.role);
  };

  return (
    <div className="login-page">
      <div className="login-shell">
        <section className="login-hero">
          <div className="login-hero-badge">
            <Cpu size={16} />
            <span>Embedded Systems & Lab Operations</span>
          </div>
          <h1>LabSync Platform</h1>
          <p className="login-hero-lead">
            Unified hardware inventory state machine, direct-to-MinIO 320MB
            video assignment pipeline, real-time STOMP synchronization, and
            role-based lab analytics.
          </p>

          <div className="hero-metrics">
            <div className="hero-metric">
              <span className="hero-metric-val">3-Tier RBAC</span>
              <span className="hero-metric-lbl">Admin · Teacher · Student</span>
            </div>
            <div className="hero-metric">
              <span className="hero-metric-val">STOMP /ws</span>
              <span className="hero-metric-lbl">Live state broadcasts</span>
            </div>
            <div className="hero-metric">
              <span className="hero-metric-val">320 MB</span>
              <span className="hero-metric-lbl">Presigned MinIO + Range</span>
            </div>
          </div>
        </section>

        <section className="login-card">
          <div className="login-card-header">
            <h2>Sign in to LabSync</h2>
            <p>Authenticate via JWT (<code>POST /api/v1/auth/login</code>)</p>
          </div>

          <form onSubmit={handleSubmit} className="login-form">
            <label className="field">
              <span>Username</span>
              <div className="input-with-icon">
                <User size={16} />
                <input
                  type="text"
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                  placeholder="Enter username"
                  required
                />
              </div>
            </label>

            <label className="field">
              <span>Password</span>
              <div className="input-with-icon">
                <Lock size={16} />
                <input
                  type="password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Enter password"
                  required
                />
              </div>
            </label>

            {error && <div className="alert-error">{error}</div>}

            <button
              type="submit"
              className="btn-primary btn-block"
              disabled={loading}
            >
              <span>{loading ? 'Signing in...' : 'Sign In with JWT'}</span>
              <ArrowRight size={16} />
            </button>
          </form>

          <div className="divider">
            <span>or explore instantly in Demo Mode</span>
          </div>

          <div className="demo-grid">
            <button
              type="button"
              className="demo-role-btn"
              onClick={() => handleDemo('ADMIN')}
            >
              <div className="demo-role-icon role-bg-admin">
                <ShieldCheck size={18} />
              </div>
              <div className="demo-role-info">
                <strong>Admin</strong>
                <span>Analytics, Approvals, Exports & RBAC Revocation</span>
              </div>
            </button>

            <button
              type="button"
              className="demo-role-btn"
              onClick={() => handleDemo('TEACHER')}
            >
              <div className="demo-role-icon role-bg-teacher">
                <Users size={18} />
              </div>
              <div className="demo-role-info">
                <strong>Teacher</strong>
                <span>Analytics, Borrow Approvals, Assignments & Exports</span>
              </div>
            </button>

            <button
              type="button"
              className="demo-role-btn"
              onClick={() => handleDemo('STUDENT')}
            >
              <div className="demo-role-icon role-bg-student">
                <GraduationCap size={18} />
              </div>
              <div className="demo-role-info">
                <strong>Student</strong>
                <span>Borrow Requests, Rich-Text Editor & MinIO Video Upload</span>
              </div>
            </button>
          </div>

          <div className="demo-footnote">
            <Sparkles size={14} />
            <span>
              Live API requests are always attempted first; offline fallback
              activates seamlessly when the backend is unavailable.
            </span>
          </div>
        </section>
      </div>
    </div>
  );
};
