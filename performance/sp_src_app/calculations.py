"""Statistical calculations for every numeric series found in a Spark profile."""
from __future__ import annotations

import math
import statistics

from typing import Any

from .metrics import MetricSeries
from .utils import json_safe, to_number
from .thread_analysis import analyze_threads


def percentile(
    values: list[float],
    percentile_value: float
) -> float | None:
    """Linear-interpolated percentile."""

    if not values:
        return None

    ordered = sorted(values)

    if len(ordered) == 1:
        return ordered[0]

    position = (
        (len(ordered) - 1)
        * percentile_value
        / 100.0
    )

    lower = math.floor(position)
    upper = math.ceil(position)

    if lower == upper:
        return ordered[lower]

    fraction = position - lower

    return (
        ordered[lower] * (1 - fraction)
        + ordered[upper] * fraction
    )


def linear_trend(
    times: list[float],
    values: list[float]
) -> dict[str, float | None]:

    if (
        len(times) < 2
        or len(times) != len(values)
    ):
        return {
            "slope_per_minute": None,
            "correlation": None
        }

    x_mean = statistics.fmean(times)
    y_mean = statistics.fmean(values)

    denominator = sum(
        (x - x_mean) ** 2
        for x in times
    )

    if denominator == 0:
        return {
            "slope_per_minute": None,
            "correlation": None
        }

    slope = sum(
        (x - x_mean) * (y - y_mean)
        for x, y in zip(times, values)
    ) / denominator

    y_denominator = sum(
        (y - y_mean) ** 2
        for y in values
    )

    correlation = None

    if y_denominator > 0:
        correlation = sum(
            (x - x_mean) * (y - y_mean)
            for x, y in zip(times, values)
        ) / math.sqrt(
            denominator * y_denominator
        )

    return {
        "slope_per_minute": slope,
        "correlation": correlation
    }


def summarize_series(
    series: MetricSeries
) -> dict[str, Any]:

    values = series.values
    times = series.times

    if not values:
        return {
            "name": series.name,
            "sample_count": 0,
            "unit": series.unit
        }

    first = values[0]
    last = values[-1]

    return {
        "name": series.name,
        "source_metric": series.metric_key,
        "source_field": series.field,
        "unit": series.unit,
        "sample_count": len(values),
        "time_start_minutes": min(times) if times else None,
        "time_end_minutes": max(times) if times else None,
        "minimum": min(values),
        "maximum": max(values),
        "range": max(values) - min(values),
        "mean": statistics.fmean(values),
        "median": statistics.median(values),
        "standard_deviation_population": (
            statistics.pstdev(values)
            if len(values) > 1
            else 0.0
        ),
        "standard_deviation_sample": (
            statistics.stdev(values)
            if len(values) > 1
            else None
        ),
        "p50": percentile(values, 50),
        "p90": percentile(values, 90),
        "p95": percentile(values, 95),
        "p99": percentile(values, 99),
        "first": first,
        "last": last,
        "change": last - first,
        "trend": linear_trend(times, values)
    }


def _flatten_numeric(
    value: Any,
    prefix: str = ""
) -> dict[str, list[float]]:

    found: dict[str, list[float]] = {}

    if isinstance(value, dict):

        for key, child in value.items():

            path = (
                f"{prefix}.{key}"
                if prefix
                else str(key)
            )

            found.update(
                _flatten_numeric(child, path)
            )

    elif isinstance(value, list):

        numbers = [
            n
            for item in value
            if (n := to_number(item)) is not None
        ]

        if numbers:
            found[prefix or "values"] = numbers

        else:
            for index, child in enumerate(value):

                if isinstance(child, (dict, list)):
                    found.update(
                        _flatten_numeric(
                            child,
                            f"{prefix}[{index}]"
                        )
                    )

    else:
        number = to_number(value)

        if number is not None:
            found[prefix or "value"] = [number]

    return found


def summarize_profile(
    profile: dict[str, Any],
    series: list[MetricSeries]
) -> dict[str, Any]:

    metadata = profile.get("metadata", {})

    if not isinstance(metadata, dict):
        metadata = {}

    series_summaries = [
        summarize_series(item)
        for item in series
    ]

    window_data = profile.get(
        "time_window_statistics",
        {}
    )

    window_summaries = {}

    for path, values in _flatten_numeric(
        window_data
    ).items():

        window_summaries[path] = {
            "count": len(values),
            "minimum": min(values),
            "maximum": max(values),
            "mean": statistics.fmean(values),
            "median": statistics.median(values),
            "p95": percentile(values, 95)
        }

    thread_summary = analyze_threads(profile)

    sources = {}

    for key in (
        "class_sources",
        "method_sources",
        "line_sources"
    ):

        value = profile.get(key)

        if isinstance(value, (list, dict)):
            sources[key] = len(value)

    duration_seconds = to_number(
        metadata.get("duration_seconds")
    )

    if duration_seconds is None:

        start_time = to_number(
            metadata.get("start_time")
        )

        end_time = to_number(
            metadata.get("end_time")
        )

        if (
            start_time is not None
            and end_time is not None
            and end_time >= start_time
        ):
            duration_seconds = (
                end_time - start_time
            ) / 1000.0

    return json_safe({

        "profile": {
            "creator": metadata.get("creator"),
            "start_time": metadata.get("start_time"),
            "end_time": metadata.get("end_time"),
            "duration_seconds": duration_seconds,
            "duration_minutes": (
                duration_seconds / 60
                if duration_seconds is not None
                else None
            ),
            "ticks": metadata.get(
                "ticks",
                metadata.get("number_of_ticks")
            ),
            "platform": metadata.get(
                "platform",
                metadata.get("platform_metadata")
            ),
            "platform_statistics": metadata.get(
                "platform_statistics"
            ),
            "system_statistics": metadata.get(
                "system_statistics"
            ),
            "sampler_mode": metadata.get(
                "sampler_mode"
            ),
            "summary": metadata.get("summary")
        },

        "recorded_metric_count": len(series),

        "metric_series": series_summaries,

        "time_window_statistics": window_summaries,

        "thread_analysis": thread_summary,

        "source_table_counts": sources,

        "calculation_notes": [
            "Statistics are calculated from numeric samples present in the profile.",
            "Percentiles use linear interpolation over sorted samples.",
            "CPU fractions are converted to percent; memory and allocation bytes are converted to MiB.",
            "Missing metrics are omitted rather than estimated.",
            "Spark's own metadata summary is retained separately from SP-SRC calculations."
        ]
    })