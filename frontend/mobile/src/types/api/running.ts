/**
 * File SINH TỰ ĐỘNG bằng `npm run gen:api` từ running.json. KHÔNG sửa tay.
 */

export interface paths {
    "/api/v1/admin/runs/{runId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Chi tiết buổi chạy để xem xét
         * @description Đường chạy (GeoJSON), các khoảng nghi ngờ (thời gian, tốc độ, nhịp tim, quãng đường) và các lần IMPOSSIBLE_TRAVEL của thiết bị quanh thời gian buổi chạy.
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
    "/api/v1/admin/runs/{runId}/integrity": {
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
         * Kết luận buổi chạy bị gắn cờ
         * @description CLEARED: bỏ cờ ở mọi nơi. CONFIRMED_CHEAT: loại khỏi mọi bảng xếp hạng CLB, trừ khỏi tổng quãng đường, không tính thống kê cá nhân. Người chạy nhận thông báo kết quả. Chỉ buổi đã kết thúc và từng bị gắn cờ (7015).
         */
        patch: operations["review"];
        trace?: never;
    };
    "/api/v1/admin/runs/flagged": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Buổi chạy bị gắn cờ nghi gian lận
         * @description Mới nhất trước. status mặc định SUSPECTED (CLEARED, CONFIRMED_CHEAT để xem đã xử lý); from/to lọc theo thời điểm bắt đầu; reason lọc theo mã lý do.
         */
        get: operations["flagged"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/runs/statistics": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Thống kê toàn hệ thống
         * @description Số buổi, quãng đường, buổi đang chạy, lý do kết thúc, số buổi 30 ngày qua theo ngày, cảnh báo nhịp tim và SOS 30 ngày qua, điểm đánh giá trung bình và phân bố 1–5 sao.
         */
        get: operations["statistics_2"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/runs": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lịch sử chạy
         * @description Các buổi đã kết thúc của tôi, mới nhất trước. Lọc theo thời điểm bắt đầu from–to (tùy chọn).
         */
        get: operations["history"];
        put?: never;
        /**
         * Bắt đầu buổi chạy
         * @description Chạy theo một tuyến đã gợi ý. Cần thiết bị đã ghép và đang ONLINE, đã nhập cân nặng. Lỗi: 7003 đang có buổi chưa kết thúc, 7005 chưa ghép thiết bị, 7006 thiết bị mất kết nối, 7007 thiếu cân nặng, 7008 không tìm thấy tuyến, 7009 service khác không phản hồi.
         */
        post: operations["start"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/runs/{runId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Chi tiết buổi chạy
         * @description Tóm tắt, tuyến, đường đã chạy (GeoJSON), thời gian từng km, dòng thời gian trạng thái. Buổi của người khác: 7001.
         */
        get: operations["detail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/runs/{runId}/heart-rate": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Biểu đồ nhịp tim
         * @description Ngưỡng, trung bình, tối đa, các mẫu (rút gọn tối đa 600 điểm) và các lần cảnh báo.
         */
        get: operations["heartRate"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/runs/{runId}/rating": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        /**
         * Đánh giá buổi chạy
         * @description 1–5 sao, tối đa 5 nhãn, nhận xét 500 ký tự. Tạo hoặc sửa trong 24 giờ sau khi kết thúc (quá hạn: 7012). Chỉ buổi đã kết thúc (7011).
         */
        put: operations["rate"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/runs/current": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Buổi chạy đang diễn ra
         * @description Gọi khi mở lại app: tuyến, số liệu hiện tại và toàn bộ đường đã chạy để vẽ lại. Không có buổi nào: 7002.
         */
        get: operations["current"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        /**
         * Lệnh trên buổi đang chạy
         * @description action = PAUSE: tạm dừng (thời gian tạm dừng không tính vào thời gian chạy; quãng đường đi trong lúc tạm dừng không được cộng). RESUME: tiếp tục (chỉ khi đang tạm dừng). Hai lệnh này trả RunSessionResponse. FINISH: lưu kết quả và trả tóm tắt để hiện popup; đủ 100 m và 60 giây thì tính vào thành tích (phát run.completed cho CLB và hồ sơ). DISCARD: hủy, không lưu lịch sử, không tính thành tích. Hai lệnh này trả RunSummaryResponse. Không có buổi nào: 7002; sai trạng thái: 7004. Thay POST /current/pause, /current/resume, /current/finish, /current/discard.
         */
        patch: operations["act"];
        trace?: never;
    };
    "/api/v1/runs/current/heart-rate-alerts/{alertId}/acknowledge": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Tắt cảnh báo nhịp tim
         * @description Bấm "Tắt" trong 10 giây (cộng 3 giây trễ mạng): tạm ngừng cảnh báo 2 phút, bộ đếm lần bỏ lỡ về 0. Cảnh báo đã kết thúc hoặc quá hạn: 7010.
         */
        post: operations["acknowledge"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/runs/home": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Trang chủ
         * @description Tổng quãng đường, số buổi, quãng đường tuần này (từ Thứ Hai), lần chạy gần nhất kèm bản đồ nhỏ. Chỉ tính buổi đủ điều kiện thành tích.
         */
        get: operations["home"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/runs/sos": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Gửi SOS
         * @description Social nhắn SMS kèm link Google Maps cho liên hệ khẩn cấp và báo cho bạn bè. Đang chạy thì dùng vị trí thiết bị; không chạy thì dùng vị trí điện thoại gửi kèm (nếu có). Bấm lại trong 60 giây trả SOS cũ (duplicate = true, HTTP 200), không gửi lần nữa. Báo đã an toàn: POST /api/v1/sos/alerts/{sosId}/resolve (Social).
         */
        post: operations["sos"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/runs/statistics": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Thống kê cá nhân
         * @description period = WEEK | MONTH | YEAR | ALL; date thuộc khoảng cần xem (mặc định hôm nay, giờ Việt Nam). Ô theo ngày (WEEK, MONTH) hoặc theo tháng (YEAR, ALL), đủ cả ô trống. Sai khoảng: 7013.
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
    "/api/v1/runs/users/{userId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lịch sử chạy của bạn bè
         * @description Như GET /runs (from, to, page, size, withTrack).
         */
        get: operations["history_1"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/runs/users/{userId}/{runId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Chi tiết buổi chạy của bạn bè
         * @description Như GET /runs/{runId}.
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
    "/api/v1/runs/users/{userId}/{runId}/heart-rate": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Nhịp tim buổi chạy của bạn bè
         * @description Như GET /runs/{runId}/heart-rate.
         */
        get: operations["heartRate_1"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/runs/users/{userId}/statistics": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Thống kê của bạn bè
         * @description Như GET /runs/statistics.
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
    "/internal/runs/{runId}/integrity": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Đường chạy và các khoảng nghi ngờ
         * @description club-service gọi cho leader/collaborator xem buổi chạy bị gắn cờ trong sự kiện của CLB, sau khi đã kiểm tra quyền. Không mở dữ liệu buổi chạy cho mọi thành viên.
         */
        get: operations["integrity"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/internal/runs/{runId}/share-summary": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Tóm tắt để chia sẻ trong chat
         * @description Cho Social: quãng đường, thời gian, nhịp độ, polyline (Google Encoded Polyline, tối đa 5 000 ký tự, rút gọn hình học khi dài). requesterId không phải chủ hoặc buổi chưa kết thúc: 7001.
         */
        get: operations["shareSummary"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/internal/runs/users/{userId}/pace-profile": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Tốc độ trung bình của người dùng
         * @description Cho Route đổi mục tiêu calo sang km: trung bình theo thời gian chạy của tối đa 10 buổi tính thành tích gần nhất dài từ 1 km. Chưa có thì averageSpeedKmh = null.
         */
        get: operations["paceProfile"];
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
        AdminFlaggedRunResponse: {
            counted?: boolean;
            /** Format: double */
            distanceMeters?: number;
            /** Format: date-time */
            finishedAt?: string;
            integrityReasons?: string[];
            /** @enum {string} */
            integrityStatus?: "CLEAN" | "SUSPECTED" | "CLEARED" | "CONFIRMED_CHEAT";
            /** Format: date-time */
            reviewedAt?: string;
            /** Format: uuid */
            reviewedBy?: string;
            /** Format: uuid */
            runId?: string;
            /** Format: date-time */
            startedAt?: string;
            /** @enum {string} */
            status?: "RUNNING" | "PAUSED" | "FINISHED" | "DISCARDED";
            /** Format: double */
            suspectedDistanceMeters?: number;
            suspectedRatio?: number;
            /** Format: uuid */
            userId?: string;
        };
        /** @description Thống kê toàn hệ thống cho admin */
        AdminRunStatisticsResponse: {
            /** Format: int64 */
            activeRunsNow?: number;
            /** @description OPEN: cảnh báo đang mở */
            alertOutcomesLast30Days?: {
                [key: string]: number;
            };
            /** Format: double */
            averageRating?: number;
            /** Format: int64 */
            countedRuns?: number;
            finishReasons?: {
                [key: string]: number;
            };
            flaggedRunsByReasonLast30Days?: {
                [key: string]: number;
            };
            /** Format: int64 */
            flaggedRunsLast30Days?: number;
            /** Format: int64 */
            heartRateAlertsLast30Days?: number;
            /** @description Đủ 1–5 */
            ratingDistribution?: {
                [key: string]: number;
            };
            runsLast30Days?: components["schemas"]["StatisticsBucketResponse"][];
            /** Format: int64 */
            sosLast30Days?: number;
            sosSourcesLast30Days?: {
                [key: string]: number;
            };
            /** Format: double */
            totalDistanceMeters?: number;
            /**
             * Format: int64
             * @description Buổi đã kết thúc
             */
            totalRuns?: number;
        };
        ApiResponseAdminRunStatisticsResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["AdminRunStatisticsResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseHeartRateAlertResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["HeartRateAlertResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseHeartRateSeriesResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["HeartRateSeriesResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseHomeSummaryResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["HomeSummaryResponse"];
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
        ApiResponsePaceProfileResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PaceProfileResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseAdminFlaggedRunResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseAdminFlaggedRunResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseRunSummaryResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseRunSummaryResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseRunDetailResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["RunDetailResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseRunIntegrityTrackResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["RunIntegrityTrackResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseRunRatingResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["RunRatingResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseRunSessionResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["RunSessionResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseRunStatisticsResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["RunStatisticsResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseShareSummaryResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ShareSummaryResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseSosResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["SosResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        /** @description Chỉ cho admin: các lần IMPOSSIBLE_TRAVEL của thiết bị quanh thời gian buổi chạy (±1 giờ), kể cả ngoài buổi chạy. Rỗng nếu Device Service không trả lời */
        DeviceAnomaly: {
            detail?: string;
            /** Format: date-time */
            detectedAt?: string;
            userId?: string;
        };
        /** @description Cảnh báo nhịp tim đang mở (app mở lại giữa lúc cảnh báo vẫn hiện đúng) */
        HeartRateAlertInfo: {
            /** Format: uuid */
            alertId?: string;
            /**
             * Format: int32
             * @description Lần thứ mấy liên tục
             */
            attempt?: number;
            /**
             * Format: date-time
             * @description Hết hạn bấm Tắt
             */
            deadline?: string;
        };
        /** @description Kết quả bấm Tắt cảnh báo */
        HeartRateAlertResponse: {
            /** Format: uuid */
            alertId?: string;
            /**
             * Format: date-time
             * @description Không cảnh báo nữa tới thời điểm này
             */
            mutedUntil?: string;
            /** @enum {string} */
            outcome?: "ACKNOWLEDGED" | "MISSED" | "RUN_ENDED";
        };
        /** @description Một lần cảnh báo nhịp tim */
        HeartRateAlertSummary: {
            /** Format: uuid */
            alertId?: string;
            /** Format: int32 */
            attempt?: number;
            /** Format: int32 */
            heartRate?: number;
            /**
             * @description Null nếu đang mở
             * @enum {string}
             */
            outcome?: "ACKNOWLEDGED" | "MISSED" | "RUN_ENDED";
            /** Format: date-time */
            startedAt?: string;
        };
        /** @description Một điểm nhịp tim */
        HeartRateSampleResponse: {
            /** Format: int32 */
            bpm?: number;
            /**
             * Format: int64
             * @description Giây kể từ lúc bắt đầu chạy
             */
            t?: number;
        };
        /** @description Biểu đồ nhịp tim của buổi chạy */
        HeartRateSeriesResponse: {
            alerts?: components["schemas"]["HeartRateAlertSummary"][];
            /** Format: int32 */
            average?: number;
            /** Format: int32 */
            max?: number;
            /** @description Rút gọn tối đa 600 điểm (trung bình theo nhóm thời gian) */
            samples?: components["schemas"]["HeartRateSampleResponse"][];
            /**
             * Format: int32
             * @description Ngưỡng cảnh báo của buổi chạy
             */
            threshold?: number;
        };
        /** @description Trang chủ: tổng thành tích và lần chạy gần nhất */
        HomeSummaryResponse: {
            lastRun?: components["schemas"]["LastRunResponse"];
            /**
             * Format: double
             * @description Tuần bắt đầu Thứ Hai, giờ Việt Nam
             */
            thisWeekDistanceMeters?: number;
            /** Format: double */
            totalDistanceMeters?: number;
            /** Format: int64 */
            totalRuns?: number;
        };
        /** @description Kết luận của admin cho buổi chạy bị gắn cờ */
        IntegrityReviewRequest: {
            /**
             * @example CONFIRMED_CHEAT
             * @enum {string}
             */
            decision: "CLEARED" | "CONFIRMED_CHEAT";
            note?: string;
        };
        /** @description Lần chạy gần nhất ở trang chủ */
        LastRunResponse: {
            /** Format: int64 */
            activeDurationSeconds?: number;
            /** Format: int32 */
            averageHeartRate?: number;
            /** Format: int32 */
            averagePaceSecondsPerKm?: number;
            /** Format: double */
            averageSpeedKmh?: number;
            /** Format: double */
            calories?: number;
            /** @description Tỉ lệ hoàn thành tuyến 0–1 */
            completionRatio?: number;
            /** @description Đủ 100 m và 60 giây mới tính vào thành tích */
            counted?: boolean;
            /** Format: double */
            distanceMeters?: number;
            /** Format: date-time */
            finishedAt?: string;
            /** @enum {string} */
            finishReason?: "MANUAL" | "AUTO_ARRIVED" | "AUTO_ABANDONED" | "ACCOUNT_DELETED";
            /** Format: uuid */
            id?: string;
            /** @description Mã lý do nghi ngờ: IMPOSSIBLE_TRAVEL, SUSTAINED_HIGH_SPEED, SPEED_HEART_RATE_MISMATCH, FREQUENT_JUMPS, UNREALISTIC_PACE */
            integrityReasons?: string[];
            /**
             * @description CLEAN | SUSPECTED (bị gắn cờ nghi gian lận, vẫn tính thành tích) | CLEARED | CONFIRMED_CHEAT
             * @enum {string}
             */
            integrityStatus?: "CLEAN" | "SUSPECTED" | "CLEARED" | "CONFIRMED_CHEAT";
            /** Format: int32 */
            maxHeartRate?: number;
            /** Format: double */
            maxSpeedKmh?: number;
            /** Format: uuid */
            routeId?: string;
            /** @enum {string} */
            routeType?: "LOOP" | "ONE_WAY";
            /** Format: date-time */
            startedAt?: string;
            /** @enum {string} */
            status?: "RUNNING" | "PAUSED" | "FINISHED" | "DISCARDED";
            /** @description GeoJSON LineString rút gọn tối đa 200 điểm để vẽ bản đồ nhỏ */
            trackPreview?: {
                [key: string]: Record<string, never>;
            };
        };
        /** @description Tọa độ */
        LatLng: {
            /** Format: double */
            lat?: number;
            /** Format: double */
            lng?: number;
        };
        /** @description Số liệu buổi chạy đẩy qua /user/queue/run-live mỗi 5 giây */
        LiveRunUpdate: {
            /**
             * Format: int64
             * @description Thời gian chạy, không tính lúc tạm dừng
             */
            activeDurationSeconds?: number;
            /**
             * @description MONITORING, ALERTING, COOLDOWN, MUTED, SOS_SENT
             * @enum {string}
             */
            alertPhase?: "MONITORING" | "ALERTING" | "COOLDOWN" | "MUTED" | "SOS_SENT";
            /**
             * Format: int32
             * @description Null khi chưa chạy được 50 m
             */
            averagePaceSecondsPerKm?: number;
            /** Format: double */
            averageSpeedKmh?: number;
            /** Format: double */
            calories?: number;
            /**
             * Format: int32
             * @description Số lần bỏ lỡ cảnh báo liên tục (5 lần thì tự gửi SOS)
             */
            consecutiveMisses?: number;
            /** Format: int32 */
            currentPaceSecondsPerKm?: number;
            /**
             * Format: double
             * @description Theo 30 giây gần nhất
             */
            currentSpeedKmh?: number;
            deviceConnected?: boolean;
            /** Format: double */
            distanceMeters?: number;
            /**
             * Format: double
             * @description Khoảng cách thẳng tới điểm cuối tuyến
             */
            distanceToFinishMeters?: number;
            /** Format: int32 */
            heartRate?: number;
            heartRateAlert?: components["schemas"]["HeartRateAlertInfo"];
            /**
             * Format: int32
             * @description Ngưỡng cảnh báo nhịp tim của buổi chạy
             */
            heartRateThreshold?: number;
            /**
             * @description Trạng thái nghi gian lận, để mở lại app vẫn thấy cảnh báo (CLEAN | SUSPECTED ...)
             * @enum {string}
             */
            integrityStatus?: "CLEAN" | "SUSPECTED" | "CLEARED" | "CONFIRMED_CHEAT";
            /**
             * Format: double
             * @description Vị trí hiện tại (theo thiết bị)
             */
            latitude?: number;
            /** Format: double */
            longitude?: number;
            /**
             * Format: double
             * @description 0–1: quãng đường đã chạy / quãng đường tuyến
             */
            progress?: number;
            /** Format: double */
            remainingMeters?: number;
            /** Format: uuid */
            runId?: string;
            /** Format: date-time */
            serverTime?: string;
            /** @enum {string} */
            status?: "RUNNING" | "PAUSED" | "FINISHED" | "DISCARDED";
        };
        /** @description Tốc độ trung bình của người dùng (Route đổi calo sang km) */
        PaceProfileResponse: {
            /**
             * Format: double
             * @description Null khi chưa có buổi chạy hợp lệ
             */
            averageSpeedKmh?: number;
            /** Format: int32 */
            sampleSize?: number;
        };
        PageResponseAdminFlaggedRunResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["AdminFlaggedRunResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseRunSummaryResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["RunSummaryResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        /** @description Lệnh trên buổi chạy hiện tại */
        RunActionRequest: {
            /**
             * @description PAUSE tạm dừng, RESUME tiếp tục, FINISH kết thúc và lưu, DISCARD hủy (không lưu lịch sử)
             * @example PAUSE
             * @enum {string}
             */
            action: "PAUSE" | "RESUME" | "FINISH" | "DISCARD";
        };
        /** @description Chi tiết buổi chạy: tóm tắt, tuyến, đường đã chạy, thời gian từng km, dòng thời gian trạng thái */
        RunDetailResponse: {
            /** Format: int64 */
            activeDurationSeconds?: number;
            /** Format: int32 */
            averageHeartRate?: number;
            /** Format: int32 */
            averagePaceSecondsPerKm?: number;
            /** Format: double */
            averageSpeedKmh?: number;
            /** Format: double */
            calories?: number;
            /** @description Tỉ lệ hoàn thành tuyến 0–1 */
            completionRatio?: number;
            /** @description Đủ 100 m và 60 giây mới tính vào thành tích */
            counted?: boolean;
            /** Format: double */
            distanceMeters?: number;
            /** Format: date-time */
            finishedAt?: string;
            /** @enum {string} */
            finishReason?: "MANUAL" | "AUTO_ARRIVED" | "AUTO_ABANDONED" | "ACCOUNT_DELETED";
            /** Format: uuid */
            id?: string;
            /** @description Mã lý do nghi ngờ: IMPOSSIBLE_TRAVEL, SUSTAINED_HIGH_SPEED, SPEED_HEART_RATE_MISMATCH, FREQUENT_JUMPS, UNREALISTIC_PACE */
            integrityReasons?: string[];
            /**
             * @description CLEAN | SUSPECTED (bị gắn cờ nghi gian lận, vẫn tính thành tích) | CLEARED | CONFIRMED_CHEAT
             * @enum {string}
             */
            integrityStatus?: "CLEAN" | "SUSPECTED" | "CLEARED" | "CONFIRMED_CHEAT";
            /** Format: int32 */
            maxHeartRate?: number;
            /** Format: double */
            maxSpeedKmh?: number;
            rating?: components["schemas"]["RunRatingResponse"];
            /** @description GeoJSON LineString của tuyến */
            routeGeometry?: {
                [key: string]: Record<string, never>;
            };
            /** Format: uuid */
            routeId?: string;
            /** @enum {string} */
            routeType?: "LOOP" | "ONE_WAY";
            splits?: components["schemas"]["SplitResponse"][];
            /** Format: date-time */
            startedAt?: string;
            /** @enum {string} */
            status?: "RUNNING" | "PAUSED" | "FINISHED" | "DISCARDED";
            statusTimeline?: components["schemas"]["StatusLogResponse"][];
            /** @description GeoJSON LineString đường đã chạy, null nếu không có GPS */
            trackGeometry?: {
                [key: string]: Record<string, never>;
            };
        };
        /** @description Một khoảng nghi ngờ của buổi chạy */
        RunIntegrityFlagResponse: {
            /** Format: double */
            avgHeartRate?: number;
            /** Format: double */
            avgSpeedKmh?: number;
            detail?: string;
            /**
             * Format: double
             * @description Quãng đường đã tính nằm trong khoảng nghi ngờ (m)
             */
            distanceMeters?: number;
            /** Format: date-time */
            endedAt?: string;
            /** Format: double */
            maxSpeedKmh?: number;
            /** @enum {string} */
            reason?: "IMPOSSIBLE_TRAVEL" | "SUSTAINED_HIGH_SPEED" | "SPEED_HEART_RATE_MISMATCH" | "FREQUENT_JUMPS" | "UNREALISTIC_PACE";
            /** Format: date-time */
            startedAt?: string;
        };
        RunIntegrityTrackResponse: {
            /** Format: int64 */
            activeDurationSeconds?: number;
            /** Format: int32 */
            averageHeartRate?: number;
            /** Format: double */
            averageSpeedKmh?: number;
            counted?: boolean;
            /** @description Chỉ cho admin: các lần IMPOSSIBLE_TRAVEL của thiết bị quanh thời gian buổi chạy (±1 giờ), kể cả ngoài buổi chạy. Rỗng nếu Device Service không trả lời */
            deviceAnomalies?: components["schemas"]["DeviceAnomaly"][];
            /** Format: uuid */
            deviceId?: string;
            /** Format: double */
            distanceMeters?: number;
            /** Format: date-time */
            finishedAt?: string;
            flags?: components["schemas"]["RunIntegrityFlagResponse"][];
            integrityReasons?: string[];
            /** @enum {string} */
            integrityStatus?: "CLEAN" | "SUSPECTED" | "CLEARED" | "CONFIRMED_CHEAT";
            /** Format: date-time */
            reviewedAt?: string;
            /** Format: uuid */
            reviewedBy?: string;
            reviewNote?: string;
            /** @description GeoJSON LineString tuyến được gợi ý */
            routeGeometry?: {
                [key: string]: Record<string, never>;
            };
            /** Format: uuid */
            runId?: string;
            /** Format: date-time */
            startedAt?: string;
            /** @enum {string} */
            status?: "RUNNING" | "PAUSED" | "FINISHED" | "DISCARDED";
            /** Format: double */
            suspectedDistanceMeters?: number;
            suspectedRatio?: number;
            /** @description GeoJSON LineString đường đã chạy */
            trackGeometry?: {
                [key: string]: Record<string, never>;
            };
            /** Format: uuid */
            userId?: string;
        };
        /** @description Đánh giá buổi chạy: sao, nhãn, nhận xét */
        RunRatingRequest: {
            comment?: string;
            /**
             * Format: int32
             * @description 1–5 sao
             */
            rating: number;
            /** @description Tối đa 5 nhãn, trùng thì bỏ */
            tags?: ("SCENIC" | "SAFE" | "QUIET" | "GOOD_SURFACE" | "WELL_LIT" | "SHADY" | "CROWDED" | "HEAVY_TRAFFIC" | "POLLUTED" | "POOR_SURFACE" | "DARK" | "CONFUSING_ROUTE")[];
        };
        /** @description Đánh giá buổi chạy */
        RunRatingResponse: {
            comment?: string;
            /**
             * Format: date-time
             * @description Sửa được tới thời điểm này (24 giờ sau khi kết thúc)
             */
            editableUntil?: string;
            /** Format: int32 */
            rating?: number;
            /** Format: uuid */
            runId?: string;
            tags?: ("SCENIC" | "SAFE" | "QUIET" | "GOOD_SURFACE" | "WELL_LIT" | "SHADY" | "CROWDED" | "HEAVY_TRAFFIC" | "POLLUTED" | "POOR_SURFACE" | "DARK" | "CONFUSING_ROUTE")[];
        };
        /** @description Buổi chạy đang diễn ra: tuyến, số liệu hiện tại và đường đã chạy */
        RunSessionResponse: {
            /** Format: uuid */
            id?: string;
            live?: components["schemas"]["LiveRunUpdate"];
            /** Format: int32 */
            routeDistanceMeters?: number;
            routeEnd?: components["schemas"]["LatLng"];
            /** @description GeoJSON LineString của tuyến */
            routeGeometry?: {
                [key: string]: Record<string, never>;
            };
            /** Format: uuid */
            routeId?: string;
            /** @enum {string} */
            routeType?: "LOOP" | "ONE_WAY";
            /** Format: date-time */
            startedAt?: string;
            /** @enum {string} */
            status?: "RUNNING" | "PAUSED" | "FINISHED" | "DISCARDED";
            /** @description Đường đã chạy (điểm được chấp nhận), rút gọn tối đa 2 000 điểm */
            track?: components["schemas"]["LatLng"][];
        };
        /** @description Thống kê cá nhân theo tuần, tháng, năm hoặc toàn bộ (chỉ buổi tính thành tích) */
        RunStatisticsResponse: {
            /** Format: int64 */
            activeDurationSeconds?: number;
            /** Format: double */
            averageSpeedKmh?: number;
            /**
             * Format: int32
             * @description Buổi ≥ 1 km có nhịp độ tốt nhất
             */
            bestPaceSecondsPerKm?: number;
            /** @description Đủ mọi ô kể cả ô trống */
            buckets?: components["schemas"]["StatisticsBucketResponse"][];
            /** Format: double */
            calories?: number;
            /** Format: double */
            distanceMeters?: number;
            /** Format: date-time */
            from?: string;
            /** Format: double */
            longestRunMeters?: number;
            /** @enum {string} */
            period?: "WEEK" | "MONTH" | "YEAR" | "ALL";
            /** Format: int64 */
            runCount?: number;
            /**
             * Format: date-time
             * @description Không bao gồm
             */
            to?: string;
        };
        /** @description Tóm tắt một buổi chạy (popup kết thúc, lịch sử) */
        RunSummaryResponse: {
            /** Format: int64 */
            activeDurationSeconds?: number;
            /** Format: int32 */
            averageHeartRate?: number;
            /** Format: int32 */
            averagePaceSecondsPerKm?: number;
            /** Format: double */
            averageSpeedKmh?: number;
            /** Format: double */
            calories?: number;
            /** @description Tỉ lệ hoàn thành tuyến 0–1 */
            completionRatio?: number;
            /** @description Đủ 100 m và 60 giây mới tính vào thành tích */
            counted?: boolean;
            /** Format: double */
            distanceMeters?: number;
            /** Format: date-time */
            finishedAt?: string;
            /** @enum {string} */
            finishReason?: "MANUAL" | "AUTO_ARRIVED" | "AUTO_ABANDONED" | "ACCOUNT_DELETED";
            /** Format: uuid */
            id?: string;
            /** @description Mã lý do nghi ngờ: IMPOSSIBLE_TRAVEL, SUSTAINED_HIGH_SPEED, SPEED_HEART_RATE_MISMATCH, FREQUENT_JUMPS, UNREALISTIC_PACE */
            integrityReasons?: string[];
            /**
             * @description CLEAN | SUSPECTED (bị gắn cờ nghi gian lận, vẫn tính thành tích) | CLEARED | CONFIRMED_CHEAT
             * @enum {string}
             */
            integrityStatus?: "CLEAN" | "SUSPECTED" | "CLEARED" | "CONFIRMED_CHEAT";
            /** Format: int32 */
            maxHeartRate?: number;
            /** Format: double */
            maxSpeedKmh?: number;
            /** Format: uuid */
            routeId?: string;
            /** @enum {string} */
            routeType?: "LOOP" | "ONE_WAY";
            /** Format: date-time */
            startedAt?: string;
            /** @enum {string} */
            status?: "RUNNING" | "PAUSED" | "FINISHED" | "DISCARDED";
        };
        /** @description Tóm tắt để chia sẻ buổi chạy trong chat (hợp đồng với Social Service) */
        ShareSummaryResponse: {
            /** Format: int32 */
            averagePaceSecondsPerKm?: number;
            /** Format: int64 */
            distanceMeters?: number;
            /** Format: int64 */
            durationSeconds?: number;
            /** Format: uuid */
            ownerId?: string;
            /** @description Google Encoded Polyline, độ chính xác 1e-5 */
            polyline?: string;
            /** Format: uuid */
            runId?: string;
            /** Format: date-time */
            startedAt?: string;
        };
        /** @description Gửi SOS. Vị trí điện thoại chỉ dùng khi không chạy (đang chạy thì lấy vị trí thiết bị) */
        SosRequest: {
            /**
             * Format: double
             * @description Vị trí điện thoại, đi cặp với longitude
             */
            latitude?: number;
            /** Format: double */
            longitude?: number;
            /** @description Ghi chú ngắn gửi kèm */
            note?: string;
        };
        /** @description SOS đã gửi (Social nhắn SMS cho liên hệ khẩn cấp, báo cho bạn bè) */
        SosResponse: {
            /** @description Bấm lại trong 60 giây: trả SOS cũ, không gửi lần nữa */
            duplicate?: boolean;
            /** Format: double */
            latitude?: number;
            /** @enum {string} */
            locationSource?: "DEVICE" | "PHONE" | "NONE";
            /** Format: double */
            longitude?: number;
            /** @description Link Google Maps, null nếu không có vị trí */
            mapsUrl?: string;
            /**
             * Format: uuid
             * @description Dùng để báo đã an toàn: POST /api/v1/sos/alerts/{sosId}/resolve (Social)
             */
            sosId?: string;
        };
        /** @description Thời gian chạy một km */
        SplitResponse: {
            /** Format: int32 */
            averageHeartRate?: number;
            /** Format: int32 */
            durationSeconds?: number;
            /** Format: int32 */
            kmIndex?: number;
        };
        /** @description Bắt đầu chạy theo một tuyến đã gợi ý */
        StartRunRequest: {
            /**
             * Format: uuid
             * @description routeId lấy từ kết quả gợi ý tuyến của Route Service
             */
            routeId: string;
        };
        /** @description Một ô của biểu đồ thống kê */
        StatisticsBucketResponse: {
            /** Format: double */
            distanceMeters?: number;
            /** @description yyyy-MM-dd (theo ngày) hoặc yyyy-MM (theo tháng) */
            label?: string;
            /** Format: int64 */
            runCount?: number;
        };
        /** @description Một lần chuyển trạng thái */
        StatusLogResponse: {
            /** Format: date-time */
            at?: string;
            /** @enum {string} */
            fromStatus?: "RUNNING" | "PAUSED" | "FINISHED" | "DISCARDED";
            reason?: string;
            /** @enum {string} */
            toStatus?: "RUNNING" | "PAUSED" | "FINISHED" | "DISCARDED";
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
    detail_2: {
        parameters: {
            query?: never;
            header?: never;
            path: {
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
                    "*/*": components["schemas"]["ApiResponseRunIntegrityTrackResponse"];
                };
            };
        };
    };
    review: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                runId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["IntegrityReviewRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseRunIntegrityTrackResponse"];
                };
            };
        };
    };
    flagged: {
        parameters: {
            query?: {
                from?: string;
                page?: number;
                reason?: "IMPOSSIBLE_TRAVEL" | "SUSTAINED_HIGH_SPEED" | "SPEED_HEART_RATE_MISMATCH" | "FREQUENT_JUMPS" | "UNREALISTIC_PACE";
                size?: number;
                status?: "CLEAN" | "SUSPECTED" | "CLEARED" | "CONFIRMED_CHEAT";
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
                    "*/*": components["schemas"]["ApiResponsePageResponseAdminFlaggedRunResponse"];
                };
            };
        };
    };
    statistics_2: {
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
                    "*/*": components["schemas"]["ApiResponseAdminRunStatisticsResponse"];
                };
            };
        };
    };
    history: {
        parameters: {
            query?: {
                /** @description Từ thời điểm (ISO-8601), tùy chọn */
                from?: string;
                page?: number;
                size?: number;
                /** @description Tới thời điểm, tùy chọn */
                to?: string;
                /** @description true: mỗi buổi kèm trackPreview (đường đã chạy rút gọn, GeoJSON) để vẽ bản đồ nhỏ; mặc định false */
                withTrack?: string;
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
                    "*/*": components["schemas"]["ApiResponsePageResponseRunSummaryResponse"];
                };
            };
        };
    };
    start: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["StartRunRequest"];
            };
        };
        responses: {
            /** @description Created */
            201: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseRunSessionResponse"];
                };
            };
        };
    };
    detail: {
        parameters: {
            query?: never;
            header?: never;
            path: {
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
                    "*/*": components["schemas"]["ApiResponseRunDetailResponse"];
                };
            };
        };
    };
    heartRate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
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
                    "*/*": components["schemas"]["ApiResponseHeartRateSeriesResponse"];
                };
            };
        };
    };
    rate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                runId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["RunRatingRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseRunRatingResponse"];
                };
            };
        };
    };
    current: {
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
                    "*/*": components["schemas"]["ApiResponseRunSessionResponse"];
                };
            };
        };
    };
    act: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["RunActionRequest"];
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
    acknowledge: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                alertId: string;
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
                    "*/*": components["schemas"]["ApiResponseHeartRateAlertResponse"];
                };
            };
        };
    };
    home: {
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
                    "*/*": components["schemas"]["ApiResponseHomeSummaryResponse"];
                };
            };
        };
    };
    sos: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: {
            content: {
                "application/json": components["schemas"]["SosRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseSosResponse"];
                };
            };
        };
    };
    statistics_1: {
        parameters: {
            query?: {
                /** @description yyyy-MM-dd, không ở tương lai */
                date?: string;
                /** @description WEEK, MONTH, YEAR hoặc ALL */
                period?: string;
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
                    "*/*": components["schemas"]["ApiResponseRunStatisticsResponse"];
                };
            };
        };
    };
    history_1: {
        parameters: {
            query?: {
                /** @description Từ thời điểm (ISO-8601), tùy chọn */
                from?: string;
                page?: number;
                size?: number;
                /** @description Tới thời điểm, tùy chọn */
                to?: string;
                /** @description true: mỗi buổi kèm trackPreview (đường đã chạy rút gọn, GeoJSON) để vẽ bản đồ nhỏ; mặc định false */
                withTrack?: string;
            };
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
                    "*/*": components["schemas"]["ApiResponsePageResponseRunSummaryResponse"];
                };
            };
        };
    };
    detail_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                runId: string;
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
                    "*/*": components["schemas"]["ApiResponseRunDetailResponse"];
                };
            };
        };
    };
    heartRate_1: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                runId: string;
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
                    "*/*": components["schemas"]["ApiResponseHeartRateSeriesResponse"];
                };
            };
        };
    };
    statistics: {
        parameters: {
            query?: {
                date?: string;
                period?: string;
            };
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
                    "*/*": components["schemas"]["ApiResponseRunStatisticsResponse"];
                };
            };
        };
    };
    integrity: {
        parameters: {
            query?: never;
            header?: never;
            path: {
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
                    "*/*": components["schemas"]["ApiResponseRunIntegrityTrackResponse"];
                };
            };
        };
    };
    shareSummary: {
        parameters: {
            query: {
                requesterId: string;
            };
            header?: never;
            path: {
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
                    "*/*": components["schemas"]["ApiResponseShareSummaryResponse"];
                };
            };
        };
    };
    paceProfile: {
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
                    "*/*": components["schemas"]["ApiResponsePaceProfileResponse"];
                };
            };
        };
    };
}
