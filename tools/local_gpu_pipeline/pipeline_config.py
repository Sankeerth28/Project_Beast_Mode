"""
Cross-platform configuration, path resolution, Blender locator, license policy helpers,
and structured telemetry recorder for Project Beast Mode — Phase 5.8H-L Local GPU Pipeline.
Works cleanly on both Windows and Linux without /tmp or OS-specific hardcoding.
"""

from __future__ import annotations

import json
import os
import platform
import shutil
import tempfile
import time
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Dict, List, Optional


REPO_ROOT = Path(__file__).resolve().parents[2]
TOOLS_DIR = Path(__file__).resolve().parent
VERSION_MANIFEST_PATH = TOOLS_DIR / "version_manifest.json"
DEFAULT_OUTPUT_DIR = REPO_ROOT / "workstation_artifacts"
DEFAULT_WORK_DIR = Path(
    os.environ.get("BEAST_WORK_DIR", str(Path(tempfile.gettempdir()) / "beast_mode_3d_work"))
)
ANDROID_MODELS_DIR = REPO_ROOT / "app" / "src" / "main" / "assets" / "models"
ANDROID_MANIFEST_PATH = ANDROID_MODELS_DIR / "exercise_3d_manifest.json"
ANDROID_THUMBNAILS_DIR = REPO_ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
DEFAULT_WARRIOR_C3_2B_BLEND = (
    REPO_ROOT / "assets_src" / "characters" / "stage_c3_2b_warrior" / "warrior_rank3_c3_2b.blend"
)

ALLOWED_LICENSES = {"CC0-1.0", "CC0", "MIT", "Apache-2.0", "BSD-3-Clause"}
FORBIDDEN_LICENSE_TOKENS = ("CC-BY-SA", "SA-4.0", "SA-2.1", "GPL", "AGPL", "NONCOMMERCIAL", "MIXAMO")


def load_version_manifest() -> Dict[str, Any]:
    with open(VERSION_MANIFEST_PATH, "r", encoding="utf-8") as f:
        return json.load(f)


def resolve_blender_executable(explicit_path: Optional[str] = None) -> Optional[Path]:
    candidates: List[Path] = []
    if explicit_path:
        candidates.append(Path(explicit_path))
    env_blender = os.environ.get("BEAST_BLENDER_EXE") or os.environ.get("BLENDER_EXE")
    if env_blender:
        candidates.append(Path(env_blender))

    which_blender = shutil.which("blender")
    if which_blender:
        candidates.append(Path(which_blender))

    system = platform.system().lower()
    if system == "windows":
        prog_files = Path(os.environ.get("ProgramFiles", "C:\\Program Files"))
        for folder in (
            "Blender Foundation\\Blender 4.5\\blender.exe",
            "Blender Foundation\\Blender 4.5 LTS\\blender.exe",
            "Blender Foundation\\Blender\\blender.exe",
        ):
            candidates.append(prog_files / folder)
        scoop_shim = Path.home() / "scoop" / "shims" / "blender.exe"
        candidates.append(scoop_shim)
    else:
        for p in (
            "/usr/local/bin/blender",
            "/usr/bin/blender",
            "/snap/bin/blender",
            str(Path.home() / "blender-4.5" / "blender"),
            "/opt/blender-4.5/blender",
        ):
            candidates.append(Path(p))

    for cand in candidates:
        if cand.is_file():
            return cand.resolve()
    return None


@dataclass
class PipelinePaths:
    input_dir: Path
    output_dir: Path
    work_dir: Path
    mpfb_data_dir: Optional[Path]
    cc0_assets_dir: Optional[Path]
    source_blend: Path
    blender_exe: Optional[Path]
    cycles_device: str = "OPTIX"

    @property
    def intermediate_dir(self) -> Path:
        return self.output_dir / "intermediate"

    @property
    def hero_glb_dir(self) -> Path:
        return self.output_dir / "hero_glb"

    @property
    def previews_dir(self) -> Path:
        return self.output_dir / "previews"

    @property
    def thumbnails_dir(self) -> Path:
        return self.output_dir / "thumbnails"

    @property
    def telemetry_dir(self) -> Path:
        return self.output_dir / "telemetry"

    @property
    def exchange_root_dir(self) -> Path:
        return self.output_dir / "exchange_bundle"

    def ensure_dirs(self) -> None:
        for d in (
            self.output_dir,
            self.work_dir,
            self.intermediate_dir,
            self.hero_glb_dir,
            self.previews_dir,
            self.thumbnails_dir,
            self.telemetry_dir,
            self.exchange_root_dir,
        ):
            d.mkdir(parents=True, exist_ok=True)


def build_pipeline_paths(
    input_dir: Optional[str] = None,
    output_dir: Optional[str] = None,
    work_dir: Optional[str] = None,
    mpfb_data_dir: Optional[str] = None,
    cc0_assets_dir: Optional[str] = None,
    source_blend: Optional[str] = None,
    blender_exe: Optional[str] = None,
    cycles_device: Optional[str] = None,
) -> PipelinePaths:
    in_path = Path(input_dir or os.environ.get("BEAST_INPUT_DIR") or str(REPO_ROOT / "assets_src"))
    out_path = Path(output_dir or os.environ.get("BEAST_OUTPUT_DIR") or str(DEFAULT_OUTPUT_DIR))
    work_path = Path(work_dir or str(DEFAULT_WORK_DIR))

    mpfb_env = mpfb_data_dir or os.environ.get("MPFB_DATA_DIR")
    mpfb_path = Path(mpfb_env) if mpfb_env else None
    if mpfb_path is None:
        local_mpfb = REPO_ROOT / "mpfb_data"
        if local_mpfb.is_dir():
            mpfb_path = local_mpfb

    cc0_env = cc0_assets_dir or os.environ.get("CC0_ASSETS_DIR")
    cc0_path = Path(cc0_env) if cc0_env else None
    if cc0_path is None:
        local_cc0 = REPO_ROOT / "cc0_assets"
        if local_cc0.is_dir():
            cc0_path = local_cc0

    blend_path = Path(
        source_blend
        or os.environ.get("BEAST_HUMAN_SOURCE_BLEND")
        or str(DEFAULT_WARRIOR_C3_2B_BLEND)
    )
    resolved_blender = resolve_blender_executable(blender_exe)
    dev = (cycles_device or os.environ.get("BEAST_CYCLES_DEVICE") or "OPTIX").upper()
    if dev not in ("OPTIX", "CUDA", "CPU", "AUTO"):
        dev = "OPTIX"

    paths = PipelinePaths(
        input_dir=in_path.resolve(),
        output_dir=out_path.resolve(),
        work_dir=work_path.resolve(),
        mpfb_data_dir=mpfb_path.resolve() if mpfb_path else None,
        cc0_assets_dir=cc0_path.resolve() if cc0_path else None,
        source_blend=blend_path.resolve(),
        blender_exe=resolved_blender,
        cycles_device=dev,
    )
    paths.ensure_dirs()
    return paths


def is_license_apk_compliant(license_str: str) -> bool:
    norm = (license_str or "").strip().upper()
    if not norm:
        return False
    for bad in FORBIDDEN_LICENSE_TOKENS:
        if bad in norm:
            return False
    return any(ok.upper() in norm for ok in ALLOWED_LICENSES)


@dataclass
class TelemetryRecorder:
    stage: str
    output_path: Path
    started_at: float = field(default_factory=time.time)
    events: List[Dict[str, Any]] = field(default_factory=list)
    metrics: Dict[str, Any] = field(default_factory=dict)
    warnings: List[str] = field(default_factory=list)
    errors: List[str] = field(default_factory=list)

    def log_event(self, name: str, **details: Any) -> None:
        self.events.append(
            {
                "timestamp_epoch": round(time.time(), 3),
                "elapsed_sec": round(time.time() - self.started_at, 3),
                "event": name,
                **details,
            }
        )

    def warn(self, msg: str) -> None:
        self.warnings.append(msg)
        self.log_event("warning", message=msg)

    def error(self, msg: str) -> None:
        self.errors.append(msg)
        self.log_event("error", message=msg)

    def save(self, status: str = "OK") -> Path:
        self.output_path.parent.mkdir(parents=True, exist_ok=True)
        payload = {
            "stage": self.stage,
            "status": status,
            "platform": {
                "system": platform.system(),
                "release": platform.release(),
                "python": platform.python_version(),
            },
            "elapsed_sec": round(time.time() - self.started_at, 3),
            "metrics": self.metrics,
            "warnings": self.warnings,
            "errors": self.errors,
            "events": self.events,
        }
        with open(self.output_path, "w", encoding="utf-8") as f:
            json.dump(payload, f, indent=2)
        return self.output_path
