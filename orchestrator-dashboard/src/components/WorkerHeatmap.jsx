import React from 'react';
import { motion } from 'framer-motion';
import { Flame } from 'lucide-react';

export default function WorkerHeatmap({ metrics }) {
  const workers = metrics?.activeWorkers || {};
  const entries = Object.entries(workers);
  const maxCount = entries.length > 0
    ? Math.max(...entries.map(([, count]) => count), 1)
    : 1;

  return (
    <div className="panel">
      <div className="panel-header">
        <h2><Flame size={18} /> Worker Heatmap</h2>
        <span className="panel-badge">{entries.length} workers</span>
      </div>

      <div className="worker-grid">
        {entries.length === 0 ? (
          <div className="worker-empty">
            <p style={{ opacity: 0.5, fontSize: '2rem', marginBottom: 8 }}>👷</p>
            <p>No active workers processing tasks</p>
          </div>
        ) : (
          entries.map(([name, count], index) => {
            const pct = (count / maxCount) * 100;
            const shortName = name.length > 14
              ? `${name.substring(0, 6)}…${name.slice(-4)}`
              : name;

            return (
              <motion.div
                key={name}
                className="worker-row"
                initial={{ opacity: 0, x: -20 }}
                animate={{ opacity: 1, x: 0 }}
                transition={{ delay: index * 0.05, duration: 0.3 }}
              >
                <span className="worker-name" title={name}>{shortName}</span>
                <div className="worker-bar-track">
                  <motion.div
                    className="worker-bar-fill"
                    initial={{ width: 0 }}
                    animate={{ width: `${pct}%` }}
                    transition={{ duration: 0.6, ease: 'easeOut' }}
                  />
                </div>
                <span className="worker-count">{count}</span>
              </motion.div>
            );
          })
        )}
      </div>
    </div>
  );
}
