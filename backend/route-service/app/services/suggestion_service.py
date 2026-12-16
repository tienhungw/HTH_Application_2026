"""Gợi ý tuyến: đổi mục tiêu → (thời tiết song song) sinh tuyến v28 → lưu tuyến → trích đặc trưng route_features_v3
và route_context_v1 → xếp hạng bằng bộ xếp hạng của nhóm (core_B) → lưu kèm ảnh chụp đầu vào."""
import asyncio
import logging
import time
import uuid

from database.route_deduplication import RouteCandidate
from database.route_edges import extract_ordered_route_edges
from database.route_persistence import persist_generation_with_cursor
from feature_extraction import FeatureExtractionError, GraphCache, extract_request_features, extract_route_features

from app.core.errors import AppException, ErrorCode
from app.core.i18n import t
from app.core.met import estimated_calories
from app.core.security import CurrentUser
from app.graph import graph_store
from app.ml import ranker_input
from app.ml.ranker_registry import RankerRegistry, Scored, score as ranker_score
from app.repositories import route_repository, suggestion_repository
from app.repositories.db import CommittingDatabase, PoolDatabase
from app.repositories.suggestion_repository import RankedRoute
from app.schemas.requests import SelectionRequest, SuggestionRequest
from app.schemas.responses import (InternalRouteResponse, LatLng, LineStringGeometry, RouteFeature,
                                   RouteFeatureCollection, RouteProperties, SelectionResponse,
                                   SuggestionResponse, WeatherSnapshot)
from app.schemas.common import iso_utc
from app.services.context_service import ContextFeatureService
from app.services.generation_service import GenerationResult, GenerationService
from app.services.goal_service import GoalService
from app.services.weather_service import WeatherService

log = logging.getLogger(__name__)

REQUEST_SOURCE = "APP"


def _route_type_closed(route_type: str) -> bool:
    return route_type == "LOOP"


class SuggestionService:
    def __init__(self, settings, pool, generation: GenerationService, goals: GoalService, weather: WeatherService,
                 registry: RankerRegistry, context: ContextFeatureService):
        self.settings = settings
        self.pool = pool
        self.db = PoolDatabase(pool)
        self.feature_db = CommittingDatabase(pool)
        self.generation = generation
        self.goals = goals
        self.weather = weather
        self.registry = registry
        self.context = context
        # Đồ thị không đổi khi service chạy: dùng chung cache node/cạnh cho trích đặc trưng
        self.feature_cache = GraphCache()
        self._slots = asyncio.Semaphore(settings.max_concurrent_generations)

    # ---------- API 1 ----------

    async def suggest(self, user: CurrentUser, req: SuggestionRequest) -> SuggestionResponse:
        s = self.settings
        began = time.monotonic()
        steps: dict[str, float] = {}

        def mark(name, since):
            steps[name] = round(time.monotonic() - since, 3)
            return time.monotonic()

        store = graph_store.get_store()
        if not store.bounds.contains(req.latitude, req.longitude, s.coverage_margin_deg):
            raise AppException(ErrorCode.OUT_OF_COVERAGE)
        metrics_task = None
        if req.goal_type == "CALORIES":
            # Cần cân nặng và tốc độ để biết quãng đường trước khi sinh tuyến
            goal = await self.goals.resolve(user.user_id, req.goal_type, req.goal_value)
        else:
            # Quãng đường đã biết; cân nặng, tốc độ chỉ để ước tính thời gian, calo: lấy song song với sinh tuyến
            goal = self.goals.build(req.goal_type, req.goal_value, None, s.default_speed_kmh)
            metrics_task = asyncio.create_task(self.goals.metrics(user.user_id))
        at = mark("goal", began)
        weather_task = asyncio.create_task(self.weather.current(req.latitude, req.longitude))
        background = [t_ for t_ in (weather_task, metrics_task) if t_ is not None]
        try:
            await asyncio.wait_for(self._slots.acquire(), timeout=s.generation_queue_timeout_s)
        except asyncio.TimeoutError:
            for task in background:
                task.cancel()
            raise AppException(ErrorCode.GENERATION_BUSY) from None
        try:
            at = mark("queue", at)
            if req.route_type == "LOOP":
                generated = await self.generation.generate_loop(req.latitude, req.longitude, goal.target_distance_m)
            else:
                generated = await self.generation.generate_one_way(req.latitude, req.longitude,
                                                                   goal.target_distance_m)
            at = mark("generate", at)
            persisted = await asyncio.to_thread(self._persist_routes, generated, req.latitude, req.longitude)
            at = mark("persist", at)
            closed = _route_type_closed(req.route_type)
            features = await asyncio.to_thread(self._extract_features, persisted["request_id"],
                                               persisted["route_ids"], closed)
            at = mark("features", at)
            context = await asyncio.to_thread(self._context_features, persisted["route_ids"], closed)
            at = mark("context_features", at)
        except BaseException:
            for task in background:
                task.cancel()
            raise
        finally:
            self._slots.release()
        weather: WeatherSnapshot = await weather_task
        if metrics_task is not None:
            weight, speed = await metrics_task
            goal = self.goals.build(req.goal_type, req.goal_value, weight, speed)
        at = mark("weather_wait", at)
        preferences = None if req.preferences is None else req.preferences.model_dump()
        ranked, scored = self._rank(persisted["route_ids"], features, context, preferences)
        at = mark("rank", at)
        elapsed_ms = int((time.monotonic() - began) * 1000)
        await asyncio.to_thread(self._save_suggestion, persisted["request_id"], user, req, goal, weather,
                                ranked, elapsed_ms, scored, preferences)
        mark("save", at)
        if elapsed_ms > s.target_response_ms:
            log.warning("Suggestion %s took %d ms (> %d): steps=%s timings=%s", persisted["request_id"],
                        elapsed_ms, s.target_response_ms, steps, generated.timings)
        else:
            log.info("Suggestion %s: %d routes, %d ms, steps=%s", persisted["request_id"], len(ranked),
                     elapsed_ms, steps)
        return await asyncio.to_thread(self._load_response, persisted["request_id"])

    def _persist_routes(self, generated: GenerationResult, lat: float, lon: float) -> dict:
        graph = graph_store.get_store().road_graph
        candidates = None
        if generated.route_type == "ONE_WAY":
            # OW1 đã loại trùng bằng Jaccard tập cạnh; canonical key của nhóm chỉ dùng cho tuyến khép kín
            candidates = [RouteCandidate(algorithm, route, extract_ordered_route_edges(route, graph,
                                                                                      require_closed=False))
                          for algorithm, routes in generated.routes_by_algorithm.items() for route in routes]
        with self.pool.connection() as conn:
            with conn.cursor() as cur:
                result = persist_generation_with_cursor(
                    cur, graph=graph, lat=lat, lon=lon, start_node=generated.start_node, params=generated.params,
                    routes_by_algorithm=generated.routes_by_algorithm,
                    counters_by_algorithm=generated.counters_by_algorithm, candidates=candidates,
                    algorithm_versions=generated.algorithm_versions, request_source=REQUEST_SOURCE)
            conn.commit()
        if result["duplicates_removed"]:
            log.info("Removed %d duplicate routes", result["duplicates_removed"])
        return result

    def _extract_features(self, request_id: str, route_ids: list[str], closed: bool) -> dict[str, dict]:
        try:
            results = extract_request_features(self.feature_db, request_id, cache=self.feature_cache,
                                               persist=True, require_closed=closed)
            return {r["route_id"]: r["features"] for r in results}
        except FeatureExtractionError as exc:
            log.warning("Batch feature extraction failed for %s (%s); extracting one by one", request_id, exc)
        features = {}
        for route_id in route_ids:
            try:
                result = extract_route_features(self.feature_db, route_id, cache=self.feature_cache,
                                                persist=True, require_closed=closed)
                features[route_id] = result["features"]
            except FeatureExtractionError as exc:
                log.warning("Feature extraction failed for route %s: %s", route_id, exc)
        return features

    def _context_features(self, route_ids: list[str], closed: bool) -> dict[str, dict]:
        """Lỗi thì tuyến thiếu đặc trưng ngữ cảnh (Fuzzy chấm trung lập), không làm hỏng gợi ý."""
        try:
            with self.pool.connection() as conn:
                return self.context.extract(conn, route_ids, self.feature_cache, closed)
        except Exception:  # noqa: BLE001
            log.exception("Context features failed")
            return {}

    def _rank(self, route_ids: list[str], features: dict[str, dict], context: dict[str, dict],
              preferences: dict | None) -> tuple[list[RankedRoute], Scored]:
        """Xếp hạng bằng RouteRanker của nhóm; hòa điểm phá bằng route_id (như RouteRanker.rank)."""
        active = self.registry.active()
        inputs = [ranker_input.input_row(features.get(rid), context.get(rid), preferences) for rid in route_ids]
        scored = ranker_score(active, ranker_input.frame(inputs, route_ids))
        order = sorted(range(len(route_ids)), key=lambda i: (-scored.scores[i], str(route_ids[i])))
        shown = self.settings.suggestions_shown
        rules = active.ranker.engine.rules
        ranked = [RankedRoute(route_ids[i], rank, rank <= shown, float(scored.fuzzy["S"].iloc[i]),
                              float(scored.scores[i]),
                              ranker_input.breakdown(scored.fuzzy.iloc[i], inputs[i], rules), inputs[i])
                  for rank, i in enumerate(order, start=1)]
        return ranked, scored

    def _save_suggestion(self, request_id, user, req, goal, weather, ranked, elapsed_ms, scored: Scored,
                         preferences) -> None:
        with self.pool.connection() as conn:
            with conn.cursor() as cur:
                suggestion_repository.insert_suggestion(
                    cur, request_id=request_id, user_id=user.user_id, route_type=req.route_type,
                    goal_type=req.goal_type, goal_value=req.goal_value, target_distance_m=goal.target_distance_m,
                    weight_kg=goal.weight_kg, assumed_speed_kmh=goal.speed_kmh, origin_lat=req.latitude,
                    origin_lng=req.longitude, weather=weather.model_dump(mode="json"), scoring_mode=scored.scoring_mode,
                    model_version=scored.version, elapsed_ms=elapsed_ms, preferences=preferences)
                suggestion_repository.insert_ranked(cur, request_id, ranked)
            conn.commit()

    # ---------- API 2, 3, 5, 6 ----------

    def _feature(self, *, route_id, rank, algorithm, distance_m, geometry: dict, score, breakdown,
                 speed_kmh, weight_kg, ranking_score=None) -> RouteFeature:
        coords = geometry["coordinates"]
        speed = speed_kmh or self.settings.default_speed_kmh
        props = RouteProperties(
            route_id=route_id, rank=rank, algorithm=algorithm, distance_m=round(distance_m, 1),
            estimated_duration_sec=round(distance_m / 1000.0 / speed * 3600),
            estimated_calories=None if weight_kg is None else round(estimated_calories(distance_m, weight_kg, speed)),
            score=None if score is None else round(score, 4),
            ranking_score=None if ranking_score is None else round(ranking_score, 4),
            score_breakdown=breakdown or {},
            start_point=LatLng(lat=coords[0][1], lng=coords[0][0]),
            end_point=LatLng(lat=coords[-1][1], lng=coords[-1][0]),
            highlights=[t(k) for k in ranker_input.highlight_keys(breakdown, self.settings.ranker.highlight_min_score,
                                                                  self.settings.ranker.highlight_count)],
        )
        return RouteFeature(geometry=LineStringGeometry(coordinates=coords), properties=props)

    def _load_response(self, request_id, user: CurrentUser | None = None) -> SuggestionResponse:
        with self.pool.connection() as conn:
            with conn.cursor() as cur:
                row = suggestion_repository.find_suggestion(cur, request_id)
                if row is None or (user is not None and row.user_id != user.user_id):
                    raise AppException(ErrorCode.SUGGESTION_NOT_FOUND)
                routes = suggestion_repository.find_shown_routes(cur, request_id)
        features = [self._feature(route_id=r.route_id, rank=r.rank, algorithm=r.algorithm, distance_m=r.distance_m,
                                  geometry=r.geometry, score=r.score, breakdown=r.breakdown,
                                  speed_kmh=row.assumed_speed_kmh, weight_kg=row.weight_kg,
                                  ranking_score=r.ranking_score) for r in routes]
        return SuggestionResponse(
            request_id=row.request_id, route_type=row.route_type, goal_type=row.goal_type,
            goal_value=row.goal_value, target_distance_m=row.target_distance_m,
            assumed_speed_kmh=row.assumed_speed_kmh, weather=WeatherSnapshot.model_validate(row.weather),
            scoring_mode=row.scoring_mode, routes=RouteFeatureCollection(features=features))

    async def get_suggestion(self, user: CurrentUser, request_id: uuid.UUID) -> SuggestionResponse:
        return await asyncio.to_thread(self._load_response, request_id, user)

    def _find_route(self, route_id):
        with self.pool.connection() as conn:
            with conn.cursor() as cur:
                row = route_repository.find_route(cur, route_id)
        if row is None:
            raise AppException(ErrorCode.ROUTE_NOT_FOUND)
        return row

    async def get_route(self, route_id: uuid.UUID) -> RouteFeature:
        row = await asyncio.to_thread(self._find_route, route_id)
        return self._feature(route_id=row.route_id, rank=row.rank, algorithm=row.algorithm,
                             distance_m=row.distance_m, geometry=row.geometry, score=row.score,
                             breakdown=row.breakdown, speed_kmh=row.assumed_speed_kmh, weight_kg=row.weight_kg,
                             ranking_score=row.ranking_score)

    async def get_internal_route(self, route_id: uuid.UUID) -> InternalRouteResponse:
        row = await asyncio.to_thread(self._find_route, route_id)
        coords = row.geometry["coordinates"]
        return InternalRouteResponse(
            route_id=row.route_id, request_id=row.request_id, route_type=row.route_type,
            distance_m=round(row.distance_m, 1), geometry=LineStringGeometry(coordinates=coords),
            start_point=LatLng(lat=coords[0][1], lng=coords[0][0]),
            end_point=LatLng(lat=coords[-1][1], lng=coords[-1][0]))

    def _select(self, route_id, req: SelectionRequest) -> SelectionResponse:
        with self.pool.connection() as conn:
            with conn.cursor() as cur:
                route = route_repository.find_route(cur, route_id)
                # Chỉ tuyến thuộc một lần gợi ý mới có nhãn "được chọn" (khóa ngoại tới suggestions)
                if route is None or not route.in_suggestion:
                    raise AppException(ErrorCode.ROUTE_NOT_FOUND)
                selection = route_repository.insert_selection(cur, run_id=req.run_id, route_id=route.route_id,
                                                              request_id=route.request_id, user_id=req.user_id)
            conn.commit()
        if selection.route_id != route.route_id:
            raise AppException(ErrorCode.ROUTE_ALREADY_SELECTED)
        return SelectionResponse(run_id=selection.run_id, route_id=selection.route_id,
                                 request_id=selection.request_id, selected_at=iso_utc(selection.selected_at))

    async def select_route(self, route_id: uuid.UUID, req: SelectionRequest) -> SelectionResponse:
        return await asyncio.to_thread(self._select, route_id, req)
