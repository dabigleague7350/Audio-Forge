$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$resDir = Join-Path $root 'android/app/src/main/res/drawable-nodpi'
$keepIds = @(
  '12770434','12773064','12773510','12780707','12780738','12783119','12784083','12784160','12785454','12785683',
  '12786154','12789561','12792341','12794326','12796015','12796429','12796773','12798288','12798694','12783266'
)

# Remove only obsolete character artwork known to have been introduced by earlier patches.
$obsolete = @(
  'anime_akari.webp','anime_aoi.webp','anime_hikari.webp','anime_hoshi.webp',
  'anime_mizuki.webp','anime_rin.webp','anime_yuki.webp','track_fusion_mascot.webp',
  'vocaloid_gumi.webp','vocaloid_neru.webp'
)
foreach ($name in $obsolete) {
  $path = Join-Path $resDir $name
  if (Test-Path -LiteralPath $path) {
    Remove-Item -LiteralPath $path -Force
    Write-Host "Removed obsolete mascot $name"
  }
}

# Previous patches bundled about 100 gallery files. Keep only the 20 curated full-frame images.
Get-ChildItem -LiteralPath $resDir -Filter 'vocaloid_art_*.webp' -File -ErrorAction SilentlyContinue | ForEach-Object {
  if ($_.BaseName -match '^vocaloid_art_(\d+)$' -and $keepIds -notcontains $Matches[1]) {
    Remove-Item -LiteralPath $_.FullName -Force
    Write-Host "Removed superseded gallery art $($_.Name)"
  }
}
Write-Host 'Mascot cleanup complete. Kept 20 curated gallery assets and three original mascot compositions.'
