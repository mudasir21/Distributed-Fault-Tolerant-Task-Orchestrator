import React from 'react';
import { motion } from 'framer-motion';
import { Activity, AlertTriangle, Inbox, Users, Skull } from 'lucide-react';

const CARDS = [
  {
    key: 'throughput',
    className: 'throughput',
    icon: Activity,
    getValue: (m) => m?.throughputPerMinute ?? 0,
    suffix: '/min',
    label: 'Throughput',
  },
  {
    key: 'failure',
    className: 'failure',
    icon: AlertTriangle,
    getValue: (m) => m?.failureRatePercent ?? 0,
    suffix: '%',
    label: 'Failure Rate',
  },
  {
    key: 'queue',
    className: 'queue',
    icon: Inbox,
    getValue: (m) => m?.queueDepth ?? 0,
    suffix: '',
    label: 'Queue Depth',
  },
  {
    key: 'workers',
    className: 'workers',
    icon: Users,
    getValue: (m) => m?.activeWorkers ? Object.keys(m.activeWorkers).length : 0,
    suffix: '',
    label: 'Active Workers',
  },
  {
    key: 'deadletter',
    className: 'deadletter',
    icon: Skull,
    getValue: (m) => m?.deadLetterCount ?? 0,
    suffix: '',
    label: 'Dead Letters',
  },
];

export default function MetricCards({ metrics }) {
  return (
    <div className="metrics-grid">
      {CARDS.map((card, index) => {
        const Icon = card.icon;
        const value = card.getValue(metrics);

        return (
          <motion.div
            key={card.key}
            className={`metric-card ${card.className}`}
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: index * 0.08, duration: 0.4 }}
          >
            <div className="metric-icon">
              <Icon size={20} />
            </div>
            <motion.div
              className="metric-value"
              key={value}
              initial={{ scale: 1.1 }}
              animate={{ scale: 1 }}
              transition={{ duration: 0.2 }}
            >
              {typeof value === 'number' && !Number.isInteger(value)
                ? value.toFixed(1)
                : value}
              {card.suffix && <span style={{ fontSize: '0.5em', opacity: 0.7 }}>{card.suffix}</span>}
            </motion.div>
            <div className="metric-label">{card.label}</div>
          </motion.div>
        );
      })}
    </div>
  );
}
