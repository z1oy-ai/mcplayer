# Reads Windows media controls (SMTC) and prints one tab-separated line per tick.
# Commands on stdin: play, next, prev. Exits when stdin is closed.
param([switch]$SelfTest)
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false)
Add-Type -AssemblyName System.Runtime.WindowsRuntime
Add-Type -AssemblyName System.Drawing

# Crops the cover to a square, scales it and rounds the corners.
function Convert-Cover([byte[]]$bytes) {
    $source = New-Object System.IO.MemoryStream(,$bytes)
    $image = [System.Drawing.Image]::FromStream($source)
    $size = 128; $d = 24
    $bitmap = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bitmap)
    $path = New-Object System.Drawing.Drawing2D.GraphicsPath
    $path.AddArc(0, 0, $d, $d, 180, 90)
    $path.AddArc($size - $d, 0, $d, $d, 270, 90)
    $path.AddArc($size - $d, $size - $d, $d, $d, 0, 90)
    $path.AddArc(0, $size - $d, $d, $d, 90, 90)
    $path.CloseFigure()
    $g.SetClip($path)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $side = [Math]::Min($image.Width, $image.Height)
    $from = New-Object System.Drawing.Rectangle([int](($image.Width - $side) / 2), [int](($image.Height - $side) / 2), $side, $side)
    $to = New-Object System.Drawing.Rectangle(0, 0, $size, $size)
    $g.DrawImage($image, $to, $from, [System.Drawing.GraphicsUnit]::Pixel)
    $out = New-Object System.IO.MemoryStream
    $bitmap.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose(); $bitmap.Dispose(); $image.Dispose()
    [Convert]::ToBase64String($out.ToArray())
}
if ($SelfTest) {
    $b = New-Object System.Drawing.Bitmap(300, 200)
    $m = New-Object System.IO.MemoryStream
    $b.Save($m, [System.Drawing.Imaging.ImageFormat]::Jpeg)
    Write-Output ("COVER " + (Convert-Cover $m.ToArray()).Length)
}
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
$streamType = [Windows.Storage.Streams.IRandomAccessStreamWithContentType,Windows.Storage.Streams,ContentType=WindowsRuntime]
$inputType = [Windows.Storage.Streams.IInputStream,Windows.Storage.Streams,ContentType=WindowsRuntime]
$asStream = [System.IO.WindowsRuntimeStreamExtensions].GetMethod('AsStreamForRead', [type[]]@($inputType))
function Get-Cover($properties) {
    if (-not $properties.Thumbnail) { return '' }
    try {
        $random = Await ($properties.Thumbnail.OpenReadAsync()) $streamType
        $stream = $asStream.Invoke($null, @($random))
        $memory = New-Object System.IO.MemoryStream
        $stream.CopyTo($memory)
        $stream.Dispose()
        return Convert-Cover $memory.ToArray()
    } catch { return '' }
}
function Clean($s) { ("$s" -replace '[\t\r\n]', ' ') }

$in = New-Object System.IO.StreamReader([Console]::OpenStandardInput())
$read = $in.ReadLineAsync()
$song = $null; $cover = ''; $changed = [DateTime]::MinValue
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
        # Players often publish the cover a moment after the title, so keep checking for a while.
        $key = "$($p.Artist)`n$($p.Title)"
        if ($key -ne $song) {
            $song = $key; $cover = ''; $changed = [DateTime]::Now
            [Console]::WriteLine("ART`t")
        }
        if (([DateTime]::Now - $changed).TotalSeconds -lt 6 -or $cover -eq '') {
            $fresh = Get-Cover $p
            if ($fresh -ne '' -and $fresh -ne $cover) {
                $cover = $fresh
                [Console]::WriteLine("ART`t" + $cover)
            }
        }
        $fields = @('TRACK', [int]$playing, (Clean $p.Title), (Clean $p.Artist), [long]$pos, [long]$dur)
        [Console]::WriteLine($fields -join "`t")
    } catch {
        [Console]::WriteLine("ERROR`t" + (Clean $_.Exception.Message))
        Start-Sleep -Seconds 1
    }
}
