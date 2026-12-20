<#
.SYNOPSIS
Boots the game with the mod's built-in smoke test and reports PASS/FAIL.

.DESCRIPTION
By default runs every case (no recipe viewer, EMI, EMI + REMI, several JEI versions, EMI + JEI), each with a dedicated server stage followed by a
singleplayer client stage. The exit code is 0 only if every stage passed.

The server stage creates a flat world in run/smoke/server/world. The client stage copies it fresh into
run/smoke/client/saves/smoke each time, so every client run starts as a brand new player.

Logs of every stage are kept in run/smoke/logs until the next run. Don't start two runs at once: they share folders.

.PARAMETER Stage
server, client or all (default).

.PARAMETER Case
Which recipe viewers to test with: none, emi, remi (REMI always includes EMI), jei (the version
compiled against), emi-jei, or an older JEI that needs different mixins: jei-19.27 (oldest supported), jei-19.32, jei-19.39,
jei-19.52, jei-19.57, jei-19.71. Defaults to all.

.PARAMETER With
Extra optional mods from build.gradle, without the "with" prefix, e.g. Patchouli or Supplementaries.

.PARAMETER TimeoutSeconds
Seconds before a stage is killed, including Gradle startup.

.EXAMPLE
.\scripts\smoke.ps1

.EXAMPLE
.\scripts\smoke.ps1 client -Case emi

.EXAMPLE
.\scripts\smoke.ps1 -Case emi,remi -With Patchouli,Supplementaries
#>
[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [ValidateSet('all', 'server', 'client')]
    [string]$Stage = 'all',

    [ValidateSet('none', 'emi', 'remi', 'jei', 'emi-jei', 'jei-19.27', 'jei-19.32', 'jei-19.39', 'jei-19.52', 'jei-19.57', 'jei-19.71')]
    [string[]]$Case = @('none', 'emi', 'remi', 'jei', 'emi-jei', 'jei-19.27', 'jei-19.32', 'jei-19.39', 'jei-19.52', 'jei-19.57', 'jei-19.71'),

    [string[]]$With = @(),

    [ValidateRange(1, 86400)]
    [int]$TimeoutSeconds = 600
)

Set-StrictMode -Version 2
$ErrorActionPreference = 'Stop'

$Root = Split-Path -Parent $PSScriptRoot
$SmokeDir = Join-Path $Root 'run\smoke'
$ServerDir = Join-Path $SmokeDir 'server'
$ClientDir = Join-Path $SmokeDir 'client'
$LogDir = Join-Path $SmokeDir 'logs'
$World = Join-Path $ServerDir 'world'

$CaseArgs = @{
    none = @()
    emi  = @('-PwithEmi')
    remi = @('-PwithEmi', '-PwithReliable')
    jei  = @('-PwithJei')
    'emi-jei' = @('-PwithEmi', '-PwithJei')
    'jei-19.27' = @('-PwithJei', '-PjeiRuntime=19.27.0.335')
    'jei-19.32' = @('-PwithJei', '-PjeiRuntime=19.32.0.359')
    'jei-19.39' = @('-PwithJei', '-PjeiRuntime=19.39.0.372')
    'jei-19.52' = @('-PwithJei', '-PjeiRuntime=19.52.0.424')
    'jei-19.57' = @('-PwithJei', '-PjeiRuntime=19.57.0.451')
    'jei-19.71' = @('-PwithJei', '-PjeiRuntime=19.71.0.475', '-PjeiConfigRuntime=0.7.1')
}
$ExtraArgs = @($With | ForEach-Object { "-Pwith$_" })

# Mixin logs "Error loading class" warnings for optional mods (EMI, REMI, JEI) that aren't installed; those are expected.
$IgnorePattern = '\[mixin/\]: Error loading class'
$FailurePattern = 'Mixin apply failed|Mixin transformation of .* failed|NoClassDefFoundError|ClassNotFoundException|Exception caught during firing event|\[Smoke\] FAIL'

function New-Directory([string]$Path) {
    New-Item -ItemType Directory -Force -Path $Path | Out-Null
}

# Minecraft's own config files; written without a BOM, which Windows PowerShell's cmdlets would add.
function Write-DefaultFile([string]$Path, [string[]]$Lines) {
    if (-not (Test-Path -LiteralPath $Path)) {
        [IO.File]::WriteAllText($Path, ($Lines -join "`n") + "`n")
    }
}

function Get-CrashCount([string]$GameDir) {
    $dir = Join-Path $GameDir 'crash-reports'
    if (-not (Test-Path -LiteralPath $dir)) { return 0 }
    return @(Get-ChildItem -LiteralPath $dir -File).Count
}

# The game is a child of the Gradle daemon, not of gradlew, so it has to be stopped through the pid it writes itself.
function Stop-Stage([string]$GameDir, $Gradle) {
    $pidFile = Join-Path $GameDir 'smoke.pid'
    if (Test-Path -LiteralPath $pidFile) {
        $gamePid = [int](Get-Content -LiteralPath $pidFile -Raw)
        $game = Get-Process -Id $gamePid -ErrorAction SilentlyContinue
        if ($game -and $game.ProcessName -like 'java*') {
            Write-Host "  killing game process $gamePid"
            Stop-Process -Id $gamePid -Force -ErrorAction SilentlyContinue
            # Lets gradlew notice and finish by itself.
            $Gradle.WaitForExit(10000) | Out-Null
        }
    }
    if (-not $Gradle.HasExited) {
        # /T also stops the Java process that gradlew.bat started.
        & cmd.exe /c "taskkill /F /T /PID $($Gradle.Id) >nul 2>&1"
    }
}

function Initialize-Server {
    New-Directory $ServerDir
    # Flat world: fast to generate and to load on the client.
    Write-DefaultFile (Join-Path $ServerDir 'server.properties') @(
        'level-type=minecraft\:flat'
        'online-mode=false'
        'spawn-protection=0'
        'gamemode=survival'
    )
}

function Initialize-Client {
    $saves = Join-Path $ClientDir 'saves'
    New-Directory $saves
    # Keep ticking when the window isn't focused, and skip first-launch screens.
    Write-DefaultFile (Join-Path $ClientDir 'options.txt') @(
        'pauseOnLostFocus:false'
        'onboardAccessibility:false'
        'joinedFirstServer:true'
        'skipMultiplayerWarning:true'
        'tutorialStep:none'
        'soundCategory_master:0.0'
    )
    $save = Join-Path $saves 'smoke'
    if (Test-Path -LiteralPath $save) { Remove-Item -LiteralPath $save -Recurse -Force }
    Copy-Item -LiteralPath $World -Destination $save -Recurse
}

# Runs one stage and returns whether it passed.
function Invoke-Stage([string]$CaseName, [string]$StageName) {
    if ($StageName -eq 'server') {
        $task = 'runSmokeServer'; $gameDir = $ServerDir
    } else {
        $task = 'runSmokeClient'; $gameDir = $ClientDir
    }

    $log = Join-Path $gameDir 'logs\latest.log'
    $savedLog = Join-Path $LogDir "$CaseName-$StageName.log"
    $gradleOut = Join-Path $LogDir "$CaseName-$StageName-gradle.log"
    $gradleErr = Join-Path $LogDir "$CaseName-$StageName-gradle-errors.log"
    foreach ($old in @($log, (Join-Path $gameDir 'smoke.pid'))) {
        if (Test-Path -LiteralPath $old) { Remove-Item -LiteralPath $old -Force }
    }

    $crashesBefore = Get-CrashCount $gameDir
    $gradleArgs = @($task) + $CaseArgs[$CaseName] + $ExtraArgs
    $problems = @()

    Write-Host "== $CaseName / ${StageName}: gradlew $($gradleArgs -join ' ')" -ForegroundColor Cyan
    $timer = [Diagnostics.Stopwatch]::StartNew()
    $gradle = Start-Process -FilePath (Join-Path $Root 'gradlew.bat') -ArgumentList $gradleArgs -WorkingDirectory $Root `
        -NoNewWindow -PassThru -RedirectStandardOutput $gradleOut -RedirectStandardError $gradleErr
    # Windows PowerShell only reports ExitCode if the handle was opened while the process was running.
    $null = $gradle.Handle

    try {
        while (-not $gradle.HasExited) {
            if ($timer.Elapsed.TotalSeconds -gt $TimeoutSeconds) {
                $problems += "timed out after ${TimeoutSeconds}s"
                break
            }
            Start-Sleep -Milliseconds 500
        }
    } finally {
        # Also reached on Ctrl+C, so the game isn't left running.
        if (-not $gradle.HasExited) { Stop-Stage $gameDir $gradle }
    }
    $seconds = [int]$timer.Elapsed.TotalSeconds

    if (Test-Path -LiteralPath $log) {
        Copy-Item -LiteralPath $log -Destination $savedLog -Force
        $lines = @(Get-Content -LiteralPath $savedLog -Encoding UTF8)

        $lines | Where-Object { $_.Contains('[Smoke] ') } | ForEach-Object { Write-Host "  $($_ -replace '^.*\[Smoke\] ', '')" }

        $problems += @($lines | Where-Object { $_ -cmatch $FailurePattern -and $_ -cnotmatch $IgnorePattern } | Select-Object -First 10)
        if (-not ($lines | Where-Object { $_.Contains('[Smoke] PASS') })) {
            $problems += 'the game never logged a PASS line'
        }
        if ((Get-CrashCount $gameDir) -gt $crashesBefore) {
            $problems += "new crash report in $(Join-Path $gameDir 'crash-reports')"
        }
        $details = $savedLog
    } else {
        $problems += 'the game never started; end of the Gradle output:'
        $problems += @(@($gradleOut, $gradleErr) | ForEach-Object { Get-Content -LiteralPath $_ -Tail 15 } | Where-Object { $_.Trim() })
        $details = $gradleOut
    }

    # A crashed game already explains itself above, so only mention Gradle if nothing else went wrong.
    if ($problems.Count -eq 0 -and $gradle.ExitCode -ne 0) {
        $problems += "Gradle exited with code $($gradle.ExitCode)"
        $details = $gradleOut
    }

    if ($problems.Count -eq 0) {
        Write-Host "  OK (${seconds}s)" -ForegroundColor Green
        return $true
    }

    $problems | ForEach-Object { Write-Host "    $_" -ForegroundColor Yellow }
    Write-Host "  FAILED (${seconds}s), see $details" -ForegroundColor Red
    return $false
}

New-Directory $LogDir
Get-ChildItem -LiteralPath $LogDir -Filter '*.log' -File | Remove-Item -Force

$results = @()
foreach ($caseName in ($Case | Select-Object -Unique)) {
    $caseName = $caseName.ToLowerInvariant()

    if ($Stage -ne 'client' -or -not (Test-Path -LiteralPath $World)) {
        if ($Stage -eq 'client') { Write-Host 'No smoke world yet, running the server stage first to create one.' }
        Initialize-Server
        $results += [pscustomobject]@{ Case = $caseName; Stage = 'server'; Passed = (Invoke-Stage $caseName 'server') }
    }

    if ($Stage -ne 'server') {
        if (Test-Path -LiteralPath $World) {
            Initialize-Client
            $passed = Invoke-Stage $caseName 'client'
        } else {
            Write-Host "== $caseName / client: skipped, the server stage didn't create a world" -ForegroundColor Red
            $passed = $false
        }
        $results += [pscustomobject]@{ Case = $caseName; Stage = 'client'; Passed = $passed }
    }
}

Write-Host ''
foreach ($result in $results) {
    if ($result.Passed) { $text = 'PASS'; $color = 'Green' } else { $text = 'FAIL'; $color = 'Red' }
    Write-Host ('{0}  {1} / {2}' -f $text, $result.Case, $result.Stage) -ForegroundColor $color
}

if (@($results | Where-Object { -not $_.Passed }).Count -gt 0) {
    Write-Host 'SMOKE TEST FAILED' -ForegroundColor Red
    exit 1
}
Write-Host 'SMOKE TEST PASSED' -ForegroundColor Green
exit 0
