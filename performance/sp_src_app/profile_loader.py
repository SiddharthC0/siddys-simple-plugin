
from __future__ import annotations

import json
from pathlib import Path
from typing import Any

from .protobuf.decoder import decode_sampler_bytes


class ProfileLoadError(RuntimeError):
    """Raised when a Spark profile cannot be loaded or validated."""


def _decode_spark(path: Path) -> dict[str, Any]:
    try:
        raw_data = path.read_bytes()
    except OSError as exc:
        raise ProfileLoadError(
            f"Could not read Spark profile: {exc}"
        ) from exc

    try:
        decoded = decode_sampler_bytes(raw_data)
    except Exception as exc:
        raise ProfileLoadError(
            f"Could not decode this Spark profile: {exc}"
        ) from exc

    if not isinstance(decoded, dict):
        raise ProfileLoadError(
            "The native decoder did not return a profile object."
        )

    return decoded


def load_profile(path: str | Path) -> dict[str, Any]:
    source = Path(path).expanduser().resolve()

    if not source.is_file():
        raise ProfileLoadError(
            f"Input file does not exist: {source}"
        )

    try:
        if source.suffix.lower() == ".json":
            data = json.loads(
                source.read_text(encoding="utf-8")
            )
        else:
            data = _decode_spark(source)

    except ProfileLoadError:
        raise

    except (OSError, UnicodeError, json.JSONDecodeError) as exc:
        raise ProfileLoadError(
            f"Could not read or parse the selected file: {exc}"
        ) from exc

    if not isinstance(data, dict):
        raise ProfileLoadError(
            "The selected file must contain a profile object."
        )

    # Some exports wrap the useful profile in SamplerData.
    if isinstance(data.get("SamplerData"), dict):
        data = data["SamplerData"]

    expected_sections = (
        "metadata",
        "metrics",
        "time_window_statistics",
        "threads",
    )

    if not any(key in data for key in expected_sections):
        raise ProfileLoadError(
            "This file does not look like a Spark SamplerData profile. "
            "Expected metadata, metrics, time_window_statistics, or threads."
        )

    data["_sp_src_source_name"] = source.name

    return data
