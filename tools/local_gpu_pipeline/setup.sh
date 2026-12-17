#!/usr/bin/env bash
set -euo pipefail

# Project Beast Mode — Linux RTX 5070 Ti (Blackwell sm_120) Local GPU Setup
#
# Preserves already-installed working PyTorch cu128 / torchvision cu128 (such as
# PyTorch 2.9.1+cu128 & torchvision 0.24.1+cu128) without downgrading or reinstalling!
#
# Usage:
#   bash tools/local_gpu_pipeline/setup.sh [options]
#
# Options:
#   --python <bin>       Python interpreter to use (default: active python3)
#   --blender <path>     Explicit path to Blender 4.5+ binary
#   --use-active-env     Install missing packages into current active venv/conda env
#   --skip-torch         Skip PyTorch installation check/install
#   --skip-check         Skip running check_environment.py at the end

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
VENV_DIR="${SCRIPT_DIR}/.venv"
PYTHON_BIN="${PYTHON_BIN:-python3}"
BLENDER_BIN="${BEAST_BLENDER_EXE:-}"
SKIP_CHECK=0
SKIP_TORCH=0
USE_ACTIVE_ENV=0

while [[ $# -gt 0 ]]; do
  case "$1" in
    --python) PYTHON_BIN="$2"; shift 2 ;;
    --blender) BLENDER_BIN="$2"; shift 2 ;;
    --use-active-env) USE_ACTIVE_ENV=1; shift ;;
    --skip-torch) SKIP_TORCH=1; shift ;;
    --skip-check) SKIP_CHECK=1; shift ;;
    *) echo "Unknown argument: $1" >&2; exit 1 ;;
  esac
done

echo "=== Project Beast Mode — Linux RTX 5070 Ti Local GPU Setup ==="
echo "Package Root : ${REPO_ROOT}"

_check_torch_cu128() {
  local py_cmd="$1"
  "${py_cmd}" - <<'PY' >/dev/null 2>&1
import re, sys
try:
    import torch, torchvision
    if not torch.cuda.is_available():
        sys.exit(1)
    cuda_ver = tuple(int(x) for x in re.findall(r"\d+", torch.version.cuda or "0.0")[:2])
    torch_ver = tuple(int(x) for x in re.findall(r"\d+", torch.__version__.split("+")[0])[:2])
    tv_ver = tuple(int(x) for x in re.findall(r"\d+", torchvision.__version__.split("+")[0])[:2])
    if cuda_ver < (12, 8) or torch_ver < (2, 7) or tv_ver < (0, 22):
        sys.exit(1)
    print(f"OK torch={torch.__version__} torchvision={torchvision.__version__} cuda={torch.version.cuda}")
except Exception:
    sys.exit(1)
PY
}

_print_torch_info() {
  local py_cmd="$1"
  "${py_cmd}" - <<'PY'
import torch, torchvision
print(f"  Preserving PyTorch {torch.__version__}, torchvision {torchvision.__version__} (CUDA {torch.version.cuda}, GPU: {torch.cuda.get_device_name(0)})")
PY
}

TARGET_PY=""

# 1. Decide whether to reuse current active venv/conda or create/reuse tools/local_gpu_pipeline/.venv
if [[ "${USE_ACTIVE_ENV}" -eq 1 ]] || [[ -n "${VIRTUAL_ENV:-}" ]] || [[ -n "${CONDA_PREFIX:-}" && "${CONDA_DEFAULT_ENV:-base}" != "base" ]]; then
  if _check_torch_cu128 "${PYTHON_BIN}"; then
    TARGET_PY="$(command -v "${PYTHON_BIN}")"
    echo "[1/4] Detected active Python environment with working Blackwell CUDA PyTorch:"
    _print_torch_info "${TARGET_PY}"
  elif [[ "${USE_ACTIVE_ENV}" -eq 1 ]]; then
    TARGET_PY="$(command -v "${PYTHON_BIN}")"
    echo "[1/4] Using active Python environment: ${TARGET_PY}"
  fi
fi

if [[ -z "${TARGET_PY}" ]]; then
  if [[ ! -x "${VENV_DIR}/bin/python" ]]; then
    if _check_torch_cu128 "${PYTHON_BIN}"; then
      echo "[1/4] Base Python already has working cu128 PyTorch; creating .venv with --system-site-packages so it is preserved..."
      "${PYTHON_BIN}" -m venv --system-site-packages "${VENV_DIR}"
    else
      echo "[1/4] Creating isolated virtual environment at ${VENV_DIR}..."
      "${PYTHON_BIN}" -m venv "${VENV_DIR}"
    fi
  else
    echo "[1/4] Reusing existing virtual environment at ${VENV_DIR}..."
  fi
  TARGET_PY="${VENV_DIR}/bin/python"
fi

# 2. Preserve existing PyTorch cu128 / torchvision cu128; only install if missing or < cu128
if [[ "${SKIP_TORCH}" -eq 1 ]]; then
  echo "[2/4] --skip-torch set; leaving PyTorch installation untouched."
elif _check_torch_cu128 "${TARGET_PY}"; then
  echo "[2/4] Working Blackwell CUDA 12.8+ PyTorch stack detected — skipping reinstall/downgrade:"
  _print_torch_info "${TARGET_PY}"
else
  echo "[2/4] Installing PyTorch + torchvision CUDA 12.8 (Blackwell sm_120)..."
  "${TARGET_PY}" -m pip install --upgrade pip setuptools wheel
  "${TARGET_PY}" -m pip install --index-url https://download.pytorch.org/whl/cu128 "torch>=2.7.0" "torchvision>=0.22.0"
fi

# 3. Install only missing / out-of-range supporting Python packages without touching torch
echo "[3/4] Checking/installing pipeline helper packages (requirements.txt)..."
"${TARGET_PY}" -m pip install --upgrade-strategy only-if-needed -r "${SCRIPT_DIR}/requirements.txt"

if [[ "${SKIP_CHECK}" -eq 0 ]]; then
  echo "[4/4] Running GPU, PyTorch sm_120 & Blender 4.5 Cycles OptiX verification..."
  if [[ -n "${BLENDER_BIN}" ]]; then
    "${TARGET_PY}" "${SCRIPT_DIR}/check_environment.py" --blender-exe "${BLENDER_BIN}"
  else
    "${TARGET_PY}" "${SCRIPT_DIR}/check_environment.py"
  fi
fi

echo
echo "Setup complete."
if [[ "${TARGET_PY}" == "${VENV_DIR}/bin/python" ]]; then
  echo "Activate with: source \"${VENV_DIR}/bin/activate\""
else
  echo "Using active Python: ${TARGET_PY}"
fi
