"""Can thiệp vào tìm kiếm của v28 (nấc 4). Mặc định tắt: A1/A2 chạy đúng như v27.

SearchPolicy gom ba cơ chế, mỗi cơ chế một tham số; 0 = tắt:
  reuse_penalty     (4.1, 4.3) sau mỗi route được nhận, mỗi đoạn vật lý của nó có chi phí tìm kiếm
                    = chiều dài × (1 + reuse_penalty × số route đã dùng đoạn đó, tối đa reuse_cap lần).
                    A* tránh đường đã đi -> ứng viên sau khác ứng viên trước.
  junction_penalty_m (4.2) cộng thêm chi phí (mét) mỗi khi đi qua một nút giao (bậc >= 3), trừ điểm
                    đến của chặng. Thay thế gần đúng cho "chi phí rẽ": ít nút giao hơn -> ít cơ hội rẽ.
  waypoint_novelty  (4.3, chỉ A1) khi xếp waypoint, cộng waypoint_novelty × cự ly mục tiêu cho
                    waypoint nằm trên một route đã nhận -> ưu tiên vùng mới.

Mọi kiểm tra cự ly và Route.distance_m dùng chiều dài thật (routing_hcache.a_star trả chiều dài thật).
"""
from __future__ import annotations

from dataclasses import dataclass, field


@dataclass(frozen=True)
class SearchPolicy:
    reuse_penalty: float = 0.0
    reuse_cap: int = 2
    junction_penalty_m: float = 0.0
    waypoint_novelty: float = 0.0

    @property
    def active(self) -> bool:
        return self.reuse_penalty > 0 or self.junction_penalty_m > 0 or self.waypoint_novelty > 0


@dataclass
class SearchState:
    """Trạng thái dùng chung trong một lần chạy thuật toán."""
    policy: SearchPolicy
    graph: object
    use_count: dict = field(default_factory=dict)     # physical_key -> số route đã nhận dùng đoạn này
    route_nodes: set = field(default_factory=set)     # node thuộc route đã nhận

    def note_route(self, route) -> None:
        keys = {self.graph.physical_key(u, v) for u, v in route.edges}
        for k in keys:
            self.use_count[k] = self.use_count.get(k, 0) + 1
        self.route_nodes.update(route.nodes)

    def edge_cost_for(self, target, graph=None):
        """Hàm chi phí cho một lần gọi A* tới target, hoặc None nếu không cần (giữ đúng đường v27)."""
        p = self.policy
        if p.reuse_penalty <= 0 and p.junction_penalty_m <= 0:
            return None
        g = graph or self.graph
        use, cap, lam, kappa = self.use_count, p.reuse_cap, p.reuse_penalty, p.junction_penalty_m
        if lam > 0 and not use and kappa <= 0:
            return None
        degree_cache = {}

        def cost(u, v, length):
            c = length
            if lam > 0 and use:
                n = use.get(g.physical_key(u, v), 0)
                if n:
                    c *= 1.0 + lam * min(n, cap)
            if kappa > 0 and v != target:
                d = degree_cache.get(v)
                if d is None:
                    d = degree_cache[v] = g.degree(v)
                if d >= 3:
                    c += kappa
            return c
        return cost

    def waypoint_extra(self, node, d_target: float) -> float:
        if self.policy.waypoint_novelty <= 0 or node not in self.route_nodes:
            return 0.0
        return self.policy.waypoint_novelty * d_target
