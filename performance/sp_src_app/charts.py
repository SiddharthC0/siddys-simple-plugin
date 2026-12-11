"""Original PNG chart generation for normalized metric series."""
from __future__ import annotations

from pathlib import Path

import matplotlib
matplotlib.use("Agg")

import matplotlib.pyplot as plt

from .config import (
    CHART_DPI,
    CHART_HEIGHT,
    CHART_WIDTH
)

from .metrics import MetricSeries
from .utils import slugify


def _draw_series(ax, series: MetricSeries) -> None:
    ax.plot(
        series.times,
        series.values,
        linewidth=1.5,
        label=series.name
    )

    ax.set_title(
        series.name,
        fontsize=12,
        weight="bold"
    )

    ax.set_xlabel("Elapsed time (minutes)")
    ax.set_ylabel(series.unit)
    ax.grid(True, alpha=0.25)


def generate_charts(
    series_list: list[MetricSeries],
    output_dir: Path
) -> list[Path]:

    chart_dir = output_dir / "charts"
    chart_dir.mkdir(parents=True, exist_ok=True)

    generated: list[Path] = []

    for index, series in enumerate(
        series_list,
        start=1
    ):

        if not series.values:
            continue

        fig, ax = plt.subplots(
            figsize=(CHART_WIDTH, CHART_HEIGHT),
            dpi=CHART_DPI
        )

        _draw_series(ax, series)

        fig.tight_layout()

        path = chart_dir / (
            f"{index:02d}_{slugify(series.name)}.png"
        )

        fig.savefig(
            path,
            bbox_inches="tight"
        )

        plt.close(fig)
        generated.append(path)

    if series_list:
        count = len(series_list)
        columns = 2
        rows = (count + columns - 1) // columns

        fig, axes = plt.subplots(
            rows,
            columns,
            figsize=(16, max(5, rows * 3.8)),
            dpi=130
        )

        if not isinstance(axes, (list, tuple)):
            try:
                axes = axes.ravel()
            except AttributeError:
                axes = [axes]
        else:
            axes = list(axes)

        for ax, series in zip(axes, series_list):
            _draw_series(ax, series)

        for ax in list(axes)[count:]:
            ax.axis("off")

        fig.suptitle(
            "SP-SRC — Recorded Metric Overview",
            fontsize=18,
            weight="bold"
        )

        fig.tight_layout(
            rect=[0, 0, 1, 0.98]
        )

        dashboard = chart_dir / "00_metric_overview.png"

        fig.savefig(
            dashboard,
            bbox_inches="tight"
        )

        plt.close(fig)
        generated.insert(0, dashboard)

    return generated