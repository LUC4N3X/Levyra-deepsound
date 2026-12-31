#Requires -Version 7.2
param(
    [Parameter(Mandatory)][ValidateSet('Status', 'Manifest')][string]$Action,
    [Parameter(Mandatory)][ValidatePattern('^\d+\.\d+\.\d+$')][string]$Version,
    [switch]$RetryClosed,
    [string]$OutputDirectory,
    [string]$DownloadDirectory = (Join-Path ([IO.Path]::GetTempPath()) 'levyra-winget')
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
$repository = 'LUC4N3X/Levyra-deepsound'
$identifier = 'LUC4N3X.Levyra'
$upstreamPackage = 'repos/microsoft/winget-pkgs/contents/manifests/l/LUC4N3X/Levyra'

function Invoke-Gh {
    for ($attempt = 1; ; $attempt++) {
        $output = gh @args 2>&1
        if ($LASTEXITCODE -eq 0) {
            return $output | Where-Object { $_ -isnot [System.Management.Automation.ErrorRecord] }
        }
        if ($attempt -eq 3 -or "$output" -match 'HTTP 404') { throw "gh $($args -join ' ') failed: $output" }
        Start-Sleep -Seconds (10 * $attempt)
    }
}

function Test-GhPath([string]$path) {
    try {
        Invoke-Gh api $path --silent | Out-Null
        return $true
    } catch {
        if ("$_" -notmatch 'HTTP 404') { throw }
        $global:LASTEXITCODE = 0
        return $false
    }
}

if ($Action -eq 'Status') {
    if (-not (Test-GhPath $upstreamPackage)) { return 'first-submission' }
    if (Test-GhPath "$upstreamPackage/$Version") { return 'published' }
    $state = if ($RetryClosed) { 'is:open ' }
    $query = "repo:microsoft/winget-pkgs is:pr $($state)in:title `"$identifier`" `"$Version`""
    $pullRequests = Invoke-Gh api -X GET search/issues -f "q=$query" --jq .total_count
    if ([int]"$pullRequests" -gt 0) { return 'submitted' }
    return 'needed'
}

if (-not $OutputDirectory) { throw '-OutputDirectory is required with -Action Manifest' }

$tag = "v$Version"
$name = "LEVYRA-Windows-$Version-x64.msi"
$release = Invoke-Gh release view $tag --repo $repository --json 'isDraft,isPrerelease,publishedAt,assets' | Out-String | ConvertFrom-Json
if ($release.isDraft -or $release.isPrerelease) { throw "$tag is not a published stable release" }
$asset = $release.assets | Where-Object name -CEQ $name
if (-not $asset) { throw "$tag has no $name" }

Invoke-Gh release download $tag --repo $repository --pattern $name --pattern "$name.sha256" --dir $DownloadDirectory --clobber | Out-Null
$installer = (Resolve-Path (Join-Path $DownloadDirectory $name)).Path
$sha256 = (Get-FileHash -LiteralPath $installer -Algorithm SHA256).Hash
$declared = ((Get-Content -LiteralPath "$installer.sha256" -Raw).Trim() -split '\s+')[0]
if ($sha256 -ne $declared -or ($asset.digest -and $asset.digest -ne "sha256:$sha256")) { throw "SHA-256 mismatch for $name" }

$database = (New-Object -ComObject WindowsInstaller.Installer).OpenDatabase($installer, 0)
function Get-MsiProperty([string]$property) {
    $view = $database.OpenView("SELECT Value FROM Property WHERE Property='$property'")
    $null = $view.Execute()
    $record = $view.Fetch()
    if (-not $record) { throw "$name has no $property" }
    return $record.StringData(1)
}
if ((Get-MsiProperty 'ProductVersion') -cne $Version) { throw "$name reports another ProductVersion than $Version" }

$values = @{
    VERSION      = $Version
    SHA256       = $sha256
    PRODUCT_CODE = Get-MsiProperty 'ProductCode'
    UPGRADE_CODE = Get-MsiProperty 'UpgradeCode'
    RELEASE_DATE = ([datetime]$release.publishedAt).ToUniversalTime().ToString('yyyy-MM-dd')
}

New-Item -ItemType Directory -Force -Path $OutputDirectory | Out-Null
foreach ($template in Get-ChildItem -LiteralPath $PSScriptRoot -Filter '*.yaml.in') {
    $manifest = Get-Content -LiteralPath $template.FullName -Raw
    foreach ($key in $values.Keys) { $manifest = $manifest.Replace("@$key@", $values[$key]) }
    if ($manifest -match '@[A-Z0-9_]+@') { throw "Unfilled $($Matches[0]) in $($template.Name)" }
    Set-Content -LiteralPath (Join-Path $OutputDirectory $template.BaseName) -Value $manifest -NoNewline
}
