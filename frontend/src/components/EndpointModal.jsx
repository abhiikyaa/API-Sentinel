import { useEffect, useState } from 'react';
import { AlertCircle, X } from 'lucide-react';
import { api } from '../api/client';

const INITIAL_FORM = {
  name: '',
  url: '',
  httpMethod: 'GET',
  intervalSeconds: 60,
  timeoutMs: 5000,
  expectedStatusCodes: '200-299',
  expectedBodySubstring: '',
  enabled: true,
};

export function EndpointModal({ endpoint, onClose, onSaved }) {
  const isEdit = Boolean(endpoint);
  const [form, setForm] = useState(INITIAL_FORM);
  const [fieldErrors, setFieldErrors] = useState({});
  const [formError, setFormError] = useState(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (endpoint) {
      setForm({
        name: endpoint.name || '',
        url: endpoint.url || '',
        httpMethod: endpoint.httpMethod || 'GET',
        intervalSeconds: endpoint.intervalSeconds ?? 60,
        timeoutMs: endpoint.timeoutMs ?? 5000,
        expectedStatusCodes: endpoint.expectedStatusCodes || '200-299',
        expectedBodySubstring: endpoint.expectedBodySubstring || '',
        enabled: endpoint.enabled !== false,
      });
    } else {
      setForm(INITIAL_FORM);
    }
    setFieldErrors({});
    setFormError(null);
  }, [endpoint]);

  useEffect(() => {
    function onKeyDown(e) {
      if (e.key === 'Escape') onClose();
    }
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [onClose]);

  function update(key, value) {
    setForm((prev) => ({ ...prev, [key]: value }));
    if (fieldErrors[key]) {
      setFieldErrors((prev) => {
        const next = { ...prev };
        delete next[key];
        return next;
      });
    }
  }

  function validateClient() {
    const errs = {};
    if (!form.name.trim()) errs.name = 'Endpoint name is required';
    if (form.name.trim().length > 120) errs.name = 'Max 120 characters';
    if (!form.url.trim()) {
      errs.url = 'URL is required';
    } else if (!/^https?:\/\/.+/i.test(form.url.trim())) {
      errs.url = 'URL must start with http:// or https://';
    }
    const interval = Number(form.intervalSeconds);
    if (!Number.isInteger(interval) || interval < 30 || interval > 86400) {
      errs.intervalSeconds = 'Must be an integer between 30 and 86400 seconds';
    }
    const timeout = Number(form.timeoutMs);
    if (!Number.isInteger(timeout) || timeout < 500 || timeout > 15000) {
      errs.timeoutMs = 'Must be an integer between 500 and 15000 ms';
    }
    return errs;
  }

  async function handleSubmit(e) {
    e.preventDefault();
    setFormError(null);
    const clientErrors = validateClient();
    if (Object.keys(clientErrors).length > 0) {
      setFieldErrors(clientErrors);
      return;
    }

    const payload = {
      name: form.name.trim(),
      url: form.url.trim(),
      httpMethod: form.httpMethod,
      intervalSeconds: Number(form.intervalSeconds),
      timeoutMs: Number(form.timeoutMs),
      expectedStatusCodes: form.expectedStatusCodes.trim() || '200-299',
      expectedBodySubstring: form.expectedBodySubstring.trim() || null,
      enabled: Boolean(form.enabled),
    };

    setSaving(true);
    try {
      const saved = isEdit
        ? await api.updateApi(endpoint.id, payload)
        : await api.createApi(payload);
      onSaved(saved);
    } catch (err) {
      if (err?.fieldErrors) {
        setFieldErrors(err.fieldErrors);
      }
      setFormError(err?.message || 'Failed to save endpoint');
    } finally {
      setSaving(false);
    }
  }

  return (
    <div
      className="modal-backdrop"
      role="dialog"
      aria-modal="true"
      aria-labelledby="endpoint-modal-title"
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="modal">
        <div className="modal-header">
          <h2 id="endpoint-modal-title">{isEdit ? 'Edit Monitored Endpoint' : 'Register Endpoint'}</h2>
          <button type="button" className="btn-icon" onClick={onClose} aria-label="Close modal">
            <X size={18} />
          </button>
        </div>

        {formError && (
          <div className="alert alert-error" role="alert">
            <AlertCircle size={16} aria-hidden="true" style={{ flexShrink: 0, marginTop: 2 }} />
            <span>{formError}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} noValidate>
          <div className="form-grid">
            <div className="field full">
              <label htmlFor="ep-name">Endpoint name</label>
              <input
                id="ep-name"
                type="text"
                className={`input ${fieldErrors.name ? 'has-error' : ''}`}
                value={form.name}
                onChange={(e) => update('name', e.target.value)}
                placeholder="e.g. Payments Health API"
                maxLength={120}
                required
              />
              {fieldErrors.name && <span className="field-error">{fieldErrors.name}</span>}
            </div>

            <div className="field full">
              <label htmlFor="ep-url">Target URL</label>
              <input
                id="ep-url"
                type="url"
                className={`input mono ${fieldErrors.url ? 'has-error' : ''}`}
                value={form.url}
                onChange={(e) => update('url', e.target.value)}
                placeholder="https://api.example.com/health"
                maxLength={2048}
                required
              />
              {fieldErrors.url ? (
                <span className="field-error">{fieldErrors.url}</span>
              ) : (
                <span className="field-hint">
                  Only approved HTTP/HTTPS hosts on permitted ports are accepted (SSRF protection active).
                </span>
              )}
            </div>

            <div className="field">
              <label htmlFor="ep-method">HTTP method</label>
              <select
                id="ep-method"
                className="select"
                value={form.httpMethod}
                onChange={(e) => update('httpMethod', e.target.value)}
              >
                <option value="GET">GET</option>
                <option value="HEAD">HEAD</option>
              </select>
              {fieldErrors.httpMethod && <span className="field-error">{fieldErrors.httpMethod}</span>}
            </div>

            <div className="field">
              <label htmlFor="ep-status">Expected HTTP status</label>
              <input
                id="ep-status"
                type="text"
                className={`input mono ${fieldErrors.expectedStatusCodes ? 'has-error' : ''}`}
                value={form.expectedStatusCodes}
                onChange={(e) => update('expectedStatusCodes', e.target.value)}
                placeholder="200-299 or 200,204"
                maxLength={100}
              />
              {fieldErrors.expectedStatusCodes && (
                <span className="field-error">{fieldErrors.expectedStatusCodes}</span>
              )}
            </div>

            <div className="field">
              <label htmlFor="ep-interval">Check interval (seconds)</label>
              <input
                id="ep-interval"
                type="number"
                min={30}
                max={86400}
                className={`input ${fieldErrors.intervalSeconds ? 'has-error' : ''}`}
                value={form.intervalSeconds}
                onChange={(e) => update('intervalSeconds', e.target.value)}
              />
              {fieldErrors.intervalSeconds ? (
                <span className="field-error">{fieldErrors.intervalSeconds}</span>
              ) : (
                <span className="field-hint">30 – 86,400 seconds</span>
              )}
            </div>

            <div className="field">
              <label htmlFor="ep-timeout">Timeout (ms)</label>
              <input
                id="ep-timeout"
                type="number"
                min={500}
                max={15000}
                className={`input ${fieldErrors.timeoutMs ? 'has-error' : ''}`}
                value={form.timeoutMs}
                onChange={(e) => update('timeoutMs', e.target.value)}
              />
              {fieldErrors.timeoutMs ? (
                <span className="field-error">{fieldErrors.timeoutMs}</span>
              ) : (
                <span className="field-hint">500 – 15,000 ms</span>
              )}
            </div>

            <div className="field full">
              <label htmlFor="ep-body">Expected response body substring (optional, GET only)</label>
              <input
                id="ep-body"
                type="text"
                className="input mono"
                value={form.expectedBodySubstring}
                onChange={(e) => update('expectedBodySubstring', e.target.value)}
                placeholder='e.g. "status":"UP"'
                maxLength={255}
              />
            </div>

            <div className="field full">
              <label className="checkbox-row">
                <input
                  type="checkbox"
                  checked={form.enabled}
                  onChange={(e) => update('enabled', e.target.checked)}
                />
                <span>Enable scheduled health checks immediately</span>
              </label>
            </div>
          </div>

          <div className="modal-footer">
            <button type="button" className="btn btn-secondary" onClick={onClose} disabled={saving}>
              Cancel
            </button>
            <button type="submit" className="btn btn-primary" disabled={saving}>
              {saving ? 'Saving…' : isEdit ? 'Save Changes' : 'Register Endpoint'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
