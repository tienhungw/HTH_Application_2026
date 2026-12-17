/**
 * File SINH TỰ ĐỘNG bằng `npm run gen:api` từ route.json. KHÔNG sửa tay.
 */

export interface paths {
    "/api/v1/admin/routes/ranker": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Bộ xếp hạng đang triển khai
         * @description Phiên bản ACTIVE (gói core_B của nhóm hoặc bản huấn luyện lại), chỉ số đánh giá, dữ liệu huấn luyện, ngưỡng của job, số lượt phản hồi hợp lệ hiện có, job gần nhất, phiên bản sẽ quay về nếu rollback.
         */
        get: operations["ranker_api_v1_admin_routes_ranker_get"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/routes/ranker/jobs": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lịch sử job
         * @description Mới nhất trước, kèm kết quả kiểm tra ngưỡng (checks) và NDCG@3 của bản mới / bản đang chạy.
         */
        get: operations["jobs_api_v1_admin_routes_ranker_jobs_get"];
        put?: never;
        /**
         * Chạy job ngay (vẫn kiểm tra ngưỡng)
         * @description Như job 02:00: chưa đủ ngưỡng (lượt hợp lệ mới, số người, số ngày) thì SKIPPED; đủ thì huấn luyện lại core_B và chỉ thay khi NDCG@3 không kém bản đang chạy quá ngưỡng. Chạy nền, trả jobId ngay (HTTP 202); theo dõi ở /ranker/jobs. Đang có job khác: 8009.
         */
        post: operations["run_job_api_v1_admin_routes_ranker_jobs_post"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/routes/ranker/rollback": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Quay về phiên bản trước
         * @description Bản đang chạy → RETIRED, bản trước nó (previousVersion) → ACTIVE, nạp lại ngay. Bản đang chạy là gói gốc của nhóm (không có bản trước): 8011.
         */
        post: operations["rollback_api_v1_admin_routes_ranker_rollback_post"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/routes/ranker/versions": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Lịch sử phiên bản
         * @description Mới nhất trước: ACTIVE, RETIRED (đã thay hoặc đã rollback), REJECTED (kém hơn bản đang chạy).
         */
        get: operations["versions_api_v1_admin_routes_ranker_versions_get"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/admin/routes/statistics": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Thống kê gợi ý tuyến
         * @description Trong `days` ngày gần nhất (1–365): số lần gợi ý theo kiểu tuyến, thời gian trả lời trung bình và p95, tỉ lệ có tuyến được chọn, tỉ lệ chọn tuyến hạng 1, điểm đánh giá trung bình, phân bố tag.
         */
        get: operations["statistics_api_v1_admin_routes_statistics_get"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/routes/{routeId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Chi tiết một tuyến
         * @description Một Feature GeoJSON (LineString kinh độ trước, vĩ độ sau) kèm khoảng cách, thời gian, điểm và điểm nổi bật. Không có thì 8006.
         */
        get: operations["get_api_v1_routes__routeId__get"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/routes/suggestions": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Gợi ý tuyến chạy
         * @description Đổi mục tiêu (quãng đường hoặc calo) sang quãng đường, sinh tuyến vòng (A1 + A2 song song) hoặc tuyến thẳng (OW1), chấm điểm theo luật có xét thời tiết, trả 5 tuyến tốt nhất dạng GeoJSON. Lỗi: 8001 ngoài vùng bản đồ, 8002 không tìm được tuyến, 8003 mục tiêu ngoài 1–30 km, 8004 thiếu cân nặng (mục tiêu calo), 8008 hệ thống bận.
         */
        post: operations["create_api_v1_routes_suggestions_post"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/routes/suggestions/{requestId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Xem lại một lần gợi ý
         * @description Trả lại đúng kết quả của lần gợi ý (5 tuyến đã hiển thị). Chỉ người tạo xem được; người khác nhận 8005.
         */
        get: operations["get_api_v1_routes_suggestions__requestId__get"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/v1/routes/weather": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Thời tiết tại vị trí
         * @description Nhiệt độ, mưa, gió, chất lượng không khí (AQI 1–5), trời tối hay sáng. Cache 15 phút theo ô 0,05°: lần gọi sau trong cùng ô trả source = CACHE. Không có dữ liệu thì source = UNAVAILABLE.
         */
        get: operations["current_api_v1_routes_weather_get"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/health": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Tình trạng service
         * @description UP khi đồ thị đã nạp và kết nối được PostgreSQL, Redis; ngược lại DOWN (HTTP 503).
         */
        get: operations["health_health_get"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/internal/routes/{routeId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Tuyến cho Running Service
         * @description Gọi khi bắt đầu chạy theo tuyến: hình học, điểm đầu, điểm cuối. Cần header X-Internal-Token.
         */
        get: operations["get_internal_routes__routeId__get"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/internal/routes/{routeId}/selections": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Ghi nhận tuyến được chọn
         * @description Running gọi khi người dùng chạy theo tuyến. Gọi lại cùng runId và cùng tuyến vẫn thành công; runId đã gắn tuyến khác trả 8007. Đây là nhãn "được chọn" để huấn luyện mô hình xếp hạng.
         */
        post: operations["select_internal_routes__routeId__selections_post"];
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
        /**
         * ApiResponse[InternalRouteResponse]
         * @description Dạng trả về chung của mọi API
         */
        ApiResponse_InternalRouteResponse_: {
            /**
             * Code
             * @default 1000
             */
            code: number;
            /**
             * Errors
             * @description Chỉ có khi lỗi validation
             */
            errors?: {
                [key: string]: string;
            } | null;
            /** Message */
            message: string;
            result?: components["schemas"]["InternalRouteResponse"] | null;
            /** Timestamp */
            timestamp?: string;
        };
        /**
         * ApiResponse[RankerJobPage]
         * @description Dạng trả về chung của mọi API
         */
        ApiResponse_RankerJobPage_: {
            /**
             * Code
             * @default 1000
             */
            code: number;
            /**
             * Errors
             * @description Chỉ có khi lỗi validation
             */
            errors?: {
                [key: string]: string;
            } | null;
            /** Message */
            message: string;
            result?: components["schemas"]["RankerJobPage"] | null;
            /** Timestamp */
            timestamp?: string;
        };
        /**
         * ApiResponse[RankerJobStartedResponse]
         * @description Dạng trả về chung của mọi API
         */
        ApiResponse_RankerJobStartedResponse_: {
            /**
             * Code
             * @default 1000
             */
            code: number;
            /**
             * Errors
             * @description Chỉ có khi lỗi validation
             */
            errors?: {
                [key: string]: string;
            } | null;
            /** Message */
            message: string;
            result?: components["schemas"]["RankerJobStartedResponse"] | null;
            /** Timestamp */
            timestamp?: string;
        };
        /**
         * ApiResponse[RankerStatusResponse]
         * @description Dạng trả về chung của mọi API
         */
        ApiResponse_RankerStatusResponse_: {
            /**
             * Code
             * @default 1000
             */
            code: number;
            /**
             * Errors
             * @description Chỉ có khi lỗi validation
             */
            errors?: {
                [key: string]: string;
            } | null;
            /** Message */
            message: string;
            result?: components["schemas"]["RankerStatusResponse"] | null;
            /** Timestamp */
            timestamp?: string;
        };
        /**
         * ApiResponse[RankerVersionPage]
         * @description Dạng trả về chung của mọi API
         */
        ApiResponse_RankerVersionPage_: {
            /**
             * Code
             * @default 1000
             */
            code: number;
            /**
             * Errors
             * @description Chỉ có khi lỗi validation
             */
            errors?: {
                [key: string]: string;
            } | null;
            /** Message */
            message: string;
            result?: components["schemas"]["RankerVersionPage"] | null;
            /** Timestamp */
            timestamp?: string;
        };
        /**
         * ApiResponse[RouteFeature]
         * @description Dạng trả về chung của mọi API
         */
        ApiResponse_RouteFeature_: {
            /**
             * Code
             * @default 1000
             */
            code: number;
            /**
             * Errors
             * @description Chỉ có khi lỗi validation
             */
            errors?: {
                [key: string]: string;
            } | null;
            /** Message */
            message: string;
            result?: components["schemas"]["RouteFeature"] | null;
            /** Timestamp */
            timestamp?: string;
        };
        /**
         * ApiResponse[RouteStatisticsResponse]
         * @description Dạng trả về chung của mọi API
         */
        ApiResponse_RouteStatisticsResponse_: {
            /**
             * Code
             * @default 1000
             */
            code: number;
            /**
             * Errors
             * @description Chỉ có khi lỗi validation
             */
            errors?: {
                [key: string]: string;
            } | null;
            /** Message */
            message: string;
            result?: components["schemas"]["RouteStatisticsResponse"] | null;
            /** Timestamp */
            timestamp?: string;
        };
        /**
         * ApiResponse[SelectionResponse]
         * @description Dạng trả về chung của mọi API
         */
        ApiResponse_SelectionResponse_: {
            /**
             * Code
             * @default 1000
             */
            code: number;
            /**
             * Errors
             * @description Chỉ có khi lỗi validation
             */
            errors?: {
                [key: string]: string;
            } | null;
            /** Message */
            message: string;
            result?: components["schemas"]["SelectionResponse"] | null;
            /** Timestamp */
            timestamp?: string;
        };
        /**
         * ApiResponse[SuggestionResponse]
         * @description Dạng trả về chung của mọi API
         */
        ApiResponse_SuggestionResponse_: {
            /**
             * Code
             * @default 1000
             */
            code: number;
            /**
             * Errors
             * @description Chỉ có khi lỗi validation
             */
            errors?: {
                [key: string]: string;
            } | null;
            /** Message */
            message: string;
            result?: components["schemas"]["SuggestionResponse"] | null;
            /** Timestamp */
            timestamp?: string;
        };
        /**
         * ApiResponse[WeatherSnapshot]
         * @description Dạng trả về chung của mọi API
         */
        ApiResponse_WeatherSnapshot_: {
            /**
             * Code
             * @default 1000
             */
            code: number;
            /**
             * Errors
             * @description Chỉ có khi lỗi validation
             */
            errors?: {
                [key: string]: string;
            } | null;
            /** Message */
            message: string;
            result?: components["schemas"]["WeatherSnapshot"] | null;
            /** Timestamp */
            timestamp?: string;
        };
        /** ComponentScore */
        ComponentScore: {
            /**
             * Score
             * @description Điểm thành phần 0–1
             */
            score: number;
            /**
             * Weight
             * @description Trọng số sau khi chuẩn hóa
             */
            weight: number;
        };
        /** HTTPValidationError */
        HTTPValidationError: {
            /** Detail */
            detail?: components["schemas"]["ValidationError"][];
        };
        /** InternalRouteResponse */
        InternalRouteResponse: {
            /** Distancem */
            distanceM: number;
            endPoint: components["schemas"]["LatLng"];
            geometry: components["schemas"]["LineStringGeometry"];
            /**
             * Requestid
             * Format: uuid
             */
            requestId: string;
            /**
             * Routeid
             * Format: uuid
             */
            routeId: string;
            /** Routetype */
            routeType: string;
            startPoint: components["schemas"]["LatLng"];
        };
        /** LatLng */
        LatLng: {
            /** Lat */
            lat: number;
            /** Lng */
            lng: number;
        };
        /** LineStringGeometry */
        LineStringGeometry: {
            /**
             * Coordinates
             * @description [kinh độ, vĩ độ]
             */
            coordinates: number[][];
            /**
             * Type
             * @default LineString
             * @constant
             */
            type: "LineString";
        };
        /** RankerJobPage */
        RankerJobPage: {
            /** Hasnext */
            hasNext: boolean;
            /** Items */
            items: components["schemas"]["RankerJobResponse"][];
            /** Page */
            page: number;
            /** Size */
            size: number;
            /** Totalelements */
            totalElements: number;
            /** Totalpages */
            totalPages: number;
        };
        /** RankerJobResponse */
        RankerJobResponse: {
            /**
             * Activeversion
             * @description Bản đang chạy lúc job bắt đầu
             */
            activeVersion?: string | null;
            /**
             * Checks
             * @description Ngưỡng: new_feedback, new_users, days_since_last (value, min, ok)
             */
            checks?: Record<string, never>;
            /** Finishedat */
            finishedAt?: string | null;
            /**
             * Id
             * Format: uuid
             */
            id: string;
            /** Message */
            message?: string | null;
            /** Metrics */
            metrics?: Record<string, never>;
            /**
             * Modelversion
             * @description Bản mới huấn luyện (nếu có)
             */
            modelVersion?: string | null;
            /** Startedat */
            startedAt: string;
            /**
             * Status
             * @description RUNNING, SKIPPED (chưa đủ ngưỡng), PROMOTED (đã thay mô hình), REJECTED (giữ bản cũ), FAILED
             */
            status: string;
            /**
             * Trigger
             * @description SCHEDULE (02:00) hoặc MANUAL
             */
            trigger: string;
        };
        /** RankerJobStartedResponse */
        RankerJobStartedResponse: {
            /**
             * Jobid
             * Format: uuid
             */
            jobId: string;
        };
        /** RankerStatusResponse */
        RankerStatusResponse: {
            /** @description Bản ACTIVE trong database */
            active?: components["schemas"]["RankerVersionResponse"] | null;
            latestJob?: components["schemas"]["RankerJobResponse"] | null;
            /**
             * Loadedversion
             * @description Bản tiến trình đang dùng để xếp hạng
             */
            loadedVersion?: string | null;
            /**
             * Rollbackto
             * @description Phiên bản sẽ quay về nếu rollback (null: không có)
             */
            rollbackTo?: string | null;
            /**
             * Thresholds
             * @description Ngưỡng của job huấn luyện lại
             */
            thresholds: Record<string, never>;
            /**
             * Validfeedback
             * @description Số lượt phản hồi hợp lệ hiện có (chạy được tính, có ảnh chụp)
             */
            validFeedback: number;
        };
        /** RankerVersionPage */
        RankerVersionPage: {
            /** Hasnext */
            hasNext: boolean;
            /** Items */
            items: components["schemas"]["RankerVersionResponse"][];
            /** Page */
            page: number;
            /** Size */
            size: number;
            /** Totalelements */
            totalElements: number;
            /** Totalpages */
            totalPages: number;
        };
        /** RankerVersionResponse */
        RankerVersionResponse: {
            /** Activatedat */
            activatedAt?: string | null;
            /** Alpha */
            alpha?: number | null;
            /** Createdat */
            createdAt: string;
            /**
             * Metrics
             * @description NDCG@3 lúc đánh giá (LOPO của nhóm hoặc tập giữ lại của job)
             */
            metrics?: Record<string, never>;
            /** Ntrees */
            nTrees?: number | null;
            /**
             * Previousversion
             * @description Bản đang chạy trước khi bản này được kích hoạt
             */
            previousVersion?: string | null;
            /**
             * Ranker
             * @description core_B: 10 · Fuzzy S + hiệu chỉnh XGBoost 50 cây
             */
            ranker: string;
            /**
             * Source
             * @description BASELINE: gói của nhóm; RETRAINED: job huấn luyện lại
             */
            source: string;
            /**
             * Status
             * @description ACTIVE (đang chạy), RETIRED (đã thay / đã rollback), REJECTED (kém hơn)
             */
            status: string;
            /**
             * Trainedon
             * @description Số người / lượt khảo sát và phản hồi thật
             */
            trainedOn?: Record<string, never>;
            /** Version */
            version: string;
        };
        /** RouteFeature */
        RouteFeature: {
            geometry: components["schemas"]["LineStringGeometry"];
            properties: components["schemas"]["RouteProperties"];
            /**
             * Type
             * @default Feature
             * @constant
             */
            type: "Feature";
        };
        /** RouteFeatureCollection */
        RouteFeatureCollection: {
            /** Features */
            features: components["schemas"]["RouteFeature"][];
            /**
             * Type
             * @default FeatureCollection
             * @constant
             */
            type: "FeatureCollection";
        };
        /**
         * RoutePreferences
         * @description Sở thích đưa vào bộ xếp hạng (Fuzzy + XGBoost của nhóm). Không gửi / null = không khai báo (KHÔNG coi là false).
         */
        RoutePreferences: {
            /**
             * Avoidbusyroads
             * @description Tránh đường đông xe (tiêu chí đường lớn × 1,5)
             */
            avoidBusyRoads?: boolean | null;
            /**
             * Preferfewerturns
             * @description Muốn ít khúc rẽ (bật tiêu chí ít rẽ)
             */
            preferFewerTurns?: boolean | null;
            /**
             * Preferlowintersections
             * @description Muốn ít giao lộ (tiêu chí giao lộ × 1,5)
             */
            preferLowIntersections?: boolean | null;
        };
        /** RouteProperties */
        RouteProperties: {
            /**
             * Algorithm
             * @description A1, A2 (tuyến vòng) hoặc OW1 (tuyến thẳng)
             */
            algorithm: string;
            /** Distancem */
            distanceM: number;
            endPoint: components["schemas"]["LatLng"];
            /**
             * Estimatedcalories
             * @description Theo MET, chỉ có khi biết cân nặng
             */
            estimatedCalories?: number | null;
            /**
             * Estimateddurationsec
             * @description Quãng đường ÷ tốc độ đã dùng
             */
            estimatedDurationSec?: number | null;
            /**
             * Highlights
             * @description Tối đa 3 điểm nổi bật đã dịch
             */
            highlights?: string[];
            /**
             * Rank
             * @description Thứ hạng trong lần gợi ý (1 là tốt nhất)
             */
            rank?: number | null;
            /**
             * Rankingscore
             * @description Điểm xếp hạng của bộ xếp hạng (core_B: 10 · S + hiệu chỉnh XGBoost); rank sắp theo điểm này
             */
            rankingScore?: number | null;
            /**
             * Routeid
             * Format: uuid
             */
            routeId: string;
            /**
             * Score
             * @description Điểm Fuzzy S 0–1 (trung bình có trọng số của scoreBreakdown)
             */
            score?: number | null;
            /**
             * Scorebreakdown
             * @description Điểm từng tiêu chí Fuzzy: distanceMatch, fewIntersections, fewMajorRoads, fewTurns, dedicatedPaths, greenBlue, roundShape
             */
            scoreBreakdown?: {
                [key: string]: components["schemas"]["ComponentScore"];
            };
            startPoint: components["schemas"]["LatLng"];
        };
        /** RouteStatisticsResponse */
        RouteStatisticsResponse: {
            /** Averageelapsedms */
            averageElapsedMs?: number | null;
            /** Averagerating */
            averageRating?: number | null;
            /** Days */
            days: number;
            /** P95Elapsedms */
            p95ElapsedMs?: number | null;
            /**
             * Rank1Selectionrate
             * @description Tỉ lệ tuyến được chọn là tuyến hạng 1
             */
            rank1SelectionRate?: number | null;
            /** Ratings */
            ratings: number;
            /**
             * Selectionrate
             * @description Tỉ lệ lần gợi ý có tuyến được chọn
             */
            selectionRate?: number | null;
            /** Selections */
            selections: number;
            /** Suggestions */
            suggestions: number;
            /** Suggestionsbyroutetype */
            suggestionsByRouteType: {
                [key: string]: number;
            };
            /** Tagdistribution */
            tagDistribution: {
                [key: string]: number;
            };
        };
        /** SelectionRequest */
        SelectionRequest: {
            /**
             * Runid
             * Format: uuid
             * @description Id buổi chạy bên Running Service
             */
            runId: string;
            /**
             * Userid
             * Format: uuid
             * @description Người chạy
             */
            userId: string;
        };
        /** SelectionResponse */
        SelectionResponse: {
            /**
             * Requestid
             * Format: uuid
             */
            requestId: string;
            /**
             * Routeid
             * Format: uuid
             */
            routeId: string;
            /**
             * Runid
             * Format: uuid
             */
            runId: string;
            /** Selectedat */
            selectedAt: string;
        };
        /** SuggestionRequest */
        SuggestionRequest: {
            /**
             * Goaltype
             * @description Mục tiêu theo quãng đường hay calo
             * @enum {string}
             */
            goalType: "DISTANCE" | "CALORIES";
            /**
             * Goalvalue
             * @description DISTANCE: mét (1000–30000). CALORIES: kcal (50–3000)
             * @example 5000
             */
            goalValue: number;
            /**
             * Latitude
             * @description Vĩ độ điểm xuất phát
             * @example 20.9365631
             */
            latitude: number;
            /**
             * Longitude
             * @description Kinh độ điểm xuất phát
             * @example 105.7014037
             */
            longitude: number;
            /** @description Tùy chọn; thiếu thì xếp hạng như người dùng không khai báo sở thích */
            preferences?: components["schemas"]["RoutePreferences"] | null;
            /**
             * Routetype
             * @description LOOP: chạy vòng về điểm xuất phát; ONE_WAY: chạy thẳng tới điểm cách khoảng X km
             * @enum {string}
             */
            routeType: "LOOP" | "ONE_WAY";
        };
        /** SuggestionResponse */
        SuggestionResponse: {
            /** Assumedspeedkmh */
            assumedSpeedKmh?: number | null;
            /** Goaltype */
            goalType: string;
            /** Goalvalue */
            goalValue: number;
            /**
             * Requestid
             * Format: uuid
             */
            requestId: string;
            routes: components["schemas"]["RouteFeatureCollection"];
            /** Routetype */
            routeType: string;
            /** Scoringmode */
            scoringMode: string;
            /** Targetdistancem */
            targetDistanceM: number;
            weather: components["schemas"]["WeatherSnapshot"];
        };
        /** ValidationError */
        ValidationError: {
            /** Location */
            loc: (string | number)[];
            /** Message */
            msg: string;
            /** Error Type */
            type: string;
        };
        /** WeatherSnapshot */
        WeatherSnapshot: {
            /**
             * Aqi
             * @description Chất lượng không khí thang 1–5 của OpenWeatherMap
             */
            aqi?: number | null;
            /**
             * Cloudspct
             * @description Mây (%)
             */
            cloudsPct?: number | null;
            /**
             * Condition
             * @description Mã thời tiết chính, ví dụ Rain, Clear
             */
            condition?: string | null;
            /**
             * Description
             * @description Mô tả tiếng Việt của OpenWeatherMap
             */
            description?: string | null;
            /**
             * Feelslikec
             * @description Cảm giác như (°C)
             */
            feelsLikeC?: number | null;
            /**
             * Humiditypct
             * @description Độ ẩm (%)
             */
            humidityPct?: number | null;
            /**
             * Isdark
             * @description Trời tối (theo giờ mặt trời mọc/lặn)
             */
            isDark?: boolean | null;
            /**
             * Observedat
             * @description Thời điểm quan trắc (UTC)
             */
            observedAt?: string | null;
            /**
             * Pm25
             * @description Bụi PM2.5 (µg/m³)
             */
            pm25?: number | null;
            /**
             * Rain1Hmm
             * @description Mưa 1 giờ qua (mm), không có mưa = 0
             */
            rain1hMm?: number | null;
            /**
             * Source
             * @description Nguồn dữ liệu
             * @enum {string}
             */
            source: "OPENWEATHER" | "CACHE" | "UNAVAILABLE";
            /**
             * Temperaturec
             * @description Nhiệt độ (°C)
             */
            temperatureC?: number | null;
            /**
             * Windspeedms
             * @description Gió (m/s)
             */
            windSpeedMs?: number | null;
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
    ranker_api_v1_admin_routes_ranker_get: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Successful Response */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ApiResponse_RankerStatusResponse_"];
                };
            };
            /** @description Validation Error */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["HTTPValidationError"];
                };
            };
        };
    };
    jobs_api_v1_admin_routes_ranker_jobs_get: {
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
            /** @description Successful Response */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ApiResponse_RankerJobPage_"];
                };
            };
            /** @description Validation Error */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["HTTPValidationError"];
                };
            };
        };
    };
    run_job_api_v1_admin_routes_ranker_jobs_post: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Successful Response */
            202: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ApiResponse_RankerJobStartedResponse_"];
                };
            };
            /** @description Validation Error */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["HTTPValidationError"];
                };
            };
        };
    };
    rollback_api_v1_admin_routes_ranker_rollback_post: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Successful Response */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ApiResponse_RankerStatusResponse_"];
                };
            };
            /** @description Validation Error */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["HTTPValidationError"];
                };
            };
        };
    };
    versions_api_v1_admin_routes_ranker_versions_get: {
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
            /** @description Successful Response */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ApiResponse_RankerVersionPage_"];
                };
            };
            /** @description Validation Error */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["HTTPValidationError"];
                };
            };
        };
    };
    statistics_api_v1_admin_routes_statistics_get: {
        parameters: {
            query?: {
                /** @description 1–365 */
                days?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Successful Response */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ApiResponse_RouteStatisticsResponse_"];
                };
            };
            /** @description Validation Error */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["HTTPValidationError"];
                };
            };
        };
    };
    get_api_v1_routes__routeId__get: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                routeId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Successful Response */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ApiResponse_RouteFeature_"];
                };
            };
            /** @description Validation Error */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["HTTPValidationError"];
                };
            };
        };
    };
    create_api_v1_routes_suggestions_post: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SuggestionRequest"];
            };
        };
        responses: {
            /** @description Successful Response */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ApiResponse_SuggestionResponse_"];
                };
            };
            /** @description Validation Error */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["HTTPValidationError"];
                };
            };
        };
    };
    get_api_v1_routes_suggestions__requestId__get: {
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
            /** @description Successful Response */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ApiResponse_SuggestionResponse_"];
                };
            };
            /** @description Validation Error */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["HTTPValidationError"];
                };
            };
        };
    };
    current_api_v1_routes_weather_get: {
        parameters: {
            query: {
                /** @description Vĩ độ */
                latitude: number;
                /** @description Kinh độ */
                longitude: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Successful Response */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ApiResponse_WeatherSnapshot_"];
                };
            };
            /** @description Validation Error */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["HTTPValidationError"];
                };
            };
        };
    };
    health_health_get: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Successful Response */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": unknown;
                };
            };
        };
    };
    get_internal_routes__routeId__get: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                routeId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Successful Response */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ApiResponse_InternalRouteResponse_"];
                };
            };
            /** @description Validation Error */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["HTTPValidationError"];
                };
            };
        };
    };
    select_internal_routes__routeId__selections_post: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                routeId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SelectionRequest"];
            };
        };
        responses: {
            /** @description Successful Response */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ApiResponse_SelectionResponse_"];
                };
            };
            /** @description Validation Error */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["HTTPValidationError"];
                };
            };
        };
    };
}
