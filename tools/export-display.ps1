param([string]$Viewer = "slint-viewer")
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$source = Join-Path $root "displays/color-test.slint"
$target = Join-Path $root "src/main/resources/assets/slint_display/textures/block/test_screen.png"
New-Item -ItemType Directory -Force (Split-Path -Parent $target) | Out-Null
$temp = Join-Path (Split-Path -Parent $target) "test_screen.tmp.png"
try {
    & $Viewer --screenshot $temp $source
    if ($LASTEXITCODE -ne 0 -or !(Test-Path $temp)) { throw "Slint export failed" }
    Move-Item -Force $temp $target
} finally { if (Test-Path $temp) { Remove-Item $temp } }
