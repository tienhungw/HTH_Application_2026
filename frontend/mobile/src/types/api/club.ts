/**
 * File SINH TỰ ĐỘNG bằng `npm run gen:api` từ club.json. KHÔNG sửa tay.
 */

export interface paths {
    "/api/v1/admin/clubs": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách CLB
         * @description Mặc định mọi trạng thái trừ DELETED; status=DELETED mới thấy CLB đã xóa.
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
    "/api/v1/admin/clubs/{clubId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Chi tiết CLB
         * @description Thấy cả CLB đã xóa; kèm số yêu cầu tham gia và sự kiện đang chờ duyệt.
         */
        get: operations["detail_2"];
        put?: never;
        post?: never;
        /**
         * Xóa CLB
         * @description Cùng logic xóa của Leader (hủy yêu cầu, lời mời, sự kiện đang mở). Mọi thành viên kể cả Leader nhận thông báo kèm lý do.
         */
        delete: operations["delete_2"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/clubs/{clubId}/status": {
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
         * Tạm khóa / mở khóa CLB
         * @description action = SUSPEND: chỉ từ ACTIVE, bắt buộc lý do 5-500 ký tự; thành viên nhận thông báo kèm lý do, mọi thao tác trong CLB bị chặn (CLUB_SUSPENDED). action = REACTIVATE: chỉ từ SUSPENDED, lý do tùy chọn; thành viên nhận thông báo. Thay PATCH .../suspend và .../reactivate.
         */
        patch: operations["changeStatus"];
        trace?: never;
    };
    "/api/v1/admin/clubs/events": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách sự kiện của mọi CLB
         * @description Mọi CLB, mới tạo trước; lọc trạng thái, loại, giai đoạn, CLB, tên.
         */
        get: operations["list_4"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/clubs/events/{eventId}/cancel": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Hủy sự kiện của một CLB
         * @description Sự kiện chờ duyệt hoặc đã đăng chưa kết thúc. Người tham gia và Leader nhận thông báo kèm lý do.
         */
        post: operations["cancel_1"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/clubs/requests": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách yêu cầu tạo CLB
         * @description Mặc định PENDING, chờ lâu nhất trước; keyword tìm theo tên.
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
    "/api/v1/admin/clubs/requests/{requestId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Chi tiết yêu cầu tạo CLB
         * @description Kèm số CLB người gửi đang làm Leader.
         */
        get: operations["detail_3"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        /**
         * Duyệt / từ chối yêu cầu tạo CLB
         * @description action = APPROVE: tạo CLB, người gửi thành Leader. action = REJECT: bắt buộc lý do 5-500 ký tự, gửi cho người xin lập CLB. Thay POST .../approve và .../reject.
         */
        patch: operations["review_1"];
        trace?: never;
    };
    "/api/v1/admin/clubs/statistics": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Thống kê câu lạc bộ toàn hệ thống
         * @description Theo trạng thái, hình thức, 12 tháng gần nhất, yêu cầu, sự kiện; top 5 CLB đông người / nhiều sự kiện.
         */
        get: operations["statistics_1"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Chi tiết câu lạc bộ
         * @description Thông tin công khai, người ngoài cũng xem được. CLB tạm khóa chỉ thành viên xem được.
         */
        get: operations["detail"];
        put?: never;
        post?: never;
        /**
         * Xóa CLB (Leader)
         * @description Nhập lại đúng tên CLB để xác nhận. Không hoàn tác được; thành viên nhận thông báo.
         */
        delete: operations["delete"];
        options?: never;
        head?: never;
        /**
         * Sửa thông tin CLB (Leader)
         * @description Trường null = không đổi. Đổi sang công khai thì mọi yêu cầu tham gia đang chờ được duyệt (nếu còn chỗ).
         */
        patch: operations["update_1"];
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/activities": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Dòng hoạt động của CLB
         * @description Mới chia sẻ nhất trước.
         */
        get: operations["list_1"];
        put?: never;
        /**
         * Chia sẻ buổi chạy lên CLB (Member)
         * @description Buổi chạy đã kết thúc của chính mình. Mỗi buổi chia sẻ một lần cho mỗi CLB (5051). Không lấy được số liệu từ Running: 5054.
         */
        post: operations["share"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/activities/{activityId}": {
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
         * Gỡ hoạt động
         * @description Người chia sẻ, hoặc Leader / Collaborator.
         */
        delete: operations["delete_1"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/activities/leaderboard": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Bảng xếp hạng CLB theo kỳ
         * @description period = WEEK (Thứ Hai–Chủ Nhật) | MONTH, date (yyyy-MM-dd) thuộc kỳ cần xem, mặc định hôm nay. Tổng km các buổi đã chia sẻ, kèm tổng của cả CLB.
         */
        get: operations["leaderboard_1"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/events": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách sự kiện (Member)
         * @description Member thấy sự kiện đã đăng/đã hủy; Collaborator thấy thêm sự kiện mình tạo; Leader thấy tất cả. phase chỉ áp dụng cho sự kiện đã đăng. Đang diễn ra trước, rồi sắp diễn ra, rồi đã kết thúc.
         */
        get: operations["list"];
        put?: never;
        /**
         * Tạo sự kiện (Collaborator)
         * @description Leader tạo: đăng ngay, thành viên nhận thông báo. Collaborator tạo: chờ Leader duyệt. Bắt đầu trong vòng 180 ngày tới, dài 1 giờ - 90 ngày.
         */
        post: operations["create"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/events/{eventId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Chi tiết sự kiện (Member) */
        get: operations["detail_1"];
        /**
         * Sửa sự kiện (người tạo hoặc Leader)
         * @description Chỉ khi còn chờ duyệt. Ghi đè toàn bộ.
         */
        put: operations["update"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/events/{eventId}/approval": {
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
         * Duyệt / từ chối sự kiện (Leader)
         * @description action = APPROVE: đã quá giờ bắt đầu thì sự kiện chuyển EXPIRED và trả EVENT_NOT_PENDING; thành viên nhận thông báo. action = REJECT: bắt buộc lý do 5-500 ký tự, người tạo nhận thông báo. Thay POST .../approve và .../reject; hủy sự kiện vẫn là POST .../cancel.
         */
        patch: operations["review"];
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/events/{eventId}/cancel": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Hủy sự kiện
         * @description Leader: sự kiện chờ duyệt hoặc đã đăng chưa kết thúc. Người tạo (Collaborator): sự kiện của mình chờ duyệt hoặc đã đăng chưa kết thúc. Hủy sự kiện đã đăng thì người tham gia nhận thông báo.
         */
        post: operations["cancel"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/events/{eventId}/finish": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Kết thúc sớm sự kiện (Leader)
         * @description Chỉ sự kiện đã đăng đang diễn ra: giờ kết thúc dời về bây giờ, bảng xếp hạng giữ nguyên, buổi chạy sau thời điểm này không được tính. Không đang diễn ra: 5050.
         */
        post: operations["finish"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/events/{eventId}/flagged-runs": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Buổi chạy bị gắn cờ trong sự kiện (Collaborator)
         * @description Buổi chạy được tính trong sự kiện đang bị Running gắn cờ nghi gian lận, hoặc đã được xem xét. Mới nhất trước. Buổi bị gắn cờ vẫn được xếp hạng tới khi bị loại.
         */
        get: operations["flaggedRuns"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/events/{eventId}/join": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Tham gia sự kiện (Member)
         * @description Trước khi sự kiện kết thúc. Chỉ buổi chạy bắt đầu sau lúc tham gia và nằm trọn trong thời gian sự kiện mới được tính.
         */
        post: operations["join_1"];
        /**
         * Rời sự kiện (Member)
         * @description Chỉ trước khi sự kiện bắt đầu.
         */
        delete: operations["leave_1"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/events/{eventId}/leaderboard": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Bảng xếp hạng (Member)
         * @description DISTANCE_CHALLENGE: tổng quãng đường giảm dần. FASTEST_TIME: thời gian tốt nhất tăng dần, ước tính theo nhịp trung bình của buổi chạy đủ quãng đường mục tiêu (chưa có thời gian từng km). Cùng thành tích cùng hạng, ai đạt trước đứng trên; chưa có thành tích ở cuối với rank = null. me: dòng của mình.
         */
        get: operations["leaderboard"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/events/{eventId}/leaderboard/me/runs": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Buổi chạy của tôi đã được tính (Member)
         * @description Mới nhất trước.
         */
        get: operations["myRuns"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/events/{eventId}/pause": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Tạm dừng sự kiện (Leader hoặc người tạo)
         * @description Sự kiện đã đăng chưa kết thúc: trong lúc tạm dừng buổi chạy không được tính, không tham gia mới; giờ kết thúc giữ nguyên. Không tạm dừng được: 5055. Người tham gia nhận thông báo.
         */
        post: operations["pause"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/events/{eventId}/resume": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Tiếp tục sự kiện đang tạm dừng (Leader hoặc người tạo)
         * @description Buổi chạy kết thúc từ lúc này được tính lại. Không đang tạm dừng: 5056.
         */
        post: operations["resume"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/events/{eventId}/runs/{runId}/review": {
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
         * Xem xét buổi chạy bị gắn cờ (Collaborator)
         * @description ACCEPT: bỏ cờ trong sự kiện này. DISQUALIFY: loại buổi chạy khỏi sự kiện này (không đổi trạng thái toàn hệ thống), tính lại tiến độ, người chạy nhận thông báo kèm lý do (note).
         */
        patch: operations["reviewRun"];
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/events/{eventId}/runs/{runId}/track": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Đường chạy và các khoảng nghi ngờ (Collaborator)
         * @description GeoJSON đường đã chạy và các khoảng nghi ngờ (thời gian, tốc độ, nhịp tim) của buổi chạy được tính trong sự kiện. Chỉ Leader/Collaborator của CLB.
         */
        get: operations["runTrack"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/invitations": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lời mời của CLB (Collaborator)
         * @description Lọc theo trạng thái (tùy chọn), mới nhất trước.
         */
        get: operations["clubInvitations"];
        put?: never;
        /**
         * Mời bạn bè vào CLB (Member)
         * @description Chỉ mời được bạn bè (kiểm tra bên Social). Lời mời hết hạn sau 7 ngày.
         */
        post: operations["invite"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/invitations/{invitationId}": {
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
         * Thu hồi lời mời
         * @description Người mời, hoặc Collaborator trở lên của CLB.
         */
        delete: operations["revoke"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/join": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Tham gia CLB
         * @description Công khai: vào ngay. Riêng tư: gửi yêu cầu chờ duyệt. Đang có lời mời: chấp nhận lời mời luôn.
         */
        post: operations["join"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/join-requests": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách yêu cầu tham gia (Collaborator)
         * @description Mặc định PENDING, chờ lâu nhất trước.
         */
        get: operations["joinRequests"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/join-requests/{requestId}": {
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
         * Duyệt / từ chối yêu cầu tham gia
         * @description Leader hoặc Collaborator. action = APPROVE: người gửi thành thành viên; REJECT: từ chối (không cần lý do, reason nếu gửi sẽ bị bỏ qua như trước). Thay POST .../approve và .../reject.
         */
        patch: operations["reviewJoinRequest"];
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/join-requests/me": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        /** Hủy yêu cầu tham gia của tôi */
        delete: operations["cancelMyJoinRequest"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/leave": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Rời CLB
         * @description Leader phải chuyển quyền trước khi rời.
         */
        post: operations["leave"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/members": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách thành viên (Member)
         * @description Vai trò cao trước rồi vào sớm trước; keyword tìm theo tên.
         */
        get: operations["members"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/members/{userId}": {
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
         * Xóa thành viên (Collaborator)
         * @description Chỉ xóa được người có vai trò thấp hơn mình: Collaborator xóa Member, Leader xóa Collaborator và Member.
         */
        delete: operations["remove"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/members/{userId}/role": {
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
         * Đổi vai trò (Leader)
         * @description Chỉ COLLABORATOR hoặc MEMBER; chuyển Leader dùng /transfer-leadership.
         */
        patch: operations["changeRole"];
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/posts": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Bài đăng của CLB (Member)
         * @description Bài ghim trước, rồi mới nhất.
         */
        get: operations["listPosts"];
        put?: never;
        /**
         * Viết bài (Collaborator)
         * @description Ghim tối đa 3 bài. notifyMembers = true thì mọi thành viên (trừ người viết) nhận thông báo.
         */
        post: operations["createPost"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/posts/{postId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        /**
         * Sửa bài (Collaborator)
         * @description Ghi đè toàn bộ, bỏ qua notifyMembers. Đổi ảnh thì ảnh cũ bị xóa trên Cloudinary.
         */
        put: operations["updatePost"];
        post?: never;
        /**
         * Xóa bài (Collaborator)
         * @description Người quản lý gỡ được mọi bài trong CLB.
         */
        delete: operations["deletePost"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/schedules": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lịch tập (Member)
         * @description Sắp theo thứ trong tuần rồi giờ bắt đầu, kèm lần diễn ra kế tiếp. includeInactive chỉ có hiệu lực với Collaborator trở lên.
         */
        get: operations["listSchedules"];
        put?: never;
        /**
         * Tạo lịch tập (Collaborator)
         * @description Tối đa 20 lịch mỗi CLB. dayOfWeek: 1 = Thứ Hai ... 7 = Chủ Nhật.
         */
        post: operations["createSchedule"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/schedules/{scheduleId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        /**
         * Sửa lịch tập (Collaborator)
         * @description Ghi đè toàn bộ; active = false để tạm tắt.
         */
        put: operations["updateSchedule"];
        post?: never;
        /** Xóa lịch tập (Collaborator) */
        delete: operations["deleteSchedule"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/{clubId}/statistics": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Thống kê CLB (Member)
         * @description Vai trò, thành viên mới 6 tháng, sự kiện, tỉ lệ thành viên tham gia sự kiện, top 5 người chạy 30 ngày.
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
    "/api/v1/clubs/{clubId}/transfer-leadership": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Chuyển quyền Leader (Leader)
         * @description Người nhận phải là thành viên; Leader cũ thành Collaborator.
         */
        post: operations["transferLeadership"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/events": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Khám phá sự kiện (trang chủ, Xem tất cả)
         * @description Sự kiện đã đăng của CLB công khai hoặc CLB tôi tham gia. joined = true / false lọc sự kiện đã / chưa tham gia (bỏ trống = tất cả); phase = UPCOMING | ONGOING | ENDED; from, to (yyyy-MM-dd) lấy sự kiện diễn ra giao với khoảng này; keyword tìm theo tên. Đang diễn ra trước, rồi sắp diễn ra, rồi đã kết thúc.
         */
        get: operations["browse"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/events/highlights": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Sự kiện nổi bật (trang chủ)
         * @description Sự kiện đang mở của CLB tôi tham gia (đang diễn ra trước, rồi sắp diễn ra gần nhất); không đủ thì bổ sung sự kiện đông người nhất của CLB công khai.
         */
        get: operations["highlights"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/events/me": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Sự kiện tôi tham gia
         * @description Mọi CLB chưa xóa, kèm thứ hạng và thành tích hiện tại của tôi.
         */
        get: operations["mine_2"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/invitations/{invitationId}": {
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
         * Chấp nhận / từ chối lời mời
         * @description Chỉ người được mời. action = ACCEPT: vào CLB, result là thông tin thành viên; DECLINE: result là lời mời sau khi từ chối. Thay POST .../accept và .../decline.
         */
        patch: operations["respond"];
        trace?: never;
    };
    "/api/v1/clubs/invitations/received": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lời mời tôi nhận
         * @description Mặc định PENDING, mới nhất trước; lời mời quá hạn hiển thị EXPIRED.
         */
        get: operations["received"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/me": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * CLB của tôi
         * @description Đang hoạt động hoặc tạm khóa; vai trò cao trước rồi theo tên.
         */
        get: operations["mine_1"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/requests": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Gửi yêu cầu tạo CLB
         * @description Tối đa 3 yêu cầu đang chờ và 5 CLB làm Leader. Tên không trùng CLB đang có hoặc yêu cầu đang chờ.
         */
        post: operations["create_1"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/requests/{requestId}": {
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
         * Hủy yêu cầu tạo CLB
         * @description Chỉ yêu cầu đang chờ của chính mình.
         */
        delete: operations["cancel_2"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/requests/me": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Yêu cầu tạo CLB của tôi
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
    "/api/v1/clubs/search": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Tìm câu lạc bộ
         * @description Chỉ CLB đang hoạt động, cả công khai lẫn riêng tư. keyword tìm theo tên và mã CLB.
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
    "/api/v1/clubs/suggestions": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Gợi ý CLB
         * @description Ưu tiên CLB có bạn bè là thành viên (FRIENDS), rồi CLB hoạt động nhiều 30 ngày qua (ACTIVE); chưa đủ thì bổ sung CLB công khai đông người (POPULAR). Không gợi ý CLB đã tham gia hoặc đang chờ duyệt.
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
    "/api/v1/clubs/uploads/signature": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Chữ ký upload ảnh
         * @description purpose = CLUB_REQUEST_AVATAR: ảnh đại diện cho yêu cầu tạo CLB, thư mục doan2026/club-requests/{userId}. CLUB_AVATAR (Leader): doan2026/clubs/{clubId}. EVENT_COVER (Collaborator): doan2026/clubs/{clubId}/events. POST_IMAGE (Collaborator): doan2026/clubs/{clubId}/posts. Chỉ jpg, jpeg, png, webp. clubId bắt buộc trừ CLUB_REQUEST_AVATAR. Thay 4 API .../signature cũ.
         */
        post: operations["uploadSignature"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/clubs/users/{userId}/stats": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Số CLB của một người
         * @description Dùng ở trang xem thông tin bạn bè; chỉ đếm CLB đang hoạt động.
         */
        get: operations["userStats"];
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
        /** @description Chi tiết câu lạc bộ cho admin (thấy cả CLB đã xóa) */
        AdminClubDetailResponse: {
            avatarUrl?: string;
            clubCode?: string;
            /** Format: date-time */
            deletedAt?: string;
            description?: string;
            /** Format: date-time */
            foundedAt?: string;
            /** Format: uuid */
            id?: string;
            leader?: components["schemas"]["UserSummaryResponse"];
            /** Format: int32 */
            memberCount?: number;
            name?: string;
            /** Format: int64 */
            pendingEventCount?: number;
            /** Format: int64 */
            pendingJoinRequestCount?: number;
            /** Format: int32 */
            publishedEventCount?: number;
            requester?: components["schemas"]["UserSummaryResponse"];
            roleCounts?: {
                [key: string]: number;
            };
            /** Format: uuid */
            sourceRequestId?: string;
            /** @enum {string} */
            status?: "ACTIVE" | "SUSPENDED" | "DELETED";
            /** @description Lý do tạm khóa / xóa */
            statusReason?: string;
            /** @enum {string} */
            visibility?: "PUBLIC" | "PRIVATE";
        };
        /** @description Sự kiện kèm trạng thái câu lạc bộ (trang quản trị) */
        AdminClubEventResponse: {
            /** Format: uuid */
            clubId?: string;
            clubName?: string;
            /** @enum {string} */
            clubStatus?: "ACTIVE" | "SUSPENDED" | "DELETED";
            coverUrl?: string;
            /** Format: date-time */
            createdAt?: string;
            creator?: components["schemas"]["UserSummaryResponse"];
            description?: string;
            /** Format: date-time */
            endAt?: string;
            /** Format: uuid */
            id?: string;
            /** @description Người đang xem đã tham gia chưa */
            joined?: boolean;
            /** Format: int32 */
            maxParticipants?: number;
            name?: string;
            /** Format: int32 */
            participantCount?: number;
            /**
             * Format: date-time
             * @description Đang tạm dừng từ lúc này (null = không tạm dừng)
             */
            pausedAt?: string;
            /**
             * @description Tính từ thời gian: UPCOMING, ONGOING, ENDED
             * @enum {string}
             */
            phase?: "UPCOMING" | "ONGOING" | "ENDED";
            /** Format: date-time */
            publishedAt?: string;
            reviewedBy?: components["schemas"]["UserSummaryResponse"];
            /** Format: date-time */
            startAt?: string;
            /** @enum {string} */
            status?: "PENDING_APPROVAL" | "PUBLISHED" | "REJECTED" | "CANCELLED" | "EXPIRED";
            /** @description Lý do từ chối / hủy */
            statusReason?: string;
            /**
             * Format: int32
             * @description Chỉ có với FASTEST_TIME
             */
            targetDistanceMeters?: number;
            /** @enum {string} */
            type?: "DISTANCE_CHALLENGE" | "FASTEST_TIME";
        };
        /** @description Yêu cầu tạo câu lạc bộ kèm thông tin cho admin */
        AdminClubRequestResponse: {
            avatarUrl?: string;
            /**
             * Format: uuid
             * @description CLB được tạo khi yêu cầu được duyệt
             */
            clubId?: string;
            /** Format: date-time */
            createdAt?: string;
            description?: string;
            /** Format: uuid */
            id?: string;
            name?: string;
            rejectReason?: string;
            requester?: components["schemas"]["UserSummaryResponse"];
            /**
             * Format: int32
             * @description Số CLB người gửi đang làm Leader, để admin cân nhắc khi duyệt
             */
            requesterLedClubCount?: number;
            /** Format: date-time */
            reviewedAt?: string;
            reviewedBy?: components["schemas"]["UserSummaryResponse"];
            /** @enum {string} */
            status?: "PENDING" | "APPROVED" | "REJECTED" | "CANCELLED";
            /** @enum {string} */
            visibility?: "PUBLIC" | "PRIVATE";
        };
        /** @description Thống kê toàn hệ thống cho trang quản trị câu lạc bộ */
        AdminClubStatisticsResponse: {
            /** @description Đủ ACTIVE, SUSPENDED, DELETED */
            clubsByStatus?: {
                [key: string]: number;
            };
            /** @description CLB chưa xóa, đủ PUBLIC, PRIVATE */
            clubsByVisibility?: {
                [key: string]: number;
            };
            eventsByStatus?: {
                [key: string]: number;
            };
            eventsByType?: {
                [key: string]: number;
            };
            /** @description 12 tháng gần nhất theo ngày thành lập (giờ Việt Nam) */
            newClubsByMonth?: components["schemas"]["MonthlyCountResponse"][];
            requestsByStatus?: {
                [key: string]: number;
            };
            topClubsByEvents?: components["schemas"]["AdminClubSummaryResponse"][];
            topClubsByMembers?: components["schemas"]["AdminClubSummaryResponse"][];
            /** Format: int64 */
            totalEventDistanceMeters?: number;
            /** Format: int64 */
            totalEventParticipants?: number;
            /** Format: int64 */
            totalMemberships?: number;
        };
        /** @description Câu lạc bộ trong danh sách của admin */
        AdminClubSummaryResponse: {
            clubCode?: string;
            /** Format: date-time */
            foundedAt?: string;
            /** Format: uuid */
            id?: string;
            leader?: components["schemas"]["UserSummaryResponse"];
            /** Format: int32 */
            memberCount?: number;
            name?: string;
            /** Format: int32 */
            publishedEventCount?: number;
            /** @enum {string} */
            status?: "ACTIVE" | "SUSPENDED" | "DELETED";
            /** @description Lý do tạm khóa / xóa */
            statusReason?: string;
            /** @enum {string} */
            visibility?: "PUBLIC" | "PRIVATE";
        };
        ApiResponseAdminClubDetailResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["AdminClubDetailResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseAdminClubEventResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["AdminClubEventResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseAdminClubRequestResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["AdminClubRequestResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseAdminClubStatisticsResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["AdminClubStatisticsResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseClubActivityLeaderboardResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ClubActivityLeaderboardResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseClubActivityResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ClubActivityResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseClubDetailResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ClubDetailResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseClubEventResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ClubEventResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseClubMemberResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ClubMemberResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseClubPostResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ClubPostResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseClubRequestResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ClubRequestResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseClubScheduleResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ClubScheduleResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseClubStatisticsResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ClubStatisticsResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseFlaggedEventRunResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["FlaggedEventRunResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseInvitationResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["InvitationResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseJoinClubResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["JoinClubResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseJoinRequestResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["JoinRequestResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseJsonNode: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["JsonNode"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseLeaderboardResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["LeaderboardResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseListClubEventResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ClubEventResponse"][];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseListClubScheduleResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ClubScheduleResponse"][];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseListClubSuggestionResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ClubSuggestionResponse"][];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseListEventRunResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["EventRunResponse"][];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseListFlaggedEventRunResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["FlaggedEventRunResponse"][];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseObject: {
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
        ApiResponsePageResponseAdminClubEventResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseAdminClubEventResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseAdminClubRequestResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseAdminClubRequestResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseAdminClubSummaryResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseAdminClubSummaryResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseClubActivityResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseClubActivityResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseClubEventResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseClubEventResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseClubMemberResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseClubMemberResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseClubPostResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseClubPostResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseClubRequestResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseClubRequestResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseClubSummaryResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseClubSummaryResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseInvitationResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseInvitationResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseJoinRequestResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseJoinRequestResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseMyClubEventResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseMyClubEventResponse"];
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
        ApiResponseUserClubStatsResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["UserClubStatsResponse"];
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
        /** @description Duyệt hoặc từ chối */
        ApprovalRequest: {
            /**
             * @description APPROVE: duyệt; REJECT: từ chối (bắt buộc lý do)
             * @example REJECT
             * @enum {string}
             */
            action: "APPROVE" | "REJECT";
            /**
             * @description Lý do từ chối, gửi kèm thông báo
             * @example Tên câu lạc bộ chưa phù hợp
             */
            reason?: string;
        };
        ChangeRoleRequest: {
            /**
             * @description COLLABORATOR hoặc MEMBER; chuyển Leader dùng /transfer-leadership
             * @example COLLABORATOR
             * @enum {string}
             */
            role: "MEMBER" | "COLLABORATOR" | "LEADER";
        };
        ClubActivityLeaderboardResponse: {
            entries?: components["schemas"]["LeaderboardEntry"][];
            /** Format: date */
            from?: string;
            /** @description WEEK hoặc MONTH */
            period?: string;
            /**
             * Format: date
             * @description Ngày cuối của kỳ (tính cả ngày này)
             */
            to?: string;
            /** Format: int64 */
            totalDistanceMeters?: number;
            /** Format: int64 */
            totalDurationSeconds?: number;
            /** Format: int64 */
            totalRuns?: number;
        };
        ClubActivityResponse: {
            /** Format: int32 */
            averagePaceSecondsPerKm?: number;
            clubId?: string;
            /** Format: date-time */
            createdAt?: string;
            /** @description Người xem xóa được (của mình, hoặc Leader / Collaborator) */
            deletable?: boolean;
            /** Format: int64 */
            distanceMeters?: number;
            /** Format: int64 */
            durationSeconds?: number;
            /** Format: int64 */
            id?: number;
            /** @description Đường đã chạy, Google encoded polyline (có thể rỗng) */
            polyline?: string;
            runId?: string;
            /** Format: date-time */
            startedAt?: string;
            title?: string;
            user?: components["schemas"]["UserSummaryResponse"];
        };
        /** @description Thông tin công khai của câu lạc bộ (người ngoài cũng xem được) */
        ClubDetailResponse: {
            avatarUrl?: string;
            /** @example CLB0001 */
            clubCode?: string;
            /** @description Cắt còn 200 ký tự trong danh sách; đầy đủ ở chi tiết */
            description?: string;
            /** Format: date-time */
            foundedAt?: string;
            /** Format: uuid */
            id?: string;
            leader?: components["schemas"]["UserSummaryResponse"];
            /** @description Người đang xem có phải thành viên không */
            member?: boolean;
            /** Format: int32 */
            memberCount?: number;
            /**
             * @description Vai trò của người đang xem; null nếu không phải thành viên
             * @enum {string}
             */
            myRole?: "MEMBER" | "COLLABORATOR" | "LEADER";
            /** @enum {string} */
            myStatus?: "NONE" | "MEMBER" | "JOIN_REQUESTED" | "INVITED";
            name?: string;
            /** Format: int32 */
            publishedEventCount?: number;
            /** @enum {string} */
            visibility?: "PUBLIC" | "PRIVATE";
        };
        ClubEventRequest: {
            /** @description Ảnh bìa trong thư mục doan2026/clubs/{clubId}/events; đi cặp với coverUrl */
            coverPublicId?: string;
            coverUrl?: string;
            description: string;
            /**
             * Format: date-time
             * @description Sự kiện dài từ 1 giờ đến 90 ngày
             * @example 2026-11-30T16:59:59Z
             */
            endAt: string;
            /**
             * Format: int32
             * @description Giới hạn số người tham gia (tùy chọn)
             * @example 100
             */
            maxParticipants?: number;
            /** @example Thử thách 100 km tháng 11 */
            name: string;
            /**
             * Format: date-time
             * @description Phải ở tương lai, tối đa 180 ngày tới (UTC)
             * @example 2026-11-10T00:00:00Z
             */
            startAt: string;
            /**
             * Format: int32
             * @description Bắt buộc với FASTEST_TIME (1000-100000 m), phải để trống với DISTANCE_CHALLENGE
             * @example 5000
             */
            targetDistanceMeters?: number;
            /**
             * @description DISTANCE_CHALLENGE: chạy nhiều km nhất; FASTEST_TIME: chạy targetDistanceMeters nhanh nhất
             * @enum {string}
             */
            type: "DISTANCE_CHALLENGE" | "FASTEST_TIME";
        };
        /** @description Sự kiện của câu lạc bộ. Thời gian dạng UTC */
        ClubEventResponse: {
            /** Format: uuid */
            clubId?: string;
            clubName?: string;
            coverUrl?: string;
            /** Format: date-time */
            createdAt?: string;
            creator?: components["schemas"]["UserSummaryResponse"];
            description?: string;
            /** Format: date-time */
            endAt?: string;
            /** Format: uuid */
            id?: string;
            /** @description Người đang xem đã tham gia chưa */
            joined?: boolean;
            /** Format: int32 */
            maxParticipants?: number;
            name?: string;
            /** Format: int32 */
            participantCount?: number;
            /**
             * Format: date-time
             * @description Đang tạm dừng từ lúc này (null = không tạm dừng)
             */
            pausedAt?: string;
            /**
             * @description Tính từ thời gian: UPCOMING, ONGOING, ENDED
             * @enum {string}
             */
            phase?: "UPCOMING" | "ONGOING" | "ENDED";
            /** Format: date-time */
            publishedAt?: string;
            reviewedBy?: components["schemas"]["UserSummaryResponse"];
            /** Format: date-time */
            startAt?: string;
            /** @enum {string} */
            status?: "PENDING_APPROVAL" | "PUBLISHED" | "REJECTED" | "CANCELLED" | "EXPIRED";
            /** @description Lý do từ chối / hủy */
            statusReason?: string;
            /**
             * Format: int32
             * @description Chỉ có với FASTEST_TIME
             */
            targetDistanceMeters?: number;
            /** @enum {string} */
            type?: "DISTANCE_CHALLENGE" | "FASTEST_TIME";
        };
        /** @description Một thành viên của câu lạc bộ */
        ClubMemberResponse: {
            /** Format: date-time */
            joinedAt?: string;
            /** Format: int64 */
            memberId?: number;
            /** @enum {string} */
            role?: "MEMBER" | "COLLABORATOR" | "LEADER";
            user?: components["schemas"]["UserSummaryResponse"];
        };
        ClubPostRequest: {
            content: string;
            /** @description Ảnh trong thư mục doan2026/clubs/{clubId}/posts; đi cặp với imageUrl */
            imagePublicId?: string;
            imageUrl?: string;
            /**
             * @description Gửi thông báo cho mọi thành viên; chỉ dùng khi tạo
             * @default false
             */
            notifyMembers: boolean;
            /**
             * @description Ghim lên đầu (tối đa 3 bài)
             * @default false
             */
            pinned: boolean;
            /** @example Lịch chạy tuần này */
            title: string;
        };
        /** @description Bài đăng ở mục Hoạt động của câu lạc bộ */
        ClubPostResponse: {
            author?: components["schemas"]["UserSummaryResponse"];
            /** Format: uuid */
            clubId?: string;
            content?: string;
            /** Format: date-time */
            createdAt?: string;
            /** @description Người đang xem sửa/xóa được bài này (Collaborator trở lên) */
            editable?: boolean;
            /** Format: int64 */
            id?: number;
            imageUrl?: string;
            pinned?: boolean;
            title?: string;
            /** Format: date-time */
            updatedAt?: string;
        };
        /** @description Yêu cầu tạo câu lạc bộ */
        ClubRequestResponse: {
            avatarUrl?: string;
            /**
             * Format: uuid
             * @description CLB được tạo khi yêu cầu được duyệt
             */
            clubId?: string;
            /** Format: date-time */
            createdAt?: string;
            description?: string;
            /** Format: uuid */
            id?: string;
            name?: string;
            rejectReason?: string;
            /** Format: date-time */
            reviewedAt?: string;
            /** @enum {string} */
            status?: "PENDING" | "APPROVED" | "REJECTED" | "CANCELLED";
            /** @enum {string} */
            visibility?: "PUBLIC" | "PRIVATE";
        };
        ClubScheduleRequest: {
            /** @default true */
            active: boolean;
            /**
             * Format: int32
             * @description 1 = Thứ Hai ... 7 = Chủ Nhật
             * @example 6
             */
            dayOfWeek: number;
            /** Format: int32 */
            durationMinutes: number;
            /**
             * Format: double
             * @description Đi cặp với longitude
             * @example 21.0285
             */
            latitude?: number;
            /** @example Cổng Nhà hát lớn */
            locationName: string;
            /**
             * Format: double
             * @example 105.8542
             */
            longitude?: number;
            note?: string;
            /**
             * @description Giờ bắt đầu theo giờ Việt Nam, dạng HH:mm
             * @example 05:30
             */
            startTime: string;
            /** @example Chạy sáng hồ Tây */
            title: string;
        };
        /** @description Buổi tập chung lặp lại hằng tuần */
        ClubScheduleResponse: {
            active?: boolean;
            /**
             * Format: int32
             * @description 1 = Thứ Hai ... 7 = Chủ Nhật
             */
            dayOfWeek?: number;
            /** Format: int32 */
            durationMinutes?: number;
            /** Format: int64 */
            id?: number;
            /** Format: double */
            latitude?: number;
            locationName?: string;
            /** Format: double */
            longitude?: number;
            /**
             * Format: date-time
             * @description Lần diễn ra kế tiếp (UTC, tính theo giờ Việt Nam); null nếu đã tắt
             */
            nextOccurrenceAt?: string;
            note?: string;
            /**
             * @description Giờ Việt Nam
             * @example 05:30
             */
            startTime?: string;
            title?: string;
        };
        /** @description Thống kê một câu lạc bộ */
        ClubStatisticsResponse: {
            /** Format: date-time */
            foundedAt?: string;
            /** Format: int32 */
            memberCount?: number;
            /** @description 6 tháng gần nhất (giờ Việt Nam), chỉ đếm thành viên còn trong CLB */
            newMembersByMonth?: components["schemas"]["MonthlyCountResponse"][];
            /** Format: int64 */
            newMembersLast30Days?: number;
            /** Format: int64 */
            ongoingEventCount?: number;
            /**
             * @description % thành viên hiện tại từng tham gia ít nhất một sự kiện đã đăng; 0 khi chưa có sự kiện
             * @example 75
             */
            participationRate?: number;
            /** Format: int32 */
            publishedEventCount?: number;
            /** @description Luôn đủ LEADER, COLLABORATOR, MEMBER */
            roleCounts?: {
                [key: string]: number;
            };
            /** @description Tối đa 5 người chạy nhiều nhất trong các sự kiện của CLB 30 ngày qua */
            topRunnersLast30Days?: components["schemas"]["TopRunnerResponse"][];
            /** Format: int64 */
            totalEventDistanceMeters?: number;
            /** Format: int64 */
            upcomingEventCount?: number;
        };
        /** @description Tạm khóa hoặc mở khóa CLB */
        ClubStatusRequest: {
            /**
             * @description SUSPEND: tạm khóa (bắt buộc lý do); REACTIVATE: mở khóa
             * @example SUSPEND
             * @enum {string}
             */
            action: "SUSPEND" | "REACTIVATE";
            /** @example Câu lạc bộ đăng nội dung không phù hợp */
            reason?: string;
        };
        /** @description Câu lạc bộ được gợi ý (chỉ thông tin công khai) */
        ClubSuggestionResponse: {
            avatarUrl?: string;
            /** @description Cắt còn 200 ký tự */
            description?: string;
            /** Format: int32 */
            friendCount?: number;
            /** Format: uuid */
            id?: string;
            name?: string;
            participationRate?: number;
            /** Format: int32 */
            publishedEventCount?: number;
            /** @description FRIENDS: có bạn bè là thành viên; ACTIVE: hoạt động nhiều gần đây; POPULAR: CLB công khai đông người */
            reason?: string;
            /** @description Tối đa 3 người bạn là thành viên */
            sampleFriends?: components["schemas"]["UserSummaryResponse"][];
            /** @enum {string} */
            visibility?: "PUBLIC" | "PRIVATE";
        };
        /** @description Câu lạc bộ trong danh sách */
        ClubSummaryResponse: {
            avatarUrl?: string;
            /** @example CLB0001 */
            clubCode?: string;
            /** @description Cắt còn 200 ký tự trong danh sách; đầy đủ ở chi tiết */
            description?: string;
            /** Format: date-time */
            foundedAt?: string;
            /** Format: uuid */
            id?: string;
            /** Format: int32 */
            memberCount?: number;
            /**
             * @description Vai trò của người đang xem; null nếu không phải thành viên
             * @enum {string}
             */
            myRole?: "MEMBER" | "COLLABORATOR" | "LEADER";
            /** @enum {string} */
            myStatus?: "NONE" | "MEMBER" | "JOIN_REQUESTED" | "INVITED";
            name?: string;
            /** Format: int32 */
            publishedEventCount?: number;
            /** @enum {string} */
            visibility?: "PUBLIC" | "PRIVATE";
        };
        CreateClubRequestRequest: {
            /** @description Upload trước bằng /clubs/requests/avatar/signature; đi cặp với avatarUrl */
            avatarPublicId?: string;
            avatarUrl?: string;
            /** @description Bạn bè mời làm cộng tác viên (tối đa 5). CLB được duyệt thì mỗi người nhận lời mời vai trò COLLABORATOR; chấp nhận mới vào CLB. */
            collaboratorIds?: string[];
            description: string;
            /** @example Hà Nội Runners */
            name: string;
            /** @enum {string} */
            visibility: "PUBLIC" | "PRIVATE";
        };
        DeleteClubRequest: {
            /** @description Nhập lại đúng tên CLB (không phân biệt hoa thường) để xác nhận */
            confirmName: string;
        };
        /** @description Buổi chạy đã được tính vào sự kiện */
        EventRunResponse: {
            counted?: boolean;
            /** Format: int64 */
            distanceMeters?: number;
            /** Format: int64 */
            durationSeconds?: number;
            /** Format: date-time */
            endedAt?: string;
            /**
             * Format: int32
             * @description FASTEST_TIME: thời gian ước tính cho quãng đường mục tiêu; null nếu buổi chạy ngắn hơn mục tiêu
             */
            estimatedSeconds?: number;
            flagged?: boolean;
            /** @enum {string} */
            integrityStatus?: "CLEAN" | "SUSPECTED" | "CLEARED" | "CONFIRMED_CHEAT";
            /** Format: uuid */
            runId?: string;
            /** Format: date-time */
            startedAt?: string;
        };
        /** @description Leader/Collaborator xem xét buổi chạy bị gắn cờ trong sự kiện */
        EventRunReviewRequest: {
            /**
             * @description ACCEPT: bỏ cờ trong sự kiện này; DISQUALIFY: loại khỏi sự kiện này
             * @example DISQUALIFY
             * @enum {string}
             */
            decision: "ACCEPT" | "DISQUALIFY";
            /** @description Lý do, gửi kèm thông báo cho người chạy khi DISQUALIFY */
            note?: string;
        };
        /** @description Buổi chạy bị gắn cờ (hoặc đã được xem xét) trong sự kiện */
        FlaggedEventRunResponse: {
            /** @description Buổi chạy còn được tính trong sự kiện */
            counted?: boolean;
            /** Format: int64 */
            distanceMeters?: number;
            /** Format: int64 */
            durationSeconds?: number;
            /** Format: date-time */
            endedAt?: string;
            integrityReasons?: string[];
            /**
             * @description Trạng thái toàn hệ thống theo Running: SUSPECTED | CLEARED | CONFIRMED_CHEAT
             * @enum {string}
             */
            integrityStatus?: "CLEAN" | "SUSPECTED" | "CLEARED" | "CONFIRMED_CHEAT";
            /**
             * @description Kết quả xem xét trong sự kiện này (null nếu chưa xem xét)
             * @enum {string}
             */
            reviewDecision?: "ACCEPT" | "DISQUALIFY";
            /** Format: date-time */
            reviewedAt?: string;
            /** Format: uuid */
            reviewedBy?: string;
            reviewNote?: string;
            /** Format: uuid */
            runId?: string;
            /** Format: date-time */
            startedAt?: string;
            user?: components["schemas"]["UserSummaryResponse"];
        };
        /** @description Lời mời vào câu lạc bộ */
        InvitationResponse: {
            club?: components["schemas"]["ClubSummaryResponse"];
            /** Format: date-time */
            createdAt?: string;
            /** Format: date-time */
            expiresAt?: string;
            /** Format: int64 */
            id?: number;
            invitee?: components["schemas"]["UserSummaryResponse"];
            inviter?: components["schemas"]["UserSummaryResponse"];
            /** Format: date-time */
            respondedAt?: string;
            /**
             * @description Vai trò khi chấp nhận: MEMBER hoặc COLLABORATOR (mời làm cộng tác viên lúc tạo CLB)
             * @enum {string}
             */
            role?: "MEMBER" | "COLLABORATOR" | "LEADER";
            /**
             * @description Lời mời đã quá hạn hiển thị EXPIRED kể cả khi job chưa quét
             * @enum {string}
             */
            status?: "PENDING" | "ACCEPTED" | "DECLINED" | "REVOKED" | "EXPIRED";
        };
        InviteMemberRequest: {
            /**
             * Format: uuid
             * @description Bạn bè của người mời (kiểm tra bên Social)
             */
            inviteeId: string;
        };
        JoinClubRequest: {
            /** @description Lời nhắn gửi kèm yêu cầu tham gia CLB riêng tư (tùy chọn) */
            message?: string;
        };
        JoinClubResponse: {
            /**
             * Format: int64
             * @description Có khi status = JOIN_REQUESTED
             */
            joinRequestId?: number;
            member?: components["schemas"]["ClubMemberResponse"];
            /**
             * @description MEMBER: đã vào CLB; JOIN_REQUESTED: CLB riêng tư, chờ duyệt
             * @enum {string}
             */
            status?: "NONE" | "MEMBER" | "JOIN_REQUESTED" | "INVITED";
        };
        /** @description Yêu cầu tham gia câu lạc bộ riêng tư */
        JoinRequestResponse: {
            /** Format: uuid */
            clubId?: string;
            /** Format: date-time */
            createdAt?: string;
            /** Format: int64 */
            id?: number;
            message?: string;
            /** Format: date-time */
            reviewedAt?: string;
            reviewedBy?: components["schemas"]["UserSummaryResponse"];
            /** @enum {string} */
            status?: "PENDING" | "APPROVED" | "REJECTED" | "CANCELLED";
            user?: components["schemas"]["UserSummaryResponse"];
        };
        JsonNode: Record<string, never>;
        LeaderboardEntry: {
            /** Format: int64 */
            distanceMeters?: number;
            /** Format: int64 */
            durationSeconds?: number;
            /** Format: int32 */
            rank?: number;
            /** Format: int64 */
            runCount?: number;
            user?: components["schemas"]["UserSummaryResponse"];
        };
        /** @description Một dòng bảng xếp hạng */
        LeaderboardEntryResponse: {
            /**
             * Format: date-time
             * @description Lúc đạt thành tích hiện tại; cùng hạng thì ai đạt trước đứng trên
             */
            achievedAt?: string;
            /**
             * Format: int32
             * @description FASTEST_TIME: thời gian ước tính theo nhịp trung bình của buổi chạy đủ quãng đường mục tiêu
             */
            bestTimeSeconds?: number;
            /** @description Có buổi chạy được tính đang bị gắn cờ nghi gian lận (vẫn xếp hạng như thường) */
            flagged?: boolean;
            /** @description Mã lý do của các buổi bị gắn cờ, ví dụ SUSTAINED_HIGH_SPEED */
            flagReasons?: string[];
            /**
             * Format: int32
             * @description Cùng thành tích thì cùng hạng; null nếu chưa có thành tích
             */
            rank?: number;
            /** Format: int32 */
            runCount?: number;
            /** Format: int64 */
            totalDistanceMeters?: number;
            user?: components["schemas"]["UserSummaryResponse"];
        };
        /** @description Bảng xếp hạng của một sự kiện */
        LeaderboardResponse: {
            entries?: components["schemas"]["PageResponseLeaderboardEntryResponse"];
            /** Format: uuid */
            eventId?: string;
            me?: components["schemas"]["LeaderboardEntryResponse"];
            /** Format: int32 */
            participantCount?: number;
            /** @enum {string} */
            phase?: "UPCOMING" | "ONGOING" | "ENDED";
            /** Format: int32 */
            targetDistanceMeters?: number;
            /** @enum {string} */
            type?: "DISTANCE_CHALLENGE" | "FASTEST_TIME";
        };
        /** @description 6 tháng gần nhất (giờ Việt Nam), chỉ đếm thành viên còn trong CLB */
        MonthlyCountResponse: {
            /** Format: int64 */
            count?: number;
            /**
             * @description Tháng theo giờ Việt Nam
             * @example 2026-10
             */
            month?: string;
        };
        /** @description Sự kiện mình đã tham gia kèm thành tích hiện tại */
        MyClubEventResponse: {
            /** Format: uuid */
            clubId?: string;
            clubName?: string;
            coverUrl?: string;
            /** Format: date-time */
            createdAt?: string;
            creator?: components["schemas"]["UserSummaryResponse"];
            description?: string;
            /** Format: date-time */
            endAt?: string;
            /** Format: uuid */
            id?: string;
            /** @description Người đang xem đã tham gia chưa */
            joined?: boolean;
            /** Format: int32 */
            maxParticipants?: number;
            /**
             * Format: int32
             * @description FASTEST_TIME: thời gian tốt nhất (ước tính theo nhịp trung bình)
             */
            myBestTimeSeconds?: number;
            /**
             * Format: int32
             * @description Thứ hạng hiện tại; null nếu chưa có thành tích
             */
            myRank?: number;
            /** Format: int64 */
            myTotalDistanceMeters?: number;
            name?: string;
            /** Format: int32 */
            participantCount?: number;
            /**
             * Format: date-time
             * @description Đang tạm dừng từ lúc này (null = không tạm dừng)
             */
            pausedAt?: string;
            /**
             * @description Tính từ thời gian: UPCOMING, ONGOING, ENDED
             * @enum {string}
             */
            phase?: "UPCOMING" | "ONGOING" | "ENDED";
            /** Format: date-time */
            publishedAt?: string;
            reviewedBy?: components["schemas"]["UserSummaryResponse"];
            /** Format: date-time */
            startAt?: string;
            /** @enum {string} */
            status?: "PENDING_APPROVAL" | "PUBLISHED" | "REJECTED" | "CANCELLED" | "EXPIRED";
            /** @description Lý do từ chối / hủy */
            statusReason?: string;
            /**
             * Format: int32
             * @description Chỉ có với FASTEST_TIME
             */
            targetDistanceMeters?: number;
            /** @enum {string} */
            type?: "DISTANCE_CHALLENGE" | "FASTEST_TIME";
        };
        PageResponseAdminClubEventResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["AdminClubEventResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseAdminClubRequestResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["AdminClubRequestResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseAdminClubSummaryResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["AdminClubSummaryResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseClubActivityResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["ClubActivityResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseClubEventResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["ClubEventResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseClubMemberResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["ClubMemberResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseClubPostResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["ClubPostResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseClubRequestResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["ClubRequestResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseClubSummaryResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["ClubSummaryResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseInvitationResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["InvitationResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseJoinRequestResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["JoinRequestResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseLeaderboardEntryResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["LeaderboardEntryResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseMyClubEventResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["MyClubEventResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        /** @description Lý do của thao tác (bắt buộc để lưu vết) */
        ReasonRequest: {
            /**
             * @description Lý do
             * @example Vi phạm quy định sử dụng
             */
            reason: string;
        };
        /** @description Trả lời lời mời */
        RespondRequest: {
            /**
             * @description ACCEPT: vào CLB; DECLINE: từ chối
             * @example ACCEPT
             * @enum {string}
             */
            action: "ACCEPT" | "DECLINE";
        };
        /** @description Chia sẻ một buổi chạy đã kết thúc của mình lên CLB */
        ShareActivityRequest: {
            runId: string;
            /**
             * @description Tiêu đề hiển thị (vd. "Chạy buổi sáng"); bỏ trống thì đặt theo giờ bắt đầu
             * @example Morning Run
             */
            title?: string;
        };
        /** @description Tối đa 5 người chạy nhiều nhất trong các sự kiện của CLB 30 ngày qua */
        TopRunnerResponse: {
            /** Format: int64 */
            distanceMeters?: number;
            /** Format: int32 */
            runCount?: number;
            user?: components["schemas"]["UserSummaryResponse"];
        };
        TransferLeadershipRequest: {
            /** Format: uuid */
            newLeaderId: string;
        };
        UpdateClubRequest: {
            /** @description Ảnh trong thư mục doan2026/clubs/{clubId}; chuỗi rỗng (cùng avatarUrl) = xóa avatar */
            avatarPublicId?: string;
            avatarUrl?: string;
            description?: string;
            name?: string;
            /** @enum {string} */
            visibility?: "PUBLIC" | "PRIVATE";
        };
        /** @description Xin chữ ký upload ảnh lên Cloudinary */
        UploadSignatureRequest: {
            /**
             * Format: uuid
             * @description CLB của ảnh; bắt buộc trừ CLUB_REQUEST_AVATAR
             */
            clubId?: string;
            /**
             * @description CLUB_REQUEST_AVATAR, CLUB_AVATAR, EVENT_COVER hoặc POST_IMAGE
             * @example POST_IMAGE
             * @enum {string}
             */
            purpose: "CLUB_REQUEST_AVATAR" | "CLUB_AVATAR" | "EVENT_COVER" | "POST_IMAGE";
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
        UserClubStatsResponse: {
            /**
             * Format: int64
             * @description Số CLB đang hoạt động người này tham gia
             */
            joinedClubCount?: number;
            /**
             * Format: int64
             * @description Số CLB đang hoạt động người này làm Leader
             */
            ledClubCount?: number;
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
    list_2: {
        parameters: {
            query?: {
                direction?: string;
                keyword?: string;
                maxMembers?: number;
                minMembers?: number;
                page?: number;
                size?: number;
                /** @description foundedAt (mặc định), memberCount, name, publishedEventCount */
                sortBy?: string;
                status?: "ACTIVE" | "SUSPENDED" | "DELETED";
                visibility?: "PUBLIC" | "PRIVATE";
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
                    "*/*": components["schemas"]["ApiResponsePageResponseAdminClubSummaryResponse"];
                };
            };
        };
    };
    detail_2: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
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
                    "*/*": components["schemas"]["ApiResponseAdminClubDetailResponse"];
                };
            };
        };
    };
    delete_2: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ReasonRequest"];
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
    changeStatus: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ClubStatusRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAdminClubDetailResponse"];
                };
            };
        };
    };
    list_4: {
        parameters: {
            query?: {
                clubId?: string;
                keyword?: string;
                page?: number;
                phase?: "UPCOMING" | "ONGOING" | "ENDED";
                size?: number;
                status?: "PENDING_APPROVAL" | "PUBLISHED" | "REJECTED" | "CANCELLED" | "EXPIRED";
                type?: "DISTANCE_CHALLENGE" | "FASTEST_TIME";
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
                    "*/*": components["schemas"]["ApiResponsePageResponseAdminClubEventResponse"];
                };
            };
        };
    };
    cancel_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                eventId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ReasonRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAdminClubEventResponse"];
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
                status?: "PENDING" | "APPROVED" | "REJECTED" | "CANCELLED";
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
                    "*/*": components["schemas"]["ApiResponsePageResponseAdminClubRequestResponse"];
                };
            };
        };
    };
    detail_3: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                requestId: string;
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
                    "*/*": components["schemas"]["ApiResponseAdminClubRequestResponse"];
                };
            };
        };
    };
    review_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                requestId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ApprovalRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAdminClubRequestResponse"];
                };
            };
        };
    };
    statistics_1: {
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
                    "*/*": components["schemas"]["ApiResponseAdminClubStatisticsResponse"];
                };
            };
        };
    };
    detail: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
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
                    "*/*": components["schemas"]["ApiResponseClubDetailResponse"];
                };
            };
        };
    };
    delete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DeleteClubRequest"];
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
    update_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["UpdateClubRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseClubDetailResponse"];
                };
            };
        };
    };
    list_1: {
        parameters: {
            query?: {
                page?: number;
                size?: number;
            };
            header?: never;
            path: {
                clubId: string;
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
                    "*/*": components["schemas"]["ApiResponsePageResponseClubActivityResponse"];
                };
            };
        };
    };
    share: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ShareActivityRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseClubActivityResponse"];
                };
            };
        };
    };
    delete_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                activityId: number;
                clubId: string;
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
    leaderboard_1: {
        parameters: {
            query?: {
                date?: string;
                period?: string;
            };
            header?: never;
            path: {
                clubId: string;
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
                    "*/*": components["schemas"]["ApiResponseClubActivityLeaderboardResponse"];
                };
            };
        };
    };
    list: {
        parameters: {
            query?: {
                page?: number;
                phase?: "UPCOMING" | "ONGOING" | "ENDED";
                size?: number;
                status?: "PENDING_APPROVAL" | "PUBLISHED" | "REJECTED" | "CANCELLED" | "EXPIRED";
                type?: "DISTANCE_CHALLENGE" | "FASTEST_TIME";
            };
            header?: never;
            path: {
                clubId: string;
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
                    "*/*": components["schemas"]["ApiResponsePageResponseClubEventResponse"];
                };
            };
        };
    };
    create: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ClubEventRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseClubEventResponse"];
                };
            };
        };
    };
    detail_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                eventId: string;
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
                    "*/*": components["schemas"]["ApiResponseClubEventResponse"];
                };
            };
        };
    };
    update: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                eventId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ClubEventRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseClubEventResponse"];
                };
            };
        };
    };
    review: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                eventId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ApprovalRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseClubEventResponse"];
                };
            };
        };
    };
    cancel: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                eventId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ReasonRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseClubEventResponse"];
                };
            };
        };
    };
    finish: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                eventId: string;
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
                    "*/*": components["schemas"]["ApiResponseClubEventResponse"];
                };
            };
        };
    };
    flaggedRuns: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                eventId: string;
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
                    "*/*": components["schemas"]["ApiResponseListFlaggedEventRunResponse"];
                };
            };
        };
    };
    join_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                eventId: string;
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
                    "*/*": components["schemas"]["ApiResponseClubEventResponse"];
                };
            };
        };
    };
    leave_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                eventId: string;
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
    leaderboard: {
        parameters: {
            query?: {
                page?: number;
                size?: number;
            };
            header?: never;
            path: {
                clubId: string;
                eventId: string;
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
                    "*/*": components["schemas"]["ApiResponseLeaderboardResponse"];
                };
            };
        };
    };
    myRuns: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                eventId: string;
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
                    "*/*": components["schemas"]["ApiResponseListEventRunResponse"];
                };
            };
        };
    };
    pause: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                eventId: string;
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
                    "*/*": components["schemas"]["ApiResponseClubEventResponse"];
                };
            };
        };
    };
    resume: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                eventId: string;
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
                    "*/*": components["schemas"]["ApiResponseClubEventResponse"];
                };
            };
        };
    };
    reviewRun: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                eventId: string;
                runId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["EventRunReviewRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseFlaggedEventRunResponse"];
                };
            };
        };
    };
    runTrack: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                eventId: string;
                runId: string;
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
                    "*/*": components["schemas"]["ApiResponseJsonNode"];
                };
            };
        };
    };
    clubInvitations: {
        parameters: {
            query?: {
                page?: number;
                size?: number;
                status?: "PENDING" | "ACCEPTED" | "DECLINED" | "REVOKED" | "EXPIRED";
            };
            header?: never;
            path: {
                clubId: string;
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
                    "*/*": components["schemas"]["ApiResponsePageResponseInvitationResponse"];
                };
            };
        };
    };
    invite: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["InviteMemberRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseInvitationResponse"];
                };
            };
        };
    };
    revoke: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                invitationId: number;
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
                    "*/*": components["schemas"]["ApiResponseInvitationResponse"];
                };
            };
        };
    };
    join: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
            };
            cookie?: never;
        };
        requestBody?: {
            content: {
                "application/json": components["schemas"]["JoinClubRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseJoinClubResponse"];
                };
            };
        };
    };
    joinRequests: {
        parameters: {
            query?: {
                page?: number;
                size?: number;
                status?: "PENDING" | "APPROVED" | "REJECTED" | "CANCELLED";
            };
            header?: never;
            path: {
                clubId: string;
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
                    "*/*": components["schemas"]["ApiResponsePageResponseJoinRequestResponse"];
                };
            };
        };
    };
    reviewJoinRequest: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                requestId: number;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ApprovalRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseJoinRequestResponse"];
                };
            };
        };
    };
    cancelMyJoinRequest: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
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
                    "*/*": components["schemas"]["ApiResponseJoinRequestResponse"];
                };
            };
        };
    };
    leave: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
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
    members: {
        parameters: {
            query?: {
                keyword?: string;
                page?: number;
                role?: "MEMBER" | "COLLABORATOR" | "LEADER";
                size?: number;
            };
            header?: never;
            path: {
                clubId: string;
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
                    "*/*": components["schemas"]["ApiResponsePageResponseClubMemberResponse"];
                };
            };
        };
    };
    remove: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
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
    changeRole: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                userId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ChangeRoleRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseClubMemberResponse"];
                };
            };
        };
    };
    listPosts: {
        parameters: {
            query?: {
                page?: number;
                size?: number;
            };
            header?: never;
            path: {
                clubId: string;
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
                    "*/*": components["schemas"]["ApiResponsePageResponseClubPostResponse"];
                };
            };
        };
    };
    createPost: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ClubPostRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseClubPostResponse"];
                };
            };
        };
    };
    updatePost: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                postId: number;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ClubPostRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseClubPostResponse"];
                };
            };
        };
    };
    deletePost: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                postId: number;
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
    listSchedules: {
        parameters: {
            query?: {
                includeInactive?: boolean;
            };
            header?: never;
            path: {
                clubId: string;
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
                    "*/*": components["schemas"]["ApiResponseListClubScheduleResponse"];
                };
            };
        };
    };
    createSchedule: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ClubScheduleRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseClubScheduleResponse"];
                };
            };
        };
    };
    updateSchedule: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                scheduleId: number;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ClubScheduleRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseClubScheduleResponse"];
                };
            };
        };
    };
    deleteSchedule: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
                scheduleId: number;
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
    statistics: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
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
                    "*/*": components["schemas"]["ApiResponseClubStatisticsResponse"];
                };
            };
        };
    };
    transferLeadership: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                clubId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["TransferLeadershipRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseClubDetailResponse"];
                };
            };
        };
    };
    browse: {
        parameters: {
            query?: {
                from?: string;
                joined?: boolean;
                keyword?: string;
                page?: number;
                phase?: "UPCOMING" | "ONGOING" | "ENDED";
                size?: number;
                to?: string;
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
                    "*/*": components["schemas"]["ApiResponsePageResponseClubEventResponse"];
                };
            };
        };
    };
    highlights: {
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
                    "*/*": components["schemas"]["ApiResponseListClubEventResponse"];
                };
            };
        };
    };
    mine_2: {
        parameters: {
            query?: {
                page?: number;
                phase?: "UPCOMING" | "ONGOING" | "ENDED";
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
                    "*/*": components["schemas"]["ApiResponsePageResponseMyClubEventResponse"];
                };
            };
        };
    };
    respond: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                invitationId: number;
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
                    "*/*": components["schemas"]["ApiResponseObject"];
                };
            };
        };
    };
    received: {
        parameters: {
            query?: {
                page?: number;
                size?: number;
                status?: "PENDING" | "ACCEPTED" | "DECLINED" | "REVOKED" | "EXPIRED";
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
                    "*/*": components["schemas"]["ApiResponsePageResponseInvitationResponse"];
                };
            };
        };
    };
    mine_1: {
        parameters: {
            query?: {
                /** @description Tìm trong tên / mã CLB (lọc ở database, phân trang đúng) */
                keyword?: string;
                page?: number;
                role?: "MEMBER" | "COLLABORATOR" | "LEADER";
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
                    "*/*": components["schemas"]["ApiResponsePageResponseClubSummaryResponse"];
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
                "application/json": components["schemas"]["CreateClubRequestRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseClubRequestResponse"];
                };
            };
        };
    };
    cancel_2: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                requestId: string;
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
                    "*/*": components["schemas"]["ApiResponseClubRequestResponse"];
                };
            };
        };
    };
    mine: {
        parameters: {
            query?: {
                page?: number;
                size?: number;
                status?: "PENDING" | "APPROVED" | "REJECTED" | "CANCELLED";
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
                    "*/*": components["schemas"]["ApiResponsePageResponseClubRequestResponse"];
                };
            };
        };
    };
    search: {
        parameters: {
            query?: {
                direction?: string;
                /** @description true: chỉ CLB mình đã tham gia; false: chỉ CLB chưa tham gia; bỏ trống: tất cả */
                joined?: boolean;
                keyword?: string;
                maxMembers?: number;
                minMembers?: number;
                page?: number;
                size?: number;
                /** @description memberCount (mặc định), foundedAt, name, publishedEventCount */
                sortBy?: string;
                visibility?: "PUBLIC" | "PRIVATE";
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
                    "*/*": components["schemas"]["ApiResponsePageResponseClubSummaryResponse"];
                };
            };
        };
    };
    suggestions: {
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
                    "*/*": components["schemas"]["ApiResponseListClubSuggestionResponse"];
                };
            };
        };
    };
    uploadSignature: {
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
    userStats: {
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
                    "*/*": components["schemas"]["ApiResponseUserClubStatsResponse"];
                };
            };
        };
    };
}
