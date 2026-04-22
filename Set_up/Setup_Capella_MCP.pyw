# -*- coding: utf-8 -*-
"""
Capella MCP Setup Tool
======================
Desktop setup utility for configuring the Capella MCP Python bridge.
Double-click Run_Setup.bat to start - no terminal needed.

Requirements: Python 3.10+ (stdlib only)
"""

import tkinter as tk
from tkinter import ttk, messagebox, scrolledtext, filedialog
import os
import sys
import subprocess
import json
import threading
from pathlib import Path

# ---------------------------------------------------------------------------
# DEFAULT PATH HINTS  (auto-detected; user can override via Browse)
# ---------------------------------------------------------------------------
_SETUP_DIR    = Path(__file__).resolve().parent
_REPO_DIR     = _SETUP_DIR.parent
_DEFAULT_MCP  = _REPO_DIR / "python-brain" / "mcp_server.py"
_DEFAULT_VENV = _REPO_DIR / "python-brain" / ".venv"

# Placeholder hint strings shown in the Entry widgets when empty
_PH_MCP  = "e.g. C:\\path\\to\\python-brain\\mcp_server.py"
_PH_VENV = "e.g. C:\\path\\to\\python-brain\\.venv"

# ---------------------------------------------------------------------------
# MCP CONFIG TARGET PATHS
# ---------------------------------------------------------------------------
CLAUDE_CONFIG_PATH = (
    Path(os.environ.get("APPDATA", "~")) / "Claude" / "claude_desktop_config.json"
)
CURSOR_CONFIG_PATH = (
    Path(os.environ.get("USERPROFILE", "~")) / ".cursor" / "mcp.json"
)

# ---------------------------------------------------------------------------
# DESIGN TOKENS
# ---------------------------------------------------------------------------
BG_DARK      = "#1a1a2e"
BG_CARD      = "#16213e"
BG_CARD2     = "#0f3460"
BG_ENTRY     = "#0d1b2e"
ACCENT_BLUE  = "#4361ee"
ACCENT_GREEN = "#06d6a0"
ACCENT_RED   = "#ef233c"
ACCENT_WARN  = "#f8961e"
TEXT_PRIMARY = "#e2e8f0"
TEXT_DIM     = "#94a3b8"
BORDER_COLOR = "#2d3748"
LOG_BG       = "#0d0d1a"


# ===========================================================================
class CapellaMCPSetup:
# ===========================================================================

    def __init__(self, root: tk.Tk):
        self.root = root
        self.root.title("Capella MCP - Setup Tool")
        self.root.geometry("820x800")
        self.root.configure(bg=BG_DARK)
        self.root.resizable(True, True)
        self.root.minsize(700, 640)

        try:
            self.root.tk.call("tk", "scaling", 1.2)
        except Exception:
            pass

        # Mutable path state - start empty, user fills via Browse or typing
        self.mcp_server_var = tk.StringVar(value="")
        self.venv_dir_var   = tk.StringVar(value="")

        # Other state
        self.llm_choice = tk.StringVar(value="claude")
        self.venv_ok    = False

        self._build_ui()
        self.root.after(400, self._check_environment)

    # -----------------------------------------------------------------------
    # Computed paths (always read from current StringVar values)
    # -----------------------------------------------------------------------

    @property
    def mcp_server(self) -> Path:
        return Path(self.mcp_server_var.get().strip())

    @property
    def venv_dir(self) -> Path:
        return Path(self.venv_dir_var.get().strip())

    @property
    def venv_python(self) -> Path:
        return self.venv_dir / "Scripts" / "python.exe"

    @property
    def requirements(self) -> Path:
        return self.mcp_server.parent / "requirements.txt"

    # -----------------------------------------------------------------------
    # UI CONSTRUCTION
    # -----------------------------------------------------------------------

    def _build_ui(self):
        # Header
        header = tk.Frame(self.root, bg=BG_CARD2, pady=20)
        header.pack(fill=tk.X)
        tk.Label(
            header, text="[MCP] Capella MCP - Setup Tool",
            font=("Segoe UI", 18, "bold"), bg=BG_CARD2, fg=TEXT_PRIMARY
        ).pack()
        tk.Label(
            header,
            text="Configure your AI-powered Capella MBSE modeling bridge in minutes",
            font=("Segoe UI", 10), bg=BG_CARD2, fg=TEXT_DIM
        ).pack(pady=(4, 0))

        # Scrollable body
        outer = tk.Frame(self.root, bg=BG_DARK)
        outer.pack(fill=tk.BOTH, expand=True)

        self._canvas = tk.Canvas(outer, bg=BG_DARK, highlightthickness=0)
        sb = ttk.Scrollbar(outer, orient="vertical", command=self._canvas.yview)
        self.content = tk.Frame(self._canvas, bg=BG_DARK)

        self.content.bind(
            "<Configure>",
            lambda e: self._canvas.configure(
                scrollregion=self._canvas.bbox("all")
            )
        )
        self._canvas.create_window((0, 0), window=self.content, anchor="nw")
        self._canvas.configure(yscrollcommand=sb.set)
        sb.pack(side=tk.RIGHT, fill=tk.Y)
        self._canvas.pack(side=tk.LEFT, fill=tk.BOTH, expand=True)
        self._canvas.bind_all(
            "<MouseWheel>",
            lambda e: self._canvas.yview_scroll(
                int(-1 * (e.delta / 120)), "units"
            )
        )

        self._build_step1()
        self._build_step2()
        self._build_step3()
        self._build_log()

    # -----------------------------------------------------------------------

    def _make_card(self, step_label: str, title: str) -> tk.Frame:
        outer = tk.Frame(self.content, bg=BG_DARK, pady=4, padx=14)
        outer.pack(fill=tk.X, padx=14, pady=4)

        card = tk.Frame(outer, bg=BG_CARD, bd=0, relief=tk.FLAT,
                        pady=14, padx=18)
        card.pack(fill=tk.X)

        title_row = tk.Frame(card, bg=BG_CARD)
        title_row.pack(fill=tk.X, pady=(0, 8))
        tk.Label(
            title_row, text=f" {step_label} ",
            font=("Segoe UI", 9, "bold"),
            bg=ACCENT_BLUE, fg="white", padx=7, pady=3
        ).pack(side=tk.LEFT)
        tk.Label(
            title_row, text=f"  {title}",
            font=("Segoe UI", 12, "bold"), bg=BG_CARD, fg=TEXT_PRIMARY
        ).pack(side=tk.LEFT)

        tk.Frame(card, bg=BORDER_COLOR, height=1).pack(fill=tk.X, pady=(0, 10))
        return card

    # -----------------------------------------------------------------------

    def _make_path_row(
        self,
        parent: tk.Frame,
        label: str,
        string_var: tk.StringVar,
        placeholder: str,
        browse_type: str,       # "file" or "dir"
        filetypes=None,
    ) -> None:
        """Render: label + editable Entry with placeholder + Browse button."""
        row = tk.Frame(parent, bg=BG_CARD)
        row.pack(fill=tk.X, pady=4)

        tk.Label(
            row, text=label, font=("Segoe UI", 9),
            bg=BG_CARD, fg=TEXT_DIM, width=16, anchor="w"
        ).pack(side=tk.LEFT)

        entry = tk.Entry(
            row,
            font=("Consolas", 9),
            bg=BG_ENTRY, fg=TEXT_DIM,
            insertbackground=TEXT_PRIMARY,
            relief=tk.FLAT, bd=4
        )
        entry.pack(side=tk.LEFT, fill=tk.X, expand=True, ipady=4)

        # -- Placeholder logic -----------------------------------------------
        _is_ph = [True]

        def _show_placeholder():
            entry.delete(0, tk.END)
            entry.insert(0, placeholder)
            entry.config(fg=TEXT_DIM)
            _is_ph[0] = True
            string_var.set("")

        def _on_focus_in(event):
            if _is_ph[0]:
                entry.delete(0, tk.END)
                entry.config(fg=ACCENT_BLUE)
                _is_ph[0] = False

        def _on_focus_out(event):
            value = entry.get().strip()
            if not value or value == placeholder:
                _show_placeholder()
            else:
                if browse_type == "dir":
                    p = Path(value)
                    if p.name not in (".venv", "venv"):
                        value = str(p / ".venv")
                        entry.delete(0, tk.END)
                        entry.insert(0, value)
                string_var.set(value)
                entry.config(fg=ACCENT_BLUE)
                self._check_environment()

        entry.bind("<FocusIn>",  _on_focus_in)
        entry.bind("<FocusOut>", _on_focus_out)
        _show_placeholder()

        # Sync entry when string_var is set programmatically (e.g. Browse)
        def _sync(*_args):
            val = string_var.get()
            if val and val != placeholder:
                entry.config(fg=ACCENT_BLUE)
                entry.delete(0, tk.END)
                entry.insert(0, val)
                _is_ph[0] = False

        string_var.trace_add("write", _sync)

        # -- Browse button ---------------------------------------------------
        def _browse():
            current  = string_var.get()
            init_dir = (
                str(Path(current).parent)
                if current and Path(current).exists()
                else str(Path.home())
            )
            if browse_type == "file":
                path = filedialog.askopenfilename(
                    title=f"Select {label.strip()}",
                    filetypes=filetypes or [
                        ("Python files", "*.py"),
                        ("All files", "*.*"),
                    ],
                    initialdir=init_dir,
                )
            else:
                path = filedialog.askdirectory(
                    title=f"Select {label.strip()}",
                    initialdir=init_dir,
                )
            if path:
                if browse_type == "dir":
                    p = Path(path)
                    if p.name not in (".venv", "venv"):
                        path = str(p / ".venv")
                string_var.set(path)
                self._check_environment()

        tk.Button(
            row, text="Browse...",
            font=("Segoe UI", 9), bg=BG_CARD2, fg=TEXT_PRIMARY,
            activebackground=ACCENT_BLUE, relief=tk.FLAT,
            cursor="hand2", padx=8, pady=4,
            command=_browse
        ).pack(side=tk.LEFT, padx=(6, 0))

    # -----------------------------------------------------------------------
    # STEP 1
    # -----------------------------------------------------------------------

    def _build_step1(self):
        card = self._make_card("STEP 1", "Python Environment Setup")

        tk.Label(
            card,
            text=(
                "Enter the paths below or use Browse to locate them.\n"
                "The script will verify your existing venv and install any "
                "missing packages, or create a new one from scratch."
            ),
            font=("Segoe UI", 9), bg=BG_CARD, fg=TEXT_DIM,
            wraplength=680, justify="left"
        ).pack(anchor="w", pady=(0, 8))

        self._make_path_row(
            card, "mcp_server.py",
            self.mcp_server_var,
            placeholder=_PH_MCP,
            browse_type="file",
            filetypes=[
                ("Python script", "mcp_server.py"),
                ("Python files", "*.py"),
                ("All files", "*.*"),
            ],
        )

        self._make_path_row(
            card, "Venv folder",
            self.venv_dir_var,
            placeholder=_PH_VENV,
            browse_type="dir",
        )

        self.venv_status = tk.Label(
            card,
            text="[i] Enter both paths above, then click Setup Environment.",
            font=("Segoe UI", 10), bg=BG_CARD, fg=TEXT_DIM
        )
        self.venv_status.pack(anchor="w", pady=(10, 0))

        self.python_path_lbl = tk.Label(
            card, text="", font=("Consolas", 9), bg=BG_CARD, fg=TEXT_DIM
        )
        self.python_path_lbl.pack(anchor="w", pady=(2, 10))

        self.env_btn = tk.Button(
            card, text="[+] Setup Environment",
            font=("Segoe UI", 10, "bold"),
            bg=ACCENT_BLUE, fg="white", activebackground="#2d46c9",
            relief=tk.FLAT, cursor="hand2", pady=9, padx=20,
            command=self._run_env_setup
        )
        self.env_btn.pack(anchor="w")

    # -----------------------------------------------------------------------
    # STEP 2
    # -----------------------------------------------------------------------

    def _build_step2(self):
        card = self._make_card("STEP 2", "Select Your AI Assistant")

        tk.Label(
            card, text="Which AI tool will connect to Capella MCP?",
            font=("Segoe UI", 10), bg=BG_CARD, fg=TEXT_DIM
        ).pack(anchor="w", pady=(0, 10))

        options = [
            ("claude", "[Claude] Claude Desktop",
             f"Installs config  -->  {CLAUDE_CONFIG_PATH}"),
            ("cursor", "[Cursor] Cursor IDE",
             f"Installs config  -->  {CURSOR_CONFIG_PATH}"),
            ("both",   "[Both]   Both",
             "Installs MCP config for Claude Desktop AND Cursor"),
        ]

        for val, label, desc in options:
            row = tk.Frame(card, bg=BG_CARD)
            row.pack(fill=tk.X, pady=3)
            tk.Radiobutton(
                row, variable=self.llm_choice, value=val,
                bg=BG_CARD, activebackground=BG_CARD,
                selectcolor=BG_CARD2, fg=TEXT_PRIMARY,
                font=("Segoe UI", 10, "bold"), text=label,
            ).pack(side=tk.LEFT)
            tk.Label(
                row, text=f"   -- {desc}",
                font=("Segoe UI", 9), bg=BG_CARD, fg=TEXT_DIM
            ).pack(side=tk.LEFT)

    # -----------------------------------------------------------------------
    # STEP 3
    # -----------------------------------------------------------------------

    def _build_step3(self):
        card = self._make_card("STEP 3", "Generate & Deploy MCP Config")

        tk.Label(
            card,
            text=(
                "The JSON below shows exactly what will be written to your "
                "AI tool's config file.\n"
                "Click 'Deploy' to install it automatically. If that fails "
                "(permissions), you will see manual instructions."
            ),
            font=("Segoe UI", 10), bg=BG_CARD, fg=TEXT_DIM, justify="left"
        ).pack(anchor="w", pady=(0, 8))

        # -- Live JSON preview -----------------------------------------------
        tk.Label(
            card, text="Config that will be written:",
            font=("Segoe UI", 9, "bold"), bg=BG_CARD, fg=TEXT_DIM
        ).pack(anchor="w", pady=(0, 3))

        self.config_preview = scrolledtext.ScrolledText(
            card, height=8,
            bg=LOG_BG, fg=ACCENT_BLUE,
            font=("Consolas", 9), relief=tk.FLAT,
            insertbackground=TEXT_PRIMARY, wrap=tk.WORD,
            state=tk.DISABLED
        )
        self.config_preview.pack(fill=tk.X, pady=(0, 12))

        # Auto-refresh whenever paths change
        self.mcp_server_var.trace_add("write",
                                      lambda *_: self._refresh_config_preview())
        self.venv_dir_var.trace_add("write",
                                    lambda *_: self._refresh_config_preview())
                                    
        # Call it once to initialize
        self._refresh_config_preview()

        # -- Deploy button ---------------------------------------------------
        self.deploy_btn = tk.Button(
            card, text="[>] Deploy Config",
            font=("Segoe UI", 10, "bold"),
            bg=ACCENT_GREEN, fg=BG_CARD2, activebackground="#04c48e",
            relief=tk.FLAT, cursor="hand2", pady=9, padx=20,
            command=self._deploy_config
        )
        self.deploy_btn.pack(anchor="w")

        self.deploy_status = tk.Label(
            card, text="", font=("Segoe UI", 9),
            bg=BG_CARD, fg=ACCENT_GREEN, wraplength=660, justify="left"
        )
        self.deploy_status.pack(anchor="w", pady=(10, 0))

    # -----------------------------------------------------------------------
    # LOG
    # -----------------------------------------------------------------------

    def _build_log(self):
        wrap = tk.Frame(self.content, bg=BG_DARK, padx=14, pady=6)
        wrap.pack(fill=tk.BOTH, expand=True, padx=14, pady=(0, 16))

        tk.Label(
            wrap, text="Setup Log",
            font=("Segoe UI", 10, "bold"), bg=BG_DARK, fg=TEXT_DIM
        ).pack(anchor="w", pady=(0, 4))

        self.log = scrolledtext.ScrolledText(
            wrap, height=10,
            bg=LOG_BG, fg=ACCENT_GREEN,
            font=("Consolas", 9), relief=tk.FLAT,
            insertbackground=ACCENT_GREEN, wrap=tk.WORD
        )
        self.log.pack(fill=tk.BOTH, expand=True)
        self.log.configure(state=tk.DISABLED)

    # =======================================================================
    # LOGIC
    # =======================================================================

    def _log(self, msg: str):
        def _append():
            self.log.configure(state=tk.NORMAL)
            self.log.insert(tk.END, msg + "\n")
            self.log.see(tk.END)
            self.log.configure(state=tk.DISABLED)
        self.root.after(0, _append)

    # -----------------------------------------------------------------------
    # Config preview helper
    # -----------------------------------------------------------------------

    def _refresh_config_preview(self):
        """Keep the Step-3 JSON preview in sync with current path values."""
        ms = self.mcp_server_var.get().strip()
        vd = self.venv_dir_var.get().strip()

        if ms and vd:
            config  = self._generate_mcp_config()
            preview = json.dumps(config, indent=2)
        else:
            preview = (
                "{\n"
                '  "mcpServers": {\n'
                '    "capella": {\n'
                '      "command": "<fill in paths above>",\n'
                '      "args": ["<fill in paths above>"]\n'
                "    }\n"
                "  }\n"
                "}"
            )

        self.config_preview.configure(state=tk.NORMAL)
        self.config_preview.delete("1.0", tk.END)
        self.config_preview.insert(tk.END, preview)
        self.config_preview.configure(state=tk.DISABLED)

    # -----------------------------------------------------------------------
    # Environment check
    # -----------------------------------------------------------------------

    def _check_environment(self):
        def _run():
            ms_raw = self.mcp_server_var.get().strip()
            vd_raw = self.venv_dir_var.get().strip()

            if not ms_raw or not vd_raw:
                self.root.after(0, lambda: self.venv_status.config(
                    text="[i] Enter both paths above, then click Setup Environment.",
                    fg=TEXT_DIM))
                return

            ms = self.mcp_server
            vp = self.venv_python

            if not ms.exists():
                self.venv_ok = False
                self.root.after(0, lambda: self.venv_status.config(
                    text="[X] mcp_server.py not found at the specified path",
                    fg=ACCENT_RED))
                self._log(f"[WARN] mcp_server.py not found: {ms}")
                return

            if vp.exists():
                self.root.after(0, lambda: self.venv_status.config(
                    text="[...] Verifying installed packages...", fg=ACCENT_WARN))
                reqs = self.requirements
                if reqs.exists():
                    required = set()
                    with open(reqs, "r", encoding="utf-8") as f:
                        for line in f:
                            pkg = line.strip().split("==")[0].split(">=")[0].split("<=")[0].strip()
                            if pkg and not pkg.startswith("#"):
                                required.add(pkg.lower().replace("-", "_"))
                    
                    r = subprocess.run([str(vp), "-m", "pip", "list", "--format=columns"], capture_output=True, text=True)
                    installed = set()
                    if r.returncode == 0:
                        for line in r.stdout.splitlines()[2:]:
                            parts = line.split()
                            if parts:
                                installed.add(parts[0].lower().replace("-", "_"))
                    
                    missing = required - installed
                    if missing:
                        self.venv_ok = False
                        self.root.after(0, lambda: self.venv_status.config(
                            text="[!] Venv exists but missing packages -- click 'Setup Environment'",
                            fg=ACCENT_WARN))
                        self.root.after(0, lambda: self.python_path_lbl.config(
                            text=f"Python: {vp} (needs update)", fg=ACCENT_WARN))
                        self._log(f"[WARN] Virtual Python is missing: {', '.join(sorted(missing))}")
                        return

                self.venv_ok = True
                self.root.after(0, lambda: self.venv_status.config(
                    text="[OK] Virtual environment perfectly configured and ready",
                    fg=ACCENT_GREEN))
                self.root.after(0, lambda: self.python_path_lbl.config(
                    text=f"Python: {vp}", fg=TEXT_DIM))
                self._log(f"[OK] mcp_server.py : {ms}")
                self._log(f"[OK] venv python   : {vp} (and all packages are installed!)")
            else:
                self.venv_ok = False
                self.root.after(0, lambda: self.venv_status.config(
                    text="[!] Venv not found at that path -- click Setup Environment",
                    fg=ACCENT_RED))
                self.root.after(0, lambda: self.python_path_lbl.config(
                    text="", fg=TEXT_DIM))
                self._log(f"[INFO] No venv at: {self.venv_dir}")

        threading.Thread(target=_run, daemon=True).start()

    # -----------------------------------------------------------------------
    # Create / repair venv  (smart: only install missing packages)
    # -----------------------------------------------------------------------

    def _run_env_setup(self):
        if not self.mcp_server.exists():
            messagebox.showerror(
                "Invalid Path",
                f"mcp_server.py not found:\n{self.mcp_server}\n\n"
                "Use the Browse button to select the correct file."
            )
            return

        reqs = self.requirements
        if not reqs.exists():
            messagebox.showerror(
                "Missing requirements.txt",
                f"requirements.txt not found next to mcp_server.py:\n{reqs}\n\n"
                "Make sure you selected the correct mcp_server.py."
            )
            return

        self.env_btn.config(state=tk.DISABLED, text="Working...")
        self.root.after(0, lambda: self.venv_status.config(
            text="Setting up environment...", fg=ACCENT_WARN))

        def _run():
            try:
                python_exe = sys.executable
                venv_path  = self.venv_dir
                self._log(f"[INFO] System Python : {python_exe}")
                self._log(f"[INFO] Venv target   : {venv_path}")

                # ----------------------------------------------------------
                # Step A: Create venv if it doesn't exist
                # ----------------------------------------------------------
                if not (venv_path / "Scripts" / "python.exe").exists():
                    self._log("[INFO] No valid venv found -- creating...")
                    r = subprocess.run(
                        [python_exe, "-m", "venv", str(venv_path)],
                        capture_output=True, text=True
                    )
                    if r.returncode != 0:
                        raise RuntimeError(
                            f"venv creation failed:\n{r.stderr}"
                        )
                    self._log("[OK]  Virtual environment created.")
                # We will use the venv's python executable to run pip module
                vp_exe = str(venv_path / "Scripts" / "python.exe")

                # ----------------------------------------------------------
                # Step B: Determine which packages are missing
                # ----------------------------------------------------------
                required = set()
                with open(reqs, "r", encoding="utf-8") as f:
                    for line in f:
                        pkg = (
                            line.strip()
                            .split("==")[0]
                            .split(">=")[0]
                            .split("<=")[0]
                            .strip()
                        )
                        if pkg and not pkg.startswith("#"):
                            required.add(pkg.lower().replace("-", "_"))

                r = subprocess.run(
                    [vp_exe, "-m", "pip", "list", "--format=columns"],
                    capture_output=True, text=True
                )
                installed = set()
                if r.returncode == 0:
                    for line in r.stdout.splitlines()[2:]:  # skip 2 header rows
                        parts = line.split()
                        if parts:
                            installed.add(parts[0].lower().replace("-", "_"))

                missing = required - installed

                # ----------------------------------------------------------
                # Step C: Install only what is missing
                # ----------------------------------------------------------
                if not missing:
                    self._log(
                        "[OK]  All required packages already installed -- nothing to do."
                    )
                else:
                    self._log(
                        f"[INFO] Missing packages: {', '.join(sorted(missing))}"
                    )
                    self._log(f"[INFO] Installing from: {reqs}")
                    r = subprocess.run(
                        [vp_exe, "-m", "pip", "install", "-r", str(reqs), "--quiet"],
                        capture_output=True, text=True
                    )
                    if r.returncode != 0:
                        raise RuntimeError(
                            f"pip install failed:\n{r.stderr}"
                        )
                    self._log("[OK]  All missing packages installed.")

                # ----------------------------------------------------------
                # Step D: Update UI
                # ----------------------------------------------------------
                self.venv_ok = True
                vp = self.venv_python
                self.root.after(0, lambda: self.venv_status.config(
                    text="[OK] Environment ready!", fg=ACCENT_GREEN))
                self.root.after(0, lambda: self.python_path_lbl.config(
                    text=f"Python: {vp}", fg=TEXT_DIM))
                self.root.after(0, lambda: self.env_btn.config(
                    state=tk.NORMAL, text="[R] Re-check / Update Environment"))
                self._log("[DONE] Environment setup complete.")

                # Also update the preview
                self.root.after(0, self._refresh_config_preview)

            except Exception as exc:
                self._log(f"[ERROR] {exc}")
                self.root.after(0, lambda: self.venv_status.config(
                    text="[X] Error -- see log below", fg=ACCENT_RED))
                self.root.after(0, lambda: self.env_btn.config(
                    state=tk.NORMAL, text="[R] Retry Setup"))

        threading.Thread(target=_run, daemon=True).start()

    # -----------------------------------------------------------------------
    # Config generation + deploy
    # -----------------------------------------------------------------------

    def _generate_mcp_config(self) -> dict:
        return {
            "mcpServers": {
                "capella": {
                    "command": str(self.venv_python),
                    "args":    [str(self.mcp_server)],
                }
            }
        }

    def _install_config(self, name: str, config_path: Path, config: dict):
        try:
            config_path.parent.mkdir(parents=True, exist_ok=True)
            existing: dict = {}
            if config_path.exists():
                try:
                    with open(config_path, "r", encoding="utf-8") as f:
                        existing = json.load(f)
                except Exception:
                    existing = {}
            existing.setdefault("mcpServers", {})
            existing["mcpServers"]["capella"] = config["mcpServers"]["capella"]
            with open(config_path, "w", encoding="utf-8") as f:
                json.dump(existing, f, indent=2)
            return True, str(config_path)
        except PermissionError:
            return False, f"Permission denied -- cannot write to {config_path}"
        except Exception as exc:
            return False, str(exc)

    def _is_app_real(self, key: str) -> tuple[bool, str]:
        """Checks if the target LLM tool is actually installed on this system."""
        local = Path(os.environ.get("LOCALAPPDATA", "~"))
        
        if key == "claude":
            # Check standard installer path
            p1 = local / "Programs" / "Claude" / "Claude.exe"
            # Check Squirrel installer path
            p2 = local / "Claude" / "Update.exe"
            # Check for config parent (already exists if they ran it once)
            p3 = CLAUDE_CONFIG_PATH.parent
            if p1.exists() or p2.exists() or p3.exists():
                return True, ""
            return False, "Claude Desktop not found. Please install it from: https://claude.ai/download"
            
        if key == "cursor":
            # Check standard path
            p1 = local / "Programs" / "cursor" / "Cursor.exe"
            # Check config parent
            p2 = CURSOR_CONFIG_PATH.parent
            if p1.exists() or p2.exists():
                return True, ""
            return False, "Cursor IDE not found. Please install it from: https://cursor.com"
            
        return True, ""

    def _deploy_config(self):
        if not self.venv_ok:
            messagebox.showwarning(
                "Environment Not Ready",
                "Your python environment is not fully setup. Please complete Step 1 first "
                "by verifying the paths and clicking 'Setup Environment'."
            )
            return

        config = self._generate_mcp_config()
        choice = self.llm_choice.get()

        # -- INSTALLATION VERIFICATION --
        apps_to_check = []
        if choice == "claude": apps_to_check = ["claude"]
        elif choice == "cursor": apps_to_check = ["cursor"]
        elif choice == "both": apps_to_check = ["claude", "cursor"]
        
        found = []
        missing = []
        for app in apps_to_check:
            installed, err = self._is_app_real(app)
            if installed: found.append(app)
            else: missing.append((app, err))
        
        deploy_selection = list(found)

        if missing and not found:
            # Everything missing -> Stop
            err_msg = "\n\n".join([m[1] for m in missing])
            messagebox.showwarning("Target App Missing", f"Setup cannot proceed:\n\n{err_msg}")
            self._log("[CANCEL] Deployment aborted: Target apps not found.")
            return
            
        elif missing and found:
            # Mixed state (one found, one missing) -> Offer partial deploy
            missing_names = ", ".join([m[0].capitalize() for m in missing])
            found_names = ", ".join([f.capitalize() for f in found])
            
            proceed = messagebox.askyesno(
                "Partial Installation Detected",
                f"I found {found_names} but could NOT find {missing_names}.\n\n"
                f"Would you like to proceed with deploying to {found_names} only?"
            )
            if not proceed:
                self._log("[CANCEL] Deployment aborted by user.")
                return
            deploy_selection = found

        targets: list[tuple[str, Path]] = []
        if "claude" in deploy_selection:
            targets.append(("Claude Desktop (Standard)", CLAUDE_CONFIG_PATH))
            
            # Detect Windows MSIX / Store app installations of Claude
            local_appdata = Path(os.environ.get("LOCALAPPDATA", "~"))
            for p in local_appdata.glob("Packages/*Claude*/LocalCache/Roaming/Claude"):
                store_path = p / "claude_desktop_config.json"
                targets.append(("Claude Desktop (Windows Store)", store_path))
                
        if "cursor" in deploy_selection:
            targets.append(("Cursor IDE", CURSOR_CONFIG_PATH))

        self._log("\n[CONFIG] Deploying...")
        results = []
        for name, path in targets:
            ok, msg = self._install_config(name, path, config)
            results.append((name, ok, msg))
            self._log(f"  [{'OK  ' if ok else 'WARN'}] {name}: {msg}")

        all_ok  = all(ok for _, ok, _ in results)
        summary = "\n".join(
            f"{'[OK]' if ok else '[!] Manual needed'} {n}: {m}"
            for n, ok, m in results
        )
        self.root.after(0, lambda: self.deploy_status.config(
            text=summary,
            fg=ACCENT_GREEN if all_ok else ACCENT_WARN
        ))

        if all_ok:
            self._log("[DONE] Config deployed. Restart your AI tool.")
            messagebox.showinfo(
                "Setup Complete!",
                "MCP config installed successfully!\n\n"
                "IMPORTANT: Restart Claude Desktop / Cursor for the config "
                "to take effect.\n\n"
                "Make sure Capella is open before starting a modeling session."
            )
        else:
            failed = [
                (n, p)
                for (n, p), (_, ok, _) in zip(targets, results)
                if not ok
            ]
            self._show_manual_dialog(config, failed)

    # -----------------------------------------------------------------------
    # Manual instructions dialog
    # -----------------------------------------------------------------------

    def _show_manual_dialog(self, config: dict, failed_targets: list):
        win = tk.Toplevel(self.root)
        win.title("Manual Installation Required")
        win.geometry("720x540")
        win.configure(bg=BG_DARK)
        win.grab_set()

        tk.Label(
            win, text="[!] Manual Installation Required",
            font=("Segoe UI", 15, "bold"), bg=BG_DARK, fg=ACCENT_WARN
        ).pack(pady=16)

        for name, path in failed_targets:
            tk.Label(
                win,
                text=f"For {name} -- paste the JSON below into:\n  {path}",
                font=("Segoe UI", 10), bg=BG_DARK, fg=TEXT_DIM, justify="left"
            ).pack(anchor="w", padx=20, pady=(0, 4))

        tk.Label(
            win, text="Config to paste:",
            font=("Segoe UI", 10, "bold"), bg=BG_DARK, fg=TEXT_PRIMARY
        ).pack(anchor="w", padx=20)

        txt = scrolledtext.ScrolledText(
            win, bg=LOG_BG, fg=ACCENT_GREEN,
            font=("Consolas", 10), height=13, relief=tk.FLAT
        )
        txt.pack(fill=tk.BOTH, expand=True, padx=20, pady=8)
        txt.insert(tk.END, json.dumps(config, indent=2))
        txt.configure(state=tk.DISABLED)

        tk.Button(
            win, text="Close", font=("Segoe UI", 10),
            bg=ACCENT_BLUE, fg="white", relief=tk.FLAT,
            command=win.destroy, pady=7, padx=20
        ).pack(pady=10)


# ---------------------------------------------------------------------------
# ENTRY POINT
# ---------------------------------------------------------------------------

def main():
    root = tk.Tk()
    CapellaMCPSetup(root)
    root.mainloop()


if __name__ == "__main__":
    main()
