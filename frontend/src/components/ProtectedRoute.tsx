import React from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { ShieldAlert } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { Role } from '../types';

interface ProtectedRouteProps {
  allowedRoles?: Role[];
  children: React.ReactNode;
}

export const ProtectedRoute: React.FC<ProtectedRouteProps> = ({
  allowedRoles,
  children,
}) => {
  const { isAuthenticated, user } = useAuth();
  const location = useLocation();

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (allowedRoles && !allowedRoles.includes(user.role)) {
    return (
      <div className="access-denied-card">
        <div className="access-denied-icon">
          <ShieldAlert size={36} />
        </div>
        <h2>Access Restricted</h2>
        <p>
          Your current role (<strong>{user.role}</strong>) does not have
          permission to view this console. Required role:{' '}
          <strong>{allowedRoles.join(' or ')}</strong>.
        </p>
      </div>
    );
  }

  return <>{children}</>;
};
