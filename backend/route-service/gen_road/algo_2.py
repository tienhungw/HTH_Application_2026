"""A2 v26 with its v24 and v25a1 helper functions inlined.

v27-perf: giữ nguyên thuật toán v26; chỉ bỏ các tính toán lặp thừa
(heuristic scale của A*, overlap penalty). Xem benchmarks/.
"""

import math
import json
from collections import Counter, defaultdict
import os
import time
from collections import deque
from typing import List, Tuple
import networkx as nx
from functools import partial
from .algo_common import route_from
from .candidate_gen import extend_state
from .geo_utils import bearing_deg, haversine_m
from .models import Counters, RouteState, RoutingStatus
# Perf v27: dùng A* nhận heuristic_scale đã tính sẵn. routing.a_star gốc tính
# lại _safe_heuristic_scale trên TOÀN đồ thị ở mỗi lần gọi (O(E) mỗi lần).
from .routing_hcache import _safe_heuristic_scale, a_star as _a_star_hcache
from .scoring import candidate_score, overlap_penalties
from .validation import validate_route
from dataclasses import dataclass


def closure_for(graph, state, start, deadline, counters, a_star):
    """Như algo_common.closure_for nhưng dùng A* đã gắn heuristic_scale."""
    counters.astar_calls += 1
    counters.closure_routing_calls += 1
    return a_star(graph, state.current_node, start,
                  avoid_nodes=state.visited_nodes - {state.current_node, start},
                  avoid_edges=state.used_edges, deadline=deadline)

def _cycle_core(graph, start):
    """Nodes in an undirected biconnected block containing start.

    Necessary, not sufficient, for a simple cycle through start. Uses the
    undirected projection ONLY for candidate pruning, not routing.
    """
    undirected = graph.graph.to_undirected(as_view=True)
    core = set()
    for block in nx.biconnected_components(undirected):
        if start in block and len(block) >= 3:
            core.update(block)
    return core


def _ranked_candidates(graph, parent, params, core, counters):
    """Use the original scoring formula but do not truncate to V1 Top-5.

    Perf v27: overlap_penalty được tính theo lô bằng chỉ mục lưới
    (scoring.overlap_penalties) — cùng công thức, cùng kết quả.
    """
    r_search = params.effective_r_search
    r_min = params.config.r_min
    current = graph.point(parent.current_node)
    eligible = []
    for node in core:
        if node in parent.visited_nodes or node == parent.path_nodes[0] or graph.degree(node) == 0:
            continue
        distance = haversine_m(current, graph.point(node))
        if r_min <= distance <= r_search:
            eligible.append(node)
    overlaps = overlap_penalties(graph, eligible, parent.used_edges)
    scored = [candidate_score(graph, parent, node, params.d_target, r_min, r_search,
                              params.config.eta, overlap=overlaps[node])
              for node in eligible]
    counters.candidate_evaluations += len(scored)
    scored.sort(key=lambda c: (-c.score, repr(c.node)))
    return scored


def _diversified_batch(graph, parent, candidates, sectors):
    """Round-robin geographic sectors, retaining score order within sectors."""
    buckets = [deque() for _ in range(sectors)]
    origin = graph.point(parent.current_node)
    for candidate in candidates:
        bearing = bearing_deg(origin, graph.point(candidate.node)) % 360.0
        sector = min(sectors - 1, int(bearing * sectors / 360.0))
        buckets[sector].append(candidate)
    result = []
    while any(buckets):
        # Prefer higher-scored head first, but pick at most one per sector per pass.
        order = sorted(range(sectors), key=lambda i: -buckets[i][0].score if buckets[i] else math.inf)
        for sector in order:
            if buckets[sector]:
                result.append(buckets[sector].popleft())
    return result


def _env_int(name, default, minimum=0):
    try:
        return max(minimum, int(os.getenv(name, str(default))))
    except ValueError:
        return default


def _key(state):
    return (state.current_node, state.visited_nodes, state.used_edges)


def _rank(child, candidate, start, graph, target, geo_scale):
    """Cheap provisional score: retain promising partial paths and diversity.

    Not a feasibility proof. Same-depth states compared on consistent scale.
    """
    lower_return = geo_scale * haversine_m(graph.point(child.current_node), graph.point(start))
    expected = child.distance + lower_return
    distance_fit = 1.0 - min(1.0, abs(target - expected) / max(target, 1.0))
    return 0.6 * candidate.score + 0.4 * distance_fit

@dataclass
class _Work:
    state: object
    candidates: object = None
    cursor: int = 0
    generated: int = 0
    expanded: bool = False
    score: float = float("-inf")


def run(graph, start, D_min, D_max, params, *, stop_after_first_route=False, search=None):
    """search: SearchPolicy (nấc 4, v28). None hoặc tắt -> đúng như v27."""
    began = time.monotonic()
    deadline = began + params.config.time_limit_s
    if not isinstance(params.config.max_routes, int) or params.config.max_routes < 1:
        raise ValueError("max_routes must be a positive integer")
    if start not in graph:
        raise ValueError('start node not in graph')
    counters = Counters()
    routes, signatures = [], set()
    diag_enabled = os.getenv('A2_V26_DIAG', '0') == '1'
    diag_path = os.getenv('A2_V26_DIAG_PATH', '')
    diag = defaultdict(Counter)
    samples = defaultdict(list)

    def mark(depth, event, node=None, **extra):
        if not diag_enabled:
            return
        diag[str(depth)][event] += 1
        if node is not None and len(samples[str(depth)]) < 80:
            samples[str(depth)].append(dict(node=str(node), reason=event, **extra))

    core = _cycle_core(graph, start)
    geo_scale = _safe_heuristic_scale(graph)
    a_star = partial(_a_star_hcache, heuristic_scale=geo_scale)
    sstate = None
    if search is not None and search.active:
        from .search_policy import SearchState
        sstate = SearchState(search, graph)
        _plain_a_star = a_star

        def a_star(g, source, target, **kw):   # noqa: F811 — A* có chi phí tìm kiếm (nấc 4.1/4.2)
            return _plain_a_star(g, source, target, edge_cost=sstate.edge_cost_for(target, g), **kw)
    depth_limit = min(params.config.max_depth, _env_int('A2_V26_MAX_DEPTH', 3, 1))
    width = min(params.config.beam_width, _env_int('A2_V26_BEAM_WIDTH', 5, 1))
    root_batch = _env_int('A2_V26_ROOT_BATCH', 4, 1)
    beam_batch = _env_int('A2_V26_BEAM_BATCH', 3, 1)
    root_attempts = _env_int('A2_V26_ROOT_ATTEMPTS', 200, 1)
    other_attempts = _env_int('A2_V26_ATTEMPTS', 24, 1)
    root_pool = _env_int('A2_V26_ROOT_POOL', 320, 1)
    other_pool = _env_int('A2_V26_POOL', 96, 1)
    branch_cap = _env_int('A2_V26_BRANCHES', 12, 1)
    sectors = _env_int('A2_V26_SECTORS', 8, 1)
    max_rounds = _env_int('A2_V26_MAX_ROUNDS', 100, 1)
    # Reserve the first part of the time budget for early closure and seeding Beam.
    # After this point root no longer preempts deeper parents.
    root_fraction = max(0.1, min(0.9, float(os.getenv('A2_V26_ROOT_FRACTION', '0.45'))))
    root_deadline = began + params.config.time_limit_s * root_fraction
    # Interleave high-ranked candidates with shorter radial hops so that
    # branching can obtain prefixes whose constrained closure is < D_min.
    short_share = max(0.0, min(0.9, float(os.getenv('A2_V26_SHORT_SHARE', '0.4'))))
    # Maximum accumulated beam states per depth. B is a global, not per-parent, cap.
    frontier = {d: [] for d in range(depth_limit)}
    frontier[0] = [_Work(RouteState.initial(start))]
    seen = {d: set() for d in range(depth_limit)}
    seen[0].add(_key(frontier[0][0].state))
    accepted_depths = Counter()
    depth_reached = 0
    timed_out = False
    first_found = False
    # V2.4-style adaptive alternatives, shared across all Beam depths.
    alt_per_candidate = max(0, int(os.getenv('A2_V26_ALTERNATIVES', '2')))
    alt_root_after = max(0, int(os.getenv('A2_V26_ALT_ROOT_AFTER', '24')))
    alt_max_candidates = max(0, int(os.getenv('A2_V26_ALT_MAX_CANDIDATES', '28')))
    alt_total_budget = max(0, int(os.getenv('A2_V26_ALT_TOTAL_BUDGET', '24')))
    alt_parent_budget = max(0, int(os.getenv('A2_V26_ALT_PARENT_BUDGET', '12')))
    alt_fraction = max(0., min(.95, float(os.getenv('A2_V26_ALT_TIME_FRACTION', '.65'))))
    alt_deadline = began + params.config.time_limit_s * alt_fraction
    alt_used = 0
    alt_candidates_used = 0
    parent_alt_used = defaultdict(int)
    root_attempted = 0
    alt_route_depths = Counter()
    root_fallback_used = False
    rounds = 0

    def add_beam(depth, proposed):
        """Global top-B among unexpanded states, with replacement and dedup.

        Expanded/partially expanded parents retain their search cursor. Finished
        parents release their slot. New proposals compete with queued states.
        """
        if depth >= depth_limit or not proposed:
            return
        current = frontier[depth]
        live = [w for w in current if w.candidates is None or w.cursor < len(w.candidates)]
        busy = [w for w in live if w.expanded]
        queued = [w for w in live if not w.expanded]
        old = {_key(w.state) for w in live}
        proposed_unique = {}
        for score, child in proposed:
            key = _key(child)
            if key in old or key in seen[depth]:
                mark(depth - 1, 'child_duplicate', child.current_node)
                continue
            if key not in proposed_unique or score > proposed_unique[key][0]:
                proposed_unique[key] = (score, child)
        choices = queued + [_Work(child, score=score) for score, child in proposed_unique.values()]
        choices.sort(key=lambda w: (-w.score, repr(w.state.current_node), repr(w.state.path_nodes)))
        slots = max(0, width - len(busy))
        chosen = choices[:slots]
        selected_keys = {_key(w.state) for w in chosen}
        fresh = [w for w in chosen if _key(w.state) not in old]
        frontier[depth] = busy + chosen
        for w in fresh:
            seen[depth].add(_key(w.state))
        dropped = len(choices) - len(chosen)
        mark(depth - 1, 'beam_selection_batches')
        if diag_enabled:
            diag[str(depth - 1)]['children_selected'] += len(fresh)
            diag[str(depth - 1)]['children_pruned_by_beam'] += dropped
            diag[str(depth)]['beam_queue_peak'] = max(diag[str(depth)]['beam_queue_peak'], len(frontier[depth]))
        counters.beam_pruned_states += dropped

    def diversified_ranked(parent, ranked, depth):
        """Mix score-first and near-first without introducing unranked nodes."""
        if depth > 0:
            ranked = _diversified_batch(graph, parent, ranked, sectors)
        if depth + 1 >= depth_limit or short_share <= 0:
            return ranked
        near = sorted(ranked, key=lambda c: (
            haversine_m(graph.point(parent.current_node), graph.point(c.node)),
            -c.score, repr(c.node)))
        out, used = [], set()
        # Alternate 2 ranked choices with 1-2 near choices; all unique.
        rank_i = near_i = 0
        short_per_cycle = max(1, round(3 * short_share))
        while len(out) < len(ranked):
            for source, count in ((ranked, 3 - short_per_cycle), (near, short_per_cycle)):
                for _ in range(count):
                    idx = rank_i if source is ranked else near_i
                    while idx < len(source) and source[idx].node in used:
                        idx += 1
                    if source is ranked:
                        rank_i = idx + 1
                    else:
                        near_i = idx + 1
                    if idx < len(source):
                        item = source[idx]
                        used.add(item.node)
                        out.append(item)
        return out

    for round_id in range(max_rounds):
        rounds += 1
        if time.monotonic() >= deadline:
            timed_out = True
            break
        if first_found or len(routes) >= params.config.max_routes:
            break
        did_work = False
        for depth in range(depth_limit):
            if time.monotonic() >= deadline:
                timed_out = True
                break
            # Protect the deeper beam from root monopolizing the deadline.
            if depth == 0 and depth_limit > 1 and time.monotonic() >= root_deadline:
                # V2.4 fallback: if there is no child anywhere, do not abandon
                # a root-only search with unused global time.
                has_deeper_work = any(frontier[d] for d in range(1, depth_limit))
                if has_deeper_work:
                    mark(depth, 'root_time_slice_finished')
                    continue
                if not root_fallback_used:
                    mark(depth, 'root_fallback_no_children')
                    root_fallback_used = True
            parents = list(frontier[depth])
            if not parents:
                continue
            proposed = []
            for work in parents:
                if time.monotonic() >= deadline or first_found or len(routes) >= params.config.max_routes:
                    break
                parent = work.state
                if work.candidates is None:
                    ranked = _ranked_candidates(graph, parent, params, core, counters)
                    ranked = ranked[:root_pool if depth == 0 else other_pool]
                    ranked = diversified_ranked(parent, ranked, depth)
                    work.candidates = ranked[:root_attempts if depth == 0 else other_attempts]
                    mark(depth, 'parent_candidates_loaded', parent.current_node, count=len(work.candidates))
                    if diag_enabled:
                        diag[str(depth)]['ranked_pool_total'] += len(ranked)
                if work.cursor >= len(work.candidates):
                    continue
                if not work.expanded:
                    work.expanded = True
                    counters.states_expanded += 1
                    depth_reached = max(depth_reached, depth)
                    mark(depth, 'parent_expanded', parent.current_node)
                batch = root_batch if depth == 0 else beam_batch
                consumed = 0
                while consumed < batch and work.cursor < len(work.candidates):
                    if time.monotonic() >= deadline:
                        timed_out = True
                        break
                    candidate = work.candidates[work.cursor]
                    work.cursor += 1
                    consumed += 1
                    did_work = True
                    mark(depth, 'candidate_attempted', candidate.node)
                    if depth == 0:
                        root_attempted += 1
                    bound = parent.distance + geo_scale * (
                        haversine_m(graph.point(parent.current_node), graph.point(candidate.node)) +
                        haversine_m(graph.point(candidate.node), graph.point(start)))
                    if bound > D_max:
                        counters.branches_pruned += 1
                        counters.candidates_pruned_lower_bound += 1
                        mark(depth, 'lower_bound_pruned', candidate.node)
                        continue
                    counters.astar_calls += 1
                    counters.extension_routing_calls += 1
                    segment = a_star(graph, parent.current_node, candidate.node,
                                     avoid_nodes=parent.visited_nodes - {parent.current_node},
                                     avoid_edges=parent.used_edges, deadline=deadline)
                    if segment.status is RoutingStatus.TIMEOUT:
                        timed_out = True
                        mark(depth, 'extension_timeout', candidate.node)
                        break
                    if not segment.found:
                        counters.astar_failures += 1
                        mark(depth, 'extension_no_path', candidate.node)
                        continue
                    # Evaluate baseline first. Alternatives are attempted ONLY
                    # when its constrained return is NO_PATH, as in V2.4.
                    def evaluate_variant(seg, *, alternative=False):
                        nonlocal timed_out, first_found
                        child = extend_state(graph, parent, seg, candidate.node)
                        if child.distance >= D_max:
                            counters.branches_pruned += 1
                            mark(depth, 'extension_too_long', candidate.node)
                            return 'too_long'
                        mark(depth, 'alternative_extension_evaluated' if alternative else 'extension_found',
                             candidate.node, distance_m=round(child.distance, 1))
                        mark(depth, 'closure_attempted', candidate.node)
                        closure = closure_for(graph, child, start, deadline, counters, a_star)
                        if closure.status is RoutingStatus.TIMEOUT:
                            timed_out = True
                            mark(depth, 'closure_timeout', candidate.node)
                            return 'timeout'
                        if not closure.found:
                            counters.closure_failures += 1
                            mark(depth, 'closure_no_path', candidate.node)
                            return 'no_path'
                        total = child.distance + closure.length_m
                        if D_min <= total <= D_max:
                            route = route_from(child, closure, 'A2V26')
                            valid, reason = validate_route(route, graph, start, D_min, D_max)
                            if valid:
                                signature = tuple(route.nodes)
                                if signature not in signatures:
                                    signatures.add(signature)
                                    # v27: thời điểm chấp nhận, tính từ lúc thuật toán bắt đầu.
                                    route.metadata['found_at_s'] = round(time.monotonic() - began, 4)
                                    route.metadata['found_order'] = len(routes) + 1
                                    routes.append(route)
                                    if sstate is not None:
                                        sstate.note_route(route)
                                    accepted_depths[str(depth)] += 1
                                    if alternative:
                                        alt_route_depths[str(depth)] += 1
                                        mark(depth, 'alternative_route_accepted', candidate.node)
                                    mark(depth, 'route_accepted', candidate.node, total_m=round(total, 1))
                                    if stop_after_first_route:
                                        first_found = True
                            else:
                                counters.validation_failures += 1
                                mark(depth, 'validation_failed', candidate.node, detail=reason)
                            status = 'in_range'
                        elif total > D_max:
                            mark(depth, 'closure_too_long', candidate.node, total_m=round(total, 1))
                            status = 'too_long'
                        else:
                            mark(depth, 'closure_below_min', candidate.node, total_m=round(total, 1))
                            status = 'below_min'
                        if not first_found and len(routes) < params.config.max_routes and status in ('in_range', 'below_min') and depth + 1 < depth_limit and work.generated < branch_cap:
                            score = _rank(child, candidate, start, graph, params.d_target, geo_scale)
                            proposed.append((score, child))
                            work.generated += 1
                            mark(depth, 'child_generated', candidate.node)
                        elif status in ('in_range', 'below_min') and depth + 1 >= depth_limit:
                            mark(depth, 'child_rejected_depth_limit', candidate.node)
                        elif status in ('in_range', 'below_min'):
                            mark(depth, 'child_rejected_branch_cap', candidate.node)
                        else:
                            mark(depth, 'child_rejected_unclosable', candidate.node)
                        return status

                    status = evaluate_variant(segment)
                    # Alternative A* bans one physical edge of the ORIGINAL
                    # extension at a time, generating distinct paths to the
                    # SAME candidate. It never tries to repair the same prefix.
                    parent_key = (depth, _key(parent))
                    allowed = (status == 'no_path' and alt_per_candidate > 0 and
                               (depth > 0 or root_attempted >= alt_root_after) and
                               alt_candidates_used < alt_max_candidates and
                               alt_used < alt_total_budget and
                               parent_alt_used[parent_key] < alt_parent_budget and
                               time.monotonic() < min(deadline, alt_deadline) and
                               not first_found and len(routes) < params.config.max_routes)
                    if allowed:
                        alt_candidates_used += 1
                        edges = list(segment.edges)
                        variant_paths = {tuple(segment.nodes)}
                        banned_keys = set()
                        for k in range(alt_per_candidate):
                            if (not edges or time.monotonic() >= min(deadline, alt_deadline) or
                                alt_used >= alt_total_budget or
                                parent_alt_used[parent_key] >= alt_parent_budget or
                                first_found or len(routes) >= params.config.max_routes or timed_out):
                                break
                            pos = min(len(edges) - 1, (k + 1) * len(edges) // (alt_per_candidate + 1))
                            blocked = graph.physical_key(*edges[pos])
                            if blocked in banned_keys:
                                continue
                            banned_keys.add(blocked)
                            alt_used += 1
                            parent_alt_used[parent_key] += 1
                            counters.astar_calls += 1
                            counters.extension_routing_calls += 1
                            mark(depth, 'alternative_astar_attempt', candidate.node)
                            alt = a_star(graph, parent.current_node, candidate.node,
                                         avoid_nodes=parent.visited_nodes - {parent.current_node},
                                         avoid_edges=parent.used_edges | {blocked},
                                         deadline=min(deadline, alt_deadline))
                            if alt.status is RoutingStatus.TIMEOUT:
                                mark(depth, 'alternative_timeout', candidate.node)
                                break  # Alternative budget expired; not global timeout.
                            if not alt.found:
                                mark(depth, 'alternative_no_path', candidate.node)
                                continue
                            path_signature = tuple(alt.nodes)
                            if path_signature in variant_paths:
                                mark(depth, 'alternative_duplicate', candidate.node)
                                continue
                            variant_paths.add(path_signature)
                            mark(depth, 'alternative_extension_found', candidate.node)
                            evaluate_variant(alt, alternative=True)
                    if first_found or len(routes) >= params.config.max_routes or timed_out:
                        break
                if timed_out or first_found or len(routes) >= params.config.max_routes:
                    break
            add_beam(depth + 1, proposed)
            # Completed parents release capacity for later candidate batches.
            if depth > 0:
                frontier[depth] = [w for w in frontier[depth] if w.candidates is None or w.cursor < len(w.candidates)]
            if timed_out or first_found or len(routes) >= params.config.max_routes:
                break
        if timed_out or first_found or len(routes) >= params.config.max_routes:
            break
        if not did_work:
            break

    counters.elapsed_s = time.monotonic() - began
    if time.monotonic() >= deadline and not routes:
        timed_out = True
    if timed_out:
        counters.timeouts += 1
    counters.stop_reason = ('first_route' if first_found else 'max_routes' if len(routes) >= params.config.max_routes
                            else 'timeout' if timed_out else 'exhausted')
    if diag_enabled:
        report = dict(start_node=str(start), routes=len(routes), elapsed_s=counters.elapsed_s,
                      stop_reason=counters.stop_reason, requested_max_routes=params.config.max_routes, max_depth_reached=depth_reached,
                      beam_width=width, max_depth=depth_limit, rounds=rounds,
                      config=dict(root_batch=root_batch, beam_batch=beam_batch,
                                  root_attempts=root_attempts, beam_attempts=other_attempts,
                                  root_fraction=root_fraction, short_share=short_share,
                                  branch_cap=branch_cap, alternative_enabled=alt_per_candidate > 0),
                      frontier_remaining={str(d): len(frontier[d]) for d in frontier},
                      routes_found_by_depth=dict(accepted_depths),
                      alternative_routes_found_by_depth=dict(alt_route_depths),
                      alternative_budget=dict(used=alt_used, total=alt_total_budget,
                          candidate_count=alt_candidates_used, candidate_cap=alt_max_candidates,
                          per_parent=alt_parent_budget, root_after=alt_root_after,
                          per_candidate=alt_per_candidate, time_fraction=alt_fraction),
                      by_depth={k: dict(v) for k, v in diag.items()}, samples=dict(samples))
        print('A2_V26_DIAG_SUMMARY=' + json.dumps({k: v for k, v in report.items() if k != 'samples'}))
        if diag_path:
            path = os.path.abspath(diag_path)
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, 'w', encoding='utf-8') as file:
                json.dump(report, file, ensure_ascii=False, indent=2)
    return routes, counters

