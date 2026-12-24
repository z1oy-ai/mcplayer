# Reads Windows media controls (SMTC) and prints one tab-separated line per tick.
# Commands on stdin: play, next, prev. Exits when stdin is closed.
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false)
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
    $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and
    $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
function Await($op, [Type]$type) {
    $task = $asTask.MakeGenericMethod($type).Invoke($null, @($op))
    if (-not $task.Wait(3000)) { throw 'timeout' }
    $task.Result
}
$mgrType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]
$propType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties,Windows.Media.Control,ContentType=WindowsRuntime]
$mgr = Await ($mgrType::RequestAsync()) $mgrType

function Get-Player {
    $all = @($mgr.GetSessions() | Where-Object { $_.SourceAppUserModelId -match 'spotify|yandex' })
    $playing = $all | Where-Object { "$($_.GetPlaybackInfo().PlaybackStatus)" -eq 'Playing' } | Select-Object -First 1
    if ($playing) { return $playing }
    if ($all.Count -gt 0) { return $all[0] }
    return $mgr.GetCurrentSession()
}
function Clean($s) { ("$s" -replace '[\t\r\n]', ' ') }

$in = New-Object System.IO.StreamReader([Console]::OpenStandardInput())
$read = $in.ReadLineAsync()
while ($true) {
    try {
        $s = Get-Player
        if ($read.Wait(400)) {
            $cmd = $read.Result
            if ($cmd -eq $null) { break }
            if ($s) {
                if ($cmd -eq 'play') { $null = Await ($s.TryTogglePlayPauseAsync()) ([bool]) }
                if ($cmd -eq 'next') { $null = Await ($s.TrySkipNextAsync()) ([bool]) }
                if ($cmd -eq 'prev') { $null = Await ($s.TrySkipPreviousAsync()) ([bool]) }
            }
            $read = $in.ReadLineAsync()
        }
        if (-not $s) { [Console]::WriteLine('NONE'); continue }
        $p = Await ($s.TryGetMediaPropertiesAsync()) $propType
        $t = $s.GetTimelineProperties()
        $playing = "$($s.GetPlaybackInfo().PlaybackStatus)" -eq 'Playing'
        $pos = $t.Position.TotalMilliseconds
        if ($playing -and $t.LastUpdatedTime.Year -gt 2000) {
            $pos += ([DateTimeOffset]::Now - $t.LastUpdatedTime).TotalMilliseconds
        }
        $dur = $t.EndTime.TotalMilliseconds
        if ($dur -gt 0 -and $pos -gt $dur) { $pos = $dur }
        $fields = @('TRACK', [int]$playing, (Clean $p.Title), (Clean $p.Artist), [long]$pos, [long]$dur)
        [Console]::WriteLine($fields -join "`t")
    } catch {
        [Console]::WriteLine("ERROR`t" + (Clean $_.Exception.Message))
        Start-Sleep -Seconds 1
    }
}
