import { Client, type IMessage, type StompSubscription } from '@stomp/stompjs';
import type { WebSocketEvent } from '../types/common.types';

export type WsConnectionStatus = 'disconnected' | 'connecting' | 'connected' | 'reconnecting';

type StatusListener = (status: WsConnectionStatus) => void;

function resolveWsUrl(): string {
  const configured = import.meta.env.VITE_WS_URL as string | undefined;
  if (configured && configured.trim().length > 0) {
    return configured;
  }
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${protocol}//${window.location.host}/ws`;
}

class WebSocketClientService {
  private client: Client | null = null;
  private status: WsConnectionStatus = 'disconnected';
  private statusListeners = new Set<StatusListener>();
  private activeToken: string | null = null;
  private pendingSubscriptions = new Map<
    string,
    { destination: string; callback: (event: WebSocketEvent<unknown>) => void; sub?: StompSubscription }
  >();

  getStatus(): WsConnectionStatus {
    return this.status;
  }

  onStatusChange(listener: StatusListener): () => void {
    this.statusListeners.add(listener);
    listener(this.status);
    return () => {
      this.statusListeners.delete(listener);
    };
  }

  private setStatus(next: WsConnectionStatus): void {
    this.status = next;
    this.statusListeners.forEach((listener) => listener(next));
  }

  connect(token: string): void {
    if (this.client && this.activeToken === token && (this.client.active || this.client.connected)) {
      return;
    }

    this.disconnect();
    this.activeToken = token;
    this.setStatus('connecting');

    const client = new Client({
      brokerURL: resolveWsUrl(),
      connectHeaders: {
        Authorization: `Bearer ${token}`,
      },
      reconnectDelay: 2500,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      onConnect: () => {
        this.setStatus('connected');
        this.pendingSubscriptions.forEach((entry) => {
          entry.sub = client.subscribe(entry.destination, (msg: IMessage) => {
            try {
              const parsed = JSON.parse(msg.body) as WebSocketEvent<unknown>;
              entry.callback(parsed);
            } catch {
              // Ignore malformed message frames
            }
          });
        });
      },
      onStompError: () => {
        this.setStatus('reconnecting');
      },
      onWebSocketClose: () => {
        if (this.client?.active) {
          this.setStatus('reconnecting');
        } else {
          this.setStatus('disconnected');
        }
      },
    });

    this.client = client;
    client.activate();
  }

  disconnect(): void {
    this.pendingSubscriptions.forEach((entry) => {
      entry.sub?.unsubscribe();
      entry.sub = undefined;
    });
    if (this.client) {
      void this.client.deactivate();
      this.client = null;
    }
    this.activeToken = null;
    this.setStatus('disconnected');
  }

  subscribe<T>(destination: string, onEvent: (event: WebSocketEvent<T>) => void): () => void {
    const key = `${destination}::${Math.random().toString(36).slice(2)}`;
    const wrapped = (event: WebSocketEvent<unknown>) => onEvent(event as WebSocketEvent<T>);
    const entry: {
      destination: string;
      callback: (event: WebSocketEvent<unknown>) => void;
      sub?: StompSubscription;
    } = {
      destination,
      callback: wrapped,
    };

    if (this.client?.connected) {
      entry.sub = this.client.subscribe(destination, (msg: IMessage) => {
        try {
          const parsed = JSON.parse(msg.body) as WebSocketEvent<unknown>;
          wrapped(parsed);
        } catch {
          // Ignore malformed frames
        }
      });
    }

    this.pendingSubscriptions.set(key, entry);

    return () => {
      const stored = this.pendingSubscriptions.get(key);
      stored?.sub?.unsubscribe();
      this.pendingSubscriptions.delete(key);
    };
  }

  publish(destination: string, body: unknown = {}): void {
    if (!this.client?.connected) return;
    this.client.publish({
      destination,
      body: JSON.stringify(body),
    });
  }
}

export const wsClient = new WebSocketClientService();
