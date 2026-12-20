$ErrorActionPreference = 'Stop'
$resourceDirs = @('drawable', 'drawable-nodpi')
$legacyFiles = @(
  'anime_akari.webp', 'anime_aoi.webp', 'anime_hikari.webp', 'anime_hoshi.webp',
  'anime_mizuki.webp', 'anime_rin.webp', 'anime_yuki.webp', 'track_fusion_mascot.webp'
)
foreach ($directory in $resourceDirs) {
  foreach ($name in $legacyFiles) {
    $path = Join-Path $PSScriptRoot "android/app/src/main/res/$directory/$name"
    if (Test-Path -LiteralPath $path -PathType Leaf) {
      Remove-Item -LiteralPath $path -Force
      Write-Host "Removed $path"
    }
  }
}
Write-Host 'Legacy mascot cleanup complete.'
