import React, { useState } from 'react';
import { motion } from 'framer-motion';
import { Gamepad2, CheckCircle, XCircle, Clock, Layers, Zap } from 'lucide-react';
import { submitTask } from '../hooks/useEventStream';

export default function ControlCenter() {
  const [loadingStates, setLoadingStates] = useState({});

  const handleSubmit = async (type, count = 1, buttonKey) => {
    setLoadingStates(prev => ({ ...prev, [buttonKey]: true }));
    try {
      await submitTask(type, count);
    } catch (err) {
      console.error('Submit failed:', err);
    } finally {
      setTimeout(() => {
        setLoadingStates(prev => ({ ...prev, [buttonKey]: false }));
      }, 400);
    }
  };

  const buttons = [
    {
      key: 'success',
      label: 'Simulate Success',
      icon: CheckCircle,
      className: 'success',
      type: 'SIMULATE_SUCCESS',
      count: 1,
    },
    {
      key: 'failure',
      label: 'Simulate Failure',
      icon: XCircle,
      className: 'failure',
      type: 'SIMULATE_FAILURE',
      count: 1,
    },
    {
      key: 'latency',
      label: 'Simulate Latency',
      icon: Clock,
      className: 'latency',
      type: 'SIMULATE_LATENCY',
      count: 1,
    },
    {
      key: 'batch10',
      label: 'Batch × 10',
      icon: Layers,
      className: 'batch',
      type: 'SIMULATE_SUCCESS',
      count: 10,
    },
    {
      key: 'burst50',
      label: 'Burst × 50',
      icon: Zap,
      className: 'batch',
      type: 'SIMULATE_SUCCESS',
      count: 50,
    },
  ];

  return (
    <div className="control-center">
      <div className="panel-header">
        <h2><Gamepad2 size={18} /> Control Center</h2>
        <span className="panel-badge">Submit Tasks</span>
      </div>

      <div className="control-buttons">
        {buttons.map((btn, index) => {
          const Icon = btn.icon;
          const isLoading = loadingStates[btn.key];

          return (
            <motion.button
              key={btn.key}
              className={`control-btn ${btn.className}`}
              onClick={() => handleSubmit(btn.type, btn.count, btn.key)}
              disabled={isLoading}
              whileTap={{ scale: 0.97 }}
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ delay: index * 0.06, duration: 0.3 }}
            >
              {isLoading ? <span className="spinner" /> : <Icon size={16} />}
              {btn.label}
            </motion.button>
          );
        })}
      </div>
    </div>
  );
}
