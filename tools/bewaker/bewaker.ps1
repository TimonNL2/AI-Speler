# Bewaakt de bot zonder AI. Blijft draaien zolang alles goed gaat en stopt met een korte samenvatting zodra er iets is:
#   DOOD, GEVAAR (noodstop, bijna geen lucht), PAUZE (bot staat stil en wacht), VAST (geen vooruitgang), HERHAALT (steeds dezelfde fout),
#   KLAAR (opdracht af), SPEL WEG (geen Minecraft of geen log meer), of TIJD OM (na -Uren).
# Gebruik: powershell -NoProfile -ExecutionPolicy Bypass -File bewaker.ps1 -Map "<...\minecraft\aispeler>" [-StilMinuten 10] [-Uren 6]
param([Parameter(Mandatory)][string]$Map, [int]$StilMinuten = 10, [double]$Uren = 6, [int]$Elke = 15)
$log = Join-Path $Map 'logboek.log'
if (-not (Test-Path -LiteralPath $log)) { "SPEL WEG: geen logboek in $Map"; exit 2 }
$pos = (Get-Item -LiteralPath $log).Length; $begin = Get-Date; $stil = Get-Date; $plek = $null; $bewogen = Get-Date
$laatste = New-Object System.Collections.Generic.Queue[string]; $fouten = @{}; $foutT = Get-Date; $rest = ''
function Klaar([string]$soort, [string]$regel) {
    "$soort  ($(Get-Date -Format 'HH:mm:ss'), na $([int]((Get-Date) - $begin).TotalMinutes) min)"
    if ($regel) { "Regel: $regel" }
    'Laatste regels:'; $laatste | ForEach-Object { if ($_.Length -gt 220) { $_.Substring(0, 220) } else { $_ } }
    exit 0
}
while ($true) {
    Start-Sleep -Seconds $Elke
    if (((Get-Date) - $begin).TotalHours -ge $Uren) { Klaar 'TIJD OM' '' }
    $len = (Get-Item -LiteralPath $log -ErrorAction SilentlyContinue).Length
    if ($null -eq $len) { continue }
    if ($len -lt $pos) { $pos = 0; $rest = '' }   # het logboek is gewisseld
    if ($len -gt $pos) {
        $fs = [IO.File]::Open($log, 'Open', 'Read', 'ReadWrite,Delete')
        try { [void]$fs.Seek($pos, 'Begin'); $buf = New-Object byte[] ($len - $pos); $n = $fs.Read($buf, 0, $buf.Length); $pos += $n } finally { $fs.Dispose() }
        $tekst = $rest + [Text.Encoding]::UTF8.GetString($buf, 0, $n); $eind = $tekst.LastIndexOf("`n")
        if ($eind -lt 0) { $rest = $tekst; $regels = @() } else { $rest = $tekst.Substring($eind + 1); $regels = $tekst.Substring(0, $eind) -split "`r?`n" }
        if ($regels.Count) { $stil = Get-Date }
        foreach ($r in $regels) {
            if ($r -match '^\S+ \S+  BEWEGING') {
                if ($r -match 'BEWEGING\s+(-?\d+)\S* (-?\d+)\S* (-?\d+)') { $nu = "$($Matches[1]) $($Matches[2]) $($Matches[3])"; if ($nu -ne $plek) { $plek = $nu; $bewogen = Get-Date } }
                continue
            }
            if (-not $r.Trim()) { continue }
            $laatste.Enqueue($r); while ($laatste.Count -gt 12) { [void]$laatste.Dequeue() }
            if ($r -cmatch '  DOOD\s') { Klaar 'DOOD' $r }
            if ($r -match 'Noodstop|bijna geen lucht') { Klaar 'GEVAAR' $r }
            if ($r -match 'Gepauzeerd|dus ik pauzeer') { Klaar 'PAUZE' $r }
            if ($r -match '  ZEGT\s+Klaar[.,]|  TIJD\s+opdracht "') { Klaar 'KLAAR' $r }
            if ($r -match 'lukte niet|MISLUKT|Dat lukte niet') {
                if (((Get-Date) - $foutT).TotalMinutes -gt 20) { $fouten.Clear(); $foutT = Get-Date }
                $k = ($r -replace '^\S+ \S+\s+', '') -replace '-?\d+', '#'
                $fouten[$k] = 1 + [int]$fouten[$k]
                if ($fouten[$k] -ge 15) { Klaar 'HERHAALT' $r }
            }
        }
    }
    if (((Get-Date) - $stil).TotalMinutes -ge $StilMinuten) {
        if (-not (Get-Process javaw, java -ErrorAction SilentlyContinue)) { Klaar 'SPEL WEG' '' } else { Klaar 'VAST' "geen nieuwe logregels in $StilMinuten minuten" }
    }
    if ($plek -and ((Get-Date) - $bewogen).TotalMinutes -ge $StilMinuten) { Klaar 'VAST' "staat al $StilMinuten minuten op $plek" }
}
