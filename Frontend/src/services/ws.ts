import type {WsClientEvent, WsServerEvent} from '../shared/types';
import {getAuthToken} from './api';

type EventHandler = (event: WsServerEvent) => void;
type StatusHandler = (connected: boolean) => void;

export class ConnectlySocketClient {
  private ws: WebSocket | null = null;
  private listeners = new Set<EventHandler>();
  private statusListeners = new Set<StatusHandler>();
  private reconnectTimer: number | null = null;
  private pingTimer: number | null = null;
  private attempts = 0;
  private intentionalClose = false;
  private pendingQueue: WsClientEvent[] = [];

  private buildUrl(): string {
    const custom = import.meta.env.VITE_SPRING_WS_URL;
    if (custom) return custom;
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    return `${protocol}//${window.location.host}/ws`;
  }

  connect() {
    if (this.ws && (this.ws.readyState === WebSocket.OPEN || this.ws.readyState === WebSocket.CONNECTING)) {
      return;
    }
    this.intentionalClose = false;
    try {
      this.ws = new WebSocket(this.buildUrl());
    } catch {
      this.scheduleReconnect();
      return;
    }

    this.ws.onopen = () => {
      this.attempts = 0;
      const token = getAuthToken();
      if (token) {
        this.rawSend({type: 'auth', token});
      }
      this.notifyStatus(true);
      this.flushQueue();
      this.startHeartbeat();
    };

    this.ws.onmessage = (msg) => {
      try {
        const event = JSON.parse(String(msg.data)) as WsServerEvent;
        if (event.type === 'pong') return;
        for (const listener of this.listeners) {
          listener(event);
        }
      } catch {
        // Ignore malformed frame
      }
    };

    this.ws.onclose = () => {
      this.stopHeartbeat();
      this.notifyStatus(false);
      this.ws = null;
      if (!this.intentionalClose) {
        this.scheduleReconnect();
      }
    };

    this.ws.onerror = () => {
      this.ws?.close();
    };
  }

  disconnect() {
    this.intentionalClose = true;
    this.stopHeartbeat();
    if (this.reconnectTimer !== null) {
      window.clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
    this.pendingQueue = [];
    if (this.ws) {
      this.ws.close();
      this.ws = null;
    }
    this.notifyStatus(false);
  }

  send(event: WsClientEvent): boolean {
    if (this.ws && this.ws.readyState === WebSocket.OPEN) {
      this.rawSend(event);
      return true;
    }
    if (event.type === 'message:send') {
      this.pendingQueue.push(event);
    }
    return false;
  }

  onEvent(handler: EventHandler): () => void {
    this.listeners.add(handler);
    return () => this.listeners.delete(handler);
  }

  onStatus(handler: StatusHandler): () => void {
    this.statusListeners.add(handler);
    return () => this.statusListeners.delete(handler);
  }

  private rawSend(event: WsClientEvent) {
    if (this.ws && this.ws.readyState === WebSocket.OPEN) {
      this.ws.send(JSON.stringify(event));
    }
  }

  private flushQueue() {
    const copy = [...this.pendingQueue];
    this.pendingQueue = [];
    for (const ev of copy) {
      this.rawSend(ev);
    }
  }

  private notifyStatus(connected: boolean) {
    for (const s of this.statusListeners) {
      s(connected);
    }
  }

  private startHeartbeat() {
    this.stopHeartbeat();
    this.pingTimer = window.setInterval(() => {
      this.rawSend({type: 'ping'});
    }, 25_000);
  }

  private stopHeartbeat() {
    if (this.pingTimer !== null) {
      window.clearInterval(this.pingTimer);
      this.pingTimer = null;
    }
  }

  private scheduleReconnect() {
    if (this.reconnectTimer !== null) return;
    const delay = Math.min(1000 * Math.pow(1.6, this.attempts), 12_000);
    this.attempts += 1;
    this.reconnectTimer = window.setTimeout(() => {
      this.reconnectTimer = null;
      this.connect();
    }, delay);
  }
}

export const socketClient = new ConnectlySocketClient();
