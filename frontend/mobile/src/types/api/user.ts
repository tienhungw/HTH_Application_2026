/**
 * File SINH TỰ ĐỘNG bằng `npm run gen:api` từ user.json. KHÔNG sửa tay.
 */

export interface paths {
    "/api/v1/admin/users": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách người dùng
         * @description Tìm theo tên, email, số điện thoại; lọc theo trạng thái và onboarding.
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
    "/api/v1/admin/users/{userId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Chi tiết người dùng
         * @description Không gồm thông tin sức khỏe và chi tiết liên hệ khẩn cấp.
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
    "/api/v1/admin/users/statistics": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Thống kê người dùng
         * @description Số lượng theo trạng thái, tỷ lệ onboarding, người dùng mới 12 tháng gần nhất, phân bố giới tính và nhóm tuổi.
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
    "/api/v1/users/{userId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Xem hồ sơ công khai
         * @description Chỉ có tên, ảnh, tiểu sử, ngày tham gia, thành tích chạy. Không có email, số điện thoại, ngày sinh, sức khỏe, liên hệ khẩn cấp. Tài khoản không hoạt động thì trả 3014.
         */
        get: operations["getPublicProfile"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/users/me": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Xem hồ sơ của tôi
         * @description Gồm thông tin cá nhân, sức khỏe, liên hệ khẩn cấp. Hồ sơ chưa được tạo (vừa đăng ký xong) thì trả lỗi 3001, app thử lại sau 1-2 giây. onboardingCompleted=false thì hiện màn hình nhập thông tin lần đầu.
         */
        get: operations["getMyProfile"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/users/me/avatar": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        /**
         * Lưu ảnh đại diện
         * @description Ảnh cũ (nếu có) bị xóa khỏi Cloudinary.
         */
        put: operations["updateAvatar"];
        post?: never;
        /** Xóa ảnh đại diện */
        delete: operations["deleteAvatar"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/users/me/avatar/signature": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Lấy chữ ký upload ảnh đại diện
         * @description App dùng chữ ký này để upload ảnh thẳng lên Cloudinary (jpg, jpeg, png, webp; tự cắt về 512x512), sau đó gọi PUT /users/me/avatar với publicId và secureUrl nhận được.
         */
        post: operations["createAvatarSignature"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/users/me/emergency-contacts": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh sách liên hệ khẩn cấp
         * @description Liên hệ mặc định đứng đầu.
         */
        get: operations["list"];
        put?: never;
        /**
         * Thêm liên hệ khẩn cấp
         * @description Số điện thoại không được trùng liên hệ khác và không được là số của chính bạn. isDefault=true thì liên hệ này thành mặc định.
         */
        post: operations["create"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/users/me/emergency-contacts/{contactId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        /**
         * Sửa liên hệ khẩn cấp
         * @description isDefault=true thì liên hệ này thành mặc định. Gửi isDefault=false cho liên hệ đang mặc định sẽ bị bỏ qua: muốn đổi mặc định hãy đặt một liên hệ khác làm mặc định.
         */
        put: operations["update"];
        post?: never;
        /**
         * Xóa liên hệ khẩn cấp
         * @description Không xóa được liên hệ cuối cùng hoặc liên hệ đang mặc định.
         */
        delete: operations["delete"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/users/me/emergency-contacts/{contactId}/default": {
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
         * Đặt làm liên hệ mặc định
         * @description Trả về danh sách liên hệ sau khi đổi.
         */
        patch: operations["setDefault"];
        trace?: never;
    };
    "/api/v1/users/me/health": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        /**
         * Cập nhật thông tin sức khỏe
         * @description Thay thế toàn bộ thông tin sức khỏe, kể cả danh sách bệnh lý. Chỉ chủ tài khoản xem được dữ liệu này.
         */
        put: operations["updateHealth"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/users/me/onboarding": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Hoàn thành thông tin lần đầu
         * @description Ngày sinh, sức khỏe và 1-5 liên hệ khẩn cấp. Chỉ gọi được một lần. Không chọn liên hệ mặc định thì liên hệ đầu tiên là mặc định.
         */
        post: operations["completeOnboarding"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/users/me/profile": {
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
         * Cập nhật thông tin cá nhân và ngôn ngữ
         * @description Chỉ gửi trường cần đổi; trường null được giữ nguyên. Gửi bio = "" để xóa tiểu sử. language (vi / en) thay cho PATCH /users/me/settings.
         */
        patch: operations["updateProfile"];
        trace?: never;
    };
    "/api/v1/users/medical-conditions": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Danh mục bệnh lý
         * @description Dữ liệu cho màn hình nhập thông tin sức khỏe. Tên theo Accept-Language. "Không có bệnh" không nằm trong danh mục mà là hasMedicalCondition=false; bệnh khác ghi vào otherConditionNote.
         */
        get: operations["medicalConditions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/internal/users/{userId}/body-metrics": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Chỉ số cơ thể
         * @description Giới tính, chiều cao, cân nặng, tuổi, mã bệnh lý (cho Route / Running).
         */
        get: operations["bodyMetrics"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/internal/users/{userId}/default-emergency-contact": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Liên hệ khẩn cấp mặc định
         * @description Dùng khi phát SOS / cảnh báo sức khỏe.
         */
        get: operations["defaultEmergencyContact"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/internal/users/summaries": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Thông tin rút gọn nhiều người dùng
         * @description Tối đa 100 id; id không tồn tại bị bỏ qua.
         */
        post: operations["summaries"];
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
        /** @description Chi tiết người dùng cho admin (không gồm sức khỏe và liên hệ khẩn cấp) */
        AdminUserDetailResponse: {
            /** @enum {string} */
            accountStatus?: "PENDING_VERIFICATION" | "ACTIVE" | "LOCKED" | "DELETED";
            /** Format: int32 */
            age?: number;
            avatarUrl?: string;
            bio?: string;
            /** Format: date-time */
            createdAt?: string;
            /** Format: date */
            dateOfBirth?: string;
            displayName?: string;
            email?: string;
            /** Format: int32 */
            emergencyContactCount?: number;
            /** @enum {string} */
            language?: "vi" | "en";
            onboardingCompleted?: boolean;
            /** Format: date-time */
            onboardingCompletedAt?: string;
            phoneNumber?: string;
            totalDistanceKm?: number;
            /** Format: int32 */
            totalRuns?: number;
            /** Format: uuid */
            userId?: string;
        };
        /** @description Một dòng trong danh sách người dùng của admin */
        AdminUserSummaryResponse: {
            /** @enum {string} */
            accountStatus?: "PENDING_VERIFICATION" | "ACTIVE" | "LOCKED" | "DELETED";
            avatarUrl?: string;
            /** Format: date-time */
            createdAt?: string;
            displayName?: string;
            email?: string;
            onboardingCompleted?: boolean;
            phoneNumber?: string;
            totalDistanceKm?: number;
            /** Format: int32 */
            totalRuns?: number;
            /** Format: uuid */
            userId?: string;
        };
        ApiResponseAdminUserDetailResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["AdminUserDetailResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseAvatarUploadSignatureResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["AvatarUploadSignatureResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseBodyMetricsResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["BodyMetricsResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseEmergencyContactResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["EmergencyContactResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseHealthProfileResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["HealthProfileResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseListEmergencyContactResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["EmergencyContactResponse"][];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseListMedicalConditionResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["MedicalConditionResponse"][];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseListUserSummaryResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["UserSummaryResponse"][];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseMyProfileResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["MyProfileResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseAdminUserSummaryResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseAdminUserSummaryResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePublicProfileResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PublicProfileResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseUserStatisticsResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["UserStatisticsResponse"];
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
        /** @description Chữ ký upload avatar lên Cloudinary */
        AvatarUploadSignatureResponse: {
            /** @example jpg,jpeg,png,webp */
            allowedFormats?: string;
            apiKey?: string;
            cloudName?: string;
            /** @description Thư mục Cloudinary do server chọn theo mục đích upload; app upload đúng vào đây */
            folder?: string;
            signature?: string;
            /** Format: int64 */
            timestamp?: number;
            /**
             * @description Cloudinary tự cắt ảnh khi upload
             * @example c_fill,w_512,h_512
             */
            transformation?: string;
            /** @example https://api.cloudinary.com/v1_1/demo/image/upload */
            uploadUrl?: string;
        };
        BodyMetricsResponse: {
            /** Format: int32 */
            age?: number;
            conditionCodes?: string[];
            /** Format: date */
            dateOfBirth?: string;
            /** @enum {string} */
            gender?: "MALE" | "FEMALE" | "OTHER";
            heightCm?: number;
            /** Format: int32 */
            hrAlertThreshold?: number;
            /** Format: uuid */
            userId?: string;
            weightKg?: number;
        };
        /** @description Liên hệ khẩn cấp */
        EmergencyContactRequest: {
            /**
             * @description Tên người liên hệ
             * @example Nguyễn Thị B
             */
            contactName: string;
            /**
             * @description Đặt làm liên hệ mặc định (người được báo đầu tiên). Bỏ trống coi như false. Khi sửa, gửi false cho liên hệ đang mặc định sẽ bị bỏ qua: muốn đổi thì đặt liên hệ khác làm mặc định.
             * @example true
             */
            isDefault?: boolean;
            /**
             * @description Số điện thoại Việt Nam, khác số của chính bạn
             * @example 0987654321
             */
            phoneNumber: string;
            /**
             * @description Quan hệ (tùy chọn)
             * @example Mẹ
             */
            relationship?: string;
        };
        /** @description Liên hệ khẩn cấp */
        EmergencyContactResponse: {
            contactName?: string;
            /** Format: date-time */
            createdAt?: string;
            /** Format: int64 */
            id?: number;
            isDefault?: boolean;
            phoneNumber?: string;
            relationship?: string;
        };
        /** @description Thông tin sức khỏe (gửi đầy đủ, thay thế toàn bộ thông tin cũ) */
        HealthProfileRequest: {
            /**
             * @description Mã bệnh lý trong danh mục (GET /users/medical-conditions)
             * @example [
             *       "ASTHMA"
             *     ]
             */
            conditionCodes?: string[];
            /**
             * @description Giới tính: MALE, FEMALE, OTHER
             * @example MALE
             * @enum {string}
             */
            gender: "MALE" | "FEMALE" | "OTHER";
            /**
             * @description Có bệnh lý hay không. false thì conditionCodes phải rỗng và không có otherConditionNote
             * @example true
             */
            hasMedicalCondition: boolean;
            /**
             * @description Chiều cao (cm), 80.0 - 250.0
             * @example 170.5
             */
            heightCm: number;
            /**
             * Format: int32
             * @description Ngưỡng cảnh báo nhịp tim tự đặt (bpm, 100 - 220). Bỏ trống / null: hệ thống tự tính theo tuổi và bệnh tim (Running Service)
             * @example 165
             */
            hrAlertThreshold?: number;
            /**
             * @description Bệnh khác không có trong danh mục
             * @example Thoát vị đĩa đệm
             */
            otherConditionNote?: string;
            /**
             * @description Cân nặng (kg), 20.0 - 300.0
             * @example 65
             */
            weightKg: number;
        };
        /** @description Thông tin sức khỏe (chỉ chủ tài khoản xem được) */
        HealthProfileResponse: {
            conditions?: components["schemas"]["MedicalConditionResponse"][];
            /** @enum {string} */
            gender?: "MALE" | "FEMALE" | "OTHER";
            hasMedicalCondition?: boolean;
            heightCm?: number;
            /**
             * Format: int32
             * @description Ngưỡng cảnh báo nhịp tim tự đặt (bpm); null = hệ thống tự tính
             */
            hrAlertThreshold?: number;
            otherConditionNote?: string;
            /** Format: date-time */
            updatedAt?: string;
            weightKg?: number;
        };
        /** @description Một bệnh lý trong danh mục */
        MedicalConditionResponse: {
            /** @example ASTHMA */
            code?: string;
            /**
             * @description Tên theo ngôn ngữ của request (Accept-Language)
             * @example Hen suyễn
             */
            name?: string;
        };
        /** @description 12 tháng gần nhất, tháng không có người dùng mới có count = 0 */
        MonthlyCount: {
            /** Format: int64 */
            count?: number;
            /** @example 2026-10 */
            month?: string;
        };
        /** @description Hồ sơ đầy đủ của chính người dùng */
        MyProfileResponse: {
            /**
             * Format: int32
             * @description Tuổi tính theo giờ Việt Nam
             */
            age?: number;
            avatarUrl?: string;
            bio?: string;
            /** Format: date */
            dateOfBirth?: string;
            displayName?: string;
            email?: string;
            emergencyContacts?: components["schemas"]["EmergencyContactResponse"][];
            health?: components["schemas"]["HealthProfileResponse"];
            /** Format: date-time */
            joinedAt?: string;
            /** @enum {string} */
            language?: "vi" | "en";
            /** @description false thì app hiển thị màn hình nhập thông tin lần đầu */
            onboardingCompleted?: boolean;
            /** Format: date-time */
            onboardingCompletedAt?: string;
            phoneNumber?: string;
            totalDistanceKm?: number;
            /** Format: int32 */
            totalRuns?: number;
            /** Format: uuid */
            userId?: string;
        };
        /** @description Thông tin bắt buộc nhập lần đầu sau khi đăng ký */
        OnboardingRequest: {
            /**
             * @description Giới thiệu bản thân (tùy chọn)
             * @example Mê chạy bộ buổi sáng
             */
            bio?: string;
            /**
             * Format: date
             * @description Ngày sinh (tuổi từ 10 đến 100)
             * @example 2000-05-20
             */
            dateOfBirth: string;
            /** @description 1 đến 5 liên hệ khẩn cấp; không chọn mặc định thì liên hệ đầu tiên là mặc định */
            emergencyContacts: components["schemas"]["EmergencyContactRequest"][];
            health: components["schemas"]["HealthProfileRequest"];
        };
        PageResponseAdminUserSummaryResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["AdminUserSummaryResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        /** @description Hồ sơ công khai của người dùng khác */
        PublicProfileResponse: {
            avatarUrl?: string;
            bio?: string;
            displayName?: string;
            /** Format: date-time */
            joinedAt?: string;
            totalDistanceKm?: number;
            /** Format: int32 */
            totalRuns?: number;
            /** Format: uuid */
            userId?: string;
        };
        /** @description Kết quả upload ảnh lên Cloudinary (app nhận được sau khi upload bằng chữ ký) */
        UpdateAvatarRequest: {
            /**
             * @description public_id Cloudinary trả về
             * @example doan2026/avatars/3f2a.../abc123
             */
            publicId: string;
            /**
             * @description secure_url Cloudinary trả về
             * @example https://res.cloudinary.com/demo/image/upload/v1730000000/doan2026/avatars/3f2a.../abc123.jpg
             */
            secureUrl: string;
        };
        /** @description Cập nhật thông tin cá nhân; trường bỏ trống (null) được giữ nguyên */
        UpdateProfileRequest: {
            /**
             * @description Giới thiệu bản thân; gửi chuỗi rỗng "" để xóa
             * @example Chạy 5km mỗi sáng
             */
            bio?: string;
            /**
             * Format: date
             * @description Ngày sinh
             * @example 2000-05-20
             */
            dateOfBirth?: string;
            /**
             * @description Tên hiển thị, 2-100 ký tự sau khi bỏ khoảng trắng hai đầu
             * @example Nguyễn Văn Chạy
             */
            displayName?: string;
            /**
             * @description Ngôn ngữ giao diện: vi hoặc en (trước đây là PATCH /users/me/settings)
             * @example en
             * @enum {string}
             */
            language?: "vi" | "en";
        };
        /** @description Thống kê người dùng cho trang quản trị */
        UserStatisticsResponse: {
            /** Format: int64 */
            activeUsers?: number;
            /** @description Khóa UNDER_18, 18_24, 25_34, 35_44, 45_54, 55_PLUS, UNKNOWN */
            ageGroups?: {
                [key: string]: number;
            };
            /** @description Khóa MALE, FEMALE, OTHER, UNKNOWN */
            genderDistribution?: {
                [key: string]: number;
            };
            /** Format: int64 */
            lockedUsers?: number;
            /** @description 12 tháng gần nhất, tháng không có người dùng mới có count = 0 */
            newUsersByMonth?: components["schemas"]["MonthlyCount"][];
            /** Format: int64 */
            onboardingCompletedUsers?: number;
            /**
             * @description Tỷ lệ hoàn thành onboarding (%)
             * @example 75.5
             */
            onboardingCompletionRate?: number;
            /** Format: int64 */
            pendingUsers?: number;
            /**
             * Format: int64
             * @description Tổng hồ sơ, không tính tài khoản đã xóa
             */
            totalUsers?: number;
        };
        /** @description Danh sách id cần lấy thông tin rút gọn (tối đa 100) */
        UserSummariesRequest: {
            userIds: string[];
        };
        UserSummaryResponse: {
            /** @enum {string} */
            accountStatus?: "PENDING_VERIFICATION" | "ACTIVE" | "LOCKED" | "DELETED";
            avatarUrl?: string;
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
    search: {
        parameters: {
            query?: {
                /** @description asc hoặc desc */
                direction?: string;
                /** @description Từ khóa trong tên, email, số điện thoại */
                keyword?: string;
                onboardingCompleted?: boolean;
                page?: number;
                size?: number;
                /** @description createdAt, displayName hoặc totalDistanceM */
                sortBy?: string;
                status?: "PENDING_VERIFICATION" | "ACTIVE" | "LOCKED" | "DELETED";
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
                    "*/*": components["schemas"]["ApiResponsePageResponseAdminUserSummaryResponse"];
                };
            };
        };
    };
    detail: {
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
                    "*/*": components["schemas"]["ApiResponseAdminUserDetailResponse"];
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
                    "*/*": components["schemas"]["ApiResponseUserStatisticsResponse"];
                };
            };
        };
    };
    getPublicProfile: {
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
                    "*/*": components["schemas"]["ApiResponsePublicProfileResponse"];
                };
            };
        };
    };
    getMyProfile: {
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
                    "*/*": components["schemas"]["ApiResponseMyProfileResponse"];
                };
            };
        };
    };
    updateAvatar: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["UpdateAvatarRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseMyProfileResponse"];
                };
            };
        };
    };
    deleteAvatar: {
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
                    "*/*": components["schemas"]["ApiResponseMyProfileResponse"];
                };
            };
        };
    };
    createAvatarSignature: {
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
                    "*/*": components["schemas"]["ApiResponseAvatarUploadSignatureResponse"];
                };
            };
        };
    };
    list: {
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
                    "*/*": components["schemas"]["ApiResponseListEmergencyContactResponse"];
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
                "application/json": components["schemas"]["EmergencyContactRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseEmergencyContactResponse"];
                };
            };
        };
    };
    update: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                contactId: number;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["EmergencyContactRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseEmergencyContactResponse"];
                };
            };
        };
    };
    delete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                contactId: number;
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
    setDefault: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                contactId: number;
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
                    "*/*": components["schemas"]["ApiResponseListEmergencyContactResponse"];
                };
            };
        };
    };
    updateHealth: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["HealthProfileRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseHealthProfileResponse"];
                };
            };
        };
    };
    completeOnboarding: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["OnboardingRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseMyProfileResponse"];
                };
            };
        };
    };
    updateProfile: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["UpdateProfileRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseMyProfileResponse"];
                };
            };
        };
    };
    medicalConditions: {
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
                    "*/*": components["schemas"]["ApiResponseListMedicalConditionResponse"];
                };
            };
        };
    };
    bodyMetrics: {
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
                    "*/*": components["schemas"]["ApiResponseBodyMetricsResponse"];
                };
            };
        };
    };
    defaultEmergencyContact: {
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
                    "*/*": components["schemas"]["ApiResponseEmergencyContactResponse"];
                };
            };
        };
    };
    summaries: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["UserSummariesRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseListUserSummaryResponse"];
                };
            };
        };
    };
}
