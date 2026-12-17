import { useRef, useState } from 'react';
import { useAction } from '../../../../hooks/useAction';
import { useApi } from '../../../../hooks/useApi';
import { articleService } from '../../../../service/articleService';
import { uploadSigned } from '../../../../service/uploadService';
import { publicIdFromUrl } from '../../../../utils/cloudinary';
import { dateTime } from '../../../../utils/format';
import { ActionDialog } from '../../../common/ActionDialog';
import { Drawer } from '../../../common/Drawer';
import { ErrorBanner, Loading } from '../../../common/Feedback';
import { Field } from '../../../common/Field';
import { fieldError } from '../../../../utils/form';
import { Icon } from '../../../common/Icon';
import { KeyValue } from '../../../common/KeyValue';
import { Markdown } from '../../../common/Markdown';
import { StatusBadge } from '../../../common/StatusBadge';
import { FeaturedDialog } from './FeaturedDialog';

const EMPTY = { title: '', summary: '', content: '', sourceUrl: '', coverUrl: '', coverPublicId: '' };
const MAX_COVER_BYTES = 5 * 1024 * 1024;

const toForm = (a) => ({
  title: a.title ?? '',
  summary: a.summary ?? '',
  content: a.content ?? '',
  sourceUrl: a.sourceUrl ?? '',
  coverUrl: a.coverUrl ?? '',
  coverPublicId: a.coverUrl ? publicIdFromUrl(a.coverUrl) ?? '' : '',
});

function validate(f) {
  const e = {};
  const title = f.title.trim();
  const summary = f.summary.trim();
  if (title.length < 5 || title.length > 200) e.title = 'Từ 5 đến 200 ký tự';
  if (summary.length < 10 || summary.length > 500) e.summary = 'Từ 10 đến 500 ký tự';
  if (!f.content.trim()) e.content = 'Bắt buộc';
  if (f.sourceUrl.trim() && !/^https?:\/\/.+/.test(f.sourceUrl.trim())) e.sourceUrl = 'Phải là link http(s)://';
  return e;
}

/** Form soạn bài (dùng cho cả bài mới và bài đã có). Lưu xong → onSaved(bài). */
function ArticleForm({ article, onSaved, onDirty }) {
  const [form, setForm] = useState(() => (article ? toForm(article) : EMPTY));
  const [touched, setTouched] = useState(false);
  const [tab, setTab] = useState('write');
  const save = useAction();
  const upload = useAction();
  const fileRef = useRef(null);
  const local = validate(form);
  const set = (k) => (e) => {
    setForm((f) => ({ ...f, [k]: e.target.value }));
    onDirty(true);
  };
  const err = (k) => (touched ? local[k] : null) ?? fieldError(save.error, k);

  const pickCover = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (!/^image\/(jpeg|png|webp)$/.test(file.type)) {
      await upload.run(() => Promise.reject(new Error('Chỉ nhận ảnh JPG, PNG hoặc WEBP')));
      return;
    }
    if (file.size > MAX_COVER_BYTES) {
      await upload.run(() => Promise.reject(new Error('Ảnh tối đa 5 MB')));
      return;
    }
    const done = await upload.run(async () => uploadSigned(await articleService.coverSignature(), file), 'Đã tải ảnh bìa lên');
    if (done && done.publicId) {
      setForm((f) => ({ ...f, coverUrl: done.secureUrl, coverPublicId: done.publicId }));
      onDirty(true);
    }
  };

  const submit = async (e) => {
    e.preventDefault();
    setTouched(true);
    if (Object.keys(local).length) return;
    const body = {
      title: form.title.trim(),
      summary: form.summary.trim(),
      content: form.content,
      sourceUrl: form.sourceUrl.trim() || undefined,
      coverUrl: form.coverUrl || undefined,
      coverPublicId: form.coverPublicId || undefined,
    };
    const saved = await save.run(
      () => (article ? articleService.update(article.id, body) : articleService.create(body)),
      article ? 'Đã lưu bài báo' : 'Đã tạo bản nháp',
    );
    if (saved && saved.id) {
      onDirty(false);
      onSaved(saved);
    }
  };

  return (
    <form className="form" onSubmit={submit} noValidate>
      <Field label="Tiêu đề" required maxLength={200} counter={200} value={form.title} onChange={set('title')} error={err('title')} />
      <Field label="Tóm tắt" as="textarea" rows={3} required maxLength={500} counter={500} value={form.summary} onChange={set('summary')}
        error={err('summary')} hint="Hiện ở thẻ bài trên trang chủ ứng dụng" />

      <div className="fieldset">
        <label>Ảnh bìa</label>
        {form.coverUrl ? <img className="cover" src={form.coverUrl} alt="Ảnh bìa" /> : <div className="cover cover-empty">Chưa có ảnh bìa</div>}
        <div className="actions">
          <input ref={fileRef} type="file" accept="image/jpeg,image/png,image/webp" hidden onChange={pickCover} />
          <button type="button" className="btn" onClick={() => fileRef.current?.click()} disabled={upload.pending}>
            <Icon name="upload" /> {upload.pending ? 'Đang tải lên…' : form.coverUrl ? 'Đổi ảnh' : 'Tải ảnh lên'}
          </button>
          {form.coverUrl ? (
            <button type="button" className="btn ghost" onClick={() => { setForm((f) => ({ ...f, coverUrl: '', coverPublicId: '' })); onDirty(true); }}>
              Bỏ ảnh bìa
            </button>
          ) : null}
          <span className="muted">JPG, PNG, WEBP; tối đa 5 MB. Ảnh cũ bị xóa khi lưu.</span>
        </div>
        <ErrorBanner error={upload.error} what="Ảnh bìa" />
      </div>

      <div className="fieldset">
        <div className="actions">
          <label htmlFor="article-content" style={{ flex: 1 }}>Nội dung (Markdown) <span className="req" aria-hidden="true">*</span></label>
          <div className="seg-toggle" role="group" aria-label="Soạn / xem trước">
            <button type="button" aria-pressed={tab === 'write'} onClick={() => setTab('write')}>Soạn</button>
            <button type="button" aria-pressed={tab === 'preview'} onClick={() => setTab('preview')}>Xem trước</button>
          </div>
        </div>
        {tab === 'write' ? (
          <textarea id="article-content" className="input" rows={14} maxLength={50000} value={form.content} onChange={set('content')}
            aria-invalid={err('content') ? 'true' : undefined}
            placeholder={'# Tiêu đề mục\n\nĐoạn văn với **chữ đậm**, *chữ nghiêng* và [liên kết](https://...).\n\n- Ý thứ nhất\n- Ý thứ hai'} />
        ) : (
          <div className="action-panel" style={{ background: 'var(--surface)', minHeight: 200 }}><Markdown source={form.content} /></div>
        )}
        <div className="field-help">
          <span className={err('content') ? 'field-error' : undefined}>{err('content') || 'Hỗ trợ # tiêu đề, **đậm**, *nghiêng*, danh sách, > trích dẫn, [link](https://…)'}</span>
          <span className="muted">{form.content.length}/50000</span>
        </div>
      </div>

      <Field label="Nguồn bài (link)" type="url" placeholder="https://…" maxLength={500} value={form.sourceUrl} onChange={set('sourceUrl')}
        error={err('sourceUrl')} hint="Không bắt buộc" />

      <ErrorBanner error={save.error} what="Không lưu được" />
      <div className="actions">
        <div style={{ flex: 1 }} />
        <button type="submit" className="btn primary" disabled={save.pending || upload.pending}>
          {save.pending ? 'Đang lưu…' : article ? 'Lưu thay đổi' : 'Tạo bản nháp'}
        </button>
      </div>
    </form>
  );
}

/**
 * Ngăn soạn bài: tạo mới (articleId = null) hoặc sửa; với bài đã có thì đăng / gỡ đăng, nổi bật, xóa.
 * onChanged: tải lại danh sách sau mọi thay đổi.
 */
export function ArticleEditor({ articleId: initialId, onClose, onChanged }) {
  const [articleId, setArticleId] = useState(initialId);
  const detail = useApi(() => (articleId ? articleService.detail(articleId) : Promise.resolve(null)), [articleId]);
  const [dialog, setDialog] = useState(null);
  const [dirty, setDirty] = useState(false);
  const a = detail.data;
  const close = () => (dirty ? setDialog('discard') : onClose());
  const after = () => {
    detail.reload();
    onChanged();
  };
  const loadingExisting = articleId && !a;

  return (
    <Drawer title={articleId ? 'Sửa bài báo' : 'Bài báo mới'} onClose={close} wide>
      {a ? (
        <div className="action-panel">
          <div className="actions">
            <StatusBadge group="articleStatus" value={a.status} />
            {a.featured ? <StatusBadge tone="good" text={`Nổi bật #${a.featuredOrder}`} /> : null}
            <div style={{ flex: 1 }} />
            {a.status === 'DRAFT' ? (
              <button type="button" className="btn primary" onClick={() => setDialog('publish')}><Icon name="check" /> Đăng bài</button>
            ) : (
              <>
                <button type="button" className="btn" onClick={() => setDialog('featured')}><Icon name="star" /> {a.featured ? 'Đổi / bỏ nổi bật' : 'Đặt nổi bật'}</button>
                <button type="button" className="btn" onClick={() => setDialog('unpublish')}>Gỡ đăng</button>
              </>
            )}
            <button type="button" className="btn danger-outline" onClick={() => setDialog('delete')}><Icon name="trash" /> Xóa</button>
          </div>
          <div className="hint">
            {dirty ? 'Có thay đổi chưa lưu: hãy lưu trước khi đăng bài. ' : ''}
            {a.status === 'DRAFT' ? 'Bản nháp: người dùng chưa thấy bài này.' : `Đã đăng lúc ${dateTime(a.publishedAt)}; chỉ bài đã đăng mới đặt nổi bật được.`}
          </div>
        </div>
      ) : null}
      {loadingExisting ? <Loading text="Đang tải bài báo…" /> : null}
      <ErrorBanner error={detail.error} what="Bài báo" />
      {a ? (
        <KeyValue items={[
          ['Tác giả', a.authorName ?? '—'],
          ['Tạo lúc', dateTime(a.createdAt)],
          ['Sửa lần cuối', dateTime(a.updatedAt)],
        ]} />
      ) : null}
      {!loadingExisting ? (
        <ArticleForm
          key={`${articleId ?? 'new'}-${a?.updatedAt ?? ''}`}
          article={a}
          onDirty={setDirty}
          onSaved={(saved) => {
            onChanged();
            if (!articleId) setArticleId(saved.id);
            else detail.reload();
          }}
        />
      ) : null}

      {dialog === 'publish' ? (
        <ActionDialog
          title="Đăng bài"
          message={dirty ? 'Bài còn thay đổi chưa lưu; bản được đăng là bản đã lưu gần nhất.' : 'Bài hiện trên trang tin tức của ứng dụng ngay.'}
          confirmText="Đăng bài"
          successText="Đã đăng bài"
          onConfirm={() => articleService.changeStatus(a.id, 'PUBLISHED')}
          onDone={after}
          onClose={() => setDialog(null)}
        />
      ) : null}
      {dialog === 'unpublish' ? (
        <ActionDialog
          title="Gỡ đăng bài"
          message="Bài về bản nháp, người dùng không thấy nữa và bị bỏ khỏi mục nổi bật."
          confirmText="Gỡ đăng"
          successText="Đã gỡ đăng bài"
          onConfirm={() => articleService.changeStatus(a.id, 'DRAFT')}
          onDone={after}
          onClose={() => setDialog(null)}
        />
      ) : null}
      {dialog === 'delete' ? (
        <ActionDialog
          title="Xóa bài báo"
          message={`Xóa hẳn "${a.title}" và ảnh bìa trên Cloudinary. Không hoàn tác được.`}
          confirmText="Xóa bài"
          danger
          successText="Đã xóa bài báo"
          onConfirm={() => articleService.remove(a.id)}
          onDone={() => {
            onChanged();
            onClose();
          }}
          onClose={() => setDialog(null)}
        />
      ) : null}
      {dialog === 'featured' ? <FeaturedDialog article={a} onDone={after} onClose={() => setDialog(null)} /> : null}
      {dialog === 'discard' ? (
        <ActionDialog
          title="Bỏ thay đổi chưa lưu?"
          message="Các thay đổi trong form sẽ mất."
          confirmText="Bỏ thay đổi"
          danger
          onConfirm={() => Promise.resolve(true)}
          onDone={onClose}
          onClose={() => setDialog(null)}
        />
      ) : null}
    </Drawer>
  );
}
