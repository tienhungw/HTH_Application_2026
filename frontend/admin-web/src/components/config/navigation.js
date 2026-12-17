/** Menu bên trái; path tương đối với basename /admin. */
export const NAV_ITEMS = [
  { path: '/', label: 'Tổng quan', title: 'Tổng quan hệ thống', icon: 'overview' },
  { path: '/users', label: 'Người dùng', title: 'Người dùng', icon: 'users' },
  { path: '/runs', label: 'Buổi chạy & an toàn', title: 'Buổi chạy & an toàn', icon: 'runs' },
  { path: '/clubs', label: 'CLB & sự kiện', title: 'Câu lạc bộ & sự kiện', icon: 'clubs' },
  { path: '/devices', label: 'Thiết bị IoT', title: 'Thiết bị IoT', icon: 'devices' },
  { path: '/reports', label: 'Phản hồi', title: 'Phản hồi & báo cáo', icon: 'reports' },
  { path: '/articles', label: 'Bài báo', title: 'Bài báo trang chủ', icon: 'news' },
  { path: '/routes', label: 'Gợi ý tuyến AI', title: 'Gợi ý tuyến (AI)', icon: 'routes' },
];

export const titleOf = (pathname) => NAV_ITEMS.find((n) => n.path === pathname)?.title ?? 'VataS Admin';
