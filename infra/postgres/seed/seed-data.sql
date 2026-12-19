-- =====================================================================================================================
-- DỮ LIỆU MẪU VataS. Tự chạy mỗi lần "docker compose up -d" (service db-seed).
--
-- CÁCH SỬA
--   * Mỗi bảng là một lệnh INSERT INTO ... VALUES. Thêm dữ liệu = thêm một dòng, rồi chạy lại "docker compose up -d".
--   * ON CONFLICT DO NOTHING: dòng đã có trong database thì bỏ qua, nên chạy lại không bị nhân đôi, cũng không ghi đè.
--   * Muốn bớt hoặc sửa dòng đã nạp: sửa file rồi làm mới (MẤT HẾT dữ liệu): docker compose down -v && docker compose up -d
--
-- QUY ƯỚC
--   * :'minhanh', :'clb_hadong'... là tên gọi tắt của ID, khai báo ở ngay bên dưới.
--   * Bảng có id dạng số thì id mẫu bắt đầu từ 900001 để không đụng dữ liệu người dùng tạo. Thêm dòng thì dùng số kế tiếp.
--   * CURRENT_DATE - 3 + TIME '05:30' = 05:30 sáng của 3 ngày trước ngày nạp. Dấu + là tương lai.
--   * Không có dữ liệu gợi ý lộ trình: vào app bấm gợi ý là hệ thống tự sinh.
--
-- ĐĂNG NHẬP: <tên>@vatas.test, mật khẩu Vatas@2026. Admin dùng ADMIN_EMAIL / ADMIN_PASSWORD trong .env.
-- =====================================================================================================================
\set ON_ERROR_STOP on
\set QUIET on

-- Mật khẩu Vatas@2026 đã mã hóa BCrypt
\set mat_khau '$2a$10$Xj.E.g9lBhGt51M3GTGSW.k3fISIBJAGl3RQtbja5uYmr8Eoix9s.'

-- Người dùng
\set minhanh    '5eed0001-0000-4000-8000-000000000001'
\set duchuy     '5eed0001-0000-4000-8000-000000000002'
\set thuha      '5eed0001-0000-4000-8000-000000000003'
\set quangkhai  '5eed0001-0000-4000-8000-000000000004'
\set ngoclan    '5eed0001-0000-4000-8000-000000000005'
\set haidang    '5eed0001-0000-4000-8000-000000000006'
\set phuonglinh '5eed0001-0000-4000-8000-000000000007'
\set thanhnam   '5eed0001-0000-4000-8000-000000000008'
\set baotram    '5eed0001-0000-4000-8000-000000000009'
\set vanphuc    '5eed0001-0000-4000-8000-000000000010'
\set quocbao    '5eed0001-0000-4000-8000-000000000011'

-- Câu lạc bộ
\set clb_hadong '5eed0002-0000-4000-8000-000000000001'
\set clb_ptit   '5eed0002-0000-4000-8000-000000000002'
\set clb_hoguom '5eed0002-0000-4000-8000-000000000003'
\set clb_cuoituan '5eed0002-0000-4000-8000-000000000004'

-- Đường chạy dạng mã hóa của Google Maps, để vẽ bản đồ nhỏ trong bài chia sẻ, tin nhắn, lời mời
\set ma_vong_2km      'odx~BwxcdSkAcFaKB}@nMsPpDgAdAdBvBjFwD~Dg@xApB[`DpFkBTeH[q@dCWdEwD'
\set ma_vong_3km      'odx~BwxcdSeEvDeCVZp@UdH~@QvC~I`AfAlA]OzAuFhHiBYYfCeEi@YhDeBnBsBVmG_@g@qE|B}IaAwAw@I_AqBNaB|AwBB}@eBwBfAeApUuEZkEtHiAZhA'
\set ma_vong_5km      'odx~BwxcdSkAcFaKB}@nMsPpDe`@{QeEu@e@eDcOj]?tAuBzE`C`Ar@_AjCbF`MwEc@gBhAMk@cCvGUfG`CrHcApF{DdBvBjFwD~Dg@xApB[`DpFkBTeH[q@dCWdEwD'
\set ma_mot_chieu_3km 'odx~BwxcdSqE|D{MvAqKjCyH`GsHbAgGaCgO^aGoA{Bh@aCqAsOiCcClRmDuAqEbIiD~Dh@vA|AC'

-- Yêu cầu lập câu lạc bộ
\set yc_hadong  '5eed0011-0000-4000-8000-000000000001'
\set yc_ptit    '5eed0011-0000-4000-8000-000000000002'
\set yc_hoguom  '5eed0011-0000-4000-8000-000000000003'
\set yc_nuchay  '5eed0011-0000-4000-8000-000000000004'
\set yc_duaxe   '5eed0011-0000-4000-8000-000000000005'
\set yc_cuoituan '5eed0011-0000-4000-8000-000000000006'
\set yc_buoitoi '5eed0011-0000-4000-8000-000000000007'

-- Sự kiện câu lạc bộ
\set sk_50km      '5eed0003-0000-4000-8000-000000000001'
\set sk_5km       '5eed0003-0000-4000-8000-000000000002'
\set sk_chunhat   '5eed0003-0000-4000-8000-000000000003'
\set sk_khoidong  '5eed0003-0000-4000-8000-000000000004'
\set sk_tiepsuc   '5eed0003-0000-4000-8000-000000000005'
\set sk_xuyendem  '5eed0003-0000-4000-8000-000000000006'
\set sk_vanquan   '5eed0003-0000-4000-8000-000000000007'
\set sk_ptit      '5eed0003-0000-4000-8000-000000000008'
\set sk_1km       '5eed0003-0000-4000-8000-000000000009'

-- Thiết bị
\set vong1 '5eed0004-0000-4000-8000-000000000001'
\set vong2 '5eed0004-0000-4000-8000-000000000002'
\set vong3 '5eed0004-0000-4000-8000-000000000003'
\set vong4 '5eed0004-0000-4000-8000-000000000004'
\set vong5 '5eed0004-0000-4000-8000-000000000005'
-- Thiết bị THẬT duy nhất của nhóm (ESP32, MAC 14:33:5C:04:0D:5C). Không xóa
\set vong_that '5ffe04b4-9e46-4ba0-aaeb-d2c8a5ba66a5'

-- Buổi chạy
\set chay1  '5eed0005-0000-4000-8000-000000000001'
\set chay2  '5eed0005-0000-4000-8000-000000000002'
\set chay3  '5eed0005-0000-4000-8000-000000000003'
\set chay4  '5eed0005-0000-4000-8000-000000000004'
\set chay5  '5eed0005-0000-4000-8000-000000000005'
\set chay6  '5eed0005-0000-4000-8000-000000000006'
\set chay7  '5eed0005-0000-4000-8000-000000000007'
\set chay8  '5eed0005-0000-4000-8000-000000000008'
\set chay9  '5eed0005-0000-4000-8000-000000000009'
\set chay10 '5eed0005-0000-4000-8000-000000000010'
\set chay11 '5eed0005-0000-4000-8000-000000000011'
\set chay12 '5eed0005-0000-4000-8000-000000000012'
\set chay13 '5eed0005-0000-4000-8000-000000000013'
\set chay14 '5eed0005-0000-4000-8000-000000000014'
\set chay15 '5eed0005-0000-4000-8000-000000000015'
\set chay16 '5eed0005-0000-4000-8000-000000000016'
\set chay17 '5eed0005-0000-4000-8000-000000000017'
\set chay18 '5eed0005-0000-4000-8000-000000000018'
\set chay19 '5eed0005-0000-4000-8000-000000000019'
\set chay20 '5eed0005-0000-4000-8000-000000000020'
\set chay21 '5eed0005-0000-4000-8000-000000000021'
\set chay22 '5eed0005-0000-4000-8000-000000000022'
\set chay23 '5eed0005-0000-4000-8000-000000000023'
\set chay24 '5eed0005-0000-4000-8000-000000000024'
\set chay25 '5eed0005-0000-4000-8000-000000000025'
\set chay26 '5eed0005-0000-4000-8000-000000000026'
\set chay27 '5eed0005-0000-4000-8000-000000000027'
\set chay28 '5eed0005-0000-4000-8000-000000000028'
\set chay29 '5eed0005-0000-4000-8000-000000000029'
\set chay30 '5eed0005-0000-4000-8000-000000000030'

-- Hội thoại và SOS
\set chat_huy '5eed0008-0000-4000-8000-000000000001'
\set chat_ha  '5eed0008-0000-4000-8000-000000000002'
\set chat_dang '5eed0008-0000-4000-8000-000000000003'
\set sos_lan  '5eed0010-0000-4000-8000-000000000001'
\set sos_linh '5eed0010-0000-4000-8000-000000000002'
\set sos_dang '5eed0010-0000-4000-8000-000000000003'


-- #####################################################################################################################
-- 1. AUTH_DB: tài khoản
-- #####################################################################################################################
\connect auth_db
SET TIME ZONE 'Asia/Ho_Chi_Minh';

-- Lấy ID của admin (auth-service tự tạo từ .env) để dùng làm người duyệt, người viết bài ở các phần sau
SELECT id AS admin FROM accounts WHERE role = 'ADMIN' ORDER BY created_at LIMIT 1 \gset

-- Số điện thoại dùng đầu số 095 đã ngừng hoạt động để không nhắn nhầm người thật
INSERT INTO accounts (id, email, phone_number, password_hash, role, status, email_verified_at, profile_completed, created_at) VALUES
  (:'minhanh',    'minhanh@vatas.test',    '+84950000001', :'mat_khau', 'USER', 'ACTIVE', CURRENT_DATE - 120, true,  CURRENT_DATE - 120),
  (:'duchuy',     'duchuy@vatas.test',     '+84950000002', :'mat_khau', 'USER', 'ACTIVE', CURRENT_DATE - 118, true,  CURRENT_DATE - 118),
  (:'thuha',      'thuha@vatas.test',      '+84950000003', :'mat_khau', 'USER', 'ACTIVE', CURRENT_DATE - 100, true,  CURRENT_DATE - 100),
  (:'quangkhai',  'quangkhai@vatas.test',  '+84950000004', :'mat_khau', 'USER', 'ACTIVE', CURRENT_DATE - 110, true,  CURRENT_DATE - 110),
  (:'ngoclan',    'ngoclan@vatas.test',    '+84950000005', :'mat_khau', 'USER', 'ACTIVE', CURRENT_DATE - 95,  true,  CURRENT_DATE - 95),
  (:'haidang',    'haidang@vatas.test',    '+84950000006', :'mat_khau', 'USER', 'ACTIVE', CURRENT_DATE - 80,  true,  CURRENT_DATE - 80),
  (:'phuonglinh', 'phuonglinh@vatas.test', '+84950000007', :'mat_khau', 'USER', 'ACTIVE', CURRENT_DATE - 40,  true,  CURRENT_DATE - 40),
  (:'thanhnam',   'thanhnam@vatas.test',   '+84950000008', :'mat_khau', 'USER', 'LOCKED', CURRENT_DATE - 90,  true,  CURRENT_DATE - 90),
  (:'baotram',    'baotram@vatas.test',    '+84950000009', :'mat_khau', 'USER', 'ACTIVE', CURRENT_DATE - 1,   false, CURRENT_DATE - 1),
  (:'vanphuc',    'vanphuc@vatas.test',    '+84950000010', :'mat_khau', 'USER', 'PENDING_VERIFICATION', NULL, false, CURRENT_DATE)
ON CONFLICT DO NOTHING;

-- Tài khoản đã xóa thì phải có deleted_at
INSERT INTO accounts (id, email, phone_number, password_hash, role, status, email_verified_at, profile_completed, created_at, deleted_at) VALUES
  (:'quocbao', 'quocbao@vatas.test', '+84950000011', :'mat_khau', 'USER', 'DELETED', CURRENT_DATE - 85, true, CURRENT_DATE - 85, CURRENT_DATE - 20)
ON CONFLICT DO NOTHING;

-- Tài khoản liên kết Google / Facebook (mã giả, chỉ để hiển thị trong cài đặt)
INSERT INTO account_identities (id, account_id, provider, provider_user_id, email, linked_at) VALUES
  (900001, :'minhanh',   'GOOGLE',   'seed-google-1',   'minhanh@vatas.test', CURRENT_DATE - 100),
  (900002, :'quangkhai', 'FACEBOOK', 'seed-facebook-1', NULL,                 CURRENT_DATE - 60)
ON CONFLICT DO NOTHING;

-- Lịch sử đăng nhập. session_id: mỗi lần đăng nhập một giá trị khác nhau
INSERT INTO login_history (id, account_id, session_id, method, ip_address, user_agent, logged_in_at) VALUES
  (900001, :'minhanh',   'seed-session-1', 'REGISTRATION_VERIFIED', '192.168.1.11', 'VataS/1.0 (Android 14; Pixel 7)',       CURRENT_DATE - 120),
  (900002, :'minhanh',   'seed-session-2', 'LOGIN',                 '192.168.1.11', 'VataS/1.0 (Android 14; Pixel 7)',       CURRENT_DATE - 30 + TIME '19:10'),
  (900003, :'minhanh',   'seed-session-3', 'GOOGLE',                '192.168.1.11', 'VataS/1.0 (Android 14; Pixel 7)',       CURRENT_DATE - 2 + TIME '05:10'),
  (900004, :'duchuy',    'seed-session-4', 'LOGIN',                 '192.168.1.12', 'VataS/1.0 (Android 13; Galaxy S21)',    CURRENT_DATE - 1 + TIME '17:30'),
  (900005, :'thuha',     'seed-session-5', 'PASSWORD_CHANGED',      '192.168.1.13', 'VataS/1.0 (Android 12; Redmi Note 11)', CURRENT_DATE - 15 + TIME '21:00'),
  (900006, :'quangkhai', 'seed-session-6', 'FACEBOOK',              '192.168.1.14', 'VataS/1.0 (Android 14; Galaxy A54)',    CURRENT_DATE - 3 + TIME '06:05'),
  (900007, :'ngoclan',   'seed-session-7', 'LOGIN',                 '192.168.1.15', 'VataS/1.0 (Android 13; Oppo Reno8)',    CURRENT_DATE - 4 + TIME '05:40'),
  (900008, :'baotram',   'seed-session-8', 'REGISTRATION_VERIFIED', '192.168.1.19', 'VataS/1.0 (Android 14; Vivo V29)',      CURRENT_DATE - 1 + TIME '22:05')
ON CONFLICT DO NOTHING;

-- Lịch sử khóa / mở khóa tài khoản
INSERT INTO account_status_logs (id, account_id, from_status, to_status, reason, performed_by, created_at) VALUES
  (900001, :'haidang',  'ACTIVE', 'LOCKED', 'Nghi dùng xe máy để tăng thành tích', :'admin', CURRENT_DATE - 30 + TIME '09:00'),
  (900002, :'haidang',  'LOCKED', 'ACTIVE', 'Đã giải trình, nhắc nhở lần đầu',     :'admin', CURRENT_DATE - 28 + TIME '15:00'),
  (900003, :'thanhnam', 'ACTIVE', 'LOCKED', 'Nhắn tin quấy rối người dùng khác',   :'admin', CURRENT_DATE - 12 + TIME '10:30'),
  (900004, :'quocbao',  'ACTIVE', 'DELETED', 'Không còn nhu cầu sử dụng',          :'quocbao', CURRENT_DATE - 20 + TIME '10:00')
ON CONFLICT DO NOTHING;


-- #####################################################################################################################
-- 2. USER_DB: hồ sơ, sức khỏe, liên hệ khẩn cấp
-- #####################################################################################################################
\connect user_db
SET TIME ZONE 'Asia/Ho_Chi_Minh';

-- total_distance_m, total_runs: tổng các buổi chạy của người đó ở phần 4 (không tính buổi gian lận)
-- onboarding_completed_at = NULL: chưa điền hồ sơ, app sẽ mở màn hình hoàn thiện hồ sơ
INSERT INTO user_profiles (user_id, display_name, email, phone_number, account_status, date_of_birth, bio, language, onboarding_completed_at, total_distance_m, total_runs, created_at) VALUES
  (:'minhanh',    'Nguyễn Minh Anh', 'minhanh@vatas.test',    '+84950000001', 'ACTIVE', '1999-03-12', 'Chạy sáng quanh Hà Đông, mục tiêu 10 km dưới 60 phút.', 'vi', CURRENT_DATE - 120, 24000, 7, CURRENT_DATE - 120),
  (:'duchuy',     'Trần Đức Huy',    'duchuy@vatas.test',     '+84950000002', 'ACTIVE', '1996-07-25', 'Thích chạy tốc độ và chinh phục kỷ lục cá nhân.',       'vi', CURRENT_DATE - 118, 25000, 6, CURRENT_DATE - 118),
  (:'thuha',      'Lê Thu Hà',       'thuha@vatas.test',      '+84950000003', 'ACTIVE', '2001-11-02', 'Mới tập chạy, ưu tiên sức khỏe.',                       'vi', CURRENT_DATE - 100, 9000,  4, CURRENT_DATE - 100),
  (:'quangkhai',  'Phạm Quang Khải', 'quangkhai@vatas.test',  '+84950000004', 'ACTIVE', '1994-01-18', 'Trưởng nhóm chạy PTIT.',                                'en', CURRENT_DATE - 110, 18000, 4, CURRENT_DATE - 110),
  (:'ngoclan',    'Hoàng Ngọc Lan',  'ngoclan@vatas.test',    '+84950000005', 'ACTIVE', '1988-09-30', 'Chạy nhẹ để theo dõi tim mạch.',                        'vi', CURRENT_DATE - 95,  6000,  3, CURRENT_DATE - 95),
  (:'haidang',    'Vũ Hải Đăng',     'haidang@vatas.test',    '+84950000006', 'ACTIVE', '2003-05-14', NULL,                                                    'vi', CURRENT_DATE - 80,  10000, 3, CURRENT_DATE - 80),
  (:'phuonglinh', 'Đỗ Phương Linh',  'phuonglinh@vatas.test', '+84950000007', 'ACTIVE', '2000-12-08', 'Tìm bạn chạy cùng buổi tối.',                           'vi', CURRENT_DATE - 40,  3000,  1, CURRENT_DATE - 40),
  (:'thanhnam',   'Bùi Thành Nam',   'thanhnam@vatas.test',   '+84950000008', 'LOCKED', '1992-04-04', NULL,                                                    'vi', CURRENT_DATE - 90,  0,     0, CURRENT_DATE - 90),
  (:'baotram',    'Ngô Bảo Trâm',    'baotram@vatas.test',    '+84950000009', 'ACTIVE', NULL,         NULL,                                                    'vi', NULL,               0,     0, CURRENT_DATE - 1)
ON CONFLICT DO NOTHING;

-- hr_alert_threshold: ngưỡng cảnh báo nhịp tim tự đặt, NULL = hệ thống tính theo tuổi
INSERT INTO health_profiles (user_id, gender, height_cm, weight_kg, has_medical_condition, other_condition_note, hr_alert_threshold) VALUES
  (:'minhanh',    'FEMALE', 163, 54.0, false, NULL,                                NULL),
  (:'duchuy',     'MALE',   174, 68.5, false, NULL,                                NULL),
  (:'thuha',      'FEMALE', 158, 49.5, true,  NULL,                                NULL),
  (:'quangkhai',  'MALE',   171, 72.0, false, NULL,                                175),
  (:'ngoclan',    'FEMALE', 160, 57.0, true,  'Đang dùng thuốc huyết áp mỗi sáng', 150),
  (:'haidang',    'MALE',   178, 70.0, false, NULL,                                NULL),
  (:'phuonglinh', 'FEMALE', 165, 52.0, false, NULL,                                NULL),
  (:'thanhnam',   'MALE',   169, 75.0, false, NULL,                                NULL)
ON CONFLICT DO NOTHING;

-- condition_id: 1 tim mạch, 2 tăng huyết áp, 3 tiền đình, 4 hen suyễn, 5 tiểu đường, 6 xương khớp, 7 động kinh
INSERT INTO user_medical_conditions (id, user_id, condition_id, note) VALUES
  (900001, :'ngoclan', 1, 'Rối loạn nhịp nhẹ'),
  (900002, :'ngoclan', 2, NULL),
  (900003, :'thuha',   4, 'Mang theo ống xịt')
ON CONFLICT DO NOTHING;

-- Người nhận tin khi bấm SOS. Mỗi người dùng chỉ một liên hệ is_default = true
INSERT INTO emergency_contacts (id, user_id, contact_name, phone_number, relationship, is_default) VALUES
  (900001, :'minhanh',    'Nguyễn Văn Hùng', '+84950000101', 'Bố',       true),
  (900002, :'minhanh',    'Trần Thị Mai',    '+84950000102', 'Mẹ',       false),
  (900003, :'duchuy',     'Trần Minh Quân',  '+84950000103', 'Anh trai', true),
  (900004, :'thuha',      'Lê Văn Dũng',     '+84950000104', 'Bố',       true),
  (900005, :'quangkhai',  'Phạm Thu Trang',  '+84950000105', 'Vợ',       true),
  (900006, :'ngoclan',    'Đỗ Quốc Việt',    '+84950000106', 'Chồng',    true),
  (900007, :'phuonglinh', 'Đỗ Văn Thành',    '+84950000107', 'Bố',       true),
  (900008, :'ngoclan',    'Hoàng Ngọc Mai',  '+84950000108', 'Chị gái',  false),
  (900009, :'haidang',    'Vũ Hoàng Long',   '+84950000109', 'Anh trai', true)
ON CONFLICT DO NOTHING;


-- #####################################################################################################################
-- 3. DEVICE_DB: thiết bị đeo tay. Thêm thiết bị thì thêm cả mã vào infra/mosquitto/seed-devices.sh
-- #####################################################################################################################
\connect device_db
SET TIME ZONE 'Asia/Ho_Chi_Minh';

-- device_code_hash (dòng thứ hai của mỗi thiết bị) = HMAC-SHA512 của mã thiết bị với DEVICE_CODE_HMAC_SECRET trong .env.
-- ĐỔI KHÓA ĐÓ (hoặc sang máy dùng .env khác) THÌ PHẢI TÍNH LẠI CẢ 6 chuỗi, nếu không sẽ không ghép được thiết bị bằng mã:
--   printf '%s' 'hth-5eed00000001' | openssl dgst -sha512 -hmac '<giá trị DEVICE_CODE_HMAC_SECRET>'
-- Trạng thái: PAIRED đã ghép, AVAILABLE chưa ai ghép, DISABLED admin đã khóa
INSERT INTO devices (id, device_code, name, firmware_version, lifecycle_status, last_seen_at, created_by, created_at, device_code_hash) VALUES
  (:'vong1', 'hth-5eed00000001', 'Vòng tay 01 (dùng chung)', '1.2.0', 'PAIRED',    CURRENT_DATE - 1 + TIME '06:10', :'admin', CURRENT_DATE - 115,
   '6ce5afca57e922832e8b991e2c5e42bf8510871fece553250a1ae4887ea31f8b560eca262d3d395187d9ff49319266f14c73235cd4b42264dae11b11c0c4cb4e'),
  (:'vong2', 'hth-5eed00000002', 'Vòng tay 02 (dùng chung)', '1.2.0', 'PAIRED',    CURRENT_DATE - 1 + TIME '18:40', :'admin', CURRENT_DATE - 115,
   '6e511d41b120e3d7a7aea221434b23b41e9e43711850aa104cf2c2671a7cb96fcc07b31116d7f72a95b8dcdac0af2869c92b70c36e2e4f33fa790efdcc87f919'),
  (:'vong3', 'hth-5eed00000003', 'Vòng tay 03 (dùng chung)', '1.1.0', 'PAIRED',    CURRENT_DATE - 2 + TIME '17:30', :'admin', CURRENT_DATE - 115,
   'b4603498d2584345e84dca4eed97481c9b4422148fd69dea103fc05b0fc8a80357953a45253741b10d47e943b0894f90df2e94274ba03c633ac0b1f438775e89'),
  (:'vong4', 'hth-5eed00000004', 'Vòng tay 04 (chưa ghép)',  '1.2.0', 'AVAILABLE', CURRENT_DATE - 12,               :'admin', CURRENT_DATE - 115,
   'd03e4a1e46b35c169cb84620a866ad675d47ae89328ef1f64070dc1a85a9dc514936772c25fac05072bc324e39ec653af9ab23e9819889d6e4dbba875f2b6c56'),
  (:'vong5', 'hth-5eed00000005', 'Vòng tay 05 (hỏng)',       '1.0.0', 'DISABLED',  CURRENT_DATE - 48,               :'admin', CURRENT_DATE - 115,
   'efbe24cd3f4c111329ecfbc7041345cf3535cb9c55b225fb036a347e0628b571b99a2bf09533fbd12571e995a2244e8d962ee5e1a2f58e238ef709da4f6698f0')
ON CONFLICT DO NOTHING;

-- Thiết bị thật: để AVAILABLE, vào app nhập mã hth-14335c040d5c để ghép. last_seen_at = NULL: tự cập nhật khi thiết bị kết nối
INSERT INTO devices (id, device_code, name, firmware_version, lifecycle_status, last_seen_at, created_by, created_at, device_code_hash) VALUES
  (:'vong_that', 'hth-14335c040d5c', 'Tiến Hưng', '1.2.0', 'AVAILABLE', NULL, :'admin', TIMESTAMPTZ '2026-12-06 02:28:08+07',
   'ed71c453389c1952d547be9dc3f92ca594f90307710a3aa53701505b5b7f87a063bff551ef3db8e6f046ba32fdf95058f4105de6cd2780d08605f1eda13a5646')
ON CONFLICT DO NOTHING;

-- Mỗi người ghép một thiết bị, mỗi thiết bị tối đa 3 người
INSERT INTO device_pairings (id, device_id, user_id, paired_at) VALUES
  (900001, :'vong1', :'minhanh',   CURRENT_DATE - 110),
  (900002, :'vong1', :'thuha',     CURRENT_DATE - 95),
  (900003, :'vong2', :'duchuy',    CURRENT_DATE - 110),
  (900004, :'vong2', :'quangkhai', CURRENT_DATE - 100),
  (900005, :'vong3', :'ngoclan',   CURRENT_DATE - 90),
  (900006, :'vong3', :'haidang',   CURRENT_DATE - 75),
  (900007, :'vong3', :'phuonglinh', CURRENT_DATE - 38)
ON CONFLICT DO NOTHING;

-- Đã gỡ ghép
INSERT INTO device_pairings (id, device_id, user_id, paired_at, unpaired_at, unpaired_reason) VALUES
  (900008, :'vong5', :'duchuy',   CURRENT_DATE - 114, CURRENT_DATE - 111, 'USER_REQUEST'),
  (900009, :'vong4', :'thanhnam', CURRENT_DATE - 85,  CURRENT_DATE - 12,  'ADMIN_REQUEST'),
  (900010, :'vong4', :'quocbao',  CURRENT_DATE - 60,  CURRENT_DATE - 20,  'ACCOUNT_DELETED')
ON CONFLICT DO NOTHING;

-- Lịch sử thiết bị
INSERT INTO device_history (id, device_id, user_id, event_type, reason, note, performed_by, created_at) VALUES
  (900001, :'vong1', :'minhanh',   'PAIRED',           'USER_REQUEST',      NULL,                     :'minhanh',   CURRENT_DATE - 110),
  (900002, :'vong1', :'thuha',     'PAIRED',           'USER_REQUEST',      NULL,                     :'thuha',     CURRENT_DATE - 95),
  (900003, :'vong1', NULL,         'ONLINE',           'MQTT_CONNECTED',    NULL,                     NULL,         CURRENT_DATE - 1 + TIME '05:25'),
  (900004, :'vong1', NULL,         'OFFLINE',          'LAST_WILL',         NULL,                     NULL,         CURRENT_DATE - 1 + TIME '06:10'),
  (900005, :'vong2', :'duchuy',    'PAIRED',           'USER_REQUEST',      NULL,                     :'duchuy',    CURRENT_DATE - 110),
  (900006, :'vong2', :'quangkhai', 'PAIRED',           'USER_REQUEST',      NULL,                     :'quangkhai', CURRENT_DATE - 100),
  (900007, :'vong3', :'ngoclan',   'PAIRED',           'USER_REQUEST',      NULL,                     :'ngoclan',   CURRENT_DATE - 90),
  (900008, :'vong3', :'haidang',   'PAIRED',           'USER_REQUEST',      NULL,                     :'haidang',   CURRENT_DATE - 75),
  (900009, :'vong3', :'haidang',   'LOCATION_ANOMALY', 'IMPOSSIBLE_TRAVEL', '1.4 km, ~312 km/h',      :'haidang',   CURRENT_DATE - 18 + TIME '17:06'),
  (900010, :'vong5', NULL,         'DISABLED',         'ADMIN_REQUEST',     'Hỏng cảm biến nhịp tim', :'admin',     CURRENT_DATE - 48),
  (900011, :'vong3', :'phuonglinh', 'PAIRED',          'USER_REQUEST',      NULL,                     :'phuonglinh', CURRENT_DATE - 38),
  (900012, :'vong5', :'duchuy',    'PAIRED',           'USER_REQUEST',      NULL,                     :'duchuy',    CURRENT_DATE - 114),
  (900013, :'vong5', :'duchuy',    'UNPAIRED',         'USER_REQUEST',      NULL,                     :'duchuy',    CURRENT_DATE - 111),
  (900014, :'vong4', :'thanhnam',  'PAIRED',           'USER_REQUEST',      NULL,                     :'thanhnam',  CURRENT_DATE - 85),
  (900015, :'vong4', :'quocbao',   'PAIRED',           'USER_REQUEST',      NULL,                     :'quocbao',   CURRENT_DATE - 60),
  (900016, :'vong4', :'quocbao',   'UNPAIRED',         'ACCOUNT_DELETED',   NULL,                     NULL,         CURRENT_DATE - 20),
  (900017, :'vong4', :'thanhnam',  'UNPAIRED',         'ADMIN_REQUEST',     'Tài khoản bị khóa',      :'admin',     CURRENT_DATE - 12),
  (900018, :'vong1', :'minhanh',   'SESSION_STARTED',  'RUN_STARTED',       NULL,                     :'minhanh',   CURRENT_DATE - 1 + TIME '05:30'),
  (900019, :'vong1', :'minhanh',   'SESSION_ENDED',    'RUN_ENDED',         NULL,                     :'minhanh',   CURRENT_DATE - 1 + TIME '06:01:40'),
  (900020, :'vong2', NULL,         'OFFLINE',          'HEARTBEAT_TIMEOUT', NULL,                     NULL,         CURRENT_DATE - 1 + TIME '18:40')
ON CONFLICT DO NOTHING;


-- #####################################################################################################################
-- 4. RUNNING_DB: buổi chạy, nhịp tim, SOS, đánh giá (30 buổi, trải trong 41 ngày)
--    Thêm một buổi thì nhớ cộng vào total_distance_m, total_runs ở phần 2, và bảng xếp hạng ở phần 5 nếu thuộc sự kiện.
-- #####################################################################################################################
\connect running_db
SET TIME ZONE 'Asia/Ho_Chi_Minh';

-- Bảng runs bắt buộc có đường chạy. Các buổi mẫu dùng chung những đường dưới đây (tọa độ: kinh độ vĩ độ)
--   vet_...: đoạn đã chạy thật của hai buổi dừng giữa chừng
\set vong_2km      'SRID=4326;LINESTRING(105.70140 20.93656, 105.70254 20.93694, 105.70252 20.93887, 105.70020 20.93918, 105.69931 20.94200, 105.69896 20.94236, 105.69836 20.94185, 105.69928 20.94067, 105.69948 20.93971, 105.69891 20.93926, 105.69810 20.93940, 105.69864 20.93819, 105.70011 20.93808, 105.70036 20.93822, 105.70048 20.93755, 105.70140 20.93656)'
\set vong_3km      'SRID=4326;LINESTRING(105.70140 20.93656, 105.70048 20.93755, 105.70036 20.93822, 105.70011 20.93808, 105.69864 20.93819, 105.69873 20.93787, 105.69697 20.93711, 105.69661 20.93678, 105.69676 20.93639, 105.69630 20.93647, 105.69481 20.93770, 105.69494 20.93823, 105.69426 20.93836, 105.69447 20.93935, 105.69362 20.93948, 105.69306 20.93999, 105.69294 20.94057, 105.69310 20.94192, 105.69415 20.94212, 105.69590 20.94149, 105.69634 20.94182, 105.69639 20.94210, 105.69696 20.94242, 105.69745 20.94234, 105.69805 20.94187, 105.69836 20.94185, 105.69896 20.94236, 105.69931 20.94200, 105.70038 20.93839, 105.70140 20.93825, 105.70177 20.93670, 105.70140 20.93656)'
\set vong_5km      'SRID=4326;LINESTRING(105.70140 20.93656, 105.70254 20.93694, 105.70252 20.93887, 105.70020 20.93918, 105.69931 20.94200, 105.70233 20.94731, 105.70260 20.94830, 105.70343 20.94849, 105.69857 20.95107, 105.69814 20.95107, 105.69704 20.95166, 105.69671 20.95101, 105.69703 20.95075, 105.69589 20.95005, 105.69697 20.94780, 105.69749 20.94798, 105.69756 20.94761, 105.69822 20.94783, 105.69833 20.94643, 105.69768 20.94511, 105.69802 20.94357, 105.69896 20.94236, 105.69836 20.94185, 105.69928 20.94067, 105.69948 20.93971, 105.69891 20.93926, 105.69810 20.93940, 105.69864 20.93819, 105.70011 20.93808, 105.70036 20.93822, 105.70048 20.93755, 105.70140 20.93656)'
\set mot_chieu_3km 'SRID=4326;LINESTRING(105.70140 20.93656, 105.70045 20.93761, 105.70001 20.93999, 105.69931 20.94200, 105.69802 20.94357, 105.69768 20.94511, 105.69833 20.94643, 105.69817 20.94903, 105.69857 20.95032, 105.69836 20.95094, 105.69877 20.95159, 105.69946 20.95425, 105.69635 20.95491, 105.69678 20.95578, 105.69516 20.95683, 105.69420 20.95768, 105.69376 20.95747, 105.69378 20.95700)'
\set vet_3km       'SRID=4326;LINESTRING(105.70140 20.93656, 105.70254 20.93694, 105.70252 20.93887, 105.70020 20.93918, 105.69931 20.94200, 105.70233 20.94731, 105.70260 20.94830, 105.70343 20.94849, 105.69857 20.95107, 105.69814 20.95107, 105.69704 20.95166, 105.69671 20.95101, 105.69703 20.95075, 105.69589 20.95005, 105.69661 20.94856)'
\set vet_60m       'SRID=4326;LINESTRING(105.70140 20.93656, 105.70100 20.93699)'

-- active_duration_ms: thời gian chạy (mili giây).  Nhịp tim trung bình = heart_rate_sum / heart_rate_samples
-- Mỗi buổi 2 dòng: dòng đầu là thông tin buổi chạy, dòng sau là đường chạy và các cột giống nhau
INSERT INTO runs (id, user_id, device_id, weight_kg, started_at, finished_at, active_duration_ms, distance_m, calories, max_speed_kmh, heart_rate_sum, heart_rate_samples, max_heart_rate, hr_alert_threshold,
                  route_id, route_request_id, route_type, route_distance_m, route_geom, track_geom, track_source, route_end_lat, route_end_lng, status, finish_reason, counted, completion_ratio) VALUES
  -- Minh Anh: được tính 7 buổi, 24 km. chay17: có tạm dừng 90 giây
  (:'chay1',  :'minhanh',    :'vong1', 54.0, CURRENT_DATE - 1  + TIME '05:30', CURRENT_DATE - 1  + TIME '06:01:40', 1900000, 5000, 262, 11.6, 15200, 100, 164, 174,
   '5eed0007-0000-4000-8000-000000000005', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 5000, :'vong_5km', :'vong_5km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay2',  :'minhanh',    :'vong1', 54.0, CURRENT_DATE - 3  + TIME '05:30', CURRENT_DATE - 3  + TIME '05:42:20', 740000, 2000, 104, 11.9, 15000, 100, 162, 174,
   '5eed0007-0000-4000-8000-000000000002', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 2000, :'vong_2km', :'vong_2km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay3',  :'minhanh',    :'vong1', 54.0, CURRENT_DATE - 8  + TIME '05:30', CURRENT_DATE - 8  + TIME '06:02:30', 1950000, 5000, 266, 11.3, 15100, 100, 165, 174,
   '5eed0007-0000-4000-8000-000000000005', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 5000, :'vong_5km', :'vong_5km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay4',  :'minhanh',    :'vong1', 54.0, CURRENT_DATE - 15 + TIME '05:30', CURRENT_DATE - 15 + TIME '05:42:30', 750000, 2000, 104, 11.7, 15300, 100, 166, 174,
   '5eed0007-0000-4000-8000-000000000002', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 2000, :'vong_2km', :'vong_2km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay16', :'minhanh',    :'vong1', 54.0, CURRENT_DATE - 22 + TIME '05:30', CURRENT_DATE - 22 + TIME '05:49', 1140000, 3000, 157, 11.6, 15200, 100, 165, 174,
   '5eed0007-0000-4000-8000-000000000004', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 3000, :'vong_3km', :'vong_3km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay17', :'minhanh',    :'vong1', 54.0, CURRENT_DATE - 33 + TIME '05:30', CURRENT_DATE - 33 + TIME '06:04:50', 2000000, 5000, 269, 11.0, 15400, 100, 167, 174,
   '5eed0007-0000-4000-8000-000000000005', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 5000, :'vong_5km', :'vong_5km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay18', :'minhanh',    :'vong1', 54.0, CURRENT_DATE - 41 + TIME '05:30', CURRENT_DATE - 41 + TIME '05:43', 780000, 2000, 106, 11.3, 15600, 100, 168, 174,
   '5eed0007-0000-4000-8000-000000000002', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 2000, :'vong_2km', :'vong_2km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  -- Đức Huy: được tính 6 buổi, 25 km
  (:'chay5',  :'duchuy',     :'vong2', 68.5, CURRENT_DATE - 1  + TIME '18:00', CURRENT_DATE - 1  + TIME '18:24:10', 1450000, 5000, 323, 15.1, 16300, 100, 178, 171,
   '5eed0007-0000-4000-8000-000000000005', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 5000, :'vong_5km', :'vong_5km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay6',  :'duchuy',     :'vong2', 68.5, CURRENT_DATE - 4  + TIME '18:00', CURRENT_DATE - 4  + TIME '18:09:20', 560000, 2000, 128, 15.7, 16600, 100, 180, 171,
   '5eed0007-0000-4000-8000-000000000002', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 2000, :'vong_2km', :'vong_2km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay7',  :'duchuy',     :'vong2', 68.5, CURRENT_DATE - 10 + TIME '18:00', CURRENT_DATE - 10 + TIME '18:25', 1500000, 5000, 327, 14.6, 16200, 100, 176, 171,
   '5eed0007-0000-4000-8000-000000000005', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 5000, :'vong_5km', :'vong_5km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay19', :'duchuy',     :'vong2', 68.5, CURRENT_DATE - 17 + TIME '18:00', CURRENT_DATE - 17 + TIME '18:14:30', 870000, 3000, 194, 15.1, 16400, 100, 177, 171,
   '5eed0007-0000-4000-8000-000000000004', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 3000, :'vong_3km', :'vong_3km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay20', :'duchuy',     :'vong2', 68.5, CURRENT_DATE - 35 + TIME '18:00', CURRENT_DATE - 35 + TIME '18:25:20', 1520000, 5000, 329, 14.4, 16200, 100, 175, 171,
   '5eed0007-0000-4000-8000-000000000005', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 5000, :'vong_5km', :'vong_5km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  -- Thu Hà: được tính 4 buổi, 9 km. chay21: tuyến một chiều
  (:'chay8',  :'thuha',      :'vong1', 49.5, CURRENT_DATE - 2  + TIME '19:00', CURRENT_DATE - 2  + TIME '19:14:20', 860000, 2000, 102, 10.2, 14800, 100, 160, 176,
   '5eed0007-0000-4000-8000-000000000002', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 2000, :'vong_2km', :'vong_2km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay9',  :'thuha',      :'vong1', 49.5, CURRENT_DATE - 6  + TIME '19:00', CURRENT_DATE - 6  + TIME '19:14:40', 880000, 2000, 104, 10.0, 15000, 100, 163, 176,
   '5eed0007-0000-4000-8000-000000000002', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 2000, :'vong_2km', :'vong_2km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay21', :'thuha',      :'vong1', 49.5, CURRENT_DATE - 12 + TIME '19:00', CURRENT_DATE - 12 + TIME '19:22', 1320000, 3000, 155, 10.0, 15000, 100, 164, 176,
   '5eed0007-0000-4000-8000-000000000003', '5eed0006-0000-4000-8000-000000000001', 'ONE_WAY', 3000, :'mot_chieu_3km', :'mot_chieu_3km', 'FULL', 20.95700, 105.69378, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay22', :'thuha',      :'vong1', 49.5, CURRENT_DATE - 27 + TIME '19:00', CURRENT_DATE - 27 + TIME '19:15', 900000, 2000, 104, 9.8, 15200, 100, 165, 176,
   '5eed0007-0000-4000-8000-000000000002', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 2000, :'vong_2km', :'vong_2km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  -- Quang Khải: được tính 4 buổi, 18 km
  (:'chay10', :'quangkhai',  :'vong2', 72.0, CURRENT_DATE - 3  + TIME '06:15', CURRENT_DATE - 3  + TIME '06:43', 1680000, 5000, 350, 13.1, 15800, 100, 171, 175,
   '5eed0007-0000-4000-8000-000000000005', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 5000, :'vong_5km', :'vong_5km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay23', :'quangkhai',  :'vong2', 72.0, CURRENT_DATE - 7  + TIME '06:15', CURRENT_DATE - 7  + TIME '06:43:20', 1700000, 5000, 350, 12.9, 15700, 100, 170, 175,
   '5eed0007-0000-4000-8000-000000000005', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 5000, :'vong_5km', :'vong_5km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay24', :'quangkhai',  :'vong2', 72.0, CURRENT_DATE - 13 + TIME '06:15', CURRENT_DATE - 13 + TIME '06:31:30', 990000, 3000, 210, 13.3, 15900, 100, 172, 175,
   '5eed0007-0000-4000-8000-000000000004', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 3000, :'vong_3km', :'vong_3km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay25', :'quangkhai',  :'vong2', 72.0, CURRENT_DATE - 24 + TIME '06:15', CURRENT_DATE - 24 + TIME '06:43:45', 1725000, 5000, 349, 12.7, 16000, 100, 173, 175,
   '5eed0007-0000-4000-8000-000000000005', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 5000, :'vong_5km', :'vong_5km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  -- Ngọc Lan: được tính 3 buổi, 6 km. chay12: nhịp tim vượt ngưỡng 5 lần, hệ thống tự gửi SOS
  (:'chay11', :'ngoclan',    :'vong3', 57.0, CURRENT_DATE - 4  + TIME '05:50', CURRENT_DATE - 4  + TIME '06:05:40', 940000, 2000, 119, 9.3, 13400, 100, 152, 150,
   '5eed0007-0000-4000-8000-000000000002', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 2000, :'vong_2km', :'vong_2km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay12', :'ngoclan',    :'vong3', 57.0, CURRENT_DATE - 14 + TIME '05:50', CURRENT_DATE - 14 + TIME '06:05', 900000, 2000, 120, 9.8, 14600, 100, 168, 150,
   '5eed0007-0000-4000-8000-000000000002', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 2000, :'vong_2km', :'vong_2km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'MANUAL', true, 1),
  (:'chay26', :'ngoclan',    :'vong3', 57.0, CURRENT_DATE - 26 + TIME '05:50', CURRENT_DATE - 26 + TIME '06:05:50', 950000, 2000, 119, 9.2, 13500, 100, 147, 150,
   '5eed0007-0000-4000-8000-000000000002', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 2000, :'vong_2km', :'vong_2km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  -- Hải Đăng: được tính 3 buổi, 10 km. chay27: dừng giữa chừng ở km 3
  (:'chay15', :'haidang',    :'vong3', 70.0, CURRENT_DATE - 9  + TIME '17:00', CURRENT_DATE - 9  + TIME '17:10:40', 640000, 2000, 137, 13.7, 16100, 100, 175, 177,
   '5eed0007-0000-4000-8000-000000000002', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 2000, :'vong_2km', :'vong_2km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay27', :'haidang',    :'vong3', 70.0, CURRENT_DATE - 26 + TIME '17:00', CURRENT_DATE - 26 + TIME '17:16:30', 990000, 3000, 205, 13.3, 16000, 100, 174, 177,
   '5eed0007-0000-4000-8000-000000000005', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 5000, :'vong_5km', :'vet_3km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'MANUAL', true, 0.6),
  -- Phương Linh: được tính 1 buổi, 3 km. chay29: bỏ dở, quá ngắn nên không tính (counted = false)
  (:'chay28', :'phuonglinh', :'vong3', 52.0, CURRENT_DATE - 5  + TIME '20:00', CURRENT_DATE - 5  + TIME '20:20:30', 1230000, 3000, 157, 10.7, 15200, 100, 166, 175,
   '5eed0007-0000-4000-8000-000000000003', '5eed0006-0000-4000-8000-000000000001', 'ONE_WAY', 3000, :'mot_chieu_3km', :'mot_chieu_3km', 'FULL', 20.95700, 105.69378, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay29', :'phuonglinh', :'vong3', 52.0, CURRENT_DATE - 20 + TIME '20:00', CURRENT_DATE - 20 + TIME '20:00:25', 25000, 60, 3, 10.5, 11800, 100, 121, 175,
   '5eed0007-0000-4000-8000-000000000004', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 3000, :'vong_3km', :'vet_60m', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ABANDONED', false, 0.02)
ON CONFLICT DO NOTHING;

-- Buổi chạy bị gắn cờ gian lận. integrity_status: SUSPECTED chờ admin xem xét, CONFIRMED_CHEAT đã kết luận gian lận, CLEARED đã bỏ cờ
INSERT INTO runs (id, user_id, device_id, weight_kg, started_at, finished_at, active_duration_ms, distance_m, calories, max_speed_kmh, heart_rate_sum, heart_rate_samples, max_heart_rate, hr_alert_threshold,
                  integrity_status, integrity_reasons, suspected_distance_m, suspected_ratio, reviewed_by, reviewed_at, review_note,
                  route_id, route_request_id, route_type, route_distance_m, route_geom, track_geom, track_source, route_end_lat, route_end_lng, status, finish_reason, counted, completion_ratio) VALUES
  (:'chay13', :'haidang',    :'vong3', 70.0, CURRENT_DATE - 2  + TIME '17:00', CURRENT_DATE - 2  + TIME '17:13:20', 800000, 5000, 261, 27.5, 9200, 100, 104, 177,
   'SUSPECTED', 'SUSTAINED_HIGH_SPEED,SPEED_HEART_RATE_MISMATCH', 3000, 0.6, NULL, NULL, NULL,
   '5eed0007-0000-4000-8000-000000000005', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 5000, :'vong_5km', :'vong_5km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay14', :'haidang',    :'vong3', 70.0, CURRENT_DATE - 18 + TIME '17:00', CURRENT_DATE - 18 + TIME '17:12', 720000, 5000, 235, 30.5, 8800, 100, 100, 177,
   'CONFIRMED_CHEAT', 'SUSTAINED_HIGH_SPEED,IMPOSSIBLE_TRAVEL', 3500, 0.7, :'admin', CURRENT_DATE - 17 + TIME '08:30', 'Tốc độ 25 km/h với nhịp tim 88: đi xe',
   '5eed0007-0000-4000-8000-000000000005', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 5000, :'vong_5km', :'vong_5km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1),
  (:'chay30', :'duchuy',     :'vong2', 68.5, CURRENT_DATE - 28 + TIME '18:00', CURRENT_DATE - 28 + TIME '18:24:40', 1480000, 5000, 325, 14.8, 16300, 100, 176, 171,
   'CLEARED', 'FREQUENT_JUMPS', 600, 0.12, :'admin', CURRENT_DATE - 27 + TIME '09:00', 'GPS nhiễu do nhà cao tầng, nhịp tim phù hợp với tốc độ',
   '5eed0007-0000-4000-8000-000000000005', '5eed0006-0000-4000-8000-000000000001', 'LOOP', 5000, :'vong_5km', :'vong_5km', 'FULL', 20.93656, 105.70140, 'FINISHED', 'AUTO_ARRIVED', true, 1)
ON CONFLICT DO NOTHING;

-- Từng đoạn bị gắn cờ trong ba buổi trên
INSERT INTO run_integrity_flags (id, run_id, reason, started_at, ended_at, avg_speed_kmh, max_speed_kmh, avg_heart_rate, distance_m, detail) VALUES
  (900001, :'chay13', 'SUSTAINED_HIGH_SPEED',      CURRENT_DATE - 2  + TIME '17:02', CURRENT_DATE - 2  + TIME '17:10', 22.5, 27.5, 92, 3000, NULL),
  (900002, :'chay13', 'SPEED_HEART_RATE_MISMATCH', CURRENT_DATE - 2  + TIME '17:02', CURRENT_DATE - 2  + TIME '17:10', 22.5, 27.5, 92, 3000, NULL),
  (900003, :'chay14', 'SUSTAINED_HIGH_SPEED',      CURRENT_DATE - 18 + TIME '17:02', CURRENT_DATE - 18 + TIME '17:10', 25.0, 30.5, 88, 3500, NULL),
  (900004, :'chay14', 'IMPOSSIBLE_TRAVEL',         CURRENT_DATE - 18 + TIME '17:06', CURRENT_DATE - 18 + TIME '17:06', NULL, 312,  88, 1400, '1.4 km, ~312 km/h'),
  (900005, :'chay30', 'FREQUENT_JUMPS',            CURRENT_DATE - 28 + TIME '18:05', CURRENT_DATE - 28 + TIME '18:09', 12.2, 14.8, 163, 600, 'Nhiều điểm GPS bị loại do nhảy')
ON CONFLICT DO NOTHING;

-- Thời gian từng km: (id, buổi chạy, km thứ mấy, số giây, nhịp tim trung bình)
INSERT INTO run_splits (id, run_id, km_index, duration_seconds, average_heart_rate) VALUES
  (900001, :'chay1', 1, 386, 146), (900002, :'chay1', 2, 378, 149), (900003, :'chay1', 3, 383, 152), (900004, :'chay1', 4, 379, 155), (900005, :'chay1', 5, 374, 158),
  (900006, :'chay2', 1, 376, 148), (900007, :'chay2', 2, 364, 152),
  (900008, :'chay3', 1, 396, 145), (900009, :'chay3', 2, 388, 148), (900010, :'chay3', 3, 393, 151), (900011, :'chay3', 4, 389, 154), (900012, :'chay3', 5, 384, 157),
  (900013, :'chay4', 1, 381, 151), (900014, :'chay4', 2, 369, 155),
  (900015, :'chay5', 1, 296, 157), (900016, :'chay5', 2, 288, 160), (900017, :'chay5', 3, 293, 163), (900018, :'chay5', 4, 289, 166), (900019, :'chay5', 5, 284, 169),
  (900020, :'chay6', 1, 286, 164), (900021, :'chay6', 2, 274, 168),
  (900022, :'chay7', 1, 306, 156), (900023, :'chay7', 2, 298, 159), (900024, :'chay7', 3, 303, 162), (900025, :'chay7', 4, 299, 165), (900026, :'chay7', 5, 294, 168),
  (900027, :'chay8', 1, 436, 146), (900028, :'chay8', 2, 424, 150),
  (900029, :'chay9', 1, 446, 148), (900030, :'chay9', 2, 434, 152),
  (900031, :'chay10', 1, 342, 152), (900032, :'chay10', 2, 334, 155), (900033, :'chay10', 3, 339, 158), (900034, :'chay10', 4, 335, 161), (900035, :'chay10', 5, 330, 164),
  (900036, :'chay11', 1, 476, 132), (900037, :'chay11', 2, 464, 136),
  (900038, :'chay12', 1, 456, 144), (900039, :'chay12', 2, 444, 148),
  (900040, :'chay13', 1, 166, 86), (900041, :'chay13', 2, 158, 89), (900042, :'chay13', 3, 163, 92), (900043, :'chay13', 4, 159, 95), (900044, :'chay13', 5, 154, 98),
  (900045, :'chay14', 1, 150, 82), (900046, :'chay14', 2, 142, 85), (900047, :'chay14', 3, 147, 88), (900048, :'chay14', 4, 143, 91), (900049, :'chay14', 5, 138, 94),
  (900050, :'chay15', 1, 326, 159), (900051, :'chay15', 2, 314, 163),
  (900052, :'chay16', 1, 386, 149), (900053, :'chay16', 2, 378, 152), (900054, :'chay16', 3, 376, 155),
  (900055, :'chay17', 1, 406, 148), (900056, :'chay17', 2, 398, 151), (900057, :'chay17', 3, 403, 154), (900058, :'chay17', 4, 399, 157), (900059, :'chay17', 5, 394, 160),
  (900060, :'chay18', 1, 396, 154), (900061, :'chay18', 2, 384, 158),
  (900062, :'chay19', 1, 296, 161), (900063, :'chay19', 2, 288, 164), (900064, :'chay19', 3, 286, 167),
  (900065, :'chay20', 1, 310, 156), (900066, :'chay20', 2, 302, 159), (900067, :'chay20', 3, 307, 162), (900068, :'chay20', 4, 303, 165), (900069, :'chay20', 5, 298, 168),
  (900070, :'chay21', 1, 446, 147), (900071, :'chay21', 2, 438, 150), (900072, :'chay21', 3, 436, 153),
  (900073, :'chay22', 1, 456, 150), (900074, :'chay22', 2, 444, 154),
  (900075, :'chay23', 1, 346, 151), (900076, :'chay23', 2, 338, 154), (900077, :'chay23', 3, 343, 157), (900078, :'chay23', 4, 339, 160), (900079, :'chay23', 5, 334, 163),
  (900080, :'chay24', 1, 336, 156), (900081, :'chay24', 2, 328, 159), (900082, :'chay24', 3, 326, 162),
  (900083, :'chay25', 1, 351, 154), (900084, :'chay25', 2, 343, 157), (900085, :'chay25', 3, 348, 160), (900086, :'chay25', 4, 344, 163), (900087, :'chay25', 5, 339, 166),
  (900088, :'chay26', 1, 481, 133), (900089, :'chay26', 2, 469, 137),
  (900090, :'chay27', 1, 336, 157), (900091, :'chay27', 2, 328, 160), (900092, :'chay27', 3, 326, 163),
  (900093, :'chay28', 1, 416, 149), (900094, :'chay28', 2, 408, 152), (900095, :'chay28', 3, 406, 155),
  (900096, :'chay30', 1, 302, 157), (900097, :'chay30', 2, 294, 160), (900098, :'chay30', 3, 299, 163), (900099, :'chay30', 4, 295, 166), (900100, :'chay30', 5, 290, 169)
ON CONFLICT DO NOTHING;

-- Biểu đồ nhịp tim: mỗi cặp là [giây thứ, nhịp tim]
INSERT INTO run_heart_rate_series (run_id, sample_interval_s, samples, source) VALUES
  (:'chay1',  60, '[[0,121],[120,150],[240,154],[360,153],[480,151],[600,150],[720,151],[840,153],[960,156],[1080,159],[1200,164],[1320,159],[1440,156],[1560,154],[1680,153],[1800,154],[1900,156]]', 'FULL'),
  (:'chay2',  60, '[[0,120],[60,139],[120,147],[180,149],[240,150],[300,150],[360,149],[420,149],[480,150],[540,151],[600,152],[660,154],[740,162]]', 'FULL'),
  (:'chay3',  60, '[[0,118],[120,143],[240,147],[360,148],[480,151],[600,154],[720,156],[840,158],[960,157],[1080,155],[1200,152],[1320,151],[1440,152],[1560,154],[1680,157],[1800,160],[1950,165]]', 'FULL'),
  (:'chay4',  60, '[[0,116],[60,135],[120,144],[180,148],[240,151],[300,153],[360,155],[420,157],[480,159],[540,160],[600,166],[660,162],[750,162]]', 'FULL'),
  (:'chay5',  60, '[[0,125],[120,155],[240,163],[360,167],[480,169],[600,169],[720,167],[840,165],[960,163],[1080,164],[1200,166],[1320,169],[1450,178]]', 'FULL'),
  (:'chay6',  60, '[[0,131],[60,152],[120,163],[180,168],[240,171],[300,173],[360,180],[420,174],[480,173],[560,173]]', 'FULL'),
  (:'chay7',  60, '[[0,131],[120,160],[240,165],[360,164],[480,162],[600,161],[720,161],[840,163],[960,166],[1080,169],[1200,176],[1320,171],[1440,169],[1500,168]]', 'FULL'),
  (:'chay8',  60, '[[0,118],[60,138],[120,145],[180,148],[240,149],[300,148],[360,148],[420,147],[480,147],[540,148],[600,149],[660,150],[720,152],[780,154],[860,160]]', 'FULL'),
  (:'chay9',  60, '[[0,118],[60,136],[120,144],[180,146],[240,147],[300,148],[360,148],[420,149],[480,151],[540,152],[600,154],[660,156],[720,157],[780,159],[840,163],[880,160]]', 'FULL'),
  (:'chay10', 60, '[[0,122],[120,148],[240,154],[360,157],[480,161],[600,163],[720,165],[840,164],[960,162],[1080,159],[1200,158],[1320,159],[1440,162],[1560,165],[1680,171]]', 'FULL'),
  (:'chay11', 60, '[[0,96],[60,116],[120,126],[180,131],[240,134],[300,136],[360,138],[420,140],[480,141],[540,141],[600,152],[660,141],[720,140],[780,139],[840,138],[900,138],[940,137]]', 'FULL'),
  (:'chay12', 60, '[[0,98],[120,124],[240,136],[360,147],[420,158],[495,161],[570,163],[645,166],[720,168],[780,150],[840,141],[900,132]]', 'FULL'),
  (:'chay13', 60, '[[0,60],[60,81],[120,90],[180,95],[240,104],[300,97],[360,97],[420,96],[480,95],[540,94],[600,94],[660,93],[720,93],[800,94]]', 'FULL'),
  (:'chay14', 60, '[[0,58],[60,78],[120,86],[180,89],[240,90],[300,90],[360,89],[420,89],[480,88],[540,89],[600,89],[660,90],[720,100]]', 'FULL'),
  (:'chay15', 60, '[[0,130],[60,149],[120,156],[180,159],[240,160],[300,160],[360,160],[420,161],[480,162],[540,164],[600,165],[640,175]]', 'FULL'),
  (:'chay16', 60, '[[0,117],[120,143],[240,148],[360,151],[480,154],[600,158],[720,165],[840,160],[960,158],[1080,156],[1140,155]]', 'FULL'),
  (:'chay17', 60, '[[0,116],[120,145],[240,152],[360,156],[480,159],[600,160],[720,159],[840,157],[960,154],[1080,153],[1200,154],[1320,157],[1440,160],[1560,162],[1680,167],[1800,162],[1920,160],[2000,158]]', 'FULL'),
  (:'chay18', 60, '[[0,119],[60,140],[120,150],[180,156],[240,159],[300,161],[360,162],[420,168],[480,163],[540,163],[600,162],[660,162],[720,161],[780,160]]', 'FULL'),
  (:'chay19', 60, '[[0,131],[60,152],[120,162],[180,166],[240,177],[300,169],[360,169],[420,169],[480,168],[540,167],[600,166],[660,165],[720,165],[780,165],[870,167]]', 'FULL'),
  (:'chay20', 60, '[[0,132],[120,160],[240,164],[360,163],[480,161],[600,160],[720,162],[840,165],[960,168],[1080,175],[1200,170],[1320,169],[1440,167],[1520,166]]', 'FULL'),
  (:'chay21', 60, '[[0,119],[120,146],[240,148],[360,148],[480,148],[600,150],[720,154],[840,157],[960,164],[1080,158],[1200,156],[1320,154]]', 'FULL'),
  (:'chay22', 60, '[[0,118],[60,137],[120,144],[180,147],[240,149],[300,150],[360,151],[420,152],[480,154],[540,156],[600,158],[660,159],[720,160],[780,165],[840,161],[900,161]]', 'FULL'),
  (:'chay23', 60, '[[0,120],[120,147],[240,154],[360,158],[480,161],[600,163],[720,163],[840,161],[960,159],[1080,157],[1200,157],[1320,159],[1440,162],[1560,165],[1700,170]]', 'FULL'),
  (:'chay24', 60, '[[0,121],[60,142],[120,152],[180,157],[240,160],[300,163],[360,164],[420,165],[480,172],[540,166],[600,165],[660,165],[720,164],[780,162],[840,162],[900,161],[990,161]]', 'FULL'),
  (:'chay25', 60, '[[0,125],[120,156],[240,164],[360,165],[480,163],[600,161],[720,159],[840,159],[960,161],[1080,164],[1200,167],[1320,168],[1440,173],[1560,167],[1680,165],[1725,164]]', 'FULL'),
  (:'chay26', 60, '[[0,104],[60,125],[120,134],[180,137],[240,138],[300,138],[360,138],[420,137],[480,136],[540,135],[600,135],[660,135],[720,136],[780,137],[840,138],[900,140],[950,147]]', 'FULL'),
  (:'chay27', 60, '[[0,130],[60,149],[120,157],[180,159],[240,160],[300,159],[360,159],[420,159],[480,159],[540,159],[600,161],[660,162],[720,164],[780,165],[840,167],[900,169],[990,174]]', 'FULL'),
  (:'chay28', 60, '[[0,119],[120,145],[240,148],[360,150],[480,152],[600,155],[720,158],[840,166],[960,160],[1080,158],[1230,155]]', 'FULL'),
  (:'chay29', 60, '[[0,96],[25,121]]', 'FULL'),
  (:'chay30', 60, '[[0,125],[120,155],[240,163],[360,167],[480,169],[600,169],[720,167],[840,165],[960,163],[1080,163],[1200,165],[1320,169],[1440,176],[1480,172]]', 'FULL')
ON CONFLICT DO NOTHING;

-- Nhật ký trạng thái: bắt đầu, tạm dừng, chạy tiếp, kết thúc
INSERT INTO run_status_logs (id, run_id, from_status, to_status, reason, created_at) VALUES
  (900001, :'chay1', NULL, 'RUNNING', 'START', CURRENT_DATE - 1 + TIME '05:30'), (900002, :'chay1', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 1 + TIME '06:01:40'),
  (900003, :'chay2', NULL, 'RUNNING', 'START', CURRENT_DATE - 3 + TIME '05:30'), (900004, :'chay2', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 3 + TIME '05:42:20'),
  (900005, :'chay3', NULL, 'RUNNING', 'START', CURRENT_DATE - 8 + TIME '05:30'), (900006, :'chay3', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 8 + TIME '06:02:30'),
  (900007, :'chay4', NULL, 'RUNNING', 'START', CURRENT_DATE - 15 + TIME '05:30'), (900008, :'chay4', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 15 + TIME '05:42:30'),
  (900009, :'chay5', NULL, 'RUNNING', 'START', CURRENT_DATE - 1 + TIME '18:00'), (900010, :'chay5', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 1 + TIME '18:24:10'),
  (900011, :'chay6', NULL, 'RUNNING', 'START', CURRENT_DATE - 4 + TIME '18:00'), (900012, :'chay6', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 4 + TIME '18:09:20'),
  (900013, :'chay7', NULL, 'RUNNING', 'START', CURRENT_DATE - 10 + TIME '18:00'), (900014, :'chay7', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 10 + TIME '18:25'),
  (900015, :'chay8', NULL, 'RUNNING', 'START', CURRENT_DATE - 2 + TIME '19:00'), (900016, :'chay8', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 2 + TIME '19:14:20'),
  (900017, :'chay9', NULL, 'RUNNING', 'START', CURRENT_DATE - 6 + TIME '19:00'), (900018, :'chay9', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 6 + TIME '19:14:40'),
  (900019, :'chay10', NULL, 'RUNNING', 'START', CURRENT_DATE - 3 + TIME '06:15'), (900020, :'chay10', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 3 + TIME '06:43'),
  (900021, :'chay11', NULL, 'RUNNING', 'START', CURRENT_DATE - 4 + TIME '05:50'), (900022, :'chay11', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 4 + TIME '06:05:40'),
  (900023, :'chay12', NULL, 'RUNNING', 'START', CURRENT_DATE - 14 + TIME '05:50'), (900024, :'chay12', 'RUNNING', 'FINISHED', 'MANUAL', CURRENT_DATE - 14 + TIME '06:05'),
  (900025, :'chay13', NULL, 'RUNNING', 'START', CURRENT_DATE - 2 + TIME '17:00'), (900026, :'chay13', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 2 + TIME '17:13:20'),
  (900027, :'chay14', NULL, 'RUNNING', 'START', CURRENT_DATE - 18 + TIME '17:00'), (900028, :'chay14', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 18 + TIME '17:12'),
  (900029, :'chay15', NULL, 'RUNNING', 'START', CURRENT_DATE - 9 + TIME '17:00'), (900030, :'chay15', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 9 + TIME '17:10:40'),
  (900031, :'chay16', NULL, 'RUNNING', 'START', CURRENT_DATE - 22 + TIME '05:30'), (900032, :'chay16', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 22 + TIME '05:49'),
  (900033, :'chay17', NULL, 'RUNNING', 'START', CURRENT_DATE - 33 + TIME '05:30'), (900034, :'chay17', 'RUNNING', 'PAUSED', 'PAUSE', CURRENT_DATE - 33 + TIME '05:46:40'), (900035, :'chay17', 'PAUSED', 'RUNNING', 'RESUME', CURRENT_DATE - 33 + TIME '05:48:10'), (900036, :'chay17', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 33 + TIME '06:04:50'),
  (900037, :'chay18', NULL, 'RUNNING', 'START', CURRENT_DATE - 41 + TIME '05:30'), (900038, :'chay18', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 41 + TIME '05:43'),
  (900039, :'chay19', NULL, 'RUNNING', 'START', CURRENT_DATE - 17 + TIME '18:00'), (900040, :'chay19', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 17 + TIME '18:14:30'),
  (900041, :'chay20', NULL, 'RUNNING', 'START', CURRENT_DATE - 35 + TIME '18:00'), (900042, :'chay20', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 35 + TIME '18:25:20'),
  (900043, :'chay21', NULL, 'RUNNING', 'START', CURRENT_DATE - 12 + TIME '19:00'), (900044, :'chay21', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 12 + TIME '19:22'),
  (900045, :'chay22', NULL, 'RUNNING', 'START', CURRENT_DATE - 27 + TIME '19:00'), (900046, :'chay22', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 27 + TIME '19:15'),
  (900047, :'chay23', NULL, 'RUNNING', 'START', CURRENT_DATE - 7 + TIME '06:15'), (900048, :'chay23', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 7 + TIME '06:43:20'),
  (900049, :'chay24', NULL, 'RUNNING', 'START', CURRENT_DATE - 13 + TIME '06:15'), (900050, :'chay24', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 13 + TIME '06:31:30'),
  (900051, :'chay25', NULL, 'RUNNING', 'START', CURRENT_DATE - 24 + TIME '06:15'), (900052, :'chay25', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 24 + TIME '06:43:45'),
  (900053, :'chay26', NULL, 'RUNNING', 'START', CURRENT_DATE - 26 + TIME '05:50'), (900054, :'chay26', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 26 + TIME '06:05:50'),
  (900055, :'chay27', NULL, 'RUNNING', 'START', CURRENT_DATE - 26 + TIME '17:00'), (900056, :'chay27', 'RUNNING', 'FINISHED', 'MANUAL', CURRENT_DATE - 26 + TIME '17:16:30'),
  (900057, :'chay28', NULL, 'RUNNING', 'START', CURRENT_DATE - 5 + TIME '20:00'), (900058, :'chay28', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 5 + TIME '20:20:30'),
  (900059, :'chay29', NULL, 'RUNNING', 'START', CURRENT_DATE - 20 + TIME '20:00'), (900060, :'chay29', 'RUNNING', 'FINISHED', 'AUTO_ABANDONED', CURRENT_DATE - 20 + TIME '20:00:25'),
  (900061, :'chay30', NULL, 'RUNNING', 'START', CURRENT_DATE - 28 + TIME '18:00'), (900062, :'chay30', 'RUNNING', 'FINISHED', 'AUTO_ARRIVED', CURRENT_DATE - 28 + TIME '18:24:40')
ON CONFLICT DO NOTHING;

-- Cảnh báo nhịp tim: ACKNOWLEDGED người chạy đã bấm tắt, MISSED không bấm. Không bấm đủ 5 lần thì tự gửi SOS
INSERT INTO run_heart_rate_alerts (id, run_id, user_id, attempt, heart_rate, threshold, latitude, longitude, started_at, deadline_at, ended_at, outcome) VALUES
  ('5eed0012-0000-4000-8000-000000000001', :'chay12', :'ngoclan', 1, 158, 150, 20.93918, 105.70020, CURRENT_DATE - 14 + TIME '05:57:00', CURRENT_DATE - 14 + TIME '05:57:10', CURRENT_DATE - 14 + TIME '05:57:13', 'MISSED'),
  ('5eed0012-0000-4000-8000-000000000002', :'chay12', :'ngoclan', 2, 161, 150, 20.93950, 105.70010, CURRENT_DATE - 14 + TIME '05:58:15', CURRENT_DATE - 14 + TIME '05:58:25', CURRENT_DATE - 14 + TIME '05:58:28', 'MISSED'),
  ('5eed0012-0000-4000-8000-000000000003', :'chay12', :'ngoclan', 3, 163, 150, 20.94010, 105.69990, CURRENT_DATE - 14 + TIME '05:59:30', CURRENT_DATE - 14 + TIME '05:59:40', CURRENT_DATE - 14 + TIME '05:59:43', 'MISSED'),
  ('5eed0012-0000-4000-8000-000000000004', :'chay12', :'ngoclan', 4, 166, 150, 20.94090, 105.69965, CURRENT_DATE - 14 + TIME '06:00:45', CURRENT_DATE - 14 + TIME '06:00:55', CURRENT_DATE - 14 + TIME '06:00:58', 'MISSED'),
  ('5eed0012-0000-4000-8000-000000000005', :'chay12', :'ngoclan', 5, 168, 150, 20.94200, 105.69931, CURRENT_DATE - 14 + TIME '06:02:00', CURRENT_DATE - 14 + TIME '06:02:10', CURRENT_DATE - 14 + TIME '06:02:13', 'MISSED'),
  ('5eed0012-0000-4000-8000-000000000006', :'chay11', :'ngoclan', 1, 152, 150, 20.94067, 105.69928, CURRENT_DATE - 4  + TIME '06:00:00', CURRENT_DATE - 4  + TIME '06:00:10', CURRENT_DATE - 4  + TIME '06:00:06', 'ACKNOWLEDGED')
ON CONFLICT DO NOTHING;

-- Yêu cầu SOS. Cùng ID với bảng sos_alerts ở phần 6
INSERT INTO sos_requests (id, user_id, run_id, source, latitude, longitude, location_source, note, created_at) VALUES
  (:'sos_lan',  :'ngoclan',    :'chay12', 'AUTO_HEART_RATE', 20.94200, 105.69931, 'DEVICE', NULL,               CURRENT_DATE - 14 + TIME '06:02:13'),
  (:'sos_linh', :'phuonglinh', NULL,      'MANUAL',          20.98100, 105.78800, 'PHONE',  'Có người bám theo', CURRENT_DATE - 11 + TIME '21:15'),
  (:'sos_dang', :'haidang',    :'chay27', 'MANUAL',          20.94856, 105.69661, 'DEVICE', 'Bị chuột rút, cần người đón', CURRENT_DATE - 26 + TIME '17:16')
ON CONFLICT DO NOTHING;

-- Đánh giá sau buổi chạy (1-5 sao). Nhãn: SCENIC, QUIET, SAFE, SHADY, GOOD_SURFACE, WELL_LIT, CROWDED, HEAVY_TRAFFIC, DARK, POOR_SURFACE, POLLUTED
INSERT INTO run_ratings (run_id, user_id, rating, tags, comment, created_at) VALUES
  (:'chay1',  :'minhanh',   5, '{SCENIC,QUIET,SAFE}',     'Đường thoáng, ít xe buổi sáng.', CURRENT_DATE - 1 + TIME '06:05'),
  (:'chay5',  :'duchuy',    4, '{GOOD_SURFACE,WELL_LIT}', 'Chạy tối đủ đèn.',               CURRENT_DATE - 1 + TIME '18:30'),
  (:'chay9',  :'thuha',     2, '{DARK,POOR_SURFACE}',     'Một đoạn tối và nhiều ổ gà.',    CURRENT_DATE - 6 + TIME '19:20'),
  (:'chay10', :'quangkhai', 5, '{SCENIC}',                NULL,                             CURRENT_DATE - 3 + TIME '06:50'),
  (:'chay3',  :'minhanh',   4, '{SAFE}',                  NULL,                             CURRENT_DATE - 8 + TIME '06:10'),
  (:'chay7',  :'duchuy',    3, '{CROWDED,HEAVY_TRAFFIC}', 'Giờ tan tầm hơi đông.',          CURRENT_DATE - 10 + TIME '18:30'),
  (:'chay11', :'ngoclan',   4, '{QUIET,SAFE,SHADY}',      'Phù hợp chạy nhẹ.',              CURRENT_DATE - 4 + TIME '06:15'),
  (:'chay21', :'thuha',     5, '{SCENIC,SHADY}',          'Đường mát, nhiều cây.',          CURRENT_DATE - 12 + TIME '19:30'),
  (:'chay27', :'haidang',   1, '{POOR_SURFACE}',          'Đường xấu, phải dừng giữa chừng.', CURRENT_DATE - 26 + TIME '17:30'),
  (:'chay28', :'phuonglinh', 3, '{POLLUTED}',             NULL,                             CURRENT_DATE - 5 + TIME '20:30')
ON CONFLICT DO NOTHING;


-- #####################################################################################################################
-- 5. CLUB_DB: câu lạc bộ
-- #####################################################################################################################
\connect club_db
SET TIME ZONE 'Asia/Ho_Chi_Minh';

INSERT INTO club_users (user_id, display_name, account_status) VALUES
  (:'minhanh',    'Nguyễn Minh Anh', 'ACTIVE'),
  (:'duchuy',     'Trần Đức Huy',    'ACTIVE'),
  (:'thuha',      'Lê Thu Hà',       'ACTIVE'),
  (:'quangkhai',  'Phạm Quang Khải', 'ACTIVE'),
  (:'ngoclan',    'Hoàng Ngọc Lan',  'ACTIVE'),
  (:'haidang',    'Vũ Hải Đăng',     'ACTIVE'),
  (:'phuonglinh', 'Đỗ Phương Linh',  'ACTIVE'),
  (:'thanhnam',   'Bùi Thành Nam',   'LOCKED'),
  (:'baotram',    'Ngô Bảo Trâm',    'ACTIVE'),
  (:'quocbao',    'Lý Quốc Bảo',     'DELETED')
ON CONFLICT DO NOTHING;

-- Hai bảng clubs và club_requests trỏ qua lại nhau: nạp yêu cầu (PENDING) trước, tạo CLB, rồi mới đổi yêu cầu sang APPROVED
INSERT INTO club_requests (id, requester_id, name, description, visibility, status, reject_reason, reviewed_by, reviewed_at, created_at) VALUES
  (:'yc_hadong', :'minhanh',    'VataS Hà Đông Runners', 'Nhóm chạy bộ sáng và tối quanh Hà Đông, chào đón mọi trình độ.',  'PUBLIC',  'PENDING',  NULL,                                   NULL,     NULL,              CURRENT_DATE - 81),
  (:'yc_ptit',   :'quangkhai',  'PTIT Running Club',     'Câu lạc bộ chạy bộ của sinh viên PTIT, vào bằng lời mời.',        'PRIVATE', 'PENDING',  NULL,                                   NULL,     NULL,              CURRENT_DATE - 71),
  (:'yc_hoguom', :'duchuy',     'Hồ Gươm Night Run',     'Chạy đêm quanh Hồ Gươm vào cuối tuần.',                           'PUBLIC',  'PENDING',  NULL,                                   NULL,     NULL,              CURRENT_DATE - 61),
  (:'yc_nuchay', :'phuonglinh', 'Nữ Chạy Bộ Hà Nội',     'Nhóm chạy an toàn dành cho phụ nữ, ưu tiên cung đường sáng đèn.', 'PUBLIC',  'PENDING',  NULL,                                   NULL,     NULL,              CURRENT_DATE - 2),
  (:'yc_duaxe',  :'haidang',    'Đua Xe Đêm',            'Nhóm đua tốc độ ban đêm trên đường vành đai.',                    'PUBLIC',  'REJECTED', 'Nội dung không liên quan đến chạy bộ', :'admin', CURRENT_DATE - 32, CURRENT_DATE - 33),
  (:'yc_cuoituan', :'thanhnam', 'Chạy Bộ Cuối Tuần',     'Nhóm chạy cuối tuần, đã ngừng hoạt động.',                        'PUBLIC',  'PENDING',  NULL,                                   NULL,     NULL,              CURRENT_DATE - 76),
  (:'yc_buoitoi', :'thuha',     'Chạy Nhẹ Buổi Tối',     'Nhóm chạy nhẹ sau giờ làm cho người mới bắt đầu.',                'PUBLIC',  'CANCELLED', NULL,                                  NULL,     NULL,              CURRENT_DATE - 50)
ON CONFLICT DO NOTHING;

-- member_count, published_event_count: tự đếm theo bảng club_members và club_events bên dưới
INSERT INTO clubs (id, club_code, name, description, visibility, status, status_reason, member_count, published_event_count, source_request_id, founded_at) VALUES
  (:'clb_hadong', 'CLB9001', 'VataS Hà Đông Runners', 'Nhóm chạy bộ sáng và tối quanh Hà Đông, chào đón mọi trình độ.', 'PUBLIC',  'ACTIVE',    NULL,                                  6, 4, :'yc_hadong', CURRENT_DATE - 80),
  (:'clb_ptit',   'CLB9002', 'PTIT Running Club',     'Câu lạc bộ chạy bộ của sinh viên PTIT, vào bằng lời mời.',       'PRIVATE', 'ACTIVE',    NULL,                                  4, 1, :'yc_ptit',   CURRENT_DATE - 70),
  (:'clb_hoguom', 'CLB9003', 'Hồ Gươm Night Run',     'Chạy đêm quanh Hồ Gươm vào cuối tuần.',                          'PUBLIC',  'SUSPENDED', 'Nhiều báo cáo về nội dung quảng cáo', 2, 0, :'yc_hoguom', CURRENT_DATE - 60)
ON CONFLICT DO NOTHING;

-- CLB đã bị xóa thì phải có deleted_at
INSERT INTO clubs (id, club_code, name, description, visibility, status, status_reason, source_request_id, founded_at, deleted_at) VALUES
  (:'clb_cuoituan', 'CLB9004', 'Chạy Bộ Cuối Tuần', 'Nhóm chạy cuối tuần, đã ngừng hoạt động.', 'PUBLIC', 'DELETED', 'Không còn thành viên hoạt động', :'yc_cuoituan', CURRENT_DATE - 75, CURRENT_DATE - 40)
ON CONFLICT DO NOTHING;

UPDATE club_requests SET status = 'APPROVED', club_id = :'clb_hadong', reviewed_by = :'admin', reviewed_at = CURRENT_DATE - 80 WHERE id = :'yc_hadong' AND status = 'PENDING';
UPDATE club_requests SET status = 'APPROVED', club_id = :'clb_ptit',   reviewed_by = :'admin', reviewed_at = CURRENT_DATE - 70 WHERE id = :'yc_ptit'   AND status = 'PENDING';
UPDATE club_requests SET status = 'APPROVED', club_id = :'clb_hoguom', reviewed_by = :'admin', reviewed_at = CURRENT_DATE - 60 WHERE id = :'yc_hoguom' AND status = 'PENDING';
UPDATE club_requests SET status = 'APPROVED', club_id = :'clb_cuoituan', reviewed_by = :'admin', reviewed_at = CURRENT_DATE - 75 WHERE id = :'yc_cuoituan' AND status = 'PENDING';

-- Mỗi CLB chỉ có một LEADER
INSERT INTO club_members (id, club_id, user_id, role, joined_at) VALUES
  (900001, :'clb_hadong', :'minhanh',    'LEADER',       CURRENT_DATE - 80),
  (900002, :'clb_hadong', :'duchuy',     'COLLABORATOR', CURRENT_DATE - 78),
  (900003, :'clb_hadong', :'thuha',      'MEMBER',       CURRENT_DATE - 70),
  (900004, :'clb_hadong', :'quangkhai',  'MEMBER',       CURRENT_DATE - 65),
  (900005, :'clb_hadong', :'ngoclan',    'MEMBER',       CURRENT_DATE - 60),
  (900006, :'clb_hadong', :'haidang',    'MEMBER',       CURRENT_DATE - 25),
  (900007, :'clb_ptit',   :'quangkhai',  'LEADER',       CURRENT_DATE - 70),
  (900008, :'clb_ptit',   :'thuha',      'COLLABORATOR', CURRENT_DATE - 68),
  (900009, :'clb_ptit',   :'minhanh',    'MEMBER',       CURRENT_DATE - 66),
  (900010, :'clb_hoguom', :'duchuy',     'LEADER',       CURRENT_DATE - 60),
  (900011, :'clb_hoguom', :'haidang',    'MEMBER',       CURRENT_DATE - 50),
  (900012, :'clb_ptit',   :'phuonglinh', 'MEMBER',       CURRENT_DATE - 30)
ON CONFLICT DO NOTHING;

-- Xin vào CLB riêng tư
INSERT INTO club_join_requests (id, club_id, user_id, message, status, reviewed_by, reviewed_at, created_at) VALUES
  (900001, :'clb_ptit', :'ngoclan', 'Em là cựu sinh viên khóa D06, xin tham gia ạ', 'PENDING',  NULL,     NULL,              CURRENT_DATE - 1),
  (900002, :'clb_ptit', :'haidang', 'Cho mình vào với',                             'REJECTED', :'thuha', CURRENT_DATE - 44, CURRENT_DATE - 45),
  (900003, :'clb_ptit', :'phuonglinh', 'Mình học D22, muốn chạy cùng nhóm',         'APPROVED', :'quangkhai', CURRENT_DATE - 30, CURRENT_DATE - 31),
  (900004, :'clb_ptit', :'duchuy',  NULL,                                           'CANCELLED', NULL,    NULL,              CURRENT_DATE - 52)
ON CONFLICT DO NOTHING;

-- Lời mời vào CLB
INSERT INTO club_invitations (id, club_id, inviter_id, invitee_id, role, status, expires_at, responded_at, created_at) VALUES
  (900001, :'clb_hadong', :'minhanh',   :'phuonglinh', 'MEMBER',       'PENDING',  CURRENT_DATE + 13, NULL,              CURRENT_DATE - 1),
  (900002, :'clb_ptit',   :'quangkhai', :'duchuy',     'COLLABORATOR', 'PENDING',  CURRENT_DATE + 12, NULL,              CURRENT_DATE - 2),
  (900003, :'clb_hadong', :'minhanh',   :'ngoclan',    'MEMBER',       'ACCEPTED', CURRENT_DATE - 47, CURRENT_DATE - 60, CURRENT_DATE - 61),
  (900004, :'clb_ptit',   :'quangkhai', :'haidang',    'MEMBER',       'DECLINED', CURRENT_DATE - 33, CURRENT_DATE - 46, CURRENT_DATE - 47),
  (900005, :'clb_hadong', :'duchuy',    :'thanhnam',   'MEMBER',       'REVOKED',  CURRENT_DATE - 16, CURRENT_DATE - 29, CURRENT_DATE - 30)
ON CONFLICT DO NOTHING;

-- SỰ KIỆN
--   DISTANCE_CHALLENGE: ai chạy được nhiều nhất.  FASTEST_TIME: ai nhanh nhất ở cự ly target_distance_meters
--   Trạng thái: PENDING_APPROVAL chờ Leader duyệt, PUBLISHED, REJECTED, CANCELLED, EXPIRED. Đang / sắp / đã diễn ra là do start_at, end_at
INSERT INTO club_events (id, club_id, creator_id, name, description, cover_url, cover_public_id, type, target_distance_meters, start_at, end_at, max_participants, participant_count, status, reviewed_by, reviewed_at, status_reason, published_at, paused_at, created_at) VALUES
  -- Đang diễn ra
  (:'sk_50km',     :'clb_hadong', :'minhanh', 'Thử thách 50 km',           'Cộng dồn quãng đường mọi buổi chạy trong thời gian sự kiện.',
   'https://images.unsplash.com/photo-1552674605-db6ffd4facb5?w=1200&q=70', 'seed/50km',
   'DISTANCE_CHALLENGE', NULL, CURRENT_DATE - 20, CURRENT_DATE + 60, 100,  6, 'PUBLISHED',        NULL,       NULL,              NULL,                           CURRENT_DATE - 24, NULL, CURRENT_DATE - 25),
  (:'sk_5km',      :'clb_hadong', :'duchuy',  '5 km nhanh nhất Hà Đông',   'Chạy ít nhất 5 km trong một buổi, hệ thống lấy thời gian tốt nhất.',
   'https://images.unsplash.com/photo-1461896836934-ffe607ba8211?w=1200&q=70', 'seed/5km',
   'FASTEST_TIME',       5000, CURRENT_DATE - 12, CURRENT_DATE + 60, 50,   4, 'PUBLISHED',        :'minhanh', CURRENT_DATE - 14, NULL,                           CURRENT_DATE - 14, NULL, CURRENT_DATE - 15),
  -- Sắp diễn ra
  (:'sk_chunhat',  :'clb_hadong', :'minhanh', 'Giải chạy sáng Chủ nhật',   'Cùng chạy 5 km, gặp nhau lúc 5 giờ sáng ở cổng công viên.',
   'https://images.unsplash.com/photo-1513593771513-7b58b6c4af38?w=1200&q=70', 'seed/chunhat',
   'FASTEST_TIME',       5000, CURRENT_DATE + 30, CURRENT_DATE + 31, 30,   3, 'PUBLISHED',        NULL,       NULL,              NULL,                           CURRENT_DATE - 3,  NULL, CURRENT_DATE - 3),
  -- Đã kết thúc
  (:'sk_khoidong', :'clb_hadong', :'minhanh', 'Khởi động mùa chạy',        'Sự kiện mở đầu, đã kết thúc.',
   'https://images.unsplash.com/photo-1476480862126-209bfaa8edc8?w=1200&q=70', 'seed/khoidong',
   'DISTANCE_CHALLENGE', NULL, CURRENT_DATE - 20, CURRENT_DATE - 7,  NULL, 2, 'PUBLISHED',        NULL,       NULL,              NULL,                           CURRENT_DATE - 24, NULL, CURRENT_DATE - 25),
  -- Chờ duyệt, bị từ chối, đã hủy
  (:'sk_tiepsuc',  :'clb_hadong', :'duchuy',  'Chạy tiếp sức 4 x 2 km',    'Chia đội 4 người, mỗi người 2 km.',         NULL, NULL,
   'DISTANCE_CHALLENGE', NULL, CURRENT_DATE + 40, CURRENT_DATE + 41, 40,   0, 'PENDING_APPROVAL', NULL,       NULL,              NULL,                           NULL,              NULL, CURRENT_DATE - 1),
  (:'sk_xuyendem', :'clb_hadong', :'duchuy',  'Chạy xuyên đêm 100 km',     'Chạy liên tục từ tối đến sáng.',            NULL, NULL,
   'DISTANCE_CHALLENGE', NULL, CURRENT_DATE - 20, CURRENT_DATE - 19, NULL, 0, 'REJECTED',         :'minhanh', CURRENT_DATE - 34, 'Cự ly quá dài, không an toàn', NULL,              NULL, CURRENT_DATE - 35),
  (:'sk_vanquan',  :'clb_hadong', :'minhanh', 'Chạy quanh hồ Văn Quán',    'Đã hủy do thời tiết.',                      NULL, NULL,
   'FASTEST_TIME',       2000, CURRENT_DATE - 10, CURRENT_DATE - 9,  20,   1, 'CANCELLED',        NULL,       NULL,              'Dự báo mưa bão cả tuần',       CURRENT_DATE - 21, NULL, CURRENT_DATE - 22),
  -- Của CLB riêng tư, đang tạm dừng (paused_at)
  (:'sk_ptit',     :'clb_ptit',   :'quangkhai', 'PTIT Challenge 30 km',    'Dành riêng cho thành viên CLB PTIT. Đang tạm dừng để kiểm tra kết quả.',
   'https://images.unsplash.com/photo-1571008887538-b36bb32f4571?w=1200&q=70', 'seed/ptit',
   'DISTANCE_CHALLENGE', NULL, CURRENT_DATE - 5,  CURRENT_DATE + 60, 60,   2, 'PUBLISHED',        NULL,       NULL,              NULL,                           CURRENT_DATE - 6,  CURRENT_DATE - 1, CURRENT_DATE - 7),
  -- Hết hạn vì không được duyệt trước giờ bắt đầu
  (:'sk_1km',      :'clb_ptit',   :'thuha',   'Chạy thử 1 km đầu tiên',    'Dành cho người mới tập.',                   NULL, NULL,
   'FASTEST_TIME',       1000, CURRENT_DATE - 28, CURRENT_DATE - 27, NULL, 0, 'EXPIRED',          NULL,       NULL,              NULL,                           NULL,              NULL, CURRENT_DATE - 40)
ON CONFLICT DO NOTHING;

-- BẢNG XẾP HẠNG: tổng của các buổi chạy trong club_event_runs bên dưới (không tính buổi gian lận / bị loại)
--   best_time_seconds: chỉ dùng cho FASTEST_TIME
INSERT INTO club_event_participants (id, event_id, user_id, joined_at, total_distance_meters, total_duration_seconds, run_count, best_time_seconds, best_time_run_id, achieved_at) VALUES
  (900001, :'sk_50km',     :'minhanh',   CURRENT_DATE - 20, 14000, 5340, 4, NULL, NULL, CURRENT_DATE - 1  + TIME '06:01:40'),
  (900002, :'sk_50km',     :'duchuy',    CURRENT_DATE - 20, 15000, 4380, 4, NULL, NULL, CURRENT_DATE - 1  + TIME '18:24:10'),
  (900003, :'sk_50km',     :'thuha',     CURRENT_DATE - 20, 7000, 3060, 3, NULL, NULL, CURRENT_DATE - 2  + TIME '19:14:20'),
  (900004, :'sk_50km',     :'quangkhai', CURRENT_DATE - 20, 13000, 4370, 3, NULL, NULL, CURRENT_DATE - 3  + TIME '06:43'),
  (900005, :'sk_50km',     :'ngoclan',   CURRENT_DATE - 20, 4000, 1840, 2, NULL, NULL, CURRENT_DATE - 4  + TIME '06:05:40'),
  (900006, :'sk_50km',     :'haidang',   CURRENT_DATE - 20, 7000, 1440, 2, NULL, NULL, CURRENT_DATE - 2  + TIME '17:13:20'),
  (900007, :'sk_5km',      :'minhanh',   CURRENT_DATE - 12, 12000, 4590, 3, 1900, :'chay1', CURRENT_DATE - 1  + TIME '06:01:40'),
  (900008, :'sk_5km',      :'duchuy',    CURRENT_DATE - 12, 12000, 3510, 3, 1450, :'chay5', CURRENT_DATE - 1  + TIME '18:24:10'),
  (900009, :'sk_5km',      :'quangkhai', CURRENT_DATE - 12, 10000, 3380, 2, 1680, :'chay10', CURRENT_DATE - 3  + TIME '06:43'),
  (900010, :'sk_5km',      :'haidang',   CURRENT_DATE - 12, 2000, 640, 1, NULL, NULL, NULL),
  (900011, :'sk_khoidong', :'minhanh',   CURRENT_DATE - 20, 7000, 2700, 2, NULL, NULL, CURRENT_DATE - 8  + TIME '06:02:30'),
  (900012, :'sk_khoidong', :'duchuy',    CURRENT_DATE - 20, 8000, 2370, 2, NULL, NULL, CURRENT_DATE - 10 + TIME '18:25'),
  (900013, :'sk_ptit',     :'thuha',     CURRENT_DATE - 5, 2000, 860, 1, NULL, NULL, CURRENT_DATE - 2  + TIME '19:14:20'),
  (900014, :'sk_ptit',     :'quangkhai', CURRENT_DATE - 5, 5000, 1680, 1, NULL, NULL, CURRENT_DATE - 3  + TIME '06:43'),
  (900015, :'sk_chunhat',  :'minhanh',   CURRENT_DATE - 3, 0, 0, 0, NULL, NULL, NULL),
  (900016, :'sk_chunhat',  :'duchuy',    CURRENT_DATE - 2, 0, 0, 0, NULL, NULL, NULL),
  (900017, :'sk_chunhat',  :'thuha',     CURRENT_DATE - 1, 0, 0, 0, NULL, NULL, NULL),
  (900018, :'sk_vanquan',  :'ngoclan',   CURRENT_DATE - 20, 0, 0, 0, NULL, NULL, NULL)
ON CONFLICT DO NOTHING;

-- Buổi chạy được tính vào sự kiện. estimated_seconds: thời gian quy về cự ly của FASTEST_TIME
INSERT INTO club_event_runs (id, event_id, run_id, user_id, distance_meters, duration_seconds, estimated_seconds, started_at, ended_at) VALUES
  (900001, :'sk_50km',     :'chay1',  :'minhanh',   5000, 1900, NULL, CURRENT_DATE - 1  + TIME '05:30', CURRENT_DATE - 1  + TIME '06:01:40'),
  (900002, :'sk_50km',     :'chay2',  :'minhanh',   2000, 740, NULL, CURRENT_DATE - 3  + TIME '05:30', CURRENT_DATE - 3  + TIME '05:42:20'),
  (900003, :'sk_50km',     :'chay3',  :'minhanh',   5000, 1950, NULL, CURRENT_DATE - 8  + TIME '05:30', CURRENT_DATE - 8  + TIME '06:02:30'),
  (900004, :'sk_50km',     :'chay4',  :'minhanh',   2000, 750, NULL, CURRENT_DATE - 15 + TIME '05:30', CURRENT_DATE - 15 + TIME '05:42:30'),
  (900005, :'sk_50km',     :'chay5',  :'duchuy',    5000, 1450, NULL, CURRENT_DATE - 1  + TIME '18:00', CURRENT_DATE - 1  + TIME '18:24:10'),
  (900006, :'sk_50km',     :'chay6',  :'duchuy',    2000, 560, NULL, CURRENT_DATE - 4  + TIME '18:00', CURRENT_DATE - 4  + TIME '18:09:20'),
  (900007, :'sk_50km',     :'chay7',  :'duchuy',    5000, 1500, NULL, CURRENT_DATE - 10 + TIME '18:00', CURRENT_DATE - 10 + TIME '18:25'),
  (900008, :'sk_50km',     :'chay19', :'duchuy',    3000, 870, NULL, CURRENT_DATE - 17 + TIME '18:00', CURRENT_DATE - 17 + TIME '18:14:30'),
  (900009, :'sk_50km',     :'chay8',  :'thuha',     2000, 860, NULL, CURRENT_DATE - 2  + TIME '19:00', CURRENT_DATE - 2  + TIME '19:14:20'),
  (900010, :'sk_50km',     :'chay9',  :'thuha',     2000, 880, NULL, CURRENT_DATE - 6  + TIME '19:00', CURRENT_DATE - 6  + TIME '19:14:40'),
  (900011, :'sk_50km',     :'chay21', :'thuha',     3000, 1320, NULL, CURRENT_DATE - 12 + TIME '19:00', CURRENT_DATE - 12 + TIME '19:22'),
  (900012, :'sk_50km',     :'chay10', :'quangkhai', 5000, 1680, NULL, CURRENT_DATE - 3  + TIME '06:15', CURRENT_DATE - 3  + TIME '06:43'),
  (900013, :'sk_50km',     :'chay23', :'quangkhai', 5000, 1700, NULL, CURRENT_DATE - 7  + TIME '06:15', CURRENT_DATE - 7  + TIME '06:43:20'),
  (900014, :'sk_50km',     :'chay24', :'quangkhai', 3000, 990, NULL, CURRENT_DATE - 13 + TIME '06:15', CURRENT_DATE - 13 + TIME '06:31:30'),
  (900015, :'sk_50km',     :'chay11', :'ngoclan',   2000, 940, NULL, CURRENT_DATE - 4  + TIME '05:50', CURRENT_DATE - 4  + TIME '06:05:40'),
  (900016, :'sk_50km',     :'chay12', :'ngoclan',   2000, 900, NULL, CURRENT_DATE - 14 + TIME '05:50', CURRENT_DATE - 14 + TIME '06:05'),
  (900017, :'sk_50km',     :'chay15', :'haidang',   2000, 640, NULL, CURRENT_DATE - 9  + TIME '17:00', CURRENT_DATE - 9  + TIME '17:10:40'),
  (900018, :'sk_5km',      :'chay1',  :'minhanh',   5000, 1900, 1900, CURRENT_DATE - 1  + TIME '05:30', CURRENT_DATE - 1  + TIME '06:01:40'),
  (900019, :'sk_5km',      :'chay2',  :'minhanh',   2000, 740, NULL, CURRENT_DATE - 3  + TIME '05:30', CURRENT_DATE - 3  + TIME '05:42:20'),
  (900020, :'sk_5km',      :'chay3',  :'minhanh',   5000, 1950, 1950, CURRENT_DATE - 8  + TIME '05:30', CURRENT_DATE - 8  + TIME '06:02:30'),
  (900021, :'sk_5km',      :'chay5',  :'duchuy',    5000, 1450, 1450, CURRENT_DATE - 1  + TIME '18:00', CURRENT_DATE - 1  + TIME '18:24:10'),
  (900022, :'sk_5km',      :'chay6',  :'duchuy',    2000, 560, NULL, CURRENT_DATE - 4  + TIME '18:00', CURRENT_DATE - 4  + TIME '18:09:20'),
  (900023, :'sk_5km',      :'chay7',  :'duchuy',    5000, 1500, 1500, CURRENT_DATE - 10 + TIME '18:00', CURRENT_DATE - 10 + TIME '18:25'),
  (900024, :'sk_5km',      :'chay10', :'quangkhai', 5000, 1680, 1680, CURRENT_DATE - 3  + TIME '06:15', CURRENT_DATE - 3  + TIME '06:43'),
  (900025, :'sk_5km',      :'chay23', :'quangkhai', 5000, 1700, 1700, CURRENT_DATE - 7  + TIME '06:15', CURRENT_DATE - 7  + TIME '06:43:20'),
  (900026, :'sk_5km',      :'chay15', :'haidang',   2000, 640, NULL, CURRENT_DATE - 9  + TIME '17:00', CURRENT_DATE - 9  + TIME '17:10:40'),
  (900027, :'sk_khoidong', :'chay3',  :'minhanh',   5000, 1950, NULL, CURRENT_DATE - 8  + TIME '05:30', CURRENT_DATE - 8  + TIME '06:02:30'),
  (900028, :'sk_khoidong', :'chay4',  :'minhanh',   2000, 750, NULL, CURRENT_DATE - 15 + TIME '05:30', CURRENT_DATE - 15 + TIME '05:42:30'),
  (900029, :'sk_khoidong', :'chay7',  :'duchuy',    5000, 1500, NULL, CURRENT_DATE - 10 + TIME '18:00', CURRENT_DATE - 10 + TIME '18:25'),
  (900030, :'sk_khoidong', :'chay19', :'duchuy',    3000, 870, NULL, CURRENT_DATE - 17 + TIME '18:00', CURRENT_DATE - 17 + TIME '18:14:30'),
  (900031, :'sk_ptit',     :'chay8',  :'thuha',     2000, 860, NULL, CURRENT_DATE - 2  + TIME '19:00', CURRENT_DATE - 2  + TIME '19:14:20'),
  (900032, :'sk_ptit',     :'chay10', :'quangkhai', 5000, 1680, NULL, CURRENT_DATE - 3  + TIME '06:15', CURRENT_DATE - 3  + TIME '06:43')
ON CONFLICT DO NOTHING;

-- Buổi chạy nghi gian lận trong sự kiện. review_decision: NULL chờ Leader xem xét, DISQUALIFY Leader đã loại, ACCEPT chấp nhận
INSERT INTO club_event_runs (id, event_id, run_id, user_id, distance_meters, duration_seconds, estimated_seconds, started_at, ended_at, integrity_status, integrity_reasons, review_decision, reviewed_by, reviewed_at, review_note) VALUES
  (900033, :'sk_50km',     :'chay13', :'haidang',   5000, 800, NULL, CURRENT_DATE - 2  + TIME '17:00', CURRENT_DATE - 2  + TIME '17:13:20', 'SUSPECTED', 'SUSTAINED_HIGH_SPEED,SPEED_HEART_RATE_MISMATCH', NULL, NULL, NULL, NULL),
  (900034, :'sk_50km',     :'chay14', :'haidang',   5000, 720, NULL, CURRENT_DATE - 18 + TIME '17:00', CURRENT_DATE - 18 + TIME '17:12', 'CONFIRMED_CHEAT', 'SUSTAINED_HIGH_SPEED,IMPOSSIBLE_TRAVEL', NULL, NULL, NULL, NULL),
  (900035, :'sk_5km',      :'chay13', :'haidang',   5000, 800, 800, CURRENT_DATE - 2  + TIME '17:00', CURRENT_DATE - 2  + TIME '17:13:20', 'SUSPECTED', 'SUSTAINED_HIGH_SPEED,SPEED_HEART_RATE_MISMATCH', 'DISQUALIFY', :'minhanh', CURRENT_DATE - 1 + TIME '08:00', 'Tốc độ 22 km/h nhưng nhịp tim 92')
ON CONFLICT DO NOTHING;

-- Buổi chạy chia sẻ vào CLB (average_pace_seconds_per_km = số giây mỗi km)
INSERT INTO club_activities (id, club_id, user_id, run_id, title, distance_meters, duration_seconds, average_pace_seconds_per_km, started_at, created_at, polyline) VALUES
  (900001, :'clb_hadong', :'minhanh',   :'chay1',  'Sáng sớm 5 km',     5000, 1900, 380, CURRENT_DATE - 1 + TIME '05:30', CURRENT_DATE - 1 + TIME '06:10', :'ma_vong_5km'),
  (900002, :'clb_hadong', :'duchuy',    :'chay5',  'Interval buổi tối', 5000, 1450, 290, CURRENT_DATE - 1 + TIME '18:00', CURRENT_DATE - 1 + TIME '18:30', :'ma_vong_5km'),
  (900003, :'clb_hadong', :'thuha',     :'chay8',  '2 km nhẹ nhàng',    2000, 860,  430, CURRENT_DATE - 2 + TIME '19:00', CURRENT_DATE - 2 + TIME '19:20', :'ma_vong_2km'),
  (900004, :'clb_ptit',   :'quangkhai', :'chay10', 'Vòng quanh trường', 5000, 1680, 336, CURRENT_DATE - 3 + TIME '06:15', CURRENT_DATE - 3 + TIME '06:50', :'ma_vong_5km'),
  (900005, :'clb_hadong', :'ngoclan',   :'chay11', 'Đi bộ xen chạy',    2000, 940,  470, CURRENT_DATE - 4 + TIME '05:50', CURRENT_DATE - 4 + TIME '06:20', :'ma_vong_2km'),
  (900006, :'clb_hadong', :'quangkhai', :'chay23', 'Chạy dài sáng sớm', 5000, 1700, 340, CURRENT_DATE - 7 + TIME '06:15', CURRENT_DATE - 7 + TIME '06:50', :'ma_vong_5km'),
  (900007, :'clb_ptit',   :'phuonglinh', :'chay28', 'Chạy tối sau giờ học', 3000, 1230, 410, CURRENT_DATE - 5 + TIME '20:00', CURRENT_DATE - 5 + TIME '20:30', :'ma_mot_chieu_3km')
ON CONFLICT DO NOTHING;

-- Bài đăng (pinned = ghim lên đầu)
INSERT INTO club_posts (id, club_id, author_id, title, content, pinned, created_at) VALUES
  (900001, :'clb_hadong', :'minhanh',   'Nội quy câu lạc bộ',         'Tôn trọng nhau khi trao đổi. Mang đồ phản quang khi trời tối. Không dùng xe để tăng thành tích.', true,  CURRENT_DATE - 78),
  (900002, :'clb_hadong', :'duchuy',    'Lịch chạy tuần này',         'Thứ Ba chạy tối, Chủ nhật chạy dài buổi sáng. Mọi người mang theo nước nhé.',                     false, CURRENT_DATE - 6),
  (900003, :'clb_hadong', :'minhanh',   'Chúc mừng Đức Huy',          'Kỷ lục 5 km mới rất ấn tượng. Ai muốn thử sức thì tham gia sự kiện "5 km nhanh nhất Hà Đông".',   false, CURRENT_DATE - 1 + TIME '20:30'),
  (900004, :'clb_ptit',   :'quangkhai', 'Chào mừng thành viên mới',   'Các bạn mới giới thiệu ngắn và chọn mục tiêu tuần đầu nhé.',                                      true,  CURRENT_DATE - 29)
ON CONFLICT DO NOTHING;

-- Lịch tập hằng tuần. day_of_week: 1 = thứ Hai ... 7 = Chủ nhật
-- LƯU Ý start_time ghi SỚM HƠN 8 TIẾNG so với giờ muốn hiện (club-service lưu giờ theo UTC): muốn 18:30 thì ghi 10:30, muốn 05:30 thì ghi 21:30
INSERT INTO club_training_schedules (id, club_id, title, day_of_week, start_time, duration_minutes, location_name, latitude, longitude, note, active, created_by) VALUES
  (900001, :'clb_hadong', 'Chạy tối thứ Ba',        2, '10:30', 60, 'Cổng công viên Hà Đông',   20.93656, 105.70140, 'Nhịp độ 6:00/km',               true,  :'duchuy'),
  (900002, :'clb_hadong', 'Chạy dài Chủ nhật',      7, '21:30', 90, 'Cổng công viên Hà Đông',   20.93656, 105.70140, NULL,                            true,  :'minhanh'),
  (900003, :'clb_hadong', 'Bài tập bổ trợ',         5, '11:00', 45, 'Sân bóng Văn Quán',        NULL,     NULL,      'Tạm nghỉ mùa thi',              false, :'duchuy'),
  (900004, :'clb_ptit',   'Chạy sáng quanh trường', 3, '21:45', 45, 'Cổng chính PTIT Hà Đông',  20.98100, 105.78800, 'Mang thẻ sinh viên',            true,  :'quangkhai')
ON CONFLICT DO NOTHING;


-- #####################################################################################################################
-- 6. SOCIAL_DB: bạn bè, trò chuyện, mời chạy, bài báo, báo cáo, SOS, thông báo
-- #####################################################################################################################
\connect social_db
SET TIME ZONE 'Asia/Ho_Chi_Minh';

INSERT INTO social_users (user_id, display_name, account_status) VALUES
  (:'minhanh',    'Nguyễn Minh Anh', 'ACTIVE'),
  (:'duchuy',     'Trần Đức Huy',    'ACTIVE'),
  (:'thuha',      'Lê Thu Hà',       'ACTIVE'),
  (:'quangkhai',  'Phạm Quang Khải', 'ACTIVE'),
  (:'ngoclan',    'Hoàng Ngọc Lan',  'ACTIVE'),
  (:'haidang',    'Vũ Hải Đăng',     'ACTIVE'),
  (:'phuonglinh', 'Đỗ Phương Linh',  'ACTIVE'),
  (:'thanhnam',   'Bùi Thành Nam',   'LOCKED'),
  (:'baotram',    'Ngô Bảo Trâm',    'ACTIVE'),
  (:'quocbao',    'Lý Quốc Bảo',     'DELETED')
ON CONFLICT DO NOTHING;

-- Bạn bè: user_low_id phải là người đứng TRƯỚC trong danh sách người dùng ở đầu file. requester_id = người gửi lời mời
INSERT INTO friendships (id, user_low_id, user_high_id, requester_id, status, created_at, accepted_at) VALUES
  (900001, :'minhanh', :'duchuy',     :'minhanh',    'ACCEPTED', CURRENT_DATE - 100, CURRENT_DATE - 100),
  (900002, :'minhanh', :'thuha',      :'thuha',      'ACCEPTED', CURRENT_DATE - 90,  CURRENT_DATE - 89),
  (900003, :'minhanh', :'quangkhai',  :'minhanh',    'ACCEPTED', CURRENT_DATE - 85,  CURRENT_DATE - 84),
  (900004, :'minhanh', :'ngoclan',    :'ngoclan',    'ACCEPTED', CURRENT_DATE - 70,  CURRENT_DATE - 70),
  (900005, :'duchuy',  :'thuha',      :'duchuy',     'ACCEPTED', CURRENT_DATE - 80,  CURRENT_DATE - 79),
  (900006, :'thuha',   :'phuonglinh', :'phuonglinh', 'ACCEPTED', CURRENT_DATE - 30,  CURRENT_DATE - 29),
  -- Đang chờ Minh Anh trả lời
  (900007, :'minhanh', :'phuonglinh', :'phuonglinh', 'PENDING',  CURRENT_DATE - 1,   NULL),
  (900008, :'minhanh', :'baotram',    :'baotram',    'PENDING',  CURRENT_DATE,       NULL),
  (900009, :'duchuy',    :'haidang',    :'haidang',    'ACCEPTED', CURRENT_DATE - 60,  CURRENT_DATE - 60),
  (900010, :'quangkhai', :'phuonglinh', :'quangkhai',  'ACCEPTED', CURRENT_DATE - 28,  CURRENT_DATE - 28),
  (900011, :'ngoclan',   :'phuonglinh', :'ngoclan',    'ACCEPTED', CURRENT_DATE - 25,  CURRENT_DATE - 24),
  (900012, :'minhanh',   :'haidang',    :'minhanh',    'PENDING',  CURRENT_DATE - 2,   NULL)
ON CONFLICT DO NOTHING;

-- Mời bạn chạy cùng
INSERT INTO run_invitations (id, inviter_id, invitee_id, message, scheduled_at, status, expires_at, responded_at, created_at, route_id, route_distance_m, route_polyline) VALUES
  (900001, :'duchuy',  :'minhanh', 'Cuối tuần chạy vòng 5 km không?', CURRENT_DATE + 7  + TIME '05:30', 'PENDING',  CURRENT_DATE + 7  + TIME '05:30', NULL,              CURRENT_DATE - 1 + TIME '21:00', '5eed0007-0000-4000-8000-000000000005', 5000, :'ma_vong_5km'),
  (900002, :'minhanh', :'thuha',   'Chạy nhẹ 2 km nhé',               CURRENT_DATE + 10 + TIME '19:00', 'ACCEPTED', CURRENT_DATE + 10 + TIME '19:00', CURRENT_DATE - 1,  CURRENT_DATE - 2, '5eed0007-0000-4000-8000-000000000002', 2000, :'ma_vong_2km'),
  (900003, :'minhanh', :'ngoclan', 'Cùng chạy sáng thứ Bảy',          CURRENT_DATE - 6  + TIME '05:30', 'DECLINED', CURRENT_DATE - 6  + TIME '05:30', CURRENT_DATE - 7,  CURRENT_DATE - 8, '5eed0007-0000-4000-8000-000000000002', 2000, :'ma_vong_2km'),
  (900004, :'quangkhai', :'minhanh', 'Chạy thử cung mới của PTIT',    CURRENT_DATE - 16 + TIME '06:00', 'EXPIRED',  CURRENT_DATE - 16 + TIME '06:00', CURRENT_DATE - 16 + TIME '06:00', CURRENT_DATE - 18, '5eed0007-0000-4000-8000-000000000004', 3000, :'ma_vong_3km'),
  (900005, :'thuha',   :'duchuy',  'Tập 3 km buổi tối',               CURRENT_DATE - 20 + TIME '19:00', 'CANCELLED', CURRENT_DATE - 20 + TIME '19:00', CURRENT_DATE - 21, CURRENT_DATE - 22, '5eed0007-0000-4000-8000-000000000004', 3000, :'ma_vong_3km')
ON CONFLICT DO NOTHING;

-- TRÒ CHUYỆN. last_seq = số tin nhắn. low_read_seq / high_read_seq: người low / high đã đọc tới tin thứ mấy
INSERT INTO conversations (id, user_low_id, user_high_id, last_seq, low_read_seq, high_read_seq, last_message_at, created_at) VALUES
  (:'chat_huy',  :'minhanh', :'duchuy',  8, 6, 8, CURRENT_DATE - 1  + TIME '21:01', CURRENT_DATE - 30),
  (:'chat_ha',   :'minhanh', :'thuha',   5, 5, 5, CURRENT_DATE - 1  + TIME '08:10', CURRENT_DATE - 20),
  (:'chat_dang', :'duchuy',  :'haidang', 2, 2, 2, CURRENT_DATE - 10 + TIME '22:05', CURRENT_DATE - 14)
ON CONFLICT DO NOTHING;

-- Tin chữ và tin ảnh. seq: thứ tự tin trong hội thoại. client_message_id: mỗi tin một giá trị khác nhau
INSERT INTO messages (id, conversation_id, seq, sender_id, client_message_id, type, content, media_url, media_public_id, recalled_at, created_at) VALUES
  ('5eed0009-0000-4000-8000-000000000001', :'chat_huy',  1, :'minhanh', 'seed-1',  'TEXT',  'Hôm nay chạy được bao nhiêu thế Huy?', NULL, NULL, NULL, CURRENT_DATE - 1 + TIME '20:00'),
  ('5eed0009-0000-4000-8000-000000000002', :'chat_huy',  2, :'duchuy',  'seed-2',  'TEXT',  '5 km, nhanh hơn lần trước 50 giây!', NULL, NULL, NULL, CURRENT_DATE - 1 + TIME '20:02'),
  ('5eed0009-0000-4000-8000-000000000004', :'chat_huy',  4, :'minhanh', 'seed-4',  'TEXT',  'Quá đỉnh. Cung này mặt đường thế nào?', NULL, NULL, NULL, CURRENT_DATE - 1 + TIME '20:05'),
  ('5eed0009-0000-4000-8000-000000000005', :'chat_huy',  5, :'duchuy',  'seed-5',  'IMAGE', NULL, 'https://images.unsplash.com/photo-1502904550040-7534597429ae?w=800&q=70', 'seed/chat', NULL, CURRENT_DATE - 1 + TIME '20:06'),
  ('5eed0009-0000-4000-8000-000000000006', :'chat_huy',  6, :'duchuy',  'seed-6',  'TEXT',  NULL, NULL, NULL, CURRENT_DATE - 1 + TIME '20:08', CURRENT_DATE - 1 + TIME '20:07'),  -- đã thu hồi (recalled_at)
  ('5eed0009-0000-4000-8000-000000000008', :'chat_huy',  8, :'duchuy',  'seed-8',  'TEXT',  'Nhớ trả lời mình nhé', NULL, NULL, NULL, CURRENT_DATE - 1 + TIME '21:01'),
  ('5eed0009-0000-4000-8000-000000000009', :'chat_ha',   1, :'thuha',   'seed-9',  'TEXT',  'Chị ơi em mới tập, nên bắt đầu thế nào ạ?', NULL, NULL, NULL, CURRENT_DATE - 20 + TIME '20:10'),
  ('5eed0009-0000-4000-8000-000000000010', :'chat_ha',   2, :'minhanh', 'seed-10', 'TEXT',  'Em chạy 2 km thôi, nhịp tim giữ dưới 150 là ổn.', NULL, NULL, NULL, CURRENT_DATE - 20 + TIME '20:15'),
  ('5eed0009-0000-4000-8000-000000000011', :'chat_ha',   3, :'thuha',   'seed-11', 'TEXT',  'Dạ em cảm ơn chị!', NULL, NULL, NULL, CURRENT_DATE - 20 + TIME '20:16'),
  ('5eed0009-0000-4000-8000-000000000013', :'chat_ha',   5, :'thuha',   'seed-13', 'TEXT',  'Dạ em đồng ý ạ!', NULL, NULL, NULL, CURRENT_DATE - 1 + TIME '08:10'),
  ('5eed0009-0000-4000-8000-000000000014', :'chat_dang', 1, :'haidang', 'seed-14', 'TEXT',  'Dùng xe điện chạy hộ quãng đường không ông ơi?', NULL, NULL, NULL, CURRENT_DATE - 10 + TIME '22:00'),
  ('5eed0009-0000-4000-8000-000000000015', :'chat_dang', 2, :'duchuy',  'seed-15', 'TEXT',  'Không nhé, như vậy là gian lận.', NULL, NULL, NULL, CURRENT_DATE - 10 + TIME '22:05')
ON CONFLICT DO NOTHING;

-- Tin chia sẻ buổi chạy (ROUTE) và tin mời chạy (INVITE). route_snapshot là JSON, dấu || chỉ để ghép ngày và đường chạy vào
INSERT INTO messages (id, conversation_id, seq, sender_id, client_message_id, type, content, route_run_id, route_snapshot, created_at) VALUES
  ('5eed0009-0000-4000-8000-000000000003', :'chat_huy', 3, :'duchuy', 'seed-3', 'ROUTE', NULL, :'chay5',
   ('{"runId": "5eed0005-0000-4000-8000-000000000005", "distanceMeters": 5000, "durationSeconds": 1450, "averagePaceSecondsPerKm": 290, "startedAt": "' || CURRENT_DATE - 1 || 'T18:00:00", "polyline": "' || :'ma_vong_5km' || '"}')::jsonb, CURRENT_DATE - 1 + TIME '20:03'),
  ('5eed0009-0000-4000-8000-000000000007', :'chat_huy', 7, :'duchuy', 'seed-7', 'INVITE', 'Cuối tuần chạy vòng 5 km không?', NULL,
   ('{"invitationId": 900001, "distanceMeters": 5000, "durationSeconds": 0, "scheduledAt": "' || CURRENT_DATE + 7 || 'T05:30:00", "polyline": "' || :'ma_vong_5km' || '"}')::jsonb, CURRENT_DATE - 1 + TIME '21:00'),
  ('5eed0009-0000-4000-8000-000000000012', :'chat_ha',  4, :'minhanh', 'seed-12', 'INVITE', 'Chạy nhẹ 2 km nhé', NULL,
   ('{"invitationId": 900002, "distanceMeters": 2000, "durationSeconds": 0, "scheduledAt": "' || CURRENT_DATE + 10 || 'T19:00:00", "polyline": "' || :'ma_vong_2km' || '"}')::jsonb, CURRENT_DATE - 2 + TIME '21:00')
ON CONFLICT DO NOTHING;

-- Tin nhắn cuối của mỗi hội thoại (hiện ở danh sách chat). Phải đặt sau khi đã có tin nhắn
UPDATE conversations SET last_message_id = '5eed0009-0000-4000-8000-000000000008' WHERE id = :'chat_huy'  AND last_message_id IS NULL;
UPDATE conversations SET last_message_id = '5eed0009-0000-4000-8000-000000000013' WHERE id = :'chat_ha'   AND last_message_id IS NULL;
UPDATE conversations SET last_message_id = '5eed0009-0000-4000-8000-000000000015' WHERE id = :'chat_dang' AND last_message_id IS NULL;

-- BÀI BÁO (Markdown; E'...\n...' là xuống dòng). featured = true thì featured_order là thứ tự ghim ở trang chủ
INSERT INTO articles (id, title, summary, content, cover_url, cover_public_id, status, featured, featured_order, published_at, author_id) VALUES
  (900001, 'Khởi động đúng cách trước khi chạy', 'Năm phút khởi động giúp giảm chấn thương và chạy nhẹ hơn ngay từ km đầu.',
   E'## Năm động tác\n\n1. Xoay cổ chân, đầu gối và hông\n2. Đá lăng chân trước sau\n3. Nâng cao đùi\n4. Gót chạm mông\n5. Chạy bước nhỏ 2 phút\n\nNếu thấy đau nhói thì dừng lại, không cố chạy tiếp.',
   'https://images.unsplash.com/photo-1486218119243-13883505764c?w=1200&q=70', 'seed/khoi-dong', 'PUBLISHED', true, 1, CURRENT_DATE - 25, :'admin'),
  (900002, 'Chạy Zone 2 là gì?', 'Chạy ở nhịp tim thấp giúp xây nền sức bền mà không quá mệt.',
   E'## Zone 2\n\nLà vùng nhịp tim khoảng **60–70%** nhịp tim tối đa. Dấu hiệu dễ nhận: vẫn nói được câu dài khi đang chạy.\n\n## Tập thế nào\n\n- 3 buổi mỗi tuần, mỗi buổi 30–45 phút\n- Theo dõi nhịp tim trên vòng tay, vượt vùng thì đi bộ một đoạn',
   'https://images.unsplash.com/photo-1571008887538-b36bb32f4571?w=1200&q=70', 'seed/zone-2', 'PUBLISHED', true, 2, CURRENT_DATE - 18, :'admin'),
  (900003, 'Chạy an toàn khi trời tối', 'Cách giữ an toàn và dùng nút SOS khi chạy buổi tối.',
   E'## Trước khi chạy\n\n- Mặc áo sáng màu hoặc có phản quang\n- Điền liên hệ khẩn cấp trong hồ sơ\n\n## Khi gặp sự cố\n\nGiữ nút **SOS**: hệ thống gửi vị trí của bạn cho liên hệ khẩn cấp và bạn bè.',
   'https://images.unsplash.com/photo-1502904550040-7534597429ae?w=1200&q=70', 'seed/chay-toi', 'PUBLISHED', false, NULL, CURRENT_DATE - 6, :'admin'),
  (900004, 'Kế hoạch 8 tuần tới 5 km', 'Bản nháp: lịch tập cho người mới bắt đầu.',
   E'## Tuần 1–2\n\nChạy 1 phút, đi bộ 2 phút, lặp lại 8 lần.\n\n(Đang viết tiếp)',
   NULL, NULL, 'DRAFT', false, NULL, NULL, :'admin'),
  (900005, 'Ăn gì trước buổi chạy sáng?', 'Gợi ý bữa nhẹ 30–60 phút trước khi chạy.',
   E'## Nên ăn\n\n- Một quả chuối\n- Một lát bánh mì với mật ong\n- Một cốc nước ấm\n\n## Nên tránh\n\nĐồ chiên, nhiều chất xơ hoặc sữa ngay trước khi chạy.',
   'https://images.unsplash.com/photo-1490645935967-10de6ba17061?w=1200&q=70', 'seed/an-sang', 'PUBLISHED', false, NULL, CURRENT_DATE - 12, :'admin')
ON CONFLICT DO NOTHING;

-- PHẢN HỒI VÀ BÁO CÁO gửi cho admin. target_snapshot: nội dung bị báo cáo tại thời điểm gửi
INSERT INTO reports (id, reporter_id, type, target_id, title, content, target_snapshot, status, admin_note, handled_by, handled_at, created_at) VALUES
  (900001, :'minhanh',    'FEEDBACK',       NULL,         'Thêm bản đồ chế độ tối', 'Buổi tối bản đồ hơi chói, mong có giao diện tối.', NULL, 'PENDING', NULL, NULL, NULL, CURRENT_DATE - 1),
  (900002, :'thuha',      'COMPLAINT',      NULL,         'Tuyến gợi ý bị tối', 'Tuyến 2 km buổi tối có một đoạn không có đèn đường.', NULL, 'IN_PROGRESS', 'Đã chuyển nhóm bản đồ kiểm tra', :'admin', NULL, CURRENT_DATE - 5),
  (900003, :'phuonglinh', 'REPORT_USER',    :'thanhnam',  'Nhắn tin quấy rối', 'Người này nhắn nhiều lần dù tôi không trả lời.', '{"displayName": "Bùi Thành Nam", "accountStatus": "ACTIVE"}', 'RESOLVED', 'Đã khóa tài khoản bị báo cáo', :'admin', CURRENT_DATE - 12, CURRENT_DATE - 13),
  (900004, :'ngoclan',    'REPORT_CLUB',    :'clb_hadong', 'CLB đăng quảng cáo', 'Tôi nghĩ bài đăng có quảng cáo.', '{"clubId": "5eed0002-0000-4000-8000-000000000001"}', 'REJECTED', 'Đã kiểm tra, không có nội dung quảng cáo', :'admin', CURRENT_DATE - 15, CURRENT_DATE - 16),
  (900005, :'duchuy',     'REPORT_MESSAGE', '5eed0009-0000-4000-8000-000000000014', 'Rủ gian lận thành tích', 'Tin nhắn rủ dùng xe điện để tăng quãng đường.',
   '{"messageId": "5eed0009-0000-4000-8000-000000000014", "conversationId": "5eed0008-0000-4000-8000-000000000003", "senderId": "5eed0001-0000-4000-8000-000000000006", "senderName": "Vũ Hải Đăng", "type": "TEXT", "content": "Dùng xe điện chạy hộ quãng đường không ông ơi?"}', 'PENDING', NULL, NULL, NULL, CURRENT_DATE - 9)
ON CONFLICT DO NOTHING;

-- SOS: cùng ID với bảng sos_requests ở phần 4
INSERT INTO sos_alerts (id, user_id, run_id, latitude, longitude, note, status, triggered_at, resolved_at) VALUES
  (:'sos_lan',  :'ngoclan',    :'chay12', 20.94200, 105.69931, NULL,                'RESOLVED', CURRENT_DATE - 14 + TIME '06:02:13', CURRENT_DATE - 14 + TIME '06:27'),
  (:'sos_linh', :'phuonglinh', NULL,      20.98100, 105.78800, 'Có người bám theo', 'SENT',     CURRENT_DATE - 11 + TIME '21:15',    NULL),
  (:'sos_dang', :'haidang',    :'chay27', 20.94856, 105.69661, 'Bị chuột rút, cần người đón', 'PARTIAL', CURRENT_DATE - 26 + TIME '17:16', NULL)
ON CONFLICT DO NOTHING;

-- Từng tin SOS đã gửi đi (SMS cho người thân, PUSH cho bạn bè)
INSERT INTO sos_deliveries (id, alert_id, channel, recipient, is_follow_up, status, error_message, created_at) VALUES
  (900001, :'sos_lan',  'SMS',  '0950***106', false, 'SENT', NULL, CURRENT_DATE - 14 + TIME '06:02:16'),
  (900002, :'sos_lan',  'PUSH', :'minhanh',   false, 'SENT', NULL, CURRENT_DATE - 14 + TIME '06:02:16'),
  (900003, :'sos_lan',  'SMS',  '0950***106', true,  'SENT', NULL, CURRENT_DATE - 14 + TIME '06:27'),
  (900004, :'sos_linh', 'SMS',  '0950***107', false, 'SENT', NULL, CURRENT_DATE - 11 + TIME '21:15:03'),
  (900005, :'sos_linh', 'PUSH', :'thuha',     false, 'SENT', NULL, CURRENT_DATE - 11 + TIME '21:15:03'),
  (900006, :'sos_dang', 'SMS',  '0950***109', false, 'FAILED', 'Điện thoại gửi tin mất kết nối', CURRENT_DATE - 26 + TIME '17:16:06'),
  (900007, :'sos_dang', 'PUSH', :'duchuy',    false, 'SENT', NULL, CURRENT_DATE - 26 + TIME '17:16:03')
ON CONFLICT DO NOTHING;

-- THÔNG BÁO: app tự ghép câu theo type và params. is_read = true thì phải có read_at
INSERT INTO notifications (id, recipient_id, type, actor_id, reference_type, reference_id, params, is_read, read_at, created_at) VALUES
  (900001, :'minhanh',   'FRIEND_REQUEST_RECEIVED',     :'phuonglinh', 'USER',           :'phuonglinh',  '{"actorName": "Đỗ Phương Linh"}', false, NULL, CURRENT_DATE - 1 + TIME '20:00'),
  (900002, :'minhanh',   'RUN_INVITATION_RECEIVED',     :'duchuy',     'RUN_INVITATION', '900001',       '{"actorName": "Trần Đức Huy"}', false, NULL, CURRENT_DATE - 1 + TIME '21:00'),
  (900003, :'minhanh',   'CLUB_EVENT_SUBMITTED',        :'duchuy',     'CLUB_EVENT',     :'sk_tiepsuc',  '{"clubName": "VataS Hà Đông Runners", "actorName": "Trần Đức Huy", "eventName": "Chạy tiếp sức 4 x 2 km"}', false, NULL, CURRENT_DATE - 1),
  (900004, :'minhanh',   'CLUB_EVENT_RUN_FLAGGED',      NULL,          'CLUB_EVENT',     :'sk_50km',     '{"reasons": "tốc độ cao liên tục", "clubName": "VataS Hà Đông Runners", "eventName": "Thử thách 50 km", "runnerName": "Vũ Hải Đăng"}', true, CURRENT_DATE - 1, CURRENT_DATE - 2 + TIME '17:15'),
  (900005, :'minhanh',   'FRIEND_SOS',                  :'ngoclan',    'SOS',            :'sos_lan',     '{"time": "06:02", "mapUrl": "https://maps.google.com/?q=20.94200,105.69931", "actorName": "Hoàng Ngọc Lan"}', true, CURRENT_DATE - 14 + TIME '06:10', CURRENT_DATE - 14 + TIME '06:03'),
  (900006, :'duchuy',    'CLUB_MEMBER_INVITED',         :'quangkhai',  'CLUB',           :'clb_ptit',    '{"clubName": "PTIT Running Club", "actorName": "Phạm Quang Khải"}', false, NULL, CURRENT_DATE - 2),
  (900007, :'duchuy',    'CLUB_EVENT_REJECTED',         :'minhanh',    'CLUB_EVENT',     :'sk_xuyendem', '{"reason": "Cự ly quá dài, không an toàn", "clubName": "VataS Hà Đông Runners", "actorName": "Nguyễn Minh Anh", "eventName": "Chạy xuyên đêm 100 km"}', true, CURRENT_DATE - 33, CURRENT_DATE - 34),
  (900008, :'thuha',     'CLUB_NEW_POST',               :'minhanh',    'CLUB_POST',      '900003',       '{"clubName": "VataS Hà Đông Runners", "actorName": "Nguyễn Minh Anh", "postTitle": "Chúc mừng Đức Huy"}', false, NULL, CURRENT_DATE - 1 + TIME '20:30'),
  (900009, :'quangkhai', 'CLUB_JOIN_REQUEST_SUBMITTED', :'ngoclan',    'CLUB',           :'clb_ptit',    '{"clubName": "PTIT Running Club", "actorName": "Hoàng Ngọc Lan"}', false, NULL, CURRENT_DATE - 1),
  (900010, :'ngoclan',   'CLUB_EVENT_CANCELLED',        :'minhanh',    'CLUB_EVENT',     :'sk_vanquan',  '{"reason": "Dự báo mưa bão cả tuần", "clubName": "VataS Hà Đông Runners", "actorName": "Nguyễn Minh Anh", "eventName": "Chạy quanh hồ Văn Quán"}', true, CURRENT_DATE - 11, CURRENT_DATE - 12),
  (900011, :'haidang',   'RUN_INTEGRITY_CONFIRMED',     NULL,          'RUN',            :'chay14',      '{"note": "Tốc độ 25 km/h với nhịp tim 88: đi xe"}', true, CURRENT_DATE - 16, CURRENT_DATE - 17 + TIME '08:30'),
  (900012, :'phuonglinh', 'CLUB_MEMBER_INVITED',        :'minhanh',    'CLUB',           :'clb_hadong',  '{"clubName": "VataS Hà Đông Runners", "actorName": "Nguyễn Minh Anh"}', false, NULL, CURRENT_DATE - 1),
  (900013, :'minhanh', 'FRIEND_REQUEST_ACCEPTED', :'quangkhai', 'USER', :'quangkhai', '{"actorName": "Phạm Quang Khải"}', true, CURRENT_DATE - 84, CURRENT_DATE - 84),
  (900014, :'minhanh', 'RUN_INVITATION_ACCEPTED', :'thuha', 'RUN_INVITATION', '900002', '{"actorName": "Lê Thu Hà"}', true, CURRENT_DATE - 1, CURRENT_DATE - 1),
  (900015, :'minhanh', 'RUN_INVITATION_DECLINED', :'ngoclan', 'RUN_INVITATION', '900003', '{"actorName": "Hoàng Ngọc Lan"}', true, CURRENT_DATE - 7, CURRENT_DATE - 7),
  (900016, :'minhanh', 'FRIEND_SOS_RESOLVED', :'ngoclan', 'SOS', :'sos_lan', '{"actorName": "Hoàng Ngọc Lan"}', true, CURRENT_DATE - 14 + TIME '06:28', CURRENT_DATE - 14 + TIME '06:28'),
  (900017, :'minhanh', 'CLUB_REQUEST_APPROVED', NULL, 'CLUB', :'clb_hadong', '{"clubName": "VataS Hà Đông Runners"}', true, CURRENT_DATE - 80, CURRENT_DATE - 80),
  (900018, :'duchuy', 'CLUB_EVENT_APPROVED', :'minhanh', 'CLUB_EVENT', :'sk_5km', '{"clubName": "VataS Hà Đông Runners", "actorName": "Nguyễn Minh Anh", "eventName": "5 km nhanh nhất Hà Đông"}', true, CURRENT_DATE - 14, CURRENT_DATE - 14),
  (900019, :'duchuy', 'CLUB_CLUB_SUSPENDED', NULL, 'CLUB', :'clb_hoguom', '{"reason": "Nhiều báo cáo về nội dung quảng cáo", "clubName": "Hồ Gươm Night Run"}', false, NULL, CURRENT_DATE - 10),
  (900020, :'duchuy', 'RUN_INTEGRITY_CLEARED', NULL, 'RUN', :'chay30', '{}', true, CURRENT_DATE - 27 + TIME '09:00', CURRENT_DATE - 27 + TIME '09:00'),
  (900021, :'duchuy', 'CLUB_ROLE_CHANGED', :'minhanh', 'CLUB', :'clb_hadong', '{"role": "Cộng tác viên", "clubName": "VataS Hà Đông Runners", "actorName": "Nguyễn Minh Anh"}', true, CURRENT_DATE - 77, CURRENT_DATE - 77),
  (900022, :'duchuy', 'FRIEND_SOS', :'haidang', 'SOS', :'sos_dang', '{"time": "17:16", "mapUrl": "https://maps.google.com/?q=20.94856,105.69661", "actorName": "Vũ Hải Đăng"}', true, CURRENT_DATE - 26 + TIME '17:17', CURRENT_DATE - 26 + TIME '17:17'),
  (900023, :'thuha', 'CLUB_EVENT_PUBLISHED', NULL, 'CLUB_EVENT', :'sk_chunhat', '{"clubName": "VataS Hà Đông Runners", "eventName": "Giải chạy sáng Chủ nhật"}', false, NULL, CURRENT_DATE - 3),
  (900024, :'thuha', 'REPORT_STATUS_UPDATED', NULL, 'REPORT', '900002', '{"status": "Đang xử lý", "reportTitle": "Tuyến gợi ý bị tối"}', false, NULL, CURRENT_DATE - 4),
  (900025, :'thuha', 'CLUB_EVENT_PAUSED', :'quangkhai', 'CLUB_EVENT', :'sk_ptit', '{"clubName": "PTIT Running Club", "actorName": "Phạm Quang Khải", "eventName": "PTIT Challenge 30 km"}', false, NULL, CURRENT_DATE - 1),
  (900026, :'ngoclan', 'HEALTH_ALERT', NULL, 'RUN', :'chay11', '{"heartRate": "152", "threshold": "150"}', true, CURRENT_DATE - 4 + TIME '06:00', CURRENT_DATE - 4 + TIME '06:00'),
  (900027, :'haidang', 'CLUB_REQUEST_REJECTED', NULL, 'CLUB_REQUEST', :'yc_duaxe', '{"reason": "Nội dung không liên quan đến chạy bộ", "clubName": "Đua Xe Đêm"}', true, CURRENT_DATE - 32, CURRENT_DATE - 32),
  (900028, :'haidang', 'CLUB_EVENT_RUN_DISQUALIFIED', :'minhanh', 'CLUB_EVENT', :'sk_5km', '{"reason": "Tốc độ 22 km/h nhưng nhịp tim 92", "clubName": "VataS Hà Đông Runners", "eventName": "5 km nhanh nhất Hà Đông"}', false, NULL, CURRENT_DATE - 1),
  (900029, :'phuonglinh', 'CLUB_JOIN_REQUEST_APPROVED', :'quangkhai', 'CLUB', :'clb_ptit', '{"clubName": "PTIT Running Club", "actorName": "Phạm Quang Khải"}', true, CURRENT_DATE - 30, CURRENT_DATE - 30),
  (900030, :'phuonglinh', 'REPORT_STATUS_UPDATED', NULL, 'REPORT', '900003', '{"status": "Đã giải quyết", "reportTitle": "Nhắn tin quấy rối"}', true, CURRENT_DATE - 12, CURRENT_DATE - 12)
ON CONFLICT DO NOTHING;

\echo 'Da nap xong du lieu mau.'
