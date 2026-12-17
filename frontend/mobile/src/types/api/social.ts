/**
 * File SINH TỰ ĐỘNG bằng `npm run gen:api` từ social.json. KHÔNG sửa tay.
 */

export interface paths {
    "/api/v1/admin/articles": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách bài báo
         * @description Mọi trạng thái, sửa gần nhất trước. Lọc theo trạng thái, nổi bật, từ khóa.
         */
        get: operations["list_4"];
        put?: never;
        /**
         * Tạo bài báo
         * @description Bài mới ở trạng thái DRAFT, chưa nổi bật. Ảnh bìa upload trước bằng chữ ký.
         */
        post: operations["create_2"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/articles/{id}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Chi tiết bài báo */
        get: operations["detail_3"];
        /**
         * Sửa bài báo
         * @description Ghi đè toàn bộ. Đổi hoặc bỏ ảnh bìa thì ảnh cũ bị xóa trên Cloudinary.
         */
        put: operations["update"];
        post?: never;
        /**
         * Xóa bài báo
         * @description Ảnh bìa bị xóa trên Cloudinary.
         */
        delete: operations["delete_1"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/articles/{id}/featured": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        /**
         * Bật/tắt nổi bật
         * @description Chỉ bài đã đăng. Bật thì bắt buộc featuredOrder (1-100).
         */
        patch: operations["featured"];
        trace?: never;
    };
    "/api/v1/admin/articles/{id}/status": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        /**
         * Đăng / gỡ đăng bài
         * @description status = PUBLISHED: đăng bài; DRAFT: gỡ đăng (đồng thời bỏ nổi bật). Bài đã ở trạng thái đó thì báo lỗi. Thay PATCH .../publish và .../unpublish.
         */
        patch: operations["changeStatus_1"];
        trace?: never;
    };
    "/api/v1/admin/reports": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách phản hồi / báo cáo
         * @description Không lọc trạng thái: PENDING và IN_PROGRESS lên trước, chờ lâu nhất trước. Lọc trạng thái: mới nhất trước. keyword tìm trong tiêu đề.
         */
        get: operations["list_3"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/reports/{id}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Chi tiết phản hồi / báo cáo
         * @description Kèm bản chụp đối tượng bị báo cáo lúc gửi.
         */
        get: operations["detail_2"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/reports/{id}/status": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        /**
         * Đổi trạng thái
         * @description PENDING -> IN_PROGRESS/RESOLVED/REJECTED; IN_PROGRESS -> RESOLVED/REJECTED. RESOLVED, REJECTED bắt buộc ghi chú. Người gửi nhận thông báo.
         */
        patch: operations["changeStatus"];
        trace?: never;
    };
    "/api/v1/admin/reports/statistics": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Thống kê
         * @description Theo trạng thái, theo loại và 12 tháng gần nhất (giờ Việt Nam).
         */
        get: operations["statistics"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/social/uploads/signature": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Chữ ký upload của admin
         * @description purpose = ARTICLE_COVER: ảnh bìa bài báo, thư mục doan2026/articles/{yyyy-MM}; jpg, jpeg, png, webp. Thay POST /admin/articles/cover/signature.
         */
        post: operations["adminSignature"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/articles": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách bài báo
         * @description Mới đăng trước; keyword tìm trong tiêu đề và tóm tắt.
         */
        get: operations["list_2"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/articles/{id}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Chi tiết bài báo
         * @description Bài chưa đăng trả ARTICLE_NOT_FOUND.
         */
        get: operations["detail_1"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/articles/featured": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Bài nổi bật
         * @description Theo thứ tự admin sắp (1 lên đầu), cùng thứ tự thì bài mới đăng trước.
         */
        get: operations["featured_1"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/chats/conversations": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Hộp thư
         * @description Các cuộc trò chuyện đã có tin, mới nhất trước, kèm số tin chưa đọc.
         */
        get: operations["conversations"];
        put?: never;
        /**
         * Mở cuộc trò chuyện
         * @description Chỉ với bạn bè. Đã có thì trả cuộc trò chuyện cũ.
         */
        post: operations["open"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/chats/conversations/{conversationId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Chi tiết cuộc trò chuyện */
        get: operations["conversation"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/chats/conversations/{conversationId}/messages": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Tin nhắn
         * @description Phân trang theo seq: lần đầu bỏ trống beforeSeq để lấy tin mới nhất; trang tiếp theo truyền beforeSeq = nextCursor. items theo thứ tự cũ -> mới.
         */
        get: operations["messages"];
        put?: never;
        /**
         * Gửi tin nhắn
         * @description TEXT, IMAGE, VOICE (upload Cloudinary trước bằng chữ ký) hoặc ROUTE (chia sẻ buổi chạy). 201 khi tạo tin mới; 200 khi gửi lại cùng clientMessageId (trả tin đã có).
         */
        post: operations["send"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/chats/conversations/{conversationId}/read": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Đánh dấu đã xem
         * @description Gửi seq của tin mới nhất đang hiển thị. Mốc không bao giờ lùi; đổi thì người kia nhận ReadReceiptEvent qua /user/queue/read-receipts.
         */
        post: operations["markRead"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/chats/messages/{messageId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        /**
         * Thu hồi tin nhắn
         * @description Chỉ người gửi, trong thời gian cho phép (mặc định 15 phút). Nội dung bị xóa hẳn; cả hai người nhận sự kiện MESSAGE_RECALLED qua /user/queue/messages.
         */
        delete: operations["recall"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/chats/unread-count": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Tổng tin chưa đọc
         * @description Số cuộc trò chuyện còn tin chưa đọc và tổng số tin chưa đọc.
         */
        get: operations["unreadCount_1"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/friends": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách bạn bè
         * @description Sắp theo tên; online = đang mở ứng dụng.
         */
        get: operations["friends"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/friends/{userId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        /**
         * Hủy kết bạn
         * @description Lời mời chạy đang chờ giữa hai người bị hủy. Cuộc trò chuyện vẫn đọc được nhưng không gửi được tin mới.
         */
        delete: operations["unfriend"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/friends/requests": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lời mời kết bạn đã nhận / đã gửi
         * @description direction = RECEIVED (mặc định) hoặc SENT. Mới nhất trước. Thay GET /friends/requests/received và /friends/requests/sent.
         */
        get: operations["requests"];
        put?: never;
        /**
         * Gửi lời mời kết bạn
         * @description 201 khi tạo lời mời mới. Nếu người kia đã mời bạn trước thì tự động thành bạn bè, trả 200 với status = ACCEPTED.
         */
        post: operations["sendRequest"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/friends/requests/{userId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        /**
         * Thu hồi lời mời đã gửi
         * @description userId là người bạn đã gửi lời mời.
         */
        delete: operations["cancel_1"];
        options?: never;
        head?: never;
        /**
         * Chấp nhận / từ chối lời mời kết bạn
         * @description userId là người đã gửi lời mời cho bạn. action = ACCEPT: trả thông tin bạn mới; DECLINE: result rỗng, người gửi không nhận thông báo. Thay POST .../accept và .../decline.
         */
        patch: operations["respond_1"];
        trace?: never;
    };
    "/api/v1/notifications": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách thông báo
         * @description Mới nhất trước. Tiêu đề và nội dung dịch theo Accept-Language.
         */
        get: operations["list_1"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/notifications/{id}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        /** Xóa một thông báo */
        delete: operations["delete"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/notifications/{id}/read": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        /**
         * Đánh dấu một thông báo đã đọc
         * @description Đã đọc rồi thì giữ nguyên.
         */
        patch: operations["markRead_1"];
        trace?: never;
    };
    "/api/v1/notifications/push-tokens": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Đăng ký token push
         * @description Gọi sau khi đăng nhập. Token đã thuộc tài khoản khác thì chuyển sang tài khoản hiện tại.
         */
        post: operations["registerPushToken"];
        /**
         * Hủy token push
         * @description Gọi trước khi đăng xuất. Token không có vẫn trả thành công.
         */
        delete: operations["unregisterPushToken"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/notifications/read-all": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        /** Đánh dấu tất cả đã đọc */
        patch: operations["markAllRead"];
        trace?: never;
    };
    "/api/v1/notifications/unread-count": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Số thông báo chưa đọc */
        get: operations["unreadCount"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/reports": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Gửi phản hồi / báo cáo
         * @description REPORT_MESSAGE chỉ với tin người khác gửi cho mình. Đối tượng được chụp lại lúc gửi để admin vẫn xem được khi tin bị thu hồi. Ảnh minh chứng upload trước bằng chữ ký.
         */
        post: operations["create_1"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/reports/{id}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Chi tiết phản hồi / báo cáo của tôi */
        get: operations["detail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/reports/me": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Phản hồi / báo cáo của tôi
         * @description Mới nhất trước, lọc theo trạng thái (tùy chọn).
         */
        get: operations["mine"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/run-invitations": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lời mời chạy đã nhận / đã gửi
         * @description direction = RECEIVED (mặc định) hoặc SENT; lọc theo trạng thái (tùy chọn), mới nhất trước. Thay GET /run-invitations/received và /run-invitations/sent.
         */
        get: operations["list"];
        put?: never;
        /**
         * Gửi lời mời chạy
         * @description Chỉ mời được bạn bè; mỗi người chỉ một lời mời đang chờ tới cùng một người. Hẹn giờ (tùy chọn) phải sau hiện tại ít nhất 5 phút và trong vòng 7 ngày.
         */
        post: operations["create"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/run-invitations/{id}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        /**
         * Hủy lời mời chạy
         * @description Chỉ người mời, khi lời mời còn đang chờ.
         */
        delete: operations["cancel"];
        options?: never;
        head?: never;
        /**
         * Đồng ý / từ chối lời mời chạy
         * @description Chỉ người được mời. action = ACCEPT: quá hạn thì lời mời chuyển EXPIRED; DECLINE: từ chối. Thay POST .../accept và .../decline.
         */
        patch: operations["respond"];
        trace?: never;
    };
    "/api/v1/social/uploads/signature": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Chữ ký upload của người dùng
         * @description purpose = CHAT_MEDIA: ảnh / tin nhắn thoại trong chat, cần conversationId (phải là thành viên) và kind (IMAGE / VOICE); app upload xong thì gửi tin với mediaPublicId, mediaUrl. Chữ ký CHAT_MEDIA có thêm resourceType (image / video) và maxFileSizeBytes (MediaUploadSignatureResponse). purpose = REPORT_ATTACHMENT: ảnh minh chứng, thư mục riêng của người gửi; jpg, jpeg, png, webp. Thay POST /chats/media/signature và POST /reports/attachments/signature.
         */
        post: operations["userSignature"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/social/users/{userId}/relationship": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Quan hệ với một người
         * @description NONE, FRIEND, REQUEST_SENT, REQUEST_RECEIVED hoặc SELF (xem chính mình), kèm số bạn bè.
         */
        get: operations["relationship"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/social/users/search": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Tìm người dùng theo tên
         * @description Chỉ người đang hoạt động, không gồm chính bạn. Kèm quan hệ của bạn với từng người.
         */
        get: operations["search"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/social/users/suggestions": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Gợi ý kết bạn
         * @description Người dùng đang hoạt động chưa có quan hệ với bạn (chưa là bạn, chưa có lời mời ở cả hai chiều). Nhiều bạn chung xếp trước, rồi theo tên. relationship luôn là NONE.
         */
        get: operations["suggestions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/sos/alerts": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lịch sử SOS
         * @description Mới nhất trước, kèm kết quả gửi từng kênh (số điện thoại đã che).
         */
        get: operations["alerts"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/sos/alerts/{id}/resolve": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Tôi đã an toàn
         * @description Đóng cảnh báo. Liên hệ khẩn cấp đã nhận SMS SOS sẽ nhận SMS báo an toàn; bạn bè nhận thông báo.
         */
        post: operations["resolve"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/internal/social/friendships/check": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Hai người có phải bạn bè không */
        get: operations["checkFriendship"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/internal/social/users/{userId}/friend-ids": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách id bạn bè
         * @description Tối đa app.social.max-friends id.
         */
        get: operations["friendIds"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
}
export type webhooks = Record<string, never>;
export interface components {
    schemas: {
        /** @description Bài báo kèm thông tin quản trị */
        AdminArticleResponse: {
            /** Format: uuid */
            authorId?: string;
            authorName?: string;
            /** @description Markdown nguyên văn, app tự render */
            content?: string;
            coverUrl?: string;
            /** Format: date-time */
            createdAt?: string;
            featured?: boolean;
            /**
             * Format: int32
             * @description Thứ tự trên trang chủ (1 lên đầu); null khi không nổi bật
             */
            featuredOrder?: number;
            /** Format: int64 */
            id?: number;
            /** Format: date-time */
            publishedAt?: string;
            /** @description Link bài gốc nếu bài được tổng hợp từ nguồn khác */
            sourceUrl?: string;
            /** @enum {string} */
            status?: "DRAFT" | "PUBLISHED";
            summary?: string;
            title?: string;
            /** Format: date-time */
            updatedAt?: string;
        };
        /** @description Báo cáo kèm thông tin cho admin xử lý */
        AdminReportResponse: {
            /** @description Ghi chú của admin khi xử lý */
            adminNote?: string;
            /** @description Link ảnh minh chứng (tối đa 3) */
            attachments?: string[];
            content?: string;
            /** Format: date-time */
            createdAt?: string;
            /** Format: date-time */
            handledAt?: string;
            handledBy?: components["schemas"]["UserSummaryResponse"];
            /** Format: int64 */
            id?: number;
            reporter?: components["schemas"]["UserSummaryResponse"];
            /** @enum {string} */
            status?: "PENDING" | "IN_PROGRESS" | "RESOLVED" | "REJECTED";
            /** @description Id người dùng, tin nhắn hoặc CLB bị báo cáo */
            targetId?: string;
            /** @description Bản chụp đối tượng lúc gửi báo cáo (vẫn còn khi tin bị thu hồi, người dùng đổi tên...) */
            targetSnapshot?: {
                [key: string]: Record<string, never>;
            };
            title?: string;
            /** @enum {string} */
            type?: "FEEDBACK" | "COMPLAINT" | "REPORT_USER" | "REPORT_MESSAGE" | "REPORT_CLUB";
            /** Format: date-time */
            updatedAt?: string;
        };
        ApiResponseAdminArticleResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["AdminArticleResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseAdminReportResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["AdminReportResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseArticleDetailResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ArticleDetailResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseConversationResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ConversationResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseCursorPageResponseMessageResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["CursorPageResponseMessageResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseFriendRequestResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["FriendRequestResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseFriendResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["FriendResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseFriendshipCheckResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["FriendshipCheckResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseListArticleSummaryResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ArticleSummaryResponse"][];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseListUUID: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: string[];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseMarkAllReadResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["MarkAllReadResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseMessageResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["MessageResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseNotificationResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["NotificationResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseAdminArticleResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseAdminArticleResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseAdminReportResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseAdminReportResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseArticleSummaryResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseArticleSummaryResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseConversationResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseConversationResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseFriendRequestResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseFriendRequestResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseFriendResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseFriendResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseNotificationResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseNotificationResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseReportResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseReportResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseRunInvitationResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseRunInvitationResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseSosAlertResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseSosAlertResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseUserSearchItemResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseUserSearchItemResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseRelationshipResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["RelationshipResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseReportResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ReportResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseReportStatisticsResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ReportStatisticsResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseRunInvitationResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["RunInvitationResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseSosAlertResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["SosAlertResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseUnreadCountResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["UnreadCountResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseUnreadNotificationCountResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["UnreadNotificationCountResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseUploadSignatureResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["UploadSignatureResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseVoid: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: Record<string, never>;
            /** Format: date-time */
            timestamp?: string;
        };
        /** @description Bài báo đầy đủ */
        ArticleDetailResponse: {
            /** @description Markdown nguyên văn, app tự render */
            content?: string;
            coverUrl?: string;
            featured?: boolean;
            /** Format: int64 */
            id?: number;
            /** Format: date-time */
            publishedAt?: string;
            /** @description Link bài gốc nếu bài được tổng hợp từ nguồn khác */
            sourceUrl?: string;
            summary?: string;
            title?: string;
        };
        ArticleFeaturedRequest: {
            featured: boolean;
            /**
             * Format: int32
             * @description Thứ tự trên trang chủ, 1 lên đầu. Bắt buộc khi featured = true, bỏ qua khi false
             * @example 1
             */
            featuredOrder?: number;
        };
        ArticleRequest: {
            /** @description Markdown, lưu nguyên văn */
            content: string;
            /**
             * @description Đi cặp với coverUrl; ảnh phải nằm trong thư mục doan2026/articles/
             * @example doan2026/articles/2026-10/abc
             */
            coverPublicId?: string;
            coverUrl?: string;
            sourceUrl?: string;
            summary: string;
            /** @example 5 bài khởi động trước khi chạy */
            title: string;
        };
        /** @description Trạng thái mới của bài báo */
        ArticleStatusRequest: {
            /**
             * @description PUBLISHED: đăng; DRAFT: gỡ đăng (bỏ luôn nổi bật)
             * @example PUBLISHED
             * @enum {string}
             */
            status: "DRAFT" | "PUBLISHED";
        };
        /** @description Bài báo trong danh sách (không có nội dung) */
        ArticleSummaryResponse: {
            coverUrl?: string;
            featured?: boolean;
            /** Format: int64 */
            id?: number;
            /** Format: date-time */
            publishedAt?: string;
            /** @description Link bài gốc nếu bài được tổng hợp từ nguồn khác */
            sourceUrl?: string;
            summary?: string;
            title?: string;
        };
        /** @description Một cuộc trò chuyện 1-1 */
        ConversationResponse: {
            /** @description Hai người còn là bạn và người kia còn hoạt động */
            canSend?: boolean;
            /** Format: uuid */
            id?: string;
            lastMessage?: components["schemas"]["MessageResponse"];
            /** Format: date-time */
            lastMessageAt?: string;
            /**
             * Format: int64
             * @description Người kia đã xem tới seq này (hiện "đã xem")
             */
            otherReadSeq?: number;
            otherUser?: components["schemas"]["UserSummaryResponse"];
            /** Format: int64 */
            unreadCount?: number;
        };
        CreateReportRequest: {
            /** @description Link ảnh Cloudinary đã upload bằng chữ ký /reports/attachments/signature (tối đa 3) */
            attachments?: string[];
            content: string;
            /** @description Bắt buộc (UUID) với REPORT_USER, REPORT_MESSAGE, REPORT_CLUB; tùy chọn với FEEDBACK, COMPLAINT */
            targetId?: string;
            /** @example Tin nhắn xúc phạm */
            title: string;
            /** @enum {string} */
            type: "FEEDBACK" | "COMPLAINT" | "REPORT_USER" | "REPORT_MESSAGE" | "REPORT_CLUB";
        };
        /** @description Mời bạn bè chạy cùng */
        CreateRunInvitationRequest: {
            /**
             * Format: uuid
             * @description Bạn bè được mời
             */
            inviteeId: string;
            /**
             * @description Lời nhắn (tùy chọn)
             * @example Sáng mai 6h chạy Hồ Gươm nhé
             */
            message?: string;
            /**
             * Format: int32
             * @description Cự ly tuyến (m), đi cùng routePolyline
             */
            routeDistanceMeters?: number;
            /** @description Tuyến đã chọn từ gợi ý tuyến (tùy chọn): id tuyến của Route Service */
            routeId?: string;
            /** @description Đường đi của tuyến, Google encoded polyline */
            routePolyline?: string;
            /**
             * Format: date-time
             * @description Thời gian hẹn (tùy chọn): sau hiện tại ít nhất 5 phút, không quá 7 ngày
             */
            scheduledAt?: string;
        };
        CursorPageResponseMessageResponse: {
            hasMore?: boolean;
            items?: components["schemas"]["MessageResponse"][];
            /** Format: int64 */
            nextCursor?: number;
        };
        /** @description Lời mời kết bạn */
        FriendRequestResponse: {
            /** Format: date-time */
            acceptedAt?: string;
            /** Format: date-time */
            createdAt?: string;
            sentByMe?: boolean;
            /** @enum {string} */
            status?: "PENDING" | "ACCEPTED";
            user?: components["schemas"]["UserSummaryResponse"];
        };
        /** @description Một người bạn */
        FriendResponse: {
            /** Format: date-time */
            friendsSince?: string;
            /** @description Đang có kết nối realtime với ứng dụng */
            online?: boolean;
            user?: components["schemas"]["UserSummaryResponse"];
        };
        FriendshipCheckResponse: {
            friends?: boolean;
        };
        MarkAllReadResponse: {
            /**
             * Format: int32
             * @description Số thông báo vừa được đánh dấu đã đọc
             */
            updatedCount?: number;
        };
        MarkReadRequest: {
            /**
             * Format: int64
             * @description seq của tin mới nhất đã hiển thị trên màn hình; lớn hơn last_seq thì được kẹp lại
             * @example 12
             */
            seq: number;
        };
        /** @description Một tin nhắn */
        MessageResponse: {
            /** Format: uuid */
            clientMessageId?: string;
            content?: string;
            /** Format: uuid */
            conversationId?: string;
            /** Format: date-time */
            createdAt?: string;
            /** Format: uuid */
            id?: string;
            /** Format: int32 */
            mediaDurationSeconds?: number;
            mediaUrl?: string;
            recalled?: boolean;
            route?: components["schemas"]["RouteSnapshot"];
            /** Format: uuid */
            senderId?: string;
            /**
             * Format: int64
             * @description Số thứ tự tăng dần trong cuộc trò chuyện
             */
            seq?: number;
            /** @enum {string} */
            type?: "TEXT" | "IMAGE" | "VOICE" | "ROUTE" | "INVITE";
        };
        /** @description 12 tháng gần nhất (giờ Việt Nam), cũ -> mới, tháng trống = 0 */
        MonthlyCountResponse: {
            /** Format: int64 */
            count?: number;
            /**
             * @description Tháng theo giờ Việt Nam
             * @example 2026-10
             */
            month?: string;
        };
        /** @description Một thông báo trong app */
        NotificationResponse: {
            actor?: components["schemas"]["UserSummaryResponse"];
            body?: string;
            /** Format: date-time */
            createdAt?: string;
            /** Format: int64 */
            id?: number;
            read?: boolean;
            referenceId?: string;
            /**
             * @description Loại đối tượng để app mở đúng màn hình
             * @example FRIEND_REQUEST
             */
            referenceType?: string;
            /** @description Đã dịch theo Accept-Language */
            title?: string;
            /** @enum {string} */
            type?: "FRIEND_REQUEST_RECEIVED" | "FRIEND_REQUEST_ACCEPTED" | "RUN_INVITATION_RECEIVED" | "RUN_INVITATION_ACCEPTED" | "RUN_INVITATION_DECLINED" | "CLUB_REQUEST_SUBMITTED" | "CLUB_REQUEST_APPROVED" | "CLUB_REQUEST_REJECTED" | "CLUB_MEMBER_INVITED" | "CLUB_EVENT_SUBMITTED" | "CLUB_EVENT_PUBLISHED" | "HEALTH_ALERT" | "FRIEND_SOS" | "FRIEND_SOS_RESOLVED" | "REPORT_STATUS_UPDATED" | "RUN_INTEGRITY_CLEARED" | "RUN_INTEGRITY_CONFIRMED" | "CLUB_JOIN_REQUEST_SUBMITTED" | "CLUB_JOIN_REQUEST_APPROVED" | "CLUB_JOIN_REQUEST_REJECTED" | "CLUB_ROLE_CHANGED" | "CLUB_MEMBER_REMOVED" | "CLUB_LEADERSHIP_TRANSFERRED" | "CLUB_CLUB_DELETED" | "CLUB_EVENT_APPROVED" | "CLUB_EVENT_REJECTED" | "CLUB_EVENT_CANCELLED" | "CLUB_EVENT_PAUSED" | "CLUB_EVENT_RESUMED" | "CLUB_NEW_POST" | "CLUB_CLUB_SUSPENDED" | "CLUB_CLUB_REACTIVATED" | "CLUB_EVENT_RUN_FLAGGED" | "CLUB_EVENT_RUN_DISQUALIFIED";
        };
        /** @description Mở (hoặc lấy lại) cuộc trò chuyện với một người bạn */
        OpenConversationRequest: {
            /**
             * Format: uuid
             * @description Bạn bè muốn nhắn tin
             */
            friendUserId: string;
        };
        PageResponseAdminArticleResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["AdminArticleResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseAdminReportResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["AdminReportResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseArticleSummaryResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["ArticleSummaryResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseConversationResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["ConversationResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseFriendRequestResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["FriendRequestResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseFriendResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["FriendResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseNotificationResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["NotificationResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseReportResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["ReportResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseRunInvitationResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["RunInvitationResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseSosAlertResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["SosAlertResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseUserSearchItemResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["UserSearchItemResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        RegisterPushTokenRequest: {
            /**
             * @description Tên máy để người dùng nhận ra thiết bị
             * @example iPhone 13
             */
            deviceName?: string;
            /** @enum {string} */
            platform: "IOS" | "ANDROID";
            /**
             * @description Expo push token của máy (khi provider = EXPO phải đúng định dạng ExponentPushToken[...])
             * @example ExponentPushToken[xxxxxxxxxxxxxxxxxxxxxx]
             */
            token: string;
        };
        /** @description Quan hệ giữa người đang xem và một người khác */
        RelationshipResponse: {
            /** Format: int64 */
            friendCount?: number;
            /**
             * Format: date-time
             * @description null nếu không phải bạn bè
             */
            friendsSince?: string;
            /**
             * @description SELF khi xem chính mình
             * @enum {string}
             */
            relationship?: "NONE" | "FRIEND" | "REQUEST_SENT" | "REQUEST_RECEIVED" | "SELF";
            user?: components["schemas"]["UserSummaryResponse"];
        };
        /** @description Phản hồi / khiếu nại / báo cáo của người dùng */
        ReportResponse: {
            /** @description Ghi chú của admin khi xử lý */
            adminNote?: string;
            /** @description Link ảnh minh chứng (tối đa 3) */
            attachments?: string[];
            content?: string;
            /** Format: date-time */
            createdAt?: string;
            /** Format: date-time */
            handledAt?: string;
            /** Format: int64 */
            id?: number;
            /** @enum {string} */
            status?: "PENDING" | "IN_PROGRESS" | "RESOLVED" | "REJECTED";
            /** @description Id người dùng, tin nhắn hoặc CLB bị báo cáo */
            targetId?: string;
            title?: string;
            /** @enum {string} */
            type?: "FEEDBACK" | "COMPLAINT" | "REPORT_USER" | "REPORT_MESSAGE" | "REPORT_CLUB";
        };
        /** @description Thống kê phản hồi/báo cáo cho trang quản trị */
        ReportStatisticsResponse: {
            /** @description 12 tháng gần nhất (giờ Việt Nam), cũ -> mới, tháng trống = 0 */
            byMonth?: components["schemas"]["MonthlyCountResponse"][];
            /** @description Luôn đủ 4 trạng thái, trạng thái không có báo cáo = 0 */
            byStatus?: {
                [key: string]: number;
            };
            /** @description Luôn đủ 5 loại, loại không có báo cáo = 0 */
            byType?: {
                [key: string]: number;
            };
            /** Format: int64 */
            total?: number;
        };
        /** @description Trả lời lời mời */
        RespondRequest: {
            /**
             * @description ACCEPT: chấp nhận; DECLINE: từ chối
             * @example ACCEPT
             * @enum {string}
             */
            action: "ACCEPT" | "DECLINE";
        };
        RouteSnapshot: {
            /** Format: int32 */
            averagePaceSecondsPerKm?: number;
            /** Format: int64 */
            distanceMeters?: number;
            /** Format: int64 */
            durationSeconds?: number;
            /** Format: int64 */
            invitationId?: number;
            polyline?: string;
            /** Format: uuid */
            runId?: string;
            /** Format: date-time */
            scheduledAt?: string;
            /** Format: date-time */
            startedAt?: string;
        };
        /** @description Lời mời chạy cùng */
        RunInvitationResponse: {
            /** Format: date-time */
            createdAt?: string;
            /** Format: date-time */
            expiresAt?: string;
            /** Format: int64 */
            id?: number;
            invitee?: components["schemas"]["UserSummaryResponse"];
            inviter?: components["schemas"]["UserSummaryResponse"];
            message?: string;
            /** Format: date-time */
            respondedAt?: string;
            /** Format: int32 */
            routeDistanceMeters?: number;
            routeId?: string;
            routePolyline?: string;
            /** Format: date-time */
            scheduledAt?: string;
            /** @enum {string} */
            status?: "PENDING" | "ACCEPTED" | "DECLINED" | "CANCELLED" | "EXPIRED";
        };
        /** @description Gửi lời mời kết bạn */
        SendFriendRequestRequest: {
            /**
             * Format: uuid
             * @description Người muốn kết bạn
             */
            targetUserId: string;
        };
        /** @description Gửi tin nhắn */
        SendMessageRequest: {
            /**
             * Format: uuid
             * @description UUID do app sinh; gửi lại cùng giá trị thì không tạo tin trùng
             */
            clientMessageId: string;
            /** @description TEXT: bắt buộc. Loại khác: để trống */
            content?: string;
            /**
             * Format: int32
             * @description VOICE: độ dài (giây)
             */
            mediaDurationSeconds?: number;
            /** @description IMAGE, VOICE: public_id Cloudinary trả về sau khi upload */
            mediaPublicId?: string;
            /** @description IMAGE, VOICE: secure_url Cloudinary trả về */
            mediaUrl?: string;
            /**
             * Format: uuid
             * @description ROUTE: buổi chạy của chính bạn muốn chia sẻ
             */
            runId?: string;
            /** @enum {string} */
            type: "TEXT" | "IMAGE" | "VOICE" | "ROUTE" | "INVITE";
        };
        /** @description Một lần gửi SOS và kết quả gửi tới liên hệ khẩn cấp, bạn bè */
        SosAlertResponse: {
            deliveries?: components["schemas"]["SosDeliveryResponse"][];
            /** Format: uuid */
            id?: string;
            /** Format: double */
            latitude?: number;
            /** Format: double */
            longitude?: number;
            /** @description Link Google Maps; null nếu không có vị trí */
            mapUrl?: string;
            note?: string;
            /** Format: date-time */
            resolvedAt?: string;
            /** Format: uuid */
            runId?: string;
            /** @enum {string} */
            status?: "PROCESSING" | "SENT" | "PARTIAL" | "FAILED" | "RESOLVED";
            /** Format: date-time */
            triggeredAt?: string;
        };
        /** @description Kết quả gửi SOS qua một kênh tới một người nhận */
        SosDeliveryResponse: {
            /** @enum {string} */
            channel?: "SMS" | "PUSH";
            /** Format: date-time */
            createdAt?: string;
            /** @description true: tin báo đã an toàn gửi khi đóng cảnh báo */
            followUp?: boolean;
            /**
             * @description SMS: số điện thoại đã che; PUSH: tên hiển thị của người bạn
             * @example 0912***678
             */
            recipient?: string;
            /** @enum {string} */
            status?: "SENT" | "FAILED" | "SKIPPED";
        };
        /** @description Số tin chat chưa đọc (badge tab chat) */
        UnreadCountResponse: {
            /**
             * Format: int64
             * @description Số cuộc trò chuyện còn tin chưa đọc
             */
            conversationsWithUnread?: number;
            /**
             * Format: int64
             * @description Tổng số tin chưa đọc ở mọi cuộc trò chuyện
             */
            totalUnreadMessages?: number;
        };
        /** @description Số thông báo chưa đọc (badge icon chuông) */
        UnreadNotificationCountResponse: {
            /** Format: int64 */
            unreadCount?: number;
        };
        UnregisterPushTokenRequest: {
            token: string;
        };
        UpdateReportStatusRequest: {
            /** @description Bắt buộc khi RESOLVED hoặc REJECTED; người gửi đọc được ghi chú này */
            adminNote?: string;
            /**
             * @description IN_PROGRESS, RESOLVED hoặc REJECTED (không nhận PENDING)
             * @example RESOLVED
             * @enum {string}
             */
            status: "PENDING" | "IN_PROGRESS" | "RESOLVED" | "REJECTED";
        };
        /** @description Xin chữ ký upload lên Cloudinary */
        UploadSignatureRequest: {
            /**
             * Format: uuid
             * @description Chỉ CHAT_MEDIA: cuộc trò chuyện sẽ gửi tệp
             */
            conversationId?: string;
            /**
             * @description Chỉ CHAT_MEDIA: IMAGE hoặc VOICE
             * @enum {string}
             */
            kind?: "IMAGE" | "VOICE";
            /**
             * @description Người dùng: CHAT_MEDIA hoặc REPORT_ATTACHMENT; admin: ARTICLE_COVER
             * @example CHAT_MEDIA
             * @enum {string}
             */
            purpose: "CHAT_MEDIA" | "REPORT_ATTACHMENT" | "ARTICLE_COVER";
        };
        /** @description Chữ ký upload lên Cloudinary */
        UploadSignatureResponse: {
            /** @example jpg,jpeg,png,webp */
            allowedFormats?: string;
            apiKey?: string;
            cloudName?: string;
            /** @description Thư mục Cloudinary do server chọn theo mục đích upload; app upload đúng vào đây */
            folder?: string;
            signature?: string;
            /** Format: int64 */
            timestamp?: number;
            /** @example https://api.cloudinary.com/v1_1/demo/image/upload */
            uploadUrl?: string;
        };
        /** @description Một kết quả tìm kiếm kèm quan hệ với người đang xem */
        UserSearchItemResponse: {
            /** @enum {string} */
            relationship?: "NONE" | "FRIEND" | "REQUEST_SENT" | "REQUEST_RECEIVED" | "SELF";
            user?: components["schemas"]["UserSummaryResponse"];
        };
        /** @description Thông tin rút gọn của một người dùng */
        UserSummaryResponse: {
            avatarUrl?: string;
            /** @description Người đã xóa tài khoản hiển thị "Người dùng đã xóa tài khoản" */
            displayName?: string;
            /** Format: uuid */
            userId?: string;
        };
    };
    responses: never;
    parameters: never;
    requestBodies: never;
    headers: never;
    pathItems: never;
}
export type $defs = Record<string, never>;
export interface operations {
    list_4: {
        parameters: {
            query?: {
                featured?: boolean;
                keyword?: string;
                page?: number;
                size?: number;
                status?: "DRAFT" | "PUBLISHED";
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponsePageResponseAdminArticleResponse"];
                };
            };
        };
    };
    create_2: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ArticleRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAdminArticleResponse"];
                };
            };
        };
    };
    detail_3: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                id: number;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAdminArticleResponse"];
                };
            };
        };
    };
    update: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                id: number;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ArticleRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAdminArticleResponse"];
                };
            };
        };
    };
    delete_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                id: number;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseVoid"];
                };
            };
        };
    };
    featured: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                id: number;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ArticleFeaturedRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAdminArticleResponse"];
                };
            };
        };
    };
    changeStatus_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                id: number;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ArticleStatusRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAdminArticleResponse"];
                };
            };
        };
    };
    list_3: {
        parameters: {
            query?: {
                keyword?: string;
                page?: number;
                size?: number;
                status?: "PENDING" | "IN_PROGRESS" | "RESOLVED" | "REJECTED";
                type?: "FEEDBACK" | "COMPLAINT" | "REPORT_USER" | "REPORT_MESSAGE" | "REPORT_CLUB";
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponsePageResponseAdminReportResponse"];
                };
            };
        };
    };
    detail_2: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                id: number;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAdminReportResponse"];
                };
            };
        };
    };
    changeStatus: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                id: number;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["UpdateReportStatusRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAdminReportResponse"];
                };
            };
        };
    };
    statistics: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseReportStatisticsResponse"];
                };
            };
        };
    };
    adminSignature: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["UploadSignatureRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseUploadSignatureResponse"];
                };
            };
        };
    };
    list_2: {
        parameters: {
            query?: {
                keyword?: string;
                page?: number;
                size?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponsePageResponseArticleSummaryResponse"];
                };
            };
        };
    };
    detail_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                id: number;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseArticleDetailResponse"];
                };
            };
        };
    };
    featured_1: {
        parameters: {
            query?: {
                limit?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseListArticleSummaryResponse"];
                };
            };
        };
    };
    conversations: {
        parameters: {
            query?: {
                page?: number;
                size?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponsePageResponseConversationResponse"];
                };
            };
        };
    };
    open: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["OpenConversationRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseConversationResponse"];
                };
            };
        };
    };
    conversation: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                conversationId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseConversationResponse"];
                };
            };
        };
    };
    messages: {
        parameters: {
            query?: {
                /** @description Lấy các tin có seq nhỏ hơn giá trị này */
                beforeSeq?: number;
                limit?: number;
            };
            header?: never;
            path: {
                conversationId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseCursorPageResponseMessageResponse"];
                };
            };
        };
    };
    send: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                conversationId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SendMessageRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseMessageResponse"];
                };
            };
        };
    };
    markRead: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                conversationId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["MarkReadRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseVoid"];
                };
            };
        };
    };
    recall: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                messageId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseMessageResponse"];
                };
            };
        };
    };
    unreadCount_1: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseUnreadCountResponse"];
                };
            };
        };
    };
    friends: {
        parameters: {
            query?: {
                /** @description Lọc theo tên (tùy chọn) */
                keyword?: string;
                page?: number;
                size?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponsePageResponseFriendResponse"];
                };
            };
        };
    };
    unfriend: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                userId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseVoid"];
                };
            };
        };
    };
    requests: {
        parameters: {
            query?: {
                direction?: "RECEIVED" | "SENT";
                page?: number;
                size?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponsePageResponseFriendRequestResponse"];
                };
            };
        };
    };
    sendRequest: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SendFriendRequestRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseFriendRequestResponse"];
                };
            };
        };
    };
    cancel_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                userId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseVoid"];
                };
            };
        };
    };
    respond_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                userId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["RespondRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseFriendResponse"];
                };
            };
        };
    };
    list_1: {
        parameters: {
            query?: {
                page?: number;
                size?: number;
                unreadOnly?: boolean;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponsePageResponseNotificationResponse"];
                };
            };
        };
    };
    delete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                id: number;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseVoid"];
                };
            };
        };
    };
    markRead_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                id: number;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseNotificationResponse"];
                };
            };
        };
    };
    registerPushToken: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["RegisterPushTokenRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseVoid"];
                };
            };
        };
    };
    unregisterPushToken: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["UnregisterPushTokenRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseVoid"];
                };
            };
        };
    };
    markAllRead: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseMarkAllReadResponse"];
                };
            };
        };
    };
    unreadCount: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseUnreadNotificationCountResponse"];
                };
            };
        };
    };
    create_1: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["CreateReportRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseReportResponse"];
                };
            };
        };
    };
    detail: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                id: number;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseReportResponse"];
                };
            };
        };
    };
    mine: {
        parameters: {
            query?: {
                page?: number;
                size?: number;
                status?: "PENDING" | "IN_PROGRESS" | "RESOLVED" | "REJECTED";
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponsePageResponseReportResponse"];
                };
            };
        };
    };
    list: {
        parameters: {
            query?: {
                direction?: "RECEIVED" | "SENT";
                page?: number;
                size?: number;
                status?: "PENDING" | "ACCEPTED" | "DECLINED" | "CANCELLED" | "EXPIRED";
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponsePageResponseRunInvitationResponse"];
                };
            };
        };
    };
    create: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["CreateRunInvitationRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseRunInvitationResponse"];
                };
            };
        };
    };
    cancel: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                id: number;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseRunInvitationResponse"];
                };
            };
        };
    };
    respond: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                id: number;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["RespondRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseRunInvitationResponse"];
                };
            };
        };
    };
    userSignature: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["UploadSignatureRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseUploadSignatureResponse"];
                };
            };
        };
    };
    relationship: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                userId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseRelationshipResponse"];
                };
            };
        };
    };
    search: {
        parameters: {
            query: {
                /** @description true: bỏ người đã là bạn bè (bộ lọc "Chưa là bạn bè") */
                excludeFriends?: boolean;
                /** @description Từ khóa trong tên hiển thị */
                keyword: string;
                page?: number;
                size?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponsePageResponseUserSearchItemResponse"];
                };
            };
        };
    };
    suggestions: {
        parameters: {
            query?: {
                page?: number;
                size?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponsePageResponseUserSearchItemResponse"];
                };
            };
        };
    };
    alerts: {
        parameters: {
            query?: {
                page?: number;
                size?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponsePageResponseSosAlertResponse"];
                };
            };
        };
    };
    resolve: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseSosAlertResponse"];
                };
            };
        };
    };
    checkFriendship: {
        parameters: {
            query: {
                userA: string;
                userB: string;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseFriendshipCheckResponse"];
                };
            };
        };
    };
    friendIds: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                userId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseListUUID"];
                };
            };
        };
    };
}
