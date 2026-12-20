import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  Edit2,
  Pause,
  Play,
  Plus,
  Search,
  Server,
  Trash2,
} from 'lucide-react';
import { api } from '../api/client';
import { StatusBadge } from '../components/StatusBadge';
import { EndpointModal } from '../components/EndpointModal';
import { formatInterval, formatLatency, formatRelative } from '../utils/format';

export function EndpointsPage() {
  const [data, setData] = useState({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 });
  const [page, setPage] = useState(0);
  const [sortBy, setSortBy] = useState('createdAt');
  const [sortDir, setSortDir] = useState('desc');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState(null);
  const [modalEndpoint, setModalEndpoint] = useState(undefined); // undefined=closed, null=create, obj=edit
  const [busyId, setBusyId] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await api.listApis({ page, size: 20, sortBy, sortDir });
      setData(res);
    } catch (err) {
      setError(err?.message || 'Failed to load endpoints');
    } finally {
      setLoading(false);
    }
  }, [page, sortBy, sortDir]);

  useEffect(() => {
    load();
  }, [load]);

  const filteredRows = useMemo(() => {
    const q = search.trim().toLowerCase();
    return (data.content || []).filter((ep) => {
      const effectiveStatus = ep.enabled ? ep.lastStatus : 'DISABLED';
      if (statusFilter !== 'ALL' && effectiveStatus !== statusFilter) return false;
      if (q && !ep.name.toLowerCase().includes(q) && !ep.url.toLowerCase().includes(q)) return false;
      return true;
    });
  }, [data.content, search, statusFilter]);

  async function handleToggle(ep) {
    setBusyId(ep.id);
    setError(null);
    setNotice(null);
    try {
      await api.toggleApiEnabled(ep.id, !ep.enabled);
      setNotice(`Endpoint "${ep.name}" ${ep.enabled ? 'disabled' : 'enabled'}.`);
      await load();
    } catch (err) {
      setError(err?.message || 'Unable to update endpoint status');
    } finally {
      setBusyId(null);
    }
  }

  async function handleArchive(ep) {
    if (!window.confirm(`Archive "${ep.name}"? Monitoring will stop, and history will be preserved.`)) {
      return;
    }
    setBusyId(ep.id);
    setError(null);
    setNotice(null);
    try {
      await api.archiveApi(ep.id);
      setNotice(`Endpoint "${ep.name}" archived.`);
      await load();
    } catch (err) {
      setError(err?.message || 'Unable to archive endpoint');
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div className="card">
      <div className="card-header">
        <div>
          <h2 className="card-title" style={{ fontSize: 17 }}>Monitored Endpoints</h2>
          <span className="field-hint">{data.totalElements} active endpoint(s)</span>
        </div>
        <button type="button" className="btn btn-primary btn-sm" onClick={() => setModalEndpoint(null)}>
          <Plus size={14} aria-hidden="true" />
          Add Endpoint
        </button>
      </div>

      {error && (
        <div className="alert alert-error" role="alert">
          <AlertCircle size={16} aria-hidden="true" style={{ flexShrink: 0, marginTop: 2 }} />
          <span>{error}</span>
        </div>
      )}

      {notice && (
        <div className="alert alert-success" role="status">
          <span>{notice}</span>
        </div>
      )}

      <div className="toolbar">
        <div className="search-box">
          <Search size={15} className="search-icon" aria-hidden="true" />
          <input
            type="search"
            className="input"
            aria-label="Filter endpoints by name or URL"
            placeholder="Filter current page by name or URL…"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>

        <select
          className="select"
          style={{ width: 155 }}
          aria-label="Filter by health status"
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value)}
        >
          <option value="ALL">All statuses</option>
          <option value="HEALTHY">Healthy</option>
          <option value="UNHEALTHY">Unhealthy</option>
          <option value="UNKNOWN">Unknown</option>
          <option value="DISABLED">Disabled</option>
        </select>

        <select
          className="select"
          style={{ width: 165 }}
          aria-label="Sort endpoints"
          value={`${sortBy}:${sortDir}`}
          onChange={(e) => {
            const [f, d] = e.target.value.split(':');
            setSortBy(f);
            setSortDir(d);
            setPage(0);
          }}
        >
          <option value="createdAt:desc">Newest first</option>
          <option value="name:asc">Name (A–Z)</option>
          <option value="lastCheckedAt:desc">Recently checked</option>
          <option value="lastLatencyMs:desc">Highest latency</option>
        </select>
      </div>

      {loading ? (
        <div className="empty-state" role="status">
          <div className="spinner" style={{ margin: '0 auto 10px' }} />
          Loading endpoints…
        </div>
      ) : filteredRows.length === 0 ? (
        <div className="empty-state">
          <Server size={30} aria-hidden="true" />
          <p style={{ margin: '8px 0 0' }}>
            {data.totalElements === 0
              ? 'No endpoints configured yet.'
              : 'No endpoints on this page match your filters.'}
          </p>
        </div>
      ) : (
        <>
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Endpoint</th>
                  <th>Method</th>
                  <th>Status</th>
                  <th>Interval</th>
                  <th>Latency</th>
                  <th>Last Check</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filteredRows.map((ep) => (
                  <tr key={ep.id}>
                    <td>
                      <Link to={`/endpoints/${ep.id}`} style={{ fontWeight: 600 }}>
                        {ep.name}
                      </Link>
                      <div className="url-cell mono" title={ep.url}>
                        {ep.url}
                      </div>
                    </td>
                    <td>
                      <span className="badge badge-info mono">{ep.httpMethod}</span>
                    </td>
                    <td>
                      <StatusBadge status={ep.enabled ? ep.lastStatus : 'DISABLED'} />
                    </td>
                    <td className="mono">{formatInterval(ep.intervalSeconds)}</td>
                    <td className="mono">{formatLatency(ep.lastLatencyMs)}</td>
                    <td style={{ color: 'var(--text-muted)', whiteSpace: 'nowrap' }}>
                      {formatRelative(ep.lastCheckedAt)}
                    </td>
                    <td>
                      <div className="actions-row">
                        <button
                          type="button"
                          className="btn-icon"
                          disabled={busyId === ep.id}
                          onClick={() => handleToggle(ep)}
                          title={ep.enabled ? 'Disable checks' : 'Enable checks'}
                          aria-label={ep.enabled ? `Disable ${ep.name}` : `Enable ${ep.name}`}
                        >
                          {ep.enabled ? <Pause size={15} /> : <Play size={15} />}
                        </button>
                        <button
                          type="button"
                          className="btn-icon"
                          onClick={() => setModalEndpoint(ep)}
                          title="Edit endpoint"
                          aria-label={`Edit ${ep.name}`}
                        >
                          <Edit2 size={15} />
                        </button>
                        <button
                          type="button"
                          className="btn-icon"
                          disabled={busyId === ep.id}
                          onClick={() => handleArchive(ep)}
                          title="Archive endpoint"
                          aria-label={`Archive ${ep.name}`}
                        >
                          <Trash2 size={15} />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="pagination">
            <span>
              Page {data.page + 1} of {Math.max(1, data.totalPages)}
            </span>
            <div className="actions-row">
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                disabled={page <= 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
              >
                Previous
              </button>
              <button
                type="button"
                className="btn btn-secondary btn-sm"
                disabled={page + 1 >= data.totalPages}
                onClick={() => setPage((p) => p + 1)}
              >
                Next
              </button>
            </div>
          </div>
        </>
      )}

      {modalEndpoint !== undefined && (
        <EndpointModal
          endpoint={modalEndpoint}
          onClose={() => setModalEndpoint(undefined)}
          onSaved={() => {
            const wasEdit = Boolean(modalEndpoint);
            setModalEndpoint(undefined);
            setNotice(wasEdit ? 'Endpoint updated.' : 'Endpoint registered.');
            load();
          }}
        />
      )}
    </div>
  );
}
