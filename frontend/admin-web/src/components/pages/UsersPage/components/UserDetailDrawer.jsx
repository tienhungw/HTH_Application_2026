import { useState } from 'react';
import { useApi } from '../../../../hooks/useApi';
import { authService } from '../../../../service/authService';
import { userService } from '../../../../service/userService';
import { ago, dateTime, dec, num, vnDate } from '../../../../utils/format';
import { label } from '../../../config/labels';
import { ActionDialog } from '../../../common/ActionDialog';
import { Drawer } from '../../../common/Drawer';
import { Icon } from '../../../common/Icon';
import { ErrorBanner, Loading } from '../../../common/Feedback';
import { KeyValue } from '../../../common/KeyValue';
import { Person } from '../../../common/Person';
import { StatusBadge } from '../../../common/StatusBadge';

const PROVIDERS = { GOOGLE: 'Google', FACEBOOK: 'Facebook', APPLE: 'Apple' };

/**
 * Chi tiết người dùng + tài khoản đăng nhập + khóa / mở khóa + phiên đăng nhập gần đây + lịch sử trạng thái.
 * onChanged: gọi sau khi khóa / mở khóa để trang tải lại danh sách và thống kê.
 */
export function UserDetailDrawer({ user, onClose, onChanged }) {
  const detail = useApi(() => userService.detail(user.userId), [user.userId]);
  const account = useApi(() => authService.account(user.userId), [user.userId]);
  const logins = useApi(() => authService.logins(user.userId), [user.userId]);
  const history = useApi(() => authService.statusHistory(user.userId), [user.userId]);
  const [dialog, setDialog] = useState(null);
  const d = detail.data ?? user;
  const a = account.data;
  // Trạng thái lấy từ auth-service (nguồn gốc); user-service cập nhật sau qua sự kiện
  const status = a?.status ?? d.accountStatus;
  const isAdmin = a?.role === 'ADMIN';
  const afterChange = () => {
    account.reload();
    history.reload();
    detail.reload();
    onChanged?.();
  };
  return (
    <Drawer title={user.displayName || 'Người dùng'} onClose={onClose}>
      <Person name={d.displayName} sub={d.email} url={d.avatarUrl} />
      {detail.loading && !detail.data ? <Loading text="Đang tải chi tiết…" /> : null}
      <ErrorBanner error={detail.error} what="Chi tiết người dùng" />

      <div className="action-panel">
        <div className="actions">
          <StatusBadge group="accountStatus" value={status} />
          <div style={{ flex: 1 }} />
          {isAdmin ? <span className="hint">Tài khoản quản trị: không khóa được</span> : null}
          {!isAdmin && status === 'ACTIVE' ? (
            <button type="button" className="btn danger-outline" onClick={() => setDialog('LOCK')}><Icon name="lock" /> Khóa tài khoản</button>
          ) : null}
          {!isAdmin && status === 'LOCKED' ? (
            <button type="button" className="btn primary" onClick={() => setDialog('UNLOCK')}><Icon name="unlock" /> Mở khóa</button>
          ) : null}
        </div>
        <div className="hint">
          {status === 'LOCKED'
            ? 'Tài khoản đang bị khóa: không đăng nhập được, mọi phiên đã bị thu hồi.'
            : 'Khóa tài khoản: người dùng bị đăng xuất khỏi mọi thiết bị ngay và không đăng nhập lại được cho tới khi mở khóa.'}
        </div>
      </div>
      <ErrorBanner error={account.error} what="Tài khoản đăng nhập" />

      <KeyValue items={[
        ['Trạng thái', <StatusBadge group="accountStatus" value={status} />],
        a ? ['Vai trò', a.role === 'ADMIN' ? 'Quản trị viên' : 'Người dùng'] : null,
        a ? ['Đăng nhập gần nhất', a.lastLoginAt ? `${ago(a.lastLoginAt)} (${dateTime(a.lastLoginAt)})` : 'Chưa đăng nhập'] : null,
        a ? ['Xác minh email', a.emailVerifiedAt ? dateTime(a.emailVerifiedAt) : 'Chưa xác minh'] : null,
        a ? ['Cách đăng nhập', [a.hasPassword ? 'Mật khẩu' : null, ...(a.linkedProviders ?? []).map((p) => PROVIDERS[p] ?? p)].filter(Boolean).join(', ') || '—'] : null,
        a?.failedLoginCount ? ['Nhập sai mật khẩu', `${num(a.failedLoginCount)} lần liên tiếp`] : null,
        a?.loginLockedUntil ? ['Tạm khóa đăng nhập đến', dateTime(a.loginLockedUntil)] : null,
        ['Số điện thoại', d.phoneNumber],
        ['Ngày sinh', d.dateOfBirth ? `${vnDate(d.dateOfBirth)} (${d.age} tuổi)` : '—'],
        ['Ngôn ngữ', d.language],
        ['Onboarding', d.onboardingCompleted ? `Xong lúc ${dateTime(d.onboardingCompletedAt)}` : 'Chưa hoàn tất'],
        ['Liên hệ khẩn cấp', d.emergencyContactCount === undefined ? '—' : `${num(d.emergencyContactCount)} người`],
        ['Tổng buổi chạy', num(d.totalRuns)],
        ['Tổng quãng đường', `${dec(d.totalDistanceKm, 2)} km`],
        ['Ngày tạo', dateTime(d.createdAt)],
        ['Mã người dùng', <span className="mono">{d.userId}</span>],
        d.bio ? ['Giới thiệu', d.bio] : null,
      ]} />

      <h4 className="section-title">Phiên đăng nhập gần đây</h4>
      <ErrorBanner error={logins.error} what="Lịch sử đăng nhập" />
      {logins.data?.length ? (
        <div className="table-wrap">
          <table>
            <thead><tr><th>Thời điểm</th><th>Cách</th><th>Ứng dụng</th><th>IP</th></tr></thead>
            <tbody>
              {logins.data.slice(0, 10).map((l) => (
                <tr key={l.sessionId}>
                  <td title={dateTime(l.loggedInAt)}>{ago(l.loggedInAt)}{l.current ? <span className="chip" style={{ marginLeft: 6 }}>đang dùng</span> : null}</td>
                  <td>{l.method}</td>
                  <td>{l.userAgent || '—'}</td>
                  <td className="mono">{l.ipAddress || '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : logins.data ? <div className="muted">Chưa có phiên đăng nhập.</div> : null}

      <h4 className="section-title">Lịch sử khóa / mở khóa</h4>
      {history.data?.items?.length ? (
        <div className="table-wrap">
          <table>
            <thead><tr><th>Thời điểm</th><th>Thay đổi</th><th>Lý do</th></tr></thead>
            <tbody>
              {history.data.items.map((x) => (
                <tr key={x.id}>
                  <td>{dateTime(x.createdAt)}</td>
                  <td>{label('accountStatus', x.fromStatus)} → {label('accountStatus', x.toStatus)}</td>
                  <td>{x.reason || '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : history.data ? <div className="muted">Chưa từng bị khóa.</div> : null}

      {dialog === 'LOCK' ? (
        <ActionDialog
          title={`Khóa tài khoản ${d.displayName ?? ''}`.trim()}
          message="Người dùng bị đăng xuất khỏi mọi thiết bị ngay lập tức và không đăng nhập được cho tới khi được mở khóa. Lý do được lưu vào lịch sử."
          confirmText="Khóa tài khoản"
          danger
          reason={{ required: true, label: 'Lý do khóa' }}
          successText="Đã khóa tài khoản"
          onConfirm={(reason) => authService.changeStatus(user.userId, 'LOCK', reason)}
          onDone={afterChange}
          onClose={() => setDialog(null)}
        />
      ) : null}
      {dialog === 'UNLOCK' ? (
        <ActionDialog
          title={`Mở khóa tài khoản ${d.displayName ?? ''}`.trim()}
          message="Người dùng đăng nhập lại được bình thường."
          confirmText="Mở khóa"
          reason={{ required: true, label: 'Lý do mở khóa' }}
          successText="Đã mở khóa tài khoản"
          onConfirm={(reason) => authService.changeStatus(user.userId, 'UNLOCK', reason)}
          onDone={afterChange}
          onClose={() => setDialog(null)}
        />
      ) : null}
    </Drawer>
  );
}
