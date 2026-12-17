# social-service

Bạn bè, mời chạy cùng, chat 1-1, thông báo, SOS, bài báo nổi bật, phản hồi/báo cáo (cổng 8083, database `social_db`).
Gọi qua Gateway: `http://localhost:8080/api/v1/...`.

## API

50 API. Swagger: `http://localhost:8083/swagger-ui.html` (cần override mở cổng). API `/api/v1/admin/**` cần role ADMIN,
người dùng thường nhận 403.

| # | Method | Đường dẫn | Mô tả |
|---|---|---|---|
| 1 | GET | `/api/v1/social/users/search` | Tìm người dùng theo tên |
| 2 | GET | `/api/v1/social/users/{userId}/relationship` | Quan hệ với một người |
| 3 | POST | `/api/v1/friends/requests` | Gửi lời mời kết bạn |
| 4 | GET | `/api/v1/friends/requests?direction=RECEIVED\|SENT` | Lời mời đã nhận (mặc định) / đã gửi |
| 5 | PATCH | `/api/v1/friends/requests/{userId}` | `{action: ACCEPT \| DECLINE}` chấp nhận / từ chối |
| 6 | DELETE | `/api/v1/friends/requests/{userId}` | Thu hồi lời mời đã gửi |
| 7 | GET | `/api/v1/friends` | Danh sách bạn bè |
| 8 | DELETE | `/api/v1/friends/{userId}` | Hủy kết bạn |
| 9 | POST | `/api/v1/run-invitations` | Gửi lời mời chạy |
| 10 | GET | `/api/v1/run-invitations?direction=RECEIVED\|SENT&status=` | Lời mời chạy đã nhận (mặc định) / đã gửi |
| 11 | PATCH | `/api/v1/run-invitations/{id}` | `{action: ACCEPT \| DECLINE}` đồng ý / từ chối |
| 12 | DELETE | `/api/v1/run-invitations/{id}` | Hủy lời mời chạy |
| 13 | GET | `/api/v1/chats/conversations` | Hộp thư |
| 14 | POST | `/api/v1/chats/conversations` | Mở cuộc trò chuyện |
| 15 | GET | `/api/v1/chats/conversations/{conversationId}` | Chi tiết cuộc trò chuyện |
| 16 | GET | `/api/v1/chats/conversations/{conversationId}/messages` | Tin nhắn (phân trang theo seq) |
| 17 | POST | `/api/v1/chats/conversations/{conversationId}/messages` | Gửi tin nhắn |
| 18 | POST | `/api/v1/chats/conversations/{conversationId}/read` | Đánh dấu đã xem |
| 19 | DELETE | `/api/v1/chats/messages/{messageId}` | Thu hồi tin nhắn (15 phút) |
| 20 | GET | `/api/v1/chats/unread-count` | Tổng tin chưa đọc |
| 21 | POST | `/api/v1/social/uploads/signature` | Chữ ký upload: `{purpose: CHAT_MEDIA, conversationId, kind}` (ảnh / tin thoại) hoặc `{purpose: REPORT_ATTACHMENT}` (ảnh minh chứng) |
| 22 | GET | `/api/v1/notifications` | Danh sách thông báo |
| 23 | GET | `/api/v1/notifications/unread-count` | Số thông báo chưa đọc |
| 24 | PATCH | `/api/v1/notifications/{id}/read` | Đánh dấu một thông báo đã đọc |
| 25 | PATCH | `/api/v1/notifications/read-all` | Đánh dấu tất cả đã đọc |
| 26 | DELETE | `/api/v1/notifications/{id}` | Xóa thông báo |
| 27 | POST | `/api/v1/notifications/push-tokens` | Đăng ký token push |
| 28 | DELETE | `/api/v1/notifications/push-tokens` | Hủy token push |
| 29 | GET | `/api/v1/sos/alerts` | Lịch sử SOS của mình |
| 30 | POST | `/api/v1/sos/alerts/{id}/resolve` | "Tôi đã an toàn" |
| 31 | GET | `/api/v1/articles/featured?limit=5` | Bài nổi bật (trang chủ) |
| 32 | GET | `/api/v1/articles` | Danh sách bài đã đăng |
| 33 | GET | `/api/v1/articles/{id}` | Chi tiết bài (Markdown) |
| 34 | GET | `/api/v1/admin/articles` | Admin: danh sách bài |
| 35 | GET | `/api/v1/admin/articles/{id}` | Admin: chi tiết bài |
| 36 | POST | `/api/v1/admin/articles` | Admin: tạo bài (DRAFT) |
| 37 | PUT | `/api/v1/admin/articles/{id}` | Admin: sửa bài |
| 38 | PATCH | `/api/v1/admin/articles/{id}/status` | Admin: `{status: PUBLISHED}` đăng / `{status: DRAFT}` gỡ (tự bỏ nổi bật) |
| 39 | PATCH | `/api/v1/admin/articles/{id}/featured` | Admin: bật/tắt nổi bật |
| 40 | DELETE | `/api/v1/admin/articles/{id}` | Admin: xóa bài |
| 41 | POST | `/api/v1/admin/social/uploads/signature` | Admin: chữ ký upload `{purpose: ARTICLE_COVER}` (ảnh bìa) |
| 42 | POST | `/api/v1/reports` | Gửi phản hồi / báo cáo (10 lần/ngày) |
| 43 | GET | `/api/v1/reports/me` | Phản hồi của tôi |
| 44 | GET | `/api/v1/reports/{id}` | Chi tiết phản hồi của tôi |
| 45 | GET | `/api/v1/admin/reports` | Admin: danh sách phản hồi |
| 46 | GET | `/api/v1/admin/reports/{id}` | Admin: chi tiết kèm bản chụp đối tượng |
| 47 | PATCH | `/api/v1/admin/reports/{id}/status` | Admin: đổi trạng thái (báo cho người gửi) |
| 48 | GET | `/api/v1/admin/reports/statistics` | Admin: thống kê |
| 49 | GET | `/internal/social/friendships/check?userA&userB` | Nội bộ: hai người có là bạn |
| 50 | GET | `/internal/social/users/{userId}/friend-ids` | Nội bộ: id bạn bè |

API nội bộ không đi qua Gateway, cần header `X-Internal-Token`.

## Realtime (WebSocket STOMP)

Endpoint `ws://localhost:8080/ws/social` (WebSocket thuần, không SockJS). Khung `CONNECT` gửi header
`Authorization: Bearer <accessToken>`. Client chỉ được `SUBSCRIBE` vào `/user/queue/...` và `SEND` tới `/app/...`.

| Kênh | Nội dung |
|---|---|
| `/user/queue/messages` | `RealtimeMessageEvent`: `MESSAGE_CREATED`, `MESSAGE_RECALLED` |
| `/user/queue/read-receipts` | `ReadReceiptEvent` khi người kia xem tin |
| `/user/queue/typing` | `TypingEvent` (client gửi `/app/chats.typing`) |
| `/user/queue/notifications` | `RealtimeNotificationEvent`; `notification = null` khi chỉ cập nhật `unreadCount` |
| `/user/queue/errors` | Lỗi xử lý khung STOMP |

Tài khoản đăng nhập ở nơi khác (`auth.session-replaced`): kết nối của phiên cũ nhận khung `ERROR` với header
`message` = `SESSION_REPLACED` (body `{"code":2023,...}`) rồi bị đóng (mã 4001); `CONNECT` bằng token phiên cũ bị từ chối
với cùng message.

## Kafka

| Topic | Xử lý |
|---|---|
| `auth.user-registered`, `auth.account-status-changed`, `user.profile-updated` | Cập nhật bản sao `social_users` |
| `auth.user-deleted` | Xóa bạn bè, token push, thông báo; hủy lời mời chạy đang chờ |
| `club.*` (5 topic) | Thông báo CLB |
| `health.alert-raised` | Thông báo cảnh báo nhịp tim |
| `sos.triggered` | SMS tới liên hệ khẩn cấp + thông báo cho bạn bè |
| `auth.session-replaced` | Đóng WebSocket phiên cũ; xóa push token có `last_used_at` trước lúc đổi phiên (bảng `push_tokens` không gắn với phiên đăng nhập; token app phiên mới đăng ký sau đó được giữ) |
| `run.integrity-reviewed` | Báo người chạy kết quả xem xét: `RUN_INTEGRITY_CLEARED` hoặc `RUN_INTEGRITY_CONFIRMED` (kèm ghi chú) |
| `club.notification-requested` | Thêm `CLUB_EVENT_RUN_FLAGGED` (Leader/Collaborator, mã lý do được dịch thành câu ngắn) và `CLUB_EVENT_RUN_DISQUALIFIED` (người chạy) |

Thử thủ công: mở Kafka UI (http://localhost:8090), chọn topic, Produce Message với envelope
`{"eventId": "...", "eventType": "<topic>", "version": 1, "payload": {...}}`. Gửi lại cùng `eventId` không tạo thông báo thứ hai.

SMS của SOS chọn bằng `SMS_PROVIDER`:

| Giá trị | Cách gửi |
|---|---|
| `LOG` (mặc định) | Chỉ ghi log `[SMS] to=0912***678 content="..."` |
| `ESMS` | eSMS.vn, tin loại 8 (đầu số cố định). Cần `SMS_API_KEY`, `SMS_SECRET_KEY`. `SMS_SANDBOX=true` thì eSMS nhận request nhưng không gửi tới máy |
| `ANDROID_GATEWAY` | Gửi bằng SIM của một điện thoại Android chạy app [SMS Gateway for Android](https://docs.sms-gate.app/getting-started/local-server/) |

Cài đặt `ANDROID_GATEWAY`:

1. Cài app, cấp quyền gửi SMS, tắt tối ưu pin cho app, bật **Local Server** rồi bấm Start/Online.
2. Cho điện thoại và máy chạy backend vào cùng một mạng.
3. Điền `SMS_GATEWAY_URL` (vd `http://192.168.1.50:8080`), `SMS_GATEWAY_USERNAME`, `SMS_GATEWAY_PASSWORD` trong `.env`, đặt
   `SMS_PROVIDER=ANDROID_GATEWAY`, rồi chạy `docker compose up -d social-service`. IP điện thoại đổi thì làm lại bước này.
   Máy có 2 SIM thì đặt `SMS_GATEWAY_SIM` là SIM gửi được tin.

`sos_deliveries.status = SENT` chưa chắc tin đã tới người nhận: với `ESMS` là eSMS đã nhận tin; với `ANDROID_GATEWAY` là điện thoại đã gửi,
hoặc đã nhận lệnh mà sau 6 giây chưa báo lỗi. Gửi lỗi thì lý do nằm ở `sos_deliveries.error_message`; bạn bè vẫn được thông báo trong app.
