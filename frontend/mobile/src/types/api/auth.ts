/**
 * File SINH TỰ ĐỘNG bằng `npm run gen:api` từ auth.json. KHÔNG sửa tay.
 */

export interface paths {
    "/api/v1/admin/auth/accounts/{accountId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Xem tài khoản
         * @description Kèm thời điểm đăng nhập gần nhất và tình trạng tạm khóa đăng nhập.
         */
        get: operations["getAccount"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/auth/accounts/{accountId}/logins": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lịch sử đăng nhập
         * @description 20 lần mở phiên gần nhất (đăng nhập, xác thực đăng ký, đổi mật khẩu): sid, IP, User-Agent. current = phiên đang hiện hành của tài khoản một phiên.
         */
        get: operations["loginHistory"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/auth/accounts/{accountId}/status": {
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
         * Khóa / mở khóa tài khoản
         * @description action = LOCK: khóa, tài khoản bị đăng xuất khỏi mọi thiết bị; action = UNLOCK: mở khóa. Không áp dụng cho tài khoản quản trị. Thay cho PATCH .../lock và .../unlock.
         */
        patch: operations["changeStatus"];
        trace?: never;
    };
    "/api/v1/admin/auth/accounts/{accountId}/status-history": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lịch sử trạng thái
         * @description Các lần chuyển trạng thái, mới nhất trước.
         */
        get: operations["statusHistory"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/account": {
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
         * Xóa tài khoản
         * @description Cần mật khẩu hiện tại. Tài khoản bị xóa và đăng xuất khỏi mọi thiết bị; email/sdt có thể dùng để đăng ký lại.
         */
        delete: operations["deleteAccount"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/email/change-confirm": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Xác nhận đổi email
         * @description Nhập OTP đã gửi tới email mới.
         */
        post: operations["confirmEmailChange"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/email/change-request": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Yêu cầu đổi email
         * @description Cần mật khẩu hiện tại. Gửi OTP tới email mới; email chỉ được đổi sau khi xác nhận OTP.
         */
        post: operations["requestEmailChange"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/login": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Đăng nhập
         * @description Đăng nhập bằng email hoặc số điện thoại. Sai mật khẩu 5 lần liên tiếp thì bị tạm khóa đăng nhập 15 phút.
         */
        post: operations["login"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/logout": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Đăng xuất
         * @description Vô hiệu hóa access token hiện tại và refresh token của thiết bị này.
         */
        post: operations["logout"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/me": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Thông tin tài khoản
         * @description Email, số điện thoại, vai trò, trạng thái của tài khoản đang đăng nhập.
         */
        get: operations["me"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/otp/resend": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Gửi lại OTP
         * @description Gửi lại mã cho đăng ký (REGISTER) hoặc quên mật khẩu (RESET_PASSWORD). Mỗi lần gửi cách nhau ít nhất 60 giây.
         */
        post: operations["resendOtp"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/password": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        /**
         * Đổi mật khẩu
         * @description Đăng xuất mọi thiết bị khác và trả về cặp token mới cho thiết bị hiện tại. Tài khoản tạo từ Google/Facebook chưa có mật khẩu (hasPassword = false) đặt mật khẩu lần đầu, bỏ trống currentPassword.
         */
        put: operations["changePassword"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/password/forgot": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Quên mật khẩu
         * @description Gửi OTP đặt lại mật khẩu về email của tài khoản (kể cả khi nhập số điện thoại).
         */
        post: operations["forgotPassword"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/password/forgot/verify": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Xác thực OTP quên mật khẩu
         * @description Đúng OTP thì nhận reset token dùng một lần, hiệu lực 10 phút.
         */
        post: operations["verifyResetOtp"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/password/reset": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Đặt lại mật khẩu
         * @description Đặt mật khẩu mới bằng reset token. Mọi thiết bị bị đăng xuất, người dùng phải đăng nhập lại.
         */
        post: operations["resetPassword"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/phone": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        /**
         * Đổi số điện thoại
         * @description Cần nhập mật khẩu hiện tại để xác nhận; tài khoản chưa có mật khẩu gửi socialProvider + socialToken.
         */
        put: operations["changePhone"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/refresh": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Làm mới token
         * @description Đổi refresh token lấy cặp token mới. Refresh token cũ mất hiệu lực ngay; dùng lại token cũ sẽ đăng xuất mọi thiết bị.
         */
        post: operations["refresh"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/register": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Đăng ký tài khoản
         * @description Tạo tài khoản ở trạng thái chờ xác thực và gửi OTP 6 chữ số tới email. OTP hết hạn sau 5 phút.
         */
        post: operations["register"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/register/verify": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Xác thực email đăng ký
         * @description Nhập OTP đã gửi qua email. Thành công thì tài khoản được kích hoạt và trả về token để vào app ngay.
         */
        post: operations["verifyRegistration"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/social": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Đăng nhập / đăng ký bằng Google hoặc Facebook
         * @description GOOGLE: token là ID token; FACEBOOK: token là user access token. Backend tự kiểm tra token với nhà cung cấp. Chưa có tài khoản thì tạo luôn (newAccount = true). Email Facebook trùng tài khoản có sẵn: lỗi 2028, đăng nhập bằng mật khẩu rồi liên kết trong cài đặt.
         */
        post: operations["socialLogin"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/social/{provider}": {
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
         * Gỡ liên kết Google / Facebook
         * @description Từ chối (2032) nếu tài khoản chưa có mật khẩu và đây là cách đăng nhập duy nhất.
         */
        delete: operations["unlinkSocial"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/auth/social/link": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Liên kết Google / Facebook
         * @description Gắn thêm một tài khoản Google/Facebook để đăng nhập. Token như POST /auth/social.
         */
        post: operations["linkSocial"];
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
        /** @description Thông tin tài khoản đăng nhập */
        AccountResponse: {
            /** Format: date-time */
            createdAt?: string;
            email?: string;
            /** Format: date-time */
            emailVerifiedAt?: string;
            /** @description false: tài khoản tạo từ Google/Facebook chưa đặt mật khẩu. PUT /auth/password đặt lần đầu không cần mật khẩu cũ; đổi email/số điện thoại/xóa tài khoản cần socialProvider + socialToken thay mật khẩu */
            hasPassword?: boolean;
            /** Format: uuid */
            id?: string;
            /**
             * @description Google/Facebook đã liên kết; dùng cho màn hình cài đặt đăng nhập
             * @example [
             *       "GOOGLE"
             *     ]
             */
            linkedProviders?: ("GOOGLE" | "FACEBOOK")[];
            phoneNumber?: string;
            /** @description false thì app chuyển sang màn hình nhập hồ sơ lần đầu */
            profileCompleted?: boolean;
            /** @enum {string} */
            role?: "USER" | "ADMIN";
            /** @enum {string} */
            status?: "PENDING_VERIFICATION" | "ACTIVE" | "LOCKED" | "DELETED";
        };
        /** @description Khóa hoặc mở khóa tài khoản, kèm lý do (bắt buộc để lưu vết) */
        AccountStatusChangeRequest: {
            /**
             * @description LOCK: khóa và đăng xuất mọi thiết bị; UNLOCK: mở khóa
             * @example LOCK
             * @enum {string}
             */
            action: "LOCK" | "UNLOCK";
            /**
             * @description Lý do
             * @example Vi phạm điều khoản sử dụng
             */
            reason: string;
        };
        /** @description Một lần chuyển trạng thái tài khoản */
        AccountStatusLogResponse: {
            /** Format: date-time */
            createdAt?: string;
            /** @enum {string} */
            fromStatus?: "PENDING_VERIFICATION" | "ACTIVE" | "LOCKED" | "DELETED";
            /** Format: int64 */
            id?: number;
            /**
             * Format: uuid
             * @description Id người thực hiện (admin hoặc chính chủ tài khoản)
             */
            performedBy?: string;
            reason?: string;
            /** @enum {string} */
            toStatus?: "PENDING_VERIFICATION" | "ACTIVE" | "LOCKED" | "DELETED";
        };
        /** @description Thông tin tài khoản dành cho quản trị viên */
        AdminAccountResponse: {
            /** Format: date-time */
            createdAt?: string;
            email?: string;
            /** Format: date-time */
            emailVerifiedAt?: string;
            /** Format: int32 */
            failedLoginCount?: number;
            /** @description false: tài khoản tạo từ mạng xã hội chưa đặt mật khẩu */
            hasPassword?: boolean;
            /** Format: uuid */
            id?: string;
            /**
             * Format: date-time
             * @description Lần đăng nhập thành công gần nhất
             */
            lastLoginAt?: string;
            /** @description Google/Facebook đã liên kết */
            linkedProviders?: ("GOOGLE" | "FACEBOOK")[];
            /**
             * Format: date-time
             * @description Thời điểm hết tạm khóa do đăng nhập sai nhiều lần
             */
            loginLockedUntil?: string;
            phoneNumber?: string;
            profileCompleted?: boolean;
            /** @enum {string} */
            role?: "USER" | "ADMIN";
            /** @enum {string} */
            status?: "PENDING_VERIFICATION" | "ACTIVE" | "LOCKED" | "DELETED";
        };
        ApiResponseAccountResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["AccountResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseAdminAccountResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["AdminAccountResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseAuthTokenResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["AuthTokenResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseListLoginHistoryResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["LoginHistoryResponse"][];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseOtpSentResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["OtpSentResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponsePageResponseAccountStatusLogResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["PageResponseAccountStatusLogResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseRegisterResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["RegisterResponse"];
            /** Format: date-time */
            timestamp?: string;
        };
        ApiResponseResetTokenResponse: {
            /** Format: int32 */
            code?: number;
            errors?: {
                [key: string]: string;
            };
            message?: string;
            result?: components["schemas"]["ResetTokenResponse"];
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
        /** @description Cặp token đăng nhập */
        AuthTokenResponse: {
            /** @description Gửi trong header Authorization: Bearer <accessToken> */
            accessToken?: string;
            /**
             * Format: int64
             * @description Thời gian sống của access token (giây)
             */
            accessTokenExpiresIn?: number;
            account?: components["schemas"]["AccountResponse"];
            /** @description Chỉ có ý nghĩa ở POST /auth/social: true khi tài khoản vừa được tạo (đăng ký lần đầu). App nên đưa người dùng vào màn hình nhập hồ sơ / số điện thoại */
            newAccount?: boolean;
            /** @description Dùng để lấy access token mới khi hết hạn; mỗi lần làm mới sẽ nhận refresh token mới */
            refreshToken?: string;
            /**
             * Format: int64
             * @description Thời gian sống của refresh token (giây)
             */
            refreshTokenExpiresIn?: number;
            tokenType?: string;
        };
        /** @description Yêu cầu đổi email; OTP được gửi tới email mới */
        ChangeEmailRequest: {
            /**
             * @description Email mới
             * @example email.moi@gmail.com
             */
            newEmail: string;
            /**
             * @description Mật khẩu hiện tại. Tài khoản tạo từ Google/Facebook chưa có mật khẩu (hasPassword = false) thì gửi socialProvider + socialToken thay thế
             * @example Password123
             */
            password?: string;
            /**
             * @description Chỉ dùng khi tài khoản chưa có mật khẩu: nhà cung cấp đã liên kết
             * @example GOOGLE
             * @enum {string}
             */
            socialProvider?: "GOOGLE" | "FACEBOOK";
            /** @description Chỉ dùng khi tài khoản chưa có mật khẩu: token MỚI lấy từ SDK của nhà cung cấp đó (Google: ID token, Facebook: access token), để xác nhận đúng chủ tài khoản */
            socialToken?: string;
        };
        /** @description Đổi mật khẩu khi đang đăng nhập */
        ChangePasswordRequest: {
            /**
             * @description Nhập lại mật khẩu mới
             * @example NewPassword123
             */
            confirmNewPassword: string;
            /**
             * @description Mật khẩu hiện tại. Bỏ trống khi tài khoản tạo từ Google/Facebook đặt mật khẩu lần đầu
             * @example Password123
             */
            currentPassword?: string;
            /**
             * @description Mật khẩu mới
             * @example NewPassword123
             */
            newPassword: string;
        };
        /** @description Đổi số điện thoại (cần xác nhận bằng mật khẩu, hoặc token mạng xã hội nếu chưa có mật khẩu) */
        ChangePhoneRequest: {
            /**
             * @description Số điện thoại mới
             * @example 0987654321
             */
            newPhoneNumber: string;
            /**
             * @description Mật khẩu hiện tại. Tài khoản tạo từ Google/Facebook chưa có mật khẩu (hasPassword = false) thì gửi socialProvider + socialToken thay thế
             * @example Password123
             */
            password?: string;
            /**
             * @description Chỉ dùng khi tài khoản chưa có mật khẩu: nhà cung cấp đã liên kết
             * @example GOOGLE
             * @enum {string}
             */
            socialProvider?: "GOOGLE" | "FACEBOOK";
            /** @description Chỉ dùng khi tài khoản chưa có mật khẩu: token MỚI lấy từ SDK của nhà cung cấp đó (Google: ID token, Facebook: access token), để xác nhận đúng chủ tài khoản */
            socialToken?: string;
        };
        /** @description Xác nhận đổi email bằng OTP gửi tới email mới */
        ConfirmEmailChangeRequest: {
            /**
             * @description Mã OTP 6 chữ số
             * @example 123456
             */
            otp: string;
        };
        /** @description Xóa tài khoản (cần xác nhận bằng mật khẩu, hoặc token mạng xã hội nếu chưa có mật khẩu) */
        DeleteAccountRequest: {
            /**
             * @description Mật khẩu hiện tại. Tài khoản tạo từ Google/Facebook chưa có mật khẩu (hasPassword = false) thì gửi socialProvider + socialToken thay thế
             * @example Password123
             */
            password?: string;
            /**
             * @description Lý do xóa (tùy chọn)
             * @example Không còn sử dụng
             */
            reason?: string;
            /**
             * @description Chỉ dùng khi tài khoản chưa có mật khẩu: nhà cung cấp đã liên kết
             * @example GOOGLE
             * @enum {string}
             */
            socialProvider?: "GOOGLE" | "FACEBOOK";
            /** @description Chỉ dùng khi tài khoản chưa có mật khẩu: token MỚI lấy từ SDK của nhà cung cấp đó (Google: ID token, Facebook: access token), để xác nhận đúng chủ tài khoản */
            socialToken?: string;
        };
        /** @description Yêu cầu đặt lại mật khẩu */
        ForgotPasswordRequest: {
            /**
             * @description Email hoặc số điện thoại; OTP luôn gửi về email của tài khoản
             * @example 0912345678
             */
            identifier: string;
        };
        /** @description Một lần đăng nhập (mở phiên mới) */
        LoginHistoryResponse: {
            /** @description true nếu đây là phiên đang hiện hành (chỉ có với tài khoản một phiên) */
            current?: boolean;
            ipAddress?: string;
            /** Format: date-time */
            loggedInAt?: string;
            /** @enum {string} */
            method?: "LOGIN" | "REGISTRATION_VERIFIED" | "PASSWORD_CHANGED" | "REFRESH_MIGRATED" | "GOOGLE" | "FACEBOOK";
            /** @description Mã phiên (claim sid trong JWT) */
            sessionId?: string;
            userAgent?: string;
        };
        /** @description Đăng nhập bằng email hoặc số điện thoại */
        LoginRequest: {
            /**
             * @description Email hoặc số điện thoại
             * @example nguyenvana@gmail.com
             */
            identifier: string;
            /**
             * @description Mật khẩu
             * @example Password123
             */
            password: string;
        };
        /** @description Đăng xuất khỏi thiết bị hiện tại */
        LogoutRequest: {
            /** @description Refresh token của thiết bị hiện tại */
            refreshToken: string;
        };
        /** @description Kết quả gửi OTP */
        OtpSentResponse: {
            /**
             * @description Email nhận mã đã được che bớt
             * @example ng***@gmail.com
             */
            maskedEmail?: string;
            /**
             * Format: int64
             * @description Thời hạn của mã (giây)
             * @example 300
             */
            otpExpiresInSeconds?: number;
            /**
             * Format: int64
             * @description Số giây phải chờ trước khi được gửi lại
             * @example 60
             */
            resendAvailableInSeconds?: number;
        };
        PageResponseAccountStatusLogResponse: {
            hasNext?: boolean;
            items?: components["schemas"]["AccountStatusLogResponse"][];
            /** Format: int32 */
            page?: number;
            /** Format: int32 */
            size?: number;
            /** Format: int64 */
            totalElements?: number;
            /** Format: int32 */
            totalPages?: number;
        };
        /** @description Làm mới access token bằng refresh token */
        RefreshTokenRequest: {
            /** @description Refresh token nhận được khi đăng nhập */
            refreshToken: string;
        };
        /** @description Thông tin đăng ký tài khoản mới */
        RegisterRequest: {
            /**
             * @description Nhập lại mật khẩu
             * @example Password123
             */
            confirmPassword: string;
            /**
             * @description Tên hiển thị, được chuyển sang User Service
             * @example Nguyễn Văn A
             */
            displayName: string;
            /**
             * @description Email, dùng để nhận OTP và đăng nhập
             * @example nguyenvana@gmail.com
             */
            email: string;
            /**
             * @description Mật khẩu 8-64 ký tự, có chữ hoa, chữ thường và chữ số
             * @example Password123
             */
            password: string;
            /**
             * @description Số điện thoại Việt Nam (0xxx, 84xxx hoặc +84xxx)
             * @example 0912345678
             */
            phoneNumber: string;
        };
        /** @description Kết quả đăng ký: tài khoản chờ xác thực OTP */
        RegisterResponse: {
            /** Format: uuid */
            accountId?: string;
            email?: string;
            otp?: components["schemas"]["OtpSentResponse"];
            /** @enum {string} */
            status?: "PENDING_VERIFICATION" | "ACTIVE" | "LOCKED" | "DELETED";
        };
        /** @description Gửi lại mã OTP */
        ResendOtpRequest: {
            /**
             * @description Email hoặc số điện thoại
             * @example nguyenvana@gmail.com
             */
            identifier: string;
            /**
             * @description Mục đích: REGISTER hoặc RESET_PASSWORD
             * @example REGISTER
             * @enum {string}
             */
            purpose: "REGISTER" | "RESET_PASSWORD" | "CHANGE_EMAIL";
        };
        /** @description Đặt mật khẩu mới bằng reset token */
        ResetPasswordRequest: {
            /**
             * @description Nhập lại mật khẩu mới
             * @example NewPassword123
             */
            confirmNewPassword: string;
            /**
             * @description Mật khẩu mới
             * @example NewPassword123
             */
            newPassword: string;
            /** @description Reset token nhận được sau khi xác thực OTP */
            resetToken: string;
        };
        /** @description Token dùng một lần để đặt lại mật khẩu */
        ResetTokenResponse: {
            /**
             * Format: int64
             * @description Thời hạn của reset token (giây)
             * @example 600
             */
            expiresInSeconds?: number;
            resetToken?: string;
        };
        /** @description Liên kết thêm Google hoặc Facebook vào tài khoản đang đăng nhập */
        SocialLinkRequest: {
            /**
             * @description Nhà cung cấp
             * @example GOOGLE
             * @enum {string}
             */
            provider: "GOOGLE" | "FACEBOOK";
            /** @description GOOGLE: ID token (idToken từ Google Sign-In SDK). FACEBOOK: user access token từ Facebook Login SDK */
            token: string;
        };
        /** @description Đăng nhập / đăng ký bằng Google hoặc Facebook */
        SocialLoginRequest: {
            /**
             * @description Nhà cung cấp
             * @example GOOGLE
             * @enum {string}
             */
            provider: "GOOGLE" | "FACEBOOK";
            /** @description GOOGLE: ID token (idToken từ Google Sign-In SDK). FACEBOOK: user access token từ Facebook Login SDK */
            token: string;
        };
        /** @description Xác thực email đăng ký bằng OTP */
        VerifyRegistrationRequest: {
            /**
             * @description Email đã dùng khi đăng ký
             * @example nguyenvana@gmail.com
             */
            email: string;
            /**
             * @description Mã OTP 6 chữ số gửi qua email
             * @example 123456
             */
            otp: string;
        };
        /** @description Xác thực OTP quên mật khẩu để nhận reset token */
        VerifyResetOtpRequest: {
            /**
             * @description Email hoặc số điện thoại đã dùng khi yêu cầu
             * @example 0912345678
             */
            identifier: string;
            /**
             * @description Mã OTP 6 chữ số
             * @example 123456
             */
            otp: string;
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
    getAccount: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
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
                    "*/*": components["schemas"]["ApiResponseAdminAccountResponse"];
                };
            };
        };
    };
    loginHistory: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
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
                    "*/*": components["schemas"]["ApiResponseListLoginHistoryResponse"];
                };
            };
        };
    };
    changeStatus: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["AccountStatusChangeRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAdminAccountResponse"];
                };
            };
        };
    };
    statusHistory: {
        parameters: {
            query?: {
                page?: number;
                size?: number;
            };
            header?: never;
            path: {
                accountId: string;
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
                    "*/*": components["schemas"]["ApiResponsePageResponseAccountStatusLogResponse"];
                };
            };
        };
    };
    deleteAccount: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DeleteAccountRequest"];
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
    confirmEmailChange: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ConfirmEmailChangeRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAccountResponse"];
                };
            };
        };
    };
    requestEmailChange: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ChangeEmailRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseOtpSentResponse"];
                };
            };
        };
    };
    login: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LoginRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAuthTokenResponse"];
                };
            };
        };
    };
    logout: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LogoutRequest"];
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
    me: {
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
                    "*/*": components["schemas"]["ApiResponseAccountResponse"];
                };
            };
        };
    };
    resendOtp: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ResendOtpRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseOtpSentResponse"];
                };
            };
        };
    };
    changePassword: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ChangePasswordRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAuthTokenResponse"];
                };
            };
        };
    };
    forgotPassword: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ForgotPasswordRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseOtpSentResponse"];
                };
            };
        };
    };
    verifyResetOtp: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["VerifyResetOtpRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseResetTokenResponse"];
                };
            };
        };
    };
    resetPassword: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ResetPasswordRequest"];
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
    changePhone: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ChangePhoneRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAccountResponse"];
                };
            };
        };
    };
    refresh: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["RefreshTokenRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAuthTokenResponse"];
                };
            };
        };
    };
    register: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["RegisterRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseRegisterResponse"];
                };
            };
        };
    };
    verifyRegistration: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["VerifyRegistrationRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAuthTokenResponse"];
                };
            };
        };
    };
    socialLogin: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SocialLoginRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAuthTokenResponse"];
                };
            };
        };
    };
    unlinkSocial: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                provider: "GOOGLE" | "FACEBOOK";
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
                    "*/*": components["schemas"]["ApiResponseAccountResponse"];
                };
            };
        };
    };
    linkSocial: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SocialLinkRequest"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "*/*": components["schemas"]["ApiResponseAccountResponse"];
                };
            };
        };
    };
}
