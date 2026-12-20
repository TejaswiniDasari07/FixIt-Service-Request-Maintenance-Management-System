const PRIORITY_META = {
  LOW: { icon: '▽', label: 'LOW', desc: 'Neutral' },
  MEDIUM: { icon: '●', label: 'MEDIUM', desc: 'Informational' },
  HIGH: { icon: '▲', label: 'HIGH', desc: 'Warning' },
  CRITICAL: { icon: '⚠', label: 'CRITICAL', desc: 'Urgent' }
};

export default function PriorityBadge({ priority }) {
  const key = (priority || 'MEDIUM').toUpperCase();
  const meta = PRIORITY_META[key] || PRIORITY_META.MEDIUM;

  return (
    <span
      className={`priority ${key.toLowerCase()}`}
      title={`Priority: ${meta.label} (${meta.desc})`}
      aria-label={`Priority ${meta.label} (${meta.desc})`}
    >
      <span aria-hidden="true" style={{ marginRight: 4 }}>
        {meta.icon}
      </span>
      {meta.label}
    </span>
  );
}
