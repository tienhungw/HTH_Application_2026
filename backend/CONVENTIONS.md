# Quy ước cấu trúc backend

Áp dụng cho mọi service Java (`auth`, `user`, `social`, `club`, `device`, `running`, `api-gateway`) và `common-lib`.
Mục đích: tìm được lớp theo chức năng, ít file và ít API hơn, **không đổi hành vi nghiệp vụ** khi sắp xếp lại.
`route-service` (Python) không theo file này.

Hiện trạng (sau đợt tái cấu trúc): `auth`, `user`, `device`,
`social`, `club`, `running` đã theo quy ước này. `api-gateway` chỉ có vài lớp, giữ nguyên.

## a. Thư mục chuẩn của một service

Gói gốc `DoAn2026.<TenService>`. Thư mục nào không có lớp thì không tạo.

| Thư mục | Chứa gì | Không chứa |
|---|---|---|
| `Controller` | REST controller và STOMP controller. Chỉ nhận request, gọi Service, trả `ApiResponse` | Logic nghiệp vụ |
| `Service` | Interface nghiệp vụ `XService`. Lớp cài đặt `XServiceImpl` và lớp phụ trợ package-private nằm ở `Service/Impl` | HTTP client, job, listener |
| `Client` | Gọi service khác và bên thứ ba: User/Social/Running client, Cloudinary, Expo push, SMS, Mosquitto dynsec | |
| `Event` | Kafka listener và publisher (chuyển từ `Service/Event`) | |
| `Job` | Lớp `@Scheduled` | |
| `Entity` | JPA entity | |
| `Repository` | Spring Data repository và `Specification` | |
| `Dto/Request`, `Dto/Response` | Chỉ DTO của HTTP và WebSocket | Bản tin MQTT, lệnh nội bộ giữa các lớp |
| `Mapper` | Chuyển Entity ↔ DTO (các `*Mapper` đang ở `Utils` chuyển về đây) | |
| `Utils` | Hàm static thuần, không phụ thuộc Spring | Mapper, bean |
| `Enums` | Enum | |
| `Validator` | Annotation và validator Bean Validation | |
| `Configuration` | `@Configuration`, `@ConfigurationProperties`, cấu hình WebSocket, Kafka | |
| `Exception` | `ErrorCode` của service và exception riêng | |

**Ngoại lệ có chủ đích — device-service, gói `Mqtt`:** mọi thứ của kênh MQTT với thiết bị nằm chung một gói thay vì rải
theo bảng trên: bản tin firmware gửi lên (`MqttTelemetryMessage`, `MqttStatusMessage`), lệnh Mosquitto dynamic security
(`DynsecCommand`, `DynsecRequest`, `DynsecResponse`), cấu hình kết nối (`MqttConfig`), listener nhận bản tin
(`MqttInboundListener`) và lớp cấp/thu hồi tài khoản MQTT (`MqttProvisioningService`). Lý do: đây không phải DTO HTTP và
gắn chặt với hợp đồng firmware; để chung một chỗ thì đổi hợp đồng chỉ cần xem một gói.

Lớp dùng chung cho từ hai service trở lên thì đặt ở `common-lib`, cùng tên thư mục:

| Gói common-lib | Nội dung |
|---|---|
| `Common.Event` | `EventEnvelope`, `EventPublisher`, payload Kafka; `ProcessedEvent` + `ProcessedEventRepository` + `IdempotentEventHandler` (chống xử lý trùng; `CommonEventAutoConfiguration` cho JPA quét gói này) |
| `Common.Media` | `CloudinaryClient` (ký upload, kiểm tra tệp, xóa tệp), `CloudinaryProperties` (khóa kết nối) |
| `Common.Dto` | `ApiResponse`, trang, `UploadSignatureResponse` (chỉ trường mọi chữ ký đều trả; trường riêng ở lớp con của service: `MediaUploadSignatureResponse` của social, `AvatarUploadSignatureResponse` của user), `MonthlyCountResponse`, `ReasonRequest`, `UserSummaryResponse` (social, club) |
| `Common.Utils` | `TextUtils`, `ReasonRules` (lý do bắt buộc khi nằm chung request với action), `TransactionUtils`, … |
| `Common.Validator` | `MediaPair` (cặp publicId + url của ảnh Cloudinary), `StrongPassword`, `VietnamPhone`, … |
| `Common.Exception`, `Common.Security`, `Common.Constants`, `Common.Enums` | Như tên (`Common.Security.JwtAccessTokenVerifier` dùng cả ở api-gateway) |

### Ranh giới của common-lib

**common-lib chỉ chứa hạ tầng dùng chung (bảo mật, Kafka, Cloudinary, xử lý lỗi, tiện ích thuần). DTO, enum, validator
mang nghĩa nghiệp vụ của một service thì ở lại service đó, kể cả khi hai service có lớp trùng tên hoặc cùng hình dạng.
Không gộp hai lớp nếu sau gộp phải thêm cờ, trường tùy chọn hay kiểu chung kém rõ nghĩa.**

- Lớp ở common-lib không có trường, cờ hay ví dụ (`@Schema(example)`, chú thích) chỉ đúng với một service. Cần thêm
  thì: trường riêng → lớp con ở service (`UploadSignatureResponse` + `MediaUploadSignatureResponse`); luật riêng →
  validator riêng ở service, dùng kèm validator chung (`MediaPair` + `AvatarChangePair` của club).
- Đã quyết định **giữ riêng, không gộp** (đừng đề xuất gộp lại):

  | Lớp | Ở đâu | Lý do giữ riêng |
  |---|---|---|
  | `RespondAction`, `RespondRequest`, `UploadPurpose`, `UploadSignatureRequest` | social và club, mỗi nơi một bản | Enum/DTO nghiệp vụ, không phải hạ tầng; trùng tên hoặc giống nhau (`RespondAction`) vẫn để mỗi service tự đổi được. `UploadPurpose` và trường của `UploadSignatureRequest` khác nhau hẳn |
  | `ApprovalRequest`, `ClubStatusRequest` | club | Cùng hình dạng `{action, reason}` nhưng khác tập hành động (`APPROVE/REJECT` và `SUSPEND/REACTIVATE`) |
  | `UnreadCountResponse`, `UnreadNotificationCountResponse`, `MarkAllReadResponse` | social | Tên trường JSON khác nhau (`conversationsWithUnread` + `totalUnreadMessages`, `unreadCount`, `updatedCount`) |
  | `UserSummaryResponse` | user-service (bản riêng) | Có thêm `accountStatus` cho API nội bộ; bản ở common-lib dùng cho social, club |
  | Toàn bộ request DTO của auth-service | auth | Mỗi API một request, kiểm tra riêng |
  | DTO admin và DTO người dùng; controller admin và controller người dùng | mọi service | Khác trường lộ ra và khác cách kiểm quyền (`/admin/**` do gateway) |

- Đã ở common-lib và đúng chỗ (hạ tầng): `ProcessedEvent`, `ProcessedEventRepository`, `IdempotentEventHandler`,
  `CloudinaryClient`, `CloudinaryProperties`, `TextUtils`, `MonthlyCountResponse`, `UserNotYetCopiedException`,
  `UserSummaryResponse`.
- Gọi `CloudinaryClient` xóa một ảnh dùng `deleteImageAfterCommit(publicId)` (bỏ qua null), không dùng
  `deleteImagesAfterCommit(List.of(x))`: `List.of(null)` ném `NullPointerException`, trong listener Kafka thì event bị thử
  lại rồi vào `.DLT`.

## b. Quy tắc gộp

Dự án **giữ mẫu `XService` (interface) + `XServiceImpl`**. Mục tiêu là ít cặp hơn, bằng cách gộp các service cùng chức
năng, không phải bỏ interface.

1. Mỗi **nhóm chức năng** có đúng một cặp `XService` + `XServiceImpl`. Không tạo interface riêng cho từng màn hình hay
   từng vai trò (người dùng / admin / nội bộ) của cùng một thực thể.
2. `AdminXService`, `MyXService`, `InternalXService` và `XService` cùng thực thể → **gộp thành một cặp `XService` +
   `XServiceImpl`**. Controller admin / nội bộ vẫn tách (đường dẫn `/admin/**` do gateway kiểm quyền, `/internal/**` do
   token nội bộ) và cùng gọi interface đó.
3. Giới hạn: một `XServiceImpl` không quá ~500 dòng. Nếu gộp vượt mức thì chia theo **ghi / đọc** (`XService` +
   `XQueryService`), không chia theo vai trò.
4. Lớp không phải nghiệp vụ (client HTTP, job, listener, publisher, mapper) **không cần interface**, trừ khi có ≥ 2 cài
   đặt (ví dụ `PushSender`, `SmsSender`).
5. Lớp phụ trợ chỉ một service dùng (`*Loader`, `*Writer`, `*Assembler`, `*Support`…) → gộp vào `XServiceImpl` nếu nhỏ,
   hoặc để package-private trong `Service/Impl`. Không tạo interface cho chúng.

Ví dụ đã làm: `ClubEventService` (ghi) + `ClubEventQueryService` (đọc) theo mục 3; luật dùng chung cho cả hai phần đặt ở
lớp package-private (`EventVisibility`, `ClubEventViewAssembler`). Hai method trùng tên khi gộp (người dùng / admin) thì
đổi tên phía admin: `searchForAdmin`, `getForAdmin`, `deleteByAdmin`…

Ví dụ running-service (Prompt 8): `RunIntegrityService` + `RunIntegrityServiceImpl` là cặp nghiệp vụ duy nhất của phần
chống gian lận (tra cứu admin, đường chạy cho CLB, duyệt, nhận điểm GPS); phần phát hiện là bean package-private
`RunIntegrityMonitor` trong `Service/Impl` (kèm `IntegrityRules`, `IntegrityState`), chỉ `RunIntegrityServiceImpl` gọi,
không có interface (mục 5). Nhóm đọc của người dùng, admin và nội bộ gộp vào một cặp `RunQueryService` (mục 2).

Quy tắc khác:

- Controller ≤ 2 endpoint → gộp vào controller cùng tài nguyên.
- Các controller cùng gọi một `XService` (sau khi gộp service) → một controller, mapping lớp là tiền tố chung, đường dẫn
  đầy đủ ở từng method để URL không đổi. Nhóm Swagger giữ bằng `@Tag` ở từng method (springdoc cộng dồn `@Tag` của lớp
  và method, nên lớp không đặt `@Tag`). Ví dụ club: `ClubMemberController` (thành viên + yêu cầu tham gia),
  `ClubContentController` (bài đăng + lịch tập).
- DTO cùng hình dạng (ví dụ chỉ có `reason`, chỉ có `count`) → dùng chung một lớp.
- **Không** gộp chỉ để giảm số file nếu làm lớp vượt giới hạn ở mục 3 hoặc trộn hai trách nhiệm.

## c. Quy tắc API

- Cặp hành động đối nhau (khóa/mở khóa, theo dõi/bỏ theo dõi…) gộp thành một endpoint có tham số quyết định:
  `PATCH .../status` hoặc `PATCH .../{id}` với body `{action, reason?}`. Enum action đặt ở `Enums` (`ApprovalAction`,
  `RespondAction`, `ClubStatusAction`, `DeviceStatusAction`…); DTO action dùng chung trong service khi cùng hình dạng
  (`ApprovalRequest`, `RespondRequest`). Lý do bắt buộc với một action (từ chối, tạm khóa, vô hiệu hóa) kiểm tra bằng
  `ReasonRules.require` (cùng luật 5–500 ký tự như `ReasonRequest`, lỗi ở trường `reason`). Hai action trả kiểu khác nhau
  thì method controller trả `ApiResponse<?>`; JSON của từng action giữ như trước.
- Danh sách "đã gửi" / "đã nhận" gộp thành một endpoint với `?direction=SENT|RECEIVED` (mặc định `RECEIVED`).
- Mọi endpoint xin chữ ký upload trong một service gộp thành một: `POST .../uploads/signature` với `{purpose, …}`;
  controller điều phối theo `purpose` tới đúng service cũ (quyền, thư mục, giới hạn giữ nguyên); trường chỉ bắt buộc với
  một số `purpose` kiểm tra ở controller bằng `FieldValidationException`.
- Đổi đường dẫn thì sửa app và trang admin trong cùng một lần phát hành.

## d. Kiểu ID

Hệ thống chỉ có **hai kiểu ID**. Không dùng
`java.util.UUID`, cột `uuid`, kiểu số nhỏ (`SMALLINT`, `INTEGER`, `Short`, `Integer`) làm ID, hay khóa ghép.

| Kiểu | Java | PostgreSQL | Dùng cho |
|---|---|---|---|
| ID chuỗi | `String` | `VARCHAR(36)` | Thực thể mà ID được dùng ở nhiều service (JWT, Kafka, API nội bộ, WebSocket, MQTT) và bảng bản sao của chúng |
| ID số | `Long` | `BIGINT GENERATED BY DEFAULT AS IDENTITY` | Mọi bảng còn lại: nhật ký, danh mục, bảng liên kết, bảng con chỉ thuộc một service |

- **Sinh ID chuỗi:** entity dùng `@Id @UuidGenerator` (Hibernate, sinh dạng chuẩn chữ thường); mã nguồn tự sinh ID (event
  id, mã tương quan, ID gán trước khi lưu) dùng `Common.Utils.Ids.newId()`. **Không dùng `java.util.UUID` ngoài
  `Common.Utils.Ids`** (kiểm tra: `grep -rnw UUID <service>/src/main` chỉ ra `Ids.java`).
- **ID chuỗi nhận từ bên ngoài:** tham số `@PathVariable` / `@RequestParam` / `@RequestHeader` và trường DTO request gắn
  `@ValidId` (sai định dạng → cùng phản hồi lỗi như khi còn kiểu UUID: đường dẫn/query 400 code 1001, body 400 code 1008).
  Danh sách ID trong body: `List<@ValidId String>` kèm `@JsonDeserialize(contentUsing = ValidId.Deserializer.class)`.
  Giá trị có dạng ID được chuẩn hóa chữ thường (`IdBindingAdvice`, `ValidId.Deserializer`); dữ liệu nội bộ (JWT, Redis) dùng
  `Ids.normalize`. Swagger: trường DTO `@Schema(format = "uuid")`, tham số `@ValidId` tự hiện `format: uuid`.
- **ID số luôn là `Long`:** entity `@GeneratedValue(strategy = GenerationType.IDENTITY)`, không tự gán; cần ID ngay thì lấy
  sau `save` (câu lệnh gốc dùng `RETURNING id`). Tham số đường dẫn `@Positive(message = "{validation.id.positive}") Long`.
  ID số đoán được: mọi API nhận ID số phải lọc theo người gọi / CLB của người gọi (ví dụ `findByIdAndRecipientId`,
  `findByIdAndClubId` sau khi kiểm tra vai trò); ID của người khác trả cùng lỗi như ID không tồn tại.
- **Không khóa ghép:** bảng liên kết có `id BIGINT` tự tăng + `UNIQUE (cột_a, cột_b)`; entity không dùng `@IdClass` /
  `@EmbeddedId`, `equals`/`hashCode` (nếu cần) theo cặp cột chứ không theo `id` (id chỉ có sau khi lưu). Khóa chính trùng
  khóa ngoại (`health_profiles.user_id`, `run_ratings.run_id`, bảng bản sao người dùng) không phải khóa ghép, được giữ.
- So sánh hai ID chuỗi bằng `equals`; thứ tự (cặp `user_low_id` / `user_high_id`) bằng `String.compareTo` (cùng thứ tự với
  kiểu `uuid` cũ), CHECK trong database so sánh với `COLLATE "C"`.
- `processed_events.event_id` giữ `VARCHAR(64)`.

## e. Bất biến khi tái cấu trúc

- Không sửa migration Flyway đã có; cần đổi schema thì thêm migration mới. Đổi kiểu cột có CHECK so sánh hai cột thì
  đổi mọi cột của bảng trong một câu `ALTER TABLE`; khóa ngoại gỡ rồi tạo lại đúng tên và `ON DELETE`.
- Không đổi topic, payload Kafka, mã lỗi, khóa Redis, nội dung i18n. Được thêm key i18n mới (thông báo của API gộp).
- Test hiện có phải đạt sau mỗi thay đổi.
- Script sửa mã nguồn phải giữ nguyên kiểu xuống dòng (CRLF/LF) của từng file.
- Mỗi bước một commit. Di chuyển file bằng `git mv` để giữ lịch sử.
- Không sửa `backend/route-service/**` và `infra/route-data/**`.
