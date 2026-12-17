# club-service

Câu lạc bộ chạy bộ (cổng 8084, database `club_db`), 59 API:
- **6A**: yêu cầu tạo CLB + admin duyệt, tìm kiếm/xem/sửa/xóa CLB, tham gia/rời, yêu cầu tham gia, lời mời, thành viên, vai trò.
- **6B**: sự kiện, tham gia sự kiện, bảng xếp hạng, nhận `run.completed`.
- **6C**: hoạt động (bài đăng), lịch tập, thống kê, gợi ý CLB, admin quản lý CLB và sự kiện, thông báo bên Social.

Gọi qua Gateway: `http://localhost:8080/api/v1/clubs/...`.
Swagger: `http://localhost:8084/swagger-ui.html` (cần `docker-compose.override.yml` mở cổng).

## Phân quyền

Vai trò trong CLB **không nằm trong JWT**: lưu ở `club_members` và đọc lại ở mỗi request, nên cấp/thu hồi quyền có
hiệu lực ngay. Một người có thể là Leader/Collaborator/Member của nhiều CLB. Admin hệ thống không có quyền trong CLB qua
các API này.

**Nguồn sự thật là `Enums/ClubRole` + `Enums/ClubPermission`**: mỗi vai trò khai báo tập quyền của riêng nó, quyền thực tế
gộp thêm quyền của mọi vai trò thấp hơn (Leader ⊃ Collaborator ⊃ Member). Service hỏi theo quyền qua
`ClubPermissionService.require(clubId, userId, ClubPermission.X)`; thứ tự lỗi: CLB không tồn tại / đã xóa → `CLUB_NOT_FOUND`,
bị khóa → `CLUB_SUSPENDED`, không phải thành viên → `NOT_CLUB_MEMBER`, thiếu quyền → `CLUB_PERMISSION_DENIED`.
Người nhận thông báo theo vai trò chọn bằng `ClubRole.rolesWith(quyền)`.

| Quyền | Thấp nhất | Dùng ở |
|---|---|---|
| `CLUB_VIEW` | MEMBER | danh sách thành viên, danh sách sự kiện, bài đăng, lịch tập, thống kê CLB |
| `MEMBER_INVITE` | MEMBER | mời bạn bè (API 23) |
| `EVENT_PARTICIPATE` | MEMBER | tham gia / rời sự kiện, xem buổi chạy của tôi (API 34, 35, 37) |
| `ACTIVITY_SHARE` | MEMBER | chia sẻ buổi chạy lên CLB |
| `JOIN_REQUEST_REVIEW` | COLLABORATOR | xem, duyệt, từ chối yêu cầu tham gia (API 20, 21); nhận `JOIN_REQUEST_SUBMITTED` |
| `INVITATION_MANAGE` | COLLABORATOR | xem lời mời của CLB (API 25), thu hồi lời mời của người khác (API 27) |
| `MEMBER_REMOVE` | COLLABORATOR | xóa thành viên (API 17), kèm điều kiện cao cấp hơn hẳn người bị xóa |
| `EVENT_CREATE` | COLLABORATOR | tạo sự kiện (API 28), chữ ký `EVENT_COVER` |
| `EVENT_MANAGE_OWN` | COLLABORATOR | với sự kiện do mình tạo: xem ở mọi trạng thái, sửa khi chờ duyệt, tạm dừng / tiếp tục, hủy |
| `CONTENT_MANAGE` | COLLABORATOR | viết/sửa/xóa/ghim mọi bài đăng, CRUD lịch tập, xem lịch đã tắt, xóa buổi chạy người khác chia sẻ, chữ ký `POST_IMAGE` |
| `RUN_REVIEW` | COLLABORATOR | API 57–59; nhận `EVENT_RUN_FLAGGED` |
| `CLUB_UPDATE` | LEADER | sửa CLB (API 12), chữ ký `CLUB_AVATAR` |
| `CLUB_DELETE` | LEADER | xóa CLB (API 13) |
| `MEMBER_CHANGE_ROLE` | LEADER | cấp / thu hồi Collaborator (API 18) |
| `LEADERSHIP_TRANSFER` | LEADER | chuyển Leader (API 19) |
| `EVENT_PUBLISH_DIRECTLY` | LEADER | tạo sự kiện là đăng ngay, không chờ duyệt |
| `EVENT_REVIEW` | LEADER | duyệt / từ chối sự kiện (API 32); nhận thông báo khi Collaborator gửi sự kiện |
| `EVENT_MANAGE_ANY` | LEADER | xem mọi sự kiện; sửa, tạm dừng / tiếp tục, hủy mọi sự kiện. Collaborator hủy sự kiện thì người có quyền này được báo thêm |
| `EVENT_FINISH` | LEADER | kết thúc sớm sự kiện đang diễn ra |

Không phải quyền, kiểm tra riêng:
- **Chỉ cần là thành viên** (`requireMember`): rời CLB, thu hồi lời mời do chính mình gửi, xóa buổi chạy do mình chia sẻ.
- **Xem công khai**: chi tiết sự kiện, bảng xếp hạng sự kiện, bảng tin và bảng xếp hạng buổi chạy của CLB công khai
  xem được cả khi không là thành viên (chỉ sự kiện đã đăng / đã hủy); CLB riêng tư trả `NOT_CLUB_MEMBER`.
- **Theo vai trò hiện tại**: Collaborator bị hạ xuống Member mất quyền với sự kiện mình đã tạo.
- **Bất biến cấu trúc**: Leader không được rời CLB (`LEADER_CANNOT_LEAVE`); đổi vai trò không đặt được `LEADER`; không
  nhắm vào chính mình (`CANNOT_TARGET_SELF`); xóa thành viên phải cao cấp hơn hẳn (Collaborator không xóa được
  Collaborator khác); Leader xóa tài khoản thì chọn người kế nhiệm.
- **Admin hệ thống** (`/api/v1/admin/**`): duyệt yêu cầu tạo CLB; xem / tạm khóa / mở khóa / xóa mọi CLB; xem / hủy mọi
  sự kiện; thống kê hệ thống.

Quy tắc xem sự kiện có hai bản phải luôn khớp: `ClubPermissionService.canViewEvent` (một sự kiện) và
`ClubEventSpecifications.visibleTo` (danh sách, trong SQL); sửa một bản thì sửa cả bản kia.

## API

| # | Method | Đường dẫn | Quyền | Mô tả |
|---|---|---|---|---|
| 1 | POST | `/api/v1/clubs/requests` | Đăng nhập | Gửi yêu cầu tạo CLB |
| 2 | GET | `/api/v1/clubs/requests/me` | Đăng nhập | Yêu cầu của tôi |
| 3 | DELETE | `/api/v1/clubs/requests/{requestId}` | Người gửi | Hủy yêu cầu đang chờ |
| 4 | POST | `/api/v1/clubs/uploads/signature` | Theo purpose | Chữ ký upload ảnh: `{purpose: CLUB_REQUEST_AVATAR \| CLUB_AVATAR \| EVENT_COVER \| POST_IMAGE, clubId}` (CLUB_AVATAR: LEADER; EVENT_COVER, POST_IMAGE: COLLABORATOR) |
| 5 | GET | `/api/v1/admin/clubs/requests` | ADMIN | Danh sách yêu cầu (mặc định PENDING) |
| 6 | GET | `/api/v1/admin/clubs/requests/{requestId}` | ADMIN | Chi tiết yêu cầu |
| 7 | PATCH | `/api/v1/admin/clubs/requests/{requestId}` | ADMIN | `{action: APPROVE}`: tạo CLB, người gửi thành Leader; `{action: REJECT, reason}`: từ chối kèm lý do |
| 8 | GET | `/api/v1/clubs/search` | Đăng nhập | Tìm CLB (keyword theo tên và mã CLB) |
| 9 | GET | `/api/v1/clubs/me` | Đăng nhập | CLB của tôi |
| 10 | GET | `/api/v1/clubs/{clubId}` | Đăng nhập | Chi tiết CLB (thông tin công khai) |
| 11 | GET | `/api/v1/clubs/users/{userId}/stats` | Đăng nhập | Số CLB tham gia / làm Leader |
| 12 | PATCH | `/api/v1/clubs/{clubId}` | LEADER | Sửa CLB |
| 13 | DELETE | `/api/v1/clubs/{clubId}` | LEADER | Xóa CLB (nhập lại tên để xác nhận) |
| 14 | POST | `/api/v1/clubs/{clubId}/join` | Đăng nhập | Tham gia / gửi yêu cầu tham gia |
| 15 | POST | `/api/v1/clubs/{clubId}/leave` | MEMBER | Rời CLB |
| 16 | GET | `/api/v1/clubs/{clubId}/members` | MEMBER | Danh sách thành viên |
| 17 | DELETE | `/api/v1/clubs/{clubId}/members/{userId}` | COLLABORATOR | Xóa thành viên |
| 18 | PATCH | `/api/v1/clubs/{clubId}/members/{userId}/role` | LEADER | Đổi vai trò (COLLABORATOR/MEMBER) |
| 19 | POST | `/api/v1/clubs/{clubId}/transfer-leadership` | LEADER | Chuyển quyền Leader |
| 20 | GET | `/api/v1/clubs/{clubId}/join-requests` | COLLABORATOR | Yêu cầu tham gia |
| 21 | PATCH | `/api/v1/clubs/{clubId}/join-requests/{requestId}` | COLLABORATOR | `{action: APPROVE \| REJECT}` duyệt / từ chối yêu cầu tham gia |
| 22 | DELETE | `/api/v1/clubs/{clubId}/join-requests/me` | Đăng nhập | Hủy yêu cầu tham gia của tôi |
| 23 | POST | `/api/v1/clubs/{clubId}/invitations` | MEMBER | Mời bạn bè |
| 24 | GET | `/api/v1/clubs/invitations/received` | Đăng nhập | Lời mời tôi nhận |
| 25 | GET | `/api/v1/clubs/{clubId}/invitations` | COLLABORATOR | Lời mời của CLB |
| 26 | PATCH | `/api/v1/clubs/invitations/{invitationId}` | Người được mời | `{action: ACCEPT \| DECLINE}` chấp nhận / từ chối lời mời |
| 27 | DELETE | `/api/v1/clubs/{clubId}/invitations/{invitationId}` | Người mời / COLLABORATOR | Thu hồi lời mời |
| 28 | POST | `/api/v1/clubs/{clubId}/events` | COLLABORATOR | Tạo sự kiện |
| 29 | GET | `/api/v1/clubs/{clubId}/events` | MEMBER | Danh sách sự kiện |
| 30 | GET | `/api/v1/clubs/{clubId}/events/{eventId}` | MEMBER (CLB công khai: mọi người) | Chi tiết sự kiện |
| 31 | PUT | `/api/v1/clubs/{clubId}/events/{eventId}` | Người tạo / LEADER | Sửa sự kiện chờ duyệt |
| 32 | PATCH | `/api/v1/clubs/{clubId}/events/{eventId}/approval` | LEADER | `{action: APPROVE}` duyệt; `{action: REJECT, reason}` từ chối sự kiện |
| 33 | POST | `/api/v1/clubs/{clubId}/events/{eventId}/cancel` | LEADER / người tạo (COLLABORATOR) | Hủy sự kiện |
| 34 | POST | `/api/v1/clubs/{clubId}/events/{eventId}/join` | MEMBER | Tham gia sự kiện |
| 35 | DELETE | `/api/v1/clubs/{clubId}/events/{eventId}/join` | MEMBER | Rời sự kiện (trước khi bắt đầu) |
| 36 | GET | `/api/v1/clubs/{clubId}/events/{eventId}/leaderboard` | MEMBER (CLB công khai: mọi người) | Bảng xếp hạng |
| 37 | GET | `/api/v1/clubs/{clubId}/events/{eventId}/leaderboard/me/runs` | MEMBER | Buổi chạy của tôi đã được tính |
| 38 | GET | `/api/v1/clubs/events/me` | Đăng nhập | Sự kiện tôi tham gia kèm thứ hạng |
| 39 | GET | `/api/v1/clubs/events/highlights` | Đăng nhập | Sự kiện nổi bật (trang chủ) |
| 40 | GET | `/api/v1/clubs/{clubId}/posts` | MEMBER | Bài đăng (ghim trước, rồi mới nhất) |
| 41 | POST | `/api/v1/clubs/{clubId}/posts` | COLLABORATOR | Viết bài (ghim tối đa 3, `notifyMembers`) |
| 42 | PUT | `/api/v1/clubs/{clubId}/posts/{postId}` | COLLABORATOR | Sửa bài |
| 43 | DELETE | `/api/v1/clubs/{clubId}/posts/{postId}` | COLLABORATOR | Xóa bài |
| 44 | GET | `/api/v1/clubs/{clubId}/schedules` | MEMBER | Lịch tập kèm lần diễn ra kế tiếp |
| 45 | POST | `/api/v1/clubs/{clubId}/schedules` | COLLABORATOR | Tạo lịch tập (tối đa 20) |
| 46 | PUT | `/api/v1/clubs/{clubId}/schedules/{scheduleId}` | COLLABORATOR | Sửa lịch tập |
| 47 | DELETE | `/api/v1/clubs/{clubId}/schedules/{scheduleId}` | COLLABORATOR | Xóa lịch tập |
| 48 | GET | `/api/v1/clubs/{clubId}/statistics` | MEMBER | Thống kê CLB |
| 49 | GET | `/api/v1/clubs/suggestions` | Đăng nhập | Gợi ý CLB |
| 50 | GET | `/api/v1/admin/clubs` | ADMIN | Danh sách CLB |
| 51 | GET | `/api/v1/admin/clubs/{clubId}` | ADMIN | Chi tiết CLB (cả CLB đã xóa) |
| 52 | PATCH | `/api/v1/admin/clubs/{clubId}/status` | ADMIN | `{action: SUSPEND, reason}` tạm khóa; `{action: REACTIVATE}` mở khóa CLB |
| 53 | DELETE | `/api/v1/admin/clubs/{clubId}` | ADMIN | Xóa CLB |
| 54 | GET | `/api/v1/admin/clubs/statistics` | ADMIN | Thống kê toàn hệ thống |
| 55 | GET | `/api/v1/admin/clubs/events` | ADMIN | Danh sách sự kiện mọi CLB |
| 56 | POST | `/api/v1/admin/clubs/events/{eventId}/cancel` | ADMIN | Hủy sự kiện |
| 57 | GET | `/api/v1/clubs/{clubId}/events/{eventId}/flagged-runs` | COLLABORATOR | Buổi chạy bị gắn cờ nghi gian lận (hoặc đã xem xét) trong sự kiện |
| 58 | PATCH | `/api/v1/clubs/{clubId}/events/{eventId}/runs/{runId}/review` | COLLABORATOR | `{decision: ACCEPT \| DISQUALIFY, note}` trong phạm vi sự kiện |
| 59 | GET | `/api/v1/clubs/{clubId}/events/{eventId}/runs/{runId}/track` | COLLABORATOR | Đường chạy (GeoJSON) và các khoảng nghi ngờ, lấy từ Running qua API nội bộ |
| 60 | POST | `/api/v1/clubs/{clubId}/events/{eventId}/finish` | LEADER | Kết thúc sớm sự kiện đang diễn ra |
| 61 | POST | `/api/v1/clubs/{clubId}/events/{eventId}/pause` | LEADER / người tạo (COLLABORATOR) | Tạm dừng sự kiện |
| 62 | POST | `/api/v1/clubs/{clubId}/events/{eventId}/resume` | LEADER / người tạo (COLLABORATOR) | Tiếp tục sự kiện đã tạm dừng |

## Quy tắc chính

- **Tham gia**: CLB công khai vào ngay; CLB riêng tư gửi yêu cầu cho Collaborator trở lên duyệt, hoặc được mời
  (đồng ý là vào luôn). Cả hai loại đều hiện trong tìm kiếm; người ngoài chỉ thấy thông tin công khai.
- **Bộ đếm `member_count`** chỉ đổi bằng câu `UPDATE ... SET member_count = member_count + 1 WHERE member_count < max`
  cùng transaction với việc thêm/xóa dòng thành viên, nên hai người vào cùng lúc không vượt giới hạn.
- **Rời / bị xóa** thì xóa hẳn dòng `club_members` để vào lại được. **Xóa CLB** là xóa mềm, giữ dòng thành viên.
- **Chuyển Leader**: hạ Leader cũ và flush trước khi nâng người mới (unique index một Leader mỗi CLB).
- **Mã CLB** `CLB0001`… sinh từ sequence `club_code_seq`; từ 10000 trở đi dài thêm (`CLB10000`).
- Giới hạn trong `app.club.*` (application.yaml): 3 yêu cầu chờ/người, Leader tối đa 5 CLB, tham gia tối đa 50 CLB,
  500 thành viên/CLB, lời mời hết hạn sau 7 ngày (job mỗi giờ chuyển sang `EXPIRED`), 200 lời mời chờ/CLB.

## Sự kiện và bảng xếp hạng

- `DISTANCE_CHALLENGE`: chạy nhiều km nhất, xếp theo tổng quãng đường giảm dần.
  `FASTEST_TIME`: chạy `targetDistanceMeters` nhanh nhất, xếp theo thời gian tốt nhất tăng dần.
- Buổi chạy được tính khi người chạy đã tham gia, buổi chạy **nằm trọn** trong `startAt..endAt` và bắt đầu **sau** lúc bấm
  tham gia. Mỗi `runId` chỉ cộng một lần cho mỗi sự kiện (`club_event_runs`, `INSERT ... ON CONFLICT DO NOTHING`);
  một buổi chạy được cộng cho mọi sự kiện cùng thỏa điều kiện. Tốc độ trung bình > 30 km/h bị bỏ qua.
- **Giới hạn của `FASTEST_TIME`**: Running chỉ gửi tổng quãng đường và tổng thời gian, nên thời gian được **ước tính theo nhịp
  trung bình**: `ceil(durationSeconds × target / distanceMeters)`, chỉ với buổi chạy đủ quãng đường mục tiêu
  (5,2 km trong 26 phút, mục tiêu 5 km → 1500 s). Khi có thời gian từng km chỉ cần sửa `EventProgressServiceImpl.estimateSeconds`.
- Cùng thành tích thì cùng hạng (`RANK()`), ai đạt trước đứng trên; chưa có thành tích nằm cuối với `rank = null`.
- **Chống gian lận (chỉ gắn cờ)**: `club_event_runs` lưu `integrity_status` từ `run.completed` / `run.integrity-flagged`
  / `run.integrity-reviewed`. Buổi `SUSPECTED` **vẫn** được tính và xếp hạng; bảng xếp hạng thêm `flagged` và
  `flagReasons` cho người có buổi đang bị gắn cờ (chưa được leader xem xét). Admin kết luận `CONFIRMED_CHEAT` thì buổi bị
  loại khỏi **mọi** bảng xếp hạng và tiến độ người đó được tính lại; `CLEARED` bỏ cờ. Leader/Collaborator (API 57–59):
  `ACCEPT` bỏ cờ trong sự kiện đó; `DISQUALIFY` chỉ loại khỏi sự kiện đó (không đổi trạng thái toàn hệ thống), tính
  lại tiến độ và báo người chạy kèm lý do. Đường chạy chỉ Leader/Collaborator xem được, Club kiểm tra quyền rồi gọi
  `GET /internal/runs/{runId}/integrity` của Running (`RUNNING_SERVICE_URL`).
  `EventRunResponse` (API 37) thêm `integrityStatus`, `flagged`, `counted`.
- Sự kiện chờ duyệt mà tới giờ bắt đầu thì thành `EXPIRED` (job 5 phút một lần). Rời CLB thì rút khỏi sự kiện chưa bắt đầu;
  xóa CLB thì hủy sự kiện đang mở (`CLUB_DELETED`); xóa tài khoản thì rút khỏi sự kiện chưa kết thúc.

## Bài đăng, lịch tập, thống kê, gợi ý

- **Bài đăng**: Collaborator trở lên sửa/xóa được mọi bài (người quản lý cần gỡ được nội dung không phù hợp). Ghim tối đa
  `max-pinned-posts` (3). `notifyMembers = true` khi tạo thì mọi thành viên trừ người viết nhận `NEW_POST`.
- **Lịch tập**: `dayOfWeek` theo ISO-8601 (1 = Thứ Hai ... 7 = Chủ Nhật), `startTime` dạng `HH:mm` giờ Việt Nam.
  `nextOccurrenceAt`: cùng ngày mà đã tới giờ thì là tuần sau (`ScheduleUtils.nextOccurrence`).
- **Thống kê** (API 48): vai trò, thành viên mới 6 tháng (chỉ người còn trong CLB), sự kiện theo giai đoạn,
  tỉ lệ thành viên hiện tại từng tham gia sự kiện đã đăng, tổng quãng đường, top 5 người chạy 30 ngày. Mỗi số liệu một
  câu SQL gộp (`ClubStatisticsRepository`).
- **Gợi ý** (API 49): `score = bạn bè là thành viên × 10 + sự kiện trong 30 ngày × 3 + bài đăng trong 30 ngày × 1`
  (trọng số ở `app.club.suggestion`), một câu CTE cho mọi ứng viên; không gợi ý CLB đã tham gia hoặc đang chờ duyệt.
  Chưa đủ thì bổ sung CLB công khai đông người nhất (`POPULAR`). Danh sách bạn bè hỏi Social ngoài transaction; Social lỗi
  thì vẫn có gợi ý `ACTIVE` / `POPULAR`.
- **Admin**: tạm khóa thì mọi thao tác trong CLB trả `5002 CLUB_SUSPENDED` (kiểm ở `ClubPermissionService.requireActiveClub`).
  Xóa CLB và hủy sự kiện dùng chung `ClubLifecycle` với Leader (API 13, 33).

## Thông báo (Club → Social)

Club phát `club.notification-requested` (`ClubEventPublisher.notify`), người nhận là chính người làm thì bị bỏ, quá 500 người
chia nhiều message. Social tạo thông báo loại `CLUB_<type>`, tự thêm `clubName` và `actorName`; loại Social chưa biết thì bỏ qua.

| `type` | Người nhận | `params` | `referenceType` |
|---|---|---|---|
| `JOIN_REQUEST_SUBMITTED` | Collaborator trở lên | — | `CLUB` |
| `JOIN_REQUEST_APPROVED`, `JOIN_REQUEST_REJECTED` | Người gửi yêu cầu | — | `CLUB` |
| `ROLE_CHANGED` | Người được đổi | `role` (Social dịch sang chữ) | `CLUB` |
| `MEMBER_REMOVED` | Người bị xóa | — | `CLUB` |
| `LEADERSHIP_TRANSFERRED` | Mọi thành viên | `newLeaderName` | `CLUB` |
| `CLUB_DELETED` | Mọi thành viên (trừ người xóa) | `reason` | `CLUB` |
| `EVENT_APPROVED` | Người tạo sự kiện | `eventName` | `CLUB_EVENT` |
| `EVENT_REJECTED` | Người tạo sự kiện | `eventName`, `reason` | `CLUB_EVENT` |
| `EVENT_CANCELLED` | Người tham gia (+ Leader khi admin hủy) | `eventName`, `reason` | `CLUB_EVENT` |
| `NEW_POST` | Mọi thành viên trừ người viết | `postTitle` | `CLUB_POST` |
| `CLUB_SUSPENDED` | Mọi thành viên | `reason` | `CLUB` |
| `CLUB_REACTIVATED` | Mọi thành viên | — | `CLUB` |
| `EVENT_RUN_FLAGGED` | Leader, Collaborator | `eventName`, `runnerName`, `reasons` (mã lý do, Social dịch) | `CLUB_EVENT` |
| `EVENT_RUN_DISQUALIFIED` | Người chạy | `eventName`, `reason` | `CLUB_EVENT` |

## Chạy thử

1. `docker compose up -d --build` (club-service chờ social-service healthy). Gọi thử bằng Swagger:
   đăng nhập admin và A, B, C, D; A gửi yêu cầu, admin duyệt; B tham gia; A mời D; sự kiện; bài đăng; admin.
2. Xem thông báo bên Social: `GET /api/v1/notifications` của người nhận.

### Thử `run.completed` khi chưa có Running Service

Kafka UI (http://localhost:8090) → topic `run.completed` → Produce Message, key = userId:

```json
{
  "eventId": "run-evt-0001",
  "eventType": "run.completed",
  "version": 1,
  "payload": {
    "runId": "7b1d0c1e-5a2f-4c3e-9f00-000000000001",
    "userId": "<userId đã tham gia sự kiện>",
    "distanceMeters": 5200,
    "durationSeconds": 1560,
    "startedAt": "2026-11-11T22:00:00Z",
    "endedAt": "2026-11-11T22:26:00Z"
  }
}
```

Gửi lại cùng `eventId` (hoặc `eventId` khác nhưng cùng `runId`) không cộng thêm.

## Mã lỗi mới

| Mã | HTTP | Ý nghĩa |
|---|---|---|
| 5048 | 404 | Buổi chạy không được tính trong sự kiện này |
| 5049 | 503 | Chưa lấy được đường chạy từ Running Service |

## Kafka

| Hướng | Topic | Ghi chú |
|---|---|---|
| Nghe | `auth.user-registered`, `auth.account-status-changed`, `user.profile-updated` | Bản sao `club_users` |
| Nghe | `run.completed` | Cộng buổi chạy vào bảng xếp hạng các sự kiện đang tham gia (kể cả buổi `SUSPECTED`, lưu cờ) |
| Nghe | `run.integrity-flagged` | Gắn cờ buổi đã tính (CLEAN → SUSPECTED), báo Leader/Collaborator một lần |
| Nghe | `run.integrity-reviewed` | CONFIRMED_CHEAT loại khỏi mọi bảng xếp hạng + tính lại tiến độ; CLEARED bỏ cờ |
| Nghe | `auth.user-deleted` | Giao Leader cho Collaborator vào sớm nhất (không có thì Member); không còn ai thì xóa CLB |
| Phát | `club.request-submitted`, `club.request-reviewed` | Key = requestId; Social báo admin / người gửi |
| Phát | `club.member-invited` | Social báo người được mời |
| Phát | `club.event-submitted`, `club.event-published` | Social báo Leader duyệt / báo thành viên sự kiện mới |
| Phát | `club.notification-requested` | Thông báo chưa có topic riêng (bảng ở mục Thông báo); Social tạo thông báo `CLUB_<type>` |

Quan hệ bạn bè hỏi Social qua `GET /internal/social/friendships/check` (ngoài transaction); Social lỗi thì mời bạn
trả `5025 SOCIAL_SERVICE_UNAVAILABLE`. Gợi ý CLB dùng `GET /internal/social/users/{userId}/friend-ids` (lỗi thì coi như chưa có bạn).
