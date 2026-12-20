const API_BASE = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '');

let cachedCsrfToken = null;
let cachedCsrfHeader = 'X-XSRF-TOKEN';

function readCookie(name) {
  const escaped = name.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const match = document.cookie.match(new RegExp('(?:^|; )' + escaped + '=([^;]*)'));
  return match ? decodeURIComponent(match[1]) : null;
}

export class ApiError extends Error {
  constructor({ status, message, fieldErrors = null, requestId = null, offline = false }) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
    this.requestId = requestId;
    this.offline = offline;
  }
}

export async function ensureCsrfToken(forceRefresh = false) {
  if (!forceRefresh) {
    const cookieToken = readCookie('XSRF-TOKEN');
    if (cookieToken) {
      cachedCsrfToken = cookieToken;
      return { headerName: cachedCsrfHeader, token: cookieToken };
    }
    if (cachedCsrfToken) {
      return { headerName: cachedCsrfHeader, token: cachedCsrfToken };
    }
  }
  const res = await fetch(`${API_BASE}/api/auth/csrf`, {
    method: 'GET',
    credentials: 'include',
    headers: { Accept: 'application/json' },
  });
  if (!res.ok) {
    throw new ApiError({
      status: res.status,
      message: 'Unable to initialize security token',
    });
  }
  const data = await res.json();
  cachedCsrfHeader = data.headerName || 'X-XSRF-TOKEN';
  cachedCsrfToken = readCookie('XSRF-TOKEN') || data.token;
  return { headerName: cachedCsrfHeader, token: cachedCsrfToken };
}

export function clearCsrfCache() {
  cachedCsrfToken = null;
}

async function request(path, options = {}, retriedCsrf = false) {
  const method = (options.method || 'GET').toUpperCase();
  const headers = {
    Accept: 'application/json',
    ...(options.headers || {}),
  };

  if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }

  const isMutating = method !== 'GET' && method !== 'HEAD' && method !== 'OPTIONS';
  if (isMutating) {
    const csrf = await ensureCsrfToken();
    if (csrf?.token) {
      headers[csrf.headerName] = csrf.token;
    }
  }

  let response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      method,
      credentials: 'include',
      headers,
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
    });
  } catch {
    throw new ApiError({
      status: 0,
      message: 'Cannot reach API Sentinel backend. Verify the server is running.',
      offline: true,
    });
  }

  if (response.status === 204) {
    return null;
  }

  let payload = null;
  const contentType = response.headers.get('content-type') || '';
  if (contentType.includes('application/json')) {
    try {
      payload = await response.json();
    } catch {
      payload = null;
    }
  }

  if (!response.ok) {
    // Retry once if CSRF cookie rotated on a fresh session
    if (response.status === 403 && isMutating && !retriedCsrf) {
      clearCsrfCache();
      await ensureCsrfToken(true);
      return request(path, options, true);
    }
    const defaultMsg =
      response.status === 401
        ? 'Authentication required'
        : response.status === 403
          ? 'Access denied'
          : response.status === 404
            ? 'Resource not found'
            : response.status === 429
              ? 'Too many requests. Please slow down.'
              : 'Request failed';

    throw new ApiError({
      status: response.status,
      message: payload?.message || defaultMsg,
      fieldErrors: payload?.fieldErrors || null,
      requestId: payload?.requestId || response.headers.get('X-Request-Id') || null,
    });
  }

  return payload;
}

export const api = {
  getCsrf: () => ensureCsrfToken(true),
  me: () => request('/api/auth/me'),
  login: (email, password) => request('/api/auth/login', { method: 'POST', body: { email, password } }),
  logout: async () => {
    try {
      return await request('/api/auth/logout', { method: 'POST' });
    } finally {
      clearCsrfCache();
    }
  },
  dashboardSummary: () => request('/api/dashboard/summary'),
  listApis: ({ page = 0, size = 20, sortBy = 'createdAt', sortDir = 'desc' } = {}) => {
    const qs = new URLSearchParams({ page, size, sortBy, sortDir });
    return request(`/api/apis?${qs}`);
  },
  getApi: (id) => request(`/api/apis/${encodeURIComponent(id)}`),
  createApi: (body) => request('/api/apis', { method: 'POST', body }),
  updateApi: (id, body) => request(`/api/apis/${encodeURIComponent(id)}`, { method: 'PUT', body }),
  toggleApiEnabled: (id, enabled) =>
    request(`/api/apis/${encodeURIComponent(id)}/enabled`, { method: 'PATCH', body: { enabled } }),
  archiveApi: (id) => request(`/api/apis/${encodeURIComponent(id)}`, { method: 'DELETE' }),
  listChecks: (id, { page = 0, size = 25 } = {}) => {
    const qs = new URLSearchParams({ page, size });
    return request(`/api/apis/${encodeURIComponent(id)}/checks?${qs}`);
  },
  listIncidents: ({ status = '', apiId = '', page = 0, size = 20 } = {}) => {
    const qs = new URLSearchParams({ page, size });
    if (status) qs.set('status', status);
    if (apiId) qs.set('apiId', apiId);
    return request(`/api/incidents?${qs}`);
  },
  getIncident: (id) => request(`/api/incidents/${encodeURIComponent(id)}`),
  createUser: (body) => request('/api/admin/users', { method: 'POST', body }),
  listAuditEvents: ({ page = 0, size = 50 } = {}) => {
    const qs = new URLSearchParams({ page, size });
    return request(`/api/admin/audit-events?${qs}`);
  },
};
