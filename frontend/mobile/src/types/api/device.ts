/**
 * File SINH TỰ ĐỘNG bằng `npm run gen:api` từ device.json. KHÔNG sửa tay.
 */

export interface paths {
    "/api/v1/admin/devices": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách thiết bị
         * @description Tìm theo mã hoặc tên; lọc theo trạng thái và chủ sở hữu.
         */
        get: operations["search"];
        put?: never;
        /**
         * Đăng ký thiết bị
         * @description Mã thiết bị là hth-<MAC> firmware in ra Serial. Tạo tài khoản MQTT riêng cho thiết bị; mật khẩu MQTT chỉ hiển thị một lần trong response này, hãy lưu lại ngay. In mã thiết bị lên nhãn dán: người dùng nhập mã này để ghép nối.
         */
        post: operations["create"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/devices/{deviceId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Chi tiết thiết bị
         * @description Kèm dữ liệu cảm biến gần nhất nếu có trong 60 giây qua.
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
    "/api/v1/admin/devices/{deviceId}/credentials/reset": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Cấp lại mật khẩu MQTT
         * @description Không gỡ chủ hiện tại. Thiết bị bị ngắt, phải nạp lại firmware với mật khẩu mới. Mật khẩu mới chỉ hiển thị một lần.
         */
        post: operations["resetCredentials"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/devices/{deviceId}/history": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lịch sử thiết bị
         * @description Qua mọi chủ sở hữu, mới nhất trước.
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
    "/api/v1/admin/devices/{deviceId}/pairings": {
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
         * Gỡ tài khoản khỏi thiết bị
         * @description Không có userId: gỡ mọi tài khoản đang ghép, thiết bị về trạng thái chưa ai nhận (dùng khi có người nhận nhầm hoặc nhận trộm: mã thiết bị là địa chỉ MAC, không bí mật). Có userId: chỉ gỡ tài khoản đó (giải phóng một chỗ), các tài khoản khác giữ nguyên; tài khoản đó đang dùng thiết bị thì phiên sử dụng cũng kết thúc. Cần lý do. Thay DELETE .../pairing và .../pairings/{userId}.
         */
        delete: operations["unpair_1"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/devices/{deviceId}/status": {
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
         * Vô hiệu hóa / bật lại thiết bị
         * @description action = DISABLE: broker ngắt kết nối thiết bị ngay, thiết bị không đăng nhập lại được, gỡ mọi tài khoản đang ghép; bắt buộc lý do 5-500 ký tự. action = ENABLE: thiết bị về trạng thái chưa ai nhận và đăng nhập MQTT lại được; lý do tùy chọn. Thay PATCH .../disable và .../enable.
         */
        patch: operations["changeStatus"];
        trace?: never;
    };
    "/api/v1/admin/devices/statistics": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Thống kê thiết bị
         * @description Số lượng theo trạng thái và tỷ lệ thiết bị đang online.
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
    "/api/v1/devices/me": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Thiết bị của tôi
         * @description Chưa gắn thiết bị thì result = null (không phải lỗi) để app hiển thị nút "Kết nối thiết bị".
         */
        get: operations["myDevice"];
        put?: never;
        post?: never;
        /**
         * Gỡ thiết bị
         * @description Từ lúc gỡ, dữ liệu từ thiết bị không còn được ghi nhận cho bạn.
         */
        delete: operations["unpair"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/devices/me/history": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lịch sử thiết bị của tôi
         * @description Gồm cả các thiết bị bạn từng dùng; không thấy lịch sử của chủ cũ. Mới nhất trước.
         */
        get: operations["history"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/devices/me/latest": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Dữ liệu cảm biến gần nhất
         * @description Dùng ở màn hình kết nối thiết bị: app gọi lặp 2-3 giây một lần để thấy nhịp tim và GPS hiện lên. Quá 60 giây không có dữ liệu thì trả lỗi 6009.
         */
        get: operations["latest"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/devices/pair": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Nhận thiết bị
         * @description Nhập mã thiết bị hth-<MAC> in trên nhãn. Sai 5 lần bị khóa 15 phút. Gửi lại khi đã là chủ thiết bị thì trả kết quả như cũ, không báo lỗi.
         */
        post: operations["pair"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/internal/devices/{deviceId}/anomalies": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lịch sử vị trí bất thường của thiết bị
         * @description Các lần IMPOSSIBLE_TRAVEL (kể cả ngoài buổi chạy) trong [from, to]. Running Service dùng cho trang admin xem xét buổi chạy.
         */
        get: operations["anomalies"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/internal/devices/{deviceId}/sessions": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Giữ thiết bị cho buổi chạy
         * @description Running Service gọi khi bắt đầu chạy. Từ lúc này bản tin cảm biến thuộc về userId. Thiết bị đang được tài khoản khác giữ: 409 DEVICE_IN_USE (6016). Gọi lại cùng runId không lỗi.
         */
        post: operations["acquireSession"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/internal/devices/{deviceId}/sessions/{runId}": {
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
         * Trả thiết bị
         * @description Running Service gọi sau khi buổi chạy kết thúc (mọi cách). Thiết bị không còn giữ cho runId thì không làm gì.
         */
        delete: operations["releaseSession"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/internal/devices/users/{userId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Thiết bị của một người dùng
         * @description Running Service gọi lúc bắt đầu buổi chạy để quyết định lấy GPS từ thiết bị hay điện thoại. Không gắn thiết bị thì paired = false.
         */
        get: operations["userDevice"];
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
        /** @description Chi tiết thiết bị dành cho quản trị viên */
        AdminDeviceDetailResponse: {
            /** @enum {string} */
            connectionStatus?: "ONLINE" | "OFFLINE";
            /** Format: date-time */
            createdAt?: string;
            /** Format: uuid */
            createdBy?: string;
            currentSession?: components["schemas"]["SessionInfo"];
            deviceCode?: string;
            /** Format: uuid */
            deviceId?: string;
            firmwareVersion?: string;
            /** Format: date-time */
            lastSeenAt?: string;
            latestTelemetry?: components["schemas"]["LatestTelemetryResponse"];
            /** @enum {string} */
            lifecycleStatus?: "AVAILABLE" | "PAIRED" | "DISABLED";
            /** Format: int32 */
            maxPairings?: number;
            model?: string;
            name?: string;
            ownerDisplayName?: string;
            /** Format: uuid */
            ownerUserId?: string;
            /**
             * Format: int32
             * @description Số tài khoản đang ghép / tối đa
             */
            pairedAccountCount?: number;
            /** Format: date-time */
            pairedAt?: string;
            /** @description Các tài khoản đang ghép, ghép sớm nhất trước */
            pairings?: components["schemas"]["PairingInfo"][];
            /** Format: date-time */
            updatedAt?: string;
        };
        /** @description Một dòng trong danh sách thiết bị của quản trị viên */
        AdminDeviceSummaryResponse: {
            /** @enum {string} */
            connectionStatus?: "ONLINE" | "OFFLINE";
            /** Format: date-time */
            createdAt?: string;
            deviceCode?: string;
            /** Format: uuid */
            deviceId?: string;
            /** Format: date-time */
            lastSeenAt?: string;
            /** @enum {string} */
            lifecycleStatus?: "AVAILABLE" | "PAIRED" | "DISABLED";
            model?: string;
            name?: string;
            /** @description Tên người đang giữ thiết bị; null nếu không lấy được từ User Service */
            ownerDisplayName?: string;
            /** Format: uuid */
            ownerUserId?: string;
            /** Format: int32 */
            pairedAccountCount?: number;
            /** Format: date-time */
            pairedAt?: string;
        };
        ApiResponseAdminDeviceDetailResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["AdminDeviceDetailResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseDeviceCredentialsResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["DeviceCredentialsResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseDeviceStatisticsResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["DeviceStatisticsResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseInternalUserDeviceResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["InternalUserDeviceResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseLatestTelemetryResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["LatestTelemetryResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseListInternalDeviceAnomalyResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["InternalDeviceAnomalyResponse"][];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseMyDeviceResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["MyDeviceResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseAdminDeviceSummaryResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseAdminDeviceSummaryResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseDeviceHistoryResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseDeviceHistoryResponse"];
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
        /** @description Đăng ký thiết bị mới vào hệ thống */
        CreateDeviceRequest: {
            /**
             * @description Mã thiết bị hth-<MAC> firmware in ra Serial khi khởi động (chấp nhận chữ hoa, dấu : -)
             * @example hth-246f28abcdef
             */
            deviceCode: string;
            /**
             * @description Phiên bản firmware (tùy chọn)
             * @example 1.0.0
             */
            firmwareVersion?: string;
            /**
             * @description Model phần cứng (tùy chọn)
             * @example ESP32-MAX30102-NEO-M8N
             */
            model?: string;
            /**
             * @description Tên hiển thị
             * @example Vòng tay số 01
             */
            name: string;
        };
        /** @description Thông tin bí mật của thiết bị, chỉ hiển thị một lần */
        DeviceCredentialsResponse: {
            /**
             * @description Mã thiết bị; in lên nhãn dán, người dùng nhập mã này để ghép nối
             * @example hth-246f28abcdef
             */
            deviceCode?: string;
            /** Format: uuid */
            deviceId?: string;
            mqtt?: components["schemas"]["MqttConnectionInfo"];
            name?: string;
            /** @description Nhắc lưu mật khẩu MQTT ngay vì chỉ hiển thị một lần */
            warning?: string;
        };
        /** @description Một lần ghép nối, gỡ, vô hiệu hoặc chuyển trạng thái kết nối */
        DeviceHistoryResponse: {
            /** Format: date-time */
            createdAt?: string;
            deviceCode?: string;
            /** Format: uuid */
            deviceId?: string;
            /** @enum {string} */
            eventType?: "PAIRED" | "UNPAIRED" | "ONLINE" | "OFFLINE" | "DISABLED" | "ENABLED" | "PAIRING_REJECTED_LIMIT" | "SESSION_STARTED" | "SESSION_ENDED" | "LOCATION_ANOMALY";
            /** Format: int64 */
            id?: number;
            note?: string;
            /**
             * Format: uuid
             * @description Chỉ có ở API admin: người thao tác; không có trường này nghĩa là hệ thống tự ghi
             */
            performedBy?: string;
            /** @enum {string} */
            reason?: "USER_REQUEST" | "ADMIN_REQUEST" | "ACCOUNT_DELETED" | "MQTT_CONNECTED" | "LAST_WILL" | "HEARTBEAT_TIMEOUT" | "SERVICE_RESTART" | "PAIRING_LIMIT" | "DEVICE_DISABLED" | "RUN_STARTED" | "RUN_ENDED" | "SESSION_IDLE_TIMEOUT" | "IMPOSSIBLE_TRAVEL";
            /**
             * Format: uuid
             * @description Chỉ có ở API admin: tài khoản liên quan tại thời điểm xảy ra
             */
            userId?: string;
        };
        /** @description Thống kê thiết bị cho trang quản trị */
        DeviceStatisticsResponse: {
            /** Format: int64 */
            availableDevices?: number;
            /** Format: int64 */
            disabledDevices?: number;
            /**
             * Format: int64
             * @description Số thiết bị đang ghép từ 2 tài khoản trở lên (dùng chung)
             */
            multiPairedDevices?: number;
            /** Format: int64 */
            offlineDevices?: number;
            /** Format: int64 */
            onlineDevices?: number;
            /**
             * @description Phần trăm thiết bị không bị vô hiệu đang online
             * @example 62.5
             */
            onlineRate?: number;
            /** Format: int64 */
            pairedDevices?: number;
            /** Format: int64 */
            pairedOnlineDevices?: number;
            /** Format: int64 */
            totalDevices?: number;
        };
        /** @description Vô hiệu hóa hoặc bật lại thiết bị */
        DeviceStatusRequest: {
            /**
             * @description DISABLE: vô hiệu hóa (bắt buộc lý do); ENABLE: bật lại (lý do tùy chọn)
             * @example DISABLE
             * @enum {string}
             */
            action: "DISABLE" | "ENABLE";
            /**
             * @description Lý do; bắt buộc 5-500 ký tự khi DISABLE
             * @example Thiết bị bị hỏng cảm biến
             */
            reason?: string;
        };
        InternalDeviceAnomalyResponse: {
            detail?: string;
            /** Format: date-time */
            detectedAt?: string;
            /** Format: uuid */
            userId?: string;
        };
        InternalSessionRequest: {
            /** Format: uuid */
            runId: string;
            /** Format: uuid */
            userId: string;
        };
        /** @description Thiết bị của một người dùng, cho Running Service quyết định lấy GPS từ đâu */
        InternalUserDeviceResponse: {
            /** @enum {string} */
            connectionStatus?: "ONLINE" | "OFFLINE";
            deviceCode?: string;
            /** Format: uuid */
            deviceId?: string;
            inUseByAnotherAccount?: boolean;
            /** Format: date-time */
            lastSeenAt?: string;
            paired?: boolean;
        };
        /** @description Bản tin cảm biến gần nhất (trong 60 giây) */
        LatestTelemetryResponse: {
            /** @enum {string} */
            connectionStatus?: "ONLINE" | "OFFLINE";
            deviceCode?: string;
            /** @description Thiết bị đã có tọa độ GPS hợp lệ trong bản tin gần nhất */
            gpsReady?: boolean;
            /**
             * Format: double
             * @description Nhịp tim (bpm), null nếu chưa đo được
             * @example 72.5
             */
            heartRate?: number;
            /** @description Thiết bị đã có nhịp tim hợp lệ trong bản tin gần nhất */
            heartRateReady?: boolean;
            /** @description Thiết bị đang được tài khoản khác dùng. Khi đó (hoặc khi bạn không phải người đang dùng) heartRate, latitude, longitude là null để các tài khoản dùng chung không theo dõi vị trí của nhau */
            inUseByAnotherAccount?: boolean;
            /**
             * Format: double
             * @description null nếu chưa bắt được GPS
             * @example 21.0285
             */
            latitude?: number;
            /**
             * Format: double
             * @example 105.8542
             */
            longitude?: number;
            /**
             * Format: date-time
             * @description Giờ server nhận
             */
            receivedAt?: string;
            /**
             * Format: date-time
             * @description Giờ đo trên thiết bị
             */
            recordedAt?: string;
        };
        /** @description Thông tin cấu hình thiết bị (lệnh Serial config set ... hoặc mục Nâng cao của cổng cấu hình) */
        MqttConnectionInfo: {
            clientId?: string;
            /** @example mqtt.example.com */
            host?: string;
            password?: string;
            /**
             * Format: int32
             * @example 8883
             */
            port?: number;
            statusTopic?: string;
            telemetryTopic?: string;
            /**
             * @description true: thiết bị phải kết nối TLS (config set mqtt_tls on); false: demo LAN cổng 1883
             * @example true
             */
            tls?: boolean;
            username?: string;
        };
        /** @description Thiết bị người dùng đang gắn */
        MyDeviceResponse: {
            /** @enum {string} */
            connectionStatus?: "ONLINE" | "OFFLINE";
            deviceCode?: string;
            /** Format: uuid */
            deviceId?: string;
            firmwareVersion?: string;
            /** @description Thiết bị đang được tài khoản khác dùng cho một buổi chạy (không cho biết là ai) */
            inUseByAnotherAccount?: boolean;
            /** @description Bạn đang dùng thiết bị cho một buổi chạy */
            inUseByMe?: boolean;
            /**
             * Format: date-time
             * @description Lần cuối nhận dữ liệu từ thiết bị
             */
            lastSeenAt?: string;
            /**
             * Format: int32
             * @description Số tài khoản tối đa được ghép một thiết bị
             * @example 3
             */
            maxPairings?: number;
            model?: string;
            name?: string;
            /**
             * Format: int32
             * @description Số tài khoản đang ghép thiết bị này (kể cả bạn)
             * @example 2
             */
            pairedAccountCount?: number;
            /** Format: date-time */
            pairedAt?: string;
        };
        PageResponseAdminDeviceSummaryResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["AdminDeviceSummaryResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        PageResponseDeviceHistoryResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["DeviceHistoryResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        /** @description Nhận thiết bị bằng mã thiết bị hth-<MAC> in trên nhãn dán */
        PairDeviceRequest: {
            /**
             * @description Mã thiết bị (không phân biệt hoa thường, có thể có dấu : - giữa các byte MAC)
             * @example hth-246f28abcdef
             */
            deviceCode: string;
        };
        /** @description Các tài khoản đang ghép, ghép sớm nhất trước */
        PairingInfo: {
            displayName?: string;
            inUse?: boolean;
            /** Format: date-time */
            pairedAt?: string;
            /** Format: uuid */
            userId?: string;
        };
        /** @description Lý do của thao tác (bắt buộc để lưu vết) */
        ReasonRequest: {
            /**
             * @description Lý do
             * @example Vi phạm quy định sử dụng
             */
            reason: string;
        };
        /** @description Chọn thông tin cần cấp lại */
        ResetCredentialsRequest: {
            /**
             * @description Cấp lại mật khẩu MQTT (thiết bị bị ngắt, phải nạp lại firmware)
             * @example true
             */
            resetMqttPassword?: boolean;
        };
        /** @description Phiên sử dụng hiện tại (người đang dùng thiết bị cho một buổi chạy); null nếu không ai dùng */
        SessionInfo: {
            displayName?: string;
            /** Format: uuid */
            runId?: string;
            /** Format: date-time */
            startedAt?: string;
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
    search: {
        parameters: {
            query?: {
                connectionStatus?: "ONLINE" | "OFFLINE";
                /** @description asc hoặc desc */
                direction?: string;
                /** @description Từ khóa trong mã thiết bị hoặc tên */
                keyword?: string;
                lifecycleStatus?: "AVAILABLE" | "PAIRED" | "DISABLED";
                ownerUserId?: string;
                page?: number;
                size?: number;
                /** @description createdAt, lastSeenAt hoặc deviceCode */
                sortBy?: string;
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
                    "*/*": components["schemas"]["ApiResponsePageResponseAdminDeviceSummaryResponse"];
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
                "application/json": components["schemas"]["CreateDeviceRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseDeviceCredentialsResponse"];
                };
            };
        };
    };
    detail: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                deviceId: string;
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
                    "*/*": components["schemas"]["ApiResponseAdminDeviceDetailResponse"];
                };
            };
        };
    };
    resetCredentials: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                deviceId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ResetCredentialsRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseDeviceCredentialsResponse"];
                };
            };
        };
    };
    history_1: {
        parameters: {
            query?: {
                eventType?: "PAIRED" | "UNPAIRED" | "ONLINE" | "OFFLINE" | "DISABLED" | "ENABLED" | "PAIRING_REJECTED_LIMIT" | "SESSION_STARTED" | "SESSION_ENDED" | "LOCATION_ANOMALY";
                page?: number;
                size?: number;
            };
            header?: never;
            path: {
                deviceId: string;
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
                    "*/*": components["schemas"]["ApiResponsePageResponseDeviceHistoryResponse"];
                };
            };
        };
    };
    unpair_1: {
        parameters: {
            query?: {
                userId?: string;
            };
            header?: never;
            path: {
                deviceId: string;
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
                    "*/*": components["schemas"]["ApiResponseAdminDeviceDetailResponse"];
                };
            };
        };
    };
    changeStatus: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                deviceId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DeviceStatusRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAdminDeviceDetailResponse"];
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
                    "*/*": components["schemas"]["ApiResponseDeviceStatisticsResponse"];
                };
            };
        };
    };
    myDevice: {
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
                    "*/*": components["schemas"]["ApiResponseMyDeviceResponse"];
                };
            };
        };
    };
    unpair: {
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
                    "*/*": components["schemas"]["ApiResponseVoid"];
                };
            };
        };
    };
    history: {
        parameters: {
            query?: {
                /** @description PAIRED, UNPAIRED, ONLINE, OFFLINE, DISABLED, ENABLED */
                eventType?: "PAIRED" | "UNPAIRED" | "ONLINE" | "OFFLINE" | "DISABLED" | "ENABLED" | "PAIRING_REJECTED_LIMIT" | "SESSION_STARTED" | "SESSION_ENDED" | "LOCATION_ANOMALY";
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
                    "*/*": components["schemas"]["ApiResponsePageResponseDeviceHistoryResponse"];
                };
            };
        };
    };
    latest: {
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
                    "*/*": components["schemas"]["ApiResponseLatestTelemetryResponse"];
                };
            };
        };
    };
    pair: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["PairDeviceRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseMyDeviceResponse"];
                };
            };
        };
    };
    anomalies: {
        parameters: {
            query: {
                from: string;
                to: string;
            };
            header?: never;
            path: {
                deviceId: string;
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
                    "*/*": components["schemas"]["ApiResponseListInternalDeviceAnomalyResponse"];
                };
            };
        };
    };
    acquireSession: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                deviceId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["InternalSessionRequest"];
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
    releaseSession: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                deviceId: string;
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
                    "*/*": components["schemas"]["ApiResponseVoid"];
                };
            };
        };
    };
    userDevice: {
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
                    "*/*": components["schemas"]["ApiResponseInternalUserDeviceResponse"];
                };
            };
        };
    };
}
