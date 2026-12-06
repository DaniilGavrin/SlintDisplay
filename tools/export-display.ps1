param(
    [string]$Viewer = "slint-viewer",
    [string]$Source = "",
    [string]$Name = ""
)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
if (!$Source) { $Source = Join-Path $root "displays/color-test.slint" }
$Source = (Resolve-Path $Source).Path
if (!$Name) { $Name = [IO.Path]::GetFileNameWithoutExtension($Source).ToLowerInvariant() }
if ($Name -notmatch '^[a-z0-9_-]+$') { throw "Invalid resource name" }
$target = Join-Path $root "src/main/resources/assets/slint_display/textures/displays/$Name.png"
New-Item -ItemType Directory -Force (Split-Path -Parent $target) | Out-Null
$temp = Join-Path (Split-Path -Parent $target) "$Name.tmp.png"
try {
    & $Viewer --screenshot $temp $Source
    if ($LASTEXITCODE -ne 0 -or !(Test-Path $temp)) { throw "Slint export failed" }
    Move-Item -Force $temp $target
    if ($Name -eq "color-test") {
        $fallback = Join-Path $root "src/main/resources/assets/slint_display/textures/block/test_screen.png"
        New-Item -ItemType Directory -Force (Split-Path -Parent $fallback) | Out-Null
        Copy-Item -Force $target $fallback
    }
} finally { if (Test-Path $temp) { Remove-Item $temp } }
