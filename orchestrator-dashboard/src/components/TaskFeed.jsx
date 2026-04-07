import React from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import { ScrollText } from 'lucide-react';
import StatusBadge from './StatusBadge';

function formatTimeAgo(timestamp) {
  if (!timestamp) return '--';
  const seconds = Math.floor((Date.now() - new Date(timestamp).getTime()) / 1000);
  if (seconds < 0) return 'just now';
  if (seconds < 60) return `${seconds}s ago`;
  if (seconds < 3600) return `${Math.floor(seconds / 60)}m ago`;
  return `${Math.floor(seconds / 3600)}h ago`;
}

function shortId(id) {
  if (!id) return '---';
  return id.substring(0, 8);
}

function formatType(type) {
  if (!type) return '';
  return type.replace('SIMULATE_', '').toLowerCase();
}

export default function TaskFeed({ tasks }) {
  return (
    <div className="panel">
      <div className="panel-header">
        <h2><ScrollText size={18} /> Live Task Feed</h2>
        <span className="panel-badge">{tasks.length} tasks</span>
      </div>

      <div className="task-feed">
        {tasks.length === 0 ? (
          <div className="empty-state">
            <div className="empty-icon">📋</div>
            <p>No tasks yet. Use the Control Center to submit tasks.</p>
          </div>
        ) : (
          <AnimatePresence initial={false}>
            {tasks.map((task) => (
              <motion.div
                key={task.id}
                className="task-item"
                layout
                initial={{ opacity: 0, x: -30, height: 0 }}
                animate={{ opacity: 1, x: 0, height: 'auto' }}
                exit={{ opacity: 0, x: 30, height: 0 }}
                transition={{ duration: 0.3, ease: 'easeOut' }}
              >
                <span className="task-id">#{shortId(task.id)}</span>
                <span className="task-type">{formatType(task.type)}</span>
                <StatusBadge status={task.status} />
                <span className="task-meta">
                  {task.retryCount > 0 && (
                    <span style={{ color: '#f97316', marginRight: 8 }}>
                      ⟳{task.retryCount}
                    </span>
                  )}
                  {formatTimeAgo(task.createdAt)}
                </span>
              </motion.div>
            ))}
          </AnimatePresence>
        )}
      </div>
    </div>
  );
}
