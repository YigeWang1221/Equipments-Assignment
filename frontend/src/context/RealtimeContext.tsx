import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react';
import { Client, IMessage } from '@stomp/stompjs';
import { RealtimeEvent, RealtimeTopic, ToastItem } from '../types';
import { useAuth } from './AuthContext';

const TOPICS: RealtimeTopic[] = [
  '/topic/borrows',
  '/topic/equipment',
  '/topic/exports',
  '/topic/media',
];

type TopicHandler = (event: RealtimeEvent) => void;

interface RealtimeContextValue {
  connected: boolean;
  lastEvent: RealtimeEvent | null;
  events: RealtimeEvent[];
  toasts: ToastItem[];
  subscribe: (topic: RealtimeTopic, handler: TopicHandler) => () => void;
  notify: (
    title: string,
    message: string,
    variant?: ToastItem['variant']
  ) => void;
  dismissToast: (id: string) => void;
  emitLocalEvent: (
    topic: RealtimeTopic,
    type: string,
    message: string,
    payload?: Record<string, unknown>
  ) => void;
}

const RealtimeContext = createContext<RealtimeContextValue | undefined>(undefined);

function buildWsUrl(): string {
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${protocol}//${window.location.host}/ws`;
}

export const RealtimeProvider: React.FC<{ children: React.ReactNode }> = ({
  children,
}) => {
  const { user, isAuthenticated } = useAuth();
  const [connected, setConnected] = useState(false);
  const [lastEvent, setLastEvent] = useState<RealtimeEvent | null>(null);
  const [events, setEvents] = useState<RealtimeEvent[]>([]);
  const [toasts, setToasts] = useState<ToastItem[]>([]);

  const listenersRef = useRef<Map<RealtimeTopic, Set<TopicHandler>>>(new Map());

  const dismissToast = useCallback((id: string) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  const notify = useCallback(
    (title: string, message: string, variant: ToastItem['variant'] = 'info') => {
      const id = `toast-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
      const item: ToastItem = {
        id,
        title,
        message,
        variant,
        timestamp: new Date().toISOString(),
      };
      setToasts((prev) => [item, ...prev].slice(0, 5));
      window.setTimeout(() => {
        setToasts((prev) => prev.filter((t) => t.id !== id));
      }, 4500);
    },
    []
  );

  const dispatchEvent = useCallback(
    (event: RealtimeEvent) => {
      setLastEvent(event);
      setEvents((prev) => [event, ...prev].slice(0, 40));

      const handlers = listenersRef.current.get(event.topic);
      if (handlers) {
        handlers.forEach((fn) => {
          try {
            fn(event);
          } catch {
            // isolate subscriber errors
          }
        });
      }

      const topicLabel = event.topic.replace('/topic/', '').toUpperCase();
      notify(`STOMP · ${topicLabel}`, event.message, 'info');
    },
    [notify]
  );

  const emitLocalEvent = useCallback(
    (
      topic: RealtimeTopic,
      type: string,
      message: string,
      payload?: Record<string, unknown>
    ) => {
      const evt: RealtimeEvent = {
        id: `evt-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
        topic,
        type,
        message,
        payload,
        timestamp: new Date().toISOString(),
      };
      dispatchEvent(evt);
    },
    [dispatchEvent]
  );

  const subscribe = useCallback(
    (topic: RealtimeTopic, handler: TopicHandler) => {
      let set = listenersRef.current.get(topic);
      if (!set) {
        set = new Set();
        listenersRef.current.set(topic, set);
      }
      set.add(handler);
      return () => {
        set?.delete(handler);
      };
    },
    []
  );

  useEffect(() => {
    if (!isAuthenticated) {
      setConnected(false);
      return;
    }

    const client = new Client({
      brokerURL: buildWsUrl(),
      connectHeaders: user?.token
        ? { Authorization: `Bearer ${user.token}` }
        : {},
      reconnectDelay: 5000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      debug: () => {
        // silence noisy console logs in production
      },
      onConnect: () => {
        setConnected(true);
        TOPICS.forEach((topic) => {
          client.subscribe(topic, (msg: IMessage) => {
            let parsed: Record<string, unknown> = {};
            try {
              parsed = JSON.parse(msg.body) as Record<string, unknown>;
            } catch {
              parsed = { raw: msg.body };
            }
            const evt: RealtimeEvent = {
              id: `stomp-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`,
              topic,
              type: String(parsed.type || parsed.event || 'UPDATE'),
              message: String(
                parsed.message ||
                  parsed.summary ||
                  `Live update received on ${topic}`
              ),
              payload: parsed,
              timestamp: String(parsed.timestamp || new Date().toISOString()),
            };
            dispatchEvent(evt);
          });
        });
      },
      onStompError: () => {
        setConnected(false);
      },
      onWebSocketClose: () => {
        setConnected(false);
      },
      onWebSocketError: () => {
        setConnected(false);
      },
    });

    client.activate();

    return () => {
      setConnected(false);
      void client.deactivate();
    };
  }, [isAuthenticated, user?.token, dispatchEvent]);

  const value = useMemo<RealtimeContextValue>(
    () => ({
      connected,
      lastEvent,
      events,
      toasts,
      subscribe,
      notify,
      dismissToast,
      emitLocalEvent,
    }),
    [
      connected,
      lastEvent,
      events,
      toasts,
      subscribe,
      notify,
      dismissToast,
      emitLocalEvent,
    ]
  );

  return (
    <RealtimeContext.Provider value={value}>
      {children}
    </RealtimeContext.Provider>
  );
};

export function useRealtime(): RealtimeContextValue {
  const ctx = useContext(RealtimeContext);
  if (!ctx) {
    throw new Error('useRealtime must be used inside RealtimeProvider');
  }
  return ctx;
}
