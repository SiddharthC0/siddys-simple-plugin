"""Normalize Spark's recorded time-series metrics into predictable series."""
from __future__ import annotations

from dataclasses import dataclass
from typing import Any

from .utils import to_number


@dataclass
class MetricSeries:
    name: str
    metric_key: str
    field: str | None
    times: list[float]
    values: list[float]
    unit: str = "source units"

    @property
    def sample_count(self) -> int:
        return len(self.values)


def _get_metrics(profile: dict[str, Any]) -> dict[str, Any]:
    """Spark stores Metrics inside metadata; tolerate flattened JSON exports."""
    top_level = profile.get("metrics")

    if isinstance(top_level, dict):
        return top_level

    metadata = profile.get("metadata", {})

    if (
        isinstance(metadata, dict)
        and isinstance(metadata.get("metrics"), dict)
    ):
        return metadata["metrics"]

    return {}


def _duration_seconds(metadata: dict[str, Any]) -> float | None:
    explicit = to_number(metadata.get("duration_seconds"))

    if explicit is not None and explicit > 0:
        return explicit

    start = to_number(metadata.get("start_time"))
    end = to_number(metadata.get("end_time"))

    if start is not None and end is not None and end >= start:
        return (end - start) / 1000.0

    return None


def _unit_and_scale(
    metric_key: str,
    field: str | None
) -> tuple[str, float]:

    key = metric_key.lower()
    field_name = (field or "").lower()

    if "cpu_usage" in key or "cpuusage" in key:
        return "percent", 100.0

    if (
        "memory" in key
        and field_name in {"used", "committed", "init", "max"}
    ):
        return "MiB", 1.0 / (1024 ** 2)

    if "allocation" in key:
        return "MiB/s", 1.0 / (1024 ** 2)

    if (
        "tick_duration" in key
        or "tickduration" in key
        or "ping" in key
    ):
        return "ms", 1.0

    if key == "tps":
        return "ticks/s", 1.0

    if "world_info" in key or "worldinfo" in key:
        return "count", 1.0

    return "source units", 1.0


def _legacy_time_axis(
    raw_times: list[float],
    duration_seconds: float | None
) -> list[float]:

    if not raw_times:
        return []

    largest = max(raw_times)

    if duration_seconds and duration_seconds > 0:
        if largest > duration_seconds / 60.0 * 2.0:
            return [value / 60.0 for value in raw_times]

        return list(raw_times)

    return (
        [value / 60.0 for value in raw_times]
        if largest > 180
        else list(raw_times)
    )


def _protobuf_series_times(
    data: dict[str, Any],
    value_count: int
) -> list[float]:
    """Decode start_timestamp_ms + timestamp_deltas_ms to elapsed minutes."""

    start = to_number(data.get("start_timestamp_ms"))
    deltas_raw = data.get("timestamp_deltas_ms", [])

    deltas = (
        [to_number(value) for value in deltas_raw]
        if isinstance(deltas_raw, list)
        else []
    )

    deltas = [
        value for value in deltas
        if value is not None and value >= 0
    ]

    if value_count == 0:
        return []

    if len(deltas) == value_count - 1:
        offsets = [0.0]

        for delta in deltas:
            offsets.append(offsets[-1] + delta)

    elif len(deltas) >= value_count:
        offsets = []
        elapsed = 0.0

        for delta in deltas[:value_count]:
            elapsed += delta
            offsets.append(elapsed)

    elif not deltas and value_count == 1:
        offsets = [0.0]

    else:
        # Do not invent or interpolate a mismatched time axis.
        return []

    absolute = [
        (start or 0.0) + offset
        for offset in offsets
    ]

    origin = absolute[0]

    return [
        (timestamp - origin) / 60000.0
        for timestamp in absolute
    ]


def _series_rows(data: Any, duration_seconds: float | None):
    """Yield time/value pairs from legacy arrays and protobuf series."""

    if isinstance(data, list):
        times = []
        values = []

        for row in data:
            if (
                isinstance(row, (list, tuple))
                and len(row) >= 2
            ):
                x = to_number(row[0])

                if x is not None:
                    times.append(x)
                    values.append(row[1])

        if times:
            yield (
                _legacy_time_axis(times, duration_seconds),
                values
            )

        return

    if (
        isinstance(data, dict)
        and isinstance(data.get("values"), list)
    ):
        values = data["values"]

        times = _protobuf_series_times(
            data,
            len(values)
        )

        if times and len(times) == len(values):
            yield times, values


def extract_series(
    profile: dict[str, Any]
) -> list[MetricSeries]:

    metadata = profile.get("metadata", {})

    if not isinstance(metadata, dict):
        metadata = {}

    duration = _duration_seconds(metadata)
    metrics = _get_metrics(profile)

    result: list[MetricSeries] = []

    for metric_key, metric_data in metrics.items():

        for times, raw_values in _series_rows(
            metric_data,
            duration
        ):

            if any(
                isinstance(value, dict)
                for value in raw_values
            ):
                fields: list[str] = []

                for value in raw_values:
                    if isinstance(value, dict):
                        for field in value:
                            if field not in fields:
                                fields.append(str(field))

                for field in fields:
                    unit, scale = _unit_and_scale(
                        str(metric_key),
                        field
                    )

                    xs = []
                    ys = []

                    for x, value in zip(times, raw_values):
                        number = (
                            to_number(value.get(field))
                            if isinstance(value, dict)
                            else None
                        )

                        if number is not None:
                            xs.append(x)
                            ys.append(number * scale)

                    if ys:
                        result.append(
                            MetricSeries(
                                name=(
                                    f"{str(metric_key).replace('_', ' ').title()}"
                                    f" — {field}"
                                ),
                                metric_key=str(metric_key),
                                field=field,
                                times=xs,
                                values=ys,
                                unit=unit
                            )
                        )

            else:
                unit, scale = _unit_and_scale(
                    str(metric_key),
                    None
                )

                xs = []
                ys = []

                for x, value in zip(times, raw_values):
                    number = to_number(value)

                    if number is not None:
                        xs.append(x)
                        ys.append(number * scale)

                if ys:
                    result.append(
                        MetricSeries(
                            name=str(metric_key).replace(
                                "_", " "
                            ).title(),
                            metric_key=str(metric_key),
                            field=None,
                            times=xs,
                            values=ys,
                            unit=unit
                        )
                    )

    return result


def metric_inventory(
    profile: dict[str, Any]
) -> list[dict[str, Any]]:

    metrics = _get_metrics(profile)
    inventory = []

    for key, data in metrics.items():

        if (
            isinstance(data, dict)
            and isinstance(data.get("values"), list)
        ):
            count = len(data["values"])

            value_type = (
                type(data["values"][0]).__name__
                if count
                else "empty"
            )

        elif isinstance(data, list):
            count = len(data)

            value_type = (
                type(data[0][1]).__name__
                if data
                and isinstance(data[0], (list, tuple))
                and len(data[0]) > 1
                else "unknown"
            )

        else:
            count = None
            value_type = "unknown"

        inventory.append({
            "metric": str(key),
            "record_count": count,
            "value_type": value_type
        })

    return inventory