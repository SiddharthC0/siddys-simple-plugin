"""Generate JSON, CSV, Markdown and PNG outputs from one loaded profile."""
from __future__ import annotations

import csv
import json
from pathlib import Path
from typing import Any

from .calculations import summarize_profile
from .charts import generate_charts
from .metrics import extract_series, metric_inventory
from .utils import json_safe


def _write_json(path: Path, data: Any) -> None:
    path.write_text(
        json.dumps(
            json_safe(data),
            indent=2,
            ensure_ascii=False,
            allow_nan=False
        ),
        encoding="utf-8"
    )


def _write_samples_csv(path: Path, series) -> None:
    with path.open(
        "w",
        newline="",
        encoding="utf-8-sig"
    ) as handle:

        writer = csv.writer(handle)

        writer.writerow([
            "metric",
            "source_metric",
            "source_field",
            "elapsed_minutes",
            "value",
            "unit"
        ])

        for item in series:
            for time_value, value in zip(
                item.times,
                item.values
            ):
                writer.writerow([
                    item.name,
                    item.metric_key,
                    item.field or "",
                    time_value,
                    value,
                    item.unit
                ])


def _write_summary_csv(
    path: Path,
    summary: dict[str, Any]
) -> None:

    with path.open(
        "w",
        newline="",
        encoding="utf-8-sig"
    ) as handle:

        writer = csv.writer(handle)

        writer.writerow([
            "metric",
            "unit",
            "samples",
            "minimum",
            "maximum",
            "mean",
            "median",
            "p95",
            "p99",
            "first",
            "last",
            "change"
        ])

        for item in summary.get("metric_series", []):
            writer.writerow([
                item.get("name"),
                item.get("unit"),
                item.get("sample_count"),
                item.get("minimum"),
                item.get("maximum"),
                item.get("mean"),
                item.get("median"),
                item.get("p95"),
                item.get("p99"),
                item.get("first"),
                item.get("last"),
                item.get("change")
            ])


def _write_markdown(
    path: Path,
    summary: dict[str, Any],
    source_name: str
) -> None:

    profile = summary.get("profile", {})

    lines = [
        "# SP-SRC Analysis Report",
        "",
        f"**Source:** {source_name}",
        f"**Duration:** {profile.get('duration_seconds', 'Unknown')} seconds",
        f"**Ticks:** {profile.get('ticks', 'Unknown')}",
        f"**Metric series analysed:** {summary.get('recorded_metric_count', 0)}",
        "",
        "## Calculated metric statistics",
        "",
        "| Metric | Unit | Samples | Min | Mean | Median | P95 | P99 | Max |",
        "|---|---:|---:|---:|---:|---:|---:|---:|---:|"
    ]

    for item in summary.get("metric_series", []):

        def fmt(value):
            return "—" if value is None else f"{value:.4f}"

        lines.append(
            f"| {item['name']} | {item['unit']} | "
            f"{item['sample_count']} | "
            f"{fmt(item.get('minimum'))} | "
            f"{fmt(item.get('mean'))} | "
            f"{fmt(item.get('median'))} | "
            f"{fmt(item.get('p95'))} | "
            f"{fmt(item.get('p99'))} | "
            f"{fmt(item.get('maximum'))} |"
        )

    thread = summary.get("thread_analysis", {})

    lines += [
        "",
        "## Thread and call-tree analysis",
        "",
        f"- Threads: {thread.get('thread_count', 0)}",
        f"- Stack nodes analysed: {thread.get('total_stack_nodes', 0)}",
        f"- Maximum call depth: {thread.get('maximum_call_depth', 0)}",
        (
            f"- Total thread inclusive time: "
            f"{thread.get('total_thread_inclusive_time', 0)} "
            f"{thread.get('time_unit', '')}"
        ),
        "",
        "### Top methods by self time",
        "",
        "| Method | Source | Self time | Inclusive time |",
        "|---|---|---:|---:|"
    ]

    for item in thread.get(
        "top_methods_by_self_time",
        []
    )[:15]:

        lines.append(
            f"| `{item.get('method', '')}` | "
            f"{item.get('source') or 'Unattributed'} | "
            f"{item.get('self_total', 0):.4f} "
            f"{item.get('unit', '')} | "
            f"{item.get('inclusive_total', 0):.4f} "
            f"{item.get('unit', '')} |"
        )

    lines += [
        "",
        "### Class-source self-time totals",
        "",
        "| Source | Self time | Share of all method self time |",
        "|---|---:|---:|"
    ]

    for item in thread.get("source_self_time", []):

        share = item.get(
            "share_of_all_method_self_time_percent"
        )

        share_text = (
            "—"
            if share is None
            else f"{share:.2f}%"
        )

        lines.append(
            f"| {item.get('source')} | "
            f"{item.get('self_total', 0):.4f} "
            f"{item.get('unit', '')} | "
            f"{share_text} |"
        )

    lines += [
        "",
        "## Calculation notes",
        ""
    ]

    lines += [
        f"- {note}"
        for note in summary.get(
            "calculation_notes",
            []
        )
    ]

    lines += [
        "",
        "Raw profile structures are preserved in `raw_profile.json`."
    ]

    path.write_text(
        "\n".join(lines) + "\n",
        encoding="utf-8"
    )


def generate_report(
    profile: dict[str, Any],
    source_name: str,
    output_dir: str | Path
) -> dict[str, Any]:

    destination = Path(
        output_dir
    ).expanduser().resolve()

    destination.mkdir(
        parents=True,
        exist_ok=True
    )

    series = extract_series(profile)

    summary = summarize_profile(
        profile,
        series
    )

    summary["source_file"] = source_name
    summary["metric_inventory"] = metric_inventory(profile)

    _write_json(
        destination / "raw_profile.json",
        profile
    )

    _write_json(
        destination / "analysis.json",
        summary
    )

    metadata = profile.get("metadata", {})

    nested_metrics = (
        metadata.get("metrics", {})
        if isinstance(metadata, dict)
        else {}
    )

    _write_json(
        destination / "metadata.json",
        metadata
    )

    _write_json(
        destination / "metrics.json",
        profile.get("metrics", nested_metrics)
    )

    _write_samples_csv(
        destination / "metric_samples.csv",
        series
    )

    _write_summary_csv(
        destination / "metric_summary.csv",
        summary
    )

    thread_analysis = summary.get(
        "thread_analysis",
        {}
    )

    _write_json(
        destination / "thread_analysis.json",
        thread_analysis
    )

    with (
        destination / "hotspots.csv"
    ).open(
        "w",
        newline="",
        encoding="utf-8-sig"
    ) as handle:

        writer = csv.writer(handle)

        writer.writerow([
            "method",
            "source",
            "inclusive_total",
            "self_total",
            "node_count",
            "unit"
        ])

        for item in thread_analysis.get(
            "top_methods_by_self_time",
            []
        ):

            writer.writerow([
                item.get("method"),
                item.get("source"),
                item.get("inclusive_total"),
                item.get("self_total"),
                item.get("node_count"),
                item.get("unit")
            ])

    with (
        destination / "source_summary.csv"
    ).open(
        "w",
        newline="",
        encoding="utf-8-sig"
    ) as handle:

        writer = csv.writer(handle)

        writer.writerow([
            "source",
            "self_total",
            "unit"
        ])

        for item in thread_analysis.get(
            "source_self_time",
            []
        ):

            writer.writerow([
                item.get("source"),
                item.get("self_total"),
                item.get("unit")
            ])

    _write_markdown(
        destination / "REPORT.md",
        summary,
        source_name
    )

    charts = generate_charts(
        series,
        destination
    )

    return {
        "output_dir": str(destination),
        "series_count": len(series),
        "chart_count": len(charts),
        "charts": [
            str(path)
            for path in charts
        ],
        "files": [
            "raw_profile.json",
            "analysis.json",
            "metadata.json",
            "metrics.json",
            "metric_samples.csv",
            "metric_summary.csv",
            "thread_analysis.json",
            "hotspots.csv",
            "source_summary.csv",
            "REPORT.md",
            "charts/"
        ]
    }