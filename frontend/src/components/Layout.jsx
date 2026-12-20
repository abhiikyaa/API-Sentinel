import { useState } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  Activity,
  AlertTriangle,
  LayoutDashboard,
  LogOut,
  Menu,
  Server,
  Shield,
  Users,
  X,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';

const TITLE_MAP = {
  '/': 'Dashboard',
  '/endpoints': 'Monitored Endpoints',
  '/incidents': 'Incidents',
  '/admin': 'Admin & Audit Log',
};

export function Layout() {
  const { user, isAdmin, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const pageTitle =
    TITLE_MAP[location.pathname] ||
    (location.pathname.startsWith('/endpoints/') ? 'Endpoint Details' : 'API Sentinel');

  async function handleLogout() {
    await logout();
    navigate('/login', { replace: true });
  }

  return (
    <div className="app-shell">
      {sidebarOpen && (
        <div
          className="sidebar-overlay"
          aria-hidden="true"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      <aside className={`sidebar ${sidebarOpen ? 'open' : ''}`} aria-label="Main navigation">
        <div className="brand">
          <div className="brand-icon" aria-hidden="true">
            <Activity size={19} />
          </div>
          <div>
            <span>API Sentinel</span>
            <span className="brand-sub">Monitoring Console</span>
          </div>
        </div>

        <div className="nav-section">Monitoring</div>
        <NavLink
          to="/"
          end
          className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
          onClick={() => setSidebarOpen(false)}
        >
          <LayoutDashboard size={17} aria-hidden="true" />
          Dashboard
        </NavLink>
        <NavLink
          to="/endpoints"
          className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
          onClick={() => setSidebarOpen(false)}
        >
          <Server size={17} aria-hidden="true" />
          Endpoints
        </NavLink>
        <NavLink
          to="/incidents"
          className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
          onClick={() => setSidebarOpen(false)}
        >
          <AlertTriangle size={17} aria-hidden="true" />
          Incidents
        </NavLink>

        {isAdmin && (
          <>
            <div className="nav-section">Administration</div>
            <NavLink
              to="/admin"
              className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
              onClick={() => setSidebarOpen(false)}
            >
              <Users size={17} aria-hidden="true" />
              Users &amp; Audit
            </NavLink>
          </>
        )}

        <div className="sidebar-footer">
          <div className="user-card">
            <div style={{ minWidth: 0 }}>
              <div className="user-email" title={user?.email}>
                {user?.email}
              </div>
              <div className="user-role">
                <Shield size={11} style={{ verticalAlign: -1, marginRight: 4 }} aria-hidden="true" />
                {isAdmin ? 'Administrator' : 'Standard User'}
              </div>
            </div>
            <button
              type="button"
              className="btn-icon"
              onClick={handleLogout}
              title="Sign out"
              aria-label="Sign out"
            >
              <LogOut size={16} />
            </button>
          </div>
        </div>
      </aside>

      <div className="main-area">
        <header className="topbar">
          <div className="topbar-title">
            <button
              type="button"
              className="btn-icon mobile-menu-btn"
              onClick={() => setSidebarOpen((open) => !open)}
              aria-label="Toggle navigation menu"
            >
              {sidebarOpen ? <X size={19} /> : <Menu size={19} />}
            </button>
            <span>{pageTitle}</span>
          </div>
          <span className="badge badge-info">Session Active</span>
        </header>

        <main className="page-content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
