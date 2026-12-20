import { Navigate, Outlet } from 'react-router-dom';
import { ShieldAlert } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export function ProtectedRoute({ requireAdmin = false }) {
  const { user, isAdmin, loading } = useAuth();

  if (loading) {
    return (
      <div className="loading-screen" role="status" aria-live="polite">
        <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 12 }}>
          <div className="spinner" />
          <span>Loading API Sentinel…</span>
        </div>
      </div>
    );
  }

  if (!user) {
    return <Navigate to="/login" replace />;
  }

  if (requireAdmin && !isAdmin) {
    return (
      <div className="card empty-state" style={{ maxWidth: 480, margin: '48px auto' }}>
        <ShieldAlert size={36} aria-hidden="true" />
        <h2 style={{ margin: '6px 0', color: 'var(--text)' }}>Access Denied</h2>
        <p style={{ margin: 0 }}>
          Administrator privileges are required to view this section.
        </p>
      </div>
    );
  }

  return <Outlet />;
}
