import React from 'react';

const STATUS_CONFIG = {
  PENDING:         { label: 'Pending',    icon: '○', color: '#6b7280' },
  QUEUED:          { label: 'Queued',     icon: '◆', color: '#3b82f6' },
  PROCESSING:      { label: 'Processing', icon: '●', color: '#f59e0b' },
  COMPLETED:       { label: 'Completed',  icon: '✓', color: '#10b981' },
  RETRY_SCHEDULED: { label: 'Retrying',   icon: '⟳', color: '#f97316' },
  DEAD_LETTER:     { label: 'Dead Letter', icon: '✕', color: '#ef4444' },
};

export default function StatusBadge({ status }) {
  const config = STATUS_CONFIG[status] || { label: status, icon: '?', color: '#6b7280' };

  return (
    <span className={`status-badge ${status}`}>
      <span>{config.icon}</span>
      {config.label}
    </span>
  );
}
