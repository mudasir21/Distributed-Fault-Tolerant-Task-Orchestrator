import React from 'react';
import { Zap } from 'lucide-react';
import { useEventStream } from './hooks/useEventStream';
import MetricCards from './components/MetricCards';
import ThroughputChart from './components/ThroughputChart';
import TaskFeed from './components/TaskFeed';
import WorkerHeatmap from './components/WorkerHeatmap';
import ControlCenter from './components/ControlCenter';

export default function App() {
  const { connected, tasks, metrics } = useEventStream();

  return (
    <div className="app-container">
      {/* Header */}
      <header className="app-header">
        <div className="app-title">
          <Zap size={28} style={{ color: '#3b82f6' }} />
          <div>
            <h1>Task Orchestrator</h1>
            <div className="subtitle">Distributed Fault-Tolerant Processing Engine</div>
          </div>
        </div>
        <div className="connection-status">
          <span className={`connection-dot ${connected ? '' : 'disconnected'}`} />
          {connected ? 'Live' : 'Reconnecting...'}
        </div>
      </header>

      {/* Metric Cards */}
      <MetricCards metrics={metrics} />

      {/* Throughput Chart */}
      <div style={{ marginBottom: 24 }}>
        <ThroughputChart tasks={tasks} />
      </div>

      {/* Task Feed + Worker Heatmap */}
      <div className="dashboard-grid">
        <TaskFeed tasks={tasks} />
        <WorkerHeatmap metrics={metrics} />
      </div>

      {/* Control Center */}
      <ControlCenter />
    </div>
  );
}
