import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { AlertCircle, ArrowLeft, Edit2, Pause, Play, RefreshCw, Trash2 } from 'lucide-react';
import { api } from '../api/client';
import { StatusBadge } from '../components/StatusBadge';
import { LatencyChart } from '../components/LatencyChart';
import { EndpointModal } from '../components/EndpointModal';
import {
  formatDurationBetween,
  formatInterval,
  formatLatency,
  formatTimestamp,
} from '../utils/format';

export function EndpointDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();

  const [endpoint, setEndpoint] = useState(null);
  const [checksPage, setChecksPage] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 });
  const [incidents, setIncidents] = useState([]);
  const [checkPageIdx, setCheckPageIdx] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [showEdit, setShowEdit] = useState(false);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    setError(null);
    try {
      const [ep, ch, inc] = await Promise.all([
        api.getApi(id),
        api.listChecks(id, { page: checkPageIdx, size: 25 }),
        api.listIncidents({ apiId: id, page: 0, size: 10 }),
      ]);
      setEndpoint(ep);
      setChecksPage(ch);
      setIncidents(inc?.content || []);
    } catch (err) {
      setError(err?.message || 'Unable to load endpoint details');
    } finally {
      setLoading(false);
    }
  }, [id, checkPageIdx]);

  useEffect(() => {
    load();
  }, [load]);

  async function handleToggle() {
    if (!endpoint) return;
    setBusy(true);
    try {
      const updated = await api.toggleApiEnabled(endpoint.id, !endpoint.enabled);
      setEndpoint(updated);
    } catch (err) {
      setError(err?.message || 'Unable to toggle endpoint');
    } finally {
      setBusy(false);
    }
  }

  async function handleArchive() {
    if (!endpoint) return;
    if (!window.confirm(`Archive "${endpoint.name}"? Monitoring will stop and history will remain preserved.`)) {
      return;
    }
    setBusy(true);
    try {
      await api.archiveApi(endpoint.id);
      navigate('/endpoints', { replace: true });
    } catch (err) {
      setError(err?.message || 'Unable to archive endpoint');
      setBusy(false);
    }
  }

  if (loading) {
    return (
      <div className="empty-state" role="status">
        <div className="spinner" style={{ margin: '0 auto 10px' }} />
        Loading endpoint details…
      </div>
    );
  }

  if (!endpoint) {
    return (
      <div className="card">
        <div className="alert alert-error" role="alert">
          <AlertCircle size={16} aria-hidden="true" />
          <span>{error || 'Endpoint not found'}</span>
        </div>
        <Link to="/endpoints" className="btn btn-secondary btn-sm">
          <ArrowLeft size={14} aria-hidden="true" />
          Back to Endpoints
        </Link>
      </div>
    );
  }

  return (
    <div>
      <div className="card-header" style={{ marginBottom: 16 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 12, flexWrap: 'wrap' }}>
          <Link to="/endpoints" className="btn btn-secondary btn-sm" aria-label="Back to endpoints">
            <ArrowLeft size={14} aria-hidden="true" />
            Back
          </Link>
          <h2 className="card-title" style={{ fontSize: 19 }}>{endpoint.name}</h2>
          <StatusBadge status={endpoint.enabled ? endpoint.lastStatus : 'DISABLED'} />
        </div>

        <div className="actions-row">
          <button type="button" className="btn btn-secondary btn-sm" onClick={load}>
            <RefreshCw size={14} aria-hidden="true" />
            Refresh
          </button>
          <button type="button" className="btn btn-secondary btn-sm" disabled={busy} onClick={handleToggle}>
            {endpoint.enabled ? <Pause size={14} /> : <Play size={14} />}
            {endpoint.enabled ? 'Disable' : 'Enable'}
          </button>
          <button type="button" className="btn btn-secondary btn-sm" onClick={() => setShowEdit(true)}>
            <Edit2 size={14} aria-hidden="true" />
            Edit
          </button>
          <button type="button" className="btn btn-danger btn-sm" disabled={busy} onClick={handleArchive}>
            <Trash2 size={14} aria-hidden="true" />
            Archive
          </button>
        </div>
      </div>

      {error && (
        <div className="alert alert-error" role="alert">
          <AlertCircle size={16} aria-hidden="true" />
          <span>{error}</span>
        </div>
      )}

      <section className="card" style={{ marginBottom: 16 }}>
        <div className="kv-grid">
          <div style={{ gridColumn: '1 / -1' }}>
            <div className="kv-label">Target URL</div>
            <div className="kv-value mono">{endpoint.url}</div>
          </div>
          <div>
            <div className="kv-label">Method</div>
            <div className="kv-value mono">{endpoint.httpMethod}</div>
          </div>
          <div>
            <div className="kv-label">Interval / Timeout</div>
            <div className="kv-value mono">
              {formatInterval(endpoint.intervalSeconds)} / {endpoint.timeoutMs} ms
            </div>
          </div>
          <div>
            <div className="kv-label">Expected Status</div>
            <div className="kv-value mono">{endpoint.expectedStatusCodes}</div>
          </div>
          <div>
            <div className="kv-label">Last Latency</div>
            <div className="kv-value mono">{formatLatency(endpoint.lastLatencyMs)}</div>
          </div>
          <div>
            <div className="kv-label">Last HTTP Status</div>
            <div className="kv-value mono">{endpoint.lastHttpStatus ?? '—'}</div>
          </div>
          <div>
            <div className="kv-label">Last Checked</div>
            <div className="kv-value">{formatTimestamp(endpoint.lastCheckedAt)}</div>
          </div>
        </div>
      </section>

      <section className="card" style={{ marginBottom: 16 }}>
        <div className="card-header">
          <h3 className="card-title">Response Time History</h3>
          <span className="field-hint">Recent {checksPage.content?.length || 0} samples</span>
        </div>
        <LatencyChart checks={checksPage.content || []} />
      </section>

      <section className="card" style={{ marginBottom: 16 }}>
        <div className="card-header">
          <h3 className="card-title">Incident History</h3>
        </div>
        {incidents.length === 0 ? (
          <div className="empty-state" style={{ padding: '20px 12px' }}>
            No incidents recorded for this endpoint.
          </div>
        ) : (
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Status</th>
                  <th>Details</th>
                  <th>Failures</th>
                  <th>Started</th>
                  <th>Duration</th>
                </tr>
              </thead>
              <tbody>
                {incidents.map((inc) => (
                  <tr key={inc.id}>
                    <td><StatusBadge status={inc.status} /></td>
                    <td>{inc.failureDetails || inc.title}</td>
                    <td className="mono">{inc.failureCount}</td>
                    <td style={{ whiteSpace: 'nowrap' }}>{formatTimestamp(inc.startedAt)}</td>
                    <td className="mono">{formatDurationBetween(inc.startedAt, inc.resolvedAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="card">
        <div className="card-header">
          <h3 className="card-title">Health Check Log</h3>
          <span className="field-hint">{checksPage.totalElements} total checks</span>
        </div>
        {(checksPage.content || []).length === 0 ? (
          <div className="empty-state" style={{ padding: '24px 12px' }}>
            Waiting for the first scheduled health check.
          </div>
        ) : (
          <>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>Timestamp</th>
                    <th>Status</th>
                    <th>HTTP</th>
                    <th>Latency</th>
                    <th>Category</th>
                    <th>Details</th>
                  </tr>
                </thead>
                <tbody>
                  {checksPage.content.map((chk) => (
                    <tr key={chk.id}>
                      <td style={{ whiteSpace: 'nowrap' }}>{formatTimestamp(chk.checkedAt)}</td>
                      <td><StatusBadge status={chk.status} /></td>
                      <td className="mono">{chk.httpStatusCode ?? '—'}</td>
                      <td className="mono">{formatLatency(chk.responseTimeMs)}</td>
                      <td className="mono" style={{ color: 'var(--text-muted)' }}>
                        {chk.errorCategory || '—'}
                      </td>
                      <td style={{ color: 'var(--text-muted)' }}>
                        {chk.sanitizedErrorMessage || '—'}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="pagination">
              <span>
                Page {checksPage.page + 1} of {Math.max(1, checksPage.totalPages)}
              </span>
              <div className="actions-row">
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  disabled={checkPageIdx <= 0}
                  onClick={() => setCheckPageIdx((p) => Math.max(0, p - 1))}
                >
                  Previous
                </button>
                <button
                  type="button"
                  className="btn btn-secondary btn-sm"
                  disabled={checkPageIdx + 1 >= checksPage.totalPages}
                  onClick={() => setCheckPageIdx((p) => p + 1)}
                >
                  Next
                </button>
              </div>
            </div>
          </>
        )}
      </section>

      {showEdit && (
        <EndpointModal
          endpoint={endpoint}
          onClose={() => setShowEdit(false)}
          onSaved={() => {
            setShowEdit(false);
            load();
          }}
        />
      )}
    </div>
  );
}
