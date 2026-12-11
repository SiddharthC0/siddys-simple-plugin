"""Tkinter desktop interface. Long-running work stays off the UI thread."""
from __future__ import annotations

import os
import queue
import threading
import tkinter as tk

from pathlib import Path
from tkinter import filedialog, messagebox, ttk

from .config import (
    APP_TITLE,
    APP_VERSION,
    DEFAULT_OUTPUT_NAME,
    SUPPORTED_INPUTS
)

from .profile_loader import load_profile
from .report_generator import generate_report


class SPSRCApp:

    def __init__(self, root: tk.Tk):
        self.root = root

        self.root.title(
            f"{APP_TITLE} — {APP_VERSION}"
        )

        self.root.geometry("820x560")
        self.root.minsize(700, 480)

        self.input_path = tk.StringVar()
        self.output_path = tk.StringVar(
            value=str(
                Path.cwd() / DEFAULT_OUTPUT_NAME
            )
        )

        self.status = tk.StringVar(
            value=(
                "Choose a Spark .sparkprofile "
                "or compatible JSON export."
            )
        )

        self.events: queue.Queue = queue.Queue()

        self._build()

        self.root.after(
            100,
            self._poll_events
        )

    def _build(self):

        style = ttk.Style()

        try:
            style.theme_use(
                "vista"
                if os.name == "nt"
                else "clam"
            )
        except tk.TclError:
            pass

        outer = ttk.Frame(
            self.root,
            padding=24
        )

        outer.pack(
            fill="both",
            expand=True
        )

        ttk.Label(
            outer,
            text="SP-SRC",
            font=("Segoe UI", 27, "bold")
        ).pack(anchor="w")

        ttk.Label(
            outer,
            text="Siddy's Plugins Spark Result Calculator",
            font=("Segoe UI", 11)
        ).pack(
            anchor="w",
            pady=(0, 22)
        )

        source = ttk.LabelFrame(
            outer,
            text="Input profile",
            padding=12
        )

        source.pack(
            fill="x",
            pady=7
        )

        ttk.Entry(
            source,
            textvariable=self.input_path
        ).pack(
            side="left",
            fill="x",
            expand=True,
            padx=(0, 10)
        )

        ttk.Button(
            source,
            text="Browse…",
            command=self._choose_input
        ).pack(side="right")

        destination = ttk.LabelFrame(
            outer,
            text="Output directory",
            padding=12
        )

        destination.pack(
            fill="x",
            pady=7
        )

        ttk.Entry(
            destination,
            textvariable=self.output_path
        ).pack(
            side="left",
            fill="x",
            expand=True,
            padx=(0, 10)
        )

        ttk.Button(
            destination,
            text="Browse…",
            command=self._choose_output
        ).pack(side="right")

        details = (
            "SP-SRC analyses the profile locally. It calculates statistics "
            "for every supported numeric metric series and exports charts, "
            "CSV files, JSON data, and a Markdown report. "
            "Original profile data is preserved."
        )

        ttk.Label(
            outer,
            text=details,
            wraplength=740,
            justify="left"
        ).pack(
            anchor="w",
            pady=(18, 12)
        )

        self.run_button = ttk.Button(
            outer,
            text="Analyse profile and generate report",
            command=self._start
        )

        self.run_button.pack(
            anchor="w",
            ipadx=12,
            ipady=8
        )

        self.progress = ttk.Progressbar(
            outer,
            mode="indeterminate"
        )

        self.progress.pack(
            fill="x",
            pady=(20, 8)
        )

        ttk.Label(
            outer,
            textvariable=self.status,
            wraplength=740
        ).pack(anchor="w")

        ttk.Label(
            outer,
            text=(
                f"Version {APP_VERSION}  •  "
                "Offline processing  •  "
                "No profile uploads"
            ),
            foreground="gray"
        ).pack(
            side="bottom",
            anchor="w",
            pady=(18, 0)
        )

    def _choose_input(self):

        filename = filedialog.askopenfilename(
            title="Select Spark profile",
            filetypes=[
                (
                    "Supported profiles",
                    "*.sparkprofile *.json"
                ),
                (
                    "Spark profiles",
                    "*.sparkprofile"
                ),
                (
                    "JSON files",
                    "*.json"
                ),
                (
                    "All files",
                    "*.*"
                )
            ]
        )

        if filename:
            self.input_path.set(filename)

            if not self.output_path.get().strip():
                self.output_path.set(
                    str(
                        Path(filename).with_suffix("")
                    ) + "-SP-SRC"
                )

    def _choose_output(self):

        folder = filedialog.askdirectory(
            title="Choose report output directory"
        )

        if folder:
            self.output_path.set(folder)

    def _start(self):

        source = Path(
            self.input_path.get().strip()
        )

        destination_text = self.output_path.get().strip()

        if not source.is_file():
            messagebox.showerror(
                APP_TITLE,
                "Select an existing profile file."
            )
            return

        if source.suffix.lower() not in SUPPORTED_INPUTS:
            messagebox.showerror(
                APP_TITLE,
                "Choose a .sparkprofile or .json file."
            )
            return

        if not destination_text:
            messagebox.showerror(
                APP_TITLE,
                "Choose an output directory."
            )
            return

        self.run_button.configure(
            state="disabled"
        )

        self.progress.start(12)

        self.status.set(
            "Loading profile and calculating metrics…"
        )

        threading.Thread(
            target=self._worker,
            args=(
                source,
                Path(destination_text)
            ),
            daemon=True
        ).start()

    def _worker(
        self,
        source: Path,
        destination: Path
    ):

        try:
            profile = load_profile(source)

            result = generate_report(
                profile,
                source.name,
                destination
            )

            self.events.put(
                ("success", result)
            )

        except Exception as exc:
            self.events.put(
                ("error", str(exc))
            )

    def _poll_events(self):

        try:
            while True:

                event, payload = self.events.get_nowait()

                self.progress.stop()

                self.run_button.configure(
                    state="normal"
                )

                if event == "success":

                    self.status.set(
                        f"Complete: {payload['series_count']} "
                        f"metric series, {payload['chart_count']} charts."
                    )

                    messagebox.showinfo(
                        APP_TITLE,
                        "Analysis complete.\n\n"
                        f"Metric series: {payload['series_count']}\n"
                        f"Charts: {payload['chart_count']}\n\n"
                        f"Output: {payload['output_dir']}"
                    )

                else:
                    self.status.set("Analysis failed.")

                    messagebox.showerror(
                        APP_TITLE,
                        payload
                    )

        except queue.Empty:
            pass

        self.root.after(
            100,
            self._poll_events
        )


def run():

    root = tk.Tk()

    SPSRCApp(root)

    root.mainloop()