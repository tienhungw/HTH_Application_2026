// Áp giao diện sáng / tối đã lưu trước khi vẽ trang để không nháy màu (file riêng để CSP không cần 'unsafe-inline').
(function () {
  var t = localStorage.getItem('runai-admin-theme');
  if (t === 'dark' || t === 'light') document.documentElement.setAttribute('data-theme', t);
})();
