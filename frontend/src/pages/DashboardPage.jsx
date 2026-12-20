import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Activity,
  AlertCircle,
  AlertTriangle,
  CheckCircle2,
  PauseCircle,
  Plus,
  RefreshCw,
  Server,
} from 'lucide-react';
import { api } from '../api/client';
import { StatusBadge } from '../components/StatusBadge';
import { EndpointModal } from '../components/EndpointModal';
import { formatLatency, formatRelative } from '../utils/format';

export function DashboardPage() {
  const [summary, setSummary] = useState(null);
  const [endpoints, setEndpoints] = useState([]);
  const [openIncidents, setOpenIncidents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [showCreate, setShowCreate] = useState(false);

  const load = useCallback(async () => {
    setError(null);
    try {
      const [sumData, epData, incData] = await Promise.all([
        api.dashboardSummary(),
        api.listApis({ page: 0, size: 8, sortBy: 'lastCheckedAt', sortDir: 'desc' }),
        api.listIncidents({ status: 'OPEN', page: 0, size: 5 }),
      ]);
      setSummary(sumData);
      setEndpoints(epData?.content || []);
      setOpenIncidents(incData?.content || []);
    } catch (err) {
      setError(err?.message || 'Unable to load dashboard data');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
    const timer = setInterval(load, 30_000);
    return () => clearInterval(timer);
  }, [load]);

  if (loading) {
    return (
      <div className="empty-state" role="status">
        <div className="spinner" style={{ margin: '0 auto 12px' }} />
        Loading dashboard…
      </div>
    );
  }

  return (
    <div>
      {error && (
        <div className="alert alert-error" role="alert">
          <AlertCircle size={16} aria-hidden="true" style={{ flexShrink: 0, marginTop: 2 }} />
          <span>{error}</span>
        </div>
      )}

      <div className="card-header" style={{ marginBottom: 16 }}>
        <div>
          <h2 className="card-title" style={{ fontSize: 18 }}>Overview</h2>
          <span className="field-hint">Auto-refreshes every 30 seconds</span>
        </div>
        <div className="actions-row">
          <button type="button" className="btn btn-secondary btn-sm" onClick={load}>
            <RefreshCw size={14} aria-hidden="true" />
            Refresh
          </button>
          <button type="button" className="btn btn-primary btn-sm" onClick={() => setShowCreate(true)}>
            <Plus size={14} aria-hidden="true" />
            Add Endpoint
          </button>
        </div>
      </div>

      <section className="stats-grid" aria-label="Monitoring summary">
        <div className="stat-card">
          <div className="stat-top">
            <span>Total Endpoints</span>
            <Server size={16} aria-hidden="true" />
          </div>
          <div className="stat-value">{summary?.totalEndpoints ?? 0}</div>
          <div className="stat-sub">{summary?.unknownEndpoints ?? 0} awaiting first check</div>
        </div>

        <div className="stat-card">
          <div className="stat-top">
            <span>Healthy</span>
            <CheckCircle2 size={16} color="#10b981" aria-hidden="true" />
          </div>
          <div className="stat-value" style={{ color: '#34d399' }}>
            {summary?.healthyEndpoints ?? 0}
          </div>
          <div className="stat-sub">Passing configured policy</div>
        </div>

        <div className="stat-card">
          <div className="stat-top">
            <span>Unhealthy</span>
            <AlertTriangle size={16} color="#ef4444" aria-hidden="true" />
          </div>
          <div className="stat-value" style={{ color: '#f87171' }}>
            {summary?.unhealthyEndpoints ?? 0}
          </div>
          <div className="stat-sub">{summary?.openIncidents ?? 0} open incidents</div>
        </div>

        <div className="stat-card">
          <div className="stat-top">
            <span>Disabled</span>
            <PauseCircle size={16} aria-hidden="true" />
          </div>
          <div className="stat-value">{summary?.disabledEndpoints ?? 0}</div>
          <div className="stat-sub">{summary?.resolvedIncidents ?? 0} resolved incidents</div>
        </div>
      </section>

      <div className="detail-grid">
        <section className="card">
          <div className="card-header">
            <h3 className="card-title">Recent Endpoints</h3>
            <Link to="/endpoints" className="btn btn-secondary btn-sm">
              View all
            </Link>
          </div>
          {endpoints.length === 0 ? (
            <div className="empty-state">
              <Activity size={28} aria-hidden="true" />
              <p style={{ margin: '6px 0 12px' }}>No endpoints registered yet.</p>
              <button type="button" className="btn btn-primary btn-sm" onClick={() => setShowCreate(true)}>
                <Plus size={14} aria-hidden="true" />
                Register first endpoint
              </button>
            </div>
          ) : (
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>Name</th>
                    <th>Status</th>
                    <th>Latency</th>
                    <th>Last Check</th>
                  </tr>
                </thead>
                <tbody>
                  {endpoints.map((ep) => (
                    <tr key={ep.id}>
                      <td>
                        <Link to={`/endpoints/${ep.id}`} style={{ fontWeight: 500 }}>
                          {ep.name}
                        </Link>
                        <div className="url-cell mono" title={ep.url}>
                          {ep.url}
                        </div>
                      </td>
                      <td>
                        <StatusBadge status={ep.enabled ? ep.lastStatus : 'DISABLED'} />
                      </td>
                      <td className="mono">{formatLatency(ep.lastLatencyMs)}</td>
                      <td style={{ color: 'var(--text-muted)', whiteSpace: 'nowrap' }}>
                        {formatRelative(ep.lastCheckedAt)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        <section className="card">
          <div className="card-header">
            <h3 className="card-title">Open Incidents</h3>
            <Link to="/incidents" className="btn btn-secondary btn-sm">
              View all
            </Link>
          </div>
          {openIncidents.length === 0 ? (
            <div className="empty-state" style={{ padding: '32px 16px' }}>
              <CheckCircle2 size={28} color="#10b981" aria-hidden="true" />
              <p style={{ margin: '8px 0 0' }}>All monitored endpoints are clear.</p>
            </div>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
              {openIncidents.map((inc) => (
                <Link
                  key={inc.id}
                  to={`/endpoints/${inc.apiId}`}
                  style={{
                    display: 'block',
                    padding: '11px 12px',
                    borderRadius: 8,
                    border: '1px solid rgba(239, 68, 68, 0.25)',
                    background: 'rgba(239, 68, 68, 0.06)',
                    textDecoration: 'none',
                  }}
                >
                  <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
                    <span style={{ color: 'var(--text)', fontWeight: 600 }}>{inc.apiName}</span>
                    <StatusBadge status={inc.status} />
                  </div>
                  <div style={{ fontSize: 12.5, color: '#fca5a5', marginTop: 4 }}>
                    {inc.failureDetails || inc.title}
                  </div>
                  <div className="field-hint" style={{ marginTop: 4 }}>
                    Started {formatRelative(inc.startedAt)} • {inc.failureCount} failure(s)
                  </div>
                </Link>
              ))}
            </div>
          )}
        </section>
      </div>

      {showCreate && (
        <EndpointModal
          endpoint={null}
          onClose={() => setShowCreate(false)}
          onSaved={() => {
            setShowCreate(false);
            load();
          }}
        />
      )}
    </div>
  );
}
