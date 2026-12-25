import React, { createContext, useCallback, useContext, useMemo, useState } from 'react';
import { api, getStoredSession, saveStoredSession } from '../services/api';
import { Role, UserSession } from '../types';

interface AuthContextValue {
  user: UserSession | null;
  isAuthenticated: boolean;
  isDemoMode: boolean;
  login: (username: string, password: string) => Promise<UserSession>;
  loginDemo: (role: Role) => UserSession;
  logout: () => Promise<void>;
  hasRole: (roles: Role[]) => boolean;
}

const DEMO_USERS: Record<Role, Omit<UserSession, 'token' | 'demoMode'>> = {
  ADMIN: {
    userId: 'adm_0001',
    username: 'admin',
    displayName: 'Dr. Elena Vance',
    role: 'ADMIN',
  },
  TEACHER: {
    userId: 'tch_0042',
    username: 'prof.zhang',
    displayName: 'Prof. Ming Zhang',
    role: 'TEACHER',
  },
  STUDENT: {
    userId: 'stu_20230142',
    username: 'lin.wei',
    displayName: 'Lin Wei',
    role: 'STUDENT',
  },
};

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [user, setUser] = useState<UserSession | null>(() => getStoredSession());

  const login = useCallback(async (username: string, password: string) => {
    const response = await api.login(username, password);
    const normalized: UserSession = {
      token: response.token,
      userId: response.userId || username,
      username: response.username || username,
      displayName: response.displayName || response.username || username,
      role: (response.role?.toUpperCase() as Role) || 'STUDENT',
      demoMode: false,
    };
    saveStoredSession(normalized);
    setUser(normalized);
    return normalized;
  }, []);

  const loginDemo = useCallback((role: Role) => {
    const profile = DEMO_USERS[role];
    const demoSession: UserSession = {
      ...profile,
      token: `demo.jwt.${role.toLowerCase()}.${Date.now()}`,
      demoMode: true,
    };
    saveStoredSession(demoSession);
    setUser(demoSession);
    return demoSession;
  }, []);

  const logout = useCallback(async () => {
    try {
      if (user && !user.demoMode) {
        await api.logout();
      }
    } catch {
      // Clear local session even if backend is unreachable
    } finally {
      saveStoredSession(null);
      setUser(null);
    }
  }, [user]);

  const hasRole = useCallback(
    (roles: Role[]) => {
      if (!user) return false;
      return roles.includes(user.role);
    },
    [user]
  );

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isAuthenticated: Boolean(user?.token),
      isDemoMode: Boolean(user?.demoMode),
      login,
      loginDemo,
      logout,
      hasRole,
    }),
    [user, login, loginDemo, logout, hasRole]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
};

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
