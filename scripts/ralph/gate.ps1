<#
.SYNOPSIS
  Ralph gate (backpressure): verifies a goal independently of the AI. See docs/RALPH_LOOP_SPEC.md section 6.
.EXAMPLE
  powershell -ExecutionPolicy Bypass -File scripts\ralph\gate.ps1 -GoalFile tasks\goals\GOAL-001-x.md
  powershell -ExecutionPolicy Bypass -File scripts\ralph\gate.ps1 -GoalFile tasks\goals\GOAL-001-x.md -Full
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$GoalFile,
    [string]$WorkDir,
    [string]$OutFile,
    [switch]$Full,
    [switch]$Offline,
    [switch]$IncludeUntracked
)
$ErrorActionPreference = 'Stop'
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
. "$here\common.ps1"
if (-not $WorkDir) { $WorkDir = (Resolve-Path "$here\..\..").Path }

if (-not [IO.Path]::IsPathRooted($GoalFile)) { $GoalFile = Join-Path $WorkDir $GoalFile }
$goal = Read-RalphGoal $GoalFile
$offlineFlag = if ($Offline) { '-o ' } else { '' }

# Mandatory quality profile on every iteration (docs/CLEAN_ARCHITECTURE_RULES_SPEC.md section 3).
$qualityTests = @(
    # loop and delivery
    'RalphGoalsHarnessTest', 'DeliveryGraphHarnessTest',
    # layers, modularity, coupling, SRP
    'MultiModuleArchitectureHarnessTest', 'EnterpriseModulesArchitectureHarnessTest', 'CleanArchitectureHarnessTest', 'ModuleDecouplingHarnessTest',
    # security and persistence boundaries
    'ApiRolePolicyEndpointCoverageHarnessTest', 'MigrationPostgresDialectHarnessTest',
    # UI uniformity: colours, icons, KPIs, contrast, panel pattern, thin desktop context
    'UiPrecisionHarnessTest', 'FinalUiUniformityHarnessTest', 'EnterpriseModulesUiUniformityHarnessTest',
    'IconSystemHarnessTest', 'KpiCardUniformityHarnessTest', 'ButtonIconContrastHarnessTest', 'DesktopThinContextTest',
    'PrintableTextHarnessTest', 'ProductIdentityHarnessTest'
)

if ($Full) {
    $cmdLine = "mvn ${offlineFlag}-q test"
} else {
    $tests = $qualityTests + $goal.Verify | Select-Object -Unique
    $cmdLine = "mvn ${offlineFlag}-q test `"-Dtest=$($tests -join ',')`" `"-Dsurefire.failIfNoSpecifiedTests=false`""
}

$started = Get-Date
Write-Host "[gate] $($goal.Id) :: diff-guard"
# Switches cannot be passed as -Name:$value through powershell.exe -File on PS 5.1: append only when set.
# Run through cmd so the guard's stderr (e.g. a crash) lands in the gate report instead of vanishing.
$guardCmd = "powershell.exe -NoProfile -ExecutionPolicy Bypass -File `"$here\diff-guard.ps1`" -WorkDir `"$WorkDir`""
if ($IncludeUntracked) { $guardCmd += ' -IncludeUntracked' }
$guard = Invoke-Native -CommandLine $guardCmd -WorkDir $WorkDir
$guardText = $guard.Output
$guardExit = $guard.ExitCode
if ($guardExit -ne 0 -and $guardText -notmatch 'DIFF-GUARD FAIL') { $guardText = "DIFF-GUARD CRASH (exit $guardExit)`n$guardText" }
Write-Host $guardText.Trim()

Write-Host "[gate] $($goal.Id) :: $cmdLine"
$result = Invoke-Native -CommandLine $cmdLine -WorkDir $WorkDir
# Web evidence (a verify entry under web/): type check and web harness, so web criteria are gated like Java ones
# (docs/PERMISSOES_PROFISSIONAIS_SPEC.md section 2).
$webExit = 0
$webText = ''
if ($Full -or ($goal.Verify | Where-Object { $_ -like 'web/*' })) {
    $webDir = Join-Path $WorkDir 'web'
    $webCmd = if (Test-Path (Join-Path $webDir 'node_modules')) { '' } else { 'npm ci --no-audit --no-fund && ' }
    $webCmd += 'npx tsc -b && npm run -s harness'
    Write-Host "[gate] $($goal.Id) :: web :: $webCmd"
    $web = Invoke-Native -CommandLine $webCmd -WorkDir $webDir
    $webExit = $web.ExitCode
    $webText = "web exit $webExit`n$($web.Output)"
}

$seconds = [int]((Get-Date) - $started).TotalSeconds
$exitCode = if ($result.ExitCode -ne 0) { $result.ExitCode } elseif ($guardExit -ne 0) { 1 } elseif ($webExit -ne 0) { 1 } else { 0 }
$verdict = if ($exitCode -eq 0) { 'PASS' } else { 'FAIL' }

$report = "GATE $verdict ($($goal.Id), ${seconds}s, maven exit $($result.ExitCode), diff-guard exit $guardExit, web exit $webExit)`n`n$guardText`n$cmdLine`n`n$($result.Output)`n$webText"
if ($OutFile) {
    New-Item -ItemType Directory -Force -Path (Split-Path $OutFile -Parent) | Out-Null
    Set-Content -LiteralPath $OutFile -Value $report -Encoding UTF8
}
Write-Host "[gate] $verdict in ${seconds}s"
exit $exitCode
