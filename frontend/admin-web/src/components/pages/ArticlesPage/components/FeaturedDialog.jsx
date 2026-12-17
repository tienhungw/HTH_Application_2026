import { useState } from 'react';
import { useAction } from '../../../../hooks/useAction';
import { articleService } from '../../../../service/articleService';
import { Dialog } from '../../../common/Dialog';
import { ErrorBanner } from '../../../common/Feedback';
import { Field } from '../../../common/Field';
import { fieldError } from '../../../../utils/form';

/** Đặt bài lên mục nổi bật của trang chủ (thứ tự 1–100, số nhỏ lên trước) hoặc bỏ nổi bật. */
export function FeaturedDialog({ article: a, onDone, onClose }) {
  const [order, setOrder] = useState(String(a.featuredOrder ?? 1));
  const { run, pending, error } = useAction();
  const n = Number(order);
  const valid = Number.isInteger(n) && n >= 1 && n <= 100;
  const submit = async (featured) => {
    const ok = await run(
      () => articleService.setFeatured(a.id, featured, featured ? n : undefined),
      featured ? 'Đã đặt bài nổi bật' : 'Đã bỏ nổi bật',
    );
    if (ok !== undefined) {
      onDone();
      onClose();
    }
  };
  return (
    <Dialog
      title="Bài nổi bật trên trang chủ"
      onClose={onClose}
      busy={pending}
      footer={
        <>
          {a.featured ? <button type="button" className="btn danger-outline" disabled={pending} onClick={() => submit(false)}>Bỏ nổi bật</button> : null}
          <div style={{ flex: 1 }} />
          <button type="button" className="btn" onClick={onClose} disabled={pending}>Hủy bỏ</button>
          <button type="button" className="btn primary" disabled={pending || !valid} onClick={() => submit(true)}>
            {a.featured ? 'Lưu thứ tự' : 'Đặt nổi bật'}
          </button>
        </>
      }
    >
      <form className="form" onSubmit={(e) => { e.preventDefault(); if (valid) submit(true); }}>
        <div className="dialog-message">"{a.title}" hiện ở khung nổi bật đầu trang tin tức; số thứ tự nhỏ lên trước.</div>
        <Field label="Thứ tự hiển thị" type="number" min={1} max={100} step={1} required value={order} onChange={(e) => setOrder(e.target.value)}
          error={!valid ? 'Số nguyên từ 1 đến 100' : fieldError(error, 'featuredOrder')} />
        <ErrorBanner error={error} what="Không lưu được" />
      </form>
    </Dialog>
  );
}
