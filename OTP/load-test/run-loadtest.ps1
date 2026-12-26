<#
.SYNOPSIS
  Load-tests otp-account-service: starts N app instances with the "loadtest" profile (log-only email/SMS,
  separate test database), runs the Gatling simulation against them, samples their CPU and memory, then
  stops them and removes the test database and OTP files. The normal app on port 8080 is not touched.

.EXAMPLE
  .\run-loadtest.ps1 -Smoke                 # 5 -> 10 users for ~30 s, to check the setup
.EXAMPLE
  .\run-loadtest.ps1                        # 50 -> 200 -> 500 concurrent users on 1 instance (~4.5 min)
.EXAMPLE
  .\run-loadtest.ps1 -Instances 3           # same load spread round-robin over ports 8081-8083
.EXAMPLE
  .\run-loadtest.ps1 -AppArgs '--spring.datasource.hikari.maximum-pool-size=30'   # try a tuning change
#>
param(
    [int]$Instances = 1,
    [string]$Steps = '50,200,500',
    [int]$RampSeconds = 30,
    [int]$HoldSeconds = 60,
    [int]$FirstPort = 8081,
    [string[]]$AppArgs = @(),
    [switch]$Smoke,
    [switch]$Build,
    [switch]$KeepData
)

$ErrorActionPreference = 'Stop'
$otpRoot = Split-Path -Parent $PSScriptRoot
$jar = Join-Path $otpRoot 'target\otp-account-service-0.0.1-SNAPSHOT.jar'
$settings = Join-Path $otpRoot 'settings-central.xml'
$work = Join-Path $otpRoot 'data\loadtest'
$mvnSettings = if (Test-Path $settings) { @('-s', $settings) } else { @() }

if ($Smoke) { $Steps = '5,10'; $RampSeconds = 5; $HoldSeconds = 10 }

if ($Build) {
    & mvn -B -ntp -q @mvnSettings -f (Join-Path $otpRoot 'pom.xml') -DskipTests package
    if ($LASTEXITCODE) { throw 'Application build failed.' }
}
if (-not (Test-Path $jar)) { throw "Jar not found: $jar. Build it (mvn -DskipTests package) or pass -Build." }

$ports = @($FirstPort..($FirstPort + $Instances - 1))
foreach ($port in $ports) {
    if (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue) {
        throw "Port $port is already in use. Stop that process or choose another -FirstPort."
    }
}

if (Test-Path $work) { Remove-Item $work -Recurse -Force }
New-Item -ItemType Directory $work | Out-Null
# Run from a copy: on Windows the running dev instance keeps target\*.jar locked.
Copy-Item $jar (Join-Path $work 'app.jar')

# Throwaway per-run signing key shared by every instance, so a token issued by one is accepted by the others.
$jwtBytes = [byte[]]::new(32)
[Security.Cryptography.RandomNumberGenerator]::Fill($jwtBytes)
$jwtSecret = [Convert]::ToBase64String($jwtBytes)

function Start-Instance([int]$port) {
    $javaArgs = @('-jar', 'data\loadtest\app.jar', '--spring.profiles.active=loadtest', "--server.port=$port",
        "--logging.file.path=data/loadtest/logs-$port", "--app.jwt.secret=$jwtSecret") + $AppArgs
    Start-Process java -ArgumentList $javaArgs -WorkingDirectory $otpRoot -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput (Join-Path $work "instance-$port.out") `
        -RedirectStandardError (Join-Path $work "instance-$port.err")
}

function Wait-Ready($proc, [int]$port) {
    $deadline = (Get-Date).AddSeconds(120)
    while ((Get-Date) -lt $deadline) {
        if ($proc.HasExited) {
            Get-Content (Join-Path $work "instance-$port.out") -Tail 25
            throw "Instance on port $port exited during startup (see data\loadtest\instance-$port.out)."
        }
        try {
            if ((Invoke-WebRequest "http://localhost:$port/api/courses" -UseBasicParsing -TimeoutSec 2).StatusCode -eq 200) { return }
        } catch { }
        Start-Sleep -Milliseconds 500
    }
    throw "Instance on port $port did not become ready within 120 s."
}

$procs = @()
$gatlingExit = $null
try {
    # The first instance creates the schema and hosts the shared H2 database; the rest connect to it.
    Write-Host "Starting $Instances instance(s) on port(s) $($ports -join ', ') with the loadtest profile..."
    $procs += Start-Instance $ports[0]
    Wait-Ready $procs[0] $ports[0]
    foreach ($port in $ports | Select-Object -Skip 1) { $procs += Start-Instance $port }
    for ($i = 1; $i -lt $procs.Count; $i++) { Wait-Ready $procs[$i] $ports[$i] }
    Write-Host 'All instances ready.'

    $baseUrls = ($ports | ForEach-Object { "http://localhost:$_" }) -join ','
    $mvnArgs = @('-B', '-ntp') + $mvnSettings + @('-f', (Join-Path $PSScriptRoot 'pom.xml'), 'gatling:test',
        "-DbaseUrls=$baseUrls", "-Dsteps=$Steps", "-DrampSeconds=$RampSeconds", "-DholdSeconds=$HoldSeconds",
        "-DotpDir=$work")
    $gatling = Start-Process mvn.cmd -ArgumentList $mvnArgs -NoNewWindow -PassThru
    $null = $gatling.Handle # keeps ExitCode available after exit

    # Sample each instance's CPU (share of the whole machine) and memory while Gatling runs.
    $cores = [Environment]::ProcessorCount
    $stats = foreach ($i in 0..($procs.Count - 1)) {
        [pscustomobject]@{ Port = $ports[$i]; Proc = $procs[$i]; Last = $procs[$i].TotalProcessorTime; Sum = 0.0; N = 0; PeakCpu = 0.0; PeakMemMB = 0 }
    }
    $last = Get-Date
    while (-not $gatling.WaitForExit(5000)) {
        $now = Get-Date
        $seconds = ($now - $last).TotalSeconds
        $last = $now
        foreach ($s in $stats) {
            $s.Proc.Refresh()
            if ($s.Proc.HasExited) { continue }
            $cpu = ($s.Proc.TotalProcessorTime - $s.Last).TotalSeconds / $seconds / $cores * 100
            $s.Last = $s.Proc.TotalProcessorTime
            $s.Sum += $cpu; $s.N++
            $s.PeakCpu = [math]::Max($s.PeakCpu, $cpu)
            $s.PeakMemMB = [math]::Max($s.PeakMemMB, [int]($s.Proc.WorkingSet64 / 1MB))
        }
    }
    $gatlingExit = $gatling.ExitCode

    Write-Host ''
    Write-Host "Instance resource usage (CPU = share of all $cores logical CPUs; Gatling runs on the same machine):"
    $stats | ForEach-Object {
        [pscustomobject]@{
            Port            = $_.Port
            'Avg CPU %'     = if ($_.N) { [math]::Round($_.Sum / $_.N, 1) } else { 0 }
            'Peak CPU %'    = [math]::Round($_.PeakCpu, 1)
            'Peak memory MB' = $_.PeakMemMB
            'Still running' = -not $_.Proc.HasExited
        }
    } | Format-Table -AutoSize | Out-Host
}
finally {
    foreach ($p in $procs) {
        if (-not $p.HasExited) { Stop-Process -Id $p.Id -Force -ErrorAction SilentlyContinue; $p.WaitForExit(15000) | Out-Null }
    }
    if (-not $KeepData -and (Test-Path $work)) {
        Get-ChildItem $work -File | Where-Object { $_.Name -like 'otpdb*' -or $_.Name -like 'otps-*.tsv' -or $_.Name -eq 'app.jar' } |
            Remove-Item -Force -ErrorAction SilentlyContinue
    }
}

$report = Get-ChildItem (Join-Path $PSScriptRoot 'target\gatling') -Directory -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if ($report) { Write-Host "Gatling report: $(Join-Path $report.FullName 'index.html')" }
Write-Host "Instance logs: $work"
if ($gatlingExit) { Write-Host "Gatling exited with code $gatlingExit (an assertion failed or the run errored)." -ForegroundColor Yellow }
exit $gatlingExit
