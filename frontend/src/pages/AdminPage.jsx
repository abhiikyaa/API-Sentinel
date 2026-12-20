import { useCallback, useEffect, useState } from 'react';
import { AlertCircle, RefreshCw, UserPlus } from 'lucide-react';
import { api } from '../api/client';
import { formatTimestamp } from '../utils/format';

export function AdminPage() {
  const [audit, setAudit] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 });
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [role, setRole] = useState('USER');
  const [userNotice, setUserNotice] = useState(null);
  const [userError, setUserError] = useState(null);
  const [creating, setCreating] = useState(false);

  const loadAudit = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await api.listAuditEvents({ page, size: 25 });
      setAudit(res);
    } catch (err) {
      setError(err?.message || 'Unable to load audit log');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadAudit();
  }, [loadAudit]);

  async function handleCreateUser(e) {
    e.preventDefault();
    setUserError(null);
    setUserNotice(null);
    if (!email.trim() || password.length < 12) {
      setUserError('Provide a valid email and a password of at least 12 characters.');
      return;
    }
    setCreating(true);
    try {
      const roles = role === 'ADMIN' ? ['ADMIN', 'USER'] : ['USER'];
      const created = await api.createUser({ email: email.trim(), password, roles });
      setUserNotice(`Created user ${created.email} (${created.roles.join(', ')}).`);
      setEmail('');
      setPassword('');
      setRole('USER');
      loadAudit();
    } catch (err) {
      setUserError(err?.message || 'Unable to create user');
    } finally {
      setCreating(false);
    }
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
      <section className="card">
        <div className="card-header">
          <h2 className="card-title">Provision User Account</h2>
        </div>

        {userError && (
          <div className="alert alert-error" role="alert">
            <AlertCircle size={16} aria-hidden="true" />
            <span>{userError}</span>
          </div>
        )}
        {userNotice && (
          <div className="alert alert-success" role="status">
            <span>{userNotice}</span>
          </div>
        )}

        <form onSubmit={handleCreateUser} className="form-grid" noValidate>
          <div className="field">
            <label htmlFor="new-user-email">Email</label>
            <input
              id="new-user-email"
              type="email"
              className="input"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="operator@example.com"
              required
            />
          </div>
          <div className="field">
            <label htmlFor="new-user-role">Role</label>
            <select
              id="new-user-role"
              className="select"
              value={role}
              onChange={(e) => setRole(e.target.value)}
            >
              <option value="USER">USER (own endpoints)</option>
              <option value="ADMIN">ADMIN (full access)</option>
            </select>
          </div>
          <div className="field full">
            <label htmlFor="new-user-password">Initial password (min 12 characters)</label>
            <input
              id="new-user-password"
              type="password"
              className="input"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              minLength={12}
              required
            />
          </div>
          <div className="field full" style={{ flexDirection: 'row', justifyContent: 'flex-end' }}>
            <button type="submit" className="btn btn-primary btn-sm" disabled={creating}>
              <UserPlus size={14} aria-hidden="true" />
              {creating ? 'Creating…' : 'Create User'}
            </button>
          </div>
        </form>
      </section>

      <section className="card">
        <div className="card-header">
          <div>
            <h2 className="card-title">Audit Events</h2>
            <span className="field-hint">{audit.totalElements} event(s)</span>
          </div>
          <button type="button" className="btn btn-secondary btn-sm" onClick={loadAudit}>
            <RefreshCw size={14} aria-hidden="true" />
            Refresh
          </button>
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
            Loading audit log…
          </div>
        ) : (audit.content || []).length === 0 ? (
          <div className="empty-state">No audit events recorded yet.</div>
        ) : (
          <>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>Time</th>
                    <th>Action</th>
                    <th>Actor</th>
                    <th>Resource</th>
                    <th>Metadata</th>
                  </tr>
                </thead>
                <tbody>
                  {audit.content.map((ev) => (
                    <tr key={ev.id}>
                      <td style={{ whiteSpace: 'nowrap' }}>{formatTimestamp(ev.occurredAt)}</td>
                      <td>
                        <span className="badge badge-info mono">{ev.action}</span>
                      </td>
                      <td>{ev.actorEmail || 'system'}</td>
                      <td className="mono" style={{ color: 'var(--text-muted)' }}>
                        {ev.resourceType ? `${ev.resourceType}${ev.resourceId ? ` #${ev.resourceId}` : ''}` : '—'}
                      </td>
                      <td className="mono" style={{ color: 'var(--text-muted)' }}>
                        {ev.safeMetadata || '—'}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="pagination">
              <span>
                Page {audit.page + 1} of {Math.max(1, audit.totalPages)}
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
                  disabled={page + 1 >= audit.totalPages}
                  onClick={() => setPage((p) => p + 1)}
                >
                  Next
                </button>
              </div>
            </div>
          </>
        )}
      </section>
    </div>
  );
}
