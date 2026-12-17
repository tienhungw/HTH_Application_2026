import { useState } from 'react';

/** Form đăng nhập: email hoặc số điện thoại + mật khẩu; lỗi từ server hiển thị ngay dưới form. */
export function LoginForm({ onSubmit, notice }) {
  const [identifier, setIdentifier] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      await onSubmit(identifier.trim(), password);
    } catch (ex) {
      setError(ex.message);
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit} noValidate={false}>
      <div className="field">
        <label htmlFor="identifier">Email hoặc số điện thoại</label>
        <input id="identifier" className="input" name="username" autoComplete="username" required autoFocus
          value={identifier} onChange={(e) => setIdentifier(e.target.value)} />
      </div>
      <div className="field">
        <label htmlFor="password">Mật khẩu</label>
        <input id="password" className="input" name="password" type="password" autoComplete="current-password" required
          value={password} onChange={(e) => setPassword(e.target.value)} />
      </div>
      {error ? <div className="form-error" role="alert">{error}</div> : <div className="form-note">{notice}</div>}
      <button className="btn primary block" type="submit" disabled={busy}>{busy ? 'Đang đăng nhập…' : 'Đăng nhập'}</button>
    </form>
  );
}
