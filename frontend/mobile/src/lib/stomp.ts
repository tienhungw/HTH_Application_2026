import { Client, type IFrame, type IMessage, type StompSubscription } from '@stomp/stompjs';
import { config } from '@/constants/config';
import { normalizeIsoFractions } from '@/utils/vnTime';
import { refreshTokens } from './api-client';
import { appEvents } from './events';
import { storage } from './storage';

/**
 * STOMP qua WebSocket thuần (APP_SPEC 1.4). File DUY NHẤT import @stomp/stompjs; dùng cho /ws/running (E5) và
 * /ws/social (giai đoạn 7).
 * - URL = EXPO_PUBLIC_WS_URL + path (nginx → api-gateway → service), không SockJS.
 * - Khung CONNECT gửi Authorization: Bearer <accessToken> đọc từ lib/storage lúc kết nối.
 * - Heartbeat 10 giây hai chiều.
 * - Tự kết nối lại, chờ 1 → 2 → 5 → 10 giây (giữ 10 giây); kết nối lại xong thì SUBSCRIBE lại mọi kênh đang đăng ký.
 * - STOMP ERROR do token (hết hạn / sai) → refreshTokens() của api-client (dùng chung, một lần) rồi kết nối lại;
 *   refresh hỏng → xóa token, phát 'sessionExpired' (đăng xuất).
 * - ERROR "SESSION_REPLACED" hoặc đóng mã 4001 → xóa token, phát 'sessionReplaced', KHÔNG kết nối lại.
 * Mỗi lần thử dùng một Client mới (tắt tự kết nối lại của thư viện) để tự quản lịch chờ và trạng thái.
 */
export type StompPath = '/ws/running' | '/ws/social';
export type StompState = 'connecting' | 'connected' | 'reconnecting' | 'closed';
export type MessageHandler = (body: unknown, raw: string) => void;

export type StompConnection = {
  connect: () => void;
  disconnect: () => void;
  subscribe: (destination: string, handler: MessageHandler) => () => void;
  publish: (destination: string, body: unknown) => void;
  onStateChange: (listener: (state: StompState) => void) => () => void;
  getState: () => StompState;
};

export type StompOptions = {
  /** Thay WebSocket (test dùng lớp giả). */
  webSocketFactory?: () => WebSocket;
  /** Lịch chờ kết nối lại (ms). */
  reconnectDelays?: readonly number[];
  heartbeatMs?: number;
};

export const RECONNECT_DELAYS_MS = [1000, 2000, 5000, 10000] as const;
export const HEARTBEAT_MS = 10_000;
export const SESSION_REPLACED_CLOSE_CODE = 4001;
const SESSION_REPLACED = 'SESSION_REPLACED';
const AUTH_ERROR = /token|unauthori[sz]ed|401|expired/i;

/** Parse JSON an toàn: khung hỏng → undefined, không ném lỗi. */
export function parseJson(text: string): unknown {
  try {
    return JSON.parse(normalizeIsoFractions(text));
  } catch {
    return undefined;
  }
}

export function createStompConnection(path: StompPath, options: StompOptions = {}): StompConnection {
  const delays = options.reconnectDelays ?? RECONNECT_DELAYS_MS;
  const heartbeat = options.heartbeatMs ?? HEARTBEAT_MS;
  const handlers = new Map<string, Set<MessageHandler>>();
  const live = new Map<string, StompSubscription>();
  const listeners = new Set<(state: StompState) => void>();

  let client: Client | null = null;
  let state: StompState = 'closed';
  let wanted = false;
  let attempt = 0;
  let timer: ReturnType<typeof setTimeout> | null = null;
  let everConnected = false;

  const setState = (next: StompState) => {
    if (next !== state) {
      state = next;
      listeners.forEach((l) => l(next));
    }
  };

  const dispatch = (destination: string, message: IMessage) => {
    const body = parseJson(message.body);
    handlers.get(destination)?.forEach((h) => {
      try {
        h(body, message.body);
      } catch {
        // một handler lỗi không làm hỏng kết nối
      }
    });
  };

  const subscribeLive = (destination: string) => {
    if (client?.connected && !live.has(destination)) {
      live.set(
        destination,
        client.subscribe(destination, (m) => dispatch(destination, m)),
      );
    }
  };

  const teardown = () => {
    if (timer) {
      clearTimeout(timer);
      timer = null;
    }
    live.clear();
    const old = client;
    client = null;
    if (old) {
      old.onWebSocketClose = () => undefined;
      old.onStompError = () => undefined;
      void old.deactivate();
    }
  };

  const stopForGood = (replaced: boolean) => {
    wanted = false;
    teardown();
    setState('closed');
    if (replaced) {
      void storage.clearTokens().then(() => appEvents.emit('sessionReplaced'));
    }
  };

  const scheduleReconnect = () => {
    if (!wanted || timer) {
      return;
    }
    const delay = delays[Math.min(attempt, delays.length - 1)] ?? 10_000;
    attempt += 1;
    setState('reconnecting');
    timer = setTimeout(() => {
      timer = null;
      open();
    }, delay);
  };

  const onAuthError = async () => {
    teardown();
    const outcome = await refreshTokens();
    if (!wanted) {
      return;
    }
    if (outcome === 'ok') {
      open();
    } else if (outcome === 'rejected') {
      wanted = false;
      setState('closed');
      await storage.clearTokens();
      appEvents.emit('sessionExpired');
    } else {
      scheduleReconnect();
    }
  };

  function open() {
    if (!wanted) {
      return;
    }
    teardown();
    setState(everConnected ? 'reconnecting' : 'connecting');
    const token = storage.getAccessToken();
    const c = new Client({
      brokerURL: options.webSocketFactory ? undefined : `${config.wsUrl}${path}`,
      webSocketFactory: options.webSocketFactory,
      connectHeaders: token ? { Authorization: `Bearer ${token}` } : {},
      heartbeatIncoming: heartbeat,
      heartbeatOutgoing: heartbeat,
      reconnectDelay: 0,
      // React Native: khung văn bản thiếu ký tự NULL cuối / gửi nhị phân
      forceBinaryWSFrames: true,
      appendMissingNULLonIncoming: true,
      debug: () => undefined,
    });
    c.onConnect = () => {
      attempt = 0;
      everConnected = true;
      setState('connected');
      handlers.forEach((_, destination) => subscribeLive(destination));
    };
    c.onStompError = (frame: IFrame) => {
      const message = `${frame.headers.message ?? ''} ${frame.body ?? ''}`;
      if (message.includes(SESSION_REPLACED)) {
        stopForGood(true);
      } else if (AUTH_ERROR.test(message)) {
        void onAuthError();
      }
    };
    c.onWebSocketClose = (evt: { code?: number }) => {
      live.clear();
      if (evt?.code === SESSION_REPLACED_CLOSE_CODE) {
        stopForGood(true);
        return;
      }
      if (client === c) {
        client = null;
        void c.deactivate();
        scheduleReconnect();
      }
    };
    client = c;
    c.activate();
  }

  return {
    connect: () => {
      if (wanted) {
        return;
      }
      wanted = true;
      attempt = 0;
      everConnected = false;
      open();
    },
    disconnect: () => {
      wanted = false;
      teardown();
      setState('closed');
    },
    subscribe: (destination, handler) => {
      const set = handlers.get(destination) ?? new Set<MessageHandler>();
      set.add(handler);
      handlers.set(destination, set);
      subscribeLive(destination);
      return () => {
        set.delete(handler);
        if (set.size === 0) {
          handlers.delete(destination);
          live.get(destination)?.unsubscribe();
          live.delete(destination);
        }
      };
    },
    publish: (destination, body) => {
      if (client?.connected) {
        client.publish({ destination, body: JSON.stringify(body), headers: { 'content-type': 'application/json' } });
      }
    },
    onStateChange: (listener) => {
      listeners.add(listener);
      return () => {
        listeners.delete(listener);
      };
    },
    getState: () => state,
  };
}
