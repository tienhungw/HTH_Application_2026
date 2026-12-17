import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import App from './App';
import { AuthProvider } from './context/AuthContext';

// Backend giả: trả theo đường dẫn, ghi lại mọi request
const REPLY = Symbol('reply');
const ok = (result) => ({ [REPLY]: true, status: 200, body: { code: 1000, message: 'OK', result } });
const fail = (status, code, message) => ({ [REPLY]: true, status, body: { code, message } });
const page = (items) => ({ items, page: 0, size: 15, totalElements: items.length, totalPages: 1, hasNext: false });

const ADMIN = { id: 'a1', email: 'admin@example.com', role: 'ADMIN' };
const STATS = {
  '/api/v1/admin/users/statistics': {
    totalUsers: 91, activeUsers: 90, lockedUsers: 1, pendingUsers: 0, onboardingCompletedUsers: 75, onboardingCompletionRate: 82.42,
    newUsersByMonth: [{ month: '2026-11', count: 90 }, { month: '2026-12', count: 1 }],
    genderDistribution: { MALE: 69, FEMALE: 5, OTHER: 0, UNKNOWN: 17 }, ageGroups: { '25_34': 69, UNKNOWN: 17 },
  },
  '/api/v1/admin/runs/statistics': {
    totalRuns: 199, countedRuns: 199, totalDistanceMeters: 1141377.7, activeRunsNow: 2,
    finishReasons: { MANUAL: 48, AUTO_ARRIVED: 150, AUTO_ABANDONED: 1, ACCOUNT_DELETED: 0 },
    runsLast30Days: [{ label: '2026-12-01', distanceMeters: 5000, runCount: 1 }, { label: '2026-12-02', distanceMeters: 12000, runCount: 3 }],
    heartRateAlertsLast30Days: 56, alertOutcomesLast30Days: { MISSED: 56 }, sosLast30Days: 17, sosSourcesLast30Days: { MANUAL: 6, AUTO_HEART_RATE: 11 },
    averageRating: 4.34, ratingDistribution: { 1: 0, 2: 0, 3: 7, 4: 33, 5: 31 }, flaggedRunsLast30Days: 20, flaggedRunsByReasonLast30Days: { IMPOSSIBLE_TRAVEL: 19 },
  },
  '/api/v1/admin/clubs/statistics': {
    clubsByStatus: { ACTIVE: 11, SUSPENDED: 0, DELETED: 10 }, clubsByVisibility: { PUBLIC: 9, PRIVATE: 2 }, newClubsByMonth: [],
    requestsByStatus: { PENDING: 2 }, totalMemberships: 25, eventsByStatus: { PUBLISHED: 9, PENDING_APPROVAL: 0 }, eventsByType: {},
    totalEventParticipants: 28, totalEventDistanceMeters: 831248, topClubsByMembers: [{ id: 'c1', name: 'Hà Đông Morning Run', memberCount: 9 }], topClubsByEvents: [],
  },
  '/api/v1/admin/devices/statistics': { totalDevices: 26, availableDevices: 5, pairedDevices: 21, disabledDevices: 0, onlineDevices: 3, offlineDevices: 23, onlineRate: 11.5 },
  '/api/v1/admin/reports/statistics': { total: 14, byStatus: { PENDING: 9, IN_PROGRESS: 0, RESOLVED: 5, REJECTED: 0 }, byType: {}, byMonth: [] },
  '/api/v1/admin/routes/statistics': { days: 30, suggestions: 42, suggestionsByRouteType: { LOOP: 34, ONE_WAY: 8 }, selectionRate: 0.4762, selections: 20, ratings: 4, tagDistribution: {} },
  '/api/v1/admin/routes/ranker': { loadedVersion: 'core_B-20261118T193820Z', thresholds: {}, validFeedback: 1 },
  '/api/v1/admin/runs/flagged': page([{ runId: 'r1', userId: 'u1' }]),
  '/api/v1/auth/me': ADMIN,
};

let calls;
let routes;
function installFetch() {
  calls = [];
  vi.spyOn(globalThis, 'fetch').mockImplementation(async (url, init = {}) => {
    const u = new URL(String(url));
    const call = { path: u.pathname, params: Object.fromEntries(u.searchParams), method: init.method ?? 'GET', body: init.body ? JSON.parse(init.body) : undefined, auth: init.headers?.Authorization };
    calls.push(call);
    const handler = routes[`${call.method} ${call.path}`] ?? routes[call.path];
    // handler: hàm (call → reply), reply dựng sẵn bằng ok() / fail(), hoặc dữ liệu thô (bọc ok())
    const reply = typeof handler === 'function' ? handler(call) : handler?.[REPLY] ? handler : handler !== undefined ? ok(handler) : fail(404, 1004, 'not found');
    return new Response(JSON.stringify(reply.body), { status: reply.status, headers: { 'Content-Type': 'application/json' } });
  });
}

function renderApp(path = '/') {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  );
}

const loginAsAdmin = () =>
  sessionStorage.setItem('runai-admin-session', JSON.stringify({ accessToken: 'at', refreshToken: 'rt', account: ADMIN }));

beforeEach(() => {
  routes = { ...STATS };
  installFetch();
});

describe('Đăng nhập', () => {
  it('chưa đăng nhập: mọi trang chuyển về form đăng nhập', async () => {
    renderApp('/users');
    expect(await screen.findByRole('heading', { name: 'Bảng điều khiển quản trị' })).toBeInTheDocument();
    expect(calls.filter((c) => c.path.startsWith('/api/v1/admin'))).toHaveLength(0);
  });

  it('tài khoản thường: báo không có quyền, đăng xuất phiên vừa tạo, không lưu phiên', async () => {
    routes['POST /api/v1/auth/login'] = ok({ accessToken: 'u-at', refreshToken: 'u-rt', account: { role: 'USER' } });
    routes['POST /api/v1/auth/logout'] = ok(null);
    renderApp('/login');
    await userEvent.type(screen.getByLabelText('Email hoặc số điện thoại'), 'runner@example.com');
    await userEvent.type(screen.getByLabelText('Mật khẩu'), 'Chay2026');
    await userEvent.click(screen.getByRole('button', { name: 'Đăng nhập' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Tài khoản này không có quyền quản trị');
    expect(calls.find((c) => c.path === '/api/v1/auth/logout')?.body).toEqual({ refreshToken: 'u-rt' });
    expect(sessionStorage.getItem('runai-admin-session')).toBeNull();
  });

  it('sai mật khẩu: hiện thông báo của server', async () => {
    routes['POST /api/v1/auth/login'] = fail(401, 2002, 'Email hoặc mật khẩu không đúng');
    renderApp('/login');
    await userEvent.type(screen.getByLabelText('Email hoặc số điện thoại'), 'admin@example.com');
    await userEvent.type(screen.getByLabelText('Mật khẩu'), 'sai');
    await userEvent.click(screen.getByRole('button', { name: 'Đăng nhập' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Email hoặc mật khẩu không đúng');
  });

  it('admin đăng nhập → vào trang định mở ban đầu, gửi đúng identifier / password', async () => {
    routes['POST /api/v1/auth/login'] = ok({ accessToken: 'at', refreshToken: 'rt', account: ADMIN });
    routes['/api/v1/admin/users'] = page([]);
    renderApp('/users');
    await userEvent.type(await screen.findByLabelText('Email hoặc số điện thoại'), ' admin@example.com ');
    await userEvent.type(screen.getByLabelText('Mật khẩu'), 'Admin@123');
    await userEvent.click(screen.getByRole('button', { name: 'Đăng nhập' }));
    expect(await screen.findByRole('heading', { name: 'Người dùng' })).toBeInTheDocument();
    expect(calls.find((c) => c.path === '/api/v1/auth/login').body).toEqual({ identifier: 'admin@example.com', password: 'Admin@123' });
  });
});

describe('Tổng quan', () => {
  it('hiện số liệu của mọi service, việc cần xử lý và tình trạng service', async () => {
    loginAsAdmin();
    renderApp('/');
    // 1.141.377,7 m → 1.141 km
    expect(await screen.findByText('1.141')).toBeInTheDocument();
    expect(screen.getByText('đang chạy ngay lúc này').previousSibling).toHaveTextContent('2');
    await waitFor(() => expect(screen.getAllByText('Hoạt động').length).toBe(8));
    const todo = screen.getByRole('button', { name: /Phản hồi \/ báo cáo chờ xử lý/ });
    expect(within(todo).getByText('9')).toBeInTheDocument();
    // Mọi request admin đều gắn Bearer token
    expect(calls.filter((c) => c.path.startsWith('/api/v1/admin')).every((c) => c.auth === 'Bearer at')).toBe(true);
  });

  it('một service lỗi: chỉ phần đó báo lỗi, phần còn lại vẫn hiện', async () => {
    loginAsAdmin();
    routes['/api/v1/admin/devices/statistics'] = fail(503, 9999, 'Device service không phản hồi');
    renderApp('/');
    expect(await screen.findByText(/Device service không phản hồi/)).toBeInTheDocument();
    expect(await screen.findByText('1.141')).toBeInTheDocument();
    const device = screen.getByText('Device service').closest('.service');
    expect(within(device).getByText('Lỗi')).toBeInTheDocument();
  });

  it('access token hết hạn: tự đổi token một lần rồi gọi lại', async () => {
    loginAsAdmin();
    let refreshed = false;
    for (const key of Object.keys(STATS)) {
      routes[key] = (c) => (c.auth === 'Bearer at2' ? ok(STATS[key]) : fail(401, 1001, 'Token hết hạn'));
    }
    routes['POST /api/v1/auth/refresh'] = () => {
      refreshed = true;
      return ok({ accessToken: 'at2', refreshToken: 'rt2', account: ADMIN });
    };
    renderApp('/');
    expect(await screen.findByText('1.141')).toBeInTheDocument();
    expect(refreshed).toBe(true);
    expect(calls.filter((c) => c.path === '/api/v1/auth/refresh')).toHaveLength(1);
    expect(JSON.parse(sessionStorage.getItem('runai-admin-session')).accessToken).toBe('at2');
  });
});

describe('Người dùng', () => {
  it('lọc theo trạng thái gửi lên server và về trang đầu; bấm dòng mở chi tiết', async () => {
    loginAsAdmin();
    routes['/api/v1/admin/users'] = (c) =>
      ok({ ...page([{ userId: 'u1', displayName: 'Minh Anh', email: 'minh@example.com', accountStatus: c.params.status || 'ACTIVE', totalRuns: 3, totalDistanceKm: 12.5 }]), page: Number(c.params.page) });
    routes['/api/v1/admin/users/u1'] = { userId: 'u1', displayName: 'Minh Anh', accountStatus: 'ACTIVE', dateOfBirth: '2000-05-10', age: 26 };
    routes['/api/v1/admin/auth/accounts/u1/logins'] = [];
    routes['/api/v1/admin/auth/accounts/u1/status-history'] = page([]);
    renderApp('/users');
    expect(await screen.findByText('minh@example.com')).toBeInTheDocument();
    await userEvent.selectOptions(screen.getByLabelText('Trạng thái'), 'LOCKED');
    await waitFor(() => expect(calls.filter((c) => c.path === '/api/v1/admin/users').at(-1).params).toMatchObject({ status: 'LOCKED', page: '0', size: '15' }));
    await userEvent.click(screen.getByText('minh@example.com'));
    const drawer = await screen.findByRole('dialog', { name: 'Minh Anh' });
    expect(await within(drawer).findByText('10/05/2000 (26 tuổi)')).toBeInTheDocument();
    await userEvent.keyboard('{Escape}');
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
  });
});

describe('Trang lỗi', () => {
  it('đường dẫn không tồn tại → 404', async () => {
    loginAsAdmin();
    renderApp('/khong-co');
    expect(await screen.findByText('Không tìm thấy trang')).toBeInTheDocument();
  });
});

// ---------- Thao tác quản trị ----------
const lastCall = (method, path) => calls.filter((c) => c.method === method && c.path === path).at(-1);

describe('Thao tác: tài khoản', () => {
  const user = { userId: 'u1', displayName: 'Minh Anh', email: 'minh@example.com', accountStatus: 'ACTIVE' };
  beforeEach(() => {
    loginAsAdmin();
    routes['/api/v1/admin/users'] = page([user]);
    routes['/api/v1/admin/users/u1'] = user;
    routes['/api/v1/admin/auth/accounts/u1/logins'] = [];
    routes['/api/v1/admin/auth/accounts/u1/status-history'] = page([]);
  });

  it('khóa tài khoản: bắt buộc lý do ≥ 5 ký tự, gửi LOCK kèm lý do, báo thành công', async () => {
    let status = 'ACTIVE';
    routes['/api/v1/admin/auth/accounts/u1'] = () => ok({ id: 'u1', role: 'USER', status, hasPassword: true, linkedProviders: [] });
    routes['PATCH /api/v1/admin/auth/accounts/u1/status'] = (c) => {
      status = c.body.action === 'LOCK' ? 'LOCKED' : 'ACTIVE';
      return ok({ id: 'u1', role: 'USER', status });
    };
    renderApp('/users');
    await userEvent.click(await screen.findByText('minh@example.com'));
    const drawer = await screen.findByRole('dialog', { name: 'Minh Anh' });
    await userEvent.click(await within(drawer).findByRole('button', { name: /Khóa tài khoản/ }));
    const dialog = await screen.findByRole('dialog', { name: /Khóa tài khoản Minh Anh/ });
    const confirm = within(dialog).getByRole('button', { name: 'Khóa tài khoản' });
    await userEvent.type(within(dialog).getByLabelText(/Lý do khóa/), 'spam');
    expect(confirm).toBeDisabled();
    await userEvent.type(within(dialog).getByLabelText(/Lý do khóa/), ' tin nhắn');
    await userEvent.click(confirm);
    await waitFor(() => expect(lastCall('PATCH', '/api/v1/admin/auth/accounts/u1/status')?.body).toEqual({ action: 'LOCK', reason: 'spam tin nhắn' }));
    expect(await screen.findByText('Đã khóa tài khoản')).toBeInTheDocument();
    expect(await within(drawer).findByRole('button', { name: /Mở khóa/ })).toBeInTheDocument();
  });

  it('tài khoản quản trị: không có nút khóa', async () => {
    routes['/api/v1/admin/auth/accounts/u1'] = { id: 'u1', role: 'ADMIN', status: 'ACTIVE' };
    renderApp('/users');
    await userEvent.click(await screen.findByText('minh@example.com'));
    const drawer = await screen.findByRole('dialog', { name: 'Minh Anh' });
    expect(await within(drawer).findByText(/không khóa được/)).toBeInTheDocument();
    expect(within(drawer).queryByRole('button', { name: /Khóa tài khoản/ })).toBeNull();
  });

  it('server báo lỗi: hộp thoại giữ nguyên và hiện thông báo', async () => {
    routes['/api/v1/admin/auth/accounts/u1'] = { id: 'u1', role: 'USER', status: 'ACTIVE' };
    routes['PATCH /api/v1/admin/auth/accounts/u1/status'] = fail(409, 2010, 'Tài khoản đã bị khóa');
    renderApp('/users');
    await userEvent.click(await screen.findByText('minh@example.com'));
    await userEvent.click(await screen.findByRole('button', { name: /Khóa tài khoản/ }));
    const dialog = await screen.findByRole('dialog', { name: /Khóa tài khoản/ });
    await userEvent.type(within(dialog).getByLabelText(/Lý do khóa/), 'vi phạm điều khoản');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Khóa tài khoản' }));
    expect(await within(dialog).findByText(/Tài khoản đã bị khóa/)).toBeInTheDocument();
  });
});

describe('Thao tác: CLB', () => {
  it('duyệt yêu cầu tạo CLB ngay trên dòng; từ chối bắt buộc lý do', async () => {
    loginAsAdmin();
    routes['/api/v1/admin/clubs/requests'] = page([{ id: 'q1', name: 'Hồ Tây Runners', status: 'PENDING', visibility: 'PUBLIC', requester: { displayName: 'Lan' }, requesterLedClubCount: 0 }]);
    routes['/api/v1/admin/clubs'] = page([]);
    routes['/api/v1/admin/clubs/events'] = page([]);
    routes['PATCH /api/v1/admin/clubs/requests/q1'] = (c) => ok({ id: 'q1', status: c.body.action === 'APPROVE' ? 'APPROVED' : 'REJECTED' });
    renderApp('/clubs');
    expect(await screen.findByText('Hồ Tây Runners')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Duyệt' }));
    const approve = await screen.findByRole('dialog', { name: /Duyệt CLB/ });
    await userEvent.click(within(approve).getByRole('button', { name: 'Duyệt và tạo CLB' }));
    await waitFor(() => expect(lastCall('PATCH', '/api/v1/admin/clubs/requests/q1')?.body).toEqual({ action: 'APPROVE' }));

    await userEvent.click(screen.getByRole('button', { name: 'Từ chối' }));
    const reject = await screen.findByRole('dialog', { name: /Từ chối CLB/ });
    expect(within(reject).getByRole('button', { name: 'Từ chối' })).toBeDisabled();
    await userEvent.type(within(reject).getByLabelText(/Lý do từ chối/), 'Trùng tên CLB khác');
    await userEvent.click(within(reject).getByRole('button', { name: 'Từ chối' }));
    await waitFor(() => expect(lastCall('PATCH', '/api/v1/admin/clubs/requests/q1')?.body).toEqual({ action: 'REJECT', reason: 'Trùng tên CLB khác' }));
  });
});

describe('Thao tác: thiết bị', () => {
  it('đăng ký thiết bị: kiểm tra mã trước khi gửi, rồi hiện mật khẩu MQTT một lần', async () => {
    loginAsAdmin();
    routes['/api/v1/admin/devices'] = page([]);
    routes['POST /api/v1/admin/devices'] = (c) => ok({
      deviceId: 'd1', deviceCode: c.body.deviceCode, name: c.body.name,
      mqtt: { host: 'mqtt.example.com', port: 8883, tls: true, clientId: 'cid', username: 'dev-d1', password: 'S3cret-once', telemetryTopic: 't', statusTopic: 's' },
    });
    renderApp('/devices');
    await userEvent.click(await screen.findByRole('button', { name: /Đăng ký thiết bị/ }));
    const dialog = await screen.findByRole('dialog', { name: 'Đăng ký thiết bị mới' });
    await userEvent.type(within(dialog).getByLabelText(/Mã thiết bị/), 'abc');
    await userEvent.type(within(dialog).getByLabelText(/Tên hiển thị/), 'Vòng tay 01');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Đăng ký' }));
    expect(within(dialog).getByText(/Dạng hth-/)).toBeInTheDocument();
    expect(lastCall('POST', '/api/v1/admin/devices')).toBeUndefined();

    await userEvent.clear(within(dialog).getByLabelText(/Mã thiết bị/));
    await userEvent.type(within(dialog).getByLabelText(/Mã thiết bị/), 'hth-24:6F:28:AB:CD:EF');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Đăng ký' }));
    await waitFor(() => expect(lastCall('POST', '/api/v1/admin/devices')?.body).toMatchObject({ deviceCode: 'hth-24:6F:28:AB:CD:EF', name: 'Vòng tay 01' }));
    const creds = await screen.findByRole('dialog', { name: /Thông tin kết nối/ });
    expect(within(creds).getByText('S3cret-once')).toBeInTheDocument();
    expect(within(creds).getByText(/chỉ hiển thị một lần/)).toBeInTheDocument();
  });
});

describe('Thao tác: buổi chạy bị gắn cờ', () => {
  it('xác nhận gian lận gửi quyết định và ghi chú', async () => {
    loginAsAdmin();
    routes['/api/v1/admin/runs/flagged'] = page([{ runId: 'r1', userId: 'u1', status: 'FINISHED', integrityStatus: 'SUSPECTED', integrityReasons: ['IMPOSSIBLE_TRAVEL'], distanceMeters: 1990, startedAt: '2026-11-20T13:11:00Z' }]);
    routes['/api/v1/admin/runs/r1'] = { runId: 'r1', userId: 'u1', status: 'FINISHED', integrityStatus: 'SUSPECTED', integrityReasons: ['IMPOSSIBLE_TRAVEL'], flags: [] };
    routes['PATCH /api/v1/admin/runs/r1/integrity'] = ok({ runId: 'r1', status: 'FINISHED', integrityStatus: 'CONFIRMED_CHEAT' });
    renderApp('/runs');
    await userEvent.click(await screen.findByText('1,99 km'));
    await userEvent.click(await screen.findByRole('button', { name: /Xác nhận gian lận/ }));
    const dialog = await screen.findByRole('dialog', { name: /xác nhận gian lận/ });
    await userEvent.type(within(dialog).getByLabelText(/Ghi chú/), 'GPS nhảy 3 km trong 10 giây');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận gian lận' }));
    await waitFor(() => expect(lastCall('PATCH', '/api/v1/admin/runs/r1/integrity')?.body).toEqual({ decision: 'CONFIRMED_CHEAT', note: 'GPS nhảy 3 km trong 10 giây' }));
  });
});

describe('Thao tác: phản hồi', () => {
  it('giải quyết phản hồi bắt buộc ghi chú', async () => {
    loginAsAdmin();
    const report = { id: 7, title: 'Góp ý bản đồ', type: 'FEEDBACK', status: 'PENDING', content: 'Bản đồ lệch', reporter: { displayName: 'An' } };
    routes['/api/v1/admin/reports'] = page([report]);
    routes['/api/v1/admin/reports/7'] = report;
    routes['PATCH /api/v1/admin/reports/7/status'] = (c) => ok({ ...report, status: c.body.status, adminNote: c.body.adminNote });
    renderApp('/reports');
    await userEvent.click(await screen.findByText('Góp ý bản đồ'));
    const drawer = await screen.findByRole('dialog', { name: 'Góp ý bản đồ' });
    expect(within(drawer).getByRole('button', { name: /Nhận xử lý/ })).toBeInTheDocument();
    await userEvent.click(within(drawer).getByRole('button', { name: /Đã giải quyết/ }));
    const dialog = await screen.findByRole('dialog', { name: 'Đánh dấu đã giải quyết' });
    const confirm = within(dialog).getByRole('button', { name: 'Đã giải quyết' });
    expect(confirm).toBeDisabled();
    await userEvent.type(within(dialog).getByLabelText(/Ghi chú/), 'Đã cập nhật bản đồ');
    await userEvent.click(confirm);
    await waitFor(() => expect(lastCall('PATCH', '/api/v1/admin/reports/7/status')?.body).toEqual({ status: 'RESOLVED', adminNote: 'Đã cập nhật bản đồ' }));
  });
});

describe('Thao tác: bài báo', () => {
  it('viết bài mới: kiểm tra độ dài, tạo bản nháp rồi đăng bài', async () => {
    loginAsAdmin();
    let article = null;
    routes['/api/v1/admin/articles'] = (c) => ok(page(article && (!c.params.status || c.params.status === article.status) ? [article] : []));
    routes['POST /api/v1/admin/articles'] = (c) => {
      article = { id: 5, ...c.body, status: 'DRAFT', featured: false, createdAt: '2026-12-03T05:00:00Z', updatedAt: '2026-12-03T05:00:00Z' };
      return ok(article);
    };
    routes['/api/v1/admin/articles/5'] = () => ok(article);
    routes['PATCH /api/v1/admin/articles/5/status'] = (c) => {
      article = { ...article, status: c.body.status, publishedAt: '2026-12-03T05:01:00Z', updatedAt: '2026-12-03T05:01:00Z' };
      return ok(article);
    };
    renderApp('/articles');
    await userEvent.click(await screen.findByRole('button', { name: /Viết bài mới/ }));
    const drawer = await screen.findByRole('dialog', { name: 'Bài báo mới' });
    await userEvent.type(within(drawer).getByLabelText(/Tiêu đề/), 'Ngắn');
    await userEvent.click(within(drawer).getByRole('button', { name: 'Tạo bản nháp' }));
    expect(within(drawer).getByText('Từ 5 đến 200 ký tự')).toBeInTheDocument();
    expect(lastCall('POST', '/api/v1/admin/articles')).toBeUndefined();

    await userEvent.type(within(drawer).getByLabelText(/Tiêu đề/), ' gọn: chạy bộ mùa đông');
    await userEvent.type(within(drawer).getByLabelText(/Tóm tắt/), 'Mẹo giữ ấm khi chạy sáng sớm');
    await userEvent.type(within(drawer).getByLabelText(/Nội dung/), '# Giữ ấm{enter}{enter}Mặc **nhiều lớp**.');
    await userEvent.click(within(drawer).getByRole('button', { name: 'Xem trước' }));
    expect(within(drawer).getByRole('heading', { name: 'Giữ ấm' })).toBeInTheDocument();
    await userEvent.click(within(drawer).getByRole('button', { name: 'Tạo bản nháp' }));
    await waitFor(() => expect(lastCall('POST', '/api/v1/admin/articles')).toBeDefined());
    expect(lastCall('POST', '/api/v1/admin/articles').body).toEqual({ title: 'Ngắn gọn: chạy bộ mùa đông', summary: 'Mẹo giữ ấm khi chạy sáng sớm', content: '# Giữ ấm\n\nMặc **nhiều lớp**.' });

    const editor = await screen.findByRole('dialog', { name: 'Sửa bài báo' });
    await userEvent.click(await within(editor).findByRole('button', { name: /Đăng bài/ }));
    const publish = await screen.findByRole('dialog', { name: 'Đăng bài' });
    await userEvent.click(within(publish).getByRole('button', { name: 'Đăng bài' }));
    await waitFor(() => expect(lastCall('PATCH', '/api/v1/admin/articles/5/status')?.body).toEqual({ status: 'PUBLISHED' }));
    expect(await within(editor).findByRole('button', { name: /Gỡ đăng/ })).toBeInTheDocument();
  });
});
