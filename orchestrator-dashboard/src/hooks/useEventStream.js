import { useState, useEffect, useRef, useCallback } from 'react';

const API_BASE = 'http://localhost:8080/api';

/**
 * SSE hook — connects to the backend event stream and dispatches events
 * to the appropriate state handlers.
 */
export function useEventStream() {
  const [connected, setConnected] = useState(false);
  const [tasks, setTasks] = useState([]);
  const [metrics, setMetrics] = useState(null);
  const eventSourceRef = useRef(null);
  const reconnectTimeoutRef = useRef(null);

  const connect = useCallback(() => {
    if (eventSourceRef.current) {
      eventSourceRef.current.close();
    }

    const source = new EventSource(`${API_BASE}/events/stream`);
    eventSourceRef.current = source;

    source.addEventListener('CONNECTED', () => {
      setConnected(true);
      console.log('[SSE] Connected to event stream');
    });

    // Task lifecycle events
    const taskEventTypes = [
      'TASK_CREATED', 'TASK_PROCESSING', 'TASK_COMPLETED',
      'TASK_RETRY_SCHEDULED', 'TASK_REQUEUED', 'TASK_DEAD_LETTER'
    ];

    taskEventTypes.forEach(type => {
      source.addEventListener(type, (e) => {
        try {
          const data = JSON.parse(e.data);
          setTasks(prev => {
            // Update existing task or prepend new one
            const existing = prev.findIndex(t => t.id === data.id);
            if (existing >= 0) {
              const updated = [...prev];
              updated[existing] = { ...data, _eventType: type, _timestamp: Date.now() };
              return updated;
            }
            return [{ ...data, _eventType: type, _timestamp: Date.now() }, ...prev].slice(0, 200);
          });
        } catch (err) {
          console.error('[SSE] Failed to parse task event:', err);
        }
      });
    });

    // Metrics update
    source.addEventListener('METRICS_UPDATE', (e) => {
      try {
        setMetrics(JSON.parse(e.data));
      } catch (err) {
        console.error('[SSE] Failed to parse metrics:', err);
      }
    });

    source.onerror = () => {
      setConnected(false);
      source.close();
      console.warn('[SSE] Disconnected. Reconnecting in 3s...');
      reconnectTimeoutRef.current = setTimeout(connect, 3000);
    };
  }, []);

  useEffect(() => {
    connect();
    return () => {
      if (eventSourceRef.current) eventSourceRef.current.close();
      if (reconnectTimeoutRef.current) clearTimeout(reconnectTimeoutRef.current);
    };
  }, [connect]);

  // Initial data load via REST
  useEffect(() => {
    fetch(`${API_BASE}/tasks`)
      .then(r => r.json())
      .then(data => {
        setTasks(data.map(t => ({ ...t, _eventType: 'INITIAL', _timestamp: Date.now() })));
      })
      .catch(err => console.warn('[REST] Failed to load initial tasks:', err));

    fetch(`${API_BASE}/metrics`)
      .then(r => r.json())
      .then(setMetrics)
      .catch(err => console.warn('[REST] Failed to load initial metrics:', err));
  }, []);

  return { connected, tasks, metrics };
}

/**
 * Submit a task to the backend.
 */
export async function submitTask(type, count = 1) {
  const response = await fetch(`${API_BASE}/tasks`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ type, count })
  });

  if (!response.ok) {
    throw new Error(`Failed to submit task: ${response.statusText}`);
  }

  return response.json();
}

/**
 * Retry a dead-letter task.
 */
export async function retryTask(taskId) {
  const response = await fetch(`${API_BASE}/tasks/${taskId}/retry`, {
    method: 'POST'
  });

  if (!response.ok) {
    throw new Error(`Failed to retry task: ${response.statusText}`);
  }

  return response.json();
}
