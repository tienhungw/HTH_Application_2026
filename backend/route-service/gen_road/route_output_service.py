
from .route_output_contract import adapt_algorithm_output


def generate_standardized_output(
    graph,
    start,
    params,
    algorithm,
    algorithm_version,
):
    from . import algo_1, algo_2, algo_3

    runners = {
        "A1": algo_1.run,
        "A2": algo_2.run,
        "A3": algo_3.run,
    }

    if algorithm not in runners:
        raise ValueError(f"Unsupported algorithm: {algorithm}")

    routes, counters = runners[algorithm](
        graph,
        start,
        params.d_min,
        params.d_max,
        params,
    )

    return adapt_algorithm_output(
        graph=graph,
        start=start,
        params=params,
        algorithm=algorithm,
        algorithm_version=algorithm_version,
        routes=routes,
        counters=counters,
    )
