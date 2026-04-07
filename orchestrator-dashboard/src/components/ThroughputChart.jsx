import React, { useState, useEffect, useRef } from 'react';
import { AreaChart, Area, XAxis, YAxis, Tooltip, ResponsiveContainer } from 'recharts';
import { BarChart3 } from 'lucide-react';

export default function ThroughputChart({ tasks }) {
  const [chartData, setChartData] = useState([]);
  const intervalRef = useRef(null);

  // Build time-series data from task completion timestamps
  useEffect(() => {
    const buildData = () => {
      const now = Date.now();
      const bucketCount = 30; // 30 buckets
      const bucketSizeMs = 10000; // 10 seconds each = 5 minutes total
      const buckets = Array.from({ length: bucketCount }, (_, i) => ({
        time: new Date(now - (bucketCount - 1 - i) * bucketSizeMs)
          .toLocaleTimeString([], { minute: '2-digit', second: '2-digit' }),
        completed: 0,
        failed: 0,
      }));

      tasks.forEach(task => {
        const ts = task.completedAt || task.updatedAt;
        if (!ts) return;
        const taskTime = new Date(ts).getTime();
        const bucketIndex = Math.floor((taskTime - (now - bucketCount * bucketSizeMs)) / bucketSizeMs);

        if (bucketIndex >= 0 && bucketIndex < bucketCount) {
          if (task.status === 'COMPLETED') {
            buckets[bucketIndex].completed++;
          } else if (task.status === 'DEAD_LETTER') {
            buckets[bucketIndex].failed++;
          }
        }
      });

      setChartData(buckets);
    };

    buildData();
    intervalRef.current = setInterval(buildData, 5000);
    return () => clearInterval(intervalRef.current);
  }, [tasks]);

  const CustomTooltip = ({ active, payload, label }) => {
    if (!active || !payload?.length) return null;
    return (
      <div style={{
        background: '#1a1f2e',
        border: '1px solid rgba(255,255,255,0.1)',
        borderRadius: 8,
        padding: '10px 14px',
        fontSize: '0.78rem',
        fontFamily: 'var(--font-mono)',
      }}>
        <div style={{ color: '#94a3b8', marginBottom: 4 }}>{label}</div>
        {payload.map((p, i) => (
          <div key={i} style={{ color: p.color }}>
            {p.name}: {p.value}
          </div>
        ))}
      </div>
    );
  };

  return (
    <div className="panel">
      <div className="panel-header">
        <h2><BarChart3 size={18} /> Throughput (5 min)</h2>
      </div>
      <div className="chart-container">
        <ResponsiveContainer width="100%" height="100%">
          <AreaChart data={chartData} margin={{ top: 8, right: 8, bottom: 0, left: -20 }}>
            <defs>
              <linearGradient id="gradCompleted" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor="#10b981" stopOpacity={0.3} />
                <stop offset="100%" stopColor="#10b981" stopOpacity={0} />
              </linearGradient>
              <linearGradient id="gradFailed" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor="#ef4444" stopOpacity={0.3} />
                <stop offset="100%" stopColor="#ef4444" stopOpacity={0} />
              </linearGradient>
            </defs>
            <XAxis
              dataKey="time"
              tick={{ fill: '#64748b', fontSize: 10 }}
              axisLine={{ stroke: 'rgba(255,255,255,0.06)' }}
              tickLine={false}
              interval="preserveStartEnd"
            />
            <YAxis
              allowDecimals={false}
              tick={{ fill: '#64748b', fontSize: 10 }}
              axisLine={false}
              tickLine={false}
            />
            <Tooltip content={<CustomTooltip />} />
            <Area
              type="monotone"
              dataKey="completed"
              name="Completed"
              stroke="#10b981"
              strokeWidth={2}
              fill="url(#gradCompleted)"
            />
            <Area
              type="monotone"
              dataKey="failed"
              name="Failed"
              stroke="#ef4444"
              strokeWidth={2}
              fill="url(#gradFailed)"
            />
          </AreaChart>
        </ResponsiveContainer>
      </div>
    </div>
  );
}
