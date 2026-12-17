import { ago, date, dateTime } from '../../../../utils/format';
import { LABELS, enumOptions } from '../../../config/labels';
import { ErrorBanner } from '../../../common/Feedback';
import { Pager } from '../../../common/Pager';
import { SearchInput } from '../../../common/SearchInput';
import { Select } from '../../../common/Select';
import { StatusBadge } from '../../../common/StatusBadge';
import { Table } from '../../../common/Table';

const FEATURED = [['', 'Nổi bật: tất cả'], ['true', 'Chỉ bài nổi bật'], ['false', 'Không nổi bật']];

export function ArticleTable({ list, onOpen }) {
  const { data, error, loading, filters, setFilter, setPage } = list;
  const columns = [
    {
      key: 'cover',
      title: '',
      render: (a) => (a.coverUrl && /^https:\/\//.test(a.coverUrl) ? <img className="thumb" src={a.coverUrl} alt="" loading="lazy" /> : <div className="thumb" />),
    },
    {
      key: 'title',
      title: 'Bài báo',
      render: (a) => (
        <div className="person"><div className="who2"><span style={{ fontWeight: 600 }}>{a.title}</span><small>{a.summary}</small></div></div>
      ),
    },
    { key: 'status', title: 'Trạng thái', render: (a) => <StatusBadge group="articleStatus" value={a.status} /> },
    { key: 'featured', title: 'Nổi bật', render: (a) => (a.featured ? <StatusBadge tone="good" text={`#${a.featuredOrder}`} /> : '—') },
    { key: 'published', title: 'Đăng lúc', render: (a) => (a.publishedAt ? date(a.publishedAt) : '—') },
    { key: 'updated', title: 'Sửa lần cuối', render: (a) => <span title={dateTime(a.updatedAt)}>{ago(a.updatedAt)}</span> },
    { key: 'author', title: 'Tác giả', render: (a) => a.authorName ?? '—' },
  ];
  return (
    <div>
      <div className="toolbar">
        <SearchInput value={filters.keyword} placeholder="Tìm tiêu đề…" onSearch={(keyword) => setFilter({ keyword })} />
        <Select label="Trạng thái" value={filters.status} options={enumOptions('Mọi trạng thái', LABELS.articleStatus)} onChange={(status) => setFilter({ status })} />
        <Select label="Nổi bật" value={filters.featured} options={FEATURED} onChange={(featured) => setFilter({ featured })} />
      </div>
      <ErrorBanner error={error} what="Danh sách bài báo" />
      <div style={{ opacity: loading ? 0.55 : 1 }}>
        {data ? <Table columns={columns} rows={data.items} rowKey={(a) => a.id} onRowClick={onOpen} emptyText="Chưa có bài báo nào" /> : null}
        <Pager page={data} onChange={setPage} />
      </div>
    </div>
  );
}
