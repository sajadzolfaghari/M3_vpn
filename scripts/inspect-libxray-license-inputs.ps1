param(
    [Parameter(Mandatory=$true)][string]$Aar,
    [string]$SourceZip,
    [string]$Output = ".\libxray-license-inputs.txt"
)
$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.IO.Compression.FileSystem
$report = [System.Collections.Generic.List[string]]::new()
function Inspect-Zip([string]$label, [string]$file) {
    $resolved = (Resolve-Path -LiteralPath $file).Path
    $hash = (Get-FileHash -LiteralPath $resolved -Algorithm SHA256).Hash
    $report.Add("[$label] SHA256=$hash")
    $zip = [IO.Compression.ZipFile]::OpenRead($resolved)
    try {
        $entries = @($zip.Entries | Where-Object {
            $_.FullName -match '(?i)(^|/)(license[^/]*|copying[^/]*|notice[^/]*|authors[^/]*|go\.mod|go\.sum)$' -or
            $_.FullName -match '(?i)META-INF/.*(license|notice|dependencies)'
        } | Sort-Object FullName)
        $report.Add("Matching entries: $($entries.Count)")
        foreach ($entry in $entries) {
            $report.Add(("{0} ({1} bytes)" -f $entry.FullName, $entry.Length))
            if ($entry.FullName -match '(?i)(^|/)go\.mod$') {
                $reader = [IO.StreamReader]::new($entry.Open())
                try { $report.Add($reader.ReadToEnd()) } finally { $reader.Dispose() }
            }
        }
    } finally { $zip.Dispose() }
}
Inspect-Zip "AAR" $Aar
if ($SourceZip) { Inspect-Zip "Source ZIP" $SourceZip }
$report | Set-Content -LiteralPath $Output -Encoding utf8
Get-Content -LiteralPath $Output
