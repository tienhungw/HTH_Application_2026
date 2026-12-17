import { useState } from 'react';

/** Ảnh đại diện (chỉ nhận https) hoặc chữ cái đầu. */
export function Avatar({ name, url }) {
  const [broken, setBroken] = useState(false);
  const initials = String(name || '?').trim().split(/\s+/).slice(-2).map((w) => w[0]).join('').toUpperCase();
  const safe = url && /^https:\/\//.test(url) && !broken;
  return (
    <div className="avatar">
      {safe ? <img src={url} alt="" loading="lazy" referrerPolicy="no-referrer" onError={() => setBroken(true)} /> : initials}
    </div>
  );
}

export function Person({ name, sub, url }) {
  return (
    <div className="person">
      <Avatar name={name} url={url} />
      <div className="who2">
        <span>{name || '—'}</span>
        {sub ? <small>{sub}</small> : null}
      </div>
    </div>
  );
}
