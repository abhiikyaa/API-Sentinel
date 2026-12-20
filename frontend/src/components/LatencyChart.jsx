import { Activity } from 'lucide-react';
import { formatTimestamp } from '../utils/format';

export function LatencyChart({ checks }) {
  if (!checks || checks.length === 0) {
    return (
      <div className="empty-state" style={{ padding: '28px 16px' }}>
        <Activity size={24} aria-hidden="true" />
        <div>No latency samples recorded yet.</div>
      </div>
    );
  }

  // Chronological order (oldest -> newest)
  const points = [...checks].reverse();
  const values = points.map((c) => Number(c.responseTimeMs) || 0);
  const maxVal = Math.max(...values, 10);
  const minVal = Math.min(...values);
  const avgVal = Math.round(values.reduce((a, b) => a + b, 0) / values.length);

  const width = 760;
  const height = 210;
  const padLeft = 48;
  const padRight = 16;
  const padTop = 18;
  const padBottom = 26;
  const innerW = width - padLeft - padRight;
  const innerH = height - padTop - padBottom;

  const coords = points.map((c, idx) => {
    const x = padLeft + (points.length === 1 ? innerW / 2 : (idx / (points.length - 1)) * innerW);
    const y = padTop + innerH - ((Number(c.responseTimeMs) || 0) / maxVal) * innerH;
    return { x, y, check: c };
  });

  const linePath = coords.map((p, i) => `${i === 0 ? 'M' : 'L'} ${p.x.toFixed(1)} ${p.y.toFixed(1)}`).join(' ');
  const areaPath =
    `${linePath} L ${coords[coords.length - 1].x.toFixed(1)} ${(padTop + innerH).toFixed(1)} ` +
    `L ${coords[0].x.toFixed(1)} ${(padTop + innerH).toFixed(1)} Z`;

  const yTicks = [0, 0.5, 1].map((ratio) => ({
    val: Math.round(maxVal * ratio),
    y: padTop + innerH - ratio * innerH,
  }));

  return (
    <div className="chart-wrap">
      <svg
        viewBox={`0 0 ${width} ${height}`}
        width="100%"
        role="img"
        aria-label="Response time latency chart in milliseconds"
      >
        <defs>
          <linearGradient id="latencyGrad" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#3b82f6" stopOpacity="0.32" />
            <stop offset="100%" stopColor="#3b82f6" stopOpacity="0.02" />
          </linearGradient>
        </defs>

        {yTicks.map((t) => (
          <g key={t.val}>
            <line
              x1={padLeft}
              x2={width - padRight}
              y1={t.y}
              y2={t.y}
              stroke="#1e293b"
              strokeDasharray={t.val === 0 ? undefined : '3 4'}
            />
            <text
              x={padLeft - 8}
              y={t.y + 4}
              textAnchor="end"
              fill="#64748b"
              fontSize="11"
            >
              {t.val}ms
            </text>
          </g>
        ))}

        {coords.length > 1 && <path d={areaPath} fill="url(#latencyGrad)" />}
        {coords.length > 1 && (
          <path d={linePath} fill="none" stroke="#3b82f6" strokeWidth="2.2" strokeLinejoin="round" />
        )}

        {coords.map(({ x, y, check }) => {
          const isHealthy = check.status === 'HEALTHY';
          return (
            <circle
              key={check.id}
              cx={x}
              cy={y}
              r={4}
              fill={isHealthy ? '#10b981' : '#ef4444'}
              stroke="#0b1019"
              strokeWidth="1.5"
            >
              <title>
                {`${check.status} • ${check.responseTimeMs} ms • HTTP ${check.httpStatusCode ?? '—'} • ${formatTimestamp(check.checkedAt)}`}
              </title>
            </circle>
          );
        })}

        <text x={padLeft} y={height - 6} fill="#64748b" fontSize="10.5">
          {formatTimestamp(points[0].checkedAt)}
        </text>
        {points.length > 1 && (
          <text x={width - padRight} y={height - 6} textAnchor="end" fill="#64748b" fontSize="10.5">
            {formatTimestamp(points[points.length - 1].checkedAt)}
          </text>
        )}
      </svg>

      <div className="chart-meta">
        <span>Samples: <strong>{points.length}</strong></span>
        <span>Min: <strong>{minVal} ms</strong></span>
        <span>Avg: <strong>{avgVal} ms</strong></span>
        <span>Max: <strong>{maxVal} ms</strong></span>
      </div>
    </div>
  );
}
