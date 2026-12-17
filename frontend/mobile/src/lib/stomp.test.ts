import { appEvents, type AppEvent } from './events';
import { storage } from './storage';
import { createStompConnection, parseJson, type StompState } from './stomp';

/**
 * WebSocket giả tự viết (không thêm thư viện): ghi lại khung client gửi, test tự đóng vai server (CONNECTED, MESSAGE,
 * đóng kết nối với mã bất kỳ).
 */
class FakeSocket {
  static instances: FakeSocket[] = [];
  readyState = 0;
  binaryType = 'blob';
  protocol = '';
  url = 'ws://fake/ws/running';
  sent: string[] = [];
  onopen: ((e: unknown) => void) | null = null;
  onmessage: ((e: { data: string }) => void) | null = null;
  onclose: ((e: { code: number; reason: string; wasClean: boolean }) => void) | null = null;
  onerror: ((e: unknown) => void) | null = null;

  constructor() {
    FakeSocket.instances.push(this);
  }

  send(data: string | ArrayBuffer | Uint8Array) {
    this.sent.push(typeof data === 'string' ? data : new TextDecoder().decode(data as Uint8Array));
  }

  close(code = 1000) {
    if (this.readyState === 3) {
      return;
    }
    this.readyState = 3;
    this.onclose?.({ code, reason: '', wasClean: true });
  }

  // ---- phía "server" ----
  open() {
    this.readyState = 1;
    this.onopen?.({});
  }

  receive(frame: string) {
    this.onmessage?.({ data: frame });
  }

  acceptConnect() {
    this.receive('CONNECTED\nversion:1.2\nheart-beat:0,0\n\n\u0000');
  }

  drop(code = 1006) {
    this.readyState = 3;
    this.onclose?.({ code, reason: '', wasClean: false });
  }

  frames(command: string) {
    return this.sent.filter((f) => f.startsWith(`${command}\n`));
  }
}

const latest = () => FakeSocket.instances[FakeSocket.instances.length - 1] as FakeSocket;
const factory = () => new FakeSocket() as unknown as WebSocket;
const flush = () => jest.advanceTimersByTimeAsync(0);

let events: AppEvent[];
let off: () => void;

beforeEach(async () => {
  jest.useFakeTimers();
  FakeSocket.instances = [];
  events = [];
  off = appEvents.on((e) => events.push(e));
  await storage.setTokens({ accessToken: 'token-abc', refreshToken: 'refresh-xyz' });
});

afterEach(() => {
  off();
  jest.useRealTimers();
});

async function connected() {
  const conn = createStompConnection('/ws/running', { webSocketFactory: factory });
  conn.connect();
  await flush();
  latest().open();
  await flush();
  latest().acceptConnect();
  await flush();
  return conn;
}

describe('lib/stomp', () => {
  it('CONNECT gửi header Authorization: Bearer <accessToken>, heartbeat 10 giây', async () => {
    const conn = await connected();
    const connect = latest().frames('CONNECT')[0] ?? '';
    expect(connect).toContain('Authorization:Bearer token-abc');
    expect(connect).toContain('heart-beat:10000,10000');
    expect(conn.getState()).toBe('connected');
    conn.disconnect();
  });

  it('kết nối lại theo lịch 1 → 2 → 5 → 10 → 10 giây', async () => {
    const conn = await connected();
    const states: StompState[] = [];
    conn.onStateChange((s) => states.push(s));
    latest().drop();
    await flush();
    expect(conn.getState()).toBe('reconnecting');

    for (const delay of [1000, 2000, 5000, 10000, 10000]) {
      const before = FakeSocket.instances.length;
      await jest.advanceTimersByTimeAsync(delay - 1);
      expect(FakeSocket.instances.length).toBe(before);
      await jest.advanceTimersByTimeAsync(1);
      expect(FakeSocket.instances.length).toBe(before + 1);
      latest().drop(); // lần thử này cũng hỏng
      await flush();
    }
    conn.disconnect();
    expect(states).toContain('reconnecting');
  });

  it('kết nối lại thành công thì SUBSCRIBE lại đủ kênh, lịch chờ quay về 1 giây', async () => {
    const conn = createStompConnection('/ws/running', { webSocketFactory: factory });
    const got: unknown[] = [];
    conn.subscribe('/user/queue/run-live', (b) => got.push(b));
    conn.subscribe('/user/queue/run-events', (b) => got.push(b));
    conn.connect();
    await flush();
    latest().open();
    await flush();
    latest().acceptConnect();
    await flush();
    expect(latest().frames('SUBSCRIBE')).toHaveLength(2);

    latest().drop();
    await jest.advanceTimersByTimeAsync(1000);
    latest().open();
    await flush();
    latest().acceptConnect();
    await flush();
    const subs = latest().frames('SUBSCRIBE');
    expect(subs).toHaveLength(2);
    expect(subs.join('\n')).toContain('destination:/user/queue/run-live');
    expect(subs.join('\n')).toContain('destination:/user/queue/run-events');

    // đứt lần nữa: chờ lại từ 1 giây
    const before = FakeSocket.instances.length;
    latest().drop();
    await jest.advanceTimersByTimeAsync(1000);
    expect(FakeSocket.instances.length).toBe(before + 1);
    conn.disconnect();
  });

  it('đóng mã 4001 → phát sessionReplaced, xóa token, KHÔNG kết nối lại', async () => {
    const conn = await connected();
    const before = FakeSocket.instances.length;
    latest().drop(4001);
    await flush();
    await jest.advanceTimersByTimeAsync(30_000);
    expect(FakeSocket.instances.length).toBe(before);
    expect(events).toContain('sessionReplaced');
    expect(storage.getAccessToken()).toBeNull();
    expect(conn.getState()).toBe('closed');
  });

  it('khung ERROR SESSION_REPLACED → sessionReplaced, không kết nối lại', async () => {
    const conn = await connected();
    const before = FakeSocket.instances.length;
    latest().receive('ERROR\nmessage:SESSION_REPLACED\n\n{"code":2023}\u0000');
    await flush();
    await jest.advanceTimersByTimeAsync(30_000);
    expect(events).toEqual(['sessionReplaced']);
    expect(FakeSocket.instances.length).toBe(before);
    expect(conn.getState()).toBe('closed');
  });

  it('khung JSON hỏng không làm crash; JSON đúng được parse', async () => {
    const conn = createStompConnection('/ws/running', { webSocketFactory: factory });
    const got: unknown[] = [];
    conn.subscribe('/user/queue/run-live', (b) => got.push(b));
    conn.connect();
    await flush();
    latest().open();
    await flush();
    latest().acceptConnect();
    await flush();
    const id = /\nid:([^\n]+)/.exec(latest().frames('SUBSCRIBE')[0] ?? '')?.[1];
    const message = (body: string) =>
      `MESSAGE\ndestination:/user/queue/run-live\nsubscription:${id}\nmessage-id:1\n\n${body}\u0000`;
    expect(() => latest().receive(message('{hỏng'))).not.toThrow();
    latest().receive(message('{"heartRate":150}'));
    expect(got).toEqual([undefined, { heartRate: 150 }]);
    expect(conn.getState()).toBe('connected');
    conn.disconnect();
  });

  it('parseJson an toàn', () => {
    expect(parseJson('{"a":1}')).toEqual({ a: 1 });
    expect(parseJson('not json')).toBeUndefined();
    expect(parseJson('')).toBeUndefined();
  });
});
