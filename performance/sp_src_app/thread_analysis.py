"""Interpret Spark's flat thread/call-tree representation."""
from __future__ import annotations

from collections import defaultdict
from typing import Any

from .utils import json_safe, to_number


def _numeric_array(value: Any) -> list[float]:
    if not isinstance(value, list):
        return []

    return [
        number
        for item in value
        if (number := to_number(item)) is not None
    ]


def _mode_and_scale(
    metadata: dict[str, Any]
) -> tuple[str, float, str]:

    mode = metadata.get("sampler_mode", "EXECUTION")

    if isinstance(mode, dict):
        mode = mode.get(
            "name",
            mode.get("value", "EXECUTION")
        )

    normalized = str(mode).upper()

    if normalized in {"1", "ALLOCATION"}:
        return "ALLOCATION", 1.0, "bytes"

    if normalized in {"2", "LOCK"}:
        return "LOCK", 1.0 / 1000.0, "ms"

    if normalized in {"0", "EXECUTION"}:
        return "EXECUTION", 1.0 / 1000.0, "ms"

    return normalized, 1.0, "raw units"


def analyze_threads(
    profile: dict[str, Any]
) -> dict[str, Any]:
    """Calculate inclusive/self totals from Spark's flat node arrays."""

    metadata = profile.get("metadata", {})

    if not isinstance(metadata, dict):
        metadata = {}

    mode, scale, unit = _mode_and_scale(metadata)

    threads = profile.get("threads", [])

    if not isinstance(threads, list):
        threads = []

    class_sources = profile.get("class_sources", {})

    if not isinstance(class_sources, dict):
        class_sources = {}

    aggregate: dict[str, dict[str, Any]] = defaultdict(
        lambda: {
            "inclusive": 0.0,
            "self": 0.0,
            "nodes": 0,
            "source": None
        }
    )

    plugin_totals: dict[str, float] = defaultdict(float)

    thread_results = []
    total_nodes = 0
    max_depth = 0
    total_thread_time = 0.0
    invalid_references = 0

    for thread_index, thread in enumerate(threads):

        if not isinstance(thread, dict):
            continue

        nodes = thread.get("children", [])
        roots = thread.get("children_refs", [])

        if not isinstance(nodes, list):
            nodes = []

        if not isinstance(roots, list):
            roots = []

        visited_path: set[int] = set()

        thread_node_count = 0
        thread_max_depth = 0
        thread_inclusive_total = 0.0

        def walk(
            index: int,
            depth: int
        ) -> tuple[list[float], list[float]]:

            nonlocal total_nodes
            nonlocal max_depth
            nonlocal invalid_references
            nonlocal thread_node_count
            nonlocal thread_max_depth

            if (
                not isinstance(index, int)
                or index < 0
                or index >= len(nodes)
            ):
                invalid_references += 1
                return [], []

            if index in visited_path:
                invalid_references += 1
                return [], []

            node = nodes[index]

            if not isinstance(node, dict):
                return [], []

            visited_path.add(index)

            thread_node_count += 1
            total_nodes += 1

            thread_max_depth = max(
                thread_max_depth,
                depth
            )

            max_depth = max(max_depth, depth)

            inclusive = _numeric_array(
                node.get("times")
            )

            refs = node.get("children_refs", [])

            if not isinstance(refs, list):
                refs = []

            child_arrays = []

            for child_ref in refs:
                if isinstance(child_ref, int):
                    child_inclusive, _ = walk(
                        child_ref,
                        depth + 1
                    )

                    child_arrays.append(child_inclusive)

            self_values = []

            if inclusive:
                for window_index, parent_value in enumerate(inclusive):

                    child_sum = sum(
                        child[window_index]
                        for child in child_arrays
                        if window_index < len(child)
                    )

                    self_values.append(
                        parent_value - child_sum
                    )

            class_name = str(
                node.get("class_name", "UnknownClass")
            )

            method_name = str(
                node.get("method_name", "unknownMethod")
            )

            label = f"{class_name}.{method_name}"

            source = class_sources.get(class_name)

            entry = aggregate[label]

            entry["inclusive"] += (
                sum(inclusive) * scale
            )

            entry["self"] += (
                sum(self_values) * scale
            )

            entry["nodes"] += 1

            if source is not None:
                entry["source"] = str(source)

                plugin_totals[str(source)] += (
                    sum(self_values) * scale
                )

            visited_path.remove(index)

            return inclusive, self_values

        for root_ref in roots:

            if isinstance(root_ref, int):
                root_values, _ = walk(root_ref, 1)

                thread_inclusive_total += (
                    sum(root_values) * scale
                )

        thread_times = _numeric_array(
            thread.get("times")
        )

        if thread_times:
            thread_inclusive_total = (
                sum(thread_times) * scale
            )

        total_thread_time += thread_inclusive_total

        thread_results.append({
            "index": thread_index,
            "name": thread.get(
                "name",
                f"Thread {thread_index + 1}"
            ),
            "node_count": thread_node_count,
            "root_count": len(roots),
            "maximum_depth": thread_max_depth,
            "inclusive_total": thread_inclusive_total,
            "unit": unit
        })

    hotspots = []

    for method, values in aggregate.items():
        hotspots.append({
            "method": method,
            "source": values["source"],
            "inclusive_total": values["inclusive"],
            "self_total": values["self"],
            "node_count": values["nodes"],
            "unit": unit
        })

    hotspots.sort(
        key=lambda item: item["self_total"],
        reverse=True
    )

    total_method_self_time = sum(
        item["self_total"]
        for item in hotspots
    )

    plugins = [
        {
            "source": source,
            "self_total": total,
            "share_of_all_method_self_time_percent": (
                total / total_method_self_time * 100.0
                if total_method_self_time > 0
                else None
            ),
            "unit": unit
        }
        for source, total in plugin_totals.items()
    ]

    plugins.sort(
        key=lambda item: item["self_total"],
        reverse=True
    )

    return json_safe({
        "available": bool(threads),
        "sampler_mode": mode,
        "time_unit": unit,
        "thread_count": len(thread_results),
        "total_stack_nodes": total_nodes,
        "maximum_call_depth": max_depth,
        "total_thread_inclusive_time": total_thread_time,
        "total_method_self_time": total_method_self_time,
        "invalid_or_cyclic_references": invalid_references,
        "threads": thread_results,
        "top_methods_by_self_time": hotspots[:50],
        "source_self_time": plugins,
        "interpretation": (
            "Execution/lock times are converted from microseconds to milliseconds; "
            "allocation values remain bytes. Self time is inclusive time minus direct "
            "children, calculated per sampling window. Source totals use class_sources."
        )
    })