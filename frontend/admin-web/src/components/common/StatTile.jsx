/** Ô số liệu: nhãn, giá trị, dòng phụ; có onClick thì bấm để mở trang chi tiết. */
export function StatTile({ label, value, foot, onClick }) {
  const clickable = Boolean(onClick);
  return (
    <div
      className={`tile${clickable ? ' link' : ''}`}
      onClick={onClick}
      onKeyDown={clickable ? (e) => e.key === 'Enter' && onClick() : undefined}
      role={clickable ? 'link' : undefined}
      tabIndex={clickable ? 0 : undefined}
    >
      <div className="label" title={typeof label === 'string' ? label : undefined}>{label}</div>
      <div className="value">{value}</div>
      {foot ? <div className="foot">{foot}</div> : null}
    </div>
  );
}
