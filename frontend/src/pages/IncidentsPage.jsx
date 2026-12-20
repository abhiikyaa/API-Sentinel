import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertCircle, CheckCircle2, RefreshCw, X } from 'lucide-react';
import { api } from '../api/client';
import { StatusBadge } from '../components/StatusBadge';
import { formatDurationBetween, formatTimestamp } from '../utils/format';

export function IncidentsPage() {
  const [data, setData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 });
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [selected, setSelected] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await api.listIncidents({ status: statusFilter, page, size: 20 });
      setData(res);
    } catch (err) {
      setError(err?.message || 'Unable to load incidents');
    } finally {
      setLoading(false);
    }
  }, [statusFilter, page]);

  useEffect(() => {
    load();
  }, [load]);

  return (
    <div className="card">
      <div className="card-header">
        <div>
          <h2 className="card-title" style={{ fontSize: 17 }}>Incidents</h2>
          <span className="field-hint">{data.totalElements} incident record(s)</span>
        </div>
        <div className="actions-row">
          <select
            className="select"
            style={{ width: 155 }}
            aria-label="Filter incidents by status"
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setPage(0);
            }}
          >
            <option value="">All statuses</option>
            <option value="OPEN">Open</option>
            <option value="RESOLVED">Resolved</option>
          </select>
          <button type="button" className="btn btn-secondary btn-sm" onClick={load}>
            <RefreshCw size={14} aria-hidden="true" />
            Refresh
          </button>
        </div>
      </div>

      {error && (
        <div className="alert alert-error" role="alert">
          <AlertCircle size={16} aria-hidden="true" />
          <span>{error}</span>
        </div>
      )}

      {loading ? (
        <div className="empty-state" role="status">
          <div className="spinner" style={{ margin: '0 auto 10px' }} />
          Loading incidents…
        </div>
      ) : (data.content || []).length === 0 ? (
        <div className="empty-state">
          <CheckCircle2 size={30} color="#10b981" aria-hidden="true" />
          <p style={{ margin: '8px 0 0' }}>No matching incidents found.</p>
        </div>
      ) : (
        <>
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Status</th>
                  <th>Endpoint</th>
                  <th>Failure Summary</th>
                  <th>Count</th>
                  <th>Started</th>
                  <th>Duration</th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((inc) => (
                  <tr
                    key={inc.id}
                    onClick={() => setSelected(inc)}
                    style={{ cursor: 'pointer' }}
                  >
                    <td><StatusBadge status={inc.status} /></td>
                    <td>
                      <Link
                        to={`/endpoints/${inc.apiId}`}
                        onClick={(e) => e.stopPropagation()}
                        style={{ fontWeight: 600 }}
                      >
                        {inc.apiName}
                      </Link>
                    </td>
                    <td style={{ color: 'var(--text-muted)', maxWidth: 320 }}>
                      {inc.failureDetails || inc.title}
                    </td>
                    <td className="mono">{inc.failureCount}</td>
                    <td style={{ whiteSpace: 'nowrap' }}>{formatTimestamp(inc.startedAt)}</td>
                    <td className="mono">{formatDurationBetween(inc.startedAt, inc.resolvedAt)}</td>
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

      {selected && (
        <div
          className="modal-backdrop"
          role="dialog"
          aria-modal="true"
          aria-labelledby="inc-detail-title"
          onClick={(e) => {
            if (e.target === e.currentTarget) setSelected(null);
          }}
        >
          <div className="modal">
            <div className="modal-header">
              <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                <h2 id="inc-detail-title">Incident #{selected.id}</h2>
                <StatusBadge status={selected.status} />
              </div>
              <button type="button" className="btn-icon" onClick={() => setSelected(null)} aria-label="Close">
                <X size={18} />
              </button>
            </div>

            <div className="kv-grid">
              <div style={{ gridColumn: '1 / -1' }}>
                <div className="kv-label">Endpoint</div>
                <div className="kv-value">
                  <Link to={`/endpoints/${selected.apiId}`}>{selected.apiName}</Link>
                </div>
              </div>
              <div style={{ gridColumn: '1 / -1' }}>
                <div className="kv-label">Failure Summary</div>
                <div className="kv-value">{selected.failureDetails || selected.title}</div>
              </div>
              <div>
                <div className="kv-label">Started At</div>
                <div className="kv-value">{formatTimestamp(selected.startedAt)}</div>
              </div>
              <div>
                <div className="kv-label">Last Failure</div>
                <div className="kv-value">{formatTimestamp(selected.lastFailureAt)}</div>
              </div>
              <div>
                <div className="kv-label">Resolved At</div>
                <div className="kv-value">{formatTimestamp(selected.resolvedAt)}</div>
              </div>
              <div>
                <div className="kv-label">Consecutive Failures</div>
                <div className="kv-value mono">{selected.failureCount}</div>
              </div>
            </div>

            <div className="modal-footer">
              <button type="button" className="btn btn-secondary" onClick={() => setSelected(null)}>
                Close
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
