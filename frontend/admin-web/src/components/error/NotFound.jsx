import { Link } from 'react-router-dom';

export default function NotFound() {
  return (
    <main className="error-page">
      <div>
        <div className="code">404</div>
        <h1>Không tìm thấy trang</h1>
        <p>Đường dẫn không tồn tại hoặc đã đổi.</p>
        <Link className="btn primary" to="/">Về tổng quan</Link>
      </div>
    </main>
  );
}
