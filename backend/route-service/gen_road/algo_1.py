"""A1 Cycle-aware V2-B2-HCACHE-REACH-V1: V2 with lazy network-distance pruning.

Preserves V2 waypoint sampling/ranking and early closure. Reverse-Dijkstra
network bounds are computed on first use for a reserved entry, and checked
only immediately before expensive A* calls (not while building waypoint pools).
"""
import math
import os
import random
from collections import Counter
import time
from typing import List, Tuple

import networkx as nx

from .algo_common import deadline_for
from .geo_utils import haversine_m
from .graph_core import RoadGraph
from .models import Counters, Route, RouteState, RoutingStatus
from .routing_hcache import a_star, _safe_heuristic_scale
from .validation import validate_route

WAYPOINT_COUNTS = (3, 4, 2, 5)
MAX_SAMPLES_PER_COUNT = 140
CANDIDATES_PER_STAGE = 5
EARLY_CLOSURE_MIN_FRACTION = 0.55
EARLY_CLOSURE_MAX_PER_PATTERN = 2
EPS = 1e-7


def _cycle_blocks(G, start):
    # Perf v27: view thay vì deep-copy toàn đồ thị (cùng tập đỉnh/cạnh).
    return sorted((set(c) for c in nx.biconnected_components(G.to_undirected(as_view=True))
                   if start in c and len(c) >= 3), key=len, reverse=True)


def run(graph: RoadGraph, start, D_min: float, D_max: float, params, *, search=None) -> Tuple[List[Route], Counters]:
    """search: SearchPolicy (nấc 4, v28). None hoặc tắt -> đúng như v27."""
    began, deadline = time.monotonic(), deadline_for(params)
    counters, routes = Counters(), []
    if start not in graph:
        raise ValueError(f'Start node {start!r} is absent from graph')
    rng = random.Random(params.seed)
    sstate = None
    if search is not None and search.active:
        from .search_policy import SearchState
        sstate = SearchState(search, graph)
    debug = os.environ.get('A1_DEBUG', '0') == '1'
    alpha = _safe_heuristic_scale(graph)
    seen = set()
    diagnostic_cases = []
    reach_enabled = os.environ.get("A1_REACH_FILTER", "1") == "1"
    reach_cache = {}  # per-state forward-reachable nodes, exact A* constraints
    diag_no_path_total = 0
    closure_reasons = Counter()
    diag_counts = Counter()
    diag_astar_s = 0.0
    diag_astar_calls = 0
    diag_limit = max(0, int(os.environ.get('A1_DIAG_SAMPLE', '100')))
    timed_out = False
    first_route_s = None
    network_bounds = {}  # per BCC, lazily cached by reserved entry
    stats = dict(network_bound_checks=0, network_bound_pruned=0,
                 network_bound_precompute_s=0.0, network_bound_check_s=0.0,
                 network_bound_builds=0, network_bound_cache_hits=0,
                 network_bound_skipped_timeout=0, reach_builds=0, reach_cache_hits=0,
                 reach_nodes_scanned=0, reach_pruned=0, reach_build_s=0.0,
                 reach_total_s=0.0, reach_cache_lookup_s=0.0,
                 reach_membership_s=0.0, reach_checks=0,
                 reach_build_aborted=0, reach_pruned_build=0,
                 reach_pruned_hit=0, astar_fail_s=0.0,
                 astar_success_s=0.0, astar_fail_calls=0,
                 astar_success_calls=0,
                 blocks=0, patterns=0, no_path=0, invalid_leg=0, too_long=0,
                 too_short=0, closure_no_path=0, accepted=0, validation_failed=0,
                 reserved_entry=0, early_closure_attempts=0, early_closure_success=0,
                 final_closure_attempts=0, lower_bound_pruned=0, duplicate_routes=0,
                 direct_exit_edges=0, first_route_s=None)

    # Perf v27: cache toạ độ node và lb(v, entry) — cùng công thức, cùng số.
    _pt = {}
    _lb_entry = {}

    def _point(n):
        p = _pt.get(n)
        if p is None:
            p = _pt[n] = graph.point(n)
        return p

    def lb(u, v):
        return alpha * haversine_m(_point(u), _point(v))

    def lb_to_entry(v, entry):
        key = (v, entry)
        val = _lb_entry.get(key)
        if val is None:
            val = _lb_entry[key] = lb(v, entry)
        return val

    def tail_lb(sub, node, entry):
        """Unconstrained directed shortest distance node -> entry.

        Reverse Dijkstra is a lower bound because it ignores visited-node and
        used-edge restrictions. An unreachable entry yields infinity.
        """
        if entry not in network_bounds:
            if expired():
                stats['network_bound_skipped_timeout'] += 1
                return None
            t0 = time.monotonic()
            distances = nx.single_source_dijkstra_path_length(
                sub.graph.reverse(copy=False), entry, weight='length_m')
            stats['network_bound_precompute_s'] += time.monotonic() - t0
            stats['network_bound_builds'] += 1
            network_bounds[entry] = distances
        else:
            stats['network_bound_cache_hits'] += 1
        stats['network_bound_checks'] += 1
        t0 = time.monotonic()
        result = network_bounds[entry].get(node, math.inf)
        stats['network_bound_check_s'] += time.monotonic() - t0
        return result

    def expired():
        nonlocal timed_out
        if time.monotonic() >= deadline:
            timed_out = True
            return True
        return False

    def forward_reachable(sub, state, reserve):
        """Exact directed reachability under the SAME exclusions as extension A*.

        All extension goals are outside visited_nodes and distinct from Start
        and reserved entry. Therefore the excluded nodes/edges are constant
        across the waypoint candidates for a single state.
        Return None on deadline: never prune using a partial traversal.
        """
        lookup_begin = time.monotonic()
        key = (id(state), reserve)
        cached = reach_cache.get(key)
        stats['reach_cache_lookup_s'] += time.monotonic() - lookup_begin
        if cached is not None:
            stats['reach_cache_hits'] += 1
            return cached[1]
        began_reach = time.monotonic()
        blocked = set(state.visited_nodes) - {state.current_node}
        blocked.update((start, reserve))
        blocked.discard(state.current_node)
        used = state.used_edges
        reached = {state.current_node}
        stack = [state.current_node]
        G = sub.graph
        steps = 0
        while stack:
            if steps % 64 == 0 and expired():
                stats['reach_build_s'] += time.monotonic() - began_reach
                stats['reach_build_aborted'] += 1
                return None
            u = stack.pop()
            steps += 1
            for v in G.successors(u):
                if (v not in reached and v not in blocked
                        and graph.physical_key(u, v) not in used):
                    reached.add(v)
                    stack.append(v)
        stats['reach_builds'] += 1
        stats['reach_nodes_scanned'] += len(reached)
        stats['reach_build_s'] += time.monotonic() - began_reach
        reach_cache[key] = (state, reached)  # retain state; prevent id reuse
        return reached

    def leg(sub, state, goal, reserve, min_tail=0.0, closing=False, reject=None):
        nonlocal timed_out, diag_no_path_total, diag_astar_s, diag_astar_calls
        def fail(reason):
            if reject is not None:
                reject.append(reason)
            return None
        if expired():
            return fail("deadline")
        # Reserve Start and the terminal entry; source and destination must
        # never be included in avoid_nodes, including on closure.
        blocked = set(state.visited_nodes) - {state.current_node}
        if goal != start:
            blocked.add(start)
        if goal != reserve:
            blocked.add(reserve)
        blocked.discard(state.current_node)
        blocked.discard(goal)
        if state.distance + lb(state.current_node, goal) + min_tail > D_max + EPS:
            counters.candidates_pruned_lower_bound += 1
            stats['lower_bound_pruned'] += 1
            return fail("geometric_lower_bound")
        # Lazy network pruning: apply only when a waypoint leg is about to
        # invoke A*. Do not modify the waypoint pool or its RNG/order.
        # min_tail in V2 is geometric waypoint->entry plus entry->Start.
        # The stronger bound replaces only the geometric waypoint->entry term.
        if not closing and goal != reserve and goal != start:
            network_tail = tail_lb(sub, goal, reserve)
            if network_tail is None or expired():
                return fail("deadline")
            # Every route using this waypoint must still reach the reserved
            # entry and then take its final edge to Start.
            final_edge = sub.length(reserve, start)
            if (state.distance + lb(state.current_node, goal)
                    + network_tail + final_edge > D_max + EPS):
                stats['network_bound_pruned'] += 1
                return fail('network_bound')
        # Exact reachability is a necessary condition for extension A*.
        # Keep closure behavior unchanged; waypoint pool order/RNG untouched.
        if reach_enabled and not closing and goal not in (start, reserve):
            reach_begin = time.monotonic()
            stats['reach_checks'] += 1
            previous_hits = stats['reach_cache_hits']
            reachable_nodes = forward_reachable(sub, state, reserve)
            if reachable_nodes is None or expired():
                stats['reach_total_s'] += time.monotonic() - reach_begin
                return fail('deadline')
            membership_begin = time.monotonic()
            goal_reachable = goal in reachable_nodes
            stats['reach_membership_s'] += time.monotonic() - membership_begin
            stats['reach_total_s'] += time.monotonic() - reach_begin
            if not goal_reachable:
                stats['reach_pruned'] += 1
                if stats['reach_cache_hits'] > previous_hits:
                    stats['reach_pruned_hit'] += 1
                else:
                    stats['reach_pruned_build'] += 1
                return fail('reachability_no_path')
        counters.astar_calls += 1
        if closing:
            counters.closure_routing_calls += 1
        else:
            counters.extension_routing_calls += 1
        t_astar = time.monotonic()
        result = a_star(sub, state.current_node, goal, avoid_nodes=blocked,
                        avoid_edges=state.used_edges, deadline=deadline,
                        heuristic_scale=sub_alpha,
                        edge_cost=None if sstate is None else sstate.edge_cost_for(goal, sub))
        astar_duration = time.monotonic() - t_astar
        diag_astar_s += astar_duration
        diag_astar_calls += 1
        if result.status is not RoutingStatus.TIMEOUT:
            if result.found:
                stats['astar_success_s'] += astar_duration
                stats['astar_success_calls'] += 1
            else:
                stats['astar_fail_s'] += astar_duration
                stats['astar_fail_calls'] += 1
        if result.status is RoutingStatus.TIMEOUT:
            timed_out = True
            counters.timeouts += 1
            return fail("astar_timeout")
        if not result.found:
            counters.astar_failures += 1
            if closing:
                counters.closure_failures += 1
                stats['closure_no_path'] += 1
            else:
                stats['no_path'] += 1
                diag_no_path_total += 1
                if len(diagnostic_cases) < diag_limit:
                    # Capture immutable state. Analyze only AFTER algorithm stops
                    # so diagnostic graph traversals do not consume route time budget.
                    diagnostic_cases.append((sub, state.current_node, goal,
                                             start, reserve, frozenset(state.visited_nodes),
                                             frozenset(state.used_edges)))
            return fail("astar_no_path")
        distance = state.distance + result.length_m
        if distance + min_tail > D_max + EPS:
            counters.branches_pruned += 1
            stats['too_long'] += 1
            return fail('actual_distance_too_long')
        nodes = list(state.path_nodes) + list(result.nodes[1:])
        edges = list(state.path_edges) + list(result.edges)
        keys = [graph.physical_key(u, v) for u, v in edges]
        valid_nodes = (nodes[-1] == start and len(nodes[:-1]) == len(set(nodes[:-1]))
                       if closing else len(nodes) == len(set(nodes)))
        if len(keys) != len(set(keys)) or not valid_nodes:
            stats['invalid_leg'] += 1
            return fail('invalid_leg')
        return RouteState(goal, frozenset(nodes), frozenset(keys), nodes,
                          edges, distance, state.depth + 1)

    def accept(state, early):
        nonlocal first_route_s
        if state.distance < D_min - EPS:
            stats['too_short'] += 1
            counters.closure_failures += 1
            return False
        route = Route(state.path_nodes, state.path_edges, state.distance, 'A1')
        valid, reason = validate_route(route, graph, start, D_min, D_max)
        if not valid:
            stats['validation_failed'] += 1
            if debug and stats['validation_failed'] <= 5:
                print(f'[A1-V2B2-HCACHE-DIAG-V2] validation_failed={reason}')
            return False
        forward = tuple(map(str, route.nodes))
        backward = tuple(map(str, [start] + list(reversed(route.nodes[1:-1])) + [start]))
        signature = min(forward, backward)
        if signature in seen:
            stats['duplicate_routes'] += 1
            return False
        seen.add(signature)
        # v27: thời điểm route được chấp nhận, tính từ lúc thuật toán bắt đầu.
        # Lưu vào metadata -> được ghi vào generated_routes.route_metadata khi --save-db.
        route.metadata['found_at_s'] = round(time.monotonic() - began, 4)
        route.metadata['found_order'] = len(routes) + 1
        routes.append(route)
        if sstate is not None:
            sstate.note_route(route)
        stats['accepted'] += 1
        if early:
            stats['early_closure_success'] += 1
        if first_route_s is None:
            first_route_s = time.monotonic() - began
            stats['first_route_s'] = round(first_route_s, 4)
        if debug:
            print(f'[A1-V2B2-HCACHE-DIAG-V2] ACCEPTED length_m={route.distance_m:.3f} '
                  f'nodes={len(route.nodes)} first_route_s={first_route_s:.3f} early={early}')
        return True

    def close(sub, state, entry, early, entry_tail):
        def reject(reason):
            closure_reasons[reason] += 1
            return False
        if expired() or len(routes) >= params.config.max_routes:
            return False
        if early:
            stats['early_closure_attempts'] += 1
        else:
            stats['final_closure_attempts'] += 1
        # A* to reserved entry, then the final directed edge to Start.
        # Using a fixed terminal edge guarantees the reserved-entry policy.
        if entry in state.visited_nodes:
            return reject("reserved_entry_already_visited")
        if state.distance + lb(state.current_node, entry) + entry_tail > D_max + EPS:
            counters.candidates_pruned_lower_bound += 1
            stats['lower_bound_pruned'] += 1
            return reject('geometric_lower_bound')
        # Lazy closure bound: only when V2 is about to call closure A*.
        network_tail = tail_lb(sub, state.current_node, entry)
        if network_tail is None or expired():
            return reject("deadline")
        if state.distance + network_tail + entry_tail > D_max + EPS:
            stats['network_bound_pruned'] += 1
            return reject('network_bound')
        reason = []
        before = leg(sub, state, entry, entry, min_tail=entry_tail, reject=reason)
        if before is None:
            return reject('entry_leg_' + (reason[0] if reason else 'unknown'))
        # If already below D_min after the last edge, this closure is not valid.
        if before.distance + entry_tail < D_min - EPS:
            stats['too_short'] += 1
            return reject('distance_too_short')
        reason = []
        completed = leg(sub, before, start, entry, closing=True, reject=reason)
        if completed is None:
            return reject('final_edge_' + (reason[0] if reason else 'unknown'))
        old_validation = stats['validation_failed']
        old_duplicate = stats['duplicate_routes']
        old_too_short = stats['too_short']
        if accept(completed, early):
            closure_reasons['accepted'] += 1
            return True
        if stats['validation_failed'] > old_validation:
            return reject('validation_failed')
        if stats['duplicate_routes'] > old_duplicate:
            return reject('duplicate_route')
        if stats['too_short'] > old_too_short:
            return reject('distance_too_short')
        return reject('accept_other')

    for block in _cycle_blocks(graph.graph, start):
        if expired() or len(routes) >= params.config.max_routes:
            break
        stats['blocks'] += 1
        sub = graph.subgraph(block)
        sub_alpha = _safe_heuristic_scale(sub)
        network_bounds = {}  # bounds depend on the current BCC subgraph
        reach_cache = {}  # each BCC has a distinct directed graph
        exits = sorted((v for v in sub.graph.successors(start) if v != start), key=str)
        entries = sorted((v for v in sub.graph.predecessors(start) if v != start), key=str)
        if len(exits) < 2 or len(entries) < 2:
            continue
        dist_out = nx.single_source_dijkstra_path_length(sub.graph, start, weight='length_m')
        dist_back = nx.single_source_dijkstra_path_length(sub.graph.reverse(copy=False), start, weight='length_m')
        candidates = [v for v in block if v != start and v in dist_out and v in dist_back
                      and dist_out[v] + dist_back[v] <= D_max
                      and dist_out[v] <= D_max * .70 and dist_back[v] <= D_max * .70]
        candidates.sort(key=str)
        if not candidates:
            continue
        if debug:
            print(f'[A1-V2B2-HCACHE-DIAG-V2] bcc_nodes={len(block)} candidates={len(candidates)} '
                  f'exits={exits} entries={entries}')
        for count in WAYPOINT_COUNTS:
            for trial in range(MAX_SAMPLES_PER_COUNT):
                if expired() or len(routes) >= params.config.max_routes:
                    break
                stats['patterns'] += 1
                exit_node = exits[(trial + count) % len(exits)]
                entry_options = [v for v in entries if v != exit_node]
                if not entry_options:
                    continue
                entry = entry_options[(trial // len(exits)) % len(entry_options)]
                entry_tail = sub.length(entry, start)
                stats['reserved_entry'] += 1
                # The first leg is exactly one edge Start->exit; avoid A* overhead.
                initial = RouteState.initial(start)
                edge_length = sub.length(start, exit_node)
                if edge_length + lb(exit_node, entry) + entry_tail > D_max + EPS:
                    counters.candidates_pruned_lower_bound += 1
                    stats['lower_bound_pruned'] += 1
                    continue
                edge_key = graph.physical_key(start, exit_node)
                state = RouteState(exit_node, frozenset((start, exit_node)),
                                   frozenset((edge_key,)), [start, exit_node],
                                   [(start, exit_node)], edge_length, 1)
                stats['direct_exit_edges'] += 1
                chosen = {start, exit_node, entry}
                ok = True
                early_tries = 0
                for stage in range(count):
                    if expired() or len(routes) >= params.config.max_routes:
                        ok = False
                        break
                    # Attempt closure before spending more A* calls on waypoints.
                    if (stage >= 1 and early_tries < EARLY_CLOSURE_MAX_PER_PATTERN
                            and state.distance >= D_min * EARLY_CLOSURE_MIN_FRACTION):
                        early_tries += 1
                        close(sub, state, entry, True, entry_tail)
                        if len(routes) >= params.config.max_routes:
                            break
                    desired = (stage + 1) / (count + 1) * params.d_target
                    cur = state.current_node
                    pool = [v for v in candidates if v not in chosen and v not in state.visited_nodes
                            and state.distance + lb(cur, v)
                            + lb_to_entry(v, entry) + entry_tail <= D_max + EPS]
                    if not pool:
                        ok = False
                        break
                    # Prefer candidates whose network-distance bands fit the stage,
                    # while keeping seeded randomness for diversity.
                    rng.shuffle(pool)
                    pool.sort(key=lambda v: (
                        abs((state.distance + lb(state.current_node, v)) - desired)
                        + rng.random() * params.d_target * .35
                        + (0.0 if sstate is None else sstate.waypoint_extra(v, params.d_target))))
                    next_state = None
                    for waypoint in pool[:CANDIDATES_PER_STAGE]:
                        if expired():
                            break
                        counters.candidate_evaluations += 1
                        attempt = leg(sub, state, waypoint, entry,
                                      min_tail=lb_to_entry(waypoint, entry) + entry_tail)
                        if attempt is not None:
                            next_state = attempt
                            chosen.add(waypoint)
                            break
                    if next_state is None:
                        ok = False
                        break
                    state = next_state
                    counters.states_expanded += 1
                if ok and not expired() and len(routes) < params.config.max_routes:
                    close(sub, state, entry, False, entry_tail)
    counters.elapsed_s = time.monotonic() - began
    search_stop_reason = ('max_routes' if len(routes) >= params.config.max_routes
                          else 'timeout' if timed_out or time.monotonic() >= deadline else 'exhausted')
    # Diagnostic replay runs after the timed search. It never changes route selection.
    def reachable(sub, source, goal, banned_nodes=(), banned_edges=()):
        if source in banned_nodes or goal in banned_nodes:
            return False
        G = sub.graph
        def node_ok(n):
            return n not in banned_nodes
        def edge_ok(u, v):
            return graph.physical_key(u, v) not in banned_edges
        return nx.has_path(nx.subgraph_view(G, filter_node=node_ok, filter_edge=edge_ok), source, goal)

    diag_begin = time.monotonic()
    for sub, source, goal, start_node, reserve, visited, used_edges in diagnostic_cases:
        if not reachable(sub, source, goal):
            diag_counts['unreachable_unrestricted'] += 1
            continue
        structural = {start_node, reserve} - {source, goal}
        if not reachable(sub, source, goal, structural):
            diag_counts['blocked_by_reserved_nodes'] += 1
            continue
        history = (set(visited) - {source, goal}) | structural
        if not reachable(sub, source, goal, history):
            diag_counts['blocked_by_visited_nodes'] += 1
        elif not reachable(sub, source, goal, history, used_edges):
            diag_counts['blocked_by_used_physical_edges'] += 1
        else:
            diag_counts['unexpected_reachable'] += 1
    diag_replay_s = time.monotonic() - diag_begin
    if debug:
        print('[A1-V2B2-HCACHE-DIAG-V2] astar_total_s=%.4f astar_measured_calls=%d '
              'sampled_no_path=%d diag_replay_s=%.4f categories=%s' % (
                  diag_astar_s, diag_astar_calls, len(diagnostic_cases),
                  diag_replay_s, dict(diag_counts)))
        print('[A1-V2B2-HCACHE-DIAG-V2] extension_no_path_total=%d sample_policy=first_%d closure_attempts=%d closure_reason_total=%d closure_reasons=%s' % (
            diag_no_path_total, diag_limit,
            stats['early_closure_attempts'] + stats['final_closure_attempts'],
            sum(closure_reasons.values()), dict(sorted(closure_reasons.items()))))
    if debug:
        print('[A1-REACH-PROFILE-V1] ' + ' '.join(
            f'{key}={stats[key]:.6f}' if isinstance(stats[key], float)
            else f'{key}={stats[key]}'
            for key in ('reach_checks', 'reach_builds', 'reach_cache_hits',
                        'reach_pruned', 'reach_pruned_build', 'reach_pruned_hit',
                        'reach_nodes_scanned', 'reach_build_aborted',
                        'reach_total_s', 'reach_build_s',
                        'reach_cache_lookup_s', 'reach_membership_s',
                        'astar_fail_calls', 'astar_fail_s',
                        'astar_success_calls', 'astar_success_s')))
        print('[A1-V2B2-HCACHE-REACH-V1] reach_enabled=%s reach_builds=%d reach_cache_hits=%d reach_nodes_scanned=%d reach_pruned=%d reach_build_s=%.4f' % (
            reach_enabled, stats['reach_builds'], stats['reach_cache_hits'],
            stats['reach_nodes_scanned'], stats['reach_pruned'], stats['reach_build_s']))
    counters.stop_reason = search_stop_reason
    if debug:
        print('[A1-V2B2-HCACHE-DIAG-V2] ' + ' '.join(f'{k}={v}' for k, v in stats.items()))
        print(f'[A1-V2B2-HCACHE-DIAG-V2] astar_calls={counters.astar_calls} '
              f'closure_calls={counters.closure_routing_calls} elapsed_s={counters.elapsed_s:.3f}')
    return routes, counters
