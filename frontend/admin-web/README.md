# VataS Admin Web

Trang quản trị dạng web để thống kê, theo dõi tổng quan toàn bộ hệ thống: người dùng, buổi chạy và an toàn
(SOS, nhịp tim, gian lận GPS), CLB và sự kiện, thiết bị IoT, phản hồi, gợi ý tuyến AI.
Chỉ tài khoản có quyền `ADMIN` đăng nhập được.

Ngoài thống kê, admin thao tác được ngay trên trang (mỗi thao tác đều hỏi xác nhận, thao tác khó hoàn tác bắt buộc lý do):

| Trang | Thao tác |
|---|---|
| Người dùng | Khóa / mở khóa tài khoản (đăng xuất khỏi mọi thiết bị), xem lịch sử đăng nhập và lịch sử trạng thái |
| Buổi chạy & an toàn | Kết luận buổi chạy bị gắn cờ: hợp lệ (bỏ cờ) hoặc xác nhận gian lận, kèm ghi chú |
| CLB & sự kiện | Duyệt / từ chối yêu cầu tạo CLB; tạm đình chỉ / mở lại / xóa CLB; hủy sự kiện |
| Thiết bị IoT | Đăng ký thiết bị (hiện mật khẩu MQTT một lần), vô hiệu hóa / bật lại, gỡ tài khoản đang ghép, cấp lại mật khẩu MQTT, lịch sử thiết bị |
| Phản hồi | Nhận xử lý, giải quyết hoặc từ chối kèm ghi chú gửi người báo cáo |
| Bài báo | Viết / sửa bài (Markdown, xem trước, ảnh bìa upload lên Cloudinary), đăng / gỡ đăng, đặt nổi bật, xóa |
| Gợi ý tuyến AI | Chạy job huấn luyện lại ngay, quay về phiên bản mô hình trước |

- Truy cập (khi chạy bằng Docker): <http://localhost/admin/>
- Công nghệ: React 19, React Router 7, Vite, Vitest. Biểu đồ vẽ bằng SVG, không dùng thư viện biểu đồ.

## Chạy khi phát triển

Cần backend đang chạy bằng `docker compose up -d` ở thư mục gốc (nginx ở cổng 80).

```bash
npm install
npm run dev      # http://localhost:5173/admin/ (proxy /api sang http://localhost)
npm test         # Vitest
npm run lint     # ESLint
npm run build    # ra thư mục dist/
```

## Chạy bằng Docker

Service `admin-web` trong `docker-compose.yml` build từ `Dockerfile` ở thư mục này, rồi nginx chính chuyển tiếp `/admin/` vào đó.

```bash
COMPOSE_BAKE=false docker compose build admin-web
docker compose up -d admin-web nginx
```

## Cấu trúc thư mục

```
src/
├── components/
│   ├── authentication/   RequireAdmin: chặn route khi chưa đăng nhập hoặc không phải ADMIN
│   ├── config/           apiConfig, navigation (menu), labels (nhãn tiếng Việt cho enum)
│   ├── css/              components.css, charts.css
│   ├── error/            AccessDenied.jsx, NotFound.jsx
│   ├── layout/           AdminLayout, Sidebar, Topbar
│   ├── common/           Card, DataTable, Drawer, Dialog, ActionDialog, Field, Toaster, Markdown…
│   ├── charts/           ColumnChart, AreaChart, DonutChart, HBarChart, SegmentedBar, Meter, TrackPreview
│   └── pages/            mỗi trang một thư mục: XPage.jsx + components/
│       ├── LoginPage  OverviewPage  UsersPage  RunsPage
│       └── ClubsPage  DevicesPage   ReportsPage ArticlesPage RoutesPage
├── context/              AuthContext (phiên đăng nhập, tự làm mới token)
├── hooks/                useApi, usePagedList, useAction, useAutoRefresh, useDebounce, useElementWidth
├── service/              httpClient + service cho từng nhóm API /api/v1/admin/...
├── utils/                format (số, ngày giờ kiểu Việt Nam), chartScale, geo, cloudinary, form
├── App.jsx  App.css  App.test.jsx
├── index.jsx  index.css
├── store.js              trạng thái giao diện dùng chung (sáng/tối, tự làm mới, thông báo sau thao tác)
├── reportWebVitals.js  setupTests.js  logo.svg
```

Khác với cấu trúc Create React App: các file có JSX dùng đuôi `.jsx`, vì Vite yêu cầu.
`store.js` dùng `useSyncExternalStore` của React, không cần Redux.
