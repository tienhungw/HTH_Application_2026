import { useState } from 'react';
import { useApi } from '../../../hooks/useApi';
import { usePagedList } from '../../../hooks/usePagedList';
import { articleService } from '../../../service/articleService';
import { lastMonths, monthKey, monthLabel, num, share, vnDate } from '../../../utils/format';
import { ColumnChart } from '../../charts/ColumnChart';
import { DonutChart } from '../../charts/DonutChart';
import { seriesColor } from '../../charts/tooltip';
import { Card } from '../../common/Card';
import { Empty, ErrorBanner } from '../../common/Feedback';
import { Icon } from '../../common/Icon';
import { StatTile } from '../../common/StatTile';
import { ArticleEditor } from './components/ArticleEditor';
import { ArticleTable } from './components/ArticleTable';

/** Số liệu tổng hợp từ API danh sách (không có API thống kê riêng): đếm theo trạng thái + 50 bài đăng gần nhất. */
async function loadSummary() {
  const total = (p) => articleService.search({ ...p, size: 1 }).then((r) => r.totalElements);
  const [all, published, drafts, featured, recent] = await Promise.all([
    total({}),
    total({ status: 'PUBLISHED' }),
    total({ status: 'DRAFT' }),
    total({ featured: true }),
    articleService.search({ status: 'PUBLISHED', size: 50 }),
  ]);
  const featuredList = await articleService.search({ featured: true, size: 10 });
  return { all, published, drafts, featured, recent: recent.items, featuredList: featuredList.items };
}

export default function ArticlesPage() {
  const summary = useApi(loadSummary);
  const list = usePagedList(articleService.search, { keyword: '', status: '', featured: '' }, 10);
  const [editing, setEditing] = useState(undefined);
  const S = summary.data;
  const reloadAll = () => {
    summary.reload();
    list.reload();
  };
  const statusEntries = [
    { label: 'Đã đăng', value: S?.published ?? 0, color: seriesColor(0) },
    { label: 'Bản nháp', value: S?.drafts ?? 0, color: seriesColor(1) },
  ];
  const months = lastMonths(12);
  const perMonth = months.map((m) => ({
    label: monthLabel(m),
    title: `Tháng ${vnDate(m)}`,
    value: (S?.recent ?? []).filter((a) => monthKey(a.publishedAt) === m).length,
  }));
  const featured = [...(S?.featuredList ?? [])].sort((a, b) => (a.featuredOrder ?? 999) - (b.featuredOrder ?? 999));
  return (
    <div className="grid">
      <ErrorBanner error={summary.error} what="Số liệu bài báo" />
      <div className="tiles">
        <StatTile label="Tổng bài báo" value={num(S?.all)} />
        <StatTile label="Đã đăng" value={num(S?.published)} foot={S?.all ? `${share(S.published, S.all, 0)} tổng số` : ''} />
        <StatTile label="Bản nháp" value={num(S?.drafts)} foot="người dùng chưa thấy" />
        <StatTile label="Đang nổi bật" value={num(S?.featured)} foot="khung đầu trang tin tức" />
      </div>
      <div className="grid g3">
        <Card title="Đã đăng / bản nháp" sub="Mọi bài báo">
          <DonutChart entries={statusEntries} centerLabel="bài báo" />
        </Card>
        <Card title="Bài đăng theo tháng" sub="12 tháng gần nhất (tính trên 50 bài đăng mới nhất)"
          table={{ columns: ['Tháng', 'Số bài'], rows: perMonth.map((m) => [m.title, num(m.value)]) }}>
          <ColumnChart data={perMonth} color={seriesColor(4)} unit=" bài" />
        </Card>
        <Card title="Thứ tự nổi bật" sub="Số nhỏ hiện trước trên trang chủ">
          {featured.length ? (
            <div className="alerts">
              {featured.map((a) => (
                <button key={a.id} type="button" className="alert" onClick={() => setEditing(a.id)}>
                  <span className="status good"><Icon name="star" size={12} />#{a.featuredOrder}</span>
                  <span className="t">{a.title}</span>
                </button>
              ))}
            </div>
          ) : <Empty>Chưa có bài nổi bật</Empty>}
        </Card>
      </div>
      <Card
        title="Danh sách bài báo"
        sub="Bấm một bài để sửa, đăng / gỡ đăng, đặt nổi bật hoặc xóa"
        tools={<button type="button" className="btn primary" onClick={() => setEditing(null)}><Icon name="plus" /> Viết bài mới</button>}
      >
        <ArticleTable list={list} onOpen={(a) => setEditing(a.id)} />
      </Card>
      {editing !== undefined ? <ArticleEditor articleId={editing} onClose={() => setEditing(undefined)} onChanged={reloadAll} /> : null}
    </div>
  );
}
