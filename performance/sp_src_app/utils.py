from __future__ import annotations
import math
import re
from datetime import datetime, timezone
from typing import Any

def to_number(value: Any) -> float | None:
    if isinstance(value, bool) or value is None:
        return None
    try:
        number = float(value)
    except (TypeError, ValueError, OverflowError):
        return None
    return number if math.isfinite(number) else None

def slugify(value: str) -> str:
    result = re.sub(
        r"[^a-zA-Z0-9]+",
        "_",
        str(value)
    ).strip("_").lower()

    return result or "metric"

def json_safe(value: Any) -> Any:
    """Recursively convert uncommon values into JSON-serializable values."""
    if isinstance(value, dict):
        return {
            str(k): json_safe(v)
            for k, v in value.items()
        }

    if isinstance(value, (list, tuple)):
        return [json_safe(v) for v in value]

    if isinstance(value, (str, int, float, bool)) or value is None:
        if isinstance(value, float) and not math.isfinite(value):
            return None
        return value

    return str(value)

def format_duration(seconds: Any) -> str:
    number = to_number(seconds)
    total = max(0, int(number or 0))

    hours, remainder = divmod(total, 3600)
    minutes, secs = divmod(remainder, 60)

    if hours:
        return f"{hours}h {minutes}m {secs}s"

    if minutes:
        return f"{minutes}m {secs}s"

    return f"{secs}s"

def format_timestamp(value: Any) -> str:
    number = to_number(value)

    if number is None:
        return "Unknown"

    try:
        return datetime.fromtimestamp(
            number,
            tz=timezone.utc
        ).isoformat()

    except (OverflowError, OSError, ValueError):
        return str(value)