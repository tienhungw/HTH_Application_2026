# auth-service

Đăng ký, xác thực email bằng OTP, đăng nhập (mật khẩu, Google, Facebook), cấp JWT RS256, một phiên đăng nhập cho mỗi
tài khoản `USER`, quên mật khẩu, quản lý tài khoản của tôi, khóa/mở khóa tài khoản (admin). Cổng `8081`, database
`auth_db`, đi qua api-gateway tại `/api/v1/auth/**` và `/api/v1/admin/auth/**`.

## API

| Method | Đường dẫn | Cần token | Mô tả |
|---|---|---|---|
| POST | `/api/v1/auth/register` | — | Đăng ký bằng email, số điện thoại, mật khẩu; gửi OTP |
| POST | `/api/v1/auth/register/verify` | — | Xác thực OTP, vào app ngay (trả token) |
| POST | `/api/v1/auth/otp/resend` | — | Gửi lại OTP |
| POST | `/api/v1/auth/login` | — | Đăng nhập bằng email hoặc số điện thoại + mật khẩu |
| POST | `/api/v1/auth/social` | — | **Đăng nhập / đăng ký bằng Google hoặc Facebook** |
| POST | `/api/v1/auth/refresh` | — | Làm mới token |
| POST | `/api/v1/auth/password/forgot`, `/password/forgot/verify`, `/password/reset` | — | Quên mật khẩu (cũng là cách đặt mật khẩu cho tài khoản tạo từ mạng xã hội) |
| POST | `/api/v1/auth/logout` | ✓ | Đăng xuất thiết bị hiện tại |
| GET | `/api/v1/auth/me` | ✓ | Tài khoản của tôi, thêm `linkedProviders`, `hasPassword` |
| PUT | `/api/v1/auth/password` | ✓ | Đổi mật khẩu; tài khoản chưa có mật khẩu thì **đặt lần đầu** (bỏ trống `currentPassword`) |
| PUT | `/api/v1/auth/phone` | ✓ | Đổi / thêm số điện thoại |
| POST | `/api/v1/auth/email/change-request`, `/email/change-confirm` | ✓ | Đổi email bằng OTP gửi tới email mới |
| DELETE | `/api/v1/auth/account` | ✓ | Xóa tài khoản |
| POST | `/api/v1/auth/social/link` | ✓ | **Liên kết thêm Google / Facebook** |
| DELETE | `/api/v1/auth/social/{provider}` | ✓ | **Gỡ liên kết** (`GOOGLE` hoặc `FACEBOOK`) |
| PATCH | `/api/v1/admin/auth/accounts/{id}/status` | ADMIN | Khóa / mở khóa: `{action: LOCK \| UNLOCK, reason}` (thay `/lock`, `/unlock`) |
| GET | `/api/v1/admin/auth/accounts/{id}` | ADMIN | Xem tài khoản (thêm `linkedProviders`, `hasPassword`) |
| GET | `/api/v1/admin/auth/accounts/{id}/status-history` | ADMIN | Lịch sử trạng thái |
| GET | `/api/v1/admin/auth/accounts/{id}/logins` | ADMIN | 20 lần đăng nhập gần nhất (phương thức `LOGIN`, `GOOGLE`, `FACEBOOK`, …) |

## Đăng nhập bằng Google / Facebook

### Luồng

```
App ──SDK Google/Facebook──> token
App ──POST /api/v1/auth/social {provider, token}──> auth-service
auth-service ──kiểm tra token với nhà cung cấp──> Google (JWKS) / Facebook (Graph API)
auth-service ──> tìm/tạo tài khoản, mở phiên (như /auth/login) ──> AuthTokenResponse + newAccount
```

- **Google**: `token` là **ID token** (Google Sign-In / Credential Manager trả về). Backend kiểm tra chữ ký RS256 bằng khóa
  công khai của Google (`https://www.googleapis.com/oauth2/v3/certs`, cache theo `Cache-Control`), `iss` là
  `accounts.google.com` hoặc `https://accounts.google.com`, `aud` thuộc `GOOGLE_CLIENT_IDS`, `exp` chưa qua.
  Lấy `sub`, `email`, `email_verified`, `hd`, `name`, `picture`. Theo tài liệu "Verify the Google ID token on your server
  side" của Google.
- **Facebook**: `token` là **user access token** (Facebook Login SDK). Backend gọi `GET /{version}/debug_token` với app
  access token `{app-id}|{app-secret}`: token phải `is_valid` và `app_id` đúng `FACEBOOK_APP_ID` (thiếu bước này thì
  token cấp cho app khác cũng đăng nhập được). Rồi gọi `GET /{version}/me?fields=id,name,email,picture` kèm
  `appsecret_proof` (HMAC-SHA256 của token, khóa là app secret) và kiểm tra `id` khớp `user_id` của `debug_token`.
- Không tin thông tin app gửi kèm: email, tên chỉ lấy từ nhà cung cấp. Không log token.
- Gọi nhà cung cấp quá 5 giây (`app.social.timeout`) hoặc lỗi mạng/5xx → `2026 SOCIAL_PROVIDER_UNAVAILABLE` (503).
- Một phiên đăng nhập áp dụng y như đăng nhập bằng mật khẩu: đăng nhập Google/Facebook đẩy phiên cũ ra (`SESSION_REPLACED`).
  Lịch sử đăng nhập ghi phương thức `GOOGLE` / `FACEBOOK`.

### Tài khoản được chọn thế nào

| Tình huống | Xử lý |
|---|---|
| Đã có liên kết (`account_identities`) khớp | Đăng nhập |
| Chưa có liên kết, Google trả email **có thẩm quyền** trùng tài khoản đang `ACTIVE` | Tự liên kết rồi đăng nhập |
| Như trên nhưng tài khoản đang `PENDING_VERIFICATION` | Coi như đã xác minh email, kích hoạt, liên kết. **Mật khẩu đặt lúc đăng ký bị bỏ** (người đăng ký chưa chứng minh sở hữu email) |
| Chưa có liên kết, **Facebook** trả email trùng tài khoản có sẵn | **Không tự liên kết**: `2028 SOCIAL_LINK_REQUIRED` — đăng nhập bằng mật khẩu rồi liên kết trong cài đặt |
| Google trả email đã xác minh nhưng **không có thẩm quyền** (không phải `@gmail.com`, không có `hd`) trùng tài khoản có sẵn | Như Facebook: `2028` |
| Email chưa có tài khoản | Tạo tài khoản `ACTIVE`, `email_verified_at = now`, chưa có mật khẩu và số điện thoại. Google: chỉ khi `email_verified = true`. Facebook: khi có email. `newAccount = true` |
| Nhà cung cấp không trả email (hoặc Google chưa xác minh email) | `2027 SOCIAL_EMAIL_REQUIRED` — app xin lại quyền email |
| Tài khoản `LOCKED` | `2005 ACCOUNT_LOCKED` như đăng nhập thường |
| Tài khoản đã xóa | Không tìm thấy: liên kết bị gỡ lúc xóa, coi như chưa có tài khoản |
| Khóa của nhà cung cấp chưa cấu hình | `2024 SOCIAL_PROVIDER_DISABLED` (503) |
| Token sai, hết hạn, sai `aud` (Google) hoặc sai app (Facebook) | `2025 SOCIAL_TOKEN_INVALID` (401) |

"Có thẩm quyền" theo tài liệu của Google: Google chỉ bảo đảm chủ sở hữu email khi `email_verified = true` **và** email là
`@gmail.com` hoặc tài khoản Google Workspace (có claim `hd`). Email Facebook không bảo đảm đã xác minh. Tự liên kết bằng
email không có thẩm quyền cho phép người khác chiếm tài khoản chỉ bằng cách đặt email của nạn nhân vào tài khoản
Google/Facebook của mình.

### Tài khoản chưa có mật khẩu

- `PUT /auth/password`: đặt mật khẩu lần đầu, bỏ trống `currentPassword` (giữ nguyên liên kết). Quên mật khẩu (OTP gửi
  về email) cũng đặt được mật khẩu nhưng **gỡ mọi liên kết** (xem dưới).
- `PUT /auth/phone`, `POST /auth/email/change-request`, `DELETE /auth/account`: thay `password` bằng `socialProvider` +
  `socialToken` (token **mới** lấy từ SDK của nhà cung cấp đã liên kết). Thiếu → `2033 REAUTHENTICATION_REQUIRED`;
  token của tài khoản Google/Facebook khác → `2034 SOCIAL_IDENTITY_MISMATCH`.
- Không gỡ được liên kết cuối cùng khi chưa có mật khẩu: `2032 LAST_LOGIN_METHOD`.
- Đăng nhập bằng mật khẩu vào tài khoản chưa có mật khẩu: `2003 INVALID_CREDENTIALS` (như sai mật khẩu).

### Quên mật khẩu gỡ mọi liên kết

Đặt lại mật khẩu bằng OTP email (`/password/reset`) gỡ **mọi** liên kết Google/Facebook của tài khoản, cùng với việc
đăng xuất mọi thiết bị như trước. Lý do: email Facebook không bảo đảm đã xác minh, nên người khác có thể đặt email của
nạn nhân vào Facebook, đăng ký trước, rồi gắn thêm cả Google của họ qua `/auth/social/link`. Khi chủ email thật lấy lại
tài khoản bằng OTP, các liên kết đó bị gỡ nên kẻ kia không còn đăng nhập được. Người dùng hợp lệ chỉ cần liên kết lại
trong cài đặt. Đổi mật khẩu khi đang đăng nhập (`PUT /auth/password`) không gỡ liên kết.

### Ảnh hưởng tới service khác

- `auth.user-registered` của tài khoản tạo từ mạng xã hội có `phoneNumber = null`, `status = ACTIVE`, `displayName` lấy từ
  tên nhà cung cấp (thiếu thì lấy phần trước `@` của email, cuối cùng là `Runner`). user-service cho phép
  `user_profiles.phone_number` NULL (migration `V3__nullable_phone_number.sql`), DTO trả `null`.
  Social và Club không lưu số điện thoại.
- Ảnh đại diện của nhà cung cấp **không** chuyển sang user-service: payload không có trường ảnh, và avatar của
  user-service phải là ảnh Cloudinary có `publicId`.
- api-gateway: `POST /api/v1/auth/social` là đường dẫn public, giới hạn tần suất chung với `/auth/login`.

## Lấy khóa

Để trống biến nào thì nhà cung cấp đó tắt (API trả 2024), mọi chức năng khác chạy như cũ. Điền vào `.env` (không commit):

| Biến | Ý nghĩa |
|---|---|
| `GOOGLE_CLIENT_IDS` | Các OAuth client ID được chấp nhận làm `aud`, phân tách bằng dấu phẩy |
| `FACEBOOK_APP_ID` | App ID |
| `FACEBOOK_APP_SECRET` | App Secret (chỉ ở backend, không bao giờ đưa vào app) |
| `FACEBOOK_GRAPH_VERSION` | Phiên bản Graph API, ví dụ `v21.0`; để trống dùng `v21.0`. Nên đặt bằng phiên bản app đang dùng ở Meta for Developers |

### Google (Google Cloud Console)

1. Vào <https://console.cloud.google.com/>, tạo hoặc chọn project.
2. **APIs & Services → OAuth consent screen**: khai báo tên app, email hỗ trợ, phạm vi `openid`, `email`, `profile`.
3. **APIs & Services → Credentials → Create credentials → OAuth client ID**, tạo đủ các loại app dùng:
   - **Web application**: không cần redirect URI cho luồng này. Trên Android, app truyền client ID loại Web làm
     `serverClientId` để nhận ID token, nên `aud` của token là **client ID Web**.
   - **Android**: tên package của app và SHA-1 của khóa ký (debug và release là hai SHA-1 khác nhau).
   - **iOS**: bundle ID của app.
4. Ghi **tất cả** client ID vào `GOOGLE_CLIENT_IDS` (ví dụ `xxx-web.apps.googleusercontent.com,xxx-android...,xxx-ios...`).
   Token có `aud` không nằm trong danh sách bị từ chối (2025).

### Facebook (Meta for Developers)

1. Vào <https://developers.facebook.com/apps>, **Create app**, chọn loại có Facebook Login.
2. Thêm sản phẩm **Facebook Login**; khai báo nền tảng Android (tên package, class Activity, key hash) và iOS (bundle ID).
3. **App settings → Basic**: lấy **App ID** và **App Secret** → `FACEBOOK_APP_ID`, `FACEBOOK_APP_SECRET`.
4. App xin quyền `public_profile` và `email` khi đăng nhập. Trước khi phát hành, kiểm tra ở **App Review → Permissions and
   Features** rằng quyền `email` đã có mức truy cập cần thiết và app ở chế độ Live; nếu không, Facebook không trả email
   và backend trả 2027.
5. Ghi phiên bản Graph API của app (trang **App settings → Advanced**) vào `FACEBOOK_GRAPH_VERSION`.

## Cho nhóm làm app

| Việc | App làm gì |
|---|---|
| Đăng nhập Google | Dùng Google Sign-In / Credential Manager lấy **ID token** (Android: `serverClientId` = client ID Web), gửi `POST /api/v1/auth/social` `{"provider":"GOOGLE","token":"<idToken>"}` |
| Đăng nhập Facebook | Dùng Facebook Login SDK xin `public_profile`, `email`, lấy **access token**, gửi `{"provider":"FACEBOOK","token":"<accessToken>"}` |
| Response | Giống `/auth/login`. `newAccount = true`: tài khoản vừa tạo → vào màn hình nhập hồ sơ và **hỏi số điện thoại** (tài khoản mạng xã hội chưa có số), gọi `PUT /api/v1/auth/phone` với `socialProvider` + `socialToken` |
| `account.hasPassword = false` | Màn hình cài đặt hiện "Đặt mật khẩu" (`PUT /auth/password` không cần mật khẩu cũ). Các thao tác đổi số điện thoại / email / xóa tài khoản: lấy token mới từ SDK rồi gửi `socialProvider` + `socialToken` thay `password` |
| `account.linkedProviders` | Màn hình cài đặt: nút Liên kết (`POST /auth/social/link`) / Gỡ liên kết (`DELETE /auth/social/{provider}`) |
| Sau quên mật khẩu | Mọi liên kết Google/Facebook đã bị gỡ: báo người dùng liên kết lại trong cài đặt nếu muốn. Tài khoản chưa có mật khẩu muốn đặt mật khẩu mà giữ liên kết thì dùng `PUT /auth/password` khi đang đăng nhập |
| `2028 SOCIAL_LINK_REQUIRED` | "Email này đã có tài khoản. Đăng nhập bằng mật khẩu rồi liên kết trong cài đặt" |
| `2027 SOCIAL_EMAIL_REQUIRED` | Xin lại quyền email (Facebook) hoặc dùng tài khoản Google khác |
| `2024` / `2026` (503) | Ẩn nút hoặc báo tạm thời không dùng được; vẫn cho đăng nhập bằng mật khẩu |
| `2025` (401) | Đăng xuất SDK của nhà cung cấp rồi cho đăng nhập lại |
| `2023 SESSION_REPLACED` | Như đăng nhập thường (README gốc, mục "Bảo mật và chống gian lận") |

### Mã lỗi mới

| Mã | HTTP | Ý nghĩa |
|---|---|---|
| 2024 `SOCIAL_PROVIDER_DISABLED` | 503 | Chưa cấu hình khóa của nhà cung cấp |
| 2025 `SOCIAL_TOKEN_INVALID` | 401 | Token sai, hết hạn, cấp cho app khác |
| 2026 `SOCIAL_PROVIDER_UNAVAILABLE` | 503 | Không gọi được Google/Facebook |
| 2027 `SOCIAL_EMAIL_REQUIRED` | 400 | Không có email (đã xác minh) |
| 2028 `SOCIAL_LINK_REQUIRED` | 409 | Email đã có tài khoản, phải đăng nhập bằng mật khẩu rồi liên kết |
| 2029 `SOCIAL_IDENTITY_IN_USE` | 409 | Tài khoản Google/Facebook này đã gắn với tài khoản khác |
| 2030 `SOCIAL_PROVIDER_ALREADY_LINKED` | 409 | Tài khoản đã gắn một tài khoản khác của cùng nhà cung cấp |
| 2031 `SOCIAL_PROVIDER_NOT_LINKED` | 404 | Chưa liên kết nhà cung cấp này |
| 2032 `LAST_LOGIN_METHOD` | 409 | Không gỡ được cách đăng nhập duy nhất |
| 2033 `REAUTHENTICATION_REQUIRED` | 400 | Tài khoản chưa có mật khẩu: cần `socialProvider` + `socialToken` |
| 2034 `SOCIAL_IDENTITY_MISMATCH` | 403 | Token mạng xã hội không thuộc tài khoản đã liên kết |

## Dữ liệu

- `V3__social_login.sql`: bảng `account_identities` (unique `(provider, provider_user_id)` và `(account_id, provider)`,
  xóa theo tài khoản), `accounts.password_hash` và `phone_number` cho phép NULL, `login_history.method` thêm `GOOGLE`,
  `FACEBOOK`.
- Xóa tài khoản gỡ mọi liên kết để tài khoản Google/Facebook đó đăng ký lại được.

## Cấu hình

`application.yaml`, mục `app.social` (`timeout`, `google.client-ids`, `google.jwks-uri`, `facebook.app-id`,
`facebook.app-secret`, `facebook.graph-version`), biến môi trường ở mục "Lấy khóa".
