import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useApi } from '../../../hooks/useApi';
import { usePagedList } from '../../../hooks/usePagedList';
import { userService } from '../../../service/userService';
import { dec, num } from '../../../utils/format';
import { Card } from '../../common/Card';
import { ErrorBanner } from '../../common/Feedback';
import { StatTile } from '../../common/StatTile';
import { UserCharts } from './components/UserCharts';
import { UserDetailDrawer } from './components/UserDetailDrawer';
import { UserTable } from './components/UserTable';

export default function UsersPage() {
  const [params] = useSearchParams();
  const stats = useApi(userService.statistics);
  const list = usePagedList(userService.search, {
    keyword: '', status: params.get('status') ?? '', onboardingCompleted: '', sortBy: 'createdAt', direction: 'desc',
  });
  const [open, setOpen] = useState(null);
  const S = stats.data;
  return (
    <div className="grid">
      <ErrorBanner error={stats.error} what="Thống kê người dùng" />
      <div className="tiles">
        <StatTile label="Tổng người dùng" value={num(S?.totalUsers)} foot="không tính tài khoản đã xóa" />
        <StatTile label="Đang hoạt động" value={num(S?.activeUsers)} />
        <StatTile label="Bị khóa" value={num(S?.lockedUsers)} />
        <StatTile label="Chờ xác minh" value={num(S?.pendingUsers)} />
        <StatTile label="Hoàn tất onboarding" value={num(S?.onboardingCompletedUsers)} foot={S ? `${dec(S.onboardingCompletionRate, 1)}% người dùng` : ''} />
      </div>
      <UserCharts stats={S} />
      <Card title="Danh sách người dùng" sub="Bấm một dòng để xem chi tiết, lịch sử đăng nhập và khóa / mở khóa tài khoản">
        <UserTable list={list} onOpen={setOpen} />
      </Card>
      {open ? (
        <UserDetailDrawer
          user={open}
          onClose={() => setOpen(null)}
          onChanged={() => {
            // user-service nhận trạng thái mới qua sự kiện (bất đồng bộ): tải lại ngay và thêm một lần sau 2 giây
            list.reload();
            stats.reload();
            setTimeout(() => { list.reload(); stats.reload(); }, 2000);
          }}
        />
      ) : null}
    </div>
  );
}
