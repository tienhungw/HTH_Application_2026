// Một tooltip dùng chung cho mọi biểu đồ (gắn thẳng vào body, dựng bằng textContent: tên từ API không chạy được HTML).
let el = null;

function host() {
  if (!el) {
    el = document.createElement('div');
    el.className = 'tooltip';
    el.setAttribute('role', 'tooltip');
    el.hidden = true;
    document.body.append(el);
  }
  return el;
}

/** rows: [{value, label?, color?}] — giá trị đậm đứng trước, tên chuỗi phụ đứng sau. */
export function showTip(evt, title, rows) {
  const box = host();
  box.replaceChildren();
  if (title) {
    const t = document.createElement('div');
    t.className = 'tt-title';
    t.textContent = title;
    box.append(t);
  }
  for (const r of rows) {
    const row = document.createElement('div');
    row.className = 'tt-row';
    if (r.color) {
      const k = document.createElement('i');
      k.className = 'tt-key';
      k.style.background = r.color;
      row.append(k);
    }
    const b = document.createElement('b');
    b.textContent = r.value;
    row.append(b);
    if (r.label) {
      const s = document.createElement('span');
      s.textContent = r.label;
      row.append(s);
    }
    box.append(row);
  }
  box.hidden = false;
  let x;
  let y;
  if (evt?.clientX !== undefined) {
    x = evt.clientX + 14;
    y = evt.clientY + 14;
  } else {
    const r = evt.currentTarget.getBoundingClientRect();
    x = r.right + 6;
    y = r.top;
  }
  const rect = box.getBoundingClientRect();
  if (x + rect.width > window.innerWidth - 8) x = Math.max(8, x - rect.width - 28);
  if (y + rect.height > window.innerHeight - 8) y = Math.max(8, y - rect.height - 28);
  box.style.left = `${x}px`;
  box.style.top = `${y}px`;
}

export function hideTip() {
  if (el) el.hidden = true;
}

/** Màu danh mục theo slot cố định (không xoay vòng theo thứ hạng). */
export const seriesColor = (i) => `var(--s${(i % 8) + 1})`;
