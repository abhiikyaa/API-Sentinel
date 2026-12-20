export function StatusBadge({ status }) {
  const normalized = (status || 'UNKNOWN').toUpperCase();
  const variantMap = {
    HEALTHY: 'badge-healthy',
    RESOLVED: 'badge-resolved',
    UNHEALTHY: 'badge-unhealthy',
    OPEN: 'badge-open',
    DISABLED: 'badge-disabled',
    UNKNOWN: 'badge-unknown',
  };
  const cls = variantMap[normalized] || 'badge-unknown';
  return (
    <span className={`badge ${cls}`} role="status">
      <span className="badge-dot" aria-hidden="true" />
      {normalized}
    </span>
  );
}
