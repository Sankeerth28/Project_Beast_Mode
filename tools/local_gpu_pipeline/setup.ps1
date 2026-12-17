<#
.SYNOPSIS
    Sets up the local RTX 5070 Ti (Blackwell sm_120) GPU workstation environment on Windows 11/10.
    Preserves already-installed PyTorch cu128 / torchvision cu128 (such as 2.9.1+cu128 / 0.24.1+cu128)
    without reinstalling or downgrading.
#>

param(
    [string]$PythonExe = "py",
    [string]$PythonVersionFlag = "-3.11",
    [string]$BlenderExe = "",
    [switch]$UseActiveEnv,
    [switch]$SkipTorch,
    [switch]$SkipEnvCheck
)

$ErrorActionPreference = "Stop"
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RepoRoot = (Resolve-Path (Join-Path $ScriptDir "..\..")).Path
$VenvDir = Join-Path $ScriptDir ".venv"
$VenvPython = Join-Path $VenvDir "Scripts\python.exe"

Write-Host "=== Project Beast Mode — Windows RTX 5070 Ti Local GPU Setup ===" -ForegroundColor Cyan
Write-Host "Repo Root : $RepoRoot"

$TorchProbe = @"
import re, sys
try:
    import torch, torchvision
    if not torch.cuda.is_available(): sys.exit(1)
    cuda_v = tuple(int(x) for x in re.findall(r'\d+', torch.version.cuda or '0.0')[:2])
    t_v = tuple(int(x) for x in re.findall(r'\d+', torch.__version__.split('+')[0])[:2])
    tv_v = tuple(int(x) for x in re.findall(r'\d+', torchvision.__version__.split('+')[0])[:2])
    if cuda_v < (12, 8) or t_v < (2, 7) or tv_v < (0, 22): sys.exit(1)
    print(f'Preserving PyTorch {torch.__version__}, torchvision {torchvision.__version__} (CUDA {torch.version.cuda})')
except Exception:
    sys.exit(1)
"@

$TargetPy = ""
$BasePyArgs = if ($PythonExe -eq "py") { @("py", $PythonVersionFlag) } else { @($PythonExe) }

if ($UseActiveEnv -or $env:VIRTUAL_ENV -or ($env:CONDA_PREFIX -and $env:CONDA_DEFAULT_ENV -ne "base")) {
    $ActiveCheck = & $BasePyArgs -c $TorchProbe 2>$null
    if ($LASTEXITCODE -eq 0 -or $UseActiveEnv) {
        $TargetPy = "ACTIVE"
        Write-Host "[1/4] Using active Python environment: $ActiveCheck" -ForegroundColor Yellow
    }
}

if ($TargetPy -ne "ACTIVE") {
    if (-not (Test-Path $VenvPython)) {
        & $BasePyArgs -c $TorchProbe 2>$null
        if ($LASTEXITCODE -eq 0) {
            Write-Host "[1/4] Base Python has cu128 PyTorch; creating .venv with --system-site-packages..." -ForegroundColor Yellow
            & $BasePyArgs -m venv --system-site-packages $VenvDir
        } else {
            Write-Host "[1/4] Creating isolated virtual environment..." -ForegroundColor Yellow
            & $BasePyArgs -m venv $VenvDir
        }
    }
    $TargetPy = $VenvPython
}

function Invoke-TargetPy {
    param([string[]]$PyArgs)
    if ($TargetPy -eq "ACTIVE") {
        & $BasePyArgs @PyArgs
    } else {
        & $TargetPy @PyArgs
    }
}

if ($SkipTorch) {
    Write-Host "[2/4] -SkipTorch set; preserving existing PyTorch." -ForegroundColor Yellow
} else {
    $ExistingMsg = Invoke-TargetPy @("-c", $TorchProbe) 2>$null
    if ($LASTEXITCODE -eq 0) {
        Write-Host "[2/4] $ExistingMsg (no reinstall/downgrade)." -ForegroundColor Green
    } else {
        Write-Host "[2/4] Installing PyTorch CUDA 12.8 (Blackwell sm_120)..." -ForegroundColor Yellow
        Invoke-TargetPy @("-m", "pip", "install", "--upgrade", "pip", "setuptools", "wheel")
        Invoke-TargetPy @("-m", "pip", "install", "--index-url", "https://download.pytorch.org/whl/cu128", "torch>=2.7.0", "torchvision>=0.22.0")
    }
}

Write-Host "[3/4] Installing missing pipeline packages..." -ForegroundColor Yellow
Invoke-TargetPy @("-m", "pip", "install", "--upgrade-strategy", "only-if-needed", "-r", (Join-Path $ScriptDir "requirements.txt"))

if (-not $SkipEnvCheck) {
    Write-Host "[4/4] Running GPU, PyTorch sm_120 & Blender 4.5 Cycles OptiX verification..." -ForegroundColor Yellow
    $CheckArgs = @((Join-Path $ScriptDir "check_environment.py"))
    if ($BlenderExe -ne "") {
        $CheckArgs += @("--blender-exe", $BlenderExe)
    }
    Invoke-TargetPy $CheckArgs
}

Write-Host "`nSetup complete." -ForegroundColor Green
