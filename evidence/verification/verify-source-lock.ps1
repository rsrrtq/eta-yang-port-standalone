[CmdletBinding()]
param(
    [string]$ProjectRoot = (Join-Path $PSScriptRoot 'eta-source-tree'),
    [string]$LockPath = (Join-Path $PSScriptRoot 'SOURCE_LOCK.json')
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $ProjectRoot -PathType Container)) {
    throw "Project root not found: $ProjectRoot"
}
if (-not (Test-Path -LiteralPath $LockPath -PathType Leaf)) {
    throw "Source lock not found: $LockPath"
}

$lock = Get-Content -LiteralPath $LockPath -Raw -Encoding UTF8 | ConvertFrom-Json
$root = (Resolve-Path -LiteralPath $ProjectRoot).Path.TrimEnd([IO.Path]::DirectorySeparatorChar, [IO.Path]::AltDirectorySeparatorChar)
$records = [System.Collections.Generic.List[string]]::new()

foreach ($file in Get-ChildItem -LiteralPath $root -Recurse -File -Force) {
    $relative = $file.FullName.Substring($root.Length).TrimStart([IO.Path]::DirectorySeparatorChar, [IO.Path]::AltDirectorySeparatorChar)
    $relative = $relative.Replace('\', '/')
    $parts = $relative -split '/'
    $generatedDirectories = @('.git', '.gradle', '.kotlin', '.idea', '.cxx', '.externalNativeBuild', '.analysis', '.tmp', 'build', 'captures')
    if (@($parts | Where-Object { $generatedDirectories -contains $_ }).Count -gt 0) { continue }
    if ($relative -eq 'local.properties' -or $relative -eq '.DS_Store' -or $relative.EndsWith('.iml', [StringComparison]::OrdinalIgnoreCase) -or $relative.EndsWith('.hprof', [StringComparison]::OrdinalIgnoreCase)) { continue }

    $fileHash = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToUpperInvariant()
    $records.Add("$relative`t$fileHash")
}

$canonicalRecords = $records.ToArray()
[Array]::Sort($canonicalRecords, [StringComparer]::Ordinal)
$canonicalText = [string]::Join("`n", $canonicalRecords) + "`n"
$utf8 = [System.Text.UTF8Encoding]::new($false)
$canonicalBytes = $utf8.GetBytes($canonicalText)
$sha = [System.Security.Cryptography.SHA256]::Create()
try {
    $manifestHash = [BitConverter]::ToString($sha.ComputeHash($canonicalBytes)).Replace('-', '')
}
finally {
    $sha.Dispose()
}

if ($records.Count -ne [int]$lock.sourceFileCount) {
    throw "Source file count mismatch: expected $($lock.sourceFileCount), found $($records.Count)."
}
if ($manifestHash -ne [string]$lock.sourceManifestSha256) {
    throw "Source manifest mismatch: expected $($lock.sourceManifestSha256), found $manifestHash."
}

Write-Output "SOURCE LOCK OK: $($records.Count) files; manifest SHA-256 $manifestHash"
